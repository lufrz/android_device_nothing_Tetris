/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.tetris.display

import android.os.SystemProperties
import org.lineageos.settings.tetris.consent.PartsControlGate

fun main() {
    check(!DisplayRepository.isRebootRequired())
    PartsControlGate.allowed = false
    check(DisplayRepository.setLegacyBrightnessCurveEnabled(true).isFailure)
    check(DisplayRepository.setLegacyBrightnessCurveEnabled(false).isFailure)
    check(SystemProperties.values.isEmpty())
    PartsControlGate.allowed = true
    SystemProperties.rejectWrite = true
    check(!DisplayRepository.setLegacyBrightnessCurveEnabled(false).getOrThrow())
    check(!DisplayRepository.isRebootRequired())
    check(DisplayRepository.setLegacyBrightnessCurveEnabled(true).isFailure)
    SystemProperties.rejectWrite = false
    check(DisplayRepository.setLegacyBrightnessCurveEnabled(true).getOrThrow())
    check(SystemProperties.values["persist.tetris.display.legacy_brightness_curve"] == "true")
    check(DisplayRepository.isLegacyBrightnessCurveEnabled())
    check(DisplayRepository.isRebootRequired())

    // Returning to the boot-applied value cancels the pending restart, even after reopening.
    check(!DisplayRepository.setLegacyBrightnessCurveEnabled(false).getOrThrow())
    check(!DisplayRepository.isRebootRequired())
    SystemProperties.rejectWrite = true
    check(!DisplayRepository.setLegacyBrightnessCurveEnabled(false).getOrThrow())
    check(!DisplayRepository.isRebootRequired())
    SystemProperties.rejectWrite = false

    // Simulate booting with the legacy curve active; the inverse change still needs a restart.
    SystemProperties.values["sys.brightness.disable_gamma_conversion"] = "true"
    SystemProperties.values["persist.tetris.display.legacy_brightness_curve"] = "true"
    check(!DisplayRepository.isRebootRequired())
    check(!DisplayRepository.setLegacyBrightnessCurveEnabled(false).getOrThrow())
    check(DisplayRepository.isRebootRequired())
    check(DisplayRepository.setLegacyBrightnessCurveEnabled(true).getOrThrow())
    check(!DisplayRepository.isRebootRequired())
    SystemProperties.rejectWrite = true
    check(!DisplayRepository.disableForConsent())
    SystemProperties.rejectWrite = false
    PartsControlGate.allowed = false
    check(DisplayRepository.disableForConsent())
    check(!DisplayRepository.isLegacyBrightnessCurveEnabled())
    check(DisplayRepository.disableForConsent())
    println("PASS: brightness preference, no-op writes, reboot requirements, consent gate and restoration")
}
