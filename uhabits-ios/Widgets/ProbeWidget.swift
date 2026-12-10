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

import SwiftUI
import WidgetKit

/// One static widget. No Kotlin. Reads the file the app wrote into the group.
struct ProbeEntry: TimelineEntry {
    let date: Date
    let value: String
}

struct ProbeProvider: TimelineProvider {
    func placeholder(in context: Context) -> ProbeEntry {
        ProbeEntry(date: Date(), value: "…")
    }

    func getSnapshot(in context: Context, completion: @escaping (ProbeEntry) -> Void) {
        completion(ProbeEntry(date: Date(), value: readProbe()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<ProbeEntry>) -> Void) {
        let entry = ProbeEntry(date: Date(), value: readProbe())
        let next = Date().addingTimeInterval(15 * 60)
        completion(Timeline(entries: [entry], policy: .after(next)))
    }

    private func readProbe() -> String {
        guard let file = AppGroup.probeFileURL() else { return "none" }
        return (try? String(contentsOf: file, encoding: .utf8)) ?? "empty"
    }
}

struct ProbeWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "LoopProbe", provider: ProbeProvider()) { entry in
            Text(entry.value)
                .containerBackground(.fill.tertiary, for: .widget)
        }
        .configurationDisplayName("Loop probe")
        .description("Shows the value the app wrote.")
        .supportedFamilies([.systemSmall])
    }
}

@main
struct LoopWidgetsBundle: WidgetBundle {
    var body: some Widget {
        ProbeWidget()
    }
}
