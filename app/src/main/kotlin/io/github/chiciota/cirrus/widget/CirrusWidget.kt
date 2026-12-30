package io.github.chiciota.cirrus.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.chiciota.cirrus.MainActivity
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.background.BackgroundEntryPoint
import io.github.chiciota.cirrus.background.LaunchTarget
import io.github.chiciota.cirrus.data.local.AppLocaleManager
import io.github.chiciota.cirrus.domain.WidgetLayout
import io.github.chiciota.cirrus.domain.WidgetLayoutMode
import io.github.chiciota.cirrus.domain.WidgetLayoutSpec
import io.github.chiciota.cirrus.ui.alerts.AlertFormatter
import io.github.chiciota.cirrus.ui.components.SummaryFormatter
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WmoWeatherResources
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * One widget that adapts to every launcher size, from a 1x1 tile or a 4x1 top strip to a tall
 * 4x3 forecast card.
 */
class CirrusWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = BackgroundEntryPoint.from(context).widgetStateLoader().observe()
        val initial = states.first()
        provideContent {
            val state by states.collectAsState(initial)
            WidgetRoot(state)
        }
    }
}

/** What every part of the widget needs: text in the app language, colors and formatters. */
private class WidgetScope(baseContext: Context, state: WidgetState) {
    val context: Context = AppLocaleManager.localizedContext(baseContext, state.settings.language)
    val locale: Locale = Locale.forLanguageTag(state.settings.language.tag)
    val colors: WidgetColors = WidgetColors.resolve(
        theme = state.settings.theme,
        widgetBackground = state.settings.background.widgetBackground,
        context = baseContext,
    )
    val weather = WeatherFormatter(context.resources, state.settings, locale)

    /** Slightly firmer weight over transparent photo wallpapers so thin strokes stay crisp. */
    val secondaryWeight: FontWeight
        get() = if (colors.isTransparent) FontWeight.Medium else FontWeight.Normal

    fun string(id: Int, vararg arguments: Any): String = context.getString(id, *arguments)
}

@Composable
private fun WidgetRoot(state: WidgetState) {
    val baseContext = LocalContext.current
    val configuration = Configuration(baseContext.resources.configuration)
    val scope = remember(state, configuration) { WidgetScope(baseContext, state) }
    val size = LocalSize.current
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(ImageProvider(scope.colors.background))
            .clickable(actionStartActivity(openIntent(baseContext, state))),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            is WidgetState.NoPlace -> Message(null, scope.string(R.string.widget_no_place), scope)
            is WidgetState.NoForecast ->
                Message(state.place.name, scope.string(R.string.widget_no_forecast), scope)

            is WidgetState.Ready -> {
                val spec = WidgetLayout.choose(size.width.value, size.height.value)
                when (spec.mode) {
                    WidgetLayoutMode.MINI -> MiniLayout(state, spec, scope)
                    WidgetLayoutMode.COMPACT -> CompactLayout(state, scope)
                    WidgetLayoutMode.SQUARE -> SquareLayout(state, spec, scope)
                    WidgetLayoutMode.STRIP -> StripLayout(state, spec, scope)
                    WidgetLayoutMode.SUMMARY -> SummaryLayout(state, spec, scope)
                }
            }
        }
    }
}

private fun openIntent(context: Context, state: WidgetState): Intent = when (state) {
    is WidgetState.NoPlace -> Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    is WidgetState.NoForecast -> LaunchTarget(state.place.id, updatesLocation = true).toIntent(context)
    is WidgetState.Ready -> LaunchTarget(state.place.id, updatesLocation = true).toIntent(context)
}

@Composable
private fun Message(title: String?, text: String, scope: WidgetScope) {
    val scale = WidgetTextScale(scope.context, maxScale = LocalSize.current.height.value / 60f)
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            WidgetText(title, scale.size(14f), scope.colors.primary, weight = FontWeight.Medium)
        }
        WidgetText(
            text = text,
            size = scale.size(13f),
            color = scope.colors.secondary,
            weight = scope.secondaryWeight,
            maxLines = 3,
            align = TextAlign.Center,
        )
    }
}

