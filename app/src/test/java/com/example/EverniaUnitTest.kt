package com.example

import com.example.app.localizedStrings
import com.example.data.AlarmStorage
import com.example.data.DailyNewspaperScheduler
import com.example.data.DailyNewspaperService
import com.example.data.EverniaAlarm
import com.example.data.NepaliDateConverter
import com.example.data.QrCodeEngine
import com.example.data.QrEcLevel
import com.example.data.QrPayloadType
import com.example.data.SimpleDate
import com.example.data.MathFormulaVaultData
import com.example.data.TriviaArenaData
import com.example.data.UsernameRules
import com.example.data.WakeUpAudioSynth
import com.example.data.WakeUpCategory
import com.example.data.WorldCountries
import com.example.data.WorldCurrencies
import java.util.Calendar
import com.example.ui.components.avatarInitialForName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EverniaUnitTest {

    private fun roundTripQr(payload: String, ecLevel: QrEcLevel = QrEcLevel.M): String {
        val matrix = QrCodeEngine.encodeMatrix(payload, sizePx = 512, ecLevel = ecLevel, margin = 2)
        val pixels = QrCodeEngine.renderArgbPixels(matrix, 0xFF000000.toInt(), 0xFFFFFFFF.toInt())
        return QrCodeEngine.decodeArgbPixels(pixels, matrix.width, matrix.height)
    }

    @Test
    fun qrRoundTrip_preservesStandardAndComplexUrls() {
        val urls = listOf(
            "https://example.com",
            "https://samirkumal.netlify.app",
            "https://kumalheritage.netlify.app",
            "https://youtube.com/@elexor_ff?si=BwzbH6DzTaKVO9DH",
            "https://example.org/search?q=evernia&lang=ne&page=2#top",
        )
        urls.forEach { url ->
            val payload = QrCodeEngine.buildPayload(QrPayloadType.URL, url)
            assertEquals("URL payload must be preserved verbatim", url, payload)
            assertEquals("ZXing decode must match input URL exactly", url, roundTripQr(payload))
        }
    }

    @Test
    fun qrRoundTrip_supportsWifiEmailPhoneVcardAndUnicode() {
        val wifi = QrCodeEngine.buildPayload(QrPayloadType.WIFI, "EverniaGuest", "SecRet;Pass:2026", "WPA")
        assertEquals(wifi, roundTripQr(wifi, QrEcLevel.Q))

        val email = QrCodeEngine.buildPayload(QrPayloadType.EMAIL, "hello@evernia.app", "Hello World", "Testing QR")
        assertEquals(email, roundTripQr(email))

        val phone = QrCodeEngine.buildPayload(QrPayloadType.PHONE, "+9779800000000")
        assertEquals("tel:+9779800000000", roundTripQr(phone))

        val vcard = QrCodeEngine.buildPayload(QrPayloadType.VCARD, "Samir Kumal", "+9779800000000", "samir@example.com", "EVERNIA")
        assertEquals(vcard, roundTripQr(vcard, QrEcLevel.H))

        val nepali = "EVERNIA मा स्वागत छ — नमस्ते!"
        assertEquals(nepali, roundTripQr(nepali))
    }

    @Test
    fun qrSvgExport_containsValidSvgRootAndPath() {
        val matrix = QrCodeEngine.encodeMatrix("https://samirkumal.netlify.app", sizePx = 256)
        val svg = QrCodeEngine.matrixToSvg(matrix, "#0F172A", "#FFFFFF")
        assertTrue(svg.startsWith("<svg "))
        assertTrue(svg.endsWith("</svg>"))
        assertTrue(svg.contains("fill=\"#0F172A\""))
        assertTrue(svg.contains("fill=\"#FFFFFF\""))
    }

    @Test
    fun dynamicAvatarInitial_extractsFirstUppercaseCharacterOrNull() {
        assertEquals("S", avatarInitialForName("Samir"))
        assertEquals("A", avatarInitialForName("Alex"))
        assertEquals("R", avatarInitialForName("Rahul"))
        assertEquals("P", avatarInitialForName("Priya"))
        assertEquals("K", avatarInitialForName("kumal"))
        assertEquals("E", avatarInitialForName("  evernia  "))
        assertNull(avatarInitialForName(""))
        assertNull(avatarInitialForName("   "))
    }

    @Test
    fun nepaliDateConverter_matchesEpochAndRoundTrips() {
        val adEpoch = NepaliDateConverter.bsToAd(2000, 1, 1)
        assertEquals(SimpleDate(1943, 4, 14), adEpoch)
        val bsEpoch = NepaliDateConverter.adToBs(1943, 4, 14)
        assertEquals(SimpleDate(2000, 1, 1), bsEpoch)

        val sampleBsDates = listOf(
            SimpleDate(2050, 5, 15),
            SimpleDate(2060, 1, 1),
            SimpleDate(2080, 12, 30),
        )
        sampleBsDates.forEach { bs ->
            val ad = NepaliDateConverter.bsToAd(bs.year, bs.month, bs.day)
            assertNotNull("BS $bs must convert to AD", ad)
            val back = NepaliDateConverter.adToBs(ad!!.year, ad.month, ad.day)
            assertEquals("Round-trip BS $bs -> AD $ad -> BS", bs, back)
        }

        val age = NepaliDateConverter.calculateAgeFromAd(
            birthAd = SimpleDate(2000, 1, 1),
            today = SimpleDate(2026, 1, 1),
        )
        assertNotNull(age)
        assertEquals(26, age!!.years)
        assertEquals(0, age.months)
        assertEquals(0, age.days)
    }

    @Test
    fun worldCurrencies_containsNprAndOver100Countries() {
        assertTrue("Expected 100+ currencies, got ${WorldCurrencies.all.size}", WorldCurrencies.all.size >= 100)
        assertEquals("NPR", WorldCurrencies.all.first().code)
        assertTrue(WorldCurrencies.all.any { it.code == "USD" })
        assertTrue(WorldCurrencies.all.any { it.code == "INR" })
        assertTrue(WorldCurrencies.all.any { it.code == "AED" })
        assertTrue(WorldCurrencies.all.any { it.code == "QAR" })
        assertTrue(WorldCurrencies.all.any { it.code == "SAR" })
    }

    @Test
    fun localizedStrings_coverNepaliHindiAndEnglishCoreLabels() {
        listOf("en", "ne", "hi").forEach { code ->
            val s = localizedStrings(code)
            assertTrue(s.welcomeTitle.isNotBlank())
            assertTrue(s.accountTitle.isNotBlank())
            assertTrue(s.marketTitle.isNotBlank())
            assertTrue(s.offlineBanner.isNotBlank())
            assertTrue(s.useMyLocation.isNotBlank())
        }
        assertEquals("बजार", localizedStrings("ne").navMarket)
        assertEquals("समुदाय", localizedStrings("ne").navCommunity)
    }

    @Test
    fun dailyNewspaperScheduler_targetsNext4AmAccurately() {
        val twoAm = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 26, 2, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val delayFromTwoAm = DailyNewspaperScheduler.computeDelayMillisUntilNext4Am(twoAm)
        assertEquals(90L * 60L * 1000L, delayFromTwoAm)

        val eightAm = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 26, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val delayFromEightAm = DailyNewspaperScheduler.computeDelayMillisUntilNext4Am(eightAm)
        assertEquals(20L * 60L * 60L * 1000L, delayFromEightAm)
    }

    @Test
    fun dailyNewspaperParser_parsesRssItemAndStripsHtml() {
        val sampleRss = """
            <rss version="2.0"><channel>
              <item>
                <title><![CDATA[Kathmandu &amp; World News]]></title>
                <description><![CDATA[<p>Fresh <b>morning</b> headline.</p>]]></description>
                <link>https://example.com/news/1</link>
                <pubDate>Sat, 26 Dec 2026 04:00:00 GMT</pubDate>
                <media:thumbnail url="https://example.com/img1.jpg" />
              </item>
            </channel></rss>
        """.trimIndent()
        val parsed = DailyNewspaperService.parseRssXml(sampleRss, "Test Paper", "Nepal", 5)
        assertEquals(1, parsed.size)
        assertEquals("Kathmandu & World News", parsed.first().title)
        assertEquals("Fresh morning headline.", parsed.first().summary)
        assertEquals("https://example.com/news/1", parsed.first().link)
        assertEquals("https://example.com/img1.jpg", parsed.first().imageUrl)
        assertEquals("Nepal", parsed.first().category)
    }

    @Test
    fun worldCountries_has195UniqueSovereignCountriesWithNepalFirst() {
        assertEquals("NP", WorldCountries.all.first().code)
        assertEquals("Nepal", WorldCountries.all.first().name)
        assertEquals("Expected 195 countries, got ${WorldCountries.all.size}", 195, WorldCountries.all.size)
        val codes = WorldCountries.all.map { it.code }
        assertEquals("Duplicate ISO country codes detected", codes.size, codes.toSet().size)
        assertTrue(WorldCountries.all.any { it.code == "US" })
        assertTrue(WorldCountries.all.any { it.code == "IN" })
        assertTrue(WorldCountries.all.any { it.code == "JP" })
        assertTrue(WorldCountries.all.any { it.code == "ZW" })
    }

    @Test
    fun mathFormulaVault_hasRequiredLessonWiseSectionsWithoutClassLabels() {
        val requiredMinimums = mapOf(
            "Sets" to 10,
            "Height & Distance" to 10,
            "Sequence & Series (AS)" to 10,
            "Sequence & Series (GS)" to 10,
            "Compound Interest" to 10,
            "Money Exchange" to 10,
            "Normal Solids" to 10,
            "Combined Solids" to 10,
            "Circle Theorems" to 15,
        )
        requiredMinimums.forEach { (lesson, minCount) ->
            val count = MathFormulaVaultData.all.count { it.lesson == lesson }
            assertTrue("Expected >= $minCount formulas in '$lesson', got $count", count >= minCount)
            assertTrue("Lesson list missing '$lesson'", MathFormulaVaultData.lessons.contains(lesson))
        }
        val forbiddenClassRegex = Regex("""\bclass\s*(9|10)\b""", RegexOption.IGNORE_CASE)
        MathFormulaVaultData.lessons.forEach { lesson ->
            assertTrue("Unexpected class label in lesson '$lesson'", !forbiddenClassRegex.containsMatchIn(lesson))
        }
    }

    @Test
    fun usernameRules_normalizeCaseInsensitivelyAndGenerateUniqueSuggestions() {
        assertEquals("samir", UsernameRules.normalizeKey("SAMIR"))
        assertEquals("samir", UsernameRules.normalizeKey("  Samir  "))
        assertEquals("samir_np", UsernameRules.normalizeKey("Samir NP"))
        assertEquals(UsernameRules.normalizeKey("SAMIR"), UsernameRules.normalizeKey("samir"))

        assertNotNull(UsernameRules.validate(""))
        assertNotNull(UsernameRules.validate("ab"))
        assertNull(UsernameRules.validate("Samir"))

        val taken = setOf("samir", "samir_world", "samir_np")
        val suggestions = UsernameRules.generateSuggestions("SAMIR", taken, limit = 4)
        assertEquals(4, suggestions.size)
        suggestions.forEach { suggestion ->
            val key = UsernameRules.normalizeKey(suggestion)
            assertFalse("Suggestion '$suggestion' collided with taken set", taken.contains(key))
        }
    }

    @Test
    fun wakeUpAudioSynth_providesAtLeast25TracksAcrossAllCategories() {
        val tracks = WakeUpAudioSynth.builtInTracks
        assertTrue("Expected >= 25 built-in wake-up songs, got ${tracks.size}", tracks.size >= 25)
        assertEquals("Duplicate track IDs detected", tracks.size, tracks.map { it.id }.toSet().size)
        listOf(
            WakeUpCategory.FAST,
            WakeUpCategory.BOYS,
            WakeUpCategory.GIRLS,
            WakeUpCategory.CALM,
            WakeUpCategory.BELLS,
        ).forEach { category ->
            assertTrue(
                "Expected tracks for category ${category.name}",
                tracks.any { it.category == category },
            )
        }
    }

    @Test
    fun triviaArenaData_hasLargeNonRepeatingQuestionBankAndRiddles() {
        val questions = TriviaArenaData.questions
        val riddles = TriviaArenaData.riddles
        assertTrue("Expected >= 45 unique quiz questions, got ${questions.size}", questions.size >= 45)
        assertEquals("Duplicate quiz question IDs found", questions.size, questions.map { it.id }.toSet().size)
        assertEquals("Duplicate quiz prompt text found", questions.size, questions.map { it.question }.toSet().size)
        questions.forEach { q ->
            assertTrue("Question ${q.id} should have 4 options", q.options.size == 4)
            assertTrue("Question ${q.id} answerIndex out of range", q.answerIndex in q.options.indices)
            assertTrue("Question ${q.id} explanation blank", q.explanation.isNotBlank())
        }
        assertTrue("Expected >= 15 riddles, got ${riddles.size}", riddles.size >= 15)
        assertEquals("Duplicate riddle IDs found", riddles.size, riddles.map { it.id }.toSet().size)
    }

    @Test
    fun alarmStorage_computeNextTriggerMillisHandlesOneTimeAndRepeatDays() {
        // Sunday 2026-12-27 10:00 AM
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 27, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // 1. Explicit future one-time trigger
        val futureOneTime = now + 25L * 60_000L
        val oneTimeAlarm = EverniaAlarm(
            id = 1, hour = 6, minute = 0, label = "Pomodoro", enabled = true,
            soundId = "bell_classic_school", soundTitle = "Bell", triggerAtMillis = futureOneTime,
        )
        assertEquals(futureOneTime, AlarmStorage.computeNextTriggerMillis(oneTimeAlarm, now))

        // 2. Repeating Mon-only alarm should skip Sunday to Monday 07:30 AM
        val mondayAlarm = EverniaAlarm(
            id = 2, hour = 7, minute = 30, label = "Study", enabled = true,
            soundId = "bell_classic_school", soundTitle = "Bell",
            repeatDays = setOf(Calendar.MONDAY),
        )
        val triggerMon = AlarmStorage.computeNextTriggerMillis(mondayAlarm, now)
        val calMon = Calendar.getInstance().apply { timeInMillis = triggerMon }
        assertEquals(Calendar.MONDAY, calMon.get(Calendar.DAY_OF_WEEK))
        assertEquals(7, calMon.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, calMon.get(Calendar.MINUTE))

        // 3. Past-time non-repeating alarm rolls to tomorrow
        val pastAlarm = EverniaAlarm(
            id = 3, hour = 8, minute = 0, label = "Morning", enabled = true,
            soundId = "bell_classic_school", soundTitle = "Bell",
        )
        val triggerTomorrow = AlarmStorage.computeNextTriggerMillis(pastAlarm, now)
        assertTrue("Expected trigger in the future", triggerTomorrow > now)
        val calTomorrow = Calendar.getInstance().apply { timeInMillis = triggerTomorrow }
        assertEquals(Calendar.MONDAY, calTomorrow.get(Calendar.DAY_OF_WEEK))
        assertEquals(8, calTomorrow.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun speedMathChallenge_supportsBodmasAndExactIntegerChoices() {
        val rng = kotlin.random.Random(42)
        var sawBodmas = false
        var sawDivision = false
        repeat(120) {
            val lvl = it % 4
            val ch = com.example.ui.screens.generateMathChallenge(lvl, rng)
            assertEquals("Expected 4 choices for ${ch.prompt}", 4, ch.choices.size)
            assertEquals("Duplicate choices in ${ch.prompt}", 4, ch.choices.toSet().size)
            assertTrue("Answer ${ch.answer} missing from choices for ${ch.prompt}", ch.answer in ch.choices)
            if (ch.prompt.contains("÷")) sawDivision = true
            if (ch.prompt.contains("(") || (ch.prompt.contains("×") && (ch.prompt.contains("+") || ch.prompt.contains("−")))) {
                sawBodmas = true
            }
        }
        assertTrue("Expected division questions in Speed Math Arena", sawDivision)
        assertTrue("Expected multi-step BODMAS questions in Speed Math Arena", sawBodmas)
    }

    @Test
    fun mathFormulaVault_includesOptionalMathChaptersWithoutAllChip() {
        assertFalse("Directory should not contain an 'All' chapter", MathFormulaVaultData.lessons.contains("All"))
        listOf(
            "Vectors (Opt Math)",
            "Matrices & Determinants (Opt Math)",
            "Trigonometry Identities (Opt Math)",
            "Coordinate Geometry (Opt Math)",
        ).forEach { chapter ->
            assertTrue("Missing Optional Math chapter: $chapter", MathFormulaVaultData.lessons.contains(chapter))
            assertTrue(
                "Expected >= 5 formulas in '$chapter'",
                MathFormulaVaultData.all.count { it.lesson == chapter } >= 5,
            )
        }
    }

    @Test
    fun mathProofBank_generatesValidHintsAndProofsAcrossCategories() {
        val rng = kotlin.random.Random(7)
        listOf("All", "Algebra Proof", "Trigonometry Proof", "Geometry & Circle", "Logic Puzzle").forEach { cat ->
            val p1 = com.example.ui.screens.MathProofBank.generate(cat, rng = rng)
            val p2 = com.example.ui.screens.MathProofBank.generate(cat, excludeId = p1.id, rng = rng)
            assertTrue(p1.statement.isNotBlank() && p1.hint.isNotBlank() && p1.fullProof.isNotBlank())
            assertTrue(p2.statement.isNotBlank() && p2.hint.isNotBlank() && p2.fullProof.isNotBlank())
        }
    }

    @Test
    fun countryMarketCatalog_coversAllCountriesWithValidHttpsLinksAndNoCountText() {
        val codesToCheck = WorldCountries.all.map { it.code } + listOf("ZZ")
        codesToCheck.forEach { code ->
            val cfg = com.example.data.CountryMarketCatalog.forCountry(code)
            assertTrue("Shopping empty for $code", cfg.shoppingStores.isNotEmpty())
            assertTrue("Food empty for $code", cfg.foodDeliveryStores.isNotEmpty())
            assertTrue("Flights empty for $code", cfg.flightStores.isNotEmpty())
            assertTrue("Buses empty for $code", cfg.busStores.isNotEmpty())
            assertTrue("Rides empty for $code", cfg.ridePlatforms.isNotEmpty())
            val allStores = cfg.shoppingStores + cfg.foodDeliveryStores + cfg.flightStores + cfg.busStores + cfg.ridePlatforms
            allStores.forEach { store ->
                val url = store.searchUrl("laptop")
                assertTrue("Store ${store.name} for $code must use https://, got $url", url.startsWith("https://"))
                assertFalse("Unexpected 193 in store name '${store.name}'", store.name.contains("193"))
                assertFalse("Unexpected 195 in store name '${store.name}'", store.name.contains("195"))
            }
        }
        assertTrue(com.example.data.CountryMarketCatalog.forCountry("NP").shoppingStores.any { it.name == "Daraz" })
        assertTrue(com.example.data.CountryMarketCatalog.forCountry("IN").shoppingStores.any { it.name == "Flipkart" })
        assertTrue(com.example.data.CountryMarketCatalog.forCountry("US").foodDeliveryStores.any { it.name == "DoorDash" })
    }

    @Test
    fun wakeUpMathMission_andSmartSnooze_behaveStrictly() {
        val rng = kotlin.random.Random(123)
        val questions = com.example.data.generateWakeUpMathMission(3, rng)
        assertEquals(3, questions.size)
        questions.forEach { q ->
            assertTrue("Prompt must not be blank", q.prompt.isNotBlank())
            assertTrue("Expected positive integer answer for ${q.prompt}, got ${q.answer}", q.answer > 0)
        }
        assertEquals(0, com.example.data.generateWakeUpMathMission(0, rng).size)

        assertEquals(listOf(2, 5, 10, 15, 30, 60), com.example.data.ALARM_REPEAT_INTERVALS_MIN)
        assertEquals(5_000L, com.example.data.AlarmRinger.VOICE_INITIAL_DELAY_MS)
        assertEquals(2, com.example.data.smartSnoozeMinutes(snoozesUsed = 0, maxSnoozes = 2, repeatIntervalMinutes = 2))
        assertEquals(15, com.example.data.smartSnoozeMinutes(snoozesUsed = 1, maxSnoozes = 2, repeatIntervalMinutes = 15))
        assertEquals(60, com.example.data.smartSnoozeMinutes(snoozesUsed = 0, maxSnoozes = 1, repeatIntervalMinutes = 60))
        assertEquals(5, com.example.data.smartSnoozeMinutes(snoozesUsed = 0, maxSnoozes = 2, repeatIntervalMinutes = 99))
        assertNull(com.example.data.smartSnoozeMinutes(snoozesUsed = 2, maxSnoozes = 2, repeatIntervalMinutes = 5))
        assertNull(com.example.data.smartSnoozeMinutes(snoozesUsed = 0, maxSnoozes = 0, repeatIntervalMinutes = 5))
    }

    @Test
    fun worldCurrencies_hasNoDuplicatesAndIncludesNewIsoCodes() {
        val codes = WorldCurrencies.all.map { it.code }
        assertEquals("Duplicate currency codes found", codes.size, codes.toSet().size)
        assertTrue("Expected >= 165 currencies, got ${codes.size}", codes.size >= 165)
        listOf("NPR", "USD", "INR", "SLE", "ZWG", "XCG", "KPW", "FKP", "GIP", "SHP", "KYD", "GGP", "IMP", "JEP", "FOK", "KID", "TVD", "CKD")
            .forEach { required ->
                assertTrue("Missing currency $required", codes.contains(required))
            }
    }

    @Test
    fun dailyNewspaperScheduler_shouldAutoRefreshWhenMissingStaleOrBefore4Am() {
        assertTrue(DailyNewspaperScheduler.shouldAutoRefresh(0L))
        val tenAm = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 27, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fresh = tenAm - 10L * 60_000L
        val stale = tenAm - 45L * 60_000L
        val beforeFourAm = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 27, 3, 55, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertFalse(DailyNewspaperScheduler.shouldAutoRefresh(fresh, tenAm))
        assertTrue(DailyNewspaperScheduler.shouldAutoRefresh(stale, tenAm))
        assertTrue(DailyNewspaperScheduler.shouldAutoRefresh(beforeFourAm, tenAm))
    }
}
