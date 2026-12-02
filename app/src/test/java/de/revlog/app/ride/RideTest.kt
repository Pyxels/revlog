package de.revlog.app.ride

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.util.Random
import kotlin.math.cos

class RideTest {
    private val t0 = Instant.parse("2026-06-01T10:00:00Z")
    private val metresPerDegree = Math.toRadians(1.0) * 6_371_000.0

    /** A point [x] metres east and [y] metres north of a fixed origin, [second] seconds after the start. */
    private fun point(
        second: Long,
        x: Double,
        y: Double,
        speed: Double? = null,
        elevation: Double? = null,
        accuracy: Double? = null,
    ) = GpsPoint(
        time = t0.plusSeconds(second),
        lat = 48.0 + y / metresPerDegree,
        lon = 11.0 + x / (metresPerDegree * cos(Math.toRadians(48.0))),
        elevation = elevation,
        speed = speed,
        accuracy = accuracy,
    )

    /** [count] points heading north at [speed] m/s, one per second, from [startSecond] and [startY]. */
    private fun north(
        count: Int,
        speed: Double = 10.0,
        startSecond: Long = 0,
        startY: Double = 0.0,
        reportSpeed: Boolean = true,
    ) = List(count) { i ->
        point(startSecond + i, 0.0, startY + i * speed, speed = if (reportSpeed) speed else null)
    }

    @Test
    fun `haversine on known coordinates`() {
        val paris = GpsPoint(t0, 48.8566, 2.3522)
        val london = GpsPoint(t0, 51.5074, -0.1278)
        assertEquals(343_556.0, haversineMetres(paris, london), 1.0)
        assertEquals(111_194.9, haversineMetres(GpsPoint(t0, 0.0, 0.0), GpsPoint(t0, 0.0, 1.0)), 0.1)
        assertEquals(0.0, haversineMetres(paris, paris), 1e-9)
    }

    @Test
    fun `steady ride`() {
        val stats = rideStats(listOf(north(61)))
        assertEquals(600.0, stats.distanceMetres, 0.01)
        assertEquals(Duration.ofSeconds(60), stats.duration)
        assertEquals(Duration.ofSeconds(60), stats.movingTime)
        assertEquals(10.0, stats.averageSpeedMps!!, 1e-3)
        assertEquals(10.0, stats.maxSpeedMps!!, 1e-9)
    }

    @Test
    fun `speed is derived from positions when not reported`() {
        val stats = rideStats(listOf(north(61, reportSpeed = false)))
        assertEquals(600.0, stats.distanceMetres, 0.01)
        assertEquals(Duration.ofSeconds(60), stats.movingTime)
        assertEquals(10.0, stats.maxSpeedMps!!, 1e-3)
    }

    @Test
    fun `nothing is measured across a pause`() {
        val before = north(11)
        // Resumed 2 minutes later, 1 km further north
        val after = north(11, startSecond = 130, startY = 1_100.0)
        val stats = rideStats(listOf(before, after))
        assertEquals(200.0, stats.distanceMetres, 0.01)
        assertEquals(Duration.ofSeconds(140), stats.duration)
        assertEquals(Duration.ofSeconds(20), stats.movingTime)
        assertEquals(10.0, stats.averageSpeedMps!!, 1e-3)
    }

    @Test
    fun `standing still adds neither moving time nor jitter distance`() {
        val moving = north(11)
        val jitter = List(30) { i -> point(11L + i, if (i % 2 == 0) 2.0 else -2.0, 100.0, speed = 0.2) }
        val stats = rideStats(listOf(moving + jitter))
        assertEquals(100.0, stats.distanceMetres, 0.01)
        assertEquals(Duration.ofSeconds(40), stats.duration)
        assertEquals(Duration.ofSeconds(10), stats.movingTime)
    }

    @Test
    fun `slow drift without reported speed counts as standing still`() {
        val drift = List(30) { i -> point(i.toLong(), 0.0, i * 0.5) }
        val stats = rideStats(listOf(drift))
        assertEquals(0.0, stats.distanceMetres, 1e-9)
        assertEquals(Duration.ZERO, stats.movingTime)
        assertNull(stats.averageSpeedMps)
    }

    @Test
    fun `a single reported speed spike does not set the max speed`() {
        val points = north(30).toMutableList()
        points[15] = points[15].copy(speed = 60.0)
        assertEquals(10.0, rideStats(listOf(points)).maxSpeedMps!!, 1e-9)
    }

    @Test
    fun `a position jump without reported speed does not set the max speed`() {
        val points = north(30, reportSpeed = false).toMutableList()
        points[15] = point(15, 300.0, 150.0)
        assertEquals(10.0, rideStats(listOf(points)).maxSpeedMps!!, 1e-3)
    }

