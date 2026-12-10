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

import Foundation

/// Resolves the shared container from the bundle's ALTAppGroups entry.
/// The identifier is never hard-coded: SideStore copies it into the
/// application-groups entitlement, and the container URL is nil without that
/// entitlement.
enum AppGroup {
    static let probeFileName = "widget-probe.txt"

    static func resolve() -> String? {
        guard let id = listedIdentifier(), containerURL(for: id) != nil else {
            return nil
        }
        return id
    }

    static func listedIdentifier() -> String? {
        guard let groups = Bundle.main.object(forInfoDictionaryKey: "ALTAppGroups") as? [String] else {
            return nil
        }
        let id = groups.first?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return id.isEmpty ? nil : id
    }

    static func containerURL(for id: String) -> URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: id)
    }

    static func probeFileURL() -> URL? {
        guard let id = resolve(), let root = containerURL(for: id) else { return nil }
        return root.appendingPathComponent(probeFileName)
    }
}
