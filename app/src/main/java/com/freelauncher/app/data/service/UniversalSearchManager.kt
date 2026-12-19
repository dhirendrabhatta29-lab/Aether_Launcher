package com.freelauncher.app.data.service

import android.Manifest
import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.UserManager
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SettingSearchResult(
    val title: String,
    val description: String,
    val intentAction: String,
    val keywords: List<String>,
    val packageName: String? = null,
    val activityClass: String? = null,
    val category: String = "System Settings"
)

data class ContactSearchResult(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val lookupUri: String
)

data class DeviceFileSearchResult(
    val name: String,
    val path: String,
    val mimeType: String,
    val sizeBytes: Long,
    /** content:// Uri from MediaStore (preferred for opening + thumbnails), blank for raw folder-scan hits. */
    val contentUri: String = "",
    val isDirectory: Boolean = false,
    val dateModifiedSec: Long = 0L
) {
    val isImage: Boolean get() = mimeType.startsWith("image/", ignoreCase = true)
    val isVideo: Boolean get() = mimeType.startsWith("video/", ignoreCase = true)
    val isAudio: Boolean get() = mimeType.startsWith("audio/", ignoreCase = true)
    val isVisualMedia: Boolean get() = isImage || isVideo
}

data class AppShortcutSearchResult(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val shortLabel: String,
    val longLabel: String
)

data class CalendarSearchResult(
    val id: Long,
    val title: String,
    val startTimeMillis: Long,
    val location: String
)

data class RootSearchResult(
    val title: String,
    val subtitle: String,
    val commandOrPath: String,
    val isPackageAction: Boolean = false
)

data class FinderPermissionStatus(
    val hasContacts: Boolean = false,
    val hasCalendar: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val hasUsageStats: Boolean = false,
    val hasRootAccess: Boolean = false
) {
    val allGranted: Boolean
        get() = hasContacts && hasCalendar && hasAllFilesAccess && hasUsageStats
}

data class FinderGlobalSearchBundle(
    val contacts: List<ContactSearchResult> = emptyList(),
    val files: List<DeviceFileSearchResult> = emptyList(),
    val shortcuts: List<AppShortcutSearchResult> = emptyList(),
    val calendarEvents: List<CalendarSearchResult> = emptyList(),
    val rootResults: List<RootSearchResult> = emptyList(),
    val calculatorAnswer: String? = null
)

object UniversalSearchManager {

    @Volatile
    private var cachedRootGranted: Boolean? = null

    @Volatile
    private var cachedDynamicSettings: List<SettingSearchResult>? = null

