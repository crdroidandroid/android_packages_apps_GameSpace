/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.crdroid.gamespace.gamebar.tiles

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.UiModeManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.SensorPrivacyManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.ColorDisplayManager
import android.hardware.usb.UsbManager
import android.location.LocationManager
import android.media.MediaRouter
import android.media.projection.MediaProjectionInfo
import android.media.projection.MediaProjectionManager
import android.media.projection.StopReason
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkPolicyManager
import android.net.NetworkRequest
import android.net.TetheringManager
import android.net.TetheringManager.TetheringRequest
import android.net.VpnManager
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import android.view.WindowManager
import com.android.internal.net.VpnConfig
import com.android.internal.util.ScreenshotHelper
import com.android.internal.view.RotationPolicy
import lineageos.hardware.LineageHardwareManager
import lineageos.providers.LineageSettings

object Feature {
    const val WIFI = "wifi"
    const val MOBILE_DATA = "mobile_data"
    const val BLUETOOTH = "bluetooth"
    const val HOTSPOT = "hotspot"
    const val FLASHLIGHT = "flashlight"
    const val LOCATION = "location"
    const val ROTATION = "rotation"
    const val BATTERY_SAVER = "battery_saver"
    const val ZEN = "zen"
    const val DATA_SAVER = "data_saver"
    const val AIRPLANE_MODE = "airplane_mode"
    const val NFC = "nfc"
    const val DARK_MODE = "dark_mode"
    const val NIGHT_LIGHT = "night_light"
    const val COLOR_INVERSION = "color_inversion"
    const val COLOR_CORRECTION = "color_correction"
    const val REDUCE_BRIGHTNESS = "reduce_brightness"
    const val ONE_HANDED_MODE = "one_handed_mode"
    const val HEADS_UP = "heads_up"
    const val AUTO_SYNC = "auto_sync"
    const val CAMERA_PRIVACY = "camera_privacy"
    const val MIC_PRIVACY = "mic_privacy"
    const val WORK_PROFILE = "work_profile"
    const val USB_TETHER = "usb_tether"
    const val READING_MODE = "reading_mode"
    const val POWER_SHARE = "power_share"
    const val VPN = "vpn"
    const val CAST = "cast"
    const val PROFILES = "profiles"
    const val SMART_PIXELS = "smart_pixels"
    const val SCREEN_RECORD = "screen_record"
    const val SCREENSHOT = "screenshot"
}

