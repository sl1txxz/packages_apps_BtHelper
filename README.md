# BtHelper LSPosed

**BtHelper LSPosed** is an **LSPosed** (`libxposed` API 101+) module that brings Apple AirPods battery levels, charging icons, listening mode controls (**Off**, **Noise Cancellation**, **Transparency**, **Adaptive**), and automatic ear detection / **OnePod** mode directly into the native **Android Settings Bluetooth details page** on Android 14–16 AOSP, LineageOS, and custom ROMs—no ROM source patches required.

## Features

- **Pure LSPosed Packaging**: Uses modern `libxposed` API 101+ (`XposedModule`, interceptor-chain hooks, `META-INF/xposed` descriptors) with protective exception isolation.
- **Dual Settings Integration**:
  - Hooks `BluetoothDevice.getMetadata(int)` and SettingsLib icon/battery lookups in `com.android.settings` and `com.android.bluetooth`.
  - Exposes a native platform `SliceProvider` (`content://com.android.bluetooth.bthelper.sliceprovider/bthelper`) for listening mode cycling, ear detection, and OnePod mode directly on the Bluetooth details screen.
- **All 11 AirPods Models Supported**: AirPods (1st, 2nd, 3rd gen), AirPods 4, AirPods 4 (ANC), AirPods Pro (1st, 2nd, 2nd USB-C, 3rd gen), and AirPods Max (Lightning & USB-C) with bundled renders and color variants.
- **Live Diagnostics & Packet Inspector**: View real-time hook attachment status across target processes, filter captured **BLE Proximity**, **AACP L2CAP**, **Metadata**, and **Hook** events, inspect raw hex frames in monospace, and copy hex payloads.

## Required LSPosed Scope

Enable **BtHelper LSPosed** in LSPosed Manager (`libxposed` API 101+) and check:

- `com.android.settings`
- `com.android.bluetooth`

## Installation

1. Install the **BtHelper LSPosed** APK.
2. Open **LSPosed Manager**, enable **BtHelper LSPosed**, and check `com.android.settings` and `com.android.bluetooth`.
3. Reboot (or restart Settings and Bluetooth).

## Building

```bash
./gradlew :app:assembleDebug
```

The APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

## License & Acknowledgements

Licensed under the [GNU General Public License v3.0](LICENSE).
Based on [BtHelper](https://github.com/TheParasiteProject/packages_apps_BtHelper), OpenPods, CAPod, and LibrePods.
AirPods image assets remain the property of Apple Inc.
