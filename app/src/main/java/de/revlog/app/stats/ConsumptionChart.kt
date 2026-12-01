package de.revlog.app.stats

/**
 * The shape of the consumption chart, independent of its size: positions are fractions of the plot area, x from
 * left (0) to right (1), y from bottom (0) to top (1).
 */
data class ConsumptionChart(
    /** One x per value, spaced evenly by fill-up; a single value sits in the middle. */
    val xs: List<Float>,
    val ys: List<Float>,
    /** The average's reference line, if there is an average. */
    val averageY: Float?,
    /** The value range the plot shows, l/100 km. */
    val low: Double,
    val high: Double,
    /** The points labelled as lowest and highest; null when all values are equal (nothing stands out). */
    val minIndex: Int?,
    val maxIndex: Int?,
)

/** The narrowest value range the chart shows, l/100 km, so small differences do not look dramatic. */
const val MIN_CHART_SPAN = 0.5

/**
 * Shapes [values] (l/100 km per fill-up, oldest first) and their [average] for the chart. The value range is
 * shortened to the values and the average instead of starting at 0, but spans at least [MIN_CHART_SPAN] around
 * their middle and never goes below 0. Null without values.
 */
fun consumptionChart(
    values: List<Double>,
    average: Double?,
): ConsumptionChart? {
    if (values.isEmpty()) return null
    val all = values + listOfNotNull(average)
    var low = all.min()
    var high = all.max()
    if (high - low < MIN_CHART_SPAN) {
        val middle = (low + high) / 2
        low = (middle - MIN_CHART_SPAN / 2).coerceAtLeast(0.0)
        high = low + MIN_CHART_SPAN
    }
    val span = high - low

    fun y(value: Double) = ((value - low) / span).toFloat()

    val xs = values.indices.map { if (values.size == 1) 0.5f else it.toFloat() / (values.size - 1) }
    val distinct = values.min() != values.max()
    return ConsumptionChart(
        xs = xs,
        ys = values.map(::y),
        averageY = average?.let(::y),
        low = low,
        high = high,
        minIndex = if (distinct) values.indexOf(values.min()) else null,
        maxIndex = if (distinct) values.indexOf(values.max()) else null,
    )
}
