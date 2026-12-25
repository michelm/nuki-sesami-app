# Nuki Sesami App

Android application to open (hold) and close an electric door controlled by the Nuki Sesami service.

## Overview

Using this app, you can open (and hold open) an electric door equipped with a _Nuki 3.0 Pro_ smart lock. The _Nuki Sesami_ service performs the logic for you when using an _ERREKA Smart Evolution Pro_ electric door controller in combination with a _Nuki 3.0 Pro_ smart lock.

![nuki-sesami-overview](https://raw.githubusercontent.com/michelm/nuki-sesami-app/main/nuki-sesami-overview.png)

When connected to the same _Wi-Fi_ network, commands to and status from the _Nuki Sesami_ service can be exchanged using the _MQTT_ protocol. Otherwise, when paired, the same can be achieved using Bluetooth.

A full description of the _Nuki Sesami_ service, its requirements, and setup can be found at [https://github.com/michelm/nuki-sesami](https://github.com/michelm/nuki-sesami). Note that `nuki-sesami` v3.0+ also includes an optional browser-based Web UI (`nuki-sesami-web`) as an alternative to this Android app.

## Requirements

The following requirements apply to **nuki-sesami-app**:

- Android **12** (API 31) or higher
- **Bluetooth mode**: Bluetooth enabled, **Nearby devices** permission granted, and the smartphone paired with the Raspberry Pi
- **MQTT mode**: Wi-Fi / local network access to the Mosquitto MQTT broker

## Installation and setup

The app can be downloaded from the release page using the Chrome browser on your Android device. Please note that the app is not available in the _Google Play Store_.

Installation procedure:

1. Download the APK file from the [release page](https://github.com/michelm/nuki-sesami-app/releases).
2. Select the release to download and install.
3. Once the download has completed, select **Open** to start the installation.
4. A dialog will appear asking for permission to install the app (if prompted, allow Chrome to **Install unknown apps**); select **Install** to proceed.
5. When asked to scan the app for security threats, select **Continue**.
6. Once completed, a dialog will appear asking to open the app; select **Open** to start the app.
7. When asked _Allow Nuki Sesami to find, connect to, and determine the relative position of nearby devices?_, select **Allow** to proceed.

The app is now installed, ready for setup, and showing the main view as pictured below.

![nuki-sesami-app-main-view-not-connected](https://raw.githubusercontent.com/michelm/nuki-sesami-app/main/nuki-sesami-app-main-view-not-connected.png)

Setup procedure:

1. In the app, open **Settings** by pressing the _cog_ icon in the top-right action bar.
2. In the _Settings_ view, select the connection type: **MQTT** or **Bluetooth**.
3. Fill in the required fields for the selected connection type:
    - **MQTT**:
      - _Nuki device identifier_: the hexadecimal identifier of the _Nuki 3.0 Pro_ smart lock
      - _MQTT Hostname_: the IP address or hostname of the **MQTT** broker
      - _MQTT Port_: the port number of the **MQTT** broker (default: `1883` for plain TCP, or `8883` when TLS is enabled)
      - _MQTT Username_: the **MQTT** client username for this app (e.g., `android` when set up with `nuki-sesami-admin mosquitto`)
      - _MQTT Password_: the **MQTT** client password for this app (stored encrypted on-device and excluded from backups)
      - _Use TLS (`ssl://`)_: optional toggle to connect over MQTT TLS (off by default for backward compatibility with plain LAN Mosquitto; trusts both system CAs and user-installed LAN CA certificates added in Android _Settings → Security → Encryption & credentials_)
    - **Bluetooth** *(pair the phone with the Raspberry Pi in Android Bluetooth settings first)*:
      - _Nuki device identifier_: the hexadecimal identifier of the _Nuki 3.0 Pro_ smart lock
      - _Bluetooth Device_: tap to select the paired _Raspberry Pi_ running `nuki-sesami-bluez` from the device list
      - _Bluetooth Channel_: the RFCOMM channel number of `nuki-sesami-bluez` (default: `4`)
4. When done, select the _Home_ icon in the top-right action bar (or via the top-left **Menu (`☰`)**) to return to the main view; leaving **Settings** automatically applies any updated settings and reconnects to the service.

![nuki-sesami-app-settings-view](https://raw.githubusercontent.com/michelm/nuki-sesami-app/main/nuki-sesami-app-settings-view.png)

## Usage

The main view of the app can be used to open, hold open, and close the electric door using a single button. When open-hold is desired, select _Hold_ before pressing the _Open_ button.
While the door is opening in normal operation, the button will be disabled. Once the door is closed, the button will be enabled again.

![nuki-sesami-app-main-view](https://raw.githubusercontent.com/michelm/nuki-sesami-app/main/nuki-sesami-app-main-view.png)

The door, lock, and connection status can be viewed in the bottom section of the main view. In case of a connection error or problem, the status will be displayed using a red warning sign; otherwise, it will be displayed using a grayed check mark. Also, all other states will have an _Undefined_ / _Unknown_ value, and the _Open_/_Close_ button, as well as the _Hold_ switch, will be disabled.

![nuki-sesami-app-status-view](https://raw.githubusercontent.com/michelm/nuki-sesami-app/main/nuki-sesami-app-status-view.png)

The status view can be used to obtain more information on the current state of the door, lock, server version, and connection status. In case of connection problems, additional error information will also be displayed in the bottom section of this view.

### Navigation and reconnection

The top app bar provides quick access to all views and connection controls:

- **Menu (`☰`)** *(top-left)*: Opens the dropdown menu with links to **Home**, **Status**, **Settings**, and **About** (showing the app version and build type).
- **Home**: Returns to the main door control view.
- **Status**: Opens the detailed status and error view.
- **Refresh**: Enabled whenever the app is disconnected so you can manually retry the connection.
- **Settings**: Opens the connection and device configuration view (updated settings are applied automatically when leaving **Settings**).

## Development and Building from Source

The app is built with Kotlin and Jetpack Compose (`compileSdk = 35`, `targetSdk = 34`, `minSdk = 31`) using the included Gradle 8.9 wrapper and JDK 17+.

Open the project in Android Studio, or build and run unit tests from the command line:

```bash
./gradlew assembleDebug
./gradlew test
```

## License

MIT — see [LICENSE](https://github.com/michelm/nuki-sesami-app/blob/main/LICENSE).
