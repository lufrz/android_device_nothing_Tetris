/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tetris.consent

import android.os.SystemClock
import android.os.SystemProperties
import org.lineageos.settings.tetris.battery.ChargeBypassSession
import org.lineageos.settings.tetris.cpu.CpuControlSession
import org.lineageos.settings.tetris.display.DisplayRepository
import org.lineageos.settings.tetris.gpu.GpuControlSession
import org.lineageos.settings.tetris.network.TcpControlSession
import org.lineageos.settings.tetris.thermal.ThermalController

/** Worker-thread cleanup. Restore only Parts-owned changes; never disable ordinary phone services. */
internal object PartsFeatureReset {
    @Synchronized fun disable(): List<String> {
        PartsControlGate.allowed = false
        val failed = mutableListOf<String>()
        fun reset(name: String, action: () -> Boolean) {
            if (!runCatching(action).getOrDefault(false)) failed += name
        }
        reset("consent") {
            val cleared = TcpControlSession.clearPendingRequests()
            SystemProperties.set("sys.tetrisparts.consent", "0")
            SystemProperties.get("sys.tetrisparts.consent") == "0" && cleared
        }
        // Revocation itself is immediate. Wait only on this worker for any old
        // property/Binder transaction (including its rollback) before resetting.
        PartsControlGate.awaitPendingMutations()
        reset("display") { DisplayRepository.disableForConsent() }
        reset("charge_bypass") { ChargeBypassSession.manager.disableForConsent() }
        reset("cpu") { CpuControlSession.releasePartsOverrides().successful }
        reset("gpu") { GpuControlSession.releasePartsOverrides().successful }
        reset("tcp") { TcpControlSession.manager.disableForConsent() }
        reset("thermal") { restoreThermal() }
        return failed
    }

    private fun restoreThermal(): Boolean {
        val before = ThermalController.read()
        val requested = SystemProperties.get("sys.tetrisparts.thermal_disabled", "0") == "1"
        if (!requested && before.mode != "disabled" && before.mode != "changing") return true
        ThermalController.request(false)
        val deadline = SystemClock.elapsedRealtime() + 10_000
        do {
            val current = ThermalController.read()
            if (current.resultId != before.resultId && current.mode == "enabled") return true
            if (current.resultId != before.resultId && current.mode != "changing") return false
            Thread.sleep(100)
        } while (SystemClock.elapsedRealtime() < deadline)
        return false
    }
}
