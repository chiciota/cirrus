package io.github.chiciota.cirrus.ui.settings

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.BackgroundPlaceSelector
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.BackgroundSettings
import io.github.chiciota.cirrus.domain.model.FrostThreshold
import io.github.chiciota.cirrus.domain.model.RainThreshold
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.WindThreshold
import io.github.chiciota.cirrus.ui.components.CheckSwitch
import io.github.chiciota.cirrus.ui.components.CirrusMotion
import io.github.chiciota.cirrus.ui.components.SoftTextButton
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.widget.SummaryWidgetReceiver
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

typealias BackgroundChange = (BackgroundSettings) -> BackgroundSettings

/** Which city the widget and the notifications are about. */
@Composable
internal fun BackgroundPlaceSection(
    background: BackgroundSettings,
    places: List<SavedPlace>,
    palette: AtmospherePalette,
    onChange: (BackgroundChange) -> Unit,
) {
    val context = LocalContext.current
    SettingsGroup(title = stringResource(R.string.settings_section_place), palette = palette) {
        val fallback = BackgroundPlaceSelector.select(places, fixedPlaceId = null)
        if (fallback == null) {
            SettingsNote(stringResource(R.string.settings_place_empty), palette)
        } else {
            OptionRow(
                title = stringResource(R.string.settings_place_last_known),
                description = stringResource(R.string.settings_place_now, fallback.name) + "\n" +
                    stringResource(R.string.settings_place_last_known_desc),
                selected = places.none { it.id == background.fixedPlaceId },
                palette = palette,
                onClick = { onChange { it.copy(fixedPlaceId = null) } },
            )
            // The current location is already the first option.
            places.filterNot { it.isCurrentLocation }.forEach { place ->
                HorizontalDivider(color = palette.cardBorder)
                OptionRow(
                    title = place.name,
                    description = null,
                    selected = place.id == background.fixedPlaceId,
                    palette = palette,
                    onClick = { onChange { it.copy(fixedPlaceId = place.id) } },
                )
            }
        }
        if (remember(context) { canPinWidget(context) }) {
            HorizontalDivider(color = palette.cardBorder)
            SettingsAction(stringResource(R.string.settings_add_widget), palette) { pinWidget(context) }
        }
    }
}

