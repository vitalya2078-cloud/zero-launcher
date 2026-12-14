package app.zero.launcher.data

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.zero.launcher.model.AccessId
import app.zero.launcher.model.AccessItem

/** "Doctor": which parts of the phone ZERO can reach right now. */
class AccessChecker(private val context: Context) {

    fun read(): List<AccessItem> = AccessId.entries.map { AccessItem(it, granted(it)) }

    fun granted(id: AccessId): Boolean = when (id) {
        AccessId.LAUNCHER -> isDefaultLauncher()
        AccessId.MIC -> has(Manifest.permission.RECORD_AUDIO)
        AccessId.CONTACTS -> has(Manifest.permission.READ_CONTACTS)
        AccessId.CALLS -> has(Manifest.permission.CALL_PHONE)
        AccessId.SMS -> has(Manifest.permission.SEND_SMS)
        AccessId.CALENDAR -> has(Manifest.permission.READ_CALENDAR)
        AccessId.NOTIFICATIONS -> NotificationHub.isAccessGranted(context)
        AccessId.DND -> context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        AccessId.WRITE_SETTINGS -> Settings.System.canWrite(context)
        AccessId.SHIZUKU -> isInstalled(SHIZUKU_PACKAGE)
    }

    private fun has(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    private fun isDefaultLauncher(): Boolean {
        val res = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        return res?.activityInfo?.packageName == context.packageName
    }

    private fun isInstalled(pkg: String) = runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

        /** Runtime permission behind an access item, when it is a plain permission dialog. */
        fun permissionFor(id: AccessId): String? = when (id) {
            AccessId.MIC -> Manifest.permission.RECORD_AUDIO
            AccessId.CONTACTS -> Manifest.permission.READ_CONTACTS
            AccessId.CALLS -> Manifest.permission.CALL_PHONE
            AccessId.SMS -> Manifest.permission.SEND_SMS
            AccessId.CALENDAR -> Manifest.permission.READ_CALENDAR
            else -> null
        }
    }
}
