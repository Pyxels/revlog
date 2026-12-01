package de.revlog.app.fuel

import java.time.LocalDate

/** A fill-up of one vehicle, as far as consumption is concerned. [id] orders fill-ups on the same date and km. */
data class FillUp(
    val id: Long,
    val date: LocalDate,
    val km: Int,
    val litres: Double,
    val totalPriceCents: Long,
    val fullTank: Boolean,
    /** A fill-up before this one was not logged, so the fuel between the two is unknown. */
    val missedPrevious: Boolean,
)

/**
 * A stretch from one full tank ([opening]) to the next ([closing]). [litres] and [costCents] are the sum of all
 * fill-ups after the opening one up to and including the closing one, so partial fill-ups count into the next full.
 */
data class Segment(
    val opening: FillUp,
    val closing: FillUp,
    val litres: Double,
    val costCents: Long,
    val distanceKm: Int,
) {
    /** Litres per 100 km. */
    val consumption: Double get() = litres * 100 / distanceKm
}

/**
 * Fuel figures of one vehicle. [segments] holds only the valid full-to-full segments, oldest first; each segment's
 * consumption belongs to its closing fill-up.
 */
data class FuelStats(
    val segments: List<Segment>,
) {
    /** Consumption of the latest valid segment, l/100 km. */
    val lastConsumption: Double? get() = segments.lastOrNull()?.consumption

    /** Total litres over total distance of the valid segments, l/100 km; not an average of the segment values. */
    val averageConsumption: Double? get() = averageConsumption(segments)

    /** Fuel cost per km in cents: cost of the fuel of the valid segments over their distance. */
    val costPerKmCents: Double? get() = costPerKmCents(segments)

    /** Consumption of the segment that the fill-up with [fillUpId] closes, if valid. */
    fun consumptionOf(fillUpId: Long): Double? = segments.find { it.closing.id == fillUpId }?.consumption
}

/** Order in time: by date, then km, then id (saved last counts as later). */
val FillUpOrder: Comparator<FillUp> = compareBy({ it.date }, { it.km }, { it.id })

fun fuelStats(fillUps: List<FillUp>): FuelStats = FuelStats(fuelSegments(fillUps))

/**
 * The valid full-to-full segments of [fillUps] (any order), oldest first. Fill-ups before the first full tank are
 * ignored, since the tank level there is unknown. A segment is left out when a fill-up after its opening one
 * (including the closing one) has [FillUp.missedPrevious] set, or when its distance or litres are not positive.
 */
fun fuelSegments(fillUps: List<FillUp>): List<Segment> {
    val segments = mutableListOf<Segment>()
    var opening: FillUp? = null
    var litres = 0.0
    var costCents = 0L
    var missed = false
    for (fillUp in fillUps.sortedWith(FillUpOrder)) {
        val open = opening
        if (open != null) {
            litres += fillUp.litres
            costCents += fillUp.totalPriceCents
            missed = missed || fillUp.missedPrevious
        }
        if (!fillUp.fullTank) continue
        if (open != null) {
            val distanceKm = fillUp.km - open.km
            if (!missed && distanceKm > 0 && litres > 0) {
                segments += Segment(open, fillUp, litres, costCents, distanceKm)
            }
        }
        opening = fillUp
        litres = 0.0
        costCents = 0L
        missed = false
    }
    return segments
}

/** Total litres over total distance of [segments], l/100 km; null without distance. */
fun averageConsumption(segments: List<Segment>): Double? {
    val distanceKm = segments.sumOf { it.distanceKm }
    return if (distanceKm > 0) segments.sumOf { it.litres } * 100 / distanceKm else null
}

/** Fuel cost of [segments] over their distance, cents per km; null without distance. */
fun costPerKmCents(segments: List<Segment>): Double? {
    val distanceKm = segments.sumOf { it.distanceKm }
    return if (distanceKm > 0) segments.sumOf { it.costCents }.toDouble() / distanceKm else null
}

/** Price per litre of a fill-up in cents; null without litres. */
fun pricePerLitreCents(fillUp: FillUp): Double? =
    if (fillUp.litres > 0) fillUp.totalPriceCents / fillUp.litres else null
