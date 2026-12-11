# Soul Crash for Android

A small app (about 160 KB) that opens **https://playsoulcrash.com** full screen, so the game plays like an app on your phone.

**It holds no game files.** The game, your account and your save all come from the website, exactly as in a browser. That is
why it is so small, and why it never needs updating when the game does.

## What it does, and nothing else

All of it is in one file: [`MainActivity.java`](app/src/main/java/com/soulcrashremake/app/MainActivity.java).

- Shows playsoulcrash.com full screen, sideways or upright (it turns with your phone, unless you lock rotation), with the screen kept on.
- Keeps you logged in (the website's login cookie, like a browser).
- Opens links to other websites (Discord, YouTube...) in your normal browser.
- Lets you pick a picture from your phone when you change your profile picture on the website.

**Permissions:** only `INTERNET`. It cannot read your files, contacts, location, camera or anything else.
No ads, no trackers, no analytics, no other libraries.

## Is the APK I downloaded really this code?

Every APK on the [Releases](../../releases) page is built by GitHub Actions, on GitHub's servers, from the code in this
repository ([the build steps](.github/workflows/build-apk.yml)). Nobody builds it on their own computer. You can check:

1. **Attestation** (the strongest check). With the [GitHub CLI](https://cli.github.com):
   ```
   gh attestation verify SoulCrash.apk --repo SoulCrashFanRemakePC/soulcrash-android
   ```
   It confirms the file was built by this repository's workflow, and shows which commit.
   The same proof is listed under the repository's **Actions > Attestations**.
2. **Checksum:** the SHA-256 of your file must match `SoulCrash.apk.sha256` in the Release
   (`sha256sum SoulCrash.apk`, or `certutil -hashfile SoulCrash.apk SHA256` on Windows).
3. **Virus scan:** upload the APK to [virustotal.com](https://www.virustotal.com).
4. **Signature:** every release is signed with the same key, certificate SHA-256
   `39:E4:4C:CF:EF:FD:A7:EB:B4:7E:60:10:A1:AB:D3:F9:E7:99:4D:DC:F0:85:8B:D9:3C:EF:55:FD:C9:B9:69:38`
   (`apksigner verify --print-certs SoulCrash.apk`).

## Installing

Download `SoulCrash.apk` from [Releases](../../releases) on your phone, open it, and allow installing from your browser when
Android asks. If you had an older Soul Crash app, uninstall it first.

## Building it yourself

Android Studio, or `./gradlew assembleDebug` with the Android SDK installed. The app is in `app/`; it uses no libraries.

---
*Soul Crash is a fan revival of a 2012 game. The game, its art and its names belong to their owners; the license in this
repository covers only this app's code.*
