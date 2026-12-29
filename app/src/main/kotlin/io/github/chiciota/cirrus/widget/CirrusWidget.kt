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
import io.github.chiciota.cirrus.ui.alerts.AlertFormatter
import io.github.chiciota.cirrus.ui.components.SummaryFormatter
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WmoWeatherResources
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * One widget with two layouts. The launcher offers it in two sizes, and either of them changes its
 * layout when it is resized.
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
    val colors: WidgetColors = WidgetColors.resolve(state.settings.theme, baseContext)
    val weather = WeatherFormatter(context.resources, state.settings, locale)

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

            is WidgetState.Ready -> if (size.width >= SUMMARY_MIN_WIDTH && size.height >= SUMMARY_MIN_HEIGHT) {
                SummaryLayout(state, scope)
            } else {
                CompactLayout(state, scope)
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
        WidgetText(text, scale.size(13f), scope.colors.secondary, maxLines = 3, align = TextAlign.Center)
    }
}

/** Icon and temperature, with the city underneath. */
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

/** Current conditions with the one-line summary, and the next hours below. */
@Composable
private fun SummaryLayout(state: WidgetState.Ready, scope: WidgetScope) {
    val size = LocalSize.current
    val isTall = size.height >= TALL_MIN_HEIGHT
    val showsHours = size.height >= HOURS_MIN_HEIGHT
    val scale = WidgetTextScale(
        scope.context,
        maxScale = if (showsHours) (size.height.value - 60f) / 90f else size.height.value / 84f,
    )
    Column(
        modifier = GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeatherIcon(state.weatherCode, state.isDay, if (isTall) 48.dp else 40.dp, scope)
            Spacer(GlanceModifier.width(8.dp))
            Temperature(state.temperatureC, scale.size(if (isTall) 44f else 36f), scope)
            Spacer(GlanceModifier.width(14.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetText(
                    text = placeLabel(state, scope),
                    size = scale.size(14f),
                    color = scope.colors.primary,
                    weight = FontWeight.Medium,
                )
                WidgetText(
                    text = SummaryFormatter.format(
                        context = scope.context,
                        summary = state.summary,
                        temperatureUnit = state.settings.temperatureUnit,
                        locale = scope.locale,
                    ),
                    size = scale.size(13f),
                    color = scope.colors.secondary,
                    maxLines = if (isTall) 3 else 2,
                )
            }
        }
        if (showsHours && state.hours.isNotEmpty()) {
            Spacer(if (isTall) GlanceModifier.defaultWeight() else GlanceModifier.height(8.dp))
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
                WidgetText(scope.weather.hour(hour.hourOfDay), scale.size(12f), scope.colors.secondary)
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
            fontFamily = FontFamily("sans-serif-light"),
        ),
    )
}

@Composable
private fun WeatherIcon(weatherCode: Int?, isDay: Boolean, size: Dp, scope: WidgetScope) {
    val sizePx = (size.value * scope.context.resources.displayMetrics.density).roundToInt()
    val main = remember(weatherCode, isDay, sizePx) {
        WidgetIconRenderer.render(weatherCode, isDay, WidgetIconRenderer.Layer.MAIN, sizePx)
    }
    val accent = remember(weatherCode, isDay, sizePx) {
        WidgetIconRenderer.render(weatherCode, isDay, WidgetIconRenderer.Layer.ACCENT, sizePx)
    }
    Box {
        Image(
            provider = ImageProvider(main),
            contentDescription = scope.string(WmoWeatherResources.descriptionRes(weatherCode)),
            modifier = GlanceModifier.size(size),
            colorFilter = ColorFilter.tint(scope.colors.primary),
        )
        Image(
            provider = ImageProvider(accent),
            contentDescription = null,
            modifier = GlanceModifier.size(size),
            colorFilter = ColorFilter.tint(scope.colors.accent),
        )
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

private val SUMMARY_MIN_WIDTH = 220.dp
private val SUMMARY_MIN_HEIGHT = 84.dp
private val HOURS_MIN_HEIGHT = 138.dp
private val TALL_MIN_HEIGHT = 180.dp
