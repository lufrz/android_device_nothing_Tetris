# Tetris Parts

CMF Phone 1 controls under **Settings → System → Tetris Parts**. The interface
now uses Rodin’s Compose components directly: large collapsing headers, grouped
rounded cards, dynamic Settings colours, animated navigation, live metric tiles,
a battery gauge and a RAM usage bar. CPU, GPU, RAM, battery, temperatures,
network and display controls each have their own page.

## Languages and navigation

Language coverage follows the **91 natural locales enabled by this LineageOS
product**, rather than every possible locale understood by Android. The English
base and **85 non-English resource qualifiers** cover those locales; some regional
variants share resources. `res/xml/locales_config.xml` declares the app languages.
Android's three test pseudolocales are excluded from that list.

The English UI has received a wording review, including casing temperature,
RAM actions and controller status labels. Italian resources are retained.
There are 82 newly automatically translated resource sets, plus separately
authored Asturian and Norwegian Nynorsk translations. Selected technical wording received additional
review and corrections. These translations have not received complete
native-speaker review. `tests/check-localizations.py` checks product coverage,
string completeness, formatting placeholders, units, brands and XML structure;
it cannot establish linguistic accuracy. Use `--allow-fallback` to audit existing
translations while explicitly reporting missing strings that Android displays in English.
Its companion
`tests/localization-expectations.json` records the product-to-resource mapping.

Page navigation uses a separate internal **PartsSubActivity**, matching Settings'
**SubSettings** window navigation. Android handles the transition between the
Home and detail windows, including predictive gesture progress, cancellation,
completion and edge direction. Toolbar Back finishes the detail Activity.
The theme uses the framework `Animation.Activity` window style; the manifest
enables predictive back and RTL. There is no NavHost page animation or general
app back callback. The old NavHost default scaled the page to 70% in the centre,
which did not match Settings' native gesture animation.

English temperature labels use **Phone casing** for the external surface. Metric
labels wrap to keep the full description visible with longer text or larger fonts.
Internal `TYPE_SKIN` identifiers and raw sensor names remain unchanged.

## CPU limits that Android cannot replace

The two CPU clusters expose their actual kernel frequency tables. The range
dialog applies both bounds together. On the patched kernel, **Apply and lock**
uses `scaling_locked_limits` to hold that range in the cpufreq policy itself.
Android’s queued QoS requests cannot replace the locked bounds. Releasing the
lock restores the current QoS aggregate. This works after leaving or closing the
app and needs no periodic userspace writer. Reboot releases the locks.

This can bypass software CPU thermal frequency caps even when the separate
thermal switch is off. Hardware/firmware and electrical limits still apply;
this does not add overclock frequencies. Increased heat/power use and damage are
possible when software thermal limits are bypassed.

**The patched `6.1.177-android14-11-lufrz` kernel has been built and imported**
into the ROM's kernel source package with all 481 selected `.ko` files rebuilt
(467 distinct modules; zero retained old modules). Exact symbol CRCs, vermagic
and module dependency metadata passed host checks. The DTB is byte-identical and
the DTBO is unchanged. On an older kernel lacking the interface, the app still
shows “Updated kernel required” and labels ordinary writes as temporary.
See [KERNEL.md](KERNEL.md) for the build recipe, persistent source patches,
image hash, timestamp and compatibility evidence.

CPU0 and at least one core per cluster remain online in the app’s core controls.
Writes are checked and failures attempt rollback. “Restore initial CPU values”
releases locks and restores the ranges/online states first observed by the app
process. The thermal profile has its own restore action.

## GPU frequency control

The GPU page reads the MediaTek GPUFREQ v2 interface in `/proc/gpufreqv2`.
`gpu_working_opp_table` supplies supported frequencies and `gpufreq_status`
supplies the active/idle clock and effective PPM limits. The range dialog offers
both a minimum and a maximum from that actual table, like the CPU dialog.
Equal bounds are also supported. It never edits GPU voltages.

Ranges use the existing `limit_table` interface: only the DEBUG limiter (ID 1)
is changed, with `set 1 <maximum OPP index> <minimum OPP index>`. Frequency scaling
continues inside the interval. An old fixed-frequency selection is released after
the new range is acknowledged. Automatic restoration releases both this limiter
and the old fixed selector, without disabling other controllers. Restoration
remains available if the frequency table cannot be read.