    private val SYSTEM_SETTINGS = listOf(
        SettingSearchResult(
            title = "Digital Wellbeing & Parental Controls",
            description = "Screen time, app timers, bedtime mode, focus & usage limits",
            intentAction = Settings.ACTION_USAGE_ACCESS_SETTINGS,
            keywords = listOf("digital", "wellbeing", "digital wellbeing", "parental", "screen time", "bedtime", "focus", "app timer", "usage", "forest", "wind down", "kids", "family"),
            category = "Wellbeing & Focus"
        ),
        SettingSearchResult(
            title = "Usage Access Permissions",
            description = "Allow apps to read screen time and app usage stats",
            intentAction = Settings.ACTION_USAGE_ACCESS_SETTINGS,
            keywords = listOf("usage access", "usage data", "permissions", "digital wellbeing", "stats", "time away"),
            category = "Privacy & Permissions"
        ),
        SettingSearchResult(
            title = "Wi-Fi & Internet",
            description = "Manage Wi-Fi networks, saved routers and connections",
            intentAction = Settings.ACTION_WIFI_SETTINGS,
            keywords = listOf("wifi", "wi-fi", "internet", "wireless", "network", "hotspot", "wlan", "broadband", "online", "connections"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "Connections & Wireless",
            description = "Mobile networks, Hotspot, Private DNS & tethering",
            intentAction = Settings.ACTION_WIRELESS_SETTINGS,
            keywords = listOf("connections", "wireless", "hotspot", "tethering", "private dns", "dns", "mobile", "network"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "Mobile Networks & SIM",
            description = "5G/LTE mode, roaming, SIM manager and carrier settings",
            intentAction = Settings.ACTION_DATA_ROAMING_SETTINGS,
            keywords = listOf("mobile", "network", "sim", "esim", "roaming", "5g", "lte", "carrier", "cellular", "data"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "Data Usage & Saver",
            description = "Mobile data limit, Wi-Fi data usage and Data Saver",
            intentAction = "android.settings.DATA_USAGE_SETTINGS",
            keywords = listOf("data", "data usage", "data saver", "mb", "gb", "billing cycle", "cellular"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "Bluetooth",
            description = "Pair devices, Galaxy Buds, headphones and audio accessories",
            intentAction = Settings.ACTION_BLUETOOTH_SETTINGS,
            keywords = listOf("bluetooth", "bt", "pair", "wireless", "audio", "headphones", "earbuds", "speaker", "buds", "watch"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "NFC & Contactless Payments",
            description = "Tap & pay, NFC tag reading and Samsung Wallet",
            intentAction = Settings.ACTION_NFC_SETTINGS,
            keywords = listOf("nfc", "contactless", "tap", "pay", "wallet", "google pay", "samsung pay"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "VPN Connections",
            description = "Manage Virtual Private Network profiles",
            intentAction = Settings.ACTION_VPN_SETTINGS,
            keywords = listOf("vpn", "proxy", "tunnel", "private", "work"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "Cast & Smart View",
            description = "Wireless display, Chromecast & Samsung Smart View",
            intentAction = Settings.ACTION_CAST_SETTINGS,
            keywords = listOf("cast", "smart view", "screen mirroring", "tv", "wireless display", "chromecast"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "Airplane Mode",
            description = "Disable cellular, Wi-Fi and Bluetooth radios",
            intentAction = Settings.ACTION_AIRPLANE_MODE_SETTINGS,
            keywords = listOf("airplane", "flight", "flight mode", "offline", "radio"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "Display & Brightness",
            description = "Dark mode, adaptive brightness, refresh rate & screen zoom",
            intentAction = Settings.ACTION_DISPLAY_SETTINGS,
            keywords = listOf("display", "brightness", "screen", "dark", "dark mode", "theme", "light", "font", "zoom", "refresh rate", "120hz", "motion smoothness", "timeout", "sleep"),
            category = "Display"
        ),
        SettingSearchResult(
            title = "Eye Comfort Shield / Night Light",
            description = "Warm blue-light filter schedule for night reading",
            intentAction = "android.settings.NIGHT_DISPLAY_SETTINGS",
            keywords = listOf("eye comfort", "night light", "blue light", "warm", "reading", "tint", "display"),
            category = "Display"
        ),
        SettingSearchResult(
            title = "Always On Display & Screen Saver",
            description = "Ambient clock, daydream and charging screens",
            intentAction = Settings.ACTION_DREAM_SETTINGS,
            keywords = listOf("always on display", "aod", "screen saver", "daydream", "ambient", "lock screen clock"),
            category = "Display"
        ),
        SettingSearchResult(
            title = "Wallpaper & Style",
            description = "Change home/lock screen wallpaper and color palette",
            intentAction = Intent.ACTION_SET_WALLPAPER,
            keywords = listOf("wallpaper", "style", "color palette", "theme", "background", "lock screen"),
            category = "Personalization"
        ),
        SettingSearchResult(
            title = "Default Home Screen / Launcher",
            description = "Choose default Home app (Aether / OneUI Home)",
            intentAction = Settings.ACTION_HOME_SETTINGS,
            keywords = listOf("home", "launcher", "default home", "aether", "oneui home", "home screen"),
            category = "Apps & Home"
        ),
        SettingSearchResult(
            title = "Sound & Vibration",
            description = "Ringtone, media volume, vibration pattern & system sounds",
            intentAction = Settings.ACTION_SOUND_SETTINGS,
            keywords = listOf("sound", "volume", "vibrate", "vibration", "ringtone", "silent", "mute", "audio", "media", "alarm", "haptic", "dolby", "atmos"),
            category = "Sounds"
        ),
        SettingSearchResult(
            title = "Do Not Disturb & Modes",
            description = "Mute calls/alerts and configure Sleep/Work schedules",
            intentAction = "android.settings.ZEN_MODE_PRIORITY_SETTINGS",
            keywords = listOf("do not disturb", "dnd", "zen", "modes", "routines", "sleep", "focus", "quiet", "mute notifications"),
            category = "Notifications & Focus"
        ),
        SettingSearchResult(
            title = "Notifications & Badges",
            description = "App alerts, lock screen notifications & pop-up style",
            intentAction = "android.settings.ALL_APPS_NOTIFICATION_SETTINGS",
            keywords = listOf("notifications", "alerts", "badges", "dots", "pop-up", "status bar", "brief"),
            category = "Notifications & Focus"
        ),
        SettingSearchResult(
            title = "Notification History & Listeners",
            description = "Notification access permissions for connected apps",
            intentAction = Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
            keywords = listOf("notification access", "listener", "history", "read notifications"),
            category = "Notifications & Focus"
        ),
        SettingSearchResult(
            title = "Battery & Device Care",
            description = "Battery usage graph, charging settings & optimization",
            intentAction = Intent.ACTION_POWER_USAGE_SUMMARY,
            keywords = listOf("battery", "device care", "power", "charge", "fast charging", "usage", "drain", "health"),
            category = "Device Care"
        ),
        SettingSearchResult(
            title = "Battery Saver & Power Saving",
            description = "Extend battery life and limit background activity",
            intentAction = Settings.ACTION_BATTERY_SAVER_SETTINGS,
            keywords = listOf("battery saver", "power saving", "low power", "energy", "eco"),
            category = "Device Care"
        ),
        SettingSearchResult(
            title = "Unrestricted Battery / Background",
            description = "Exempt apps from battery optimization & deep sleep",
            intentAction = Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
            keywords = listOf("battery optimization", "background", "sleeping apps", "deep sleep", "doze", "unrestricted"),
            category = "Device Care"
        ),
        SettingSearchResult(
            title = "Storage & Cleanup",
            description = "Internal storage breakdown, free space and cache",
            intentAction = Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            keywords = listOf("storage", "memory", "space", "disk", "clean", "files", "sd card", "internal", "gb"),
            category = "Device Care"
        ),
        SettingSearchResult(
            title = "Apps & App Info",
            description = "Manage installed apps, force stop, clear cache & permissions",
            intentAction = Settings.ACTION_APPLICATION_SETTINGS,
            keywords = listOf("apps", "applications", "uninstall", "installed", "cache", "force stop", "disable"),
            category = "Apps"
        ),
        SettingSearchResult(
            title = "Default Apps",
            description = "Browser, Phone dialer, SMS, Digital assistant & Home app",
            intentAction = Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,
            keywords = listOf("default apps", "browser", "chrome", "dialer", "assistant", "caller id", "spam"),
            category = "Apps"
        ),
        SettingSearchResult(
            title = "Appear on Top (Overlay)",
            description = "Special access for floating bubbles and picture-in-picture",
            intentAction = Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            keywords = listOf("appear on top", "overlay", "floating", "draw over", "pip", "special access"),
            category = "Special Access"
        ),
        SettingSearchResult(
            title = "Install Unknown Apps",
            description = "Allow APK sideloading permissions per app",
            intentAction = "android.settings.MANAGE_UNKNOWN_APP_SOURCES",
            keywords = listOf("unknown", "install unknown", "apk", "sideload", "sources"),
            category = "Special Access"
        ),
        SettingSearchResult(
            title = "All Files Access",
            description = "Manage broad storage access for file managers & Finder",
            intentAction = "android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION",
            keywords = listOf("all files", "files access", "storage permission", "documents"),
            category = "Special Access"
        ),
        SettingSearchResult(
            title = "Modify System Settings",
            description = "Allow apps to adjust brightness or system controls",
            intentAction = Settings.ACTION_MANAGE_WRITE_SETTINGS,
            keywords = listOf("modify system settings", "write settings", "special access"),
            category = "Special Access"
        ),
        SettingSearchResult(
            title = "Security & Lock Screen",
            description = "PIN, Pattern, Password, Smart Lock & encryption",
            intentAction = Settings.ACTION_SECURITY_SETTINGS,
            keywords = listOf("security", "lock screen", "pin", "pattern", "password", "smart lock", "extend unlock"),
            category = "Security & Privacy"
        ),
        SettingSearchResult(
            title = "Biometrics, Fingerprint & Face",
            description = "Register fingerprints, face unlock & biometric preferences",
            intentAction = "android.settings.BIOMETRIC_ENROLL",
            keywords = listOf("biometric", "fingerprint", "face", "face recognition", "ultrasonic", "unlock"),
            category = "Security & Privacy"
        ),
        SettingSearchResult(
            title = "Privacy & Permission Manager",
            description = "Camera/mic toggles, clipboard alerts & app permissions",
            intentAction = Settings.ACTION_PRIVACY_SETTINGS,
            keywords = listOf("privacy", "permission manager", "camera", "microphone", "clipboard", "ads"),
            category = "Security & Privacy"
        ),
        SettingSearchResult(
            title = "Location & GPS",
            description = "App location permissions, accuracy, Wi-Fi/BT scanning",
            intentAction = Settings.ACTION_LOCATION_SOURCE_SETTINGS,
            keywords = listOf("location", "gps", "maps", "tracking", "position", "geo", "find my"),
            category = "Security & Privacy"
        ),
        SettingSearchResult(
            title = "Accessibility",
            description = "TalkBack, font contrast, one-handed/interaction aids",
            intentAction = Settings.ACTION_ACCESSIBILITY_SETTINGS,
            keywords = listOf("accessibility", "talkback", "caption", "contrast", "vision", "hearing", "dexterity", "assistant menu"),
            category = "Accessibility"
        ),
        SettingSearchResult(
            title = "Accounts & Sync",
            description = "Google, Samsung Account, email sync and backup",
            intentAction = Settings.ACTION_SYNC_SETTINGS,
            keywords = listOf("accounts", "sync", "google account", "samsung account", "backup", "cloud"),
            category = "Accounts & Backup"
        ),
        SettingSearchResult(
            title = "Google Services & Settings",
            description = "Google account, Autofill, Nearby Share & Play Services",
            intentAction = Settings.ACTION_SETTINGS,
            keywords = listOf("google", "autofill", "nearby", "quick share", "play services"),
            packageName = "com.google.android.gms",
            category = "Google"
        ),
        SettingSearchResult(
            title = "Modes & Routines (Bixby Routines)",
            description = "Automated Sleep, Driving, Work & custom phone triggers",
            intentAction = "android.settings.ZEN_MODE_PRIORITY_SETTINGS",
            keywords = listOf("modes", "routines", "modes and routines", "bixby routines", "automation"),
            packageName = "com.samsung.android.app.routines",
            category = "Samsung OneUI"
        ),
        SettingSearchResult(
            title = "Date & Time",
            description = "Automatic time zone, 24-hour format and clock sync",
            intentAction = Settings.ACTION_DATE_SETTINGS,
            keywords = listOf("date", "time", "clock", "timezone", "zone", "24 hour", "format"),
            category = "General Management"
        ),
        SettingSearchResult(
            title = "Languages & Region",
            description = "System language and per-app language preferences",
            intentAction = Settings.ACTION_LOCALE_SETTINGS,
            keywords = listOf("language", "languages", "locale", "region", "english", "translate"),
            category = "General Management"
        ),
        SettingSearchResult(
            title = "Keyboard List & Input Method",
            description = "Gboard, Samsung Keyboard, voice typing and spell checker",
            intentAction = Settings.ACTION_INPUT_METHOD_SETTINGS,
            keywords = listOf("keyboard", "input", "typing", "gboard", "samsung keyboard", "voice input", "autofill"),
            category = "General Management"
        ),
        SettingSearchResult(
            title = "Text-to-Speech (TTS) Output",
            description = "Speech rate, pitch and voice synthesis engine",
            intentAction = "com.android.settings.TTS_SETTINGS",
            keywords = listOf("tts", "text to speech", "voice", "speech rate", "read aloud"),
            category = "General Management"
        ),
        SettingSearchResult(
            title = "Printing Services",
            description = "Wireless printers and default print spooler",
            intentAction = Settings.ACTION_PRINT_SETTINGS,
            keywords = listOf("print", "printer", "pdf"),
            category = "Connections"
        ),
        SettingSearchResult(
            title = "About Phone & Software Info",
            description = "OneUI/Android version, build number, IMEI & software update",
            intentAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
            keywords = listOf("about", "about phone", "software update", "android", "oneui", "version", "model", "build number", "imei"),
            category = "About Phone"
        ),
        SettingSearchResult(
            title = "Developer Options",
            description = "USB debugging, OEM unlock, animator scales & ADB",
            intentAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
            keywords = listOf("developer", "developer options", "usb debugging", "adb", "animator", "oem", "dev"),
            category = "Developer"
        ),
        SettingSearchResult(
            title = "All Device Settings",
            description = "Open main Android / OneUI Settings homepage",
            intentAction = Settings.ACTION_SETTINGS,
            keywords = listOf("settings", "preferences", "system settings", "gear"),
            category = "System Settings"
        )
    )

    fun checkFinderPermissions(context: Context): FinderPermissionStatus {
        val hasContacts = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        val hasCalendar = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        val hasFiles = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Environment.isExternalStorageManager()
            } catch (_: Throwable) {
                false
            }
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val hasUsage = DigitalWellbeingService.hasUsagePermission(context)
        return FinderPermissionStatus(
            hasContacts = hasContacts,
            hasCalendar = hasCalendar,
            hasAllFilesAccess = hasFiles,
            hasUsageStats = hasUsage,
            hasRootAccess = cachedRootGranted == true
        )
    }

    suspend fun requestRootAccess(): Boolean = withContext(Dispatchers.IO) {
        try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            val granted = exitCode == 0 && output.contains("uid=0")
            cachedRootGranted = granted
            granted
        } catch (_: Exception) {
            cachedRootGranted = false
            false
        }
    }

    suspend fun performOneUiFinderSearch(
        context: Context,
        query: String,
        includeRoot: Boolean = true
    ): FinderGlobalSearchBundle = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext FinderGlobalSearchBundle()

        val contacts = searchContacts(context, clean)
        val files = searchDeviceFiles(context, clean)
        val shortcuts = searchAppShortcuts(context, clean)
        val calendar = searchCalendarEvents(context, clean)
        val calc = evaluateMathExpression(clean)
        val rootResults = if (includeRoot && cachedRootGranted == true && clean.length >= 2) {
            searchRootSystemIndex(clean)
        } else {
            emptyList()
        }

        FinderGlobalSearchBundle(
            contacts = contacts,
            files = files,
            shortcuts = shortcuts,
            calendarEvents = calendar,
            rootResults = rootResults,
            calculatorAnswer = calc
        )
    }

    private fun searchContacts(context: Context, query: String): List<ContactSearchResult> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val results = mutableListOf<ContactSearchResult>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
        val args = arrayOf("%$query%", "%$query%")
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC, ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val seenNames = mutableSetOf<String>()
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val lookupIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                while (cursor.moveToNext() && results.size < 6) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                    val number = if (numIdx >= 0) cursor.getString(numIdx) ?: "" else ""
                    val lookupKey = if (lookupIdx >= 0) cursor.getString(lookupIdx) ?: "" else ""
                    if (name.isNotBlank() && seenNames.add("$name|$number")) {
                        val lookupUri = ContactsContract.Contacts.getLookupUri(id, lookupKey)?.toString() ?: ""
                        results.add(ContactSearchResult(id, name, number, lookupUri))
                    }
                }
            }
        } catch (_: Exception) {}
        return results
    }

    private fun searchCalendarEvents(context: Context, query: String): List<CalendarSearchResult> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        val results = mutableListOf<CalendarSearchResult>()
        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.EVENT_LOCATION
        )
        val selection = "${CalendarContract.Events.TITLE} LIKE ?"
        val args = arrayOf("%$query%")
        try {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                args,
                "${CalendarContract.Events.DTSTART} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CalendarContract.Events._ID)
                val titleIdx = cursor.getColumnIndex(CalendarContract.Events.TITLE)
                val startIdx = cursor.getColumnIndex(CalendarContract.Events.DTSTART)
                val locIdx = cursor.getColumnIndex(CalendarContract.Events.EVENT_LOCATION)
                while (cursor.moveToNext() && results.size < 4) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx) ?: "" else ""
                    val start = if (startIdx >= 0) cursor.getLong(startIdx) else 0L
                    val loc = if (locIdx >= 0) cursor.getString(locIdx) ?: "" else ""
                    if (title.isNotBlank()) {
                        results.add(CalendarSearchResult(id, title, start, loc))
                    }
                }
            }
        } catch (_: Exception) {}
        return results
    }

    private fun searchDeviceFiles(context: Context, query: String): List<DeviceFileSearchResult> {
        val results = mutableListOf<DeviceFileSearchResult>()
        val lower = query.lowercase(Locale.ROOT)
        // "screenshots" should also find files named "Screenshot_2026..." and the Screenshots folder contents
        val singular = if (lower.length > 3 && lower.endsWith("s")) lower.dropLast(1) else lower
        val maxResults = 18

        // 1. MediaStore query (gives content:// Uris that can be opened and thumbnailed)
        try {
            val uri = MediaStore.Files.getContentUri("external")
            val projection = mutableListOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.MIME_TYPE,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.MEDIA_TYPE,
                MediaStore.Files.FileColumns.DATE_MODIFIED
            ).toTypedArray()
            val selection: String
            val args: Array<String>
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                selection = "(${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR ${MediaStore.Files.FileColumns.RELATIVE_PATH} LIKE ?) AND ${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL"
                args = arrayOf("%$singular%", "%$singular%")
            } else {
                selection = "(${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? OR ${MediaStore.Files.FileColumns.DATA} LIKE ?) AND ${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL"
                args = arrayOf("%$singular%", "%/$singular%")
            }
            context.contentResolver.query(
                uri, projection, selection, args,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val typeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val dateIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                while (cursor.moveToNext() && results.size < maxResults) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                    val path = if (dataIdx >= 0) cursor.getString(dataIdx) ?: "" else ""
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val mediaType = if (typeIdx >= 0) cursor.getInt(typeIdx) else 0
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    if (name.isBlank()) continue
                    val baseUri = when (mediaType) {
                        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                        else -> uri
                    }
                    val contentUri = android.content.ContentUris.withAppendedId(baseUri, id).toString()
                    if (results.none { it.contentUri == contentUri || (path.isNotBlank() && it.path == path) }) {
                        results.add(DeviceFileSearchResult(name, path, mime, size, contentUri, false, date))
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. Direct external storage folder scan (folders + non-indexed files) if All Files Access is granted
        try {
            val rootDir = Environment.getExternalStorageDirectory()
            if (rootDir != null && rootDir.canRead()) {
                val targetFolders = listOf("Download", "Documents", "Pictures", "DCIM", "Music", "Movies")
                val candidates = mutableListOf<File>()
                for (folderName in targetFolders) {
                    val dir = File(rootDir, folderName)
                    if (!dir.exists() || !dir.canRead()) continue
                    if (folderName.lowercase(Locale.ROOT).contains(singular)) candidates.add(dir)
                    dir.listFiles()?.forEach { child ->
                        candidates.add(child)
                        // one level deeper (e.g. Pictures/Screenshots, DCIM/Camera)
                        if (child.isDirectory) child.listFiles()?.take(200)?.forEach { candidates.add(it) }
                    }
                }
                for (file in candidates) {
                    if (results.size >= maxResults) break
                    if (!file.name.lowercase(Locale.ROOT).contains(singular)) continue
                    if (results.any { it.path == file.absolutePath }) continue
                    val ext = file.extension.lowercase(Locale.ROOT)
                    val mime = if (file.isDirectory) "vnd.android.document/directory"
                        else android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
                    results.add(
                        DeviceFileSearchResult(
                            name = file.name,
                            path = file.absolutePath,
                            mimeType = mime,
                            sizeBytes = if (file.isDirectory) 0L else file.length(),
                            contentUri = "",
                            isDirectory = file.isDirectory,
                            dateModifiedSec = file.lastModified() / 1000L
                        )
                    )
                }
            }
        } catch (_: Exception) {}

        // Folders first, then visual media, then everything else (newest first)
        return results.sortedWith(
            compareByDescending<DeviceFileSearchResult> { it.isDirectory }
                .thenByDescending { it.isVisualMedia }
                .thenByDescending { it.dateModifiedSec }
        )
    }

    /** Resolves a shareable content:// Uri for a Finder file result (MediaStore Uri or FileProvider Uri). */
    fun resolveFileUri(context: Context, file: DeviceFileSearchResult): Uri? {
        if (file.contentUri.isNotBlank()) return file.contentUri.toUri()
        if (file.path.isBlank()) return null
        return try {
            androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                File(file.path)
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Opens a Finder file/media/folder result in the best matching app (Gallery, Photos, video
     * player, PDF viewer, Files app...). Returns false if nothing could handle it.
     */
    fun openDeviceFile(context: Context, file: DeviceFileSearchResult): Boolean {
        if (file.isDirectory) return openFolder(context, file.path)
        val uri = resolveFileUri(context, file) ?: return false
        val extension = file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (extension == "apk") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                return try {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                    true
                } catch (_: Exception) { false }
            }
            return try {
                context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                true
            } catch (_: Exception) { false }
        }
        val guessedMime = when (extension) {
            "apks" -> "application/zip"
            "xapk" -> "application/vnd.android.package-archive"
            else -> null
        }
        val mime = guessedMime
            ?: file.mimeType.takeIf { it.contains("/") && it != "*/*" }
            ?: context.contentResolver.getType(uri)
            ?: "*/*"
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(viewIntent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent.createChooser(viewIntent, "Open ${file.name}").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun openFolder(context: Context, absolutePath: String): Boolean {
        val root = try { Environment.getExternalStorageDirectory().absolutePath } catch (_: Exception) { "/storage/emulated/0" }
        val relative = absolutePath.removePrefix(root).trimStart('/')
        val docUri = Uri.parse(
            "content://com.android.externalstorage.documents/document/primary%3A" + Uri.encode(relative)
        )
        val attempts = listOf(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(docUri, "vnd.android.document/directory")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("samsung.myfiles.intent.action.LAUNCH_MY_FILES").apply {
                putExtra("samsung.myfiles.intent.extra.START_PATH", absolutePath)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            context.packageManager.getLaunchIntentForPackage("com.sec.android.app.myfiles")?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
            context.packageManager.getLaunchIntentForPackage("com.google.android.apps.nbu.files")?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) },
            context.packageManager.getLaunchIntentForPackage("com.google.android.documentsui")?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        )
        for (intent in attempts) {
            if (intent == null) continue
            try {
                context.startActivity(intent)
                return true
            } catch (_: Exception) {}
        }
        return false
    }

    private fun searchAppShortcuts(context: Context, query: String): List<AppShortcutSearchResult> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return emptyList()
        val results = mutableListOf<AppShortcutSearchResult>()
        try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return emptyList()
            val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager ?: return emptyList()
            if (!launcherApps.hasShortcutHostPermission()) return emptyList()

            val lower = query.lowercase(Locale.ROOT)
            val pm = context.packageManager
            for (user in userManager.userProfiles) {
                val shortcutQuery = LauncherApps.ShortcutQuery().apply {
                    setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                    )
                }
                val shortcuts: List<ShortcutInfo> = launcherApps.getShortcuts(shortcutQuery, user) ?: emptyList()
                for (info in shortcuts) {
                    val shortLabel = info.shortLabel?.toString() ?: ""
                    val longLabel = info.longLabel?.toString() ?: shortLabel
                    if (shortLabel.lowercase(Locale.ROOT).contains(lower) || longLabel.lowercase(Locale.ROOT).contains(lower)) {
                        val appLabel = try {
                            pm.getApplicationLabel(pm.getApplicationInfo(info.`package`, 0)).toString()
                        } catch (_: Exception) {
                            info.`package`
                        }
                        results.add(
                            AppShortcutSearchResult(
                                id = info.id,
                                packageName = info.`package`,
                                appLabel = appLabel,
                                shortLabel = shortLabel,
                                longLabel = longLabel
                            )
                        )
                        if (results.size >= 6) return results
                    }
                }
            }
        } catch (_: Exception) {}
        return results
    }

    private fun searchRootSystemIndex(query: String): List<RootSearchResult> {
        val results = mutableListOf<RootSearchResult>()
        val safeToken = query.replace(Regex("[^a-zA-Z0-9._-]"), "")
        if (safeToken.length < 2) return emptyList()
        try {
            val process = Runtime.getRuntime().exec(
                arrayOf("su", "-c", "pm list packages | grep -i $safeToken | head -n 4")
            )
            val lines = process.inputStream.bufferedReader().use { it.readLines() }
            process.waitFor()
            for (line in lines) {
                val pkg = line.removePrefix("package:").trim()
                if (pkg.isNotBlank()) {
                    results.add(
                        RootSearchResult(
                            title = "Root Package Inspector: $pkg",
                            subtitle = "Launch hidden activity or force-stop via Root Shell",
                            commandOrPath = pkg,
                            isPackageAction = true
                        )
                    )
                }
            }
        } catch (_: Exception) {}
        return results
    }

    fun launchRootPackageMain(context: Context, packageName: String) {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        try {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(safePkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return
            }
            Runtime.getRuntime().exec(arrayOf("su", "-c", "monkey -p $safePkg -c android.intent.category.LAUNCHER 1"))
        } catch (_: Exception) {}
    }

    fun evaluateMathExpression(query: String): String? {
        val rawTrimmed = query.trim()
        if (rawTrimmed.isEmpty()) return null
        // Single base literal conversion (#5): hex (0xFF), binary (0b101), or octal (017)
        val hexMatch = Regex("^0[xX]([0-9a-fA-F]+)$").matchEntire(rawTrimmed)
        if (hexMatch != null) {
            return hexMatch.groupValues[1].toLongOrNull(16)?.toString()
        }
        val binMatch = Regex("^0[bB]([01]+)$").matchEntire(rawTrimmed)
        if (binMatch != null) {
            return binMatch.groupValues[1].toLongOrNull(2)?.toString()
        }
        val octMatch = Regex("^0([0-7]{2,})$").matchEntire(rawTrimmed)
        if (octMatch != null) {
            return octMatch.groupValues[1].toLongOrNull(8)?.toString()
        }
        val trimmed = rawTrimmed.replace(" ", "").replace(',', '.')
        if (trimmed.length < 3) return null
        if (!trimmed.any { it == '+' || it == '-' || it == '*' || it == '/' || it == 'x' || it == '×' || it == '÷' }) return null
        // Replace inline hex/bin literals BEFORE turning 'x' into '*'
        var expr = Regex("0[xX]([0-9a-fA-F]+)").replace(trimmed) { m ->
            m.groupValues[1].toLongOrNull(16)?.toString() ?: m.value
        }
        expr = Regex("0[bB]([01]+)").replace(expr) { m ->
            m.groupValues[1].toLongOrNull(2)?.toString() ?: m.value
        }
        expr = expr.replace('×', '*').replace('x', '*').replace('÷', '/')
        if (!expr.all { it.isDigit() || it in charArrayOf('+', '-', '*', '/', '.', '(', ')') }) return null
        return try {
            val value = SimpleMathEvaluator.eval(expr)
            if (value.isNaN() || value.isInfinite()) null
            else if (value == value.toLong().toDouble()) value.toLong().toString()
            else String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        } catch (_: Exception) {
            null
        }
    }

    private fun getDynamicDeviceSettings(context: Context): List<SettingSearchResult> {
        cachedDynamicSettings?.let { return it }
        val collected = mutableListOf<SettingSearchResult>()
        val pm = context.packageManager
        val targetPackages = listOf(
            "com.android.settings",
            "com.samsung.android.forest",
            "com.google.android.apps.wellbeing",
            "com.samsung.android.lool",
            "com.samsung.android.app.routines"
        )
        val seenTitles = mutableSetOf<String>()
        for (pkg in targetPackages) {
            try {
                val queryIntent = Intent(Intent.ACTION_MAIN).apply { `package` = pkg }
                val activities = pm.queryIntentActivities(queryIntent, PackageManager.GET_META_DATA)
                for (resolveInfo in activities) {
                    val act = resolveInfo.activityInfo ?: continue
                    if (!act.exported) continue
                    val rawLabel = try {
                        resolveInfo.loadLabel(pm)?.toString()?.trim()
                    } catch (_: Throwable) {
                        null
                    }
                    val title = rawLabel?.takeIf { it.isNotBlank() } ?: continue
                    if (!seenTitles.add(title.lowercase(Locale.ROOT))) continue
                    val words = title.lowercase(Locale.ROOT)
                        .split(" ", "-", "_", "&", "/", "(", ")")
                        .filter { it.length >= 2 }
                    collected.add(
                        SettingSearchResult(
                            title = title,
                            description = "Open device setting directly",
                            intentAction = Settings.ACTION_SETTINGS,
                            keywords = words,
                            packageName = act.packageName,
                            activityClass = act.name,
                            category = when (pkg) {
                                "com.samsung.android.forest", "com.google.android.apps.wellbeing" -> "Digital Wellbeing"
                                "com.samsung.android.lool" -> "Device Care"
                                "com.samsung.android.app.routines" -> "Modes & Routines"
                                else -> "Device Settings"
                            }
                        )
                    )
                }
            } catch (_: Throwable) {}
        }
        // Also probe Samsung / Android settings via ACTION_APPLICATION_PREFERENCES & SYSTEM_SETTINGS intent categories
        try {
            val subIntent = Intent("android.intent.action.MAIN").apply {
                addCategory("com.android.settings.SHORTCUT")
                `package` = "com.android.settings"
            }
            val subList = pm.queryIntentActivities(subIntent, 0)
            for (resolveInfo in subList) {
                val act = resolveInfo.activityInfo ?: continue
                if (!act.exported) continue
                val title = try { resolveInfo.loadLabel(pm)?.toString()?.trim() } catch (_: Throwable) { null } ?: continue
                if (!seenTitles.add(title.lowercase(Locale.ROOT))) continue
                collected.add(
                    SettingSearchResult(
                        title = title,
                        description = "System settings shortcut",
                        intentAction = Settings.ACTION_SETTINGS,
                        keywords = title.lowercase(Locale.ROOT).split(" ", "-", "&", "/").filter { it.length >= 2 },
                        packageName = act.packageName,
                        activityClass = act.name,
                        category = "System Shortcut"
                    )
                )
            }
        } catch (_: Throwable) {}

        cachedDynamicSettings = collected
        return collected
    }

    fun searchSettings(
        query: String,
        isScribbleSearch: Boolean = false,
        context: Context? = null
    ): List<SettingSearchResult> {
        val cleanQuery = query.trim().lowercase(Locale.ROOT)
        if (cleanQuery.isBlank()) return emptyList()
        val queryWords = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }

        val dynamicPool = if (context != null && !isScribbleSearch) getDynamicDeviceSettings(context) else emptyList()
        val staticTitles = SYSTEM_SETTINGS.map { it.title.lowercase(Locale.ROOT) }.toSet()
        val combinedPool = SYSTEM_SETTINGS + dynamicPool.filter { it.title.lowercase(Locale.ROOT) !in staticTitles }

        return combinedPool.mapNotNull { setting ->
            val titleLower = setting.title.lowercase(Locale.ROOT)
            val descLower = setting.description.lowercase(Locale.ROOT)
            val catLower = setting.category.lowercase(Locale.ROOT)

            if (isScribbleSearch) {
                val matched = titleLower.startsWith(cleanQuery) ||
                    titleLower.split(" ", "-", "&").any { it.startsWith(cleanQuery) } ||
                    setting.keywords.any { it.startsWith(cleanQuery) }
                if (matched) setting to 100 else null
            } else {
                var score = 0
                if (titleLower == cleanQuery) score += 1000
                else if (titleLower.startsWith(cleanQuery)) score += 600
                else if (titleLower.contains(cleanQuery)) score += 380

                if (setting.keywords.any { it == cleanQuery }) score += 500
                else if (setting.keywords.any { it.startsWith(cleanQuery) }) score += 260
                else if (setting.keywords.any { it.contains(cleanQuery) }) score += 180

                if (descLower.contains(cleanQuery)) score += 120
                if (catLower.contains(cleanQuery)) score += 80

                if (score == 0 && queryWords.size > 1) {
                    val allWordsMatch = queryWords.all { w ->
                        titleLower.contains(w) ||
                            descLower.contains(w) ||
                            catLower.contains(w) ||
                            setting.keywords.any { it.contains(w) }
                    }
                    if (allWordsMatch) score += 220
                }
                if (score > 0) setting to score else null
            }
        }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.title.lowercase(Locale.ROOT) }
            .take(8)
    }

    fun launchSetting(context: Context, setting: SettingSearchResult) {
        val pm = context.packageManager
        // Samsung/Google Digital Wellbeing dedicated launch first when matching Digital Wellbeing
        if (setting.title.contains("Digital Wellbeing", ignoreCase = true) && setting.packageName == null) {
            for (wellbeingPkg in listOf("com.samsung.android.forest", "com.google.android.apps.wellbeing")) {
                try {
                    val intent = pm.getLaunchIntentForPackage(wellbeingPkg)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        return
                    }
                } catch (_: Throwable) {}
            }
        }
        if (setting.packageName != null && setting.activityClass != null) {
            try {
                val explicit = Intent().apply {
                    component = ComponentName(setting.packageName, setting.activityClass)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(explicit)
                return
            } catch (_: Throwable) {}
        }
        if (setting.packageName != null) {
            try {
                val pkgIntent = pm.getLaunchIntentForPackage(setting.packageName)
                if (pkgIntent != null) {
                    pkgIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(pkgIntent)
                    return
                }
            } catch (_: Throwable) {}
        }
        try {
            val actionIntent = Intent(setting.intentAction).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(actionIntent)
            return
        } catch (_: Throwable) {}
        try {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Throwable) {}
    }

    fun openGoogleSearchInChrome(context: Context, query: String) {
        val clean = query.trim()
        val searchUrl = "https://www.google.com/search?q=${Uri.encode(clean)}"
        val searchUri = searchUrl.toUri()
        try {
            val chromeIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
                setPackage("com.android.chrome")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chromeIntent)
            return
        } catch (_: Throwable) {}
        try {
            val browserIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
            return
        } catch (_: Throwable) {}
        try {
            val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, clean)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webSearchIntent)
        } catch (_: Throwable) {}
    }

    fun isPhoneNumberQuery(query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.length < 3) return false
        val digitsCount = trimmed.count { it.isDigit() }
        if (digitsCount < 3) return false
        val phoneCharCount = trimmed.count { it.isDigit() || it == '+' || it == '-' || it == '(' || it == ')' || it == ' ' || it == '.' }
        return (phoneCharCount.toFloat() / trimmed.length.toFloat()) >= 0.8f
    }

    fun getYouTubeSearchIntent(query: String): Intent {
        val intent = Intent(Intent.ACTION_VIEW)
        intent.data = Uri.parse("vnd.youtube:results?search_query=${Uri.encode(query)}")
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return intent
    }

    fun getYouTubeWebSearchIntent(query: String): Intent {
        val intent = Intent(Intent.ACTION_VIEW)
        intent.data = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return intent
    }
}

private object SimpleMathEvaluator {
    fun eval(str: String): Double {
        return object : Any() {
            var pos = -1
            var ch = 0

            fun nextChar() {
                ch = if (++pos < str.length) str[pos].code else -1
            }

            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) {
                    nextChar()
                    return true
                }
                return false
            }

            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                if (pos < str.length) throw RuntimeException("Unexpected: " + ch.toChar())
                return x
            }

            fun parseExpression(): Double {
                var x = parseTerm()
                while (true) {
                    when {
                        eat('+'.code) -> x += parseTerm()
                        eat('-'.code) -> x -= parseTerm()
                        else -> return x
                    }
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    when {
                        eat('*'.code) -> x *= parseFactor()
                        eat('/'.code) -> x /= parseFactor()
                        else -> return x
                    }
                }
            }

            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()
                var x: Double
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    eat(')'.code)
                } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
                    while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                    x = str.substring(startPos, pos).toDouble()
                } else {
                    throw RuntimeException("Unexpected: " + ch.toChar())
                }
                return x
            }
        }.parse()
    }
}
