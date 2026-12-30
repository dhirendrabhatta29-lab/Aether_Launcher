package com.freelauncher.app.data.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import com.freelauncher.app.data.models.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Instant (<50ms) deterministic local + root command parser & executor inspired by MuseDive.
 */
object AetherCommandPetEngine {

    sealed class ParsedCommand {
        data class SystemToggle(val target: String, val enable: Boolean) : ParsedCommand()
        data class Brightness(val percent: Int) : ParsedCommand()
        data class ActionShortcut(val action: String) : ParsedCommand()
        data class CallContact(val query: String) : ParsedCommand()
        data class SendSms(val recipient: String, val message: String) : ParsedCommand()
        data class SendWhatsApp(val recipient: String, val message: String) : ParsedCommand()
        data class OpenApp(val query: String) : ParsedCommand()
        data object Unknown : ParsedCommand()
    }

    fun parseCommand(rawInput: String): ParsedCommand {
        val text = rawInput.trim()
        if (text.isBlank()) return ParsedCommand.Unknown
        val lower = text.lowercase()

        // System toggles
        val toggleMap = mapOf(
            "wifi" to "wifi",
            "wi-fi" to "wifi",
            "bluetooth" to "bluetooth",
            "bt" to "bluetooth",
            "dnd" to "dnd",
            "do not disturb" to "dnd",
            "dark mode" to "dark",
            "dark" to "dark",
            "airplane" to "airplane",
            "flight mode" to "airplane"
        )
        for ((keyword, canonical) in toggleMap) {
            if (lower.contains(keyword)) {
                return when {
                    lower.endsWith(" on") || lower.contains("enable ") || lower.contains("turn on") ->
                        ParsedCommand.SystemToggle(canonical, true)
                    lower.endsWith(" off") || lower.contains("disable ") || lower.contains("turn off") ->
                        ParsedCommand.SystemToggle(canonical, false)
                    else -> continue
                }
            }
        }

        // Brightness
        val brightMatch = Regex("""brightness\s+(?:to\s+)?(\d{1,3})%?""", RegexOption.IGNORE_CASE).find(text)
        if (brightMatch != null) {
            val pct = brightMatch.groupValues[1].toIntOrNull()?.coerceIn(1, 100) ?: 50
            return ParsedCommand.Brightness(pct)
        }

        // Quick actions
        if (lower == "lock" || lower == "sleep" || lower == "screen off") {
            return ParsedCommand.ActionShortcut("sleep")
        }
        if (lower == "screenshot" || lower == "take screenshot") {
            return ParsedCommand.ActionShortcut("screenshot")
        }

        // Call
        if (lower.startsWith("call ")) {
            val who = text.substring(5).trim()
            if (who.isNotEmpty()) return ParsedCommand.CallContact(who)
        }

        // WhatsApp: "whatsapp <name> <msg>" or "wa <name> <msg>"
        val waMatch = Regex("""^(?:whatsapp|wa)\s+(\S+)(?:\s+(.+))?$""", RegexOption.IGNORE_CASE).matchEntire(text)
        if (waMatch != null) {
            return ParsedCommand.SendWhatsApp(waMatch.groupValues[1], waMatch.groupValues[2].trim())
        }

        // SMS: "text <name> <msg>" or "sms <name> <msg>"
        val smsMatch = Regex("""^(?:text|sms)\s+(\S+)(?:\s+(.+))?$""", RegexOption.IGNORE_CASE).matchEntire(text)
        if (smsMatch != null) {
            return ParsedCommand.SendSms(smsMatch.groupValues[1], smsMatch.groupValues[2].trim())
        }

        // App launch ("open <app>" or direct app name)
        val appQuery = if (lower.startsWith("open ")) text.substring(5).trim()
        else if (lower.startsWith("launch ")) text.substring(7).trim()
        else text
        return ParsedCommand.OpenApp(appQuery)
    }