Requested and effective bounds are displayed separately. The manager checks the
DEBUG row, the full limiter table against the driver's priority rules, the reported
PPM bounds and, while active, the current OPP. An updated DEBUG row alone is not
considered proof that a range took effect. Failed transactions attempt rollback
only while the observed settings remain owned; the proc interface does not offer
an atomic compare-and-swap against external writers. Other limiters can narrow
the result or resolve a conflicting range according to driver priorities. A
powered-down GPU shows idle, rather than presenting a stale clock as active.

PowerHAL requests a 700 MHz minimum during interaction, app launch and expensive
rendering through `GpuUiMinFreq`. Launch requests last 1500 ms; rendering follows
the hint's lifetime, and interaction follows the display-idle handler with a
bounded timeout fallback. Each interaction also starts an independent 120 ms GED
hint with a 30% loading threshold for an upshift. The regular loading thresholds
are 52% during interaction, 43% during launch, 47% during expensive rendering and
70% at idle. These requests affect DVFS responsiveness separately from the floor.

The kernel maps 700000 kHz to the lowest supported working
OPP at or above that value, rather than assuming an OPP index or changing the
frequency table. Overlapping hints share one floor; the final release writes
`boost 0`, and PowerHAL
initialization releases any stale UI request, fixed OPP and legacy GED floor.

Interaction restores CPU minimums of 1.7 GHz on the performance cluster and
1.5 GHz on the efficiency cluster. Launch requests 2.0/1.5 GHz for 1500 ms;
expensive rendering requests 1.8/1.2 GHz for the hint's lifetime. All three hints
request 4266000000 from the memory devfreq interface. The custom ADPF profile is
unchanged and continues to adjust CPU uclamp requests independently.

The matching `mtk_gpufreq_wrapper.ko` implements the `boost <kHz>` command in
`/proc/gpufreqv2/limit_table`. It combines the UI request with existing APIBOOST
requests and restores the latest non-UI request on release. A manual DEBUG range
suspends the UI floor before applying the user's limits; returning to automatic
control resumes any UI request still active. PowerHAL does not enter fixed-OPP
mode during launch or write Parts' DEBUG row. This leaves frequency ceilings and
the driver's limiter arbitration in place; it does not fix the GPU at one clock
or change its maximum.
The updated kernel module and powerhint configuration must ship together. Actual
clocks and frame timing still require validation on the phone.

The manual GPU controls in Parts use the existing GPUEB firmware interface.
Their settings are not reapplied at boot. The dialog scrolls its explanation and
controls together for long translations and large fonts. The exact proc node has
a dedicated SELinux label; app code limits writes to DEBUG, while SELinux limits
file access, not individual rows.

## Thermal fix

The old vendor init action referenced the private `init.svc.thermal_core`
property. Lineage rejects that action, so the helper never acknowledged the
request. The exact daemon status property is now exported read-only to the
vendor components that need it; other private init properties remain private.

The backend confirms daemon readiness, applies the real MediaTek
`disable_throttling.conf`, waits for the actual profile, and publishes a fresh
completion counter. The UI shows the actual profile and specific failure reason,
allows another disable attempt, and offers restoration independently. It no
longer forces every unknown/error state into a restore-only dialog. This fix
is independent of CPU locking and does not require the ownership interface.

The thermal override resets at reboot and restores the previously active
profile when switched off. The supplied throttling-disable profile retains
emergency shutdown and hardware protection. Details and protocol assumptions:
[thermal/README.md](thermal/README.md).

## RAM and battery

RAM shows physical memory, swap and read-only zRAM statistics, plus explicit
termination of selected/all eligible cached third-party apps. Foreground,
service, persistent, system, shared-UID and this app’s processes are excluded.
Eligibility is checked again before each request; the report distinguishes
requests from observed termination. Android can restart apps.

Battery shows level, charging state, health, temperature, voltage, current and
charge counter. Unsupported measurements show unavailable, not a made-up zero.
Polling stops while each destination is not resumed.

