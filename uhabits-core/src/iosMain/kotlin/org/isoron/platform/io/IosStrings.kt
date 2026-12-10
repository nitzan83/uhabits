/*
 * Copyright (C) 2016-2025 Álinson Santos Xavier <git@axavier.org>
 *
 * This file is part of Loop Habit Tracker.
 *
 * Loop Habit Tracker is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by the
 * Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * Loop Habit Tracker is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 *
 * You should have received a copy of the GNU General Public License along
 * with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package org.isoron.platform.io

import kotlin.math.abs
import kotlin.math.round

/**
 * `NSString.stringWithFormat` is variadic and Kotlin/Native does not import it.
 * These actuals implement the same printf conversions Loop calls (`%s`, `%d`,
 * `%f`, with width, precision, zero-padding, and left alignment).
 */
private val spec = Regex("""%(-)?(0)?(\d+)?(?:\.(\d+))?([sdf])""")

actual fun format(format: String, arg: String): String = render(format, Arg.Str(arg))

actual fun format(format: String, arg: Int): String = render(format, Arg.IntNum(arg))

actual fun format(format: String, arg: Double): String = render(format, Arg.Dbl(arg))

private sealed class Arg {
    class Str(val value: String) : Arg()
    class IntNum(val value: Int) : Arg()
    class Dbl(val value: Double) : Arg()
}

private fun render(format: String, arg: Arg): String {
    val match = spec.find(format) ?: return format
    val left = match.groupValues[1] == "-"
    val zero = match.groupValues[2] == "0" && !left
    val width = match.groupValues[3].toIntOrNull() ?: 0
    val precision = match.groupValues[4].toIntOrNull()
    val body = when (match.groupValues[5]) {
        "s" -> (arg as Arg.Str).value
        "d" -> (arg as Arg.IntNum).value.toString()
        "f" -> formatFixed((arg as Arg.Dbl).value, precision ?: 6)
        else -> error("unsupported conversion")
    }
    return format.replaceRange(match.range, pad(body, width, left, zero))
}

private fun formatFixed(value: Double, precision: Int): String {
    var scale = 1.0
    repeat(precision) { scale *= 10.0 }
    val digits = round(abs(value) * scale).toLong().toString().padStart(precision + 1, '0')
    val whole = digits.dropLast(precision).ifEmpty { "0" }
    val text = if (precision > 0) "$whole.${digits.takeLast(precision)}" else whole
    return if (value < 0.0) "-$text" else text
}

private fun pad(body: String, width: Int, left: Boolean, zero: Boolean): String {
    if (width <= body.length) return body
    val fill = " ".repeat(width - body.length)
    val zeros = "0".repeat(width - body.length)
    return when {
        left -> body + fill
        zero -> zeros + body
        else -> fill + body
    }
}
