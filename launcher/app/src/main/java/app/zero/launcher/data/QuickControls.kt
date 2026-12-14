package app.zero.launcher.data

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import app.zero.launcher.model.AccessId
import app.zero.launcher.model.QuickKind
import app.zero.launcher.model.QuickTile

/** What happened when a quick tile was used. */
sealed interface QuickResult {
    data class Done(val log: String, val say: String? = null) : QuickResult
    /** Android does not let apps flip this: show the system panel instead. */
    data class OpenPanel(val action: String, val log: String) : QuickResult
    data class NeedAccess(val access: AccessId, val log: String) : QuickResult
    data class Failed(val log: String) : QuickResult
}

/**
 * Reads and flips the switches shown on the board. Uses only public APIs:
 * - torch: CameraManager;
 * - do-not-disturb: needs "Do Not Disturb access";
 * - rotation and auto-brightness: need "Modify system settings";
 * - Wi-Fi, Bluetooth, sound: Android 10+ only allows the system panel.
 * The torch callback is registered only while the home screen is visible.
 */
class QuickControls(private val context: Context) {
    private val cameras = context.getSystemService(CameraManager::class.java)
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val bt = context.getSystemService(BluetoothManager::class.java)

    private val torchId: String? = runCatching {
        cameras.cameraIdList.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
    }.getOrNull()

    @Volatile var torchOn = false
        private set
    private var onChange: (() -> Unit)? = null

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchId) { torchOn = enabled; onChange?.invoke() }
        }
    }

    fun start(onChange: () -> Unit) {
        this.onChange = onChange
        runCatching { cameras.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper())) }
    }

    fun stop() {
        onChange = null
        runCatching { cameras.unregisterTorchCallback(torchCallback) }
    }

    val canWriteSettings: Boolean get() = Settings.System.canWrite(context)
    val canChangeDnd: Boolean get() = nm.isNotificationPolicyAccessGranted

    fun read(): List<QuickTile> = listOf(
        QuickTile(QuickKind.TORCH, torchOn, locked = torchId == null),
        QuickTile(QuickKind.WIFI, runCatching { wifi.isWifiEnabled }.getOrNull(), opensPanel = Build.VERSION.SDK_INT >= 29),
        QuickTile(QuickKind.BLUETOOTH, runCatching { bt?.adapter?.isEnabled }.getOrNull(), opensPanel = true),
        QuickTile(QuickKind.DND, nm.currentInterruptionFilter.let { it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN }, locked = !canChangeDnd),
        QuickTile(QuickKind.ROTATION, systemInt(Settings.System.ACCELEROMETER_ROTATION)?.let { it == 1 }, locked = !canWriteSettings),
        QuickTile(QuickKind.AUTO_BRIGHTNESS, systemInt(Settings.System.SCREEN_BRIGHTNESS_MODE)?.let { it == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC }, locked = !canWriteSettings),
        QuickTile(QuickKind.SOUND, audio.ringerMode == AudioManager.RINGER_MODE_NORMAL, opensPanel = true),
        // Taking screenshots for the user needs Shizuku or an accessibility service: next stage.
        QuickTile(QuickKind.SCREENSHOT, null, locked = true),
    )

    /** Flip a tile, or set it to [on] when given. */
    fun set(kind: QuickKind, on: Boolean? = null): QuickResult = try {
        setUnsafe(kind, on)
    } catch (e: SecurityException) {
        QuickResult.Failed("нет доступа: ${e.message?.take(60)}")
    } catch (e: Exception) {
        QuickResult.Failed("${e.javaClass.simpleName}: ${e.message?.take(60)}")
    }

    private fun setUnsafe(kind: QuickKind, on: Boolean?): QuickResult {
        return when (kind) {
            QuickKind.TORCH -> {
                val id = torchId ?: return QuickResult.Failed("вспышки нет")
                val target = on ?: !torchOn
                cameras.setTorchMode(id, target)
                torchOn = target
                QuickResult.Done("torch(${if (target) "on" else "off"})")
            }
            QuickKind.WIFI -> if (Build.VERSION.SDK_INT >= 29) QuickResult.OpenPanel(Settings.Panel.ACTION_WIFI, "wifi: панель системы")
            else {
                @Suppress("DEPRECATION") val target = on ?: !wifi.isWifiEnabled
                @Suppress("DEPRECATION") wifi.isWifiEnabled = target
                QuickResult.Done("wifi(${if (target) "on" else "off"})")
            }
            QuickKind.BLUETOOTH -> QuickResult.OpenPanel(Settings.ACTION_BLUETOOTH_SETTINGS, "bluetooth: настройки")
            QuickKind.SOUND -> QuickResult.OpenPanel(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS, "sound: панель громкости")
            QuickKind.DND -> {
                if (!canChangeDnd) return QuickResult.NeedAccess(AccessId.DND, "нужен доступ к «Не беспокоить»")
                val now = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                val target = on ?: !now
                nm.setInterruptionFilter(if (target) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
                QuickResult.Done("dnd(${if (target) "on" else "off"})", if (target) "Не беспокоить включено" else "Не беспокоить выключено")
            }
            QuickKind.ROTATION -> writeSystem(Settings.System.ACCELEROMETER_ROTATION, on, "rotate")
            QuickKind.AUTO_BRIGHTNESS -> writeSystem(Settings.System.SCREEN_BRIGHTNESS_MODE, on, "auto-brightness")
            QuickKind.SCREENSHOT -> QuickResult.NeedAccess(AccessId.SHIZUKU, "скриншот: нужен Shizuku (следующий этап)")
        }
    }

    private fun writeSystem(key: String, on: Boolean?, name: String): QuickResult {
        if (!canWriteSettings) return QuickResult.NeedAccess(AccessId.WRITE_SETTINGS, "нужно право «Изменение системных настроек»")
        val target = on ?: (systemInt(key) != 1)
        Settings.System.putInt(context.contentResolver, key, if (target) 1 else 0)
        return QuickResult.Done("$name(${if (target) "on" else "off"})")
    }

    private fun systemInt(key: String): Int? = runCatching { Settings.System.getInt(context.contentResolver, key) }.getOrNull()
}
