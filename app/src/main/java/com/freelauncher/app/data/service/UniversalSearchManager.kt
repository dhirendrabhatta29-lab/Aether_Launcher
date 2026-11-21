package com.freelauncher.app.data.service

import android.Manifest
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
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SettingSearchResult(
    val title: String,
    val description: String,
    val intentAction: String,
    val keywords: List<String>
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
    val sizeBytes: Long
)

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

    private val SYSTEM_SETTINGS = listOf(
        SettingSearchResult(
            title = "Wi-Fi & Internet",
            description = "Manage Wi-Fi networks and connection",
            intentAction = Settings.ACTION_WIFI_SETTINGS,
            keywords = listOf("wifi", "wi-fi", "internet", "wireless", "network", "hotspot", "wlan", "broadband", "online")
        ),
        SettingSearchResult(
            title = "Bluetooth",
            description = "Pair devices, headphones, and accessories",
            intentAction = Settings.ACTION_BLUETOOTH_SETTINGS,
            keywords = listOf("bluetooth", "bt", "pair", "wireless", "audio", "headphones", "earbuds", "speaker", "device")
        ),
        SettingSearchResult(
            title = "Display & Brightness",
            description = "Dark theme, screen timeout, font size",
            intentAction = Settings.ACTION_DISPLAY_SETTINGS,
            keywords = listOf("display", "brightness", "screen", "dark", "theme", "light", "font", "timeout", "sleep", "night", "wallpaper")
        ),
        SettingSearchResult(
            title = "Sound & Vibration",
            description = "Volume, ringtones, silent mode, haptics",
            intentAction = Settings.ACTION_SOUND_SETTINGS,
            keywords = listOf("sound", "volume", "vibrate", "vibration", "ringtone", "silent", "mute", "audio", "media", "alarm", "notification", "haptic")
        ),
        SettingSearchResult(
            title = "Battery & Power",
            description = "Battery saver, battery usage and health",
            intentAction = Settings.ACTION_BATTERY_SAVER_SETTINGS,
            keywords = listOf("battery", "power", "charge", "charging", "saver", "percentage", "energy", "drain", "optimize")
        ),
        SettingSearchResult(
            title = "Apps & Notifications",
            description = "Permissions, default apps, recent apps",
            intentAction = Settings.ACTION_APPLICATION_SETTINGS,
            keywords = listOf("apps", "applications", "permissions", "default", "uninstall", "installed", "notification", "alerts")
        ),
        SettingSearchResult(
            title = "Storage & Memory",
            description = "Internal storage, free space, cached files",
            intentAction = Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            keywords = listOf("storage", "memory", "space", "ram", "disk", "clean", "files", "sd card", "internal")
        ),
        SettingSearchResult(
            title = "Security & Biometrics",
            description = "Screen lock, fingerprint, face recognition",
            intentAction = Settings.ACTION_SECURITY_SETTINGS,
            keywords = listOf("security", "lock", "screen lock", "fingerprint", "biometric", "face", "pin", "password", "pattern", "privacy")
        ),
        SettingSearchResult(
            title = "Location & GPS",
            description = "Location access, accuracy, GPS",
            intentAction = Settings.ACTION_LOCATION_SOURCE_SETTINGS,
            keywords = listOf("location", "gps", "maps", "tracking", "position", "geo")
        ),
        SettingSearchResult(
            title = "Accessibility",
            description = "Screen reader, magnification, interaction controls",
            intentAction = Settings.ACTION_ACCESSIBILITY_SETTINGS,
            keywords = listOf("accessibility", "talkback", "caption", "contrast", "vision", "hearing", "dexterity")
        ),
        SettingSearchResult(
            title = "Date & Time",
            description = "Time zone, 24-hour format, clock sync",
            intentAction = Settings.ACTION_DATE_SETTINGS,
            keywords = listOf("date", "time", "clock", "timezone", "zone", "24 hour", "format")
        ),
        SettingSearchResult(
            title = "Airplane Mode & Cellular",
            description = "Mobile networks, SIM cards, flight mode",
            intentAction = Settings.ACTION_AIRPLANE_MODE_SETTINGS,
            keywords = listOf("airplane", "flight", "cellular", "sim", "mobile data", "roaming", "carrier")
        ),
        SettingSearchResult(
            title = "Language & Input",
            description = "Keyboards, languages, voice typing",
            intentAction = Settings.ACTION_LOCALE_SETTINGS,
            keywords = listOf("language", "keyboard", "input", "typing", "speech", "dictionary", "spell")
        ),
        SettingSearchResult(
            title = "Privacy & Permissions",
            description = "Camera, microphone, and permission manager",
            intentAction = Settings.ACTION_PRIVACY_SETTINGS,
            keywords = listOf("privacy", "permission", "camera", "microphone", "mic", "access")
        ),
        SettingSearchResult(
            title = "About Phone & System",
            description = "Android version, device status, software updates",
            intentAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
            keywords = listOf("about", "phone", "system", "android", "version", "update", "model", "build", "info", "device")
        ),
        SettingSearchResult(
            title = "Developer Options",
            description = "USB debugging, animation scales, dev tools",
            intentAction = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
            keywords = listOf("developer", "debug", "usb", "options", "dev", "adb", "animation")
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

        // 1. Direct external storage folders scan (Documents, Download, DCIM, Pictures) if All Files Access is granted
        try {
            val rootDir = Environment.getExternalStorageDirectory()
            if (rootDir != null && rootDir.canRead()) {
                val targetFolders = listOf("Download", "Documents", "Pictures", "DCIM", "Music")
                for (folderName in targetFolders) {
                    val dir = File(rootDir, folderName)
                    if (dir.exists() && dir.canRead()) {
                        dir.listFiles()?.forEach { file ->
                            if (results.size < 8 && file.name.lowercase(Locale.ROOT).contains(lower)) {
                                results.add(
                                    DeviceFileSearchResult(
                                        name = file.name,
                                        path = file.absolutePath,
                                        mimeType = if (file.isDirectory) " folder" else file.extension.uppercase(Locale.ROOT),
                                        sizeBytes = file.length()
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. MediaStore fallback query
        if (results.size < 6) {
            try {
                val uri = MediaStore.Files.getContentUri("external")
                val projection = arrayOf(
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.DATA,
                    MediaStore.Files.FileColumns.MIME_TYPE,
                    MediaStore.Files.FileColumns.SIZE
                )
                val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
                val args = arrayOf("%$query%")
                context.contentResolver.query(uri, projection, selection, args, "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC")?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val dataIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    val mimeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    while (cursor.moveToNext() && results.size < 8) {
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "" else ""
                        val path = if (dataIdx >= 0) cursor.getString(dataIdx) ?: "" else ""
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "File" else "File"
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                        if (name.isNotBlank() && results.none { it.path == path && it.name == name }) {
                            results.add(DeviceFileSearchResult(name, path, mime, size))
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        return results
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
        val trimmed = query.trim().replace(" ", "")
        if (trimmed.length < 3) return null
        if (!trimmed.any { it == '+' || it == '-' || it == '*' || it == '/' || it == 'x' || it == '×' || it == '÷' }) return null
        val normalized = trimmed.replace('×', '*').replace('x', '*').replace('÷', '/')
        if (!normalized.all { it.isDigit() || it in charArrayOf('+', '-', '*', '/', '.', '(', ')') }) return null
        return try {
            val value = SimpleMathEvaluator.eval(normalized)
            if (value.isNaN() || value.isInfinite()) null
            else if (value == value.toLong().toDouble()) value.toLong().toString()
            else String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        } catch (_: Exception) {
            null
        }
    }

    fun searchSettings(query: String, isScribbleSearch: Boolean = false): List<SettingSearchResult> {
        val cleanQuery = query.trim().lowercase(Locale.ROOT)
        if (cleanQuery.isBlank()) return emptyList()

        return SYSTEM_SETTINGS.filter { setting ->
            val titleLower = setting.title.lowercase(Locale.ROOT)
            val descLower = setting.description.lowercase(Locale.ROOT)
            if (isScribbleSearch) {
                titleLower.startsWith(cleanQuery) ||
                titleLower.split(" ", "-", "&").any { it.startsWith(cleanQuery) } ||
                setting.keywords.any { it.startsWith(cleanQuery) }
            } else {
                titleLower.contains(cleanQuery) ||
                descLower.contains(cleanQuery) ||
                setting.keywords.any { it.contains(cleanQuery) || cleanQuery.contains(it) }
            }
        }.take(5)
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
