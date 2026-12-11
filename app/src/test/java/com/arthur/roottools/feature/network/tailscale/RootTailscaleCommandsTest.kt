package com.arthur.roottools.feature.network.tailscale

import com.arthur.roottools.feature.network.tailscale.model.RootTailscaleMode
import com.arthur.roottools.feature.network.tailscale.data.RootTailscaleRuntimeSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootTailscaleCommandsTest {
    @Test
    fun generatedPrivilegedCommandsHaveValidShellSyntax() {
        val commands = listOf(
            RootTailscaleCommands.beginAuthentication("roottools-redmi"),
            RootTailscaleCommands.enableUserspaceServe("roottools-redmi"),
            RootTailscaleCommands.enableKernel("roottools-redmi"),
            RootTailscaleCommands.startBackgroundService("roottools-redmi"),
            RootTailscaleCommands.disable(),
            RootTailscaleCommands.enableBoot(RootTailscaleMode.USERSPACE_SERVE, "roottools-redmi"),
            RootTailscaleCommands.enableBoot(RootTailscaleMode.KERNEL_TUN, "roottools-redmi"),
            RootTailscaleCommands.disableBoot(),
        )

        commands.forEach { command ->
            val process = ProcessBuilder("sh", "-n", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            assertTrue(output, process.waitFor() == 0)
        }
    }

    @Test
    fun privilegedRuntimePathsArePrivateBeforeUse() {
        val commands = listOf(
            RootTailscaleCommands.beginAuthentication("roottools-redmi"),
            RootTailscaleCommands.enableUserspaceServe("roottools-redmi"),
            RootTailscaleCommands.enableKernel("roottools-redmi"),
            RootTailscaleCommands.startBackgroundService("roottools-redmi"),
            RootTailscaleCommands.enableBoot(RootTailscaleMode.USERSPACE_SERVE, "roottools-redmi"),
            RootTailscaleCommands.enableBoot(RootTailscaleMode.KERNEL_TUN, "roottools-redmi"),
        )

        commands.forEach { command ->
            assertTrue(command.contains("umask 077"))
            assertTrue(command.contains("chmod 0700 \"${'$'}BASE\" \"${'$'}BIN\" \"${'$'}RUN\" \"${'$'}STATE\""))
            assertTrue(command.indexOf("umask 077") < command.indexOf("mkdir -p \"${'$'}BASE\""))
        }
    }

    @Test
    fun authenticationReadsTheOfficialLoginUrlFromCommandOutput() {
        val command = RootTailscaleCommands.beginAuthentication("roottools-redmi")

        assertTrue(command.contains("login\\.tailscale\\.com"))
        assertTrue(command.contains("${'$'}RUN/auth.out"))
        assertTrue(command.contains("authenticated.marker"))
        assertTrue(command.contains("[ \"${'$'}backend\" = \"Running\" ]"))
        assertFalse(command.contains("am force-stop"))
    }

    @Test
    fun userspaceServeUsesFixedLocalManagementPorts() {
        val command = RootTailscaleCommands.enableUserspaceServe("roottools-redmi")

        assertTrue(command.contains("--tun=userspace-networking"))
        assertTrue(command.contains("--tcp=5555 tcp://127.0.0.1:5555"))
        assertTrue(command.contains("--tcp=8765 tcp://127.0.0.1:8765"))
        assertTrue(command.contains("authenticated.marker"))
        assertFalse(command.contains("am force-stop"))
        assertFalse(command.contains("-A OUTPUT"))
        assertFalse(command.contains("ip rule add"))
    }

    @Test
    fun userspaceServeChecksAdbBeforeRestartAndRemovesStaleMcpRelay() {
        val command = RootTailscaleCommands.enableUserspaceServe("roottools-redmi")
        val adbPreflight = command.indexOf("|| exit 24")
        val managedDaemonStop = command.indexOf("managed_pids=\"\"")

        assertTrue(adbPreflight >= 0)
        assertTrue(managedDaemonStop >= 0)
        assertTrue(adbPreflight < managedDaemonStop)
        assertTrue(Regex("--tcp=8765 off").findAll(command).count() >= 2)
    }

    @Test
    fun kernelModeReliesOnTailscaleNativeRouting() {
        val command = RootTailscaleCommands.enableKernel("roottools-redmi")

        assertTrue(command.contains("--tun=tailscale0"))
        assertTrue(command.contains("ip route get 100.100.100.100"))
        assertFalse(command.contains("ip route replace table 1099"))
        assertFalse(command.contains("-A OUTPUT"))
        assertFalse(command.contains("ip rule add"))
        assertFalse(command.contains("am force-stop"))
    }

    @Test
    fun backgroundServiceStartControlsLifecycleWithoutRequiringTailnetHealth() {
        val command = RootTailscaleCommands.startBackgroundService("roottools-redmi")

        assertTrue(command.contains("--tun=tailscale0"))
        assertTrue(command.contains("BACKGROUND_RUNNING=1"))
        assertTrue(command.contains("waitForSocket").not())
        assertFalse(command.contains("waitForBackend"))
        assertFalse(command.contains("HTTPS_PROXY"))
        assertFalse(command.contains("HTTP_PROXY"))
        assertFalse(command.contains("am force-stop"))
    }

    @Test
    fun bootRestorePreservesOfficialVpnForBothModes() {
        val userspace = RootTailscaleCommands.enableBoot(RootTailscaleMode.USERSPACE_SERVE, "roottools-redmi")
        val kernel = RootTailscaleCommands.enableBoot(RootTailscaleMode.KERNEL_TUN, "roottools-redmi")

        assertTrue(userspace.contains("ROOTTOOLS_MODE=USERSPACE_SERVE"))
        assertTrue(userspace.contains("--tun=userspace-networking"))
        assertTrue(kernel.contains("ROOTTOOLS_MODE=KERNEL_TUN"))
        assertTrue(kernel.contains("--tun=tailscale0"))
        assertFalse(userspace.contains("am force-stop"))
        assertFalse(kernel.contains("am force-stop"))
    }

    @Test
    fun bootPolicyIsSyntaxCheckedAndAtomicallyInstalled() {
        val command = RootTailscaleCommands.enableBoot(RootTailscaleMode.USERSPACE_SERVE, "roottools-redmi")

        assertTrue(command.contains("BOOT_NEW=\"${'$'}BOOT_SCRIPT.new\""))
        assertTrue(command.contains("\"${'$'}SHELL_BIN\" -n \"${'$'}BOOT_NEW\""))
        assertTrue(command.contains("mv -f \"${'$'}BOOT_NEW\" \"${'$'}BOOT_SCRIPT\""))
        assertTrue(command.contains(RootTailscaleRuntimeSpec.LEGACY_BOOT_SCRIPT))
        assertTrue(command.contains("LEGACY_BOOT_REVIEW_REQUIRED"))
        assertTrue(command.indexOf("exit 57") < command.indexOf("mkdir -p"))
        assertFalse(command.contains("cat > ${RootTailscaleRuntimeSpec.BOOT_SCRIPT}"))
    }

    @Test
    fun bootDisableRefusesUnreviewedLegacyScriptBeforeAnyRemoval() {
        val command = RootTailscaleCommands.disableBoot()

        assertTrue(command.contains(RootTailscaleRuntimeSpec.BOOT_SCRIPT))
        assertTrue(command.contains(RootTailscaleRuntimeSpec.LEGACY_BOOT_SCRIPT))
        assertTrue(command.contains("LEGACY_BOOT_REVIEW_REQUIRED"))
        assertTrue(command.indexOf("exit 57") < command.indexOf("rm -f"))
        assertFalse(command.contains("rm -f \"${'$'}LEGACY_BOOT\""))
        assertFalse(command.contains("rm -rf"))
    }

    @Test
    fun managedPidReceiptsRejectStaleOrReusedPidsBeforeKill() {
        val command = RootTailscaleCommands.beginAuthentication("roottools-redmi")

        assertTrue(command.contains("/proc/sys/kernel/random/boot_id"))
        assertTrue(command.contains("/proc/${'$'}candidate_pid/stat"))
        assertTrue(command.contains("[ \"${'$'}current_boot\" = \"${'$'}receipt_boot\" ]"))
        assertTrue(command.contains("[ \"${'$'}current_start\" = \"${'$'}receipt_start\" ]"))
        assertTrue(command.contains("[ \"${'$'}candidate_pid\" -gt 1 ]"))
        assertFalse(command.contains("echo ${'$'}! > \"${'$'}RUN/auth.pid\""))
    }

    @Test
    fun successfulAuthenticationDeletesLoginUrlOutputAndBootLogIsBounded() {
        val auth = RootTailscaleCommands.beginAuthentication("roottools-redmi")
        val boot = RootTailscaleCommands.enableBoot(RootTailscaleMode.KERNEL_TUN, "roottools-redmi")

        assertTrue(auth.contains("rm -f \"${'$'}RUN/auth.out\""))
        assertTrue(boot.contains("tail -c 65536"))
        assertTrue(boot.contains("mv -f \"${'$'}RUN/boot.log.new\" \"${'$'}RUN/boot.log\""))
    }

    @Test
    fun disableCleansDaemonAndLegacyOwnedRules() {
        val command = RootTailscaleCommands.disable()

        assertTrue(command.contains("--cleanup"))
        assertTrue(command.contains("table 1099"))
        assertTrue(command.contains("--set-mark 1099"))
        assertFalse(command.contains("kill ${'$'}(cat"))
        assertFalse(command.contains("rm -rf"))
    }

    @Test
    fun legacyScriptWithExtraUserStepsIsPreservedWithoutTouchingManagedBoot() {
        val dir = java.nio.file.Files.createTempDirectory("roottools-legacy-test").toFile()
        try {
            val legacy = java.io.File(dir, "legacy.sh").apply { writeText("BASE=/data/adb/tailscale\n# user-specific startup steps\n") }
            val managed = java.io.File(dir, "managed.sh").apply { writeText("original-managed") }
            val command = RootTailscaleCommands.disableBoot()
                .replace(RootTailscaleRuntimeSpec.LEGACY_BOOT_SCRIPT, legacy.absolutePath)
                .replace(RootTailscaleRuntimeSpec.BOOT_SCRIPT, managed.absolutePath)
            val result = ProcessBuilder("/bin/sh", "-c", command).redirectErrorStream(true).start()
            assertTrue(result.waitFor(5, java.util.concurrent.TimeUnit.SECONDS))
            assertEquals(57, result.exitValue())
            assertTrue(legacy.readText().contains("user-specific startup"))
            assertEquals("original-managed", managed.readText())
        } finally { dir.deleteRecursively() }
    }
}
