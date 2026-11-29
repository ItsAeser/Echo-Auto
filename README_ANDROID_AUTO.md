# Echo Music — Phone-Only GitHub Setup for Android Auto Full UI

This ZIP is configured specifically for `EchoMusicApp/Echo-Music` (`com.music.echo`) and lets you build the APK **100% on your phone** using GitHub Actions (no PC or Android Studio required).

---

## Option 1: Using Your Phone's Web Browser (No Terminal Needed)

1. **Fork Echo Music on GitHub:**
   - Open `https://github.com/EchoMusicApp/Echo-Music` in your phone's browser.
   - Tap **Fork** -> **Create fork**.
2. **Extract this ZIP on your phone:**
   - Open your phone's **Files** app (or ZArchiver) and extract `echo-music-android-auto-phone-ready.zip`.
3. **Upload the 5 files into your GitHub fork:**
   - In your forked repo on GitHub, tap **Add file** -> **Upload files** (switch your browser to **Desktop site** if the Upload button is hidden on mobile view).
   - Upload each file into its matching folder path (you can create folders on GitHub by typing the path when creating/uploading):
     - `app/src/main/kotlin/com/music/echo/car/EchoCarAppService.kt`
     - `app/src/main/kotlin/com/music/echo/car/EchoFullUiCarScreen.kt`
     - `app/src/main/res/xml/automotive_app_desc.xml`
     - `scripts/apply_android_auto_patch.py`
     - `.github/workflows/build-android-auto-apk.yml`
   - Tap **Commit changes**.
4. **Download your built APK from GitHub:**
   - Tap the **Actions** tab in your GitHub fork.
   - Open the **Build Android Auto Full-UI APK** workflow run (takes ~4-6 minutes).
   - Scroll down to **Artifacts** and download **`Echo-Music-AndroidAuto-FullUI-Debug`**.

---

## Option 2: Using Termux on Your Phone (Fastest)

If you have Termux installed on your phone, you can extract the ZIP and push directly to your GitHub fork:

```bash
pkg install -y git unzip python
git clone https://github.com/<YOUR_GITHUB_USERNAME>/Echo-Music.git
cd Echo-Music
unzip ~/storage/downloads/echo-music-android-auto-phone-ready.zip -o
python3 scripts/apply_android_auto_patch.py
git add .
git commit -m "feat(car): add Android Auto full phone UI support"
git push origin main
```

---

## Installing the APK so Android Auto Shows It

1. Unzip the downloaded artifact on your phone and install `app-universal-gms-debug.apk`.
2. Open phone **Settings** -> search **Android Auto** -> scroll to the bottom and tap **Version** 10 times to unlock Developer Settings.
3. Tap **⋮ (top right)** -> **Developer settings** -> enable **Unknown sources**.
4. Connect to Android Auto — Echo Music will appear in your car launcher and open with its full phone interface.
