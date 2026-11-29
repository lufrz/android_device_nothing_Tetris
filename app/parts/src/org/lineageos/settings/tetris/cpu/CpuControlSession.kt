/* Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.tetris.cpu

import org.lineageos.settings.tetris.consent.PartsControlGate

/** Serialize manual CPU operations and consent cleanup within this process. */
internal object CpuControlSession {
    private val manager = CpuControlManager()

    @Synchronized fun <T> read(block: (CpuControlManager) -> T): T = block(manager)

    @Synchronized fun manual(block: (CpuControlManager) -> CpuResult): CpuResult =
        if (PartsControlGate.allowed) block(manager) else CpuResult(CpuFailure.UNAVAILABLE)

    @Synchronized fun releasePartsOverrides(): CpuResult = manager.releasePartsOverrides()
}
