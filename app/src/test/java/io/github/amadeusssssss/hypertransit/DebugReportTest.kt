package io.github.amadeusssssss.hypertransit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugReportTest {

    @Test
    fun `resolveActivation distinguishes full active, scopes only, and inactive`() {
        assertEquals(
            DebugReport.ActivationState.ACTIVE_FULL,
            DebugReport.resolveActivation(apiVersion = 102, amapOk = true, sysuiOk = true),
        )
        assertEquals(
            DebugReport.ActivationState.ACTIVE_SCOPES_ONLY,
            DebugReport.resolveActivation(apiVersion = 0, amapOk = true, sysuiOk = true),
        )
        assertEquals(
            DebugReport.ActivationState.INACTIVE,
            DebugReport.resolveActivation(apiVersion = 102, amapOk = false, sysuiOk = true),
        )
        assertEquals(
            DebugReport.ActivationState.INACTIVE,
            DebugReport.resolveActivation(apiVersion = 102, amapOk = true, sysuiOk = false),
        )
        assertEquals(
            DebugReport.ActivationState.INACTIVE,
            DebugReport.resolveActivation(apiVersion = 0, amapOk = false, sysuiOk = false),
        )
    }

    @Test
    fun `buildReport formats all sections and replaces blank responses`() {
        val report = DebugReport.buildReport(
            DebugReport.Snapshot(
                generatedAt = "2026-12-22 17:10:00 +0800",
                moduleVersion = "0.1.4",
                moduleVersionCode = 5,
                packageName = "io.github.amadeusssssss.hypertransit",
                manufacturer = "Xiaomi",
                model = "2512BPNDAC",
                device = "nezha",
                androidRelease = "16",
                sdkInt = 36,
                osVersion = "OS3.0.1",
                buildDisplay = "test-build",
                amapVersion = "17.05.0 (12345)",
                sysuiVersion = "16 (36)",
                hmcVersion = "not installed",
                apiVersion = 0,
                frameworkName = "",
                frameworkVersion = "",
                remotePrefsReady = false,
                prefsSummary = "enabled=true waitCountdown=false",
                sysuiPing = "ok|0.1.4|pid=100",
                sysuiStatus = "focus=ok",
                sysuiLog = "17:00:00.000 I hook ok",
                amapPing = "",
                amapStatus = "",
                amapLog = "",
            )
        )

        assertTrue(report.contains("=== Hyper Transit Island Debug Report ==="))
        assertTrue(report.contains("activation: INACTIVE"))
        assertTrue(report.contains("[Environment]"))
        assertTrue(report.contains("[Installed Packages]"))
        assertTrue(report.contains("amap (com.autonavi.minimap): 17.05.0 (12345)"))
        assertTrue(report.contains("framework: (unbound)"))
        assertTrue(report.contains("17:00:00.000 I hook ok"))
        assertTrue(report.contains("ping: (no response / empty)"))
    }
}
