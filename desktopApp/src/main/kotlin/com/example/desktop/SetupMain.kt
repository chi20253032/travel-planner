package com.example.desktop

import java.nio.file.Path

/**
 * Dedicated entrypoint for `FamilyTravelPlannerSetup.exe` (`jpackage --add-launcher`).
 * Unconditionally enters the Setup / Uninstall wizard regardless of how jpackage forwards CLI flags
 * (such as `--source-dir` passed by `SetupBootstrapper.cs`).
 */
fun main(args: Array<String>) {
    var smokeTest = false
    var uninstallMode = false
    var sourceDir: Path? = null

    var i = 0
    while (i < args.size) {
        when (args[i].lowercase()) {
            "--smoke-test" -> smokeTest = true
            "--uninstall" -> uninstallMode = true
            "--source-dir" -> if (i + 1 < args.size) {
                sourceDir = Path.of(args[++i])
            }
        }
        i++
    }

    if (smokeTest) {
        runDesktopSmokeChecks(setupMode = true)
        return
    }

    launchDesktopSetupWindow(
        uninstallMode = uninstallMode,
        sourceDir = sourceDir
    )
}
