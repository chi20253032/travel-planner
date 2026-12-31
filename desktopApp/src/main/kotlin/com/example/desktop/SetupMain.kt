package com.example.desktop

/**
 * Dedicated entrypoint for `FamilyTravelPlannerSetup.exe` (`jpackage --add-launcher`).
 * Unconditionally enters the Setup / Uninstall wizard regardless of how jpackage forwards CLI flags
 * (such as `--source-dir` passed by `SetupBootstrapper.cs`).
 */
fun main(args: Array<String>) {
    val asked = parseDesktopLaunchFlags(args)

    if (asked.smokeTest) {
        runDesktopSmokeChecks(setupMode = true)
        return
    }

    launchDesktopSetupWindow(
        uninstallMode = asked.uninstallMode,
        sourceDir = asked.sourceDir,
        updateDir = asked.updateDir
    )
}
