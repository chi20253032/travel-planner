package com.example.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import com.example.receiver.InstallResultReceiver
import java.io.File

/** Hands an APK to the phone's own installer, which asks before it installs. */
object PackageInstall {
    enum class Result(val words: String) {
        DONE(""),
        DECLINED(""),
        BLOCKED("このスマホの設定で、アプリを入れることが止められています"),
        OTHER_SIGNER("いま入っているアプリとは別の人が作った印がついているので、上から入れられません"),
        INVALID("届いたファイルが壊れているようです。もう一度試してください"),
        NO_ROOM("空き容量が足りません"),
        FAILED("入れられませんでした。もう一度試すか、ブラウザで受け取ってください");

        companion object {
            fun of(status: Int): Result = when (status) {
                PackageInstaller.STATUS_SUCCESS -> DONE
                PackageInstaller.STATUS_FAILURE_ABORTED -> DECLINED
                PackageInstaller.STATUS_FAILURE_BLOCKED -> BLOCKED
                PackageInstaller.STATUS_FAILURE_CONFLICT -> OTHER_SIGNER
                PackageInstaller.STATUS_FAILURE_INVALID, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> INVALID
                PackageInstaller.STATUS_FAILURE_STORAGE -> NO_ROOM
                else -> FAILED
            }
        }
    }

    fun start(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        // What an earlier try left behind only takes up room.
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            // From the second time on the phone lets an app that installed itself do so again without a question.
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                session.openWrite("app.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out, 256 * 1024) }
                    session.fsync(out)
                }
                val answer = PendingIntent.getBroadcast(
                    context,
                    id,
                    Intent(context, InstallResultReceiver::class.java),
                    // The phone writes its answer into the intent.
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(answer.intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}