    @Test
    fun `a sustained higher speed sets the max speed`() {
        val points = north(30).mapIndexed { i, p -> if (i in 10..14) p.copy(speed = 30.0) else p }
        assertEquals(30.0, rideStats(listOf(points)).maxSpeedMps!!, 1e-9)
    }

    @Test
    fun `inaccurate fixes are ignored`() {
        val points = north(21).toMutableList()
        points[10] = points[10].copy(lon = points[10].lon + 0.01, accuracy = 80.0)
        val stats = rideStats(listOf(points))
        assertEquals(200.0, stats.distanceMetres, 0.01)
        assertEquals(Duration.ofSeconds(20), stats.duration)
    }

    @Test
    fun `an empty track has no stats`() {
        val stats = rideStats(emptyList())
        assertEquals(0.0, stats.distanceMetres, 1e-9)
        assertEquals(Duration.ZERO, stats.duration)
        assertNull(stats.averageSpeedMps)
        assertNull(stats.maxSpeedMps)
        assertEquals(0.0, rideStats(listOf(emptyList())).elevationGainMetres, 1e-9)
    }

    @Test
    fun `elevation noise on the flat is no gain`() {
        val noise = List(100) { i -> 100.0 + if (i % 2 == 0) 2.0 else -2.0 }
        assertEquals(0.0, elevationGain(noise), 1e-9)
    }

    @Test
    fun `a noisy climb counts its height`() {
        val climb = List(101) { i -> i + if (i % 2 == 0) 2.0 else -2.0 }
        assertEquals(100.0, elevationGain(climb), 4.0)
    }

    @Test
    fun `small bumps below the threshold are no gain`() {
        assertEquals(0.0, elevationGain(listOf(100.0, 104.0, 100.0, 104.0, 100.0)), 1e-9)
    }

    @Test
    fun `a climb after a descent counts from the bottom`() {
        val profile = listOf(100.0, 90.0, 80.0, 70.0, 75.0, 80.0, 90.0)
        assertEquals(20.0, elevationGain(profile), 1e-9)
    }

    @Test
    fun `noise at the top of a climb counts once`() {
        val profile = listOf(0.0, 10.0, 20.0, 18.0, 21.0, 18.0, 21.0, 18.0)
        assertEquals(21.0, elevationGain(profile), 1e-9)
    }

    @Test
    fun `a dip before the first climb counts the climb from the bottom`() {
        assertEquals(14.0, elevationGain(listOf(100.0, 96.0, 104.0, 110.0)), 1e-9)
        assertEquals(54.0, elevationGain(listOf(100.0, 96.0, 120.0, 150.0)), 1e-9)
    }

    @Test
    fun `rolling hills above the threshold count every rise`() {
        assertEquals(24.0, elevationGain(listOf(100.0, 96.0, 104.0, 96.0, 104.0, 96.0, 104.0)), 1e-9)
    }

    @Test
    fun `a first descent is no gain until the climb after it`() {
        assertEquals(0.0, elevationGain(listOf(100.0, 103.0, 90.0, 80.0)), 1e-9)
        assertEquals(30.0, elevationGain(listOf(100.0, 103.0, 90.0, 80.0, 110.0)), 1e-9)
    }

    @Test
    fun `duration counts from the first raw fix even if it is inaccurate`() {
        val points = north(21).toMutableList()
        points[0] = points[0].copy(accuracy = 80.0)
        val stats = rideStats(listOf(points))
        assertEquals(Duration.ofSeconds(20), stats.duration)
        assertEquals(190.0, stats.distanceMetres, 0.01)
        assertEquals(Duration.ofSeconds(19), stats.movingTime)
    }

    /** One fix per second from [startSecond], heading north at 5 m/s, at the given [elevations]. */
    private fun climb(
        elevations: List<Double>,
        startSecond: Long = 0,
        startY: Double = 0.0,
    ) = elevations.mapIndexed { i, elevation ->
        point(startSecond + i, 0.0, startY + i * 5.0, speed = 5.0, elevation = elevation)
    }

    /** [profile] with uniform jitter of up to [jitter] metres either way, the same for every run with [seed]. */
    private fun noisy(
        profile: List<Double>,
        seed: Long,
        jitter: Double = 8.0,
    ): List<Double> {
        val random = Random(seed)
        return profile.map { it + (random.nextDouble() * 2 - 1) * jitter }
    }

    /** [seconds] values going linearly from [from] to [to], the last one short of [to]. */
    private fun ramp(
        from: Double,
        to: Double,
        seconds: Int,
    ) = List(seconds) { from + (to - from) * it / seconds }

    private fun gainOf(vararg segments: List<Double>) =
        rideStats(segments.mapIndexed { i, segment -> climb(segment, startSecond = i * 10_000L) }).elevationGainMetres

    @Test
    fun `flat elevation jitter of 8 m either way is no gain`() {
        for (seed in 1L..10) assertEquals(0.0, gainOf(noisy(List(900) { 500.0 }, seed)), 2.0)
    }