/** Tight 1x1 tile: icon and temperature stacked, with the city when there is vertical room. */
@Composable
private fun MiniLayout(state: WidgetState.Ready, spec: WidgetLayoutSpec, scope: WidgetScope) {
    val size = LocalSize.current
    val scale = WidgetTextScale(
        scope.context,
        maxScale = minOf(size.height.value / 72f, size.width.value / 76f),
    )
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WeatherIcon(state.weatherCode, state.isDay, if (spec.showCity) 26.dp else 22.dp, scope)
        Temperature(state.temperatureC, scale.size(if (spec.showCity) 24f else 22f), scope)
        if (spec.showCity) {
            WidgetText(
                text = state.place.name,
                size = scale.size(11f),
                color = scope.colors.secondary,
                weight = FontWeight.Medium,
                align = TextAlign.Center,
            )
        }
    }
}

/** Classic 2x1 tile: icon and temperature, with the city underneath. */
@Composable
private fun CompactLayout(state: WidgetState.Ready, scope: WidgetScope) {
    val size = LocalSize.current
    val scale = WidgetTextScale(
        scope.context,
        maxScale = minOf(size.height.value / 78f, size.width.value / 128f),
    )
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WeatherIcon(state.weatherCode, state.isDay, 34.dp, scope)
            Spacer(GlanceModifier.width(6.dp))
            Temperature(state.temperatureC, scale.size(34f), scope)
        }
        WidgetText(
            text = placeLabel(state, scope),
            size = scale.size(12f),
            color = scope.colors.secondary,
            weight = FontWeight.Medium,
        )
    }
}

/** Roughly 2x2 square: icon and temperature at the top, city and summary underneath. */
@Composable
private fun SquareLayout(state: WidgetState.Ready, spec: WidgetLayoutSpec, scope: WidgetScope) {
    val size = LocalSize.current
    val scale = WidgetTextScale(
        scope.context,
        maxScale = minOf(size.height.value / 128f, size.width.value / 140f),
    )
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WeatherIcon(state.weatherCode, state.isDay, 34.dp, scope)
            Spacer(GlanceModifier.width(6.dp))
            Temperature(state.temperatureC, scale.size(34f), scope)
        }
        Spacer(GlanceModifier.height(4.dp))
        WidgetText(
            text = placeLabel(state, scope),
            size = scale.size(13f),
            color = scope.colors.primary,
            weight = FontWeight.Medium,
        )
        WidgetText(
            text = formattedSummary(state, scope),
            size = scale.size(12f),
            color = scope.colors.secondary,
            weight = scope.secondaryWeight,
            maxLines = spec.summaryMaxLines,
        )
    }
}

/** Wide 3x1 or 4x1 banner, suited for top-of-screen slots and minimal launchers. */
@Composable
private fun StripLayout(state: WidgetState.Ready, spec: WidgetLayoutSpec, scope: WidgetScope) {
    val size = LocalSize.current
    val scale = WidgetTextScale(
        scope.context,
        maxScale = minOf(size.height.value / 68f, size.width.value / 240f),
    )
    val horizontalPadding = if (scope.colors.isTransparent) 10.dp else 14.dp
    Row(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = horizontalPadding, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeatherIcon(state.weatherCode, state.isDay, 34.dp, scope)
        Spacer(GlanceModifier.width(6.dp))
        Temperature(state.temperatureC, scale.size(32f), scope)
        Spacer(GlanceModifier.width(12.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            WidgetText(
                text = placeLabel(state, scope),
                size = scale.size(13f),
                color = scope.colors.primary,
                weight = FontWeight.Medium,
            )
            WidgetText(
                text = formattedSummary(state, scope),
                size = scale.size(12f),
                color = scope.colors.secondary,
                weight = scope.secondaryWeight,
                maxLines = spec.summaryMaxLines,
            )
        }
    }
}

/** Current conditions with the one-line summary, and the next hours below. */
@Composable
private fun SummaryLayout(state: WidgetState.Ready, spec: WidgetLayoutSpec, scope: WidgetScope) {
    val size = LocalSize.current
    val scale = WidgetTextScale(
        scope.context,
        maxScale = if (spec.showHours) (size.height.value - 60f) / 90f else size.height.value / 84f,
    )
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeatherIcon(state.weatherCode, state.isDay, if (spec.isTall) 48.dp else 40.dp, scope)
            Spacer(GlanceModifier.width(8.dp))
            Temperature(state.temperatureC, scale.size(if (spec.isTall) 44f else 36f), scope)
            Spacer(GlanceModifier.width(14.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText(
                    text = placeLabel(state, scope),
                    size = scale.size(14f),
                    color = scope.colors.primary,
                    weight = FontWeight.Medium,
                )
                WidgetText(
                    text = formattedSummary(state, scope),
                    size = scale.size(13f),
                    color = scope.colors.secondary,
                    weight = scope.secondaryWeight,
                    maxLines = spec.summaryMaxLines,
                )
            }
        }
        if (spec.showHours && state.hours.isNotEmpty()) {
            Spacer(if (spec.isTall) GlanceModifier.defaultWeight() else GlanceModifier.height(8.dp))
            HoursRow(state.hours, scale, scope)
        }
    }
}

