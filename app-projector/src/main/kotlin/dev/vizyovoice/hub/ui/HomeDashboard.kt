package dev.vizyovoice.hub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.vizyovoice.domain.model.DailyVerse
import dev.vizyovoice.domain.model.DayForecast
import dev.vizyovoice.domain.model.HomeDay
import dev.vizyovoice.domain.model.Weather
import dev.vizyovoice.hub.R

/** Upper part of the home screen: clock and dates on the left with the weather, the verse of the day on the right. */
@Composable
internal fun HomeDashboard(
    time: String,
    day: HomeDay?,
    weather: Weather?,
    verse: DailyVerse?,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(time, fontSize = 112.sp, fontWeight = FontWeight.Light, color = Color.White)
            day?.let { today ->
                Text(today.date, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(today.hijri, style = MaterialTheme.typography.titleLarge, color = HubColors.Soft)
                today.nextPrayer?.let {
                    Text(
                        stringResource(R.string.home_next_prayer, it),
                        style = MaterialTheme.typography.titleLarge,
                        color = HubColors.Accent,
                    )
                }
            }
            weather?.let { WeatherCard(it) }
        }
        verse?.let { VerseCard(it, Modifier.weight(1.1f)) }
    }
}

@Composable
private fun WeatherCard(weather: Weather) {
    Column(
        modifier = Modifier.padding(top = 18.dp).background(HubColors.Card, RoundedCornerShape(20.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("${weather.temperature}°", fontSize = 56.sp, color = Color.White)
            Column {
                Text(weather.sky.label.replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(weather.place, style = MaterialTheme.typography.titleMedium, color = HubColors.Soft)
            }
        }
        Text(
            forecastLine(stringResource(R.string.home_today), weather.today),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        weather.tomorrow?.let {
            Text(
                forecastLine(stringResource(R.string.home_tomorrow), it),
                style = MaterialTheme.typography.titleMedium,
                color = HubColors.Soft,
            )
        }
    }
}

/** "Demain : 2° / 8°, pluie (40 %)". */
private fun forecastLine(
    label: String,
    day: DayForecast,
): String {
    val rain =
        day.rainChance
            ?.takeIf { it > 0 }
            ?.let { " ($it %)" }
            .orEmpty()
    return "$label : ${day.min}° / ${day.max}°, ${day.sky.label}$rain"
}

@Composable
private fun VerseCard(
    verse: DailyVerse,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.background(HubColors.Card, RoundedCornerShape(24.dp)).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.home_verse_title), style = MaterialTheme.typography.titleMedium, color = HubColors.Accent)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(
                verse.arabic,
                modifier = Modifier.fillMaxWidth(),
                fontSize = 34.sp,
                lineHeight = 56.sp,
                textAlign = TextAlign.Start,
                color = Color.White,
                maxLines = VERSE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            verse.french,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            maxLines = VERSE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        Text(verse.reference, style = MaterialTheme.typography.titleSmall, color = HubColors.Soft)
    }
}

private const val VERSE_LINES = 6
