import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.4.10"
    kotlin("plugin.compose") version "2.4.10"
    kotlin("plugin.serialization") version "2.4.10"
    id("org.jetbrains.compose") version "1.12.1"
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    // Draws the pairing QR code the phone scans (encoding only; ZXing is also what reads it back in the tests).
    implementation("com.google.zxing:core:3.5.3")
    testImplementation(kotlin("test"))
}

compose.desktop {
    application {
        mainClass = "com.example.a2desktop.MainKt"
        jvmArgs += listOf("-Dfile.encoding=UTF-8")
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "Mimi"
            packageVersion = "1.0.0"
            description = "Desktop companion to the Mimi phone app"
            // Ship the complete Java runtime rather than a trimmed one. A trimmed runtime is the
            // classic reason a packaged Compose app starts fine from Gradle and then dies at launch
            // with a missing-class error (the phone link needs java.net.http, Compose needs several
            // desktop modules). The few extra MB are worth never hitting that.
            includeAllModules = true
            windows {
                iconFile.set(project.file("packaging/a2-desktop.ico"))
                menuGroup = "Mimi"
                perUserInstall = true
            }
        }
    }
}

tasks.test {
    // Tests cause failures on purpose; keep their log entries out of the real %APPDATA% crash.log.
    systemProperty("a2desktop.logDir", layout.buildDirectory.dir("test-logs").get().asFile.absolutePath)
    // The moving starry background is off in the tests: they compare pictures, which must not change from one frame to the next.
    systemProperty("a2desktop.stars", "off")
    // Today's cell in the month grid pulses (grows, shakes) every ten to fifteen seconds in the app; it stands still in the tests, whose pictures must not move (the test of the pulse itself sets it to "fast").
    systemProperty("a2desktop.pulse", "off")
    // The selected day rises with a light round it (SelectedDay.kt); the tests' pictures must hold still, so it is off here — the test of the effect itself sets it to `on`.
    systemProperty("a2desktop.select", "off")
    // The Skin care and Supplements cards start MINIMISED in the app; the older tests are about the full lists, so they start opened up (the tests of the minimised cards set this back to "minimised" while they run).
    systemProperty("a2desktop.cards", "expanded")
    // The 👾 chip on the Habits card counts down to the real clock, so its label changes every minute; in the tests the clock a page starts with never moves
    // (tests that want a moving clock pass their own).
    systemProperty("a2desktop.clock", "frozen")
    // The 👾 flies from its chip to the day the countdown goes to (DayOffFlight.kt); the tests' pictures must hold still, so nobody flies here — the test of the flight itself sets it to `on`.
    systemProperty("a2desktop.flight", "off")
    // Over a thousand tests draw pictures (native Skia memory). With Gradle's default 512 MB heap the JVM keeps its heap in the first 4 GB of address
    // space and leaves its own compiler no room to grow there: the test run died with "native memory allocation failed" (hs_err_pid*.log) after ~480 tests.
    // Putting the heap above 4 GB (the JVM's own advice) and giving it a little more fixes that.
    maxHeapSize = "1g"
    jvmArgs("-XX:HeapBaseMinAddress=4g")
    // The tests' pictures are native (Skia) memory that is only freed when the small Java objects pointing at it are garbage-collected. A big young
    // generation (the default here is ~600 MB) lets thousands of pictures pile up between collections — a run reached 21 GB in use / 64 GB committed
    // and the JVM died ("native memory allocation failed", hs_err_pid*.log). A small one collects often enough to keep that in check.
    jvmArgs("-Xmn96m")
}

// Pairs this PC with the phone from the command line — same code as the Phone page's button:
//   gradlew pair -Pa2.address="192.168.0.16:47321" -Pa2.key="ABCD-EFGH-JKLM-NPQR-STUV"
tasks.register<JavaExec>("pair") {
    group = "application"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "com.example.a2desktop.tools.PairCliKt"
    doFirst { args(providers.gradleProperty("a2.address").orElse("").get(), providers.gradleProperty("a2.key").orElse("").get()) }
}

// Draws the app icon (window icon + Windows .ico) from the phone app's icon picture in packaging/phone-icon — see IconRenderer.kt.
tasks.register<JavaExec>("renderIcon") {
    group = "build setup"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "com.example.a2desktop.IconRendererKt"
    args(projectDir.absolutePath)
}

