package app.zero.launcher.agent

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import app.zero.launcher.data.AppRepository
import app.zero.launcher.data.SystemMonitor
import app.zero.launcher.model.AppEntry
import app.zero.launcher.model.Command
import app.zero.launcher.model.LogTag
import app.zero.launcher.model.SettingsPanel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Result of running a skill: what to log and what to say out loud. */
data class SkillResult(val tag: LogTag, val log: String, val say: String? = null, val missingPermission: String? = null)

data class ResolvedContact(val name: String, val number: String)

/** Executes [Command]s using regular Android APIs. */
class SkillExecutor(
    private val context: Context,
    private val apps: AppRepository,
    private val monitor: SystemMonitor,
) {
    private var torchOn = false
    private val ru = Locale("ru")

    fun has(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Describes a command for the confirmation panel. Resolves contacts so the user sees the real number. */
    fun describe(cmd: Command): Pair<String, String>? = when (cmd) {
        is Command.Call -> {
            val c = resolveContact(cmd.contact)
            "ПОЗВОНИТЬ" to (c?.let { "${it.name}\n${it.number}" } ?: cmd.contact)
        }
        is Command.Sms -> {
            val c = resolveContact(cmd.contact)
            "ОТПРАВИТЬ SMS" to "${c?.let { "${it.name} · ${it.number}" } ?: cmd.contact}\n«${cmd.body}»"
        }
        else -> null
    }

    fun execute(cmd: Command, installed: List<AppEntry>): SkillResult = try {
        when (cmd) {
            is Command.OpenApp -> {
                val app = apps.findApp(installed, cmd.query)
                if (app != null && apps.launch(app)) SkillResult(LogTag.OK, "open(${app.label})", null)
                else SkillResult(LogTag.WARN, "app not found: ${cmd.query}", "Не нашёл приложение ${cmd.query}")
            }
            is Command.Call -> call(cmd)
            is Command.Sms -> sms(cmd)
            is Command.Flashlight -> flashlight(cmd.on ?: !torchOn)
            is Command.SetAlarm -> {
                start(Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, cmd.hour)
                    .putExtra(AlarmClock.EXTRA_MINUTES, cmd.minute)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                val t = "%02d:%02d".format(cmd.hour, cmd.minute)
                SkillResult(LogTag.OK, "alarm.set($t)", "Будильник на $t")
            }
            is Command.Timer -> {
                start(Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, cmd.seconds)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                SkillResult(LogTag.OK, "timer.set(${cmd.seconds}s)", "Таймер запущен")
            }
            is Command.OpenSettings -> {
                val action = when (cmd.panel) {
                    SettingsPanel.WIFI -> if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
                    SettingsPanel.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
                    SettingsPanel.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
                    SettingsPanel.SOUND -> if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
                    SettingsPanel.BATTERY -> Intent.ACTION_POWER_USAGE_SUMMARY
                    SettingsPanel.MAIN -> Settings.ACTION_SETTINGS
                }
                start(Intent(action))
                SkillResult(LogTag.OK, "settings(${cmd.panel.name.lowercase()})")
            }
            is Command.WebSearch -> {
                start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(cmd.query))))
                SkillResult(LogTag.OK, "search(«${cmd.query}»)")
            }
            Command.TellTime -> {
                val t = SimpleDateFormat("HH:mm", ru).format(Date())
                SkillResult(LogTag.ZERO, "time: $t", "Сейчас $t")
            }
            Command.TellDate -> {
                val d = SimpleDateFormat("EEEE, d MMMM", ru).format(Date())
                SkillResult(LogTag.ZERO, "date: $d", "Сегодня $d")
            }
            Command.TellBattery -> {
                val s = monitor.read()
                val extra = if (s.charging) ", заряжается" else ""
                SkillResult(LogTag.ZERO, "pwr: ${s.batteryPct}%$extra", "Заряд ${s.batteryPct} процентов$extra")
            }
            is Command.Say -> SkillResult(LogTag.ZERO, cmd.text, cmd.text)
            Command.OpenDrawer -> SkillResult(LogTag.OK, "drawer.open()")
            is Command.Unknown -> SkillResult(LogTag.WARN, "не понял: «${cmd.text}»", "Не понял команду")
        }
    } catch (e: ActivityNotFoundException) {
        SkillResult(LogTag.ERR, "нет приложения для действия", "На телефоне нет приложения для этого")
    } catch (e: SecurityException) {
        SkillResult(LogTag.ERR, "нет доступа: ${e.message?.take(60)}", "Не хватает разрешения")
    } catch (e: Exception) {
        SkillResult(LogTag.ERR, "${e.javaClass.simpleName}: ${e.message?.take(60)}", "Ошибка")
    }

    private fun start(intent: Intent) = context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun call(cmd: Command.Call): SkillResult {
        val number = if (looksLikeNumber(cmd.contact)) cmd.contact.filter { it.isDigit() || it == '+' }
        else {
            if (!has(Manifest.permission.READ_CONTACTS))
                return SkillResult(LogTag.WARN, "нужен доступ к контактам", "Разреши доступ к контактам", Manifest.permission.READ_CONTACTS)
            resolveContact(cmd.contact)?.number
                ?: return SkillResult(LogTag.WARN, "контакт не найден: ${cmd.contact}", "Не нашёл контакт ${cmd.contact}")
        }
        val uri = Uri.parse("tel:" + Uri.encode(number))
        return if (has(Manifest.permission.CALL_PHONE)) {
            start(Intent(Intent.ACTION_CALL, uri)); SkillResult(LogTag.OK, "call($number)")
        } else {
            start(Intent(Intent.ACTION_DIAL, uri)); SkillResult(LogTag.INFO, "dial($number) · нет права на звонок, открыл номеронабиратель")
        }
    }

    private fun sms(cmd: Command.Sms): SkillResult {
        val number = if (looksLikeNumber(cmd.contact)) cmd.contact.filter { it.isDigit() || it == '+' } else {
            if (!has(Manifest.permission.READ_CONTACTS))
                return SkillResult(LogTag.WARN, "нужен доступ к контактам", "Разреши доступ к контактам", Manifest.permission.READ_CONTACTS)
            resolveContact(cmd.contact)?.number
                ?: return SkillResult(LogTag.WARN, "контакт не найден: ${cmd.contact}", "Не нашёл контакт ${cmd.contact}")
        }
        if (!has(Manifest.permission.SEND_SMS))
            return SkillResult(LogTag.WARN, "нужно право на SMS", "Разреши отправку SMS", Manifest.permission.SEND_SMS)
        val sms = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(SmsManager::class.java) else @Suppress("DEPRECATION") SmsManager.getDefault()
        val parts = sms.divideMessage(cmd.body)
        sms.sendMultipartTextMessage(number, null, parts, null, null)
        return SkillResult(LogTag.OK, "sms → $number (${cmd.body.length} симв.)", "Отправил")
    }

    private fun flashlight(on: Boolean): SkillResult {
        val cm = context.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return SkillResult(LogTag.WARN, "вспышки нет", "На телефоне нет вспышки")
        cm.setTorchMode(id, on)
        torchOn = on
        return SkillResult(LogTag.OK, "torch(${if (on) "on" else "off"})")
    }

    private fun looksLikeNumber(s: String) = s.count { it.isDigit() } >= 3 && s.all { it.isDigit() || it in "+-() " }

    /** Finds a contact by (partial) display name. Handles Russian case endings like «маме» → «мама». */
    fun resolveContact(name: String): ResolvedContact? {
        if (looksLikeNumber(name)) return ResolvedContact(name, name)
        if (!has(Manifest.permission.READ_CONTACTS)) return null
        val candidates = ContactNames.variants(name)
        for (variant in candidates) {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$variant%"),
                "${ContactsContract.CommonDataKinds.Phone.TIMES_CONTACTED} DESC"
            )?.use { c -> if (c.moveToFirst()) return ResolvedContact(c.getString(0), c.getString(1)) }
        }
        return null
    }
}

/** Russian name declension helper: dative/accusative forms back to a searchable stem. */
object ContactNames {
    fun variants(raw: String): List<String> {
        val n = raw.trim()
        val out = linkedSetOf(n)
        val lower = n.lowercase()
        val endings = listOf("ой" to "а", "е" to "а", "у" to "а", "ю" to "я", "и" to "я", "ему" to "", "у" to "", "е" to "", "ом" to "")
        for ((suffix, repl) in endings) {
            if (lower.length > suffix.length + 2 && lower.endsWith(suffix)) out += n.dropLast(suffix.length) + repl
        }
        if (n.length > 4) out += n.dropLast(1) // stem as a last resort
        return out.toList()
    }
}