    suspend fun execute(
        context: Context,
        rawInput: String,
        installedApps: List<AppItem>,
        onLaunchApp: (AppItem) -> Unit
    ): String = withContext(Dispatchers.IO) {
        when (val cmd = parseCommand(rawInput)) {
            is ParsedCommand.SystemToggle -> {
                val sh = when (cmd.target) {
                    "wifi" -> "svc wifi ${if (cmd.enable) "enable" else "disable"}"
                    "bluetooth" -> "svc bluetooth ${if (cmd.enable) "enable" else "disable"}"
                    "dnd" -> "cmd notification set_dnd ${if (cmd.enable) "priority" else "off"}"
                    "dark" -> "cmd uimode night ${if (cmd.enable) "yes" else "no"}"
                    "airplane" -> "cmd connectivity airplane-mode ${if (cmd.enable) "enable" else "disable"}"
                    else -> ""
                }
                val ok = runSu(sh)
                if (ok) "${cmd.target.uppercase()} ${if (cmd.enable) "ON" else "OFF"}" else "Root command failed"
            }
            is ParsedCommand.Brightness -> {
                val v = ((cmd.percent / 100f) * 255f).toInt().coerceIn(5, 255)
                val ok = runSu("settings put system screen_brightness $v")
                if (ok) "Brightness ${cmd.percent}%" else "Brightness update failed"
            }
            is ParsedCommand.ActionShortcut -> {
                val sh = when (cmd.action) {
                    "sleep" -> "input keyevent 223"
                    "screenshot" -> "input keyevent 120"
                    else -> ""
                }
                if (runSu(sh)) "Done: ${cmd.action}" else "Root action failed"
            }
            is ParsedCommand.CallContact -> {
                val num = resolvePhone(context, cmd.query) ?: cmd.query.filter { it.isDigit() || it == '+' }
                if (num.isBlank()) return@withContext "No number found for ${cmd.query}"
                withContext(Dispatchers.Main) {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                "Dialing ${cmd.query}"
            }
            is ParsedCommand.SendSms -> {
                val num = resolvePhone(context, cmd.recipient) ?: cmd.recipient.filter { it.isDigit() || it == '+' }
                if (num.isBlank()) return@withContext "No number found for ${cmd.recipient}"
                withContext(Dispatchers.Main) {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$num")).apply {
                        putExtra("sms_body", cmd.message)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                "SMS to ${cmd.recipient}"
            }
            is ParsedCommand.SendWhatsApp -> {
                val num = (resolvePhone(context, cmd.recipient) ?: cmd.recipient).filter { it.isDigit() }
                if (num.isBlank()) return@withContext "No WhatsApp number for ${cmd.recipient}"
                withContext(Dispatchers.Main) {
                    val url = "https://wa.me/$num?text=${Uri.encode(cmd.message)}"
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                "WhatsApp -> ${cmd.recipient}"
            }
            is ParsedCommand.OpenApp -> {
                val match = InstalledAppMatcher.matchApps(installedApps, cmd.query, limit = 1).firstOrNull()
                if (match != null) {
                    withContext(Dispatchers.Main) { onLaunchApp(match) }
                    "Opening ${match.label}"
                } else {
                    "No app matched '${cmd.query}'"
                }
            }
            ParsedCommand.Unknown -> "Try: 'wifi off', 'call Mom', 'open Chrome'"
        }
    }

    private fun runSu(command: String): Boolean {
        if (command.isBlank()) return false
        return try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
            p.waitFor() == 0
        } catch (_: Throwable) {
            false
        }
    }

    private fun resolvePhone(context: Context, nameQuery: String): String? {
        return try {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val proj = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val sel = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            context.contentResolver.query(uri, proj, sel, arrayOf("%$nameQuery%"), null)?.use { c ->
                if (c.moveToFirst()) c.getString(1) else null
            }
        } catch (_: Throwable) {
            null
        }
    }
}
