package dev.vizyovoice.domain

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.InfoTopic
import dev.vizyovoice.domain.model.Prayer
import dev.vizyovoice.domain.model.PrayerDay
import dev.vizyovoice.domain.port.outbound.PrayerTimesPort
import dev.vizyovoice.domain.service.PrayerService
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Mosquée Essalam, Chalon-sur-Saône, December (Mawaqit): the same times every day keep the tests readable. */
class FakePrayerTimes(
    var available: Boolean = true,
    var adjustment: Int = 0,
    val missing: MutableSet<LocalDate> = mutableSetOf(),
    val maghrib: (LocalDate) -> String = { "16:58" },
) : PrayerTimesPort {
    override suspend fun day(date: LocalDate): PrayerDay? {
        if (!available || date in missing) return null
        val raw = listOf("06:49", "08:06", "12:35", "14:35", maghrib(date), "18:45")
        return PrayerDay(date, Prayer.entries.zip(raw.map(LocalTime::parse)).toMap(), jumua = LocalTime.of(12, 45))
    }

    override suspend fun zone(): ZoneId = PARIS

    override suspend fun hijriAdjustment(): Int = adjustment

    companion object {
        val PARIS: ZoneId = ZoneId.of("Europe/Paris")
    }
}

class PrayerServiceTest {
    private val times = FakePrayerTimes()
    private val clock = FakeClock()
    private val service = PrayerService(times, clock)

    private fun at(text: String) {
        clock.now =
            LocalDateTime
                .parse(text)
                .atZone(FakePrayerTimes.PARIS)
                .toInstant()
                .toEpochMilli()
    }

    private suspend fun tell(
        topic: InfoTopic,
        prayer: Prayer? = null,
    ): Any? = (service.run(Command.Tell(topic, prayer)) as? Outcome.Success)?.value ?: service.run(Command.Tell(topic, prayer))

    @Test
    fun `next prayer with the time left, rounded up`() =
        runTest {
            at("2026-12-04T13:53:30")
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Prochaine prière : Asr à 14 h 35, dans 42 min"
            at("2026-12-04T05:00")
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Prochaine prière : Fajr à 6 h 49, dans 1 h 49"
        }

    @Test
    fun `after Isha the next prayer is tomorrow's Fajr`() =
        runTest {
            at("2026-12-04T22:10")
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Prochaine prière : Fajr à 6 h 49, dans 8 h 39"
            service.nextPrayer()?.at?.toLocalDateTime() shouldBe LocalDateTime.parse("2026-12-05T06:49")
        }

    @Test
    fun `a named prayer still to come, or already passed with tomorrow's time`() =
        runTest {
            at("2026-12-04T14:00")
            tell(InfoTopic.PRAYER_TIME, Prayer.MAGHRIB) shouldBe "Maghrib à 16 h 58, dans 2 h 58"
            at("2026-12-04T17:30")
            tell(InfoTopic.PRAYER_TIME, Prayer.MAGHRIB) shouldBe "Maghrib était à 16 h 58 ; demain à 16 h 58"
        }

    @Test
    fun `on Friday Dohr also gives the Jumua time`() =
        runTest {
            at("2026-12-04T09:00")
            tell(InfoTopic.PRAYER_TIME, Prayer.DHUHR) shouldBe "Dohr à 12 h 35, dans 3 h 35 (Joumoua à 12 h 45)"
            at("2026-12-05T09:00")
            tell(InfoTopic.PRAYER_TIME, Prayer.DHUHR) shouldBe "Dohr à 12 h 35, dans 3 h 35"
        }

    @Test
    fun `the whole day at once`() =
        runTest {
            at("2026-12-04T09:00")
            tell(InfoTopic.PRAYER_TIMES) shouldBe
                "Aujourd'hui : Fajr 6 h 49, Dohr 12 h 35 (Joumoua à 12 h 45), Asr 14 h 35, Maghrib 16 h 58, Icha 18 h 45"
            at("2026-12-05T09:00")
            tell(InfoTopic.PRAYER_TIMES) shouldBe "Aujourd'hui : Fajr 6 h 49, Dohr 12 h 35, Asr 14 h 35, Maghrib 16 h 58, Icha 18 h 45"
        }

    @Test
    fun `Hijri date follows Umm al-Qura plus the mosque adjustment`() =
        runTest {
            at("2026-12-04T09:00")
            tell(InfoTopic.HIJRI_DATE) shouldBe "Nous sommes le vendredi 4 décembre 2026, 24 Joumada al-akhira 1448"
            times.adjustment = -1
            tell(InfoTopic.HIJRI_DATE) shouldBe "Nous sommes le vendredi 4 décembre 2026, 23 Joumada al-akhira 1448"
        }

