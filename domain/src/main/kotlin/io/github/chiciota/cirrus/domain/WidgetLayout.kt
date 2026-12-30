package io.github.chiciota.cirrus.domain

/** Layout chosen by the widget for the exact size granted by the launcher. */
enum class WidgetLayoutMode {
    /** Narrow 1x1 slot: icon and temperature stacked, optional city when tall enough. */
    MINI,

    /** Classic 2x1 slot: icon and temperature on one row, city underneath. */
    COMPACT,

    /** Roughly 2x2 square: icon and temperature, city, and the one-line summary below. */
    SQUARE,

    /** Wide 3x1 or 4x1 strip: icon and temperature on the left, city and summary on the right. */
    STRIP,

    /** Full 4x2 or taller card: icon, temperature, city, summary, and optional next hours. */
    SUMMARY,
}

data class WidgetLayoutSpec(
    val mode: WidgetLayoutMode,
    val showCity: Boolean,
    val showHours: Boolean,
    val isTall: Boolean,
    val summaryMaxLines: Int,
)

/**
 * Picks a widget layout for any launcher size, from a 1x1 tile or a 4x1 top strip to a tall
 * 4x3 forecast card.
 */
object WidgetLayout {

    const val MINI_MAX_WIDTH_DP = 110f
    const val MINI_CITY_MIN_HEIGHT_DP = 72f
    const val WIDE_MIN_WIDTH_DP = 200f
    const val SQUARE_MIN_HEIGHT_DP = 110f
    const val SUMMARY_MIN_HEIGHT_DP = 96f
    const val HOURS_MIN_HEIGHT_DP = 138f
    const val TALL_MIN_HEIGHT_DP = 180f

    fun choose(widthDp: Float, heightDp: Float): WidgetLayoutSpec = when {
        widthDp < MINI_MAX_WIDTH_DP -> WidgetLayoutSpec(
            mode = WidgetLayoutMode.MINI,
            showCity = heightDp >= MINI_CITY_MIN_HEIGHT_DP,
            showHours = false,
            isTall = false,
            summaryMaxLines = 0,
        )

        widthDp < WIDE_MIN_WIDTH_DP && heightDp >= SQUARE_MIN_HEIGHT_DP -> WidgetLayoutSpec(
            mode = WidgetLayoutMode.SQUARE,
            showCity = true,
            showHours = false,
            isTall = heightDp >= TALL_MIN_HEIGHT_DP,
            summaryMaxLines = if (heightDp >= 150f) 3 else 2,
        )

        widthDp < WIDE_MIN_WIDTH_DP -> WidgetLayoutSpec(
            mode = WidgetLayoutMode.COMPACT,
            showCity = true,
            showHours = false,
            isTall = false,
            summaryMaxLines = 0,
        )

        heightDp < SUMMARY_MIN_HEIGHT_DP -> WidgetLayoutSpec(
            mode = WidgetLayoutMode.STRIP,
            showCity = true,
            showHours = false,
            isTall = false,
            summaryMaxLines = if (heightDp >= 72f) 2 else 1,
        )

        else -> {
            val isTall = heightDp >= TALL_MIN_HEIGHT_DP
            WidgetLayoutSpec(
                mode = WidgetLayoutMode.SUMMARY,
                showCity = true,
                showHours = heightDp >= HOURS_MIN_HEIGHT_DP,
                isTall = isTall,
                summaryMaxLines = if (isTall) 3 else 2,
            )
        }
    }
}