    @Test
    fun `a steady noisy climb of 50 m counts about 50 m`() {
        val profile = List(60) { 500.0 } + ramp(500.0, 550.0, 300) + List(60) { 550.0 }
        // What is left of the jitter on the flat stretches at the bottom and the top adds a few metres
        for (seed in 1L..10) assertEquals(50.0, gainOf(noisy(profile, seed)), 6.0)
    }

    @Test
    fun `climb, descent and climb count both climbs`() {
        val flat = List(60) { 0.0 }
        val profile =
            flat + ramp(0.0, 30.0, 120) + flat.map { 30.0 } + ramp(30.0, 0.0, 120) + flat + ramp(0.0, 30.0, 120) +
                flat.map { 30.0 }
        for (seed in 1L..10) assertEquals(60.0, gainOf(noisy(profile, seed)), 9.0)
    }

    @Test
    fun `single elevation spikes are no gain`() {
        val spiky = noisy(List(600) { 500.0 }, seed = 1, jitter = 2.0)
        val profile = spiky.mapIndexed { i, elevation -> elevation + if (i % 40 == 7) 30 else 0 }
        assertEquals(0.0, gainOf(profile), 1e-9)
    }

    @Test
    fun `fixes with poor vertical accuracy are left out of the elevation`() {
        // A minute of fixes reporting 40 m too high, each with a vertical accuracy of 50 m
        val profile = List(120) { 500.0 } + List(60) { 540.0 } + List(120) { 500.0 }
        val points = climb(profile)
        assertTrue(rideStats(listOf(points)).elevationGainMetres > 30)
        val flagged = points.mapIndexed { i, p -> if (i in 120 until 180) p.copy(verticalAccuracy = 50.0) else p }
        assertEquals(0.0, rideStats(listOf(flagged)).elevationGainMetres, 1e-9)
        // In the middle of the stretch no usable elevation is near enough
        assertNull(smoothElevations(flagged)[150])
        // A fix within the limit counts
        val fine = points.map { it.copy(verticalAccuracy = MAX_VERTICAL_ACCURACY_METRES) }
        assertEquals(rideStats(listOf(points)).elevationGainMetres, rideStats(listOf(fine)).elevationGainMetres, 1e-9)
    }

    @Test
    fun `elevation is smoothed per segment, never across a pause, and skips missing values`() {
        val first = climb(List(30) { 100.0 } + ramp(100.0, 120.0, 100) + List(30) { 120.0 })
        val second =
            climb(List(30) { 50.0 } + ramp(50.0, 70.0, 100) + List(30) { 70.0 }, startSecond = 200, startY = 1_000.0)
                .mapIndexed { i, p -> if (i % 3 == 0) p.copy(elevation = null) else p }
        assertEquals(40.0, rideStats(listOf(first, second)).elevationGainMetres, 1.0)
        // The first point of the second segment sees only its own segment
        assertEquals(50.0, smoothElevations(second)[0]!!, 2.0)
        // Nothing given within the window: unknown
        assertNull(smoothElevations(climb(List(40) { 0.0 }).map { it.copy(elevation = null) })[20])
    }

    @Test(timeout = 5_000)
    fun `fixes with a repeated time keep the elevation windows small`() {
        // A receiver repeating one time stamp for hours of fixes
        val stuck = List(50_000) { i -> point(0, 0.0, i * 5.0, speed = 5.0, elevation = 500.0 + i % 3) }
        val smoothed = smoothElevations(stuck)
        assertEquals(501.0, smoothed[25_000]!!, 0.5)
        assertEquals(0.0, rideStats(listOf(stuck)).elevationGainMetres, 1e-9)
    }

    @Test
    fun `the stored track carries the smoothed elevations the gain counts`() {
        val points = climb(noisy(List(60) { 500.0 } + ramp(500.0, 530.0, 120) + List(60) { 530.0 }, seed = 3))
        val smoothed = points.map { it.time }.zip(smoothElevations(points)).toMap()
        val stored = storedTrack(listOf(points)).single()
        assertTrue(stored.size < points.size)
        stored.forEach { assertEquals(smoothed.getValue(it.time)!!, it.elevation!!, 1e-9) }
    }

    @Test
    fun `the straight line across an auto-pause adds distance but no moving time`() {
        val before = north(11)
        // Crawled 50 m during a 30 s auto-pause
        val after = north(11, startSecond = 40, startY = 150.0)
        val stats = rideStats(listOf(before, after), afterAutoPause = setOf(1))
        assertEquals(250.0, stats.distanceMetres, 0.01)
        assertEquals(Duration.ofSeconds(20), stats.movingTime)
        assertEquals(250.0 / 20, stats.averageSpeedMps!!, 1e-3)
    }

