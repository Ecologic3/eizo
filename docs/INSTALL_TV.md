# Installing Eizo on TV

This guide covers sideloading Eizo (`app.eizo.tv`) onto **Android TV**, **Google TV**, and **Amazon Fire TV** devices.

## 1. Pick the Right APK

Download an APK from [GitHub Releases](../../releases/latest):

- `eizo-<version>-arm64-v8a.apk` - 64-bit devices (Nvidia Shield TV Pro, Chromecast with Google TV 4K, modern Android TV / Fire TV 4K devices).
- `eizo-<version>-armeabi-v7a.apk` - 32-bit Android TVs and streaming sticks.
- `eizo-<version>-universal.apk` - Contains both ABIs; use this if you are unsure which architecture your TV runs.

---

## Method 1: Downloader App (Android TV, Google TV, Fire TV)

1. Install **Downloader by AFTVnews** from Google Play (Android TV / Google TV) or the Amazon Appstore (Fire TV).
2. Enable unknown sources for Downloader:
   - **Android TV / Google TV**: **Settings -> Apps -> Security & restrictions -> Unknown sources** (or **Install unknown apps**) -> enable for **Downloader**.
   - **Fire TV**: **Settings -> My Fire TV -> Developer options -> Install unknown apps** -> enable for **Downloader**. (If *Developer options* is hidden, go to **Settings -> My Fire TV -> About** and click the device name **7 times**.)
3. Open **Downloader**, enter the direct `.apk` URL from GitHub Releases (or a local HTTP server URL if sideloading a self-built APK), and select **Go**.
4. Confirm **Install** when prompted.

Tip: If you built Eizo from source on a computer on the same LAN, you can serve the APK with:

```bash
python3 -m http.server 8765 -d app/build/outputs/apk/debug
```

Then open `http://<COMPUTER_IP>:8765/app-debug.apk` in Downloader.

---

## Method 2: USB Drive

1. Copy the `.apk` file onto a FAT32-formatted USB drive and plug it into your TV.
2. Open a file manager on the TV (such as *FX File Explorer* or *X-plore*).
3. Select the `.apk`, grant **Install unknown apps** permission to the file manager if prompted, and install **Eizo**.

---

## Method 3: ADB over Network

### Enable Debugging on the TV

- **Android TV / Google TV**:
  1. Open **Settings -> System -> About** (or **Device Preferences -> About**).
  2. Click **Android TV OS build** **7 times** until developer mode is enabled.
  3. Open **Settings -> System -> Developer options** and enable **USB debugging** / **Network debugging**.
  4. Note your TV's local IP address under **Settings -> Network & Internet**.
- **Fire TV**:
  1. Open **Settings -> My Fire TV -> About** and click your device name **7 times** if *Developer options* is not visible.
  2. Open **Settings -> My Fire TV -> Developer options** and turn on **ADB debugging**.
  3. Note your device IP under **Settings -> My Fire TV -> About -> Network**.

### Install & Launch from Your Computer

Replace `<TV_IP>` with your TV's IP address:

```bash
adb connect <TV_IP>:5555
```

Approve the **Allow USB debugging** prompt on the TV screen, then install:

```bash
adb -s <TV_IP>:5555 install -r path/to/eizo.apk
```

Launch Eizo from the terminal:

```bash
adb -s <TV_IP>:5555 shell monkey -p app.eizo.tv -c android.intent.category.LEANBACK_LAUNCHER 1
```

Watch runtime logs if debugging:

```bash
adb -s <TV_IP>:5555 logcat -s EizoApp:D EizoYouTubeRepo:D EizoPlayer:D AndroidRuntime:E
```

---

## Enabling In-App Updates

Eizo includes a built-in updater in **Settings** that downloads new releases directly from GitHub Releases. To allow Eizo to install updates automatically, grant it permission to install unknown apps:

- **Android TV / Google TV**: **Settings -> Apps -> Security & restrictions -> Unknown sources** (or **Install unknown apps**) -> enable **Eizo**.
- **Fire TV**: **Settings -> My Fire TV -> Developer options -> Install unknown apps** -> enable **Eizo**.
