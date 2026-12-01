package io.pureg.launcher.feature.wallpaper.domain

/**
 * Planeia a cascata ordenada de fallbacks entre estação, período e condição meteorológica
 * até ao ficheiro base `summer_day_clear.webp`.
 */
object WallpaperFallbackPlanner {

    const val FALLBACK_BASE_ASSET: String = "summer_day_clear.webp"

    fun buildPrimaryCandidates(
        season: Season,
        period: DayPeriod,
        condition: WeatherCondition,
    ): List<Pair<Season, String>> {
        val out = LinkedHashSet<Pair<Season, String>>()

        fun addForSeasonAndPeriod(s: Season, p: DayPeriod, c: WeatherCondition) {
            val file = fileNameForPrimary(s, p, c)
            if (file != null) {
                out.add(s to file)
            }
        }

        // 1. Correspondência exata; para crepúsculo com mau tempo, tenta primeiro nuvens do crepúsculo e depois dia/noite da condição
        if (period == DayPeriod.TWILIGHT && condition.occludesCelestials) {
            addForSeasonAndPeriod(season, DayPeriod.TWILIGHT, WeatherCondition.CLOUDY)
            addForSeasonAndPeriod(season, DayPeriod.DAY, condition)
            addForSeasonAndPeriod(season, DayPeriod.NIGHT, condition)
        } else {
            addForSeasonAndPeriod(season, period, condition)
        }

        // 2. Cadeia de degradação climática na mesma estação e período
        val conditionChain = degradationChain(condition)
        for (fallbackCond in conditionChain) {
            addForSeasonAndPeriod(season, period, fallbackCond)
        }

        // 3. Períodos alternativos na mesma estação
        val periodOrder = when (period) {
            DayPeriod.TWILIGHT -> listOf(DayPeriod.DAY, DayPeriod.NIGHT)
            DayPeriod.NIGHT -> listOf(DayPeriod.TWILIGHT, DayPeriod.DAY)
            DayPeriod.DAY -> listOf(DayPeriod.TWILIGHT, DayPeriod.NIGHT)
        }
        for (altPeriod in periodOrder) {
            addForSeasonAndPeriod(season, altPeriod, condition)
            for (fallbackCond in conditionChain) {
                addForSeasonAndPeriod(season, altPeriod, fallbackCond)
            }
        }

        // 4. Fallback entre estações (cair progressivamente para SUMMER até summer_day_clear.webp)
        if (season != Season.SUMMER) {
            addForSeasonAndPeriod(Season.SUMMER, period, condition)
            for (fallbackCond in conditionChain) {
                addForSeasonAndPeriod(Season.SUMMER, period, fallbackCond)
            }
            for (altPeriod in periodOrder) {
                addForSeasonAndPeriod(Season.SUMMER, altPeriod, condition)
                for (fallbackCond in conditionChain) {
                    addForSeasonAndPeriod(Season.SUMMER, altPeriod, fallbackCond)
                }
            }
        }

        out.add(Season.SUMMER to FALLBACK_BASE_ASSET)
        return out.toList()
    }

    fun buildFlashCandidates(
        season: Season,
        period: DayPeriod,
        condition: WeatherCondition,
    ): List<Pair<Season, String>> {
        if (!condition.isStorm) return emptyList()
        val flashSuffix = when (condition) {
            WeatherCondition.STORM_DRY -> "storm_dry_flash"
            WeatherCondition.STORM_WET -> "storm_wet_flash"
            else -> return emptyList()
        }
        // Nunca substituir o clarão pelo de outra estação nem de dia durante a noite:
        // se o *_flash.webp exato da mesma estação e período não existir, a UI desenha um clarão atmosférico recortado pela sky_mask.
        val effectivePeriod = if (period == DayPeriod.TWILIGHT) DayPeriod.NIGHT else period
        return listOf(season to "${season.assetKey}_${effectivePeriod.assetKey}_$flashSuffix.webp")
    }

    fun fileNameForPrimary(
        season: Season,
        period: DayPeriod,
        condition: WeatherCondition,
    ): String? {
        if (period == DayPeriod.TWILIGHT && condition.occludesCelestials) {
            return null
        }
        val condSuffix = when (condition) {
            WeatherCondition.CLEAR -> "clear"
            WeatherCondition.PARTLY_CLOUDY -> "partly_cloudy"
            WeatherCondition.CLOUDY -> "cloudy"
            WeatherCondition.FOG -> "fog"
            WeatherCondition.RAIN -> "rain"
            WeatherCondition.SNOW -> "snow"
            WeatherCondition.STORM_DRY -> "storm_dry_dark"
            WeatherCondition.STORM_WET -> "storm_wet_dark"
        }
        return "${season.assetKey}_${period.assetKey}_$condSuffix.webp"
    }

    private fun degradationChain(condition: WeatherCondition): List<WeatherCondition> = when (condition) {
        WeatherCondition.STORM_WET -> listOf(
            WeatherCondition.RAIN,
            WeatherCondition.CLOUDY,
            WeatherCondition.PARTLY_CLOUDY,
            WeatherCondition.CLEAR,
        )
        WeatherCondition.STORM_DRY,
        WeatherCondition.FOG,
        WeatherCondition.RAIN,
        WeatherCondition.SNOW,
        -> listOf(
            WeatherCondition.CLOUDY,
            WeatherCondition.PARTLY_CLOUDY,
            WeatherCondition.CLEAR,
        )
        WeatherCondition.CLOUDY -> listOf(
            WeatherCondition.PARTLY_CLOUDY,
            WeatherCondition.CLEAR,
        )
        WeatherCondition.PARTLY_CLOUDY -> listOf(WeatherCondition.CLEAR)
        WeatherCondition.CLEAR -> emptyList()
    }
}
