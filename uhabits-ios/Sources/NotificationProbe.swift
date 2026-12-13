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
import UserNotifications

/// Registers the Check / Skip / Snooze category. Does not ask for permission.
final class NotificationProbe: NSObject, UNUserNotificationCenterDelegate {
    @MainActor
    static let shared = NotificationProbe()
    static let categoryId = "HABIT_PROBE"
    static let lastActionKey = "lastNotificationAction"

    func registerCategories() {
        let actions = [
            UNNotificationAction(identifier: "CHECK", title: "Check", options: []),
            UNNotificationAction(identifier: "SKIP", title: "Skip", options: []),
            UNNotificationAction(identifier: "SNOOZE", title: "Snooze", options: []),
        ]
        let category = UNNotificationCategory(
            identifier: Self.categoryId,
            actions: actions,
            intentIdentifiers: [],
            options: []
        )
        UNUserNotificationCenter.current().setNotificationCategories([category])
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        UserDefaults.standard.set(response.actionIdentifier, forKey: Self.lastActionKey)
        completionHandler()
    }

    static func scheduleProbe() {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound]) { granted, _ in
            guard granted else { return }
            let content = UNMutableNotificationContent()
            content.title = "Loop probe"
            content.body = "Tap Check, Skip, or Snooze. Leave Loop closed."
            content.categoryIdentifier = categoryId
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 5, repeats: false)
            let request = UNNotificationRequest(
                identifier: "habit-probe",
                content: content,
                trigger: trigger
            )
            center.add(request)
        }
    }
}
