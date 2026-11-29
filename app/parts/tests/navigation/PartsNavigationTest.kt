// SPDX-License-Identifier: Apache-2.0
package org.lineageos.settings.tetris

import android.content.Intent
import android.os.Bundle
import android.os.UserHandle
import android.widget.Toast
import androidx.activity.ComponentActivity
import org.lineageos.settings.tetris.consent.TermsConsent
import org.lineageos.settings.tetris.consent.TermsActivity

private const val PAGE = "org.lineageos.settings.tetris.PAGE"
private const val PENDING_REVIEW = "pending_review"
private const val proposalKey = "proposal_id"
private val pages = listOf("cpu", "gpu", "memory", "battery", "temperature", "network", "display")
private var cases = 0

private fun test(name: String, body: () -> Unit) {
    UserHandle.currentUser = UserHandle.USER_SYSTEM
    Toast.shown = 0
    ScreenProbe.reset()
    TermsConsent.accepted = true
    try { body() } catch (error: Throwable) { throw AssertionError(name, error) }
    cases++
}
private fun expect(condition: Boolean, detail: String) { check(condition) { detail } }
private fun home(intent: Intent = Intent(), saved: Bundle? = null) = PartsActivity().apply {
    setIntent(intent); performCreate(saved)
    if (finishCount == 0 && launched.isEmpty()) performResume()
    render()
}
private fun child(route: String?, review: String? = null, saved: Bundle? = null) = PartsSubActivity().apply {
    setIntent(Intent().apply { if (route != null) putExtra(PAGE, route); if (review != null) putExtra(proposalKey, review) })
    performCreate(saved)
    if (finishCount == 0) performResume()
    render()
}
private fun request(id: String? = null) = Intent().apply {
    action = "org.lineageos.settings.tetris.OPEN_ADAPTIVE"
    data = "tetris-parts://adaptive/${id ?: "monitor"}"
    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    if (id != null) putExtra(proposalKey, id)
}
private fun ComponentActivity.onlyLaunch(): Intent = launched.single()
private fun assertInternalPage(intent: Intent, page: String, id: String? = null) {
    expect(intent.destination == PartsSubActivity::class.java, "Destination must be the internal page Activity")
    expect(intent.getStringExtra(PAGE) == page, "Wrong page")
    expect(intent.getStringExtra(proposalKey) == id, "Proposal identity changed")
    expect(intent.flags == 0, "Internal page must stay in the existing task")
    expect(intent.action == null && intent.data == null, "External action/URI leaked into internal navigation")
    expect(intent.extraKeys() == setOfNotNull(PAGE, proposalKey.takeIf { id != null }), "Unexpected intent extras")
}

