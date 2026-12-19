package com.freelauncher.app.data.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Root-powered ART App Optimizer (#15).
 * Runs differential dexopt audits, compiles packages with `cmd package compile`,
 * and measures cold-start launch time via `am start -W`.
 */
object ArtOptimizer {

    enum class OptimizationState { UP_TO_DATE, NEEDS_OPTIMIZATION, DEGRADED, UNKNOWN }

    data class PackageAudit(
        val packageName: String,
        val compilerFilter: String,
        val state: OptimizationState
    )

    private val FILTER_REGEX = Regex("status=([a-zA-Z0-9_-]+)")
    private val TOTAL_TIME_REGEX = Regex("TotalTime:\\s*(\\d+)")

    private fun runSuWithOutput(cmd: String): Pair<Int, String> {
        return try {
            val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
            val out = proc.inputStream.bufferedReader().use { it.readText() }
            val code = proc.waitFor()
            code to out
        } catch (_: Throwable) {
            -1 to ""
        }
    }

    suspend fun auditPackage(packageName: String): PackageAudit = withContext(Dispatchers.IO) {
        val (code, output) = runSuWithOutput("dumpsys package $packageName | grep -m1 'status='")
        if (code != 0 || output.isBlank()) {
            return@withContext PackageAudit(packageName, "unknown", OptimizationState.UNKNOWN)
        }
        val filter = FILTER_REGEX.find(output)?.groupValues?.getOrNull(1) ?: "unknown"
        val state = when (filter) {
            "speed", "speed-profile", "everything" -> OptimizationState.UP_TO_DATE
            "verify", "quicken", "extract", "assume-verified", "space", "space-profile" -> OptimizationState.NEEDS_OPTIMIZATION
            "run-from-apk", "run-from-apk-fallback", "error" -> OptimizationState.DEGRADED
            else -> OptimizationState.UNKNOWN
        }
        PackageAudit(packageName, filter, state)
    }

    suspend fun compilePackage(
        packageName: String,
        mode: String = "speed-profile"
    ): Boolean = withContext(Dispatchers.IO) {
        val cmd = if (mode == "reset") {
            "cmd package compile --reset $packageName"
        } else {
            val safeMode = when (mode) {
                "speed", "everything", "speed-profile" -> mode
                else -> "speed-profile"
            }
            "cmd package compile -m $safeMode -f $packageName"
        }
        runSuWithOutput(cmd).first == 0
    }

    suspend fun benchmarkColdStartMs(packageName: String, launchActivity: String): Long? =
        withContext(Dispatchers.IO) {
            runSuWithOutput("am force-stop $packageName")
            val (_, out) = runSuWithOutput("am start -W -n $packageName/$launchActivity")
            TOTAL_TIME_REGEX.find(out)?.groupValues?.getOrNull(1)?.toLongOrNull()
        }

    suspend fun smartOptimizeBatch(
        packages: List<String>,
        mode: String = "speed-profile",
        onProgress: (done: Int, total: Int, currentPkg: String) -> Unit = { _, _, _ -> }
    ): Pair<Int, Int> = withContext(Dispatchers.IO) {
        var compiled = 0
        var skipped = 0
        packages.forEachIndexed { idx, pkg ->
            onProgress(idx + 1, packages.size, pkg)
            val audit = auditPackage(pkg)
            if (audit.state == OptimizationState.UP_TO_DATE) {
                skipped++
            } else if (compilePackage(pkg, mode)) {
                compiled++
            }
        }
        compiled to skipped
    }
}
