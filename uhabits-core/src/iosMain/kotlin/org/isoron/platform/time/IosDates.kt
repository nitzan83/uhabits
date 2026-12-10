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

package org.isoron.platform.time

import platform.Foundation.NSCalendar
import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.localTimeZone
import platform.Foundation.timeIntervalSince1970
import kotlin.math.floor

actual fun getFirstWeekdayNumberAccordingToLocale(): Int {
    // NSCalendar and java.util.Calendar both use 1 = Sunday .. 7 = Saturday.
    return NSCalendar.currentCalendar.firstWeekday.toInt()
}

actual fun computeToday(hourOffset: Int, minuteOffset: Int): LocalDate {
    val now = NSDate()
    val zoneOffset = NSTimeZone.localTimeZone.secondsFromGMTForDate(aDate = now).toDouble()
    val adjusted = now.timeIntervalSince1970 + zoneOffset -
        hourOffset * 3600.0 - minuteOffset * 60.0
    val daysSinceEpoch = floor(adjusted / 86400.0).toLong()
    // 2000-01-01 is 10957 days after 1970-01-01.
    return LocalDate((daysSinceEpoch - 10957L).toInt())
}