fun main() {
    test("unaccepted owner enters terms without rendering Home") {
        TermsConsent.accepted = false
        val activity = home()
        expect(activity.content == null && activity.finishCount == 1, "Home leaked without consent")
        expect(activity.onlyLaunch().destination == TermsActivity::class.java, "Missing terms gate")
    }
    test("legacy notification cannot bypass terms gate") {
        TermsConsent.accepted = false
        val activity = home(request("pending"))
        expect(activity.content == null && activity.onlyLaunch().destination == TermsActivity::class.java,
            "Legacy notification bypassed consent")
    }
    for (page in pages) test("direct $page entry requires consent") {
        TermsConsent.accepted = false
        val activity = child(page)
        expect(activity.content == null && activity.finishCount == 1, "Subpage leaked without consent")
        expect(activity.onlyLaunch().destination == TermsActivity::class.java, "Missing subpage gate")
    }
    test("resuming an old Activity after consent is revoked rechecks the gate") {
        val activity = home()
        TermsConsent.accepted = false
        activity.performResume()
        expect(activity.finishCount == 1 && activity.onlyLaunch().destination == TermsActivity::class.java,
            "Resumed old page bypassed consent")
    }
    test("ordinary Home opens no child") {
        val activity = home()
        expect(ScreenProbe.page == "home", "Home not rendered")
        expect(activity.launched.isEmpty() && activity.finishCount == 0, "Unexpected navigation")
    }
    test("Home toolbar returns to Settings without opening another page") {
        val activity = home()
        ScreenProbe.back!!()
        expect(activity.finishCount == 1 && activity.launched.isEmpty(), "Toolbar did not finish Home")
    }
    for (page in pages) {
        test("Home launches $page in the current task") {
            val activity = home()
            ScreenProbe.navigate!!(page)
            assertInternalPage(activity.onlyLaunch(), page)
        }
        test("$page renders and its toolbar finishes only that Activity") {
            val activity = child(page)
            expect(ScreenProbe.page == page, "Wrong screen rendered")
            expect(activity.launched.isEmpty(), "Subpage must not launch another Activity")
            ScreenProbe.back!!()
            expect(activity.finishCount == 1, "Toolbar must finish the subpage")
        }
    }
    for (route in listOf("", "other", "adaptive", "cpu/execute")) {
        test("Home ignores unknown route '$route'") {
            val activity = home()
            ScreenProbe.navigate!!(route)
            expect(activity.launched.isEmpty(), "Unknown destination was accepted")
            ScreenProbe.navigate!!("cpu")
            assertInternalPage(activity.onlyLaunch(), "cpu")
        }
    }
    test("missing child route finishes without content") {
        val activity = child(null)
        expect(activity.finishCount == 1 && activity.content == null, "Missing route must not silently open a page")
    }
    test("invalid child route finishes without content") {
        val activity = child("cpu/execute")
        expect(activity.finishCount == 1 && activity.content == null, "Invalid route must not render")
    }
    test("owner restriction applies to Home including notification intents") {
        UserHandle.currentUser = 10
        val activity = home(request("forbidden"))
        expect(activity.finishCount == 1 && activity.content == null && activity.launched.isEmpty(), "Secondary user entered Home")
        expect(Toast.shown == 1, "Owner restriction was not explained")
    }
    test("owner restriction applies independently to internal pages") {
        UserHandle.currentUser = 10
        val activity = child("cpu", "forbidden")
        expect(activity.finishCount == 1 && activity.content == null, "Secondary user entered internal page")
    }
    test("new notification is ignored for a secondary user") {
        val activity = home()
        UserHandle.currentUser = 10
        activity.performNewIntent(request("forbidden"))
        expect(activity.launched.isEmpty(), "New intent bypassed owner restriction")
    }
    test("saved invalid route cannot fall back to a valid Intent route") {
        val saved = Bundle().apply { putString(PAGE, "invalid") }
        val activity = child("cpu", saved = saved)
        expect(activity.finishCount == 1 && activity.content == null, "Corrupt saved route was silently ignored")
    }
    test("saved missing route cannot resurrect an Intent deep link") {
        val activity = child("cpu", "old-A", Bundle())
        expect(activity.finishCount == 1 && activity.content == null, "Missing saved route reprocessed old intent")
    }
    test("rapid Home taps cannot stack multiple pages") {
        val activity = home()
        val navigate = ScreenProbe.navigate!!
        navigate("cpu"); navigate("cpu"); navigate("gpu")
        assertInternalPage(activity.onlyLaunch(), "cpu")
        activity.performPause(); activity.performResume()
        navigate("gpu")
        expect(activity.launched.size == 2, "Launch guard did not reset for the next visit")
        assertInternalPage(activity.launched[1], "gpu")
    }
    test("removed route cannot render a child page") {
        val activity = child("adaptive")
        expect(activity.finishCount == 1 && activity.content == null, "Removed route was accepted")
    }
    test("legacy notification no longer launches a removed feature") {
        val activity = home(request("old"))
        expect(activity.launched.isEmpty() && ScreenProbe.page == "home", "Legacy request opened a page")
    }
    for (page in pages) test("$page survives Activity recreation") {
        val first = child(page)
        val saved = first.performSave()
        ScreenProbe.reset()
        child("other", saved = saved)
        expect(ScreenProbe.page == page, "Saved page was replaced")
    }
    println("Parts native Activity navigation: $cases scenarios PASS")
}