/** Reads and toggles the system features behind the panel tiles. */
class SystemToggles(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private val executor = context.mainExecutor
    private val resolver = context.contentResolver

    private val wifi = context.getSystemService(WifiManager::class.java)
    private val telephony = context.getSystemService(TelephonyManager::class.java)
    private val bluetooth = context.getSystemService(BluetoothManager::class.java)?.adapter
    private val tethering = context.getSystemService(TetheringManager::class.java)
    private val camera = context.getSystemService(CameraManager::class.java)
    private val location = context.getSystemService(LocationManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val uiMode = context.getSystemService(UiModeManager::class.java)
    private val colorDisplay = context.getSystemService(ColorDisplayManager::class.java)
    private val sensorPrivacy = context.getSystemService(SensorPrivacyManager::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val vpn = context.getSystemService(VpnManager::class.java)
    private val projection = context.getSystemService(MediaProjectionManager::class.java)
    private val mediaRouter = context.getSystemService(MediaRouter::class.java)
    private val nfc: NfcAdapter? = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
    private val hardware: LineageHardwareManager? =
        runCatching { LineageHardwareManager.getInstance(context) }.getOrNull()
    private val screenshot by lazy { ScreenshotHelper(context) }

    private var onChange: (() -> Unit)? = null
    private val notifyChange = Runnable { onChange?.invoke() }

    private var torchCameraId: String? = null
    private var torchOn = false
    private var usbTethering = false
    private var vpnActive = false
    private var recording = false
    private var dataSubId = SubscriptionManager.INVALID_SUBSCRIPTION_ID
    private var syncHandle: Any? = null

    private val currentUser get() = ActivityManager.getCurrentUser()

    fun isActive(feature: String): Boolean = runCatching {
        when (feature) {
            Feature.WIFI -> wifi.isWifiEnabled
            Feature.MOBILE_DATA -> dataTelephony()
                ?.isDataEnabledForReason(TelephonyManager.DATA_ENABLED_REASON_USER) == true
            Feature.BLUETOOTH -> bluetooth?.isEnabled == true
            Feature.HOTSPOT -> wifi.isWifiApEnabled
            Feature.FLASHLIGHT -> torchOn
            Feature.LOCATION -> location.isLocationEnabledForUser(UserHandle.of(currentUser))
            Feature.ROTATION -> !RotationPolicy.isRotationLocked(context)
            Feature.BATTERY_SAVER -> power.isPowerSaveMode
            Feature.ZEN -> notifications.zenMode != Settings.Global.ZEN_MODE_OFF
            Feature.DATA_SAVER -> NetworkPolicyManager.from(context).restrictBackground
            Feature.AIRPLANE_MODE -> globalBool(Settings.Global.AIRPLANE_MODE_ON)
            Feature.NFC -> nfc?.isEnabled == true
            Feature.DARK_MODE -> (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            Feature.NIGHT_LIGHT -> colorDisplay.isNightDisplayActivated
            Feature.COLOR_INVERSION -> secureBool(Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED)
            Feature.COLOR_CORRECTION -> secureBool(Settings.Secure.ACCESSIBILITY_DISPLAY_DALTONIZER_ENABLED)
            Feature.REDUCE_BRIGHTNESS -> secureBool(SETTING_REDUCE_BRIGHT)
            Feature.ONE_HANDED_MODE -> secureBool(SETTING_ONE_HANDED)
            Feature.SMART_PIXELS -> secureBool(SETTING_SMART_PIXELS)
            Feature.HEADS_UP -> globalBool(Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED)
            Feature.AUTO_SYNC -> ContentResolver.getMasterSyncAutomatically()
            Feature.CAMERA_PRIVACY -> sensorBlocked(SensorPrivacyManager.Sensors.CAMERA)
            Feature.MIC_PRIVACY -> sensorBlocked(SensorPrivacyManager.Sensors.MICROPHONE)
            Feature.WORK_PROFILE -> workProfile()?.let { !users.isQuietModeEnabled(it) } == true
            Feature.USB_TETHER -> usbTethering
            Feature.READING_MODE ->
                hardware?.get(LineageHardwareManager.FEATURE_READING_ENHANCEMENT) == true
            Feature.VPN -> vpnActive
            Feature.CAST -> castingProjection() != null || castingRoute() != null
            Feature.PROFILES -> LineageSettings.System.getIntForUser(
                resolver, LineageSettings.System.SYSTEM_PROFILES_ENABLED, 1, UserHandle.USER_CURRENT
            ) == 1
            Feature.SCREEN_RECORD -> recording
            else -> false
        }
    }.getOrDefault(false)

    fun toggle(feature: String) {
        val active = isActive(feature)
        runCatching {
            when (feature) {
                Feature.WIFI -> @Suppress("DEPRECATION") wifi.setWifiEnabled(!active)
                Feature.MOBILE_DATA -> dataTelephony()
                    ?.setDataEnabledForReason(TelephonyManager.DATA_ENABLED_REASON_USER, !active)
                Feature.BLUETOOTH -> @Suppress("DEPRECATION") bluetooth?.let {
                    if (active) it.disable() else it.enable()
                }
                Feature.HOTSPOT -> setTethering(TetheringManager.TETHERING_WIFI, !active)
                Feature.FLASHLIGHT -> torchCameraId?.let { camera.setTorchMode(it, !active) }
                Feature.LOCATION ->
                    location.setLocationEnabledForUser(!active, UserHandle.of(currentUser))
                Feature.ROTATION -> RotationPolicy.setRotationLock(context, active, TAG)
                Feature.BATTERY_SAVER -> power.setPowerSaveModeEnabled(!active)
                Feature.ZEN -> notifications.setZenMode(
                    if (active) Settings.Global.ZEN_MODE_OFF
                    else Settings.Global.ZEN_MODE_IMPORTANT_INTERRUPTIONS,
                    null, TAG
                )
                Feature.DATA_SAVER -> NetworkPolicyManager.from(context).restrictBackground = !active
                Feature.AIRPLANE_MODE -> connectivity.setAirplaneMode(!active)
                Feature.NFC -> nfc?.let { if (active) it.disable() else it.enable() }
                Feature.DARK_MODE -> uiMode.setNightModeActivated(!active)
                Feature.NIGHT_LIGHT -> colorDisplay.setNightDisplayActivated(!active)
                Feature.COLOR_INVERSION ->
                    putSecure(Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED, !active)
                Feature.COLOR_CORRECTION ->
                    putSecure(Settings.Secure.ACCESSIBILITY_DISPLAY_DALTONIZER_ENABLED, !active)
                Feature.REDUCE_BRIGHTNESS -> putSecure(SETTING_REDUCE_BRIGHT, !active)
                Feature.ONE_HANDED_MODE -> putSecure(SETTING_ONE_HANDED, !active)
                Feature.SMART_PIXELS -> putSecure(SETTING_SMART_PIXELS, !active)
                Feature.HEADS_UP -> Settings.Global.putInt(
                    resolver, Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED, if (active) 0 else 1
                )
                Feature.AUTO_SYNC -> ContentResolver.setMasterSyncAutomatically(!active)
                Feature.CAMERA_PRIVACY ->
                    setSensorBlocked(SensorPrivacyManager.Sensors.CAMERA, !active)
                Feature.MIC_PRIVACY ->
                    setSensorBlocked(SensorPrivacyManager.Sensors.MICROPHONE, !active)
                Feature.WORK_PROFILE -> workProfile()?.let { users.requestQuietModeEnabled(active, it) }
                Feature.USB_TETHER -> setTethering(TetheringManager.TETHERING_USB, !active)
                Feature.READING_MODE ->
                    hardware?.set(LineageHardwareManager.FEATURE_READING_ENHANCEMENT, !active)
                Feature.VPN -> if (active) disconnectVpn()
                Feature.CAST -> if (active) stopCasting()
                Feature.PROFILES -> LineageSettings.System.putIntForUser(
                    resolver, LineageSettings.System.SYSTEM_PROFILES_ENABLED,
                    if (active) 0 else 1, UserHandle.USER_CURRENT
                )
                Feature.SCREEN_RECORD -> sendScreenRecord(ACTION_RECORD_TOGGLE)
            }
            Unit
        }.onFailure { Log.w(TAG, "Toggle $feature failed", it) }
        scheduleChange()
    }

    fun stopScreenRecord() = sendScreenRecord(ACTION_RECORD_STOP)

    fun takeScreenshot(onDone: () -> Unit) {
        handler.postDelayed({
            screenshot.takeScreenshot(
                WindowManager.TAKE_SCREENSHOT_FULLSCREEN,
                WindowManager.ScreenshotSource.SCREENSHOT_OTHER,
                handler
            ) { onDone() }
        }, SCREENSHOT_DELAY_MS)
    }

    fun register(onChange: () -> Unit) {
        this.onChange = onChange
        settingsUris.forEach { resolver.registerContentObserver(it, false, settingsObserver, UserHandle.USER_ALL) }
        context.registerReceiver(receiver, receiverFilter, Context.RECEIVER_EXPORTED)
        context.registerReceiver(null, IntentFilter(UsbManager.ACTION_USB_STATE))
            ?.let { receiver.onReceive(context, it) }
        context.registerReceiver(
            recordReceiver, IntentFilter(ACTION_RECORD_STATE),
            SYSTEMUI_PERMISSION, handler, Context.RECEIVER_EXPORTED
        )
        sendScreenRecord(ACTION_RECORD_QUERY)
        syncHandle = ContentResolver.addStatusChangeListener(
            ContentResolver.SYNC_OBSERVER_TYPE_SETTINGS
        ) { scheduleChange() }
        runCatching {
            torchCameraId = camera.cameraIdList.firstOrNull { id ->
                val c = camera.getCameraCharacteristics(id)
                c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
            camera.registerTorchCallback(executor, torchCallback)
        }
        runCatching { sensorPrivacy.addSensorPrivacyListener(executor, sensorListener) }
        runCatching {
            connectivity.registerNetworkCallback(
                NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .setIncludeOtherUidNetworks(true)
                    .build(),
                vpnCallback, handler
            )
        }
        runCatching { projection.addCallback(projectionCallback, handler) }
        runCatching {
            mediaRouter.addCallback(MediaRouter.ROUTE_TYPE_REMOTE_DISPLAY, routerCallback)
        }
        registerDataCallback()
    }

    fun unregister() {
        onChange = null
        handler.removeCallbacks(notifyChange)
        runCatching { resolver.unregisterContentObserver(settingsObserver) }
        runCatching { context.unregisterReceiver(receiver) }
        runCatching { context.unregisterReceiver(recordReceiver) }
        syncHandle?.let { ContentResolver.removeStatusChangeListener(it) }
        syncHandle = null
        runCatching { camera.unregisterTorchCallback(torchCallback) }
        runCatching { sensorPrivacy.removeSensorPrivacyListener(sensorListener) }
        runCatching { connectivity.unregisterNetworkCallback(vpnCallback) }
        runCatching { projection.removeCallback(projectionCallback) }
        runCatching { mediaRouter.removeCallback(routerCallback) }
        runCatching { telephony.unregisterTelephonyCallback(dataCallback) }
    }

    private fun scheduleChange() {
        handler.removeCallbacks(notifyChange)
        handler.postDelayed(notifyChange, CHANGE_DELAY_MS)
    }

    private fun secureBool(key: String) =
        Settings.Secure.getIntForUser(resolver, key, 0, UserHandle.USER_CURRENT) != 0

    private fun putSecure(key: String, enabled: Boolean) =
        Settings.Secure.putIntForUser(resolver, key, if (enabled) 1 else 0, UserHandle.USER_CURRENT)

    private fun globalBool(key: String) = Settings.Global.getInt(resolver, key, 0) != 0

    private fun dataTelephony(): TelephonyManager? {
        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        if (!SubscriptionManager.isValidSubscriptionId(subId)) return null
        return telephony.createForSubscriptionId(subId)
    }

    private fun registerDataCallback() {
        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        if (subId == dataSubId) return
        runCatching { telephony.unregisterTelephonyCallback(dataCallback) }
        dataSubId = subId
        dataTelephony()?.let { runCatching { it.registerTelephonyCallback(executor, dataCallback) } }
    }

    private fun setTethering(type: Int, enabled: Boolean) {
        if (enabled) {
            tethering.startTethering(
                TetheringRequest.Builder(type).setShouldShowEntitlementUi(false).build(),
                executor,
                object : TetheringManager.StartTetheringCallback {
                    override fun onTetheringFailed(error: Int) = scheduleChange()
                }
            )
        } else {
            tethering.stopTethering(type)
        }
    }

    private fun sensorBlocked(sensor: Int) = sensorPrivacy.isSensorPrivacyEnabled(
        SensorPrivacyManager.TOGGLE_TYPE_SOFTWARE, sensor
    )

    private fun setSensorBlocked(sensor: Int, blocked: Boolean) =
        sensorPrivacy.setSensorPrivacy(SensorPrivacyManager.Sources.QS_TILE, sensor, blocked)

    private fun workProfile(): UserHandle? =
        users.getProfiles(currentUser).firstOrNull { it.isManagedProfile }?.userHandle

    private fun disconnectVpn() {
        val userId = currentUser
        val config = vpn.getVpnConfig(userId) ?: return
        vpn.prepareVpn(
            if (config.legacy) VpnConfig.LEGACY_VPN else config.user, VpnConfig.LEGACY_VPN, userId
        )
    }

    private fun castingProjection(): MediaProjectionInfo? =
        projection.activeProjectionInfo?.takeIf { it.packageName != SYSTEMUI_PACKAGE }

    private fun castingRoute(): MediaRouter.RouteInfo? {
        val route = mediaRouter.getSelectedRoute(MediaRouter.ROUTE_TYPE_REMOTE_DISPLAY)
        return route.takeIf {
            it != mediaRouter.defaultRoute &&
                it.supportedTypes and MediaRouter.ROUTE_TYPE_REMOTE_DISPLAY != 0
        }
    }

    private fun stopCasting() {
        if (castingProjection() != null) {
            projection.stopActiveProjection(StopReason.STOP_QS_TILE)
        } else {
            mediaRouter.fallbackRoute.select()
        }
    }

    private fun sendScreenRecord(action: String) {
        context.sendBroadcast(Intent(action).setPackage(SYSTEMUI_PACKAGE))
    }

    private val settingsUris = listOf(
        Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
        Settings.Global.getUriFor(Settings.Global.ZEN_MODE),
        Settings.Global.getUriFor(Settings.Global.AIRPLANE_MODE_ON),
        Settings.Global.getUriFor(Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED),
        Settings.Secure.getUriFor(Settings.Secure.NIGHT_DISPLAY_ACTIVATED),
        Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED),
        Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_DISPLAY_DALTONIZER_ENABLED),
        Settings.Secure.getUriFor(SETTING_REDUCE_BRIGHT),
        Settings.Secure.getUriFor(SETTING_ONE_HANDED),
        Settings.Secure.getUriFor(SETTING_SMART_PIXELS),
        LineageSettings.System.getUriFor(LineageSettings.System.SYSTEM_PROFILES_ENABLED),
    )

    private val settingsObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) = scheduleChange()
    }

    private val receiverFilter = IntentFilter().apply {
        addAction(UsbManager.ACTION_USB_STATE)
        addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
        addAction(WifiManager.WIFI_AP_STATE_CHANGED_ACTION)
        addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        addAction(LocationManager.MODE_CHANGED_ACTION)
        addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        addAction(ConnectivityManager.ACTION_RESTRICT_BACKGROUND_CHANGED)
        addAction(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED)
        addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
        addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
        addAction(TelephonyManager.ACTION_DEFAULT_DATA_SUBSCRIPTION_CHANGED)
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                UsbManager.ACTION_USB_STATE -> usbTethering =
                    intent.getBooleanExtra(UsbManager.USB_FUNCTION_RNDIS, false) ||
                        intent.getBooleanExtra(UsbManager.USB_FUNCTION_NCM, false)
                TelephonyManager.ACTION_DEFAULT_DATA_SUBSCRIPTION_CHANGED -> registerDataCallback()
            }
            scheduleChange()
        }
    }

    private val recordReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            recording = intent.getBooleanExtra(EXTRA_RECORDING, false)
            scheduleChange()
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId != torchCameraId) return
            torchOn = enabled
            scheduleChange()
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId != torchCameraId) return
            torchOn = false
            scheduleChange()
        }
    }

    private val sensorListener =
        SensorPrivacyManager.OnSensorPrivacyChangedListener { _, _ -> scheduleChange() }

    private val vpnCallback = object : ConnectivityManager.NetworkCallback() {
        private val networks = mutableSetOf<Network>()

        override fun onAvailable(network: Network) {
            networks += network
            vpnActive = true
            scheduleChange()
        }

        override fun onLost(network: Network) {
            networks -= network
            vpnActive = networks.isNotEmpty()
            scheduleChange()
        }
    }

    private val projectionCallback = object : MediaProjectionManager.Callback() {
        override fun onStart(info: MediaProjectionInfo) = scheduleChange()
        override fun onStop(info: MediaProjectionInfo) = scheduleChange()
    }

    private val routerCallback = object : MediaRouter.SimpleCallback() {
        override fun onRouteSelected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) =
            scheduleChange()

        override fun onRouteUnselected(router: MediaRouter, type: Int, info: MediaRouter.RouteInfo) =
            scheduleChange()

        override fun onRouteChanged(router: MediaRouter, info: MediaRouter.RouteInfo) =
            scheduleChange()
    }

    private val dataCallback = object : TelephonyCallback(),
        TelephonyCallback.UserMobileDataStateListener {
        override fun onUserMobileDataStateChanged(enabled: Boolean) = scheduleChange()
    }

    private companion object {
        const val TAG = "GameSpaceToggles"
        const val SYSTEMUI_PACKAGE = "com.android.systemui"
        const val SYSTEMUI_PERMISSION = "com.android.systemui.permission.SELF"
        const val ACTION_RECORD_TOGGLE = "com.android.systemui.screenrecord.action.TOGGLE"
        const val ACTION_RECORD_STOP = "com.android.systemui.screenrecord.action.STOP"
        const val ACTION_RECORD_QUERY = "com.android.systemui.screenrecord.action.QUERY"
        const val ACTION_RECORD_STATE = "com.android.systemui.screenrecord.action.STATE"
        const val EXTRA_RECORDING = "recording"
        const val SETTING_REDUCE_BRIGHT = "reduce_bright_colors_activated"
        const val SETTING_ONE_HANDED = "one_handed_mode_enabled"
        const val SETTING_SMART_PIXELS = "smart_pixel_filter_enabled"
        const val SCREENSHOT_DELAY_MS = 250L
        const val CHANGE_DELAY_MS = 150L
    }
}
