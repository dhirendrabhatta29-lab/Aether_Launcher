package com.freelauncher.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.freelauncher.app.ui.util.RootPowerToolkit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Clean-URL Link Router (#17).
 * Strips known tracking parameters locally before forwarding links to the user's preferred browser
 * (auto-thawing the browser first if frozen via Smart Freeze).
 */
class LinkRouterActivity : Activity() {

    companion object {
        const val PREFS_NAME = "aether_link_router_prefs"
        const val KEY_PREFERRED_BROWSER = "preferred_browser_pkg"

        private val TRACKING_PARAMS = setOf(
            "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
            "utm_id", "utm_name", "fbclid", "gclid", "dclid", "msclkid", "yclid",
            "mc_cid", "mc_eid", "igshid", "si", "ref_src", "ref_url", "spm", "_hsenc", "_hsmi"
        )

        fun cleanUrl(raw: String): String {
            val uri = try { Uri.parse(raw) } catch (_: Throwable) { return raw }
            val scheme = uri.scheme?.lowercase() ?: return raw
            if (scheme != "http" && scheme != "https") return raw
            val names = try { uri.queryParameterNames } catch (_: Throwable) { return raw }
            if (names.isEmpty()) return raw

            val filtered = names.filterNot { name ->
                val lower = name.lowercase()
                lower in TRACKING_PARAMS || lower.startsWith("utm_")
            }
            if (filtered.size == names.size) return raw

            val builder = uri.buildUpon().clearQuery()
            for (param in filtered) {
                for (value in uri.getQueryParameters(param)) {
                    builder.appendQueryParameter(param, value)
                }
            }
            return builder.build().toString()
        }

        fun getPreferredBrowser(context: Context): String =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PREFERRED_BROWSER, "") ?: ""

        fun setPreferredBrowser(context: Context, packageName: String) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PREFERRED_BROWSER, packageName)
                .apply()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rawUrl = intent?.dataString
        if (rawUrl.isNullOrBlank()) {
            finish()
            return
        }
        val cleaned = cleanUrl(rawUrl)
        val stripped = cleaned != rawUrl
        val preferredBrowser = getPreferredBrowser(this)

        CoroutineScope(Dispatchers.Main).launch {
            val forward = Intent(Intent.ACTION_VIEW, Uri.parse(cleaned)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (preferredBrowser.isNotBlank() && preferredBrowser != packageName) {
                // Thaw if frozen
                val disabled = RootPowerToolkit.getDisabledPackages()
                if (preferredBrowser in disabled) {
                    RootPowerToolkit.unfreezeApp(preferredBrowser)
                }
                forward.setPackage(preferredBrowser)
            }
            try {
                if (stripped) {
                    Toast.makeText(this@LinkRouterActivity, "Cleaned tracking params", Toast.LENGTH_SHORT).show()
                }
                startActivity(forward)
            } catch (_: Throwable) {
                // Fallback to system chooser excluding ourselves
                val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(cleaned)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    startActivity(Intent.createChooser(fallback, "Open clean link with"))
                } catch (_: Throwable) {
                    Toast.makeText(this@LinkRouterActivity, "No browser found for link", Toast.LENGTH_SHORT).show()
                }
            } finally {
                finish()
            }
        }
    }
}
