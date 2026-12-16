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

import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    kotlin("multiplatform")
    alias(libs.plugins.ktlint.plugin)
    alias(libs.plugins.mokkery)
}

kotlin {
    jvm().withJava()
    jvmToolchain(17)

    val xcf = XCFramework("LoopCore")
    iosArm64 {
        binaries.framework {
            baseName = "LoopCore"
            isStatic = true
            xcf.add(this)
        }
        compilations.getByName("main") {
            cinterops.create("sqlite3") {
                definitionFile.set(file("src/nativeInterop/cinterop/sqlite3.def"))
            }
        }
    }
    iosSimulatorArm64 {
        binaries.framework {
            baseName = "LoopCore"
            isStatic = true
            xcf.add(this)
        }
        compilations.getByName("main") {
            cinterops.create("sqlite3") {
                definitionFile.set(file("src/nativeInterop/cinterop/sqlite3.def"))
            }
        }
    }

    js(IR) {
        browser {
            testTask {
                useKarma {
                    useChromeHeadless()
                }
            }
        }
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(kotlin("stdlib-common"))
                implementation(libs.kotlinx.coroutines.core)
                compileOnly(libs.kotlin.inject.runtime)
            }
        }

        val commonTest by getting {
            dependencies {
                implementation(kotlin("test-common"))
                implementation(kotlin("test-annotations-common"))
                implementation(libs.kotlinx.coroutines.test)
            }
        }

        val jvmMain by getting {
            dependencies {
                implementation(kotlin("stdlib-jdk8"))
                implementation(libs.guava)
                implementation(libs.kotlinx.coroutines.core.jvm)
                implementation(libs.annotation)
                implementation(libs.jsr305)
                implementation(libs.opencsv)
                implementation(libs.commons.codec)
            }
        }

        val jvmTest by getting {
            dependencies {
                implementation(kotlin("test"))
                implementation(kotlin("test-junit"))
                implementation(libs.sqlite.jdbc)
                implementation(libs.hamcrest)
                implementation(libs.commons.io)
                implementation(libs.junit.jupiter)
            }
        }

        val jsMain by getting {
            dependencies {
                implementation(npm("sql.js", "1.11.0"))
                implementation(npm("sprintf-js", "1.1.3"))
                implementation(npm("jszip", "3.10.1"))
            }
        }

        val jsTest by getting {
            dependencies {
                implementation(kotlin("test-js"))
            }
        }
    }
}

// Entry.NO is a legal Kotlin name and an Objective-C macro. Xcode rejects the
// generated property. @ObjCName renames the export; this check fails the
// framework build if the header still declares that macro.
tasks.matching { it.name == "assembleLoopCoreReleaseXCFramework" }.configureEach {
    doLast {
        val root = layout.buildDirectory.dir("XCFrameworks").get().asFile
        val broken = Regex("""\bNO __attribute__\(\(swift_name\("NO"\)\)\)""")
        val fixed = "entryNo __attribute__((swift_name(\"entryNo\")))"
        val headers = root.walkTopDown().filter { it.isFile && it.name == "LoopCore.h" }.toList()
        if (headers.isEmpty()) {
            error("assembleLoopCoreReleaseXCFramework produced no LoopCore.h")
        }
        headers.forEach { header ->
            val updated = broken.replace(header.readText(), fixed)
            if (updated != header.readText()) {
                header.writeText(updated)
                logger.lifecycle("Renamed Objective-C export NO in $header")
            }
            val after = header.readText()
            if ("swift_name(\"NO\")" in after || Regex("""\bint32_t NO\b""").containsMatchIn(after)) {
                error("LoopCore.h still exports the Objective-C macro NO: $header")
            }
        }
    }
}

mokkery {
    defaultMockMode.set(dev.mokkery.MockMode.autofill)
    stubs.allowConcreteClassInstantiation.set(true)
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile> {
    compilerOptions {
        freeCompilerArgs.add("-jvm-default=enable")
    }
}

tasks.withType<ProcessResources> {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}

// T12 still owns canvas, image, and date-formatter actuals. These 18 tests
// (CanvasTest 1, LocalDateFormatterTest 5, BarChartTest 4, HistoryChartTest 8)
// stay out of iosSimulatorArm64Test until that work lands. Every other
// commonTest is expected to run.
val iosTestsDeferredToCanvas = listOf(
    "org.isoron.platform.gui.CanvasTest",
    "org.isoron.platform.time.LocalDateFormatterTest",
    "org.isoron.uhabits.core.ui.views.BarChartTest",
    "org.isoron.uhabits.core.ui.views.HistoryChartTest"
)

tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    if (name != "iosSimulatorArm64Test") return@configureEach
    // simctl spawn only forwards variables prefixed with SIMCTL_CHILD_.
    val assets = file("assets").absolutePath
    environment("UHABITS_ASSETS", assets)
    environment("SIMCTL_CHILD_UHABITS_ASSETS", assets)
    iosTestsDeferredToCanvas.forEach { className ->
        filter.excludeTestsMatching(className)
        filter.excludeTestsMatching("$className.*")
    }
}
