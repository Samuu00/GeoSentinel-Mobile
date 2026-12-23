// Interfaccia del meteo: il mini chip nelle testate e la card del rischio nel dettaglio di un sentiero.
package it.unical.geosentinel_mobile.weather.ui

import geosentinel_mobile.shared.generated.resources.trail_updated_day
import geosentinel_mobile.shared.generated.resources.trail_updated_today
import it.unical.geosentinel_mobile.trail.ui.updatedAt
import androidx.compose.runtime.remember
import kotlin.time.Instant
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import geosentinel_mobile.shared.generated.resources.Res
import geosentinel_mobile.shared.generated.resources.weather_attribution
import geosentinel_mobile.shared.generated.resources.weather_chip
import geosentinel_mobile.shared.generated.resources.weather_clear
import geosentinel_mobile.shared.generated.resources.weather_cloudy
import geosentinel_mobile.shared.generated.resources.weather_degrees
import geosentinel_mobile.shared.generated.resources.weather_fog
import geosentinel_mobile.shared.generated.resources.weather_rain
import geosentinel_mobile.shared.generated.resources.weather_reason_frost
import geosentinel_mobile.shared.generated.resources.weather_reason_snow
import geosentinel_mobile.shared.generated.resources.weather_reason_thunderstorm
import geosentinel_mobile.shared.generated.resources.weather_reason_wind
import geosentinel_mobile.shared.generated.resources.weather_risk_high
import geosentinel_mobile.shared.generated.resources.weather_risk_low
import geosentinel_mobile.shared.generated.resources.weather_risk_medium
import geosentinel_mobile.shared.generated.resources.weather_snow
import geosentinel_mobile.shared.generated.resources.weather_thunderstorm
import geosentinel_mobile.shared.generated.resources.weather_today
import geosentinel_mobile.shared.generated.resources.weather_tomorrow
import it.unical.geosentinel_mobile.api.model.LocalWeatherResponse
import it.unical.geosentinel_mobile.api.model.TrailWeatherRiskResponse
import it.unical.geosentinel_mobile.api.model.WeatherRiskDayResponse
import it.unical.geosentinel_mobile.core.ui.AppIcons
import it.unical.geosentinel_mobile.core.ui.GroupCard
import it.unical.geosentinel_mobile.core.ui.SkyPalette
import it.unical.geosentinel_mobile.core.ui.theme.warningTextColor
import it.unical.geosentinel_mobile.weather.data.WeatherRepository
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Meteo della zona per le testate: lo fornisce `App`; null (anche nei test di una schermata sola) = niente chip. */
internal val LocalAreaWeather = compositionLocalOf<LocalWeatherResponse?> { null }

/** Aggiorna il meteo della zona finché l'app è in primo piano. */
@Composable
internal fun WeatherUpdates(weather: WeatherRepository) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(weather, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { weather.follow() } }
}

/** Il tempo in poche categorie, con icona e nome. */
internal enum class Sky(val label: StringResource, val icon: (night: Boolean) -> ImageVector) {
    CLEAR(Res.string.weather_clear, { night -> if (night) AppIcons.Moon else AppIcons.Sun }),
    CLOUDY(Res.string.weather_cloudy, { AppIcons.Cloud }),
    FOG(Res.string.weather_fog, { AppIcons.CloudFog }),
    RAIN(Res.string.weather_rain, { AppIcons.CloudRain }),
    SNOW(Res.string.weather_snow, { AppIcons.Snowflake }),
    THUNDERSTORM(Res.string.weather_thunderstorm, { AppIcons.CloudLightning });

    companion object {
        /** Categoria di un codice WMO di Open-Meteo, null per un codice che non conosciamo. */
        fun of(code: Int): Sky? = when (code) {
            0, 1 -> CLEAR
            2, 3 -> CLOUDY
            45, 48 -> FOG
            in 51..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> THUNDERSTORM
            else -> null
        }
    }
}

