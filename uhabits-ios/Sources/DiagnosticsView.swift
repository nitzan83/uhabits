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
import UserNotifications
import WidgetKit

struct DiagnosticsSnapshot: Sendable {
    var group: String
    var writable: String
    var widgetEcho: String
    var pending: String
    var expiry: String
    var sha: String
    var lastAction: String
}

enum Diagnostics {
    static func load() async -> DiagnosticsSnapshot {
        let pending = await pendingCount()
        let groupId = AppGroup.resolve()
        let path = groupId.flatMap { AppGroup.containerURL(for: $0)?.path } ?? "none"
        let (writable, echo) = writeProbe()
        return DiagnosticsSnapshot(
            group: path,
            writable: writable,
            widgetEcho: echo,
            pending: String(pending),
            expiry: profileExpiry(),
            sha: (Bundle.main.object(forInfoDictionaryKey: "LoopBuildSHA") as? String) ?? "unknown",
            lastAction: UserDefaults.standard.string(forKey: NotificationProbe.lastActionKey) ?? "none"
        )
    }

    private static func pendingCount() async -> Int {
        await withCheckedContinuation { continuation in
            UNUserNotificationCenter.current().getPendingNotificationRequests { requests in
                continuation.resume(returning: requests.count)
            }
        }
    }

    /// Writes a value the widget reads back from the same file.
    private static func writeProbe() -> (writable: String, echo: String) {
        guard let file = AppGroup.probeFileURL() else {
            return ("no", "none")
        }
        let value = "from-app"
        do {
            try value.write(to: file, atomically: true, encoding: .utf8)
            let echo = (try? String(contentsOf: file, encoding: .utf8)) ?? "unreadable"
            WidgetCenter.shared.reloadAllTimelines()
            return ("yes", echo)
        } catch {
            return ("no", "none")
        }
    }

    private static func profileExpiry() -> String {
        guard let url = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision"),
              let data = try? Data(contentsOf: url),
              let start = data.range(of: Data("<?xml".utf8)),
              let end = data.range(of: Data("</plist>".utf8)),
              let plist = try? PropertyListSerialization.propertyList(
                  from: data[start.lowerBound..<end.upperBound],
                  options: [],
                  format: nil
              ) as? [String: Any],
              let date = plist["ExpirationDate"] as? Date
        else {
            return "none"
        }
        return ISO8601DateFormatter().string(from: date)
    }
}

struct DiagnosticsView: View {
    @State private var snapshot = DiagnosticsSnapshot(
        group: "…",
        writable: "…",
        widgetEcho: "…",
        pending: "…",
        expiry: "…",
        sha: "…",
        lastAction: "…"
    )

    var body: some View {
        NavigationStack {
            List {
                row("Group", snapshot.group)
                row("Writable", snapshot.writable)
                row("Widget echo", snapshot.widgetEcho)
                row("Pending notifications", snapshot.pending)
                row("Profile expiry", snapshot.expiry)
                row("Build", snapshot.sha)
                row("Last notification action", snapshot.lastAction)
                Button("Schedule probe notification") {
                    NotificationProbe.scheduleProbe()
                }
            }
            .navigationTitle("Diagnostics")
            .task {
                snapshot = await Diagnostics.load()
            }
        }
    }

    private func row(_ title: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            Text(value).accessibilityIdentifier("diag-\(title)")
        }
    }
}
