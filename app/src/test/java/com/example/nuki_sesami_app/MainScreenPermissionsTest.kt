package com.example.nuki_sesami_app

import android.Manifest
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.app.ActivityOptionsCompat
import com.example.nuki_sesami_app.base.UserPreferences
import com.example.nuki_sesami_app.ui.misc.requiredAppPermissions
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import com.example.nuki_sesami_app.ui.views.MainScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainScreenPermissionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private class DeferredPermissionRegistry : ActivityResultRegistry() {
        var launchCount = 0
        var lastRequestCode: Int? = null
        var lastPermissions: Set<String> = emptySet()

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            launchCount += 1
            lastRequestCode = requestCode
            if (input is Array<*>) {
                lastPermissions = input.filterIsInstance<String>().toSet()
            }
        }
    }

    private fun buildRegistryOwner(registry: ActivityResultRegistry): ActivityResultRegistryOwner {
        return object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registry
        }
    }

    private fun buildClient(): NukiSesamiClient {
        val context = RuntimeEnvironment.getApplication()
        val fake = FakeConnection()
        return NukiSesamiClient(
            context = context,
            bluetoothAdapter = null,
            coroutineScope = null,
            nukiDeviceID = "3807B7EC",
            uiDispatcher = { it() },
            connectionFactory = { fake }
        )
    }

    @Test
    fun permissionLauncherStaysRegisteredAcrossRecompositionsAndActivatesOnGrant() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE
        )
        Shadows.shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )

        val registry = DeferredPermissionRegistry()
        val owner = buildRegistryOwner(registry)
        val client = buildClient()
        var recompositionTrigger by mutableIntStateOf(0)

        composeRule.setContent {
            val unusedTick = recompositionTrigger
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                NukiSesamiAppTheme {
                    MainScreen(
                        preferences = UserPreferences(app),
                        sesami = client,
                        modifier = Modifier
                    )
                }
            }
            check(unusedTick >= 0)
        }

        composeRule.waitForIdle()
        assertEquals(1, registry.launchCount)
        assertEquals(
            setOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT),
            registry.lastPermissions
        )
        assertFalse(client.activated.value)

        // Force recompositions while waiting for the user to respond to the system dialog
        repeat(3) { step ->
            recompositionTrigger = step + 1
            composeRule.waitForIdle()
        }
        assertEquals(1, registry.launchCount)

        val requestCode = registry.lastRequestCode
        assertNotNull(requestCode)
        composeRule.runOnUiThread {
            registry.dispatchResult(
                requestCode!!,
                mapOf(
                    Manifest.permission.BLUETOOTH_SCAN to true,
                    Manifest.permission.BLUETOOTH_CONNECT to true
                )
            )
        }

        composeRule.waitForIdle()
        assertTrue(client.activated.value)
    }

    @Test
    fun denyingBluetoothPermissionsStillActivatesMqttClient() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE
        )
        Shadows.shadowOf(app).denyPermissions(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )

        val registry = DeferredPermissionRegistry()
        val owner = buildRegistryOwner(registry)
        val client = buildClient()

        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                NukiSesamiAppTheme {
                    MainScreen(
                        preferences = UserPreferences(app),
                        sesami = client,
                        modifier = Modifier
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val requestCode = registry.lastRequestCode
        assertNotNull(requestCode)

        composeRule.runOnUiThread {
            registry.dispatchResult(
                requestCode!!,
                mapOf(
                    Manifest.permission.BLUETOOTH_SCAN to false,
                    Manifest.permission.BLUETOOTH_CONNECT to false
                )
            )
        }

        composeRule.waitForIdle()
        assertTrue(client.activated.value)
    }

    @Test
    fun alreadyGrantedPermissionsActivateImmediatelyWithoutLaunchingDialog() {
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(*requiredAppPermissions())

        val registry = DeferredPermissionRegistry()
        val owner = buildRegistryOwner(registry)
        val client = buildClient()

        composeRule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                NukiSesamiAppTheme {
                    MainScreen(
                        preferences = UserPreferences(app),
                        sesami = client,
                        modifier = Modifier
                    )
                }
            }
        }

        composeRule.waitForIdle()
        assertEquals(0, registry.launchCount)
        assertTrue(client.activated.value)
    }
}