/** Every notification is off until the user turns it on, and only then is the permission asked. */
@Composable
internal fun NotificationsSection(
    settings: AppSettings,
    palette: AtmospherePalette,
    onChange: (BackgroundChange) -> Unit,
) {
    val context = LocalContext.current
    val background = settings.background
    val resources = LocalResources.current
    val locale = resources.configuration.locales[0] ?: Locale.ENGLISH
    val formatter = remember(resources, settings, locale) { WeatherFormatter(resources, settings, locale) }

    var areNotificationsAllowed by remember { mutableStateOf(areNotificationsEnabled(context)) }
    LifecycleResumeEffect(context) {
        areNotificationsAllowed = areNotificationsEnabled(context)
        onPauseOrDispose { }
    }

    var pendingSwitch by rememberSaveable { mutableStateOf<NotificationSwitch?>(null) }
    var isPermissionRefused by rememberSaveable { mutableStateOf(false) }
    val permissionRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        areNotificationsAllowed = areNotificationsEnabled(context)
        isPermissionRefused = !isGranted
        pendingSwitch?.takeIf { isGranted }?.let { switch -> onChange { switch.set(it, true) } }
        pendingSwitch = null
    }

    fun onSwitch(switch: NotificationSwitch, isOn: Boolean) {
        val needsPermission = isOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !areNotificationsEnabled(context)
        if (needsPermission) {
            pendingSwitch = switch
            permissionRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onChange { switch.set(it, isOn) }
        }
    }

    SettingsGroup(title = stringResource(R.string.settings_section_notifications), palette = palette) {
        if (!areNotificationsAllowed && (background.hasAnyNotification || isPermissionRefused)) {
            SettingsNote(stringResource(R.string.settings_notifications_blocked), palette)
            SettingsAction(stringResource(R.string.settings_open_notifications), palette) {
                openNotificationSettings(context)
            }
            HorizontalDivider(color = palette.cardBorder)
        }

        SwitchRow(
            title = stringResource(R.string.settings_morning),
            description = stringResource(R.string.settings_morning_desc),
            isOn = background.isMorningSummaryOn,
            palette = palette,
            onSwitch = { onSwitch(NotificationSwitch.MORNING, it) },
        )
        FoldingRow(isOpen = background.isMorningSummaryOn) {
            MorningTimeRow(background.morningMinuteOfDay, palette) { minute ->
                onChange { it.copy(morningMinuteOfDay = minute) }
            }
        }
        HorizontalDivider(color = palette.cardBorder)

        SwitchRow(
            title = stringResource(R.string.settings_section_alerts),
            description = stringResource(R.string.settings_alerts_romania_note),
            isOn = background.areOfficialWarningsOn,
            palette = palette,
            onSwitch = { onSwitch(NotificationSwitch.OFFICIAL, it) },
        )
        HorizontalDivider(color = palette.cardBorder)

        SwitchRow(
            title = stringResource(R.string.settings_rain),
            description = stringResource(R.string.settings_rain_desc),
            isOn = background.isRainAlertOn,
            palette = palette,
            onSwitch = { onSwitch(NotificationSwitch.RAIN, it) },
        )
        FoldingRow(isOpen = background.isRainAlertOn) {
            ChoiceSettingBlock(
                label = stringResource(R.string.settings_rain_limit),
                options = RainThreshold.entries.map {
                    it to stringResource(R.string.settings_rain_limit_value, formatter.millimeters(it.mmPerHour))
                },
                selected = background.rainThreshold,
                palette = palette,
                onSelect = { limit -> onChange { it.copy(rainThreshold = limit) } },
            )
        }
        HorizontalDivider(color = palette.cardBorder)

        SwitchRow(
            title = stringResource(R.string.settings_frost),
            description = stringResource(R.string.settings_frost_desc),
            isOn = background.isFrostAlertOn,
            palette = palette,
            onSwitch = { onSwitch(NotificationSwitch.FROST, it) },
        )
        FoldingRow(isOpen = background.isFrostAlertOn) {
            ChoiceSettingBlock(
                label = stringResource(R.string.settings_frost_limit),
                options = FrostThreshold.entries.map { it to formatter.temperature(it.celsius) },
                selected = background.frostThreshold,
                palette = palette,
                onSelect = { limit -> onChange { it.copy(frostThreshold = limit) } },
            )
        }
        HorizontalDivider(color = palette.cardBorder)

        SwitchRow(
            title = stringResource(R.string.settings_wind),
            description = stringResource(R.string.settings_wind_desc),
            isOn = background.isWindAlertOn,
            palette = palette,
            onSwitch = { onSwitch(NotificationSwitch.WIND, it) },
        )
        FoldingRow(isOpen = background.isWindAlertOn) {
            ChoiceSettingBlock(
                label = stringResource(R.string.settings_wind_limit),
                options = WindThreshold.entries.map { it to formatter.wind(it.gustsKmh) },
                selected = background.windThreshold,
                palette = palette,
                onSelect = { limit -> onChange { it.copy(windThreshold = limit) } },
            )
        }
        HorizontalDivider(color = palette.cardBorder)

        SettingsNote(stringResource(R.string.settings_quiet_note), palette)
    }
}

/** Shown to everybody, because Android does not say which phones stop background work. */
@Composable
internal fun BatterySection(palette: AtmospherePalette) {
    val context = LocalContext.current
    SettingsGroup(title = stringResource(R.string.settings_section_battery), palette = palette) {
        SettingsNote(stringResource(R.string.settings_battery_note), palette)
        SettingsAction(stringResource(R.string.settings_open_app_details), palette) { openAppDetails(context) }
    }
}

