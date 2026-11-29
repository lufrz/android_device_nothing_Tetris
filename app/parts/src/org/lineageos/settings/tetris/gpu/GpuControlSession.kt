/* Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.tetris.gpu

import org.lineageos.settings.tetris.consent.PartsControlGate

/** Track only manual changes made by this process for consent cleanup. */
internal class GpuControlCoordinator(
    private val manager: GpuControlManager = GpuControlManager(),
) {
    private data class Ownership(val baseline: GpuControlSnapshot, val current: GpuRawControls)
    private var manualOwner: Ownership? = null

    @Synchronized fun snapshot(): GpuControlSnapshot = manager.readControlSnapshot()

    @Synchronized fun <T> manual(block: (GpuControlManager) -> T): T {
        val before = manager.readControlSnapshot()
        val previous = manualOwner?.takeIf { sameControls(before, it.current, it.baseline.operatingPoints) }
        val result = block(manager)
        val after = manager.readControlSnapshot()
        manualOwner = if (result is GpuResult && result.successful && before.controls != null &&
                after.controls != null && before.controls != after.controls)
            Ownership(previous?.baseline ?: before, after.controls)
        else previous
        return result
    }

    @Synchronized fun releasePartsOverrides(): GpuResult {
        val owned = manualOwner ?: return GpuResult()
        val before = manager.readControlSnapshot()
        if (!sameControls(before, owned.current, owned.baseline.operatingPoints)) {
            manualOwner = null
            return GpuResult()
        }
        val target = owned.baseline.controls ?: return GpuResult(GpuFailure.UNAVAILABLE)
        val result = manager.restoreOwned(before, target)
        if (result.successful || result.failure == GpuFailure.CONFLICT) manualOwner = null
        return result
    }

    private fun sameControls(snapshot: GpuControlSnapshot, controls: GpuRawControls, table: Map<Int, Long>) =
        snapshot.controls == controls && snapshot.operatingPoints == table
}

internal object GpuControlSession {
    private val coordinator = GpuControlCoordinator()
    fun snapshot(): GpuControlSnapshot = coordinator.snapshot()
    fun manual(block: (GpuControlManager) -> GpuResult): GpuResult = coordinator.manual {
        if (PartsControlGate.allowed) block(it) else GpuResult(GpuFailure.UNAVAILABLE)
    }
    fun releasePartsOverrides(): GpuResult = coordinator.releasePartsOverrides()
}
