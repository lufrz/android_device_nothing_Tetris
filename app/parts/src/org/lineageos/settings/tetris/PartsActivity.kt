/* SPDX-FileCopyrightText: 2023 The Android Open Source Project
 * SPDX-FileCopyrightText: 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.tetris

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.os.UserHandle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.google.android.material.color.DynamicColors
import org.lineageos.settings.tetris.battery.BatteryScreen
import org.lineageos.settings.tetris.cpu.CpuScreen
import org.lineageos.settings.tetris.display.DisplayScreen
import org.lineageos.settings.tetris.consent.TermsActivity
import org.lineageos.settings.tetris.consent.TermsConsent
import org.lineageos.settings.tetris.gpu.GpuScreen
import org.lineageos.settings.tetris.network.NetworkScreen
import org.lineageos.settings.tetris.memory.MemoryScreen
import org.lineageos.settings.tetris.temperature.TemperatureScreen
import org.lineageos.settings.tetris.ui.TetrisPartsTheme

class PartsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TermsConsent.synchronize(this)
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}

class PartsActivity : ComponentActivity() {
    private var pageLaunchPending = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!requireDeviceOwner() || !requireConsent()) return
        enableEdgeToEdge()
        setContent {
            TetrisPartsTheme {
                PartsHomeScreen(onBack = ::finish) { route ->
                    PartsPage.fromRoute(route)?.let { page ->
                        if (!pageLaunchPending) {
                            pageLaunchPending = true
                            openPage(page)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isFinishing && !requireConsent()) return
        pageLaunchPending = false
    }

    private fun openPage(page: PartsPage) {
        if (!requireConsent()) return
        startActivity(Intent(this, PartsSubActivity::class.java).apply {
            putExtra(EXTRA_PAGE, page.route)
        })
    }
}

/**
 * Like Settings' SubSettings, each page is an Activity in the existing task.
 * There is deliberately no app-wide back callback or Compose navigation transition:
 * Android animates the two windows, including gesture progress, cancel and commit.
 */
class PartsSubActivity : ComponentActivity() {
    private var page: PartsPage? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!requireDeviceOwner() || !requireConsent()) return
        val route = if (savedInstanceState == null) intent.getStringExtra(EXTRA_PAGE)
            else savedInstanceState.getString(EXTRA_PAGE)
        val destination = PartsPage.fromRoute(route) ?: run {
            finish()
            return
        }
        page = destination
        enableEdgeToEdge()
        setContent {
            TetrisPartsTheme {
                when (destination) {
                    PartsPage.NETWORK -> NetworkScreen(::finish)
                    PartsPage.DISPLAY -> DisplayScreen(::finish)
                    PartsPage.CPU -> CpuScreen(::finish)
                    PartsPage.GPU -> GpuScreen(::finish)
                    PartsPage.MEMORY -> MemoryScreen(::finish)
                    PartsPage.BATTERY -> BatteryScreen(::finish)
                    PartsPage.TEMPERATURE -> TemperatureScreen(::finish)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isFinishing && !requireConsent()) return
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(EXTRA_PAGE, page?.route)
        super.onSaveInstanceState(outState)
    }
}

private fun ComponentActivity.requireConsent(): Boolean {
    if (TermsConsent.synchronize(this)) return true
    if (!isFinishing) startActivity(TermsActivity.intent(this, mandatory = false))
    finish()
    return false
}

private fun ComponentActivity.requireDeviceOwner(): Boolean {
    if (UserHandle.myUserId() == UserHandle.USER_SYSTEM) return true
    Toast.makeText(this, R.string.parts_owner_only, Toast.LENGTH_LONG).show()
    finish()
    return false
}

private enum class PartsPage(val route: String) {
    CPU("cpu"), GPU("gpu"), MEMORY("memory"), BATTERY("battery"),
    TEMPERATURE("temperature"), NETWORK("network"), DISPLAY("display");

    companion object {
        fun fromRoute(route: String?): PartsPage? = entries.firstOrNull { it.route == route }
    }
}

private const val EXTRA_PAGE = "org.lineageos.settings.tetris.PAGE"
