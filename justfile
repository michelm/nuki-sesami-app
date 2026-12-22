set shell := ["bash", "-euo", "pipefail", "-c"]

default:
    @just --list

# Run ktlint, Android Lint, JVM unit tests, and Roborazzi snapshot verification
check:
    ./gradlew ktlintCheck lintDebug testDebugUnitTest verifyRoborazziDebug

# Auto-format Kotlin code with ktlint
fmt:
    ./gradlew ktlintFormat

# Run JVM unit tests only
test:
    ./gradlew testDebugUnitTest

# Run protocol contract test
test-contracts:
    ./gradlew testDebugUnitTest --tests "com.example.nuki_sesami_app.ProtocolContractTest"

# Record / update Roborazzi PNG previews of Compose screens (reviewable in VS Code)
preview-snapshots:
    ./gradlew recordRoborazziDebug

# Verify Roborazzi PNG snapshots match baseline
verify-snapshots:
    ./gradlew verifyRoborazziDebug

# Build debug APK
build-debug:
    ./gradlew assembleDebug

# Build signed release APK (reads env vars or ~/.config/nuki-sesami-app/signing.properties)
build-release:
    ./gradlew assembleRelease

# Install and launch debug APK on connected Android smartphone (USB or Wireless ADB)
deploy-device:
    ./gradlew installDebug
    adb shell am start -n com.example.nuki_sesami_app/.MainActivity

# Run instrumented Compose tests on connected Android smartphone via ADB
test-device:
    ./gradlew connectedDebugAndroidTest

# Run Gradle Managed Devices emulator tests (workstation with KVM + GPU)
test-gmd:
    ./gradlew pixel6Api29DebugAndroidTest pixel6Api34DebugAndroidTest

# Run live MQTTv5 integration test against containerized Mosquitto + nuki-sesami stack
test-integration:
    NUKI_INTEGRATION_MQTT=1 ./gradlew testDebugUnitTest --rerun --tests "com.example.nuki_sesami_app.MqttLiveIntegrationTest"
