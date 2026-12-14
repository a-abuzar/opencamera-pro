# Open Camera Pro for Galaxy A35 5G

**Gemini execution guide • Google Antigravity on Windows • Personal APK**

Build a camera for handheld photos of people, streets and indoor movement. Preserve natural color, skin tones, fine textures and highlight detail. Make a sharp, timely capture the first priority in dim light. Keep advanced controls one tap away. Improve video after photography is dependable.

This is a modified edition of Open Camera 1.57 by Mark Harman and contributors, licensed under GPL-3.0-or-later. Keep the [upstream notices](CREDITS.md), [license](LICENSE) and [fork instructions](README.md) intact. The target is one personal A35. Keep the app offline, with no accounts, telemetry, advertising, cloud image processing, root access or private camera APIs.

## Start here

**Owner.** Open this repository in Antigravity, select Gemini 4 Hydrogen Extra High and send the following message. The agent handles the terminal, code, Git, APKs and debugging. You only need to respond to device or account prompts, point the camera at test scenes and judge the photos.

> Read A35_PRO_MASTER_PLAN.md and execute it as lead developer. Check the live checkpoint against Git, start at the first unfinished task and continue through verified tasks without waiting for routine approval. Use my selected Gemini model, delegate small independent tasks when useful and keep the phone and Git operations under your control. Push small tested commits to the work branch and merge only passing milestones into main. Protect my existing apps, media and credentials. Report what you actually tested. Before stopping, update the checkpoint and tell me the next exact action in plain language.

**Resume after a quota or context limit.** Send this in a fresh conversation.

> Resume A35_PRO_MASTER_PLAN.md. Read the checkpoint, operating rules and current phase. Reconcile them with the actual branch, diff, recent commits and test evidence. Continue from the first unverified step. Preserve all work in progress.

## Live checkpoint

Only the lead edits this section and the task checkboxes. Keep it short. Update it in every task commit. The results below describe the unmodified starting point.

| Field | Current value |
|---|---|
| Phase / next task | 02 / 02c — run capabilities screen & `A35SmokeTest` on Galaxy A35 USB |
| Work branch | `codex/a35-02-capabilities` from `main` (`2255834a`) |
| Last verified source | `6cbcd4e1` (`02c` PC pass + CI `49255399319` on `codex/a35-02-capabilities`, from `main` `2255834a`) |
| Completed Pro tasks | 00a–00c (merged to `main`), 01a–01d (merged to `main`), 02a (PC & CI passed; A35 pending 02c), 02b (PC & CI passed) |
| PC evidence, 2026-12-14 | 02c PC & review refinements passed: 46/46 unit tests (`28 UnitTest` + `4 StorageIsolationTest` + `6 CapabilityDiscoveryTest` + `6 CapabilityResolverTest` + `2 CapabilityReportTest`), 5/5 Python tests, `:app:assembleDebug` + `:app:assembleDebugAndroidTest`, `aapt` verified `com.aabuzar.opencamerapro.debug` & `.test`, lint 745 vs 745 against `main` (`2255834a`, 0 regressions); independent pre-device review PASS (`6cbcd4e1`) |
| A35 evidence | `SM-A356E` (Android 17, SDK 37): `Pro Test` & `.test` Phase 01 `A35SmokeTest` 2/2 passed; USB currently disconnected for `02c` device run |
| Blockers / unfinished changes | `02c` awaiting USB attachment of Galaxy A35 (`adb devices -l` empty); `[ ] 02c` stays pending & `codex/a35-02-capabilities` stays unmerged until A35 verification |
| Decisions to retain | Natural by default, handheld Motion and Night separate, compact Pro strip, Classic fallback, personal signed release |
| Next owner action | Reconnect the Galaxy A35 over USB with USB debugging enabled and point it at a non-sensitive scene so I can install updated `Pro Test`, run `A35SmokeTest` (`test01`–`test03`), inspect Settings -> `Device capabilities` -> Export local report, and record the usable lens list & conservative default profile (next command: `adb devices -l`, package/hash check, `adb -s $serial install -r -t`, `am instrument ... A35SmokeTest`) |

## Operating rules for Gemini