@Composable
private fun HoursRow(hours: List<WidgetHour>, scale: WidgetTextScale, scope: WidgetScope) {
    val columnWidth = 46f * (scale.size(12f).value / 12f).coerceAtLeast(1f) * scope.fontScale()
    val visible = ((LocalSize.current.width.value - 32f) / columnWidth).toInt().coerceIn(3, WidgetStateMapper.MAX_HOURS)
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        hours.take(visible).forEach { hour ->
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                WidgetText(
                    text = scope.weather.hour(hour.hourOfDay),
                    size = scale.size(12f),
                    color = scope.colors.secondary,
                    weight = scope.secondaryWeight,
                )
                WeatherIcon(hour.weatherCode, hour.isDay, 26.dp, scope)
                WidgetText(
                    text = scope.weather.temperature(hour.temperatureC),
                    size = scale.size(14f),
                    color = scope.colors.primary,
                    weight = FontWeight.Medium,
                )
            }
        }
    }
}

private fun WidgetScope.fontScale(): Float = context.resources.configuration.fontScale

private fun formattedSummary(state: WidgetState.Ready, scope: WidgetScope): String =
    SummaryFormatter.format(
        context = scope.context,
        summary = state.summary,
        temperatureUnit = state.settings.temperatureUnit,
        locale = scope.locale,
    )

/** The city is always named, because it can differ from where the phone is right now. */
private fun placeLabel(state: WidgetState.Ready, scope: WidgetScope): String {
    val outdatedSince = state.outdatedSinceEpochSeconds ?: return state.place.name
    val time = AlertFormatter(scope.context.resources, scope.locale, state.zone, state.nowEpochSeconds)
        .timeOrMoment(outdatedSince)
    return scope.string(R.string.widget_place_outdated, state.place.name, time)
}

@Composable
private fun Temperature(celsius: Double?, size: TextUnit, scope: WidgetScope) {
    Text(
        text = scope.weather.temperature(celsius),
        maxLines = 1,
        style = TextStyle(
            color = scope.colors.primary,
            fontSize = size,
            fontFamily = FontFamily(if (scope.colors.isTransparent) "sans-serif" else "sans-serif-light"),
        ),
    )
}

@Composable
private fun WeatherIcon(weatherCode: Int?, isDay: Boolean, size: Dp, scope: WidgetScope) {
    val sizePx = (size.value * scope.context.resources.displayMetrics.density).roundToInt()
    val layers = remember(weatherCode, isDay, sizePx) {
        WidgetIconRenderer.render(weatherCode, isDay, sizePx)
    }
    val description = scope.string(WmoWeatherResources.descriptionRes(weatherCode))
    Box {
        layers.entries.forEachIndexed { index, (layer, mask) ->
            Image(
                provider = ImageProvider(mask),
                contentDescription = description.takeIf { index == 0 },
                modifier = GlanceModifier.size(size),
                colorFilter = ColorFilter.tint(scope.colors.iconLayers.getValue(layer)),
            )
        }
    }
}

@Composable
private fun WidgetText(
    text: String,
    size: TextUnit,
    color: ColorProvider,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        maxLines = maxLines,
        style = TextStyle(color = color, fontSize = size, fontWeight = weight, textAlign = align),
    )
}
