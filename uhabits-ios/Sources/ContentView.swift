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

import LoopCore
import SwiftUI

struct ContentView: SwiftUI.View {
    private let status: String = {
        let count = MemoryModelFactory().buildHabitList().size()
        return "Loop core OK — \(count) habits"
    }()

    @State private var taps = 0
    @State private var showDiagnostics = false

    private var versionLabel: String {
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
        let sha = Bundle.main.object(forInfoDictionaryKey: "LoopBuildSHA") as? String ?? ""
        return "Version \(version) (\(sha))"
    }

    var body: some SwiftUI.View {
        VStack(spacing: 16) {
            Text(status)
                .accessibilityIdentifier("shell-status")
            Button(versionLabel) {
                taps += 1
                if taps >= 7 {
                    showDiagnostics = true
                }
            }
            .accessibilityIdentifier("version-button")
        }
        .padding()
        .sheet(isPresented: $showDiagnostics) {
            DiagnosticsView()
        }
    }
}