1. Read this guide once. On subsequent sessions read the checkpoint, these rules, the relevant task and its referenced checks. Search for specific symbols before opening large files. Avoid putting entire source files, build logs or binary data into agent conversations.
2. Work in phase order. Each checkbox is a separate task. Its phase identifies the code to inspect. Its **Verify** clause and the shared checks define completion. Use the ID in the commit body. Split a large change into smaller tested commits and track the remaining part in the checkpoint.
3. Start each task by identifying the existing behavior, smallest change and failing test or reproducible baseline. Write the change, test it, review the diff, then update progress. Keep code consistent with nearby Java/XML. Avoid unrelated rewrites, dependency upgrades and formatting churn.
4. Use one lead and at most two concurrent workers. Assign camera, imaging, UI, testing or independent review roles as needed. Give each worker the task ID, baseline commit, relevant symbols, owned files, exclusions, required checks and desired result. Require a short summary of changes, tests, failures and risks. Use the same selected model or run sequentially if delegation is unavailable.
5. Only one writer may own a file at a time. Isolate parallel edits in separate branches/worktrees. Integrate shared camera, preference and activity changes serially. Only the lead uses the phone, edits this guide, manages remotes or merges. Re-run checks on the integrated result.
6. Mark a task complete only with evidence. Use **PC passed**, **A35 passed**, **blocked**, **failed** or **unsupported with evidence** in the checkpoint. For hardware-dependent features, a tested fallback plus proof of unavailability can finish the task. Missing access or an unexecuted test remains pending. Never waive a required test to get a green build.
7. If blocked, keep working on independent tests, fixtures or review. Leave dependent features off and the milestone unmerged. Record the failing step, attempted fixes, branch, next command and any single action needed from the owner. On a quota warning, checkpoint before starting another edit. Recover an interrupted task with `git status`, `git diff` and `git log` before editing.
8. Maintain a concise, sanitized evidence summary per milestone in its commit or merge message. Keep raw reports, media and device logs local and outside Git. Include the previous verified commit in this file and use Git history to locate the commit containing the latest checkbox. Never attempt to embed a commit's own hash in itself.

### Git and integration

