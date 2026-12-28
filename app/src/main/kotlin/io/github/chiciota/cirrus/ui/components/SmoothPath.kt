package io.github.chiciota.cirrus.ui.components

import androidx.compose.ui.graphics.Path
import io.github.chiciota.cirrus.domain.ChartMath

/** Index ranges of consecutive known values. Lines are never drawn across missing data. */
fun knownRuns(values: List<Double?>): List<IntRange> = buildList {
    var start = -1
    values.forEachIndexed { index, value ->
        if (value != null && start < 0) start = index
        if (value == null && start >= 0) {
            add(start until index)
            start = -1
        }
    }
    if (start >= 0) add(start..values.lastIndex)
}

/** One smooth path per run of known values, passing exactly through every point. */
fun smoothPaths(
    values: List<Double?>,
    x: (Int) -> Float,
    y: (Double) -> Float,
): List<Path> = knownRuns(values).map { run ->
    val known = run.map { requireNotNull(values[it]) }
    val tangents = ChartMath.monotoneTangents(known)
    Path().apply {
        moveTo(x(run.first), y(known.first()))
        for (index in 0 until known.lastIndex) {
            val startX = x(run.first + index)
            val endX = x(run.first + index + 1)
            val third = (endX - startX) / 3f
            cubicTo(
                startX + third, y(known[index] + tangents[index] / 3.0),
                endX - third, y(known[index + 1] - tangents[index + 1] / 3.0),
                endX, y(known[index + 1]),
            )
        }
    }
}
