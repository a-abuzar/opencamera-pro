# Open Camera Pro

A derivative Pro edition repository based on **Open Camera** by **Mark Harman**.

> **Upstream Attribution**
>
> **Open Camera** (`v1.57`, upstream commit `9f586f34`) is `© 2013–2026 Mark Harman` and contributors, released under the **GNU General Public License v3.0 or later (GPL-3.0-or-later)**.
> * Official Homepage: https://opencamera.org.uk/
> * Official Upstream Repository (SourceForge): https://sourceforge.net/p/opencamera/code/
> * Note: Open Camera has no official GitHub repository; this repository mirrors upstream `master` from SourceForge and tracks derivative changes on `main`.
> * Full builder, icon, contributor, translator, and third-party notices: see [`CREDITS.md`](CREDITS.md) and [`_docs/credits.html`](_docs/credits.html).

---

## License & Derivative Obligations

This project is licensed under the **GNU General Public License v3.0 or later** — see [`LICENSE`](LICENSE) and [`gpl-3.0.txt`](gpl-3.0.txt).

Third-party components retain their original licenses:
* AndroidX / Jetpack libraries: Apache License 2.0 ([`androidx_LICENSE-2.0.txt`](androidx_LICENSE-2.0.txt))
* Google Material Design icons: Apache License 2.0 ([`google_material_design_icons_LICENSE-2.0.txt`](google_material_design_icons_LICENSE-2.0.txt))

Per **GPL v3 Section 5** and upstream guidance in [`opencamera_source.txt`](opencamera_source.txt), when modifying or distributing a Pro/derivative build:
1. Keep all upstream copyright notices (`© 2013–2026 Mark Harman` and contributor/third-party attributions) intact.
2. Carry prominent notices in modified source files, documentation, and the in-app About/Licences screens stating that this is a modified derivative work based on Open Camera.
3. License the entire derivative work under **GPL v3 or later** and make the complete corresponding source code available to anyone who receives a compiled APK.
4. Update derivative-specific identifiers and links before publishing (per [`opencamera_source.txt`](opencamera_source.txt)):
   * `applicationId` (and `namespace` if changed) in [`app/build.gradle`](app/build.gradle)
   * `app_name` and app metadata strings in [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml)
   * Online help, privacy policy, and licence URLs in `MainActivity.getOnlineHelpUrl()` ([`app/src/main/java/net/sourceforge/opencamera/MainActivity.java`](app/src/main/java/net/sourceforge/opencamera/MainActivity.java))
   * `preference_licence_open_camera_text` and `preference_privacy_policy_text` in [`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml), while preserving upstream copyright and GPL v3+ credit.

---

## Repository Branch Layout

* **`master`** — Untouched upstream mirror synced from SourceForge (`https://git.code.sf.net/p/opencamera/code`). Do not commit Pro changes directly here.
* **`main`** — Default branch for `opencamera-pro` development.

### Syncing Future Upstream Updates

If you keep an `upstream` remote pointing to SourceForge (`https://git.code.sf.net/p/opencamera/code`):

```bash
git fetch upstream
git checkout master
git merge --ff-only upstream/master
git checkout main
git merge master
```

---

## Building

* Build system: Android Gradle Plugin `8.13.2` ([`build.gradle`](build.gradle))
* Java toolchain: JDK 17 ([`app/build.gradle`](app/build.gradle))
* Android SDK: `compileSdk 36`, `minSdkVersion 23`, `targetSdkVersion 36` ([`app/build.gradle`](app/build.gradle))
* Open in Android Studio or build via Gradle wrapper (`./gradlew assembleDebug` / `gradlew.bat assembleDebug`).
* Upstream notes on IDE inspection settings and architecture (`CameraController`, `Preview`, `MainActivity`) are documented in [`opencamera_source.txt`](opencamera_source.txt).
