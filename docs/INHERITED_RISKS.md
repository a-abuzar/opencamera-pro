# Inherited Lint and Technical Risks (Phase 00c)

Baseline audit from commit `3efe4ded0d28` (Open Camera 1.57 fork) via `:app:lintDebug`
(`648 Errors`, `97 Warnings` on Windows; `648 Errors`, `99 Warnings` on GitHub Actions CI due to online `OldTargetApi` and `AndroidGradlePluginVersion` lookups).
Existing findings remain visible in lint reports; no lint categories are suppressed.

## 1. Preview Off-Thread Reads (`WrongThread` — 2 Errors) -> Assigned to Task 04d

- **Call trigger:** `Preview.onSurfaceTextureUpdated` (`app/src/main/java/net/sourceforge/opencamera/preview/Preview.java:1146-1148`) invokes `Preview.refreshPreviewBitmap()` (`Preview.java:9089-9129`) on the UI thread, which starts `RefreshPreviewBitmapTask` (`Preview.java:8798-9085`), a static `AsyncTask`.
- **Off-thread read 1 (`Preview.java:8855`):** Inside `RefreshPreviewBitmapTask.doInBackground`, `textureView.getBitmap(preview_bitmap)` reads a downscaled preview frame on the background worker thread for histogram, zebra-stripe, and focus-peaking overlays.
- **Off-thread read 2 (`Preview.java:8867`):** Inside `RefreshPreviewBitmapTask.doInBackground`, `textureView.getBitmap(result.preview_bitmap_full_copy)` reads a full-resolution preview frame on the background worker thread when `update_preshot` is enabled (`ring_buffer`).
- **Lifecycle touchpoints:** `Preview.freePreviewBitmap()` / `runForPreviewTask()` / `cancelRefreshPreviewBitmap()` (`Preview.java:8472-8553`, `9131-9139`), `Preview.onPause()` (`Preview.java:8100`), and `Preview.onDestroy()` (`Preview.java:8107-8115`, blocking on `refreshPreviewBitmapTask.get()`).
- **Planned repair (04d):** Confine `TextureView.getBitmap` access strictly to the owning UI thread, throttle reads, cancel stale tasks cleanly on lifecycle transitions, and keep pixel processing (histogram, zebra stripes, focus peaking) on background workers.

## 2. Quick-Settings Tile Deprecations (`StartActivityAndCollapseDeprecated` — 3 Errors)

- **Locations:**
  - `app/src/main/java/net/sourceforge/opencamera/MyTileService.java:51-61` (`TILE_CAMERA`)
  - `app/src/main/java/net/sourceforge/opencamera/MyTileServiceFrontCamera.java:51-61` (`TILE_FRONT_CAMERA`)
  - `app/src/main/java/net/sourceforge/opencamera/MyTileServiceVideo.java:51-61` (`TILE_VIDEO`)
- **Verification:** All three `onClick()` implementations guard Android 14+ (`Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE`, API 34) using `PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)` with `startActivityAndCollapse(pending_intent)`. The `else` branch at line 60 retains `startActivityAndCollapse(intent)` strictly for Android 7–13 (API 24–33), since `startActivityAndCollapse(PendingIntent)` requires API 34. `MainActivity.java:860-875` also guards `TILE_ID` dispatch with `Build.VERSION.SDK_INT >= Build.VERSION_CODES.N`.
- **Disposition:** Keep the Android 14+ guard intact, keep the API < 34 fallback intact, and do not suppress the lint check globally. Exercise tile launches on the A35 in Phase 01d.

## 3. Translation Gaps (`MissingTranslation` — 643 Errors, `Typos` — 33 Warnings)

- **Scope:** All 643 `MissingTranslation` errors originate on `app/src/main/res/values/strings.xml` across 20 Lint-reported locale buckets covering the 23 localized `values-*` directories (`ko`: 559, `az`: 559, `be`: 531, `tr`: 531, `cs`: 530, `el`: 479, `fr`: 475, `uk`: 456, `hu`: 421, `nb`: 378, `es`: 341, `vi`: 194, `ja`: 154, `de`: 69, `ru`: 67, `it`: 66, `sl`: 65, `ca`: 19, `zh`: 17 across `values-zh-rCN` and `values-zh-rTW`, `pl`: 2; `pt` has 0 errors as `values-pt-rBR` is complete, while `values-pt-rPT` omits unused upstream keys).
- **Policy:** Do not bulk-translate unrelated upstream strings or suppress `MissingTranslation`. Keep translation updates scoped strictly to strings modified or introduced by Pro tasks: mark non-translatable technical strings `translatable="false"` and update affected localized resources cleanly so CI catches any unintended missing translation on new strings.

## 4. Other Baseline Lint Categories Tracked (97 Local / 99 CI Warnings)

- `Typos` (33), `UnusedResources` (29), `ObsoleteSdkInt` (8), `RtlHardcoded` (6), `DefaultLocale` (4), `SetTextI18n` (4), `IconDensities` (3), `ViewConstructor` (3), `StaticFieldLeak` (2 in `Preview.java:1389` `CloseCameraTask` and `Preview.java:1814` anonymous `open_camera_task`), `IconDuplicates` (1), `InflateParams` (1), `UnspecifiedRegisterReceiverFlag` (1 in `BluetoothRemoteControl.java:285`, guarded by `RECEIVER_NOT_EXPORTED` on API 33+ at line 279-280), `UseGetLayoutInflater` (1), `UselessParent` (1 in `app/src/main/res/layout/activity_device_select.xml:12`), plus CI runner-dependent `OldTargetApi` (1) and `AndroidGradlePluginVersion` (1).
- The CI merge-base lint comparison (`scripts/check_lint_regressions.py`) verifies zero new findings and zero increases in duplicate counts on every push and PR without hiding existing baseline debt.
