package com.freelauncher.app.data.service

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.ContactsContract
import com.freelauncher.app.data.models.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Intelligent voice command engine with:
 * - Instant (<50ms) deterministic local + root commands (volume max, brightness max, toggles, WhatsApp chat)
 * - Persistent contact alias memory & multi-match disambiguation ("Which Didi?")
 * - Gemini natural-language intent fallback for typos & conversational requests
 */
object AetherCommandPetEngine {

    private const val MEMORY_PREFS = "aether_pet_memory"

    data class ContactCandidate(
        val name: String,
        val phone: String
    )

    sealed class ParsedCommand {
        data class SystemToggle(val target: String, val enable: Boolean) : ParsedCommand()
        data class Brightness(val percent: Int) : ParsedCommand()
        data class Volume(val level: String) : ParsedCommand() // "max", "min", "up", "down", or "0..100"
        data class ActionShortcut(val action: String) : ParsedCommand()
        data class CallContact(val query: String) : ParsedCommand()
        data class SendSms(val recipient: String, val message: String) : ParsedCommand()
        data class SendWhatsApp(val recipient: String, val message: String) : ParsedCommand()
        data class OpenApp(val query: String) : ParsedCommand()
        data object Unknown : ParsedCommand()
    }

    sealed class ExecutionResult {
        data class Done(val message: String) : ExecutionResult()
        data class DisambiguationNeeded(
            val actionType: String, // "call", "whatsapp", "sms"
            val query: String,
            val extraMessage: String,
            val candidates: List<ContactCandidate>
        ) : ExecutionResult()
    }

    fun parseCommand(rawInput: String): ParsedCommand {
        val text = rawInput.trim()
        if (text.isBlank()) return ParsedCommand.Unknown
        val lower = text.lowercase()

        // Volume commands: "volume max", "turn volume to max", "mute", "volume 70%"
        if (lower.contains("volume") || lower.contains("sound") || lower == "mute" || lower == "unmute") {
            return when {
                lower.contains("max") || lower.contains("full") || lower.contains("100") -> ParsedCommand.Volume("max")
                lower.contains("mute") || lower.contains("silent") || lower.contains("min") || lower.contains("zero") -> ParsedCommand.Volume("min")
                lower.contains("up") || lower.contains("louder") || lower.contains("increase") -> ParsedCommand.Volume("up")
                lower.contains("down") || lower.contains("quieter") || lower.contains("decrease") -> ParsedCommand.Volume("down")
                else -> {
                    val pct = Regex("""(\d{1,3})""").find(lower)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 100)
                    if (pct != null) ParsedCommand.Volume(pct.toString()) else ParsedCommand.Volume("up")
                }
            }
        }