    @Test
    fun `a gap after a manual pause adds nothing`() {
        val track =
            listOf(north(11), north(11, startSecond = 40, startY = 150.0), north(11, startSecond = 80, startY = 400.0))
        assertEquals(300.0, rideStats(track).distanceMetres, 0.01)
        // Only the gap before the auto-paused third segment counts
        assertEquals(450.0, rideStats(track, afterAutoPause = setOf(2)).distanceMetres, 0.01)
    }

    @Test
    fun `the line across an auto-pause runs from the last accurate fix`() {
        val before = north(11) + point(11, 0.0, 300.0, speed = 0.2, accuracy = 80.0)
        val after = north(11, startSecond = 40, startY = 150.0)
        // An auto-paused segment as the very first one has nothing to bridge from
        assertEquals(250.0, rideStats(listOf(before, after), afterAutoPause = setOf(0, 1)).distanceMetres, 0.01)
    }

    @Test
    fun `simplification drops collinear points`() {
        val simplified = simplifyTrack(listOf(north(100)))
        assertEquals(listOf(listOf(north(100).first(), north(100).last())), simplified)
    }

    @Test
    fun `simplification keeps a corner`() {
        val east = List(11) { i -> point(i.toLong(), i * 10.0, 0.0) }
        val up = List(10) { i -> point(11L + i, 100.0, (i + 1) * 10.0) }
        val simplified = simplifyTrack(listOf(east + up)).single()
        assertEquals(listOf(east.first(), east.last(), up.last()), simplified)
    }

    @Test
    fun `simplification drops wiggles within the tolerance and keeps larger ones`() {
        val small = List(5) { i -> point(i.toLong(), if (i == 2) 3.0 else 0.0, i * 50.0) }
        assertEquals(listOf(small[0], small[4]), simplifyTrack(listOf(small)).single())
        val large = List(5) { i -> point(i.toLong(), if (i == 2) 8.0 else 0.0, i * 50.0) }
        assertEquals(listOf(large[0], large[2], large[4]), simplifyTrack(listOf(large)).single())
    }

    @Test
    fun `simplification keeps the turning point of an out and back`() {
        val out = List(11) { i -> point(i.toLong(), 0.0, i * 10.0) }
        val back = List(10) { i -> point(11L + i, 0.0, 90.0 - i * 10.0) }
        assertEquals(listOf(out.first(), out.last(), back.last()), simplifyTrack(listOf(out + back)).single())
    }

    @Test
    fun `simplification keeps pause boundaries and drops inaccurate fixes`() {
        val first = north(20)
        val second = north(20, startSecond = 60, startY = 500.0).toMutableList()
        second[5] = second[5].copy(accuracy = 50.0)
        val simplified = simplifyTrack(listOf(first, second, emptyList()))
        assertEquals(listOf(listOf(first.first(), first.last()), listOf(second.first(), second.last())), simplified)
    }

    @Test
    fun `simplification handles short segments`() {
        val one = listOf(point(0, 0.0, 0.0))
        val two = north(2)
        assertEquals(listOf(one, two), simplifyTrack(listOf(one, two)))
    }

    @Test
    fun `auto-pause after standing still long enough`() {
        val pause = AutoPause()
        assertFalse(pause.update(t0, 10.0))
        for (s in 1L..5L) assertFalse(pause.update(t0.plusSeconds(s), 0.3))
        assertTrue(pause.update(t0.plusSeconds(6), 0.3))
        assertTrue(pause.paused)
    }

    @Test
    fun `moving again restarts the standing still timer`() {
        val pause = AutoPause()
        for (s in 0L..3L) pause.update(t0.plusSeconds(s), 0.0)
        assertFalse(pause.update(t0.plusSeconds(4), 5.0))
        for (s in 5L..9L) assertFalse(pause.update(t0.plusSeconds(s), 0.0))
        assertTrue(pause.update(t0.plusSeconds(10), 0.0))
    }

    @Test
    fun `auto-pause resumes only above the resume speed`() {
        val pause = AutoPause()
        for (s in 0L..5L) pause.update(t0.plusSeconds(s), 0.0)
        assertTrue(pause.paused)
        assertTrue(pause.update(t0.plusSeconds(6), 1.5))
        assertTrue(pause.update(t0.plusSeconds(7), null))
        assertFalse(pause.update(t0.plusSeconds(8), 2.0))
        assertFalse(pause.update(t0.plusSeconds(9), 0.0))
    }

    @Test
    fun `a fix without speed leaves the state unchanged`() {
        val pause = AutoPause()
        for (s in 0L..2L) pause.update(t0.plusSeconds(s), 0.0)
        assertFalse(pause.update(t0.plusSeconds(10), null))
        // The standing still timer kept running from second 0
        assertTrue(pause.update(t0.plusSeconds(11), 0.0))
    }
}