// Renders every page to a PNG (no window needed) — used to check the layout without a screen.
tasks.register<JavaExec>("renderPreviews") {
    group = "verification"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "com.example.a2desktop.PreviewRendererKt"
    args(layout.buildDirectory.dir("previews").get().asFile.absolutePath)
}

// Interop test: when the phone project sits next to this one on the PC, its REAL link server, crypto
// and protocol files are compiled into the tests, and the desktop client is run against them. That
// is what catches the two copies of the protocol drifting apart. Skipped if the phone project isn't
// found (the build still works without it).
val phoneMain = rootDir.resolve("../../AndroidStudioProjects/a2/app/src/main/java/com/example/a2")
val phoneLinkSources = phoneMain.resolve("link")
val phoneDreamSources = phoneMain.resolve("ui/dreams")
if (phoneLinkSources.isDirectory) {
    val copyPhoneLink = tasks.register<Sync>("copyPhoneLinkSources") {
        from(phoneLinkSources) {
            include("DesktopLinkServer.kt", "LinkCrypto.kt", "LinkProtocol.kt", "QrPairing.kt", "LinkHello.kt", "LinkAnnouncer.kt")
            into("com/example/a2/link")
        }
        // The skin-care and supplements planners and record, shared with the desktop's own copies (the interop test compares them).
        from(phoneMain.resolve("care")) {
            include("SkinCare.kt", "Supplements.kt", "WorkSchedule.kt", "CareState.kt", "CareDay.kt", "SkinNote.kt", "AddedSupplements.kt")
            into("com/example/a2/care")
        }
        // Shared with the desktop's own copy; the interop test fails if the two ever differ.
        from(phoneDreamSources) {
            include("DreamClipboardLogic.kt")
            into("com/example/a2/ui/dreams")
        }
        // The phone Calendar's "a touch anywhere outside the open panel closes it" handling: pure Compose UI (no Android classes), compiled here
        // so OutsideTouchDismissTest can drive the phone's real code with real pointer events.
        from(phoneMain.resolve("ui/calendar")) {
            include("OutsideTouch.kt", "DayOffCountdownContent.kt", "DayOffCalendar.kt", "NeonWheelPicker.kt", "MonthScroll.kt", "PhoneLinkButton.kt", "DayCellBody.kt", "SectionsContent.kt", "DayOffChip.kt", "DayOffFlight.kt", "OverviewNumbers.kt", "YearNeon.kt")
            into("com/example/a2/ui/calendar")
        }
        // The phone's Ask Mimi page (the microphone, the answer, the box to type in): plain Compose + Material3, compiled here so AskMimiContentTest can draw it
        // at phone size and press its buttons.
        from(phoneMain.resolve("ui/voice")) {
            include("AskMimiContent.kt")
            into("com/example/a2/ui/voice")
        }
        // ...and the parser that turns a sentence into a command (plain Kotlin), so the test can check that every suggestion chip is understood.
        from(phoneMain.resolve("voice")) {
            include("VoiceCommand.kt")
            into("com/example/a2/voice")
        }
        // The Vitality card on the phone (0.33): its rules (plain Kotlin) and its drawing and pop-up windows (plain Compose + Material3), compiled here so the interop test can draw the real card at phone size, press it,
        // and check that the rules the two apps share are still the same files.
        from(phoneMain.resolve("vitality")) {
            include("Vitality.kt", "VitalityPoints.kt", "Bonus.kt", "Chores.kt", "LowSpots.kt", "BonusThing.kt", "VitalityInsights.kt", "VitalityLevel.kt", "Consistency.kt", "VitalityScore.kt", "PosePack.kt", "Escalation.kt", "VitalityProjection.kt")
            into("com/example/a2/vitality")
        }
        from(phoneMain.resolve("ui/vitality")) {
            include("*.kt")
            into("com/example/a2/ui/vitality")
        }
        // The slow starry-snow background: the phone and the desktop carry the same file (only the package line differs); StarfieldParityTest checks it.
        from(phoneMain.resolve("ui/theme")) {
            include("StarfieldBackground.kt", "NeonTick.kt", "WhiteGlow.kt", "RetroPhone.kt", "HabitNeon.kt", "SelectedDay.kt")
            into("com/example/a2/ui/theme")
        }
        into(layout.buildDirectory.dir("phone-link"))
    }
    kotlin.sourceSets.named("test") {
        kotlin.srcDir(layout.buildDirectory.dir("phone-link"))
        kotlin.srcDir("src/interopTest/kotlin")
    }
    tasks.named("compileTestKotlin") { dependsOn(copyPhoneLink) }
}
