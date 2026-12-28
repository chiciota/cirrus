package io.github.chiciota.cirrus.ui.details

import io.github.chiciota.cirrus.domain.ChartMath
import io.github.chiciota.cirrus.domain.ChartScale
import io.github.chiciota.cirrus.domain.model.ChartForm
import io.github.chiciota.cirrus.domain.model.ChartPanel
import io.github.chiciota.cirrus.domain.model.SeriesId

/** A chart panel converted to the user's units. All series of a panel share one [scale]. */
data class ChartPanelUi(
    val form: ChartForm,
    val series: List<ChartSeriesUi>,
    val scale: ChartScale,
    /** Zero-based panels may fill the area under the line; truncated axes must not. */
    val isZeroBased: Boolean,
)

data class ChartSeriesUi(
    val id: SeriesId,
    val values: List<Double?>,
    val lows: List<Double?>?,
)

object ChartPanelMapper {

    private class AxisRule(val minSpan: Double, val zeroBased: Boolean, val cap: Double? = null)

    /** @param toDisplay unit conversion for a stored metric value. */
    fun map(panel: ChartPanel, toDisplay: (SeriesId, Double) -> Double): ChartPanelUi {
        val series = panel.series.map { source ->
            ChartSeriesUi(
                id = source.id,
                values = source.values.map { value -> value?.let { toDisplay(source.id, it) } },
                lows = source.lows?.map { value -> value?.let { toDisplay(source.id, it) } },
            )
        }
        val known = series.flatMap { it.values + it.lows.orEmpty() }.filterNotNull()
        val rule = ruleFor(panel.series.first().id)
        return ChartPanelUi(
            form = panel.form,
            series = series,
            scale = ChartMath.niceScale(
                dataMin = known.min(),
                dataMax = known.max(),
                minSpan = rule.minSpan,
                zeroBased = rule.zeroBased,
                cap = rule.cap,
            ),
            isZeroBased = rule.zeroBased,
        )
    }

    private fun ruleFor(id: SeriesId): AxisRule = when (id) {
        SeriesId.TEMPERATURE,
        SeriesId.APPARENT_TEMPERATURE,
        SeriesId.DEW_POINT,
        -> AxisRule(minSpan = 6.0, zeroBased = false)

        SeriesId.PRECIPITATION_AMOUNT -> AxisRule(minSpan = 2.0, zeroBased = true)
        SeriesId.PRECIPITATION_PROBABILITY,
        SeriesId.HUMIDITY,
        SeriesId.MOON_ILLUMINATION,
        -> AxisRule(minSpan = 100.0, zeroBased = true, cap = 100.0)

        SeriesId.WIND_SPEED, SeriesId.WIND_GUSTS -> AxisRule(minSpan = 8.0, zeroBased = true)
        SeriesId.UV_INDEX -> AxisRule(minSpan = 4.0, zeroBased = true)
        SeriesId.EUROPEAN_AQI -> AxisRule(minSpan = 60.0, zeroBased = true)
        SeriesId.PRESSURE -> AxisRule(minSpan = 8.0, zeroBased = false)
        SeriesId.VISIBILITY -> AxisRule(minSpan = 10.0, zeroBased = true)
        SeriesId.POLLEN_ALDER,
        SeriesId.POLLEN_BIRCH,
        SeriesId.POLLEN_GRASS,
        SeriesId.POLLEN_MUGWORT,
        SeriesId.POLLEN_OLIVE,
        SeriesId.POLLEN_RAGWEED,
        -> AxisRule(minSpan = 10.0, zeroBased = true)

        SeriesId.SUN_ALTITUDE, SeriesId.MOON_ALTITUDE -> AxisRule(minSpan = 60.0, zeroBased = true)
        SeriesId.DAYLIGHT_MINUTES -> AxisRule(minSpan = 2.0, zeroBased = false)
    }
}
