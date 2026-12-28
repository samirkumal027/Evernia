package com.example.data

import java.util.Calendar
import java.util.concurrent.TimeUnit

data class SimpleDate(val year: Int, val month: Int, val day: Int) {
    fun format(): String = "%04d-%02d-%02d".format(year, month, day)
}

data class AgeBreakdown(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val daysUntilNextBirthday: Int,
    val birthAd: SimpleDate,
    val birthBs: SimpleDate,
    val todayAd: SimpleDate,
    val todayBs: SimpleDate,
)

/**
 * Accurate offline Bikram Sambat (BS) <-> Gregorian (AD) converter (BS 2000-2090 / AD 1943-2033).
 * Reference epoch: 2000-01-01 BS == 1943-04-14 AD.
 */
object NepaliDateConverter {

    val bsMonthsEn = listOf(
        "Baishakh", "Jestha", "Ashadh", "Shrawan", "Bhadra", "Ashwin",
        "Kartik", "Mangsir", "Poush", "Magh", "Falgun", "Chaitra",
    )

    val bsMonthsNe = listOf(
        "बैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज",
        "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत",
    )

    // Days in each BS month (Baisakh..Chaitra) for years 2000..2090 BS
    private val bsMonthDays: Map<Int, IntArray> = mapOf(
        2000 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2001 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2002 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2003 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2004 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2005 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2006 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2007 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2008 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2009 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2010 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2011 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2012 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2013 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2014 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2015 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2016 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2017 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2018 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2019 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2020 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2021 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2022 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2023 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2024 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2025 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2026 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2027 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2028 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2029 to intArrayOf(31, 31, 32, 31, 32, 30, 30, 29, 30, 29, 30, 30),
        2030 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2031 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2032 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2033 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2034 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2035 to intArrayOf(30, 32, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2036 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2037 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2038 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2039 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2040 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2041 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2042 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2043 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2044 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2045 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2046 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2047 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2048 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2049 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2050 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2051 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2052 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2053 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2054 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2055 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2056 to intArrayOf(31, 31, 32, 31, 32, 30, 30, 29, 30, 29, 30, 30),
        2057 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2058 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2059 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2060 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2061 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2062 to intArrayOf(30, 32, 31, 32, 31, 31, 29, 30, 29, 30, 29, 31),
        2063 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2064 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2065 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2066 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 29, 31),
        2067 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2068 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2069 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2070 to intArrayOf(31, 31, 31, 32, 31, 31, 29, 30, 30, 29, 30, 30),
        2071 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2072 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 29, 30, 29, 30, 30),
        2073 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 31),
        2074 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2075 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2076 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2077 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2078 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2079 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2080 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2081 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2082 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2083 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        2084 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        2085 to intArrayOf(31, 32, 31, 32, 30, 31, 30, 30, 29, 30, 30, 30),
        2086 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2087 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 30, 29, 30, 30, 30),
        2088 to intArrayOf(30, 31, 32, 32, 30, 31, 30, 30, 29, 30, 30, 30),
        2089 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2090 to intArrayOf(30, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
    )

    private const val REF_BS_YEAR = 2000
    private const val REF_AD_YEAR = 1943
    private const val REF_AD_MONTH = 4 // April (1-indexed)
    private const val REF_AD_DAY = 14

    fun daysInBsMonth(year: Int, month: Int): Int? {
        val arr = bsMonthDays[year] ?: return null
        if (month !in 1..12) return null
        return arr[month - 1]
    }

    private fun adToEpochDays(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
        }
        return Math.floorDiv(cal.timeInMillis, TimeUnit.DAYS.toMillis(1))
    }

    private fun epochDaysToAd(days: Long): SimpleDate {
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            timeInMillis = days * TimeUnit.DAYS.toMillis(1)
        }
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun isValidAd(year: Int, month: Int, day: Int): Boolean {
        if (year !in 1943..2033 || month !in 1..12 || day !in 1..31) return false
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            isLenient = false
            clear()
            set(year, month - 1, day)
        }
        return runCatching { cal.timeInMillis }.isSuccess
    }

    fun isValidBs(year: Int, month: Int, day: Int): Boolean {
        val maxD = daysInBsMonth(year, month) ?: return false
        return day in 1..maxD
    }

    fun adToBs(adYear: Int, adMonth: Int, adDay: Int): SimpleDate? {
        if (!isValidAd(adYear, adMonth, adDay)) return null
        var diff = adToEpochDays(adYear, adMonth, adDay) - adToEpochDays(REF_AD_YEAR, REF_AD_MONTH, REF_AD_DAY)
        if (diff < 0) return null

        var y = REF_BS_YEAR
        var m = 1
        var d = 1

        while (diff > 0) {
            val md = daysInBsMonth(y, m) ?: return null
            val remainingInMonth = md - d
            if (diff <= remainingInMonth) {
                d += diff.toInt()
                diff = 0
            } else {
                diff -= (remainingInMonth + 1)
                d = 1
                m++
                if (m > 12) {
                    m = 1
                    y++
                }
            }
        }
        return SimpleDate(y, m, d)
    }

    fun bsToAd(bsYear: Int, bsMonth: Int, bsDay: Int): SimpleDate? {
        if (!isValidBs(bsYear, bsMonth, bsDay)) return null
        var totalDays = 0L
        for (y in REF_BS_YEAR until bsYear) {
            val arr = bsMonthDays[y] ?: return null
            totalDays += arr.sum()
        }
        val curr = bsMonthDays[bsYear] ?: return null
        for (m in 1 until bsMonth) {
            totalDays += curr[m - 1]
        }
        totalDays += (bsDay - 1)
        val refEpoch = adToEpochDays(REF_AD_YEAR, REF_AD_MONTH, REF_AD_DAY)
        return epochDaysToAd(refEpoch + totalDays)
    }

    fun todayAd(): SimpleDate {
        val cal = Calendar.getInstance()
        return SimpleDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun calculateAgeFromAd(birthAd: SimpleDate, today: SimpleDate = todayAd()): AgeBreakdown? {
        if (!isValidAd(birthAd.year, birthAd.month, birthAd.day)) return null
        val birthEpoch = adToEpochDays(birthAd.year, birthAd.month, birthAd.day)
        val todayEpoch = adToEpochDays(today.year, today.month, today.day)
        if (birthEpoch > todayEpoch) return null

        val birthBs = adToBs(birthAd.year, birthAd.month, birthAd.day) ?: return null
        val todayBs = adToBs(today.year, today.month, today.day) ?: return null

        var years = today.year - birthAd.year
        var months = today.month - birthAd.month
        var days = today.day - birthAd.day

        if (days < 0) {
            val prevMonthCal = Calendar.getInstance().apply {
                clear()
                set(today.year, today.month - 1, 1)
                add(Calendar.MONTH, -1)
            }
            days += prevMonthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            months -= 1
        }
        if (months < 0) {
            months += 12
            years -= 1
        }

        // Next birthday countdown
        var nextBdayYear = today.year
        var nextBdayEpoch = adToEpochDays(nextBdayYear, birthAd.month, birthAd.day.coerceAtMost(28.takeIf { birthAd.month == 2 && birthAd.day == 29 } ?: 31))
        if (nextBdayEpoch < todayEpoch) {
            nextBdayYear++
            nextBdayEpoch = adToEpochDays(nextBdayYear, birthAd.month, birthAd.day.coerceAtMost(28.takeIf { birthAd.month == 2 && birthAd.day == 29 } ?: 31))
        }
        val daysToNext = (nextBdayEpoch - todayEpoch).toInt().coerceAtLeast(0)

        return AgeBreakdown(
            years = years,
            months = months,
            days = days,
            totalDays = todayEpoch - birthEpoch,
            daysUntilNextBirthday = daysToNext,
            birthAd = birthAd,
            birthBs = birthBs,
            todayAd = today,
            todayBs = todayBs,
        )
    }

    fun calculateAgeFromBs(birthBs: SimpleDate, today: SimpleDate = todayAd()): AgeBreakdown? {
        val ad = bsToAd(birthBs.year, birthBs.month, birthBs.day) ?: return null
        return calculateAgeFromAd(ad, today)
    }
}