    @Test
    fun `outside Ramadan, the days left before it`() =
        runTest {
            at("2026-12-04T09:00")
            tell(InfoTopic.RAMADAN) shouldBe "Le Ramadan commence dans 66 jours, vers le lundi 8 février 2027"
            tell(InfoTopic.IFTAR) shouldBe "Pas de Ramadan en ce moment. Le Ramadan commence dans 66 jours, vers le lundi 8 février 2027"
        }

    @Test
    fun `during Ramadan, day number, iftar and suhour`() =
        runTest {
            at("2027-02-10T15:00")
            tell(InfoTopic.RAMADAN) shouldBe "Jour 3 du Ramadan, iftar à 16 h 58"
            tell(InfoTopic.IFTAR) shouldBe "Iftar à 16 h 58, dans 1 h 58"
            at("2027-02-10T19:00")
            tell(InfoTopic.IFTAR) shouldBe "L'iftar était à 16 h 58 ; demain à 16 h 58"
            tell(InfoTopic.SUHOOR) shouldBe "Fin du suhour (Fajr) à 6 h 49, dans 11 h 49"
        }

    @Test
    fun `Jumua in the next prayer and in tomorrow's answer`() =
        runTest {
            at("2026-12-04T09:00")
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Prochaine prière : Dohr à 12 h 35, dans 3 h 35 (Joumoua à 12 h 45)"
            at("2026-12-03T14:00")
            tell(InfoTopic.PRAYER_TIME, Prayer.DHUHR) shouldBe "Dohr était à 12 h 35 ; demain à 12 h 35 (Joumoua à 12 h 45)"
            at("2026-12-04T14:00")
            tell(InfoTopic.PRAYER_TIME, Prayer.DHUHR) shouldBe "Dohr était à 12 h 35 (Joumoua à 12 h 45) ; demain à 12 h 35"
        }

    @Test
    fun `durations stay right across daylight-saving changes`() =
        runTest {
            at("2027-03-27T22:00")
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Prochaine prière : Fajr à 6 h 49, dans 7 h 49"
            at("2026-10-24T22:00")
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Prochaine prière : Fajr à 6 h 49, dans 9 h 49"
        }

    @Test
    fun `midnight and the turn of the year`() =
        runTest {
            at("2026-12-04T00:00")
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Prochaine prière : Fajr à 6 h 49, dans 6 h 49"
            at("2026-12-31T22:00")
            service.nextPrayer()?.at?.toLocalDateTime() shouldBe LocalDateTime.parse("2027-01-01T06:49")
        }

    @Test
    fun `a missing tomorrow still answers today`() =
        runTest {
            times.missing += LocalDate.parse("2026-12-05")
            at("2026-12-04T17:30")
            tell(InfoTopic.PRAYER_TIME, Prayer.MAGHRIB) shouldBe "Maghrib était à 16 h 58"
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Prochaine prière : Icha à 18 h 45, dans 1 h 15"
            at("2026-12-04T22:00")
            tell(InfoTopic.NEXT_PRAYER) shouldBe "Horaire de la prochaine prière inconnu"
        }

    @Test
    fun `eve of Ramadan`() =
        runTest {
            at("2027-02-07T15:00")
            tell(InfoTopic.RAMADAN) shouldBe "Le Ramadan devrait commencer demain, lundi 8 février 2027"
            at("2027-02-07T19:00")
            tell(InfoTopic.IFTAR) shouldBe "Premier iftar demain à 16 h 58"
            tell(InfoTopic.SUHOOR) shouldBe "Fin du suhour (Fajr) à 6 h 49, dans 11 h 49"
        }

    @Test
    fun `last evening of Ramadan`() =
        runTest {
            at("2027-03-08T15:00")
            tell(InfoTopic.IFTAR) shouldBe "Iftar à 16 h 58, dans 1 h 58"
            at("2027-03-08T19:00")
            tell(InfoTopic.IFTAR) shouldBe "Le dernier iftar était ce soir : l'Aïd devrait être demain"
        }

    @Test
    fun `no timetable yet is a clear failure, Hijri still answers`() =
        runTest {
            times.available = false
            at("2026-12-04T09:00")
            service.run(Command.Tell(InfoTopic.NEXT_PRAYER)) shouldBe Outcome.Failure(DomainError.PrayerTimesUnavailable)
            tell(InfoTopic.HIJRI_DATE) shouldBe "Nous sommes le vendredi 4 décembre 2026, 24 Joumada al-akhira 1448"
            service.nextPrayer() shouldBe null
        }

    @Test
    fun `only answers Tell`() =
        runTest {
            service.run(Command.DisableDebugging) shouldBe null
        }
}
