package com.example.optimize

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import com.example.MainActivity

/** Lives in a process of its own just long enough to end the app's old process and open the app again. */
class RestartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val old = intent.getIntExtra(OLD_PROCESS, -1)
        if (old > 0) Process.killProcess(old)
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(MainActivity.EXTRA_RETURN_TO_TAB, intent.getStringExtra(MainActivity.EXTRA_RETURN_TO_TAB).orEmpty())
        )
        finish()
        Process.killProcess(Process.myPid())
    }

    companion object {
        private const val OLD_PROCESS = "old_process"

        fun restart(context: Context, tabRoute: String) {
            context.startActivity(
                Intent(context, RestartActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    .putExtra(OLD_PROCESS, Process.myPid())
                    .putExtra(MainActivity.EXTRA_RETURN_TO_TAB, tabRoute)
            )
        }
    }
}
