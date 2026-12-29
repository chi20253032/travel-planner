package com.example.core.platform

import com.example.domain.TicketCode
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer

/** The kinds that tickets carry. The short codes of shops are left out: they are found by mistake in photographs. */
private val FORMATS = listOf(
    BarcodeFormat.QR_CODE, BarcodeFormat.AZTEC, BarcodeFormat.PDF_417, BarcodeFormat.DATA_MATRIX, BarcodeFormat.CODE_128, BarcodeFormat.CODE_39
)
// Latin-1 keeps every byte as it is. A code need not hold text at all.
private const val BYTES = "ISO-8859-1"

/** Finds the code in a picture of [width] times the height, given as ARGB. */
internal fun findTicketCode(argb: IntArray, width: Int, height: Int): TicketCode? {
    val source = RGBLuminanceSource(width, height, argb)
    val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to FORMATS, DecodeHintType.TRY_HARDER to true, DecodeHintType.CHARACTER_SET to BYTES
    )
    listOf(source, source.invert()).forEach { picture ->
        listOf(HybridBinarizer(picture), GlobalHistogramBinarizer(picture)).forEach { light ->
            val found = runCatching { MultiFormatReader().decode(BinaryBitmap(light), hints) }.getOrNull() ?: return@forEach
            val code = TicketCode(found.barcodeFormat.name, found.text)
            // Only what comes out the same when it is drawn again may stand in for the picture.
            if (code.isDrawnRight()) return code
        }
    }
    return null
}

private fun matrixOf(code: TicketCode): BitMatrix? = runCatching {
    val format = BarcodeFormat.valueOf(code.format)
    val hints = buildMap<EncodeHintType, Any> {
        put(EncodeHintType.MARGIN, 0)
        // Named only when needed: naming it adds a mark to the code that the original did not have.
        if (code.text.any { it.code > 0xFF } && format in FORMATS.take(3)) put(EncodeHintType.CHARACTER_SET, "Shift_JIS")
    }
    MultiFormatWriter().encode(code.text, format, 0, 0, hints)
}.getOrNull()

private fun TicketCode.isDrawnRight(): Boolean {
    val drawn = matrixOf(this) ?: return false
    val scale = 4
    val edge = 40
    val flat = drawn.height < 10
    val width = drawn.width * scale + 2 * edge
    val height = (if (flat) 100 else drawn.height * scale) + 2 * edge
    val pixels = IntArray(width * height) { i ->
        val x = (i % width - edge).floorDiv(scale)
        val y = if (flat) (if (i / width in edge until height - edge) 0 else -1) else (i / width - edge).floorDiv(scale)
        if (x in 0 until drawn.width && y in 0 until drawn.height && drawn[x, y]) -0x1000000 else -1
    }
    val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.valueOf(format)), DecodeHintType.CHARACTER_SET to BYTES)
    return runCatching {
        MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels))), hints).text
    }.getOrNull() == text
}

actual fun platformTicketDots(code: TicketCode): TicketDots? =
    matrixOf(code)?.let { m -> TicketDots(m.width, m.height, BooleanArray(m.width * m.height) { m[it % m.width, it / m.width] }) }
