package com.example.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Firestore's own realtime channel (the gRPC method Listen), used only to learn that something changed; the content
 * is then read the usual way. The handful of messages needed are written by hand, which spares a gRPC library.
 */
internal class FirestoreChangeStream(private val origin: String, private val databasePath: String) {
    private val client = OkHttpClient.Builder()
        .protocols(
            if (origin.startsWith("https")) listOf(Protocol.HTTP_2, Protocol.HTTP_1_1) else listOf(Protocol.H2_PRIOR_KNOWLEDGE)
        )
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        // Notices a connection that died without saying so, for example after the PC slept.
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    /** Runs until the connection ends. [onReady] is called once everything is being watched. */
    suspend fun listen(idToken: String, uid: String, groupCode: String, onReady: () -> Unit, onChange: () -> Unit) {
        val group = "$databasePath/documents/familyGroups/$groupCode"
        val targets = listOf(
            message { bytes(3, message { string(2, group) }) },
            queryTarget(group, "syncState", uid, newestOnly = false),
            queryTarget(group, "chatMessages", uid, newestOnly = true)
        ).mapIndexed { index, target ->
            message {
                string(1, databasePath)
                bytes(2, Buffer().apply { write(target); varintField(5, index + 1L) }.readByteArray())
            }
        }
        val call = client.newCall(
            Request.Builder()
                .url("$origin/google.firestore.v1.Firestore/Listen")
                .header("te", "trailers")
                .header("authorization", "Bearer $idToken")
                .header("google-cloud-resource-prefix", databasePath)
                .post(object : RequestBody() {
                    override fun contentType() = "application/grpc".toMediaType()
                    // The request stays open next to the answer; closing it would end the subscription.
                    override fun isDuplex() = true
                    override fun writeTo(sink: BufferedSink) {
                        targets.forEach { request ->
                            sink.writeByte(0).writeInt(request.size).write(request)
                        }
                        sink.flush()
                    }
                })
                .build()
        )
        coroutineScope {
            launch { try { awaitCancellation() } finally { call.cancel() } }
            withContext(Dispatchers.IO) {
                call.execute().use { response ->
                    if (!response.isSuccessful || response.header("grpc-status").orEmpty() !in listOf("", "0")) {
                        throw IOException("Realtime channel refused: ${response.code} ${response.header("grpc-message").orEmpty()}")
                    }
                    read(response.body.source(), targets.size, onReady, onChange)
                }
            }
            currentCoroutineContext().cancelChildren()
        }
    }

    private fun read(source: BufferedSource, targetCount: Int, onReady: () -> Unit, onChange: () -> Unit) {
        val current = HashSet<Long>()
        while (!source.exhausted()) {
            if (source.readByte().toInt() != 0) throw IOException("Compressed realtime message")
            val size = source.readInt().toLong()
            if (size < 0) throw IOException("Bad realtime message")
            source.require(size)
            forEachField(Buffer().apply { write(source, size) }) { field, _, content ->
                when (field) {
                    TARGET_CHANGE -> {
                        var type = 0L
                        val ids = HashSet<Long>()
                        forEachField(content!!) { inner, number, packed ->
                            when {
                                inner == 1 -> type = number
                                inner == 2 && packed != null -> while (!packed.exhausted()) ids += readVarint(packed)
                                inner == 2 -> ids += number
                            }
                        }
                        when (type) {
                            TYPE_REMOVE -> throw IOException("Realtime subscription refused")
                            TYPE_CURRENT -> if (current.size < targetCount && current.addAll(ids) && current.size == targetCount) onReady()
                        }
                    }
                    DOCUMENT_CHANGE, DOCUMENT_DELETE, DOCUMENT_REMOVE -> onChange()
                }
            }
        }
    }

    private fun queryTarget(parent: String, collection: String, uid: String, newestOnly: Boolean): ByteArray = message {
        bytes(2, message {
            string(1, parent)
            bytes(2, message {
                bytes(2, message { string(2, collection) })
                bytes(3, message {
                    bytes(2, message {
                        bytes(1, message { string(2, "memberUids") })
                        varintField(2, OP_ARRAY_CONTAINS)
                        bytes(3, message { string(17, uid) })
                    })
                })
                if (newestOnly) {
                    bytes(4, message {
                        bytes(1, message { string(2, "createdAt") })
                        varintField(2, DIRECTION_DESCENDING)
                    })
                    bytes(5, message { varintField(1, 1L) })
                }
            })
        })
    }

    private companion object {
        const val TARGET_CHANGE = 2
        const val DOCUMENT_CHANGE = 3
        const val DOCUMENT_DELETE = 4
        const val DOCUMENT_REMOVE = 6
        const val TYPE_REMOVE = 2L
        const val TYPE_CURRENT = 3L
        const val OP_ARRAY_CONTAINS = 7L
        const val DIRECTION_DESCENDING = 2L

        fun message(build: Buffer.() -> Unit): ByteArray = Buffer().apply(build).readByteArray()

        fun Buffer.varint(value: Long) {
            var rest = value
            while (rest and 0x7FL.inv() != 0L) {
                writeByte(((rest and 0x7F) or 0x80).toInt())
                rest = rest ushr 7
            }
            writeByte(rest.toInt())
        }

        fun Buffer.varintField(field: Int, value: Long) {
            varint(field.toLong() shl 3)
            varint(value)
        }

        fun Buffer.bytes(field: Int, value: ByteArray) {
            varint((field.toLong() shl 3) or 2L)
            varint(value.size.toLong())
            write(value)
        }

        fun Buffer.string(field: Int, value: String) = bytes(field, value.encodeToByteArray())

        fun readVarint(from: Buffer): Long {
            var result = 0L
            var shift = 0
            while (true) {
                val b = from.readByte().toLong()
                result = result or ((b and 0x7F) shl shift)
                if (b and 0x80 == 0L) return result
                shift += 7
                if (shift > 63) throw IOException("Bad number")
            }
        }

        /** Calls [onField] with the number for plain fields and with the content for nested ones. */
        fun forEachField(from: Buffer, onField: (field: Int, number: Long, content: Buffer?) -> Unit) {
            while (!from.exhausted()) {
                val tag = readVarint(from)
                val field = (tag ushr 3).toInt()
                when ((tag and 7).toInt()) {
                    0 -> onField(field, readVarint(from), null)
                    1 -> from.skip(8)
                    2 -> {
                        val size = readVarint(from)
                        onField(field, 0L, Buffer().apply { write(from, size) })
                    }
                    5 -> from.skip(4)
                    else -> throw IOException("Bad realtime message")
                }
            }
        }
    }
}