        // Brightness commands: "brightness max", "take brightness to the max", "brightness 80"
        if (lower.contains("brightness") || lower.contains("screen bright") || lower.contains("dim screen")) {
            return when {
                lower.contains("max") || lower.contains("full") || lower.contains("100") -> ParsedCommand.Brightness(100)
                lower.contains("min") || lower.contains("low") || lower.contains("dim") -> ParsedCommand.Brightness(10)
                else -> {
                    val pct = Regex("""(\d{1,3})""").find(lower)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 100) ?: 65
                    ParsedCommand.Brightness(pct)
                }
            }
        }

        // System toggles
        val toggleMap = mapOf(
            "wifi" to "wifi", "wi-fi" to "wifi",
            "bluetooth" to "bluetooth", "bt" to "bluetooth",
            "dnd" to "dnd", "do not disturb" to "dnd",
            "dark mode" to "dark", "dark theme" to "dark",
            "airplane" to "airplane", "flight mode" to "airplane"
        )
        for ((keyword, canonical) in toggleMap) {
            if (lower.contains(keyword)) {
                return when {
                    lower.contains("on") || lower.contains("enable") || lower.contains("start") ->
                        ParsedCommand.SystemToggle(canonical, true)
                    lower.contains("off") || lower.contains("disable") || lower.contains("stop") ->
                        ParsedCommand.SystemToggle(canonical, false)
                    else -> continue
                }
            }
        }

        if (lower == "lock" || lower == "sleep" || lower == "screen off" || lower == "turn off screen") {
            return ParsedCommand.ActionShortcut("sleep")
        }
        if (lower.contains("screenshot")) {
            return ParsedCommand.ActionShortcut("screenshot")
        }

        // Direct WhatsApp chat: "open whatsapp chat with <name>", "whatsapp <name> <msg>", "message <name> on whatsapp"
        val waChatMatch = Regex("""(?:open\s+)?whatsapp\s+(?:chat\s+(?:with\s+)?|to\s+)?([a-zA-Z0-9_.\- ]+?)(?:\s+saying\s+(.+))?$""", RegexOption.IGNORE_CASE).matchEntire(text)
        if (waChatMatch != null && !lower.startsWith("open whatsapp$")) {
            val who = waChatMatch.groupValues[1].trim()
            val msg = waChatMatch.groupValues[2].trim()
            if (who.isNotEmpty() && who.lowercase() != "chat") {
                return ParsedCommand.SendWhatsApp(who, msg)
            }
        }
        val waOnMatch = Regex("""^(?:message|text|chat|dm)\s+(.+?)\s+on\s+whatsapp(?:\s+(.+))?$""", RegexOption.IGNORE_CASE).matchEntire(text)
        if (waOnMatch != null) {
            return ParsedCommand.SendWhatsApp(waOnMatch.groupValues[1].trim(), waOnMatch.groupValues[2].trim())
        }

        // Call
        if (lower.startsWith("call ")) {
            val who = text.substring(5).trim()
            if (who.isNotEmpty()) return ParsedCommand.CallContact(who)
        }

        // SMS
        val smsMatch = Regex("""^(?:text|sms)\s+(\S+)(?:\s+(.+))?$""", RegexOption.IGNORE_CASE).matchEntire(text)
        if (smsMatch != null) {
            return ParsedCommand.SendSms(smsMatch.groupValues[1], smsMatch.groupValues[2].trim())
        }

        // Explicit open/launch app
        if (lower.startsWith("open ")) return ParsedCommand.OpenApp(text.substring(5).trim())
        if (lower.startsWith("launch ")) return ParsedCommand.OpenApp(text.substring(7).trim())

        return ParsedCommand.Unknown
    }

    suspend fun execute(
        context: Context,
        rawInput: String,
        installedApps: List<AppItem>,
        geminiApiKey: String = "",
        onLaunchApp: (AppItem) -> Unit
    ): ExecutionResult = withContext(Dispatchers.IO) {
        var cmd = parseCommand(rawInput)
        if (cmd is ParsedCommand.Unknown) {
            // Try direct app match if short 1-2 words
            val directApp = InstalledAppMatcher.matchApps(installedApps, rawInput.trim(), limit = 1).firstOrNull()
            if (directApp != null && directApp.label.equals(rawInput.trim(), ignoreCase = true)) {
                cmd = ParsedCommand.OpenApp(rawInput.trim())
            } else if (geminiApiKey.isNotBlank()) {
                cmd = parseWithGeminiFallback(geminiApiKey, rawInput)
            }
        }
        executeParsed(context, cmd, installedApps, onLaunchApp)
    }

    suspend fun executeForCandidate(
        context: Context,
        actionType: String,
        query: String,
        extraMessage: String,
        candidate: ContactCandidate
    ): ExecutionResult = withContext(Dispatchers.IO) {
        // Save contact preference in memory!
        context.getSharedPreferences(MEMORY_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("contact_${query.trim().lowercase()}", candidate.phone)
            .putString("contact_name_${query.trim().lowercase()}", candidate.name)
            .apply()

        when (actionType) {
            "call" -> {
                launchDial(context, candidate.phone)
                ExecutionResult.Done("Calling ${candidate.name}")
            }
            "whatsapp" -> {
                launchWhatsApp(context, candidate.phone, extraMessage)
                ExecutionResult.Done("WhatsApp -> ${candidate.name}")
            }
            else -> {
                launchSms(context, candidate.phone, extraMessage)
                ExecutionResult.Done("SMS -> ${candidate.name}")
            }
        }
    }

    private suspend fun executeParsed(
        context: Context,
        cmd: ParsedCommand,
        installedApps: List<AppItem>,
        onLaunchApp: (AppItem) -> Unit
    ): ExecutionResult {
        return when (cmd) {
            is ParsedCommand.Volume -> {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (am != null) {
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                    val target = when (cmd.level) {
                        "max" -> max
                        "min" -> 0
                        "up" -> (cur + (max / 6).coerceAtLeast(1)).coerceAtMost(max)
                        "down" -> (cur - (max / 6).coerceAtLeast(1)).coerceAtLeast(0)
                        else -> ((cmd.level.toIntOrNull() ?: 50) * max / 100f).toInt().coerceIn(0, max)
                    }
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
                    ExecutionResult.Done("Volume ${((target.toFloat() / max.coerceAtLeast(1)) * 100).toInt()}%")
                } else {
                    ExecutionResult.Done("AudioManager unavailable")
                }
            }
            is ParsedCommand.Brightness -> {
                val v = ((cmd.percent / 100f) * 255f).toInt().coerceIn(5, 255)
                val ok = runSu("settings put system screen_brightness_mode 0; settings put system screen_brightness $v")
                ExecutionResult.Done(if (ok) "Brightness ${cmd.percent}%" else "Brightness update failed")
            }
            is ParsedCommand.SystemToggle -> {
                val sh = when (cmd.target) {
                    "wifi" -> "svc wifi ${if (cmd.enable) "enable" else "disable"}"
                    "bluetooth" -> "svc bluetooth ${if (cmd.enable) "enable" else "disable"}"
                    "dnd" -> "cmd notification set_dnd ${if (cmd.enable) "priority" else "off"}"
                    "dark" -> "cmd uimode night ${if (cmd.enable) "yes" else "no"}"
                    "airplane" -> "cmd connectivity airplane-mode ${if (cmd.enable) "enable" else "disable"}"
                    else -> ""
                }
                ExecutionResult.Done(if (runSu(sh)) "${cmd.target.uppercase()} ${if (cmd.enable) "ON" else "OFF"}" else "Root toggle failed")
            }
            is ParsedCommand.ActionShortcut -> {
                val sh = when (cmd.action) {
                    "sleep" -> "input keyevent 223"
                    "screenshot" -> "input keyevent 120"
                    else -> ""
                }
                ExecutionResult.Done(if (runSu(sh)) "Done: ${cmd.action}" else "Root action failed")
            }
            is ParsedCommand.CallContact -> resolveOrAsk(context, "call", cmd.query, "")
            is ParsedCommand.SendWhatsApp -> resolveOrAsk(context, "whatsapp", cmd.recipient, cmd.message)
            is ParsedCommand.SendSms -> resolveOrAsk(context, "sms", cmd.recipient, cmd.message)
            is ParsedCommand.OpenApp -> {
                val match = InstalledAppMatcher.matchApps(installedApps, cmd.query, limit = 1).firstOrNull()
                if (match != null) {
                    withContext(Dispatchers.Main) { onLaunchApp(match) }
                    ExecutionResult.Done("Opening ${match.label}")
                } else {
                    ExecutionResult.Done("No app matched '${cmd.query}'")
                }
            }
            ParsedCommand.Unknown -> ExecutionResult.Done("Couldn't match command")
        }
    }

    private suspend fun resolveOrAsk(
        context: Context,
        actionType: String,
        query: String,
        extraMessage: String
    ): ExecutionResult {
        val key = query.trim().lowercase()
        val mem = context.getSharedPreferences(MEMORY_PREFS, Context.MODE_PRIVATE)
        val savedPhone = mem.getString("contact_$key", null)
        val savedName = mem.getString("contact_name_$key", null) ?: query
        if (!savedPhone.isNullOrBlank()) {
            return when (actionType) {
                "call" -> { launchDial(context, savedPhone); ExecutionResult.Done("Calling $savedName") }
                "whatsapp" -> { launchWhatsApp(context, savedPhone, extraMessage); ExecutionResult.Done("WhatsApp -> $savedName") }
                else -> { launchSms(context, savedPhone, extraMessage); ExecutionResult.Done("SMS -> $savedName") }
            }
        }

        val matches = findMatchingContacts(context, query)
        return when {
            matches.size == 1 -> {
                val c = matches.first()
                when (actionType) {
                    "call" -> { launchDial(context, c.phone); ExecutionResult.Done("Calling ${c.name}") }
                    "whatsapp" -> { launchWhatsApp(context, c.phone, extraMessage); ExecutionResult.Done("WhatsApp -> ${c.name}") }
                    else -> { launchSms(context, c.phone, extraMessage); ExecutionResult.Done("SMS -> ${c.name}") }
                }
            }
            matches.size > 1 -> ExecutionResult.DisambiguationNeeded(actionType, query, extraMessage, matches.take(4))
            else -> {
                val rawDigits = query.filter { it.isDigit() || it == '+' }
                if (rawDigits.length >= 7) {
                    when (actionType) {
                        "call" -> { launchDial(context, rawDigits); ExecutionResult.Done("Calling $rawDigits") }
                        "whatsapp" -> { launchWhatsApp(context, rawDigits, extraMessage); ExecutionResult.Done("WhatsApp -> $rawDigits") }
                        else -> { launchSms(context, rawDigits, extraMessage); ExecutionResult.Done("SMS -> $rawDigits") }
                    }
                } else {
                    ExecutionResult.Done("No contact found for '$query'")
                }
            }
        }
    }

    private suspend fun parseWithGeminiFallback(apiKey: String, speech: String): ParsedCommand {
        val prompt = """Convert this voice command into ONE compact JSON object:
{"action":"volume|brightness|wifi|bluetooth|dnd|dark|call|whatsapp|sms|open_app|sleep|screenshot","target":"contact or app or on/off","value":"optional message or max/min/number"}
Command: "$speech"
Output ONLY JSON, no markdown."""
        val raw = GeminiService.callGeminiText(apiKey, prompt) ?: return ParsedCommand.Unknown
        return try {
            val cleaned = raw.substringAfter("{").substringBeforeLast("}")
            val obj = JSONObject("{$cleaned}")
            val act = obj.optString("action").lowercase()
            val target = obj.optString("target")
            val value = obj.optString("value")
            when (act) {
                "volume" -> ParsedCommand.Volume(value.ifBlank { target }.ifBlank { "up" })
                "brightness" -> {
                    val v = value.ifBlank { target }.lowercase()
                    val pct = if (v.contains("max")) 100 else if (v.contains("min")) 10 else v.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 100) ?: 65
                    ParsedCommand.Brightness(pct)
                }
                "wifi", "bluetooth", "dnd", "dark" -> ParsedCommand.SystemToggle(act, target.lowercase() != "off" && value.lowercase() != "off")
                "call" -> if (target.isNotBlank()) ParsedCommand.CallContact(target) else ParsedCommand.Unknown
                "whatsapp" -> if (target.isNotBlank()) ParsedCommand.SendWhatsApp(target, value) else ParsedCommand.Unknown
                "sms" -> if (target.isNotBlank()) ParsedCommand.SendSms(target, value) else ParsedCommand.Unknown
                "open_app" -> if (target.isNotBlank()) ParsedCommand.OpenApp(target) else ParsedCommand.Unknown
                "sleep", "screenshot" -> ParsedCommand.ActionShortcut(act)
                else -> ParsedCommand.Unknown
            }
        } catch (_: Throwable) {
            ParsedCommand.Unknown
        }
    }

    private suspend fun launchDial(context: Context, phone: String) = withContext(Dispatchers.Main) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    }

    private suspend fun launchSms(context: Context, phone: String, msg: String) = withContext(Dispatchers.Main) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
            if (msg.isNotBlank()) putExtra("sms_body", msg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private suspend fun launchWhatsApp(context: Context, phone: String, msg: String) = withContext(Dispatchers.Main) {
        val digits = phone.filter { it.isDigit() }
        val url = if (msg.isNotBlank()) "https://wa.me/$digits?text=${Uri.encode(msg)}" else "https://wa.me/$digits"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    }

    private fun runSu(command: String): Boolean {
        if (command.isBlank()) return false
        return try {
            Runtime.getRuntime().exec(arrayOf("su", "-c", command)).waitFor() == 0
        } catch (_: Throwable) {
            false
        }
    }

    private fun findMatchingContacts(context: Context, nameQuery: String): List<ContactCandidate> {
        val list = mutableListOf<ContactCandidate>()
        try {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val proj = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val sel = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            context.contentResolver.query(uri, proj, sel, arrayOf("%$nameQuery%"), null)?.use { c ->
                val seen = HashSet<String>()
                while (c.moveToNext()) {
                    val name = c.getString(0)?.trim().orEmpty()
                    val num = c.getString(1)?.trim().orEmpty()
                    if (name.isNotEmpty() && num.isNotEmpty() && seen.add("$name|$num")) {
                        list.add(ContactCandidate(name, num))
                    }
                }
            }
        } catch (_: Throwable) {}
        return list
    }
}