/** Mini chip con l'icona del tempo e la temperatura, accanto a quello della luce. Senza dati non compare. */
@Composable
internal fun WeatherChip(palette: SkyPalette, night: Boolean) {
    val weather = LocalAreaWeather.current ?: return
    val sky = Sky.of(weather.weatherCode) ?: return
    val degrees = weather.temperature.roundToInt()
    val spoken = stringResource(Res.string.weather_chip, stringResource(sky.label), degrees)
    Surface(
        color = palette.chip,
        contentColor = palette.content,
        shape = CircleShape,
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
    ) {
        Row(
            Modifier.heightIn(min = 32.dp).padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(sky.icon(night), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.weather_degrees, degrees), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** I giorni da mostrare con la loro etichetta: solo oggi e domani, e solo con un livello che l'app conosce. */
internal fun TrailWeatherRiskResponse.shownDays(today: LocalDate): List<Pair<StringResource, WeatherRiskDayResponse>> {
    val tomorrow = today.plus(DatePeriod(days = 1))
    return days.sortedBy { it.date }.mapNotNull { day ->
        when {
            day.level == WeatherRiskDayResponse.Level.unknown_default_open_api -> null
            day.date == today -> Res.string.weather_today to day
            day.date == tomorrow -> Res.string.weather_tomorrow to day
            else -> null
        }
    }
}

/** "Oggi" in Italia, come per il server. */
internal fun weatherToday(): LocalDate = Clock.System.now().toLocalDateTime(TimeZone.of("Europe/Rome")).date

/** Rischio di oggi e domani su un sentiero, con l'attribuzione obbligatoria a Open-Meteo. */
@Composable
internal fun WeatherRiskCard(days: List<Pair<StringResource, WeatherRiskDayResponse>>, computedAt: Instant) {
    val stamp = remember(computedAt) { updatedAt(computedAt, Clock.System.now()) }
    val updated = if (stamp.today) stringResource(Res.string.trail_updated_today, stamp.time) else stringResource(Res.string.trail_updated_day, stamp.date, stamp.time)
    Column {
        GroupCard {
            days.forEachIndexed { index, (label, day) ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                DayRow(stringResource(label), day)
            }
        }
        Text(
            updated + "\n" + stringResource(Res.string.weather_attribution),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** Un giorno: livello e motivi. Ambra e mai rosso, che è riservato a SOS, pericoli critici e sentieri chiusi. */
@Composable
private fun DayRow(label: String, day: WeatherRiskDayResponse) {
    val colors = MaterialTheme.colorScheme
    val low = day.level == WeatherRiskDayResponse.Level.LOW
    val tint = if (low) colors.onSurfaceVariant else warningTextColor()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (low) AppIcons.Info else AppIcons.Alert, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(
                stringResource(
                    when (day.level) {
                        WeatherRiskDayResponse.Level.HIGH -> Res.string.weather_risk_high
                        WeatherRiskDayResponse.Level.MEDIUM -> Res.string.weather_risk_medium
                        else -> Res.string.weather_risk_low
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = if (low) colors.onSurface else tint,
            )
            val reasons = day.reasons.mapNotNull { it.label() }.map { stringResource(it) }
            if (reasons.isNotEmpty()) Text(reasons.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

/** Nome di un motivo, null per uno che questa versione dell'app non conosce. */
internal fun WeatherRiskDayResponse.Reasons.label(): StringResource? = when (this) {
    WeatherRiskDayResponse.Reasons.THUNDERSTORM -> Res.string.weather_reason_thunderstorm
    WeatherRiskDayResponse.Reasons.WIND -> Res.string.weather_reason_wind
    WeatherRiskDayResponse.Reasons.SNOW -> Res.string.weather_reason_snow
    WeatherRiskDayResponse.Reasons.FROST -> Res.string.weather_reason_frost
    WeatherRiskDayResponse.Reasons.unknown_default_open_api -> null
}
