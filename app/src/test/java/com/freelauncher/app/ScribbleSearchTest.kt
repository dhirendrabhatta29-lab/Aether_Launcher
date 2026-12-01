package com.freelauncher.app

import com.freelauncher.app.data.models.AppItem
import com.freelauncher.app.data.service.InstalledAppMatcher
import com.freelauncher.app.ui.util.ScribblePoint
import com.freelauncher.app.ui.util.ScribbleSearchState
import com.freelauncher.app.ui.util.ScribbleStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScribbleSearchTest {

    private val sampleApps = listOf(
        AppItem(id = "1", label = "Airbnb", packageName = "com.airbnb.android"),
        AppItem(id = "2", label = "Amazon", packageName = "com.amazon.mShop.android.shopping"),
        AppItem(id = "3", label = "BookMyShow", packageName = "com.bt.bms"),
        AppItem(id = "4", label = "Chrome", packageName = "com.android.chrome"),
        AppItem(id = "5", label = "Calculator", packageName = "com.google.android.calculator")
    )

    @Test
    fun testDrawSingleLetter_FiltersAppsImmediately() {
        val results = InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = sampleApps,
            query = "A",
            isScribbleSearch = true
        )

        assertTrue(results.size >= 2)
        assertEquals("Airbnb", results[0].app.label)
        assertEquals(0, results[0].highlightStart)
        assertEquals(1, results[0].highlightEnd)

        assertEquals("Amazon", results[1].app.label)
        assertEquals(0, results[1].highlightStart)
        assertEquals(1, results[1].highlightEnd)
    }

    @Test
    fun testDrawSequence_AB_NarrowsResults() {
        val resultsSingle = InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = sampleApps,
            query = "A",
            isScribbleSearch = true
        )
        assertTrue(resultsSingle.size >= 2)

        val resultsDouble = InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = sampleApps,
            query = "Ai",
            isScribbleSearch = true
        )
        assertEquals(1, resultsDouble.size)
        assertEquals("Airbnb", resultsDouble[0].app.label)
        assertEquals(0, resultsDouble[0].highlightStart)
        assertEquals(2, resultsDouble[0].highlightEnd)
    }

    @Test
    fun testMultiStrokePreservationState() {
        var state = ScribbleSearchState()
        assertFalse(state.isActive)

        val stroke1 = ScribbleStroke(
            points = listOf(
                ScribblePoint(100f, 100f),
                ScribblePoint(150f, 200f)
            )
        )
        state = state.copy(strokes = listOf(stroke1), recognizedQuery = "A")
        assertTrue(state.isActive)
        assertEquals(1, state.strokes.size)

        val stroke2 = ScribbleStroke(
            points = listOf(
                ScribblePoint(200f, 100f),
                ScribblePoint(250f, 200f)
            )
        )
        state = state.copy(strokes = state.strokes + stroke2, recognizedQuery = "AB")
        assertEquals(2, state.strokes.size)
        assertEquals("AB", state.recognizedQuery)

        // Clear action resets state
        state = ScribbleSearchState()
        assertFalse(state.isActive)
        assertEquals(0, state.strokes.size)
    }

    @Test
    fun testBackspaceGesture_ShortensQuery() {
        var query = "AQZ"
        query = query.dropLast(1)
        assertEquals("AQ", query)

        val resultsAQ = InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = sampleApps,
            query = query,
            isScribbleSearch = true
        )
        assertTrue(resultsAQ.isEmpty()) // No app matching AQ in sampleApps

        val queryA = query.dropLast(1)
        assertEquals("A", queryA)
        val resultsA = InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = sampleApps,
            query = queryA,
            isScribbleSearch = true
        )
        assertTrue(resultsA.size >= 2)
    }

    @Test
    fun testRanking_ExactAndPrefixMatchesAbovePartial() {
        val apps = listOf(
            AppItem(id = "1", label = "My Chrome", packageName = "com.my.chrome"),
            AppItem(id = "2", label = "Chrome", packageName = "com.android.chrome")
        )

        val matches = InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = apps,
            query = "Chrome",
            isScribbleSearch = false
        )

        assertEquals(2, matches.size)
        assertEquals("Chrome", matches[0].app.label)
        assertEquals("My Chrome", matches[1].app.label)
    }

    @Test
    fun testSingleVerticalStroke_MatchesLetterI() {
        val apps = listOf(
            AppItem(id = "1", label = "Instagram", packageName = "com.instagram.android"),
            AppItem(id = "2", label = "IMDb", packageName = "com.imdb.mobile"),
            AppItem(id = "3", label = "LinkedIn", packageName = "com.linkedin.android")
        )

        val results = InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = apps,
            query = "I",
            isScribbleSearch = true
        )

        assertEquals(2, results.size)
        val matchedLabels = results.map { it.app.label }
        assertTrue(matchedLabels.contains("Instagram"))
        assertTrue(matchedLabels.contains("IMDb"))
    }

    @Test
    fun testMultiStrokeCandidateDisambiguation_ForXandH() {
        val xCandidates = listOf("+", "x", "X", "*", "/")
        val resolvedX = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidate(xCandidates, isMultiStroke = true)
        assertEquals("X", resolvedX)

        val hCandidates = listOf("|", "H", "h", "1")
        val resolvedH = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidate(hCandidates, isMultiStroke = true)
        assertEquals("H", resolvedH)

        val iCandidates = listOf("i", "1", "|")
        val resolvedI = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidate(iCandidates, isMultiStroke = false)
        assertEquals("I", resolvedI)
    }

    @Test
    fun testMagicSwipeFilter_SuppressesFastLinearSwipeInk() {
        val fastHorizontalSwipe = listOf(
            ScribblePoint(x = 50f, y = 400f, timestamp = 1000L),
            ScribblePoint(x = 180f, y = 404f, timestamp = 1040L),
            ScribblePoint(x = 320f, y = 408f, timestamp = 1080L)
        )
        val shouldSuppress = com.freelauncher.app.ui.util.ScribbleGestureCoordinator.isLikelyNavigationSwipeInProgress(
            points = fastHorizontalSwipe,
            smartFilterEnabled = true
        )
        assertTrue(shouldSuppress)

        val curvedLetterC = listOf(
            ScribblePoint(x = 300f, y = 200f, timestamp = 1000L),
            ScribblePoint(x = 200f, y = 250f, timestamp = 1080L),
            ScribblePoint(x = 180f, y = 350f, timestamp = 1170L),
            ScribblePoint(x = 290f, y = 420f, timestamp = 1280L)
        )
        val shouldSuppressCurve = com.freelauncher.app.ui.util.ScribbleGestureCoordinator.isLikelyNavigationSwipeInProgress(
            points = curvedLetterC,
            smartFilterEnabled = true
        )
        assertFalse(shouldSuppressCurve)
    }

    @Test
    fun testFinderMathExpressionEvaluation() {
        val ans = com.freelauncher.app.data.service.UniversalSearchManager.evaluateMathExpression("12 * 8 + 4")
        assertEquals("100", ans)
    }

    @Test
    fun testOfflineLetterRecognizer_RecognizesCommonLetters() {
        fun makeStroke(vararg coords: Pair<Float, Float>): ScribbleStroke {
            return ScribbleStroke(
                coords.mapIndexed { idx, (nx, ny) ->
                    ScribblePoint(x = 120f + nx * 300f, y = 200f + ny * 300f, timestamp = 1000L + idx * 25L)
                }
            )
        }

        val cStrokes = listOf(makeStroke(0.84f to 0.22f, 0.55f to 0.08f, 0.22f to 0.24f, 0.14f to 0.52f, 0.24f to 0.80f, 0.56f to 0.92f, 0.84f to 0.78f))
        assertEquals("C", com.freelauncher.app.data.service.OfflineLetterRecognizer.recognize(cStrokes).firstOrNull())

        val oStrokes = listOf(makeStroke(0.5f to 0.08f, 0.16f to 0.26f, 0.14f to 0.68f, 0.5f to 0.92f, 0.86f to 0.68f, 0.84f to 0.26f, 0.5f to 0.08f))
        assertEquals("O", com.freelauncher.app.data.service.OfflineLetterRecognizer.recognize(oStrokes).firstOrNull())

        val lStrokes = listOf(makeStroke(0.22f to 0.08f, 0.22f to 0.9f, 0.84f to 0.9f))
        assertEquals("L", com.freelauncher.app.data.service.OfflineLetterRecognizer.recognize(lStrokes).firstOrNull())

        val vStrokes = listOf(makeStroke(0.14f to 0.12f, 0.5f to 0.9f, 0.86f to 0.12f))
        assertEquals("V", com.freelauncher.app.data.service.OfflineLetterRecognizer.recognize(vStrokes).firstOrNull())

        val zStrokes = listOf(makeStroke(0.14f to 0.14f, 0.86f to 0.14f, 0.14f to 0.86f, 0.86f to 0.86f))
        assertEquals("Z", com.freelauncher.app.data.service.OfflineLetterRecognizer.recognize(zStrokes).firstOrNull())

        val tStrokes = listOf(
            makeStroke(0.12f to 0.12f, 0.88f to 0.12f),
            makeStroke(0.5f to 0.12f, 0.5f to 0.92f)
        )
        assertEquals("T", com.freelauncher.app.data.service.OfflineLetterRecognizer.recognize(tStrokes).firstOrNull())

        val xStrokes = listOf(
            makeStroke(0.16f to 0.14f, 0.84f to 0.86f),
            makeStroke(0.84f to 0.14f, 0.16f to 0.86f)
        )
        assertEquals("X", com.freelauncher.app.data.service.OfflineLetterRecognizer.recognize(xStrokes).firstOrNull())
    }

    @Test
    fun testResolveCandidates_PrioritizesInstalledAppsAndAlternatives() {
        val ranked = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidates(
            candidates = listOf("5", "8", "c", "Q"),
            isMultiStroke = false,
            installedApps = sampleApps,
            limit = 4
        )
        assertEquals("C", ranked.firstOrNull())
        assertTrue(ranked.contains("B"))
    }

    @Test
    fun testGestureCoordinator_PreservesLetterStemsAndDetectsLongSwipe() {
        val verticalStem = listOf(
            ScribblePoint(500f, 400f, timestamp = 1000L),
            ScribblePoint(500f, 510f, timestamp = 1080L),
            ScribblePoint(500f, 620f, timestamp = 1160L)
        )
        assertEquals(
            com.freelauncher.app.ui.util.GesturalAction.HANDWRITING_STROKE,
            com.freelauncher.app.ui.util.ScribbleGestureCoordinator.analyzeStroke(verticalStem, screenWidthPx = 1080f)
        )

        val tTopBar = listOf(
            ScribblePoint(420f, 400f, timestamp = 1000L),
            ScribblePoint(510f, 402f, timestamp = 1070L),
            ScribblePoint(600f, 400f, timestamp = 1140L)
        )
        assertEquals(
            com.freelauncher.app.ui.util.GesturalAction.HANDWRITING_STROKE,
            com.freelauncher.app.ui.util.ScribbleGestureCoordinator.analyzeStroke(tTopBar, screenWidthPx = 1080f)
        )

        val longLeftSwipe = listOf(
            ScribblePoint(820f, 600f, timestamp = 1000L),
            ScribblePoint(520f, 602f, timestamp = 1090L),
            ScribblePoint(220f, 604f, timestamp = 1180L)
        )
        assertEquals(
            com.freelauncher.app.ui.util.GesturalAction.SWIPE_LEFT,
            com.freelauncher.app.ui.util.ScribbleGestureCoordinator.analyzeStroke(longLeftSwipe, screenWidthPx = 1080f)
        )
    }

    @Test
    fun testFolderOrderPersistenceAndSorting() {
        val apps = listOf(
            AppItem(id = "a", packageName = "com.alpha", label = "Alpha"),
            AppItem(id = "b", packageName = "com.beta", label = "Beta"),
            AppItem(id = "c", packageName = "com.gamma", label = "Gamma")
        )
        val orders = mapOf("WORK" to listOf("c", "a"))
        val json = com.freelauncher.app.data.repository.LauncherRepository.serializeFolderOrders(orders)
        val decoded = com.freelauncher.app.data.repository.LauncherRepository.deserializeFolderOrders(json)
        assertEquals(listOf("c", "a"), decoded["WORK"])

        val reordered = com.freelauncher.app.data.repository.LauncherRepository.applyFolderOrder(apps, decoded["WORK"])
        assertEquals(listOf("Gamma", "Alpha", "Beta"), reordered.map { it.label })
    }

    @Test
    fun testCustomAppIconOverrideSerialization() {
        val overrides = mapOf(
            "com.android.chrome" to com.freelauncher.app.data.service.CustomAppIconOverride(
                iconPackPackage = "com.pack.delta",
                drawableName = "chrome_alt"
            )
        )
        val json = com.freelauncher.app.data.service.IconPackManager.serializeCustomOverrides(overrides)
        val decoded = com.freelauncher.app.data.service.IconPackManager.deserializeCustomOverrides(json)
        assertEquals(1, decoded.size)
        assertEquals("com.pack.delta", decoded["com.android.chrome"]?.iconPackPackage)
        assertEquals("chrome_alt", decoded["com.android.chrome"]?.drawableName)
    }

    @Test
    fun testGeminiGreetingRefreshPolicy() {
        val now = 1_700_000_000_000L
        assertTrue(com.freelauncher.app.data.service.GeminiService.shouldRefreshGeminiGreeting(now - 1000L, now, 60, "", force = false))
        assertTrue(com.freelauncher.app.data.service.GeminiService.shouldRefreshGeminiGreeting(now - 1000L, now, 60, "AI Error: 429", force = false))
        assertTrue(com.freelauncher.app.data.service.GeminiService.shouldRefreshGeminiGreeting(0L, now, 60, "Komorebi", force = false))
        assertTrue(com.freelauncher.app.data.service.GeminiService.shouldRefreshGeminiGreeting(now - 3_700_000L, now, 60, "Komorebi", force = false))
        assertFalse(com.freelauncher.app.data.service.GeminiService.shouldRefreshGeminiGreeting(now - 600_000L, now, 60, "Komorebi", force = false))
        assertTrue(com.freelauncher.app.data.service.GeminiService.shouldRefreshGeminiGreeting(now - 600_000L, now, 60, "Komorebi", force = true))
    }

    @Test
    fun testGeminiCategorizationJsonParsing() {
        val categories = listOf(
            com.freelauncher.app.data.models.AppCategoryInfo("FINANCE", "FINANCE"),
            com.freelauncher.app.data.models.AppCategoryInfo("HEALTH_FITNESS", "HEALTH & FITNESS"),
            com.freelauncher.app.data.models.AppCategoryInfo("TOOLS", "TOOLS")
        )
        val fencedResponse = """
            ```json
            {
              "com.esewa.nepal": "FINANCE",
              "com.fit.app": "Health & Fitness",
              "com.unknown.app": "NON_EXISTENT_CAT"
            }
            ```
        """.trimIndent()
        val parsed = com.freelauncher.app.data.service.GeminiService.parseCategorizationJson(fencedResponse, categories)
        assertEquals(2, parsed.size)
        assertEquals("FINANCE", parsed["com.esewa.nepal"])
        assertEquals("HEALTH_FITNESS", parsed["com.fit.app"])
        assertFalse(parsed.containsKey("com.unknown.app"))
    }

    @Test
    fun testMultiLetterWordCandidate_PreservedOverSingleLetter() {
        val chromeResolved = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidates(
            candidates = listOf("chrome", "c", "chrme"),
            isMultiStroke = true,
            installedApps = sampleApps
        )
        assertEquals("CHROME", chromeResolved.firstOrNull())

        val calResolved = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidates(
            candidates = listOf("cal", "c", "cat"),
            isMultiStroke = true,
            installedApps = sampleApps
        )
        assertEquals("CAL", calResolved.firstOrNull())
    }

    @Test
    fun testContinuingWordDot_RecognizedAsHandwritingStroke() {
        val dot = listOf(
            ScribblePoint(300f, 250f, timestamp = 1000L),
            ScribblePoint(302f, 251f, timestamp = 1015L)
        )
        assertEquals(
            com.freelauncher.app.ui.util.GesturalAction.HANDWRITING_STROKE,
            com.freelauncher.app.ui.util.ScribbleGestureCoordinator.analyzeStroke(
                points = dot,
                screenWidthPx = 1080f,
                isContinuingLetter = true
            )
        )
    }

    @Test
    fun testFinderMessengerMatchesFacebookMessengerNotTelegramOnly() {
        val apps = listOf(
            AppItem(id = "tg", label = "Telegram", packageName = "org.telegram.messenger"),
            AppItem(id = "msg", label = "Messenger", packageName = "com.facebook.orca"),
            AppItem(id = "msglite", label = "Messenger Lite", packageName = "com.facebook.mlite")
        )
        val matches = InstalledAppMatcher.matchAppsWithHighlight(
            installedApps = apps,
            query = "messenger",
            isScribbleSearch = false
        )
        assertTrue(matches.any { it.app.packageName == "com.facebook.orca" })
        assertEquals("Messenger", matches.first().app.label)
        assertFalse(matches.any { it.app.packageName == "org.telegram.messenger" })
    }

    @Test
    fun testScribbleCandidateHealsEmbeddedLookalikeDigits() {
        val apps = listOf(
            AppItem(id = "sp", label = "Spotify", packageName = "com.spotify.music"),
            AppItem(id = "ig", label = "Instagram", packageName = "com.instagram.android")
        )
        val healedSpot = com.freelauncher.app.data.service.ScribbleRecognizer.resolveCandidates(
            candidates = listOf("SP0T", "5P0T", "s"),
            isMultiStroke = true,
            installedApps = apps
        )
        assertEquals("SPOT", healedSpot.firstOrNull())
    }

    @Test
    fun testHomeElementsConfigRoundTrip() {
        val original = com.freelauncher.app.data.models.HomeElementsConfig(
            showClock = true,
            clockScale = 1.25f,
            clockOffsetYDp = -12,
            clockOpacity = 0.88f,
            showDate = false,
            dateScale = 1.1f,
            dateTopGapDp = 16,
            weatherBatteryScale = 0.92f,
            weatherBatteryStyle = "frosted",
            weatherBatteryTopGapDp = 6,
            showWeatherPart = true,
            showBatteryPart = false,
            quickActionsSpacingDp = 18,
            quickActionsTopGapDp = 14,
            quickActionsOpacity = 0.80f,
            showGreeting = true,
            greetingScale = 1.05f,
            greetingStyle = "pill",
            greetingTopGapDp = 10,
            greetingOpacity = 0.90f
        )
        val encoded = com.freelauncher.app.data.models.HomeElementsConfig.serialize(original)
        val decoded = com.freelauncher.app.data.models.HomeElementsConfig.deserialize(encoded)
        assertEquals(original.showClock, decoded.showClock)
        assertEquals(original.clockScale, decoded.clockScale, 0.001f)
        assertEquals(original.clockOffsetYDp, decoded.clockOffsetYDp)
        assertEquals(original.clockOpacity, decoded.clockOpacity, 0.001f)
        assertEquals(original.showDate, decoded.showDate)
        assertEquals(original.dateScale, decoded.dateScale, 0.001f)
        assertEquals(original.dateTopGapDp, decoded.dateTopGapDp)
        assertEquals(original.weatherBatteryScale, decoded.weatherBatteryScale, 0.001f)
        assertEquals(original.weatherBatteryStyle, decoded.weatherBatteryStyle)
        assertEquals(original.showWeatherPart, decoded.showWeatherPart)
        assertEquals(original.showBatteryPart, decoded.showBatteryPart)
        assertEquals(original.quickActionsSpacingDp, decoded.quickActionsSpacingDp)
        assertEquals(original.quickActionsOpacity, decoded.quickActionsOpacity, 0.001f)
        assertEquals(original.showGreeting, decoded.showGreeting)
        assertEquals(original.greetingScale, decoded.greetingScale, 0.001f)
        assertEquals(original.greetingStyle, decoded.greetingStyle)
        assertEquals(original.greetingOpacity, decoded.greetingOpacity, 0.001f)
    }

    @Test
    fun testInstalledAppMatcher_LearnedBoostPrioritizesPreferredApp() {
        val galleryApps = listOf(
            AppItem(id = "g1", label = "Gallery", packageName = "com.sec.android.gallery3d"),
            AppItem(id = "g2", label = "Google Photos", packageName = "com.google.android.apps.photos")
        )
        val plainMatches = InstalledAppMatcher.matchApps(
            installedApps = galleryApps,
            query = "gallery",
            isScribbleSearch = false
        )
        assertEquals("com.sec.android.gallery3d", plainMatches.first().packageName)

        val boostedMatches = InstalledAppMatcher.matchApps(
            installedApps = galleryApps,
            query = "gallery",
            isScribbleSearch = false,
            learnedBoosts = mapOf("com.google.android.apps.photos" to 12)
        )
        assertEquals("com.google.android.apps.photos", boostedMatches.first().packageName)
    }

    @Test
    fun testHomeElementsConfig_DetachedFreeGridRoundTrip() {
        val original = com.freelauncher.app.data.models.HomeElementsConfig(
            freeGridEnabled = true,
            clockPosX = 0.25f,
            clockPosY = 0.17f,
            datePosX = 0.75f,
            datePosY = 0.25f,
            weatherPosX = 0.42f,
            weatherPosY = 0.58f,
            quickActionsPosX = 0.67f,
            quickActionsPosY = 0.75f,
            greetingPosX = 0.50f,
            greetingPosY = 0.90f
        )
        val encoded = com.freelauncher.app.data.models.HomeElementsConfig.serialize(original)
        val decoded = com.freelauncher.app.data.models.HomeElementsConfig.deserialize(encoded)
        assertTrue(decoded.freeGridEnabled)
        assertEquals(0.25f, decoded.clockPosX, 0.01f)
        assertEquals(0.17f, decoded.clockPosY, 0.01f)
        assertEquals(0.75f, decoded.datePosX, 0.01f)
        assertEquals(0.25f, decoded.datePosY, 0.01f)
        assertEquals(0.42f, decoded.weatherPosX, 0.01f)
        assertEquals(0.58f, decoded.weatherPosY, 0.01f)
        assertEquals(0.67f, decoded.quickActionsPosX, 0.01f)
        assertEquals(0.75f, decoded.quickActionsPosY, 0.01f)
        assertEquals(0.50f, decoded.greetingPosX, 0.01f)
        assertEquals(0.90f, decoded.greetingPosY, 0.01f)
    }

    @Test
    fun testAetherThemeEngine_AccentAndContrastResolution() {
        val (amoledScheme, amoledTokens) = com.freelauncher.app.ui.theme.AetherThemeEngine.resolve(
            baseMode = com.freelauncher.app.ui.theme.LauncherThemeMode.AURORA_MIDNIGHT,
            accentPreset = com.freelauncher.app.ui.theme.ThemeAccentPreset.EMERALD,
            contrastMode = com.freelauncher.app.ui.theme.ThemeContrastMode.AMOLED,
            glassPreset = com.freelauncher.app.ui.theme.LiquidGlassPreset.CRYSTAL,
            dynamicScheme = null
        )
        assertEquals(com.freelauncher.app.ui.theme.ThemeAccentPreset.EMERALD.primary, amoledScheme.primary)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF000000), amoledScheme.background)
        assertTrue(amoledTokens.specularColor.alpha > 0f)
    }

    @Test
    fun testNewScribbleBrushesAndAnimationStylesRoundTrip() {
        val newBrushes = listOf(
            com.freelauncher.app.ui.util.ScribbleBrushType.CALLIGRAPHY_RIBBON,
            com.freelauncher.app.ui.util.ScribbleBrushType.CHALK_PASTEL,
            com.freelauncher.app.ui.util.ScribbleBrushType.ELECTRIC_FILAMENT
        )
        newBrushes.forEach { brush ->
            assertEquals(brush, com.freelauncher.app.ui.util.ScribbleBrushType.fromId(brush.id))
        }

        val newAnims = listOf(
            com.freelauncher.app.ui.util.ScribbleAnimationStyle.AURORA_RIBBON,
            com.freelauncher.app.ui.util.ScribbleAnimationStyle.STARBURST_POP,
            com.freelauncher.app.ui.util.ScribbleAnimationStyle.WAVE_ECHO
        )
        newAnims.forEach { anim ->
            assertEquals(anim, com.freelauncher.app.ui.util.ScribbleAnimationStyle.fromId(anim.id))
        }
    }

    @Test
    fun testGeminiOfflineLiteraryBankAndRefreshSchedule() {
        val sample = com.freelauncher.app.data.service.GeminiService.getOfflineLiteraryGreeting()
        assertTrue(sample.isNotBlank())
        assertTrue(
            com.freelauncher.app.data.service.GeminiService.shouldRefreshGeminiGreeting(
                lastUpdatedMs = 0L,
                nowMs = 10_000_000L,
                intervalMinutes = 60,
                cachedGreeting = "",
                force = false
            )
        )
    }
}