- Confirm `origin` is [a-abuzar/opencamera-pro](https://github.com/a-abuzar/opencamera-pro). Read `git status --short --branch` and `git remote -v`. Fetch `origin` and fast-forward a clean `main` only. Preserve unrelated edits. If this new guide is untracked, carry it onto the first work branch and commit it there. Never overwrite another copy.
- Keep `master` and `upstream` untouched. Use `codex/a35-<phase>-<topic>` branches from the latest passing `main`. At session start check local and remote work branches and recent merges for a newer checkpoint. Resume unfinished work on its branch before creating a new one. Avoid overlapping integrations.
- Stage exact paths. Review `git diff --cached` and `git diff --cached --check`. Commit one tested change at a time using Conventional Commits, for example `feat(camera): validate each lens before switching` or `test(photo): check captured exposure metadata`. Push after each successful task using `git push -u origin HEAD` on the work branch. Confirm the remote branch contains the commit.
- For a passing milestone, perform independent review, check CI and required device evidence, integrate with current `main`, recheck, then merge and push `main`. Respect branch protections and required reviews. If a pull request is required, open it as a draft and mark it ready after checks pass. Preserve the tested commit history.
- Never force-push, reset away work, bypass protection, or publish APKs, keys, credentials, private media, diagnostics or machine-specific paths. If authentication or review blocks publishing, record the local commits and exact remote status. Do not report them as pushed.
- Revert a faulty shared change with a focused revert commit and a regression test. For an unproven feature, retain a local off switch and the last known working capture path.

## Engineering map

Keep the current Java, Android Views, XML and Gradle project. Paths below are relative to [the main Java package](app/src/main/java/net/sourceforge/opencamera/). Keep the Camera1 fallback and check Android API levels down to minSdk 23. All new interfaces are internal.

| Area | Existing code to inspect | Contract |
|---|---|---|
| Discovery | `cameracontroller/CameraControllerManager2`, `CameraController2.getCameraFeatures`, `CameraController.CameraFeatures` | Read capabilities for each opened camera. Map framework string IDs to app indices only at the boundary |
| Capture | `preview/Preview`, `preview/ApplicationInterface`, `MyApplicationInterface`, `Camera2Settings` | Keep capture requests, applied values and visible controls synchronized |
| Selection | `MultiCamHandler`, `MainActivity.userSwitchToCamera`, `Preview.setCamera` | Distinguish openable logical cameras, selectable physical streams and digital zoom |
| UI | `MainActivity`, `ui/MainUI`, `PopupView`, `OnScreenIcons`, `DrawPreview`, `ManualSeekbars`, `HorizontalWheelView` | Adapt existing views, orientation, immersive mode and recording visibility |
| Photos | `ImageSaver`, `HDRProcessor`, `PostProcessing`, `ExifHandler`, `StorageUtils` | Preserve save queue limits, lifecycle, metadata, original files and storage destinations |
| Video and sensors | `preview/VideoQualityHandler`, `VideoProfile`, `GyroSensor`, `MainActivity.initGyroSensors` | Validate recording profiles. Release listeners on pause and avoid conflicts with panorama |
| Preferences | `PreferenceKeys`, `MyApplicationInterface`, `SettingsManager` | Keep preset recall separate from backup restore, which clears preferences and restarts the app |

**Capability policy.** Build a small immutable snapshot from existing camera features and public Camera2 data. A pure Java resolver takes the active lens, requested mode, settings and snapshot. It returns usable settings, disabled controls with reasons and a fallback when needed. Use it from the UI, preset recall and capture setup. Validate again after opening or switching. Track advertised, app-allowed, tested and failed combinations separately. Invalidate local verification after firmware or relevant pipeline changes. Transient camera-busy or permission errors are retryable.

**Preserve Samsung safeguards.** Keep the production fast-burst restriction for HDR and exposure bracketing, `CameraController2.adjustPreviewToStill`, preview exposure limits, memory and resolution caps, extension exclusions and the existing separation of electronic and optical stabilization. Preserve the blocked vendor HDR extension. Open Camera's own HDR is a separate feature. Never hard-code lens numbers or assume a firmware update exposes a feature.

**Evidence before promotion.** Samsung lists a 50 MP stabilized main camera, 8 MP ultrawide, 5 MP macro and 13 MP front camera. These are investigation targets. Only expose verified combinations through the new shortcuts. Never label upscaled output as 50 MP or a crop as an optical lens. Keep existing advanced settings reachable where safe. Use [Samsung's specifications](https://news.samsung.com/in/samsung-launches-galaxy-a55-5g-and-galaxy-a35-5g-with-flagship-like-camera-innovations-and-samsung-knox-vault-protection), [Camera2 characteristics](https://developer.android.com/reference/android/hardware/camera2/CameraCharacteristics), [capture controls](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest) and [stream combinations](https://developer.android.com/media/camera/camera2/multiple-camera-streams-simultaneously) as references.

## Task list

Each numbered phase is a merge milestone. Unless explicitly independent, start with the previous phase verified. Combine the checks below with the [verification procedures](#verification-procedures). Keep a usable build at every milestone.

### 00 — Reproduce the starting point

- [x] **00a · Establish the baseline.** Check the fork and branch, preserve this file and run the Windows build below on the unmodified app. **Verify** the APK identities, unit test counts and lint differences against the starting report. Resolve any reproducible build failure before feature work. Do not install either baseline APK.
- [x] **00b · Make regressions visible.** Add a GitHub Actions workflow for pushes to work branches and pull requests into `main`. Use JDK 17, SDK 36, build tools 35.0.1, the wrapper and both test compilations. Check new lint findings by stable issue ID, relative path and normalized message or source context, preserving duplicate counts. **Verify** a clean checkout passes and a temporary new issue fails comparison. Keep existing findings visible. Never suppress whole lint categories.
- [x] **00c · Map inherited risks.** Review the two `WrongThread` findings in `Preview.RefreshPreviewBitmapTask`, three quick-settings tile deprecations and existing translation gaps. **Verify** Android 14+ tile calls remain guarded, document where the preview reads occur and assign their repair to 04d. Keep translation work scoped to affected resources.

### 01 — Protect the owner's installation and media

- [x] **01a · Isolate packages.** In `app/build.gradle` use release ID `com.aabuzar.opencamerapro` and debug suffix `.debug`. Remove the fixed upstream test ID so Android derives `com.aabuzar.opencamerapro.debug.test`. Retain `net.sourceforge.opencamera` as Java namespace. **Verify** fresh manifests for both variants and the exact test target. Stop if any installable ID collides with upstream.
- [x] **01b · Give the fork its own identity.** Use “Open Camera Pro” and a distinct “Pro Test” debug label and icon. Update localized branding, About, privacy, licenses and help targets with accurate derivative notices. Fix package targets in `xml-v25/shortcuts.xml` and `xml/preferences_sub_remote_ctrl.xml` for each variant, plus legacy `MainActivityTest`. Preserve Java target class names. **Verify** targets in packaged manifests and compiled resources on the PC. Exercise shortcuts, tiles, widget, remote settings and capture intents during 01d.
- [x] **01c · Isolate storage.** Set consistent defaults in `StorageUtils` and the save-location preference. Use `DCIM/OpenCameraPro` for personal captures and `DCIM/OpenCameraProTest/<run-id>` for test runs. Preserve user-chosen locations and scoped storage. **Verify** with fixtures that cleanup cannot delete any URI outside the current run, even for duplicate filenames.
- [x] **01d · Build safe phone tests.** Add standalone `net.sourceforge.opencamera.A35SmokeTest` under `androidTest` using AndroidJUnitRunner. Avoid inherited test setup and any blanket deletion. **Verify** the package and storage protections from 01a–c first. On USB, run their deferred checks and a normal-launch, save, reopen and orientation smoke test. Capture reference measurements with the otherwise unchanged engine for later comparisons.

### 02 — Discover this A35

- [x] **02a · Enumerate capabilities.** Extend existing discovery after permission grant. Record model, Android version, firmware build, backend, facing, logical and physical IDs, focal lengths, sensor size, zoom ranges, output sizes and formats, AE/AF/AWB controls, flash, stabilization, extensions, encoder profiles, available motion sensors and audio inputs. **Verify** null, limited, disconnected and permission-denied cases with fixtures. Never request microphone permission solely for discovery.
- [x] **02b · Build the resolver.** Implement the capability policy above, including support reasons and an action to return to safe Auto. Unit-test manual exposure, RAW, JPEG_R, burst, maximum resolution, physical streams, high-speed video and extension exclusions. **Verify** a mode switch cannot retain an incompatible request.
- [ ] **02c · Generate a local report.** Add a read-only capabilities screen with explicit local export. Distinguish advertised support from successful, failed and pending captures. Exclude device serials, personal paths, GPS and media. **Verify** on the actual A35 using a normal launch and the debug test. Record the usable lens list and conservative default profile. Never commit the raw report.

### 03 — Reliable lenses and capture

- [ ] **03a · Select lenses honestly.** Use `MultiCamHandler` and the existing switch path. Identify lenses using reported optics and a framing check. Show verified ultrawide or macro controls only when independently usable. A logical zoom ratio remains a zoom control unless lens switching is confirmed. **Verify** front/rear, fixed-focus, unavailable lens and rapid switching with no stale controls.
- [ ] **03b · Recover failed sessions.** Serialize reconfiguration, discard callbacks from previous sessions, restore the last working lens and settings once on failure, then offer an explicit retry. Keep busy, denied and unsupported cases distinct. **Verify** permission loss, rotation, interruption and failed session creation without retry loops or a black preview.
- [ ] **03c · Protect saves.** Honor `ImageSaver` backpressure, show processing status and report real write failures. Preserve successful files if a paired save partly fails. **Verify** low space and I/O errors with simulated failures, rapid captures and backgrounding during save. Never fill the owner's phone to test storage.

### 04 — Clean viewfinder and controls

**Layout brief.** Use black surfaces, white text, amber active controls, subtle haptics and clear labels. Protect the composition area. The collapsed screen should remain immediately shootable.

```text
 Flash       Format      Timer       Settings
 ┌─────────────────────────────────────────┐
 │                                         │
 │             Live viewfinder             │
 │              Tap to focus               │
 │                                         │
 └─────────────────────────────────────────┘
       Verified lens and zoom controls
     ISO    Shutter    EV    WB    Focus
        Night    Photo    Video    More
    Gallery         Shutter          Flip
```

- [ ] **04a · Introduce the layout.** Add a Clean/Classic switch using existing XML views and `MainUI.layoutUI`. Preserve preview scaling, rotation, insets, handedness, immersive mode and accessibility. **Verify** both landscape directions and portrait, including the camera cutout. Keep Classic available for immediate recovery.
- [ ] **04b · Implement the strip.** Show compact current values. Tap a value for one precision wheel with Auto/reset. Swipe up or tap More for tools and presets. Keep the shutter reachable. Back closes the active drawer first. **Verify** touch focus, pinch zoom, gallery, volume shutter and recording controls still work. Use at least 48 dp touch targets, scalable text, TalkBack labels and non-color state cues.
- [ ] **04c · Simplify navigation.** Hide pending choices until their tasks pass. Back Natural with the existing Standard capture until 06b. Photo opens Natural. Put Motion and Max Detail in Photo's quick choices, Night opens Handheld, and Tripod is an explicit option. Put advanced tools and full settings under More. **Verify** users can restore Auto in one tap and controls remain accurate after switching lenses or returning from Settings.
- [ ] **04d · Make overlay processing safe.** Fix the two off-thread `TextureView.getBitmap` calls for preview and pre-shots. Confine view access to its owning thread, throttle reads, cancel stale work and keep pixel processing off the UI thread. **Verify** both lint findings disappear, overlays and pre-shots survive lifecycle changes and preview responsiveness meets the performance checks. Enable Clean by default after device checks.

### 05 — Manual photography

- [ ] **05a · Exposure.** Reuse `MainUI.setupExposureUI`, `ManualSeekbars` and `Camera2Settings.setAEMode`. Offer Auto with EV and AE lock, then linked manual ISO and shutter seeded from a recent exposure. Hide unsupported ranges. **Verify** low, middle and high settings against actual still capture results and saved EXIF. Preview time may be capped. Reset must restore metering and compatible flash behavior.
- [ ] **05b · Focus and color.** Support tap focus, AF lock, manual distance with magnification, AWB lock and Kelvin where available. Show fixed focus accurately. **Verify** near/far targets, indoor/daylight changes, capability loss and a return to Auto without stale locks. Disable incompatible assist zoom while recording.
- [ ] **05c · Shooting aids.** Expose existing histogram, zebras, peaking, level, grids and clipping indicators through Tools. Add a local last-shot details view with actual dimensions, ISO, exposure time and available lens data. **Verify** overlays are optional, unburned into output and responsive. Mark absent metadata as unavailable.

### 06 — Natural color and detail

- [ ] **06a · Establish a comparison set.** Run the matched-scene protocol below. Record saved dimensions, file size, exposure, processing latency and visible flaws. **Verify** a comparable baseline exists before changing any processing default.
- [ ] **06b · Tune Natural.** Start with Standard single-frame JPEG at a verified native 4:3 size, AE, AWB, optical stabilization where available and continuous-picture AF or tap focus. Keep vendor edge and noise defaults initially. Compare JPEG quality, edge and denoise choices one at a time. Avoid unnecessary decoding, re-encoding, sharpening, beauty filters and saturation boosts. **Verify** a repeatable improvement before changing defaults. Revert to baseline settings for ties.
- [ ] **06c · Protect originals.** Add a switch to retain the original alongside experimental processing when original bytes are available. Represent both files and failures honestly. **Verify** metadata, orientation, timestamps, color handling, storage use and recovery if processing fails. Keep experiments off by default.

### 07 — Motion and handheld low light

- [ ] **07a · Motion.** Start with single-frame capture and continuous focus. Test 1/125 s for walking people and 1/250 s for faster movement. Use native shutter priority only when the public API, lens and actual captures verify it. Otherwise offer a clearly labeled metered manual pair when supported. From fresh settled AE, shorten only slow exposures and estimate ISO as `metered ISO × metered time / target time`. Reject stale readings and out-of-range estimates. Provide re-meter and Auto. **Verify** moving text, indoor light flicker, skin and dark scenes. Use Auto with a blur warning if the estimate is unreliable.
- [ ] **07b · Steadiness hints.** Use lifecycle-scoped gyro readings to indicate camera shake and actual exposure time for a slow-shutter hint. Do not infer subject movement from the gyro. **Verify** no shutter delay, no competing panorama recording, clean pause/resume and a usable experience without sensors.
- [ ] **07c · Night Handheld.** Compare Standard, normal multi-frame noise reduction and the public X-Night extension separately when supported. Prefer a tested fast single shot for movement. Offer a steadier option for static scenes only if it wins the comparison. Indicate long processing and possible resolution loss. **Verify** no ghosted faces or unexpected downsampling in the default motion path. If no enhancement wins, keep the proven single-frame path and explain the limitation.

### 08 — Advanced photography

- [ ] **08a · Max Detail.** Evaluate ordinary and high-resolution JPEG outputs first. If advertised, prototype maximum-resolution pixel mode as a separate JPEG-only session with compatible streams and capture coordinates. **Verify** decoded dimensions, real added detail, memory and return to preview. Offer the largest proven useful output with its actual megapixels. Disable the experiment if unverified.
- [ ] **08b · RAW plus JPEG.** Reuse `isRawAllowed` and DNG handling. Check RAW_SENSOR sizes, session combinations and free space. **Verify** both files open, dimensions and metadata are plausible and a partial failure is visible. Never fabricate RAW from JPEG.
- [ ] **08c · HDR and brackets.** Expose existing HDR, DRO, exposure and focus sequences under More. Keep memory and mode limits. **Verify** distinct exposure or focus steps, order, cancellation and restoration on a normal Samsung launch. Warn about movement before multi-frame capture.
- [ ] **08d · Macro and Night Tripod.** Use an accessible macro lens or clearly labeled close-focus assistance on the main lens. Offer a timer, supported long exposures and existing low-light noise reduction as distinct tripod options. **Verify** near-focus detail, preview recovery, actual capture time and any reduced resolution. Never silently combine incompatible modes.

### 09 — Personal presets

- [ ] **09a · Save and recall C1–C3.** Store versioned, local shooting values for a lens and photo/video mode. Validate the entire preset before applying it once. On incompatibility explain the conflict and preserve the current setup. Exclude storage, permissions, location, privacy and unrelated preferences. **Verify** process restart, changed firmware capabilities, malformed values, overwrite confirmation and reset. Never call `SettingsManager.loadSettings` to recall a preset.
- [ ] **09b · Organize settings.** Allow quick-tool selection and optional immersive view. Group full settings by Photo, Video, Controls, Display and Storage. Offer adaptive preview brightness only as an opt-in, app-window-only adjustment where sensor support exists. **Verify** rotation, accessibility, restoration on exit and Classic fallback.

### 10 — Video after photography

- [ ] **10a · Validate recording profiles.** In `VideoQualityHandler` and `Preview.getVideoProfile` check lens, resolution, capture rate, playback rate, codec, bitrate and stabilization together. Replace the unsupported-size log-and-continue case with a visible supported choice before recording. **Verify** 1080p and 4K/30 when exposed, unsupported combinations and high-speed restrictions. Inspect saved tracks, timestamps and actual dimensions.
- [ ] **10b · Add accessible video controls.** Surface valid manual exposure, focus, audio meters, input selection, existing log profiles, composition guides, slow motion and time lapse. Preserve restrictions on audio, stabilization and manual ISO. **Verify** microphone denial, muted capture, interruption, duration, playback and audio sync. Show active settings accurately.
- [ ] **10c · Protect long recordings.** Add storage, duration and supported thermal warnings. Finalize playable output safely on a stop or recoverable error. **Verify** with simulated warnings and a real sustained recording. Never override device thermal protection.

### 11 — Performance and regression

- [ ] **11a · Measure and optimize.** Compare cold start, first preview, shutter response, save completion, panning smoothness, memory, thermal state and battery against 01d. Profile the slowest verified path first. **Verify** the performance limits below with overlays on and off. Keep experimental processing optional.
- [ ] **11b · Run the full A35 acceptance matrix.** Run on the integrated debug build using isolated tests and ordinary launch. Signed-release verification follows in 12b. Record counts by feature, executed tests, skips, failures and severity. Fix reproducible defects in focused commits with regression tests and repeat affected checks. **Verify** no open release blockers.

### 12 — Personal release

- [ ] **12a · Sign privately.** Build a non-debuggable release with a monotonically increasing version code and a stable owner-controlled signing key stored outside the repository. Use local secure credential input and a private backup. Do not print secrets or send them in chat. **Verify** signing with the SDK's `apksigner verify --verbose`, package ID, permissions, version, SHA-256 and licensing. Keep `MyDebug.LOG` false.
- [ ] **12b · Verify installation and recovery.** Test a clean Pro install and an in-place, same-key update with a harmless test preset. On the signed build, repeat normal launch, permissions, lens switching, photo modes, gallery, sharing, recording and recovery checks, plus any path that differs from debug. For rollback, rebuild the previous known-good source with a higher version code and the same signing key. **Verify** settings, photos and the original Open Camera app remain intact. Never auto-uninstall to resolve a conflict.
- [ ] **12c · Hand over.** Give the owner local paths to the signed personal APK, separately labeled debug APK, local capability report, test summary, known limitations, quick-start photography guide and recovery instructions. Include the tested Git revision and remote merge status. **Verify** the owner can choose Natural, Motion, Night, manual controls and Auto without developer tools. Keep releases private.

## Verification procedures

### Windows build and lint

Run from the repository root in PowerShell. These are the SDK and cache locations verified on this PC. Use the installed JDK 17 and Gradle 8.13 wrapper. Keep environment overrides in the shell session. Start a fresh build after a branch switch or a failed build. Never install leftover APKs from a failed invocation.

```powershell
$env:ANDROID_HOME = Join-Path $HOME 'android-sdk'
$env:GRADLE_USER_HOME = Join-Path $HOME '.gradle'
if (!(Test-Path "$env:ANDROID_HOME\platforms\android-36\android.jar")) { throw 'Check Android SDK 36' }
java -version
.\gradlew.bat --console=plain :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug
if ($LASTEXITCODE -ne 0) { throw 'Build or tests failed' }
[xml]$lintReport = Get-Content -Raw -LiteralPath 'app/build/reports/lint-results-debug.xml'
$lintReport.issues.issue | Group-Object severity,id | Sort-Object Count -Descending | Format-Table Count,Name
```

- **Every change.** Run the smallest relevant unit tests and compile the affected variant. For documentation, check paths, commands, formatting and task status. Compare output with the current baseline. Keep 00a–01c PC-only. Complete their deferred device checks in 01d before merging phase 01. From 01d onward, run relevant A35 checks before marking any device-facing task complete.
- **Before merging.** Run the full command above and CI, review the actual unit-test XML under `app/build/test-results/testDebugUnitTest` and compare lint issues. The inherited `abortOnError false` setting means build success alone does not certify lint. Baseline errors comprise 643 missing translations, three deprecated tile calls and two preview thread violations. Fix new errors and warnings. Track pre-existing debt separately. Keep the full reports out of Git.
- **Before release.** Also run `.\gradlew.bat :app:assembleRelease :app:lintRelease` with private signing configured. Review the release reports separately. Verify the exact signed artifact being handed over. Rerun affected checks after any change.

### USB and test isolation

The lead tells the owner when to connect the unlocked A35 by USB, approve this computer for debugging, point at a non-sensitive test scene and grant the minimum requested permissions. Use `adb devices -l` locally, select the authorized A35, set `$serial` in the current shell and specify it on every device command. Never include the serial in project files. If the device is offline, ambiguous or unauthorized, stop device operations and continue independent PC checks.

**Mandatory package check before installation.** Run after a successful fresh build. At 00a this must reject the original IDs. At 01a onward it must pass. Do not change expected IDs to make a mismatch pass.

```powershell
$verifiedApks = $null
$aapt = Join-Path $env:ANDROID_HOME 'build-tools\35.0.1\aapt.exe'
$debugApk = 'app\build\outputs\apk\debug\app-debug.apk'
$testApk = 'app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk'
$debugId = 'com.aabuzar.opencamerapro.debug'
$testId = 'com.aabuzar.opencamerapro.debug.test'
if (!(Test-Path $aapt) -or !(Test-Path $debugApk) -or !(Test-Path $testApk)) { throw 'Missing SDK tool or APK' }
foreach ($pair in @(@($debugApk,$debugId), @($testApk,$testId))) {
    $info = & $aapt dump badging $pair[0]
    if ($LASTEXITCODE -ne 0 -or !($info -cmatch ("^package: name='" + [regex]::Escape($pair[1]) + "'"))) {
        throw 'Unexpected APK identity. Do not install.'
    }
}
$manifest = & $aapt dump xmltree $testApk AndroidManifest.xml
if ($LASTEXITCODE -ne 0 -or !($manifest -cmatch ('android:targetPackage[^=]*="' + [regex]::Escape($debugId) + '"'))) {
    throw 'Unexpected instrumentation target. Do not install.'
}
$verifiedApks = @{}
foreach ($file in @($debugApk,$testApk)) {
    $verifiedApks[$file] = (Get-FileHash -LiteralPath $file -Algorithm SHA256 -ErrorAction Stop).Hash
}
```

**Installation starts at 01d.** After implementing isolated storage and the smoke harness, repeat the package check above in the same PowerShell session. Confirm the two debug IDs are absent or belong to this fork with matching signing certificates. If a check fails, stop before any device write. Confirm the selected device matches the owner's A35. Never grant all permissions, clear app data, uninstall existing apps, disable phone protections or overwrite an unknown installation.

```powershell
if ([string]::IsNullOrWhiteSpace($serial)) { throw 'Select the authorized A35 first' }
if (!$verifiedApks -or $verifiedApks.Count -ne 2) { throw 'Check both packages first' }
foreach ($file in @($debugApk,$testApk)) {
    $actualHash = (Get-FileHash -LiteralPath $file -Algorithm SHA256 -ErrorAction Stop).Hash
    if (!$actualHash -or $actualHash -ne $verifiedApks[$file]) { throw 'Recheck changed APKs' }
}
$deviceState = adb -s $serial get-state
if ($LASTEXITCODE -ne 0 -or $deviceState -ne 'device') { throw 'A35 is not authorized and online' }
foreach ($apk in @($debugApk,$testApk)) {
    $installResult = adb -s $serial install -r -t $apk
    if ($LASTEXITCODE -ne 0 -or !($installResult -match '^Success\s*$')) { throw 'Check install failure before continuing' }
}
adb -s $serial shell pm list instrumentation
```

Check the installed runner is `androidx.test.runner.AndroidJUnitRunner` under `com.aabuzar.opencamerapro.debug.test` targeting `com.aabuzar.opencamerapro.debug`. Run only the reviewed standalone smoke class and explicitly named, similarly isolated tests.

```powershell
if ([string]::IsNullOrWhiteSpace($serial)) { throw 'Select the authorized A35 first' }
adb -s $serial shell am instrument -w -r -e class net.sourceforge.opencamera.A35SmokeTest com.aabuzar.opencamerapro.debug.test/androidx.test.runner.AndroidJUnitRunner
```

- Confirm the intended test names actually ran with assertions, check runner output for failures and record executed, failed and skipped counts. Assert `Preview.usingCamera2API()` before counting Camera2 checks. Record support gaps explicitly. Also launch normally without `test_project` to exercise Samsung production behavior, including HDR and bracketing.
- Never run the entire `connectedAndroidTest` suite on this personal phone. Existing `TestUtils.initTest` clears preferences, the suite defaults to Camera1 and `saveBitmapCore` can delete existing media by display name. Read old tests for examples only. Use a disposable device for legacy or destructive suites.
- Use only run-owned test outputs and explicit created URIs. Preserve all other files, including reference photos. Simulate low storage, exceptions and thermal warnings with local fakes. Keep any screens or test photos containing people private. Ask the owner to compare them locally. Do not upload them to agents or remote services.

### Matched-scene photo comparisons

Use Samsung Camera and the original Open Camera as references where already available. Retain the 01d measurements and private reference captures. For live comparisons, keep a debug-only switch between the unchanged Standard path and the candidate settings in the same build. State any missing reference or change in conditions. Never alternate APK downgrades, reinstall the baseline over the candidate or install an upstream-ID build.

1. On the same A35, match lens, framing, lighting, aspect ratio and subject distance. Alternate the baseline and candidate for at least five pairs per scene. Use a moving printed target under indoor lighting, daylight fabric or foliage, a consenting person's skin tones, a backlit object, dim stationary texture and a handheld street scene. Avoid identifiable bystanders.
2. Compare saved files at the same display size and inspect matching crops at 100%. Record dimensions, EXIF ISO/time if available, file size, sharp shots out of five, missed captures, median shutter-to-save time and time until ready again. Rate natural color, texture, clipping, blur, halos, banding, ghosting and noise. Use owner feedback for subjective color and skin tone.
3. For Motion count legible moving targets. For Night inspect texture, doubled edges and processing delay. For Max Detail require genuinely resolved texture. Repeat the winning comparison on a second set. Promote a new default only for a repeatable gain with no lost shots or significant regression in color, detail, motion or responsiveness. If results are mixed, preserve the existing default and document the tradeoff.

### A35 release acceptance

In 11b run the matrix against the integrated debug build. In 12b repeat the signed-release subset defined there before declaring the final result. Record build ID, Android version and actual counts locally. Report the sanitized result to the owner.

| Check | Pass condition |
|---|---|
| Natural photo run | 100 consecutive shutter presses accepted when ready, 100 distinct readable files, correct orientation, no stalled queue |
| Camera selection | 50 switches across usable lenses including front and rear, no stuck preview, incorrect label or stale settings |
| Lifecycle | 30 background/resume cycles including active saves, gallery return, lock/unlock and rotation. No crash, lost save or leaked camera |
| Manual controls | Test low, middle and high values. Compare requests with still capture results and EXIF within documented hardware quantization and metadata precision. Disable controls the device silently ignores |
| Advanced modes | Every offered lens, RAW pair, bracket, HDR, Night and Max Detail route produces the promised files or a clear recoverable error. Unsupported routes stay hidden or explained |
| Video | Review playback, resolution, frame timestamps, audio sync when enabled and finalized output for every offered profile. Cover 1080p and 4K/30 where verified |
| Sustained use | 20 minutes of mixed preview, photos and recording, including a continuous clip of at least 5 minutes when conditions allow. Stop for thermal warnings and record incomplete checks |
| Performance | Compare medians of 10 matched cold starts and 20 Natural shots to 01d. Investigate any slowdown over 10% in first preview or save latency. Block unexplained repeatable regressions, memory growth across cycles and persistent preview stalls |
| UI and recovery | Portrait, both landscape directions, larger text and TalkBack work. Camera or microphone denial, revoked access, failed save and simulated full storage leave a usable recovery action |
| Final decision | No known critical or high-severity defects, lost or corrupt media, crashes, freezes or unresolved essential-flow regressions. No pending checks for the current milestone. Document lesser issues, unsupported capabilities and any untested optional experiments, which must remain off |

A passing matrix is evidence for the tested A35 and firmware. It cannot guarantee zero bugs. Repeat the relevant checks after a firmware, capture engine or major settings change.