The Battery page also has an experimental **Charger-powered mode** switch.
It uses only the patched charger's dedicated `charge_bypass` request and versioned
`charge_bypass_status`; it never writes shared charging-enable or power-path
controls. The request and hardware activation are shown separately. Active means
the kernel verified that battery charging and the charge pumps are disabled while
the charger power path remains enabled. The battery stays connected and may
supplement charger power under load. A paused or failed request is never displayed
as verified activation, and an existing request can be switched off even when
telemetry or charger connection is unavailable.

The driver refreshes the allowed input current after fast-charge shutdown so the
phone is not left with the PD stop sequence's 100 mA limit. It retains source,
USB/PD, thermal and known AICL limits without restarting battery charging. If the
input budget cannot be verified or is below the hardware minimum, the request
stays pending and input is suspended until the policy can verify a usable limit.
This does not isolate the battery electrically or guarantee an exact charge level.

The kernel clears the request on unplug and starts with it off after reboot.
Parts stores no preference and runs no service or periodic writer for this feature.
Consent reset releases only this dedicated request; the charger policy decides
whether ordinary charging can resume. `tests/battery/run-tests.sh` checks parsing,
acknowledgement, failed writes, consent races, release and external/kernel updates.
This feature requires matching charger modules from the active `nt_supply` driver,
the Parts APK, and its init/SELinux configuration. Rebuild and verify all consumers
of the charger interfaces together: installing the APK alone cannot add the kernel
control, and mixing old/new charger modules can break their versioned interfaces.
The 12 new strings are currently translated into Italian; other locales use English
fallback. The product-wide localization checker remains unchanged and reports
these gaps alongside the pre-existing audio, network, terms and other gaps.

## Temperatures

The Temperatures page combines the Android thermal service, readable kernel
thermal zones and battery temperature. It preserves sensor names and unavailable
values, distinguishes thermal status from a guessed threshold, and shows recent
readings. Tetris’s HAL exposes its shared SoC maximum under several hardware
labels; those are not independent measurements.

## Integration and validation

The platform-signed system_ext app has a dedicated SELinux domain. CPU sysfs
permissions are scoped to their exact nodes. Only the vendor helper talks to
the thermal daemon. Product dependencies install the permission XML, init files
and helper automatically. The Settings entry remains restricted to system
callers and the primary user. LunarisDolby and the six original README patches
are unchanged.

Hardware volume-key dispatch now has the scoped `media_session_service` lookup
permission required by `PhoneWindow` and `MediaSessionManager`. The previous
policy denied that lookup, exposing a null-service crash path for both volume
keys. `tests/check-volume-key-access.py` checks the compiled policy, including
the denied lookup in the baseline and the new permission without service
registration rights. Both keys still need on-device verification.

Host checks include Compose compilation against Android/AndroidX/SettingsLib;
resource compilation and product-wide locale checks; CPU transaction/lock tests;
GPU OPP parsing, acknowledgement, idle-state, coordinator and exact rollback tests;
temperature conversion/source tests; kernel logic
checks; simulated thermal daemon tests; full current-device SELinux neverallow
checks and init/property access checks. `tests/run-gpu-tests.sh` covers GPU driver
transactions; `tests/check-gpu-access.py` checks the compiled labels, narrow GPU
permissions and preserved system-service access. Runnable tests are under `tests/`.

The full kernel/module build and 495-file import are complete. The imported
kernel embeds epoch `1790624405` (`Mon Sep 28 19:40:05 UTC 2026`) and the actual
build identity `build-user@build-host`. Results are recorded in
`out/kernel-tetris-build/BUILD-REPORT.md`; the previous kernel artifacts are in
`out/codex-build/Tetris/previous-kernel`.

ROM build results and checks of the actual OTA contents are recorded in
`out/codex-build/Tetris/BUILD-REPORT.md`.
No flashing or on-device tests have been performed. Host CRC/vermagic checks do
not certify runtime behavior.

On the phone, check thermal disable/restore/retry and the diagnostic code if it
fails. With the patched kernel, lock a supported range, leave the app, trigger
normal Android performance modes, and verify the bounds remain locked; then
release the lock and reboot. Check back-gesture completion and cancellation from
both edges, tab scroll positions after switching, RTL and translated layouts,
light/dark themes, both volume keys on each page, RAM app termination and battery
measurements. For GPU control, check a supported min/max range while active,
requested versus effective limits, equal bounds, migration from an old fixed
selection, idle display, automatic restoration and reboot behavior. Host fixtures do not replace these device checks.
