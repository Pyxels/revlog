package de.revlog.app.chart

/**
 * The index of the value in [sorted] (ascending, repeats allowed) nearest to [value]; on a tie the lower index, so
 * of two points at the same position the first wins. -1 for an empty array.
 */
fun nearestIndex(
    sorted: DoubleArray,
    value: Double,
): Int {
    if (sorted.isEmpty()) return -1
    // First index whose value is at least [value]
    var low = 0
    var high = sorted.size
    while (low < high) {
        val middle = (low + high) ushr 1
        if (sorted[middle] < value) low = middle + 1 else high = middle
    }
    if (low == sorted.size) return firstOf(sorted, sorted.size - 1)
    if (low == 0) return 0
    val before = low - 1
    return if (value - sorted[before] <= sorted[low] - value) firstOf(sorted, before) else low
}

/** The first index holding the same value as [index]. */
private fun firstOf(
    sorted: DoubleArray,
    index: Int,
): Int {
    var i = index
    while (i > 0 && sorted[i - 1] == sorted[index]) i--
    return i
}

/** The value range a graph shows. */
data class ValueRange(
    val low: Double,
    val high: Double,
) {
    val span: Double get() = high - low

    /** Where [value] sits in the range, 0 at [low] and 1 at [high]. */
    fun fraction(value: Double): Double = (value - low) / span
}

/**
 * The range of the finite [values], widened around their middle to at least [minSpan]; with [fromZero] it starts at
 * 0 (and stretches to at least [minSpan]). A widened range never goes below 0 when the values do not. Null without a
 * finite value.
 */
fun valueRange(
    values: DoubleArray,
    minSpan: Double,
    fromZero: Boolean = false,
): ValueRange? {
    var low = Double.POSITIVE_INFINITY
    var high = Double.NEGATIVE_INFINITY
    for (value in values) {
        if (!value.isFinite()) continue
        if (value < low) low = value
        if (value > high) high = value
    }
    if (low > high) return null
    if (fromZero) return ValueRange(minOf(0.0, low), maxOf(high, minOf(0.0, low) + minSpan))
    if (high - low < minSpan) {
        val middle = (low + high) / 2
        val floor = if (low >= 0) 0.0 else Double.NEGATIVE_INFINITY
        low = (middle - minSpan / 2).coerceAtLeast(floor)
        high = low + minSpan
    }
    return ValueRange(low, high)
}
