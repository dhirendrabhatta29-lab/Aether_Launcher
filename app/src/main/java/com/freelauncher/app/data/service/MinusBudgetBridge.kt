package com.freelauncher.app.data.service

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal

/**
 * Native read-only integration with Minus (com.serranoie.app.minus) using root snapshot copy.
 * Reads schema-23 tables: budget_settings, transactions, category.
 */
object MinusBudgetBridge {

    const val MINUS_PACKAGE = "com.serranoie.app.minus"

    data class MinusTx(
        val id: Long,
        val amount: Double,
        val comment: String,
        val category: String
    )

    data class MinusSummary(
        val isInstalled: Boolean,
        val hasData: Boolean,
        val currencyCode: String,
        val totalBudget: Double,
        val totalSpent: Double,
        val remaining: Double,
        val recentTransactions: List<MinusTx>
    )

    data class QuickExpense(
        val amount: Double,
        val label: String
    )

    fun parseQuickExpense(query: String): QuickExpense? {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return null
        val minusRegex = Regex("""^(?:-\s*|minus\s+)(\d+(?:\.\d{1,2})?)\s*(.*)$""", RegexOption.IGNORE_CASE)
        val match = minusRegex.matchEntire(trimmed) ?: return null
        val amt = match.groupValues[1].toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val label = match.groupValues[2].trim().ifBlank { "Quick Expense" }
        return QuickExpense(amount = amt, label = label)
    }

    fun isMinusInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(MINUS_PACKAGE, 0)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openMinusApp(context: Context, prefillAmount: Double? = null, prefillNote: String? = null) {
        try {
            val launch = context.packageManager.getLaunchIntentForPackage(MINUS_PACKAGE)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (prefillAmount != null) launch.putExtra("amount", prefillAmount)
                if (!prefillNote.isNullOrBlank()) launch.putExtra("comment", prefillNote)
                context.startActivity(launch)
            }
        } catch (t: Throwable) {
            AetherDiagnostics.log("MinusBridge", "Launch failed: ${t.message}", isError = true)
        }
    }

    suspend fun readSnapshot(context: Context): MinusSummary = withContext(Dispatchers.IO) {
        val installed = isMinusInstalled(context)
        if (!installed) {
            return@withContext MinusSummary(false, false, "NPR", 0.0, 0.0, 0.0, emptyList())
        }
        val tmpDir = File(context.cacheDir, "minus_snap").apply { mkdirs() }
        val dbFile = File(tmpDir, "minus.db")
        try {
            val cmd = "cp /data/data/$MINUS_PACKAGE/databases/* ${tmpDir.absolutePath}/ 2>/dev/null; " +
                "ls ${tmpDir.absolutePath}/*.db ${tmpDir.absolutePath}/minus* 2>/dev/null | head -n 1"
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val outPath = proc.inputStream.bufferedReader().readText().trim()
            proc.waitFor()
            val candidate = if (outPath.isNotBlank() && File(outPath).exists()) {
                File(outPath)
            } else {
                tmpDir.listFiles()?.firstOrNull { !it.name.endsWith("-wal") && !it.name.endsWith("-shm") && it.length() > 4096L }
            }
            if (candidate == null || !candidate.exists()) {
                return@withContext MinusSummary(true, false, "NPR", 0.0, 0.0, 0.0, emptyList())
            }
            if (candidate.absolutePath != dbFile.absolutePath) {
                candidate.copyTo(dbFile, overwrite = true)
            }

            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                var currency = "NPR"
                var budget = 0.0
                var startEpoch = 0L
                var endEpoch = Long.MAX_VALUE

                db.rawQuery(
                    "SELECT totalBudget, currencyCode, startDate, endDate FROM budget_settings ORDER BY id DESC LIMIT 1",
                    null
                ).use { c ->
                    if (c.moveToFirst()) {
                        budget = c.getString(0)?.toBigDecimalOrNull()?.toDouble() ?: 0.0
                        currency = c.getString(1)?.takeIf { it.isNotBlank() } ?: "NPR"
                        startEpoch = c.getLong(2)
                        val e = c.getLong(3)
                        if (e > 0L) endEpoch = e
                    }
                }

                var spent = 0.0
                db.rawQuery(
                    "SELECT amount, isAdjustment FROM transactions WHERE date >= ? AND date <= ?",
                    arrayOf(startEpoch.toString(), endEpoch.toString())
                ).use { c ->
                    while (c.moveToNext()) {
                        val amt = c.getString(0)?.let {
                            try { BigDecimal(it).toDouble() } catch (_: Throwable) { 0.0 }
                        } ?: 0.0
                        val isAdj = c.getInt(1) == 1
                        spent += if (isAdj) -amt else amt
                    }
                }

                val recent = mutableListOf<MinusTx>()
                db.rawQuery(
                    "SELECT t.id, t.amount, t.comment, COALESCE(cat.name, '') FROM transactions t " +
                        "LEFT JOIN category cat ON t.categoryId = cat.id " +
                        "ORDER BY t.date DESC, t.createdAt DESC LIMIT 3",
                    null
                ).use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0)
                        val amt = c.getString(1)?.toDoubleOrNull() ?: 0.0
                        val comment = c.getString(2).orEmpty().ifBlank { "Expense" }
                        val cat = c.getString(3).orEmpty()
                        recent.add(MinusTx(id, amt, comment, cat))
                    }
                }

                MinusSummary(
                    isInstalled = true,
                    hasData = true,
                    currencyCode = currency,
                    totalBudget = budget,
                    totalSpent = spent,
                    remaining = (budget - spent),
                    recentTransactions = recent
                )
            }
        } catch (t: Throwable) {
            AetherDiagnostics.log("MinusBridge", "DB read error: ${t.message}", isError = true)
            MinusSummary(true, false, "NPR", 0.0, 0.0, 0.0, emptyList())
        } finally {
            tmpDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }
}