private enum class NotificationSwitch(val set: (BackgroundSettings, Boolean) -> BackgroundSettings) {
    MORNING({ settings, isOn -> settings.copy(isMorningSummaryOn = isOn) }),
    OFFICIAL({ settings, isOn -> settings.copy(areOfficialWarningsOn = isOn) }),
    RAIN({ settings, isOn -> settings.copy(isRainAlertOn = isOn) }),
    FROST({ settings, isOn -> settings.copy(isFrostAlertOn = isOn) }),
    WIND({ settings, isOn -> settings.copy(isWindAlertOn = isOn) }),
}

@Composable
internal fun SwitchRow(
    title: String,
    description: String,
    isOn: Boolean,
    palette: AtmospherePalette,
    onSwitch: (Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = isOn,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Switch,
                onValueChange = onSwitch,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.onCardPrimary)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = palette.onCardSecondary)
        }
        CheckSwitch(isOn = isOn, interactionSource = interactionSource, palette = palette)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MorningTimeRow(
    minuteOfDay: Int,
    palette: AtmospherePalette,
    onChoose: (Int) -> Unit,
) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { isChoosing = true }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.settings_morning_time),
            style = MaterialTheme.typography.titleMedium,
            color = palette.onCardPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60).format(TIME_FORMAT),
            style = MaterialTheme.typography.titleLarge,
            color = palette.accent,
        )
    }

    if (isChoosing) {
        val state = rememberTimePickerState(
            initialHour = minuteOfDay / 60,
            initialMinute = minuteOfDay % 60,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { isChoosing = false },
            title = { Text(stringResource(R.string.settings_morning)) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // The clock face needs about 400 dp of height; on its side a phone has less.
                    if (LocalConfiguration.current.screenHeightDp >= CLOCK_MIN_SCREEN_HEIGHT_DP) {
                        TimePicker(state)
                    } else {
                        TimeInput(state)
                    }
                }
            },
            confirmButton = {
                SoftTextButton(
                    onClick = {
                        isChoosing = false
                        onChoose(state.hour * 60 + state.minute)
                    },
                ) { Text(stringResource(R.string.settings_time_confirm)) }
            },
            dismissButton = {
                SoftTextButton(onClick = { isChoosing = false }) {
                    Text(stringResource(R.string.settings_time_cancel))
                }
            },
        )
    }
}

/** The choice that belongs to a switch: it unfolds under its row when the switch is turned on. */
@Composable
private fun FoldingRow(isOpen: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isOpen,
        enter = expandVertically(tween(CirrusMotion.FADE_IN_MS, easing = CirrusMotion.EaseOut)) +
            fadeIn(tween(CirrusMotion.FADE_IN_MS)),
        exit = shrinkVertically(tween(CirrusMotion.FADE_IN_MS, easing = CirrusMotion.EaseOut)) +
            fadeOut(tween(CirrusMotion.FADE_OUT_MS)),
    ) {
        content()
    }
}

@Composable
private fun SettingsNote(text: String, palette: AtmospherePalette) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = palette.onCardSecondary,
        modifier = Modifier.padding(16.dp),
    )
}

@Composable
internal fun SettingsAction(text: String, palette: AtmospherePalette, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = palette.accent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private const val CLOCK_MIN_SCREEN_HEIGHT_DP = 560

private fun areNotificationsEnabled(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun openNotificationSettings(context: Context) = context.startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addNewTaskFlagOutsideActivity(context),
)

private fun openAppDetails(context: Context) = context.startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addNewTaskFlagOutsideActivity(context),
)

private fun Intent.addNewTaskFlagOutsideActivity(context: Context): Intent =
    if (context is Activity) this else addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun canPinWidget(context: Context): Boolean =
    AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

private fun pinWidget(context: Context) {
    AppWidgetManager.getInstance(context)
        ?.requestPinAppWidget(ComponentName(context, SummaryWidgetReceiver::class.java), null, null)
}
