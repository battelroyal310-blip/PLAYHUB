package com.example.playhub.data.repository

import com.example.playhub.domain.model.AppApprovalStatus
import com.example.playhub.domain.model.AppCategory
import com.example.playhub.domain.model.AppIconGlyph
import com.example.playhub.domain.model.AppReview
import com.example.playhub.domain.model.AppType
import com.example.playhub.domain.model.AppVersion
import com.example.playhub.domain.model.DownloadRecord
import com.example.playhub.domain.model.MarketplaceApp
import com.example.playhub.domain.model.MonetizationConfig
import com.example.playhub.domain.model.MonetizationTier
import com.example.playhub.domain.model.NotificationItem
import com.example.playhub.domain.model.SecurityReviewStatus
import com.example.playhub.domain.model.ServiceConfigState
import com.example.playhub.domain.model.ServiceStatus
import com.example.playhub.domain.repository.MarketplaceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Phase 1 local storefront repository providing approved catalog fixtures so the User Panel UI,
 * search, filtering, localization, and detail views can be exercised before Phase 2 Firestore
 * provisioning. Replace/augment with FirestoreMarketplaceRepository in Phase 2.
 */
class Phase1PreviewCatalogRepository : MarketplaceRepository {

    private val categories = listOf(
        AppCategory("productivity", "Productivity", "প্রোডাক্টিভিটি", "प्रोडक्टिविटी", AppType.APP),
        AppCategory("finance", "Finance", "ফাইন্যান্স", "वित्त", AppType.APP),
        AppCategory("tools", "Developer & Tools", "টুলস", "टूल्स", AppType.APP),
        AppCategory("education", "Education", "শিক্ষা", "शिक्षा", AppType.APP),
        AppCategory("health", "Health & Fitness", "স্বাস্থ্য ও ফিটনেস", "स्वास्थ्य", AppType.APP),
        AppCategory("puzzle", "Puzzle", "পাজল", "पहेली", AppType.GAME),
        AppCategory("action", "Action", "অ্যাকশন", "एक्शन", AppType.GAME),
        AppCategory("strategy", "Strategy", "স্ট্র্যাটেজি", "रणनीति", AppType.GAME),
        AppCategory("racing", "Racing", "রেসিং", "रेसिंग", AppType.GAME)
    )

    private val apps = listOf(
        MarketplaceApp(
            id = "app_taskflow",
            packageName = "io.verdant.taskflow",
            name = "TaskFlow Notes",
            developerId = "dev_verdant",
            developerName = "Verdant Labs",
            categoryId = "productivity",
            categoryLabel = "Productivity",
            appType = AppType.APP,
            shortDescription = "Clean distraction-free planner with markdown checklists and daily focus blocks.",
            fullDescription = "TaskFlow Notes keeps your daily schedule, project checklists, and meeting notes organized in a calm workspace. Built for fast Android gesture navigation with instant offline search and scheduled focus timers.",
            whatsNew = "• Faster cold start (35% quicker launch)\n• Added weekly focus streak cards\n• Fixed tablet split-pane keyboard inset",
            ratingAverage = 4.8f,
            ratingCount = 12480,
            downloadCountLabel = "500K+",
            downloadCountNumeric = 540_000L,
            currentVersionName = "3.4.2",
            currentVersionCode = 30402,
            installedVersionCode = 30300,
            fileSizeLabel = "14.2 MB",
            androidCompatibility = "Android 8.0+",
            contentRating = "Everyone",
            isForYou = true,
            isRecommended = true,
            isEditorsChoice = true,
            isFeatured = true,
            chartRank = 1,
            publishedOrderScore = 20261201,
            accentColorHex = 0xFF16834C,
            iconGlyph = AppIconGlyph.TASK_FLOW,
            screenshotTitles = listOf("Daily Focus Board", "Markdown Notes", "Weekly Streak"),
            versions = listOf(
                AppVersion(
                    id = "v_tf_342",
                    appId = "app_taskflow",
                    versionName = "3.4.2",
                    versionCode = 30402,
                    releaseNotes = "Faster startup, weekly streak cards, tablet inset fix.",
                    minAndroidVersion = "Android 8.0 (API 26)",
                    fileSizeLabel = "14.2 MB",
                    fileSizeBytes = 14_889_779L,
                    sha256Checksum = "a94f82c1d0e4b671f23a90c8e7d45b1903a28c5e41f6d72b90c4e12f8a3b7d10",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Dec 2026"
                ),
                AppVersion(
                    id = "v_tf_330",
                    appId = "app_taskflow",
                    versionName = "3.3.0",
                    versionCode = 30300,
                    releaseNotes = "Introduced quick-capture widget and checklist reordering.",
                    minAndroidVersion = "Android 8.0 (API 26)",
                    fileSizeLabel = "13.9 MB",
                    fileSizeBytes = 14_575_206L,
                    sha256Checksum = "41b8e2f907a34d11c8a9e2b45d6f70891c23e4f5a6b7890d1e2f3a4b5c6d7e8f",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Oct 2026"
                )
            ),
            reviews = listOf(
                AppReview("r1", "app_taskflow", "Arjun M.", 5, "Cleanest task manager on Android. Zero clutter and super smooth.", "2 days ago", 42),
                AppReview("r2", "app_taskflow", "Nadia K.", 5, "Love the weekly focus summary and crisp typography.", "1 week ago", 19)
            )
        ),
        MarketplaceApp(
            id = "game_pixelquest",
            packageName = "com.oakridge.pixelquest",
            name = "Pixel Quest: Canopy",
            developerId = "dev_oakridge",
            developerName = "Oakridge Interactive",
            categoryId = "puzzle",
            categoryLabel = "Puzzle",
            appType = AppType.GAME,
            shortDescription = "Handcrafted isometric forest puzzle adventure with 120 tactile stages.",
            fullDescription = "Guide a woodland explorer across shifting botanical ruins. Rotate ancient stone bridges, redirect sunlight beams, and unlock secret forest shrines at your own pace with zero energy timers.",
            whatsNew = "• Added Chapter 6: Emerald Conservatory (20 levels)\n• 120Hz frame pacing optimization",
            ratingAverage = 4.9f,
            ratingCount = 28900,
            downloadCountLabel = "1M+",
            downloadCountNumeric = 1_250_000L,
            currentVersionName = "2.1.0",
            currentVersionCode = 20100,
            installedVersionCode = 20004,
            fileSizeLabel = "68.5 MB",
            androidCompatibility = "Android 9.0+",
            contentRating = "Everyone",
            isForYou = true,
            isTrending = true,
            isEditorsChoice = true,
            isFeatured = true,
            chartRank = 1,
            publishedOrderScore = 20261128,
            accentColorHex = 0xFF1F7A5C,
            iconGlyph = AppIconGlyph.PIXEL_QUEST,
            screenshotTitles = listOf("Canopy Ruins", "Sunbeam Puzzle", "Shrine Map"),
            versions = listOf(
                AppVersion(
                    id = "v_pq_210",
                    appId = "game_pixelquest",
                    versionName = "2.1.0",
                    versionCode = 20100,
                    releaseNotes = "Chapter 6 Emerald Conservatory + 120Hz support.",
                    minAndroidVersion = "Android 9.0 (API 28)",
                    fileSizeLabel = "68.5 MB",
                    fileSizeBytes = 71_827_456L,
                    sha256Checksum = "c4d9e8f1a2b3c4d5e6f708192a3b4c5d6e7f8091a2b3c4d5e6f7a8b9c0d1e2f3",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Nov 2026"
                )
            ),
            reviews = listOf(
                AppReview("r3", "game_pixelquest", "Rohan S.", 5, "Genuinely relaxing puzzle design and gorgeous emerald palette.", "3 days ago", 67)
            )
        ),
        MarketplaceApp(
            id = "app_finledger",
            packageName = "co.mintcraft.finledger",
            name = "FinLedger Budget",
            developerId = "dev_mintcraft",
            developerName = "MintCraft Studio",
            categoryId = "finance",
            categoryLabel = "Finance",
            appType = AppType.APP,
            shortDescription = "Private expense tracking, envelope budgets, and recurring bill reminders.",
            fullDescription = "Stay on top of monthly spending with clear category envelopes, multi-currency totals, and exportable CSV summaries. Designed for instant expense entry in under 3 seconds.",
            whatsNew = "• Added custom monthly cycle start dates\n• Improved recurring bill reminders",
            ratingAverage = 4.7f,
            ratingCount = 8150,
            downloadCountLabel = "250K+",
            downloadCountNumeric = 285_000L,
            currentVersionName = "1.9.4",
            currentVersionCode = 10904,
            installedVersionCode = 10904,
            fileSizeLabel = "11.8 MB",
            androidCompatibility = "Android 8.0+",
            contentRating = "Everyone",
            isForYou = true,
            isRecommended = true,
            isTrending = true,
            chartRank = 2,
            publishedOrderScore = 20261203,
            accentColorHex = 0xFF0E7490,
            iconGlyph = AppIconGlyph.FIN_LEDGER,
            screenshotTitles = listOf("Monthly Envelopes", "Cashflow Trends", "Bill Alerts"),
            versions = listOf(
                AppVersion(
                    id = "v_fl_194",
                    appId = "app_finledger",
                    versionName = "1.9.4",
                    versionCode = 10904,
                    releaseNotes = "Custom billing cycles and bill reminder polish.",
                    minAndroidVersion = "Android 8.0 (API 26)",
                    fileSizeLabel = "11.8 MB",
                    fileSizeBytes = 12_373_196L,
                    sha256Checksum = "7e1a2b3c4d5e6f708192a3b4c5d6e7f890123456789abcdef0123456789abcde",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Dec 2026"
                )
            ),
            reviews = listOf(
                AppReview("r4", "app_finledger", "Priya D.", 5, "Simple, transparent, and easy to reconcile every weekend.", "5 days ago", 23)
            )
        ),
        MarketplaceApp(
            id = "app_codepad",
            packageName = "dev.kestrel.codepad",
            name = "CodePad Studio",
            developerId = "dev_kestrel",
            developerName = "Kestrel DevTools",
            categoryId = "tools",
            categoryLabel = "Developer & Tools",
            appType = AppType.APP,
            shortDescription = "Fast syntax-highlighted JSON, Kotlin, and Markdown editor for mobile.",
            fullDescription = "Inspect API payloads, edit snippets, format JSON, and test regex expressions right from your phone or tablet. Supports hardware keyboard shortcuts and split-screen multitasking.",
            whatsNew = "• Added JSON diff viewer\n• New JetBrains & Inter typography support",
            ratingAverage = 4.6f,
            ratingCount = 4320,
            downloadCountLabel = "100K+",
            downloadCountNumeric = 148_000L,
            currentVersionName = "2.5.1",
            currentVersionCode = 20501,
            fileSizeLabel = "18.4 MB",
            androidCompatibility = "Android 8.1+",
            contentRating = "Everyone",
            isRecommended = true,
            isRecentlyAdded = true,
            chartRank = 4,
            publishedOrderScore = 20261205,
            accentColorHex = 0xFF334155,
            iconGlyph = AppIconGlyph.CODE_PAD,
            screenshotTitles = listOf("Kotlin Editor", "JSON Formatter", "Regex Tester"),
            versions = listOf(
                AppVersion(
                    id = "v_cp_251",
                    appId = "app_codepad",
                    versionName = "2.5.1",
                    versionCode = 20501,
                    releaseNotes = "JSON diff viewer and keyboard shortcut improvements.",
                    minAndroidVersion = "Android 8.1 (API 27)",
                    fileSizeLabel = "18.4 MB",
                    fileSizeBytes = 19_293_798L,
                    sha256Checksum = "9f8e7d6c5b4a3928172635445566778899aabbccddeeff001122334455667788",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Dec 2026"
                )
            ),
            reviews = listOf(
                AppReview("r5", "app_codepad", "Tanvir H.", 5, "Indispensable when reviewing JSON logs on the go.", "4 days ago", 14)
            )
        ),
        MarketplaceApp(
            id = "game_stardrift",
            packageName = "com.novaarcade.stardrift",
            name = "StarDrift Racers",
            developerId = "dev_novaarcade",
            developerName = "Nova Arcade",
            categoryId = "racing",
            categoryLabel = "Racing",
            appType = AppType.GAME,
            shortDescription = "Zero-gravity orbital track racing with precision drift physics.",
            fullDescription = "Master tight magnetic hairpins across 18 orbital circuits. Tune thruster balance, race ghost time-trials, and compete in weekly leaderboard cups.",
            whatsNew = "• Added Solaris Ring circuit\n• Tuned tilt & touch steering sensitivity",
            ratingAverage = 4.6f,
            ratingCount = 19200,
            downloadCountLabel = "500K+",
            downloadCountNumeric = 670_000L,
            currentVersionName = "1.6.0",
            currentVersionCode = 10600,
            fileSizeLabel = "94.0 MB",
            androidCompatibility = "Android 10.0+",
            contentRating = "Everyone 10+",
            isTrending = true,
            isFeatured = true,
            chartRank = 2,
            publishedOrderScore = 20261125,
            accentColorHex = 0xFFD97706,
            iconGlyph = AppIconGlyph.STAR_DRIFT,
            screenshotTitles = listOf("Solaris Ring", "Garage Tuning", "Time Trial"),
            versions = listOf(
                AppVersion(
                    id = "v_sd_160",
                    appId = "game_stardrift",
                    versionName = "1.6.0",
                    versionCode = 10600,
                    releaseNotes = "Solaris Ring track + steering calibration.",
                    minAndroidVersion = "Android 10.0 (API 29)",
                    fileSizeLabel = "94.0 MB",
                    fileSizeBytes = 98_566_144L,
                    sha256Checksum = "11223344556677889900aabbccddeeff00112233445566778899aabbccddeeff",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Nov 2026"
                )
            ),
            reviews = listOf(
                AppReview("r6", "game_stardrift", "Kabir R.", 4, "Drifting feels super responsive on 90Hz displays.", "6 days ago", 31)
            )
        ),
        MarketplaceApp(
            id = "app_lingualoop",
            packageName = "org.polyglot.lingualoop",
            name = "LinguaLoop",
            developerId = "dev_polyglot",
            developerName = "Polyglot Learning",
            categoryId = "education",
            categoryLabel = "Education",
            appType = AppType.APP,
            shortDescription = "Bite-sized vocabulary flashcards in English, Bengali, and Hindi.",
            fullDescription = "Build lasting reading and listening fluency with spaced repetition decks, native audio phrases, and 5-minute daily conversational drills.",
            whatsNew = "• Expanded Bengali & Hindi travel phrasebooks\n• Improved pronunciation playback clarity",
            ratingAverage = 4.8f,
            ratingCount = 9640,
            downloadCountLabel = "250K+",
            downloadCountNumeric = 320_000L,
            currentVersionName = "4.0.1",
            currentVersionCode = 40001,
            fileSizeLabel = "22.6 MB",
            androidCompatibility = "Android 8.0+",
            contentRating = "Everyone",
            isForYou = true,
            isEditorsChoice = true,
            isRecentlyAdded = true,
            chartRank = 3,
            publishedOrderScore = 20261206,
            accentColorHex = 0xFF059669,
            iconGlyph = AppIconGlyph.LINGUA_LOOP,
            screenshotTitles = listOf("Daily Deck", "Phrase Audio", "Fluency Graph"),
            versions = listOf(
                AppVersion(
                    id = "v_ll_401",
                    appId = "app_lingualoop",
                    versionName = "4.0.1",
                    versionCode = 40001,
                    releaseNotes = "New Bengali and Hindi phrasebooks.",
                    minAndroidVersion = "Android 8.0 (API 26)",
                    fileSizeLabel = "22.6 MB",
                    fileSizeBytes = 23_697_817L,
                    sha256Checksum = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Dec 2026"
                )
            ),
            reviews = listOf(
                AppReview("r7", "app_lingualoop", "Ananya B.", 5, "The spaced repetition schedule actually sticks!", "3 days ago", 27)
            )
        ),
        MarketplaceApp(
            id = "game_blockcraft",
            packageName = "com.oakridge.citadelcraft",
            name = "Citadel Tactician",
            developerId = "dev_oakridge",
            developerName = "Oakridge Interactive",
            categoryId = "strategy",
            categoryLabel = "Strategy",
            appType = AppType.GAME,
            shortDescription = "Turn-based hex kingdom tactics with offline skirmish campaigns.",
            fullDescription = "Command scouts, builders, and defensive towers across procedurally generated hex valleys. Every match takes 10 minutes and works smoothly offline.",
            whatsNew = "• Added Winter Fjord skirmish biome\n• Balanced siege tower cost",
            ratingAverage = 4.7f,
            ratingCount = 11200,
            downloadCountLabel = "250K+",
            downloadCountNumeric = 410_000L,
            currentVersionName = "1.4.3",
            currentVersionCode = 10403,
            fileSizeLabel = "52.1 MB",
            androidCompatibility = "Android 9.0+",
            contentRating = "Everyone 10+",
            isRecommended = true,
            isRecentlyAdded = true,
            chartRank = 3,
            publishedOrderScore = 20261202,
            accentColorHex = 0xFF2563EB,
            iconGlyph = AppIconGlyph.BLOCK_CRAFT,
            screenshotTitles = listOf("Hex Valley", "Defense Grid", "Campaign Map"),
            versions = listOf(
                AppVersion(
                    id = "v_ct_143",
                    appId = "game_blockcraft",
                    versionName = "1.4.3",
                    versionCode = 10403,
                    releaseNotes = "Winter Fjord biome and balance patch.",
                    minAndroidVersion = "Android 9.0 (API 28)",
                    fileSizeLabel = "52.1 MB",
                    fileSizeBytes = 54_630_809L,
                    sha256Checksum = "556677889900aabbccddeeff11223344556677889900aabbccddeeff11223344",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Dec 2026"
                )
            ),
            reviews = listOf(
                AppReview("r8", "game_blockcraft", "Dev P.", 5, "Smart AI opponents without pay-to-win mechanics.", "1 week ago", 18)
            ),
            monetization = MonetizationConfig(MonetizationTier.PAID, "$2.99", paymentGatewayEnabled = false)
        ),
        MarketplaceApp(
            id = "app_healthpulse",
            packageName = "care.vitalis.healthpulse",
            name = "Vitalis Breath & Pace",
            developerId = "dev_vitalis",
            developerName = "Vitalis Wellness",
            categoryId = "health",
            categoryLabel = "Health & Fitness",
            appType = AppType.APP,
            shortDescription = "Guided breathing intervals, hydration reminders, and posture timers.",
            fullDescription = "Take mindful breaks during long workdays with rhythmic breathing visuals, gentle stretch timers, and daily hydration goals.",
            whatsNew = "• Added 4-7-8 evening wind-down timer\n• Reduced battery wakeups",
            ratingAverage = 4.5f,
            ratingCount = 6400,
            downloadCountLabel = "100K+",
            downloadCountNumeric = 195_000L,
            currentVersionName = "2.0.2",
            currentVersionCode = 20002,
            fileSizeLabel = "16.0 MB",
            androidCompatibility = "Android 8.0+",
            contentRating = "Everyone",
            isTrending = true,
            isRecentlyAdded = true,
            chartRank = 5,
            publishedOrderScore = 20261204,
            accentColorHex = 0xFF10B981,
            iconGlyph = AppIconGlyph.HEALTH_PULSE,
            screenshotTitles = listOf("Breathing Guide", "Hydration Log", "Stretch Break"),
            versions = listOf(
                AppVersion(
                    id = "v_vp_202",
                    appId = "app_healthpulse",
                    versionName = "2.0.2",
                    versionCode = 20002,
                    releaseNotes = "Evening wind-down preset and battery polish.",
                    minAndroidVersion = "Android 8.0 (API 26)",
                    fileSizeLabel = "16.0 MB",
                    fileSizeBytes = 16_777_216L,
                    sha256Checksum = "2233445566778899aabbccddeeff00112233445566778899aabbccddeeff0011",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Dec 2026"
                )
            ),
            reviews = emptyList()
        ),
        MarketplaceApp(
            id = "game_rhythmdash",
            packageName = "com.novaarcade.rhythmdash",
            name = "Rhythm Pulse Dash",
            developerId = "dev_novaarcade",
            developerName = "Nova Arcade",
            categoryId = "action",
            categoryLabel = "Action",
            appType = AppType.GAME,
            shortDescription = "Fast synth-beat arcade runner tuned for single-thumb mobile play.",
            fullDescription = "Tap and swipe in sync with original electronic tracks across 30 escalating neon stages. Includes practice speed modifiers and low-latency audio calibration.",
            whatsNew = "• Added 4 new synthwave tracks\n• Audio offset calibration wizard",
            ratingAverage = 4.7f,
            ratingCount = 15300,
            downloadCountLabel = "500K+",
            downloadCountNumeric = 590_000L,
            currentVersionName = "1.8.0",
            currentVersionCode = 10800,
            fileSizeLabel = "74.3 MB",
            androidCompatibility = "Android 9.0+",
            contentRating = "Everyone",
            isForYou = true,
            isTrending = true,
            chartRank = 4,
            publishedOrderScore = 20261130,
            accentColorHex = 0xFF7C3AED,
            iconGlyph = AppIconGlyph.RHYTHM_DASH,
            screenshotTitles = listOf("Neon Lane", "Audio Sync", "Boss Track"),
            versions = listOf(
                AppVersion(
                    id = "v_rd_180",
                    appId = "game_rhythmdash",
                    versionName = "1.8.0",
                    versionCode = 10800,
                    releaseNotes = "4 new tracks and audio latency calibration.",
                    minAndroidVersion = "Android 9.0 (API 28)",
                    fileSizeLabel = "74.3 MB",
                    fileSizeBytes = 77_909_196L,
                    sha256Checksum = "8899aabbccddeeff00112233445566778899aabbccddeeff0011223344556677",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Nov 2026"
                )
            ),
            reviews = listOf(
                AppReview("r9", "game_rhythmdash", "Samir A.", 5, "Audio calibration makes every tap spot on.", "4 days ago", 21)
            )
        ),
        MarketplaceApp(
            id = "app_scanvault",
            packageName = "io.verdant.scanvault",
            name = "ScanVault PDF",
            developerId = "dev_verdant",
            developerName = "Verdant Labs",
            categoryId = "productivity",
            categoryLabel = "Productivity",
            appType = AppType.APP,
            shortDescription = "Crisp document scanning, auto-crop, and compact PDF bundling.",
            fullDescription = "Turn receipts, whiteboard notes, and multi-page forms into clean searchable PDFs right on your device. Uses zero-permission Photo Picker for gallery imports.",
            whatsNew = "• Enhanced shadow removal filter\n• Added quick batch PDF export",
            ratingAverage = 4.6f,
            ratingCount = 7890,
            downloadCountLabel = "250K+",
            downloadCountNumeric = 310_000L,
            currentVersionName = "2.2.0",
            currentVersionCode = 20200,
            fileSizeLabel = "19.5 MB",
            androidCompatibility = "Android 8.0+",
            contentRating = "Everyone",
            isRecommended = true,
            isEditorsChoice = true,
            chartRank = 5,
            publishedOrderScore = 20261129,
            accentColorHex = 0xFF0F766E,
            iconGlyph = AppIconGlyph.SCAN_VAULT,
            screenshotTitles = listOf("Auto Edge Crop", "Shadow Filter", "PDF Bundle"),
            versions = listOf(
                AppVersion(
                    id = "v_sv_220",
                    appId = "app_scanvault",
                    versionName = "2.2.0",
                    versionCode = 20200,
                    releaseNotes = "Shadow removal filter & batch PDF export.",
                    minAndroidVersion = "Android 8.0 (API 26)",
                    fileSizeLabel = "19.5 MB",
                    fileSizeBytes = 20_447_232L,
                    sha256Checksum = "33445566778899aabbccddeeff00112233445566778899aabbccddeeff001122",
                    securityStatus = SecurityReviewStatus.PASSED,
                    isApprovedAndPublished = true,
                    releasedAtLabel = "Nov 2026"
                )
            ),
            reviews = listOf(
                AppReview("r10", "app_scanvault", "Meera N.", 5, "No watermarks and crisp contrast on receipts.", "5 days ago", 16)
            )
        )
    ).filter { it.isPublished && it.approvalStatus == AppApprovalStatus.APPROVED }

    private val downloadHistory = listOf(
        DownloadRecord(
            id = "dl_1",
            appId = "app_taskflow",
            appName = "TaskFlow Notes",
            versionName = "3.3.0",
            versionCode = 30300,
            downloadedAtLabel = "Nov 2026",
            installedVersionCode = 30300
        ),
        DownloadRecord(
            id = "dl_2",
            appId = "game_pixelquest",
            appName = "Pixel Quest: Canopy",
            versionName = "2.0.4",
            versionCode = 20004,
            downloadedAtLabel = "Nov 2026",
            installedVersionCode = 20004
        ),
        DownloadRecord(
            id = "dl_3",
            appId = "app_finledger",
            appName = "FinLedger Budget",
            versionName = "1.9.4",
            versionCode = 10904,
            downloadedAtLabel = "Dec 2026",
            installedVersionCode = 10904
        )
    )

    private val notifications = listOf(
        NotificationItem(
            id = "notif_1",
            titleEn = "Update available: TaskFlow Notes 3.4.2",
            titleBn = "আপডেট উপলব্ধ: TaskFlow Notes 3.4.2",
            titleHi = "अपडेट उपलब्ध: TaskFlow Notes 3.4.2",
            bodyEn = "Faster startup & weekly focus streak cards are ready for review.",
            bodyBn = "দ্রুত স্টার্টআপ এবং সাপ্তাহিক ফোকাস স্ট্রিক কার্ড প্রস্তুত।",
            bodyHi = "तेज़ स्टार्टअप और साप्ताहिक फ़ोकस स्ट्रीक कार्ड तैयार हैं।",
            appId = "app_taskflow",
            timeLabel = "2h ago",
            isUnread = true
        ),
        NotificationItem(
            id = "notif_2",
            titleEn = "Update available: Pixel Quest 2.1.0",
            titleBn = "আপডেট উপলব্ধ: Pixel Quest 2.1.0",
            titleHi = "अपडेट उपलब्ध: Pixel Quest 2.1.0",
            bodyEn = "Chapter 6: Emerald Conservatory (20 new stages) approved.",
            bodyBn = "অধ্যায় ৬: এমেরাল্ড কনজারভেটরি অনুমোদিত হয়েছে।",
            bodyHi = "अध्याय 6: एमरल्ड कंजर्वेटरी स्वीकृत हो गया है।",
            appId = "game_pixelquest",
            timeLabel = "1d ago",
            isUnread = true
        )
    )

    private val serviceStatuses = listOf(
        ServiceStatus("Firebase Authentication (Google Sign-In)", "Phase 2", ServiceConfigState.NOT_CONFIGURED),
        ServiceStatus("Cloud Firestore Database", "Phase 2", ServiceConfigState.NOT_CONFIGURED),
        ServiceStatus("Firebase Realtime Database (Presence & Alerts)", "Phase 2", ServiceConfigState.NOT_CONFIGURED),
        ServiceStatus("Secure APK Storage & Checksum Endpoints", "Phase 4 & 6", ServiceConfigState.NOT_CONFIGURED),
        ServiceStatus("ImageKit.io Media CDN", "Phase 7", ServiceConfigState.NOT_CONFIGURED)
    )

    override fun observePublishedApps(): Flow<List<MarketplaceApp>> = flowOf(apps)
    override fun observeCategories(): Flow<List<AppCategory>> = flowOf(categories)
    override fun observeDownloadHistory(): Flow<List<DownloadRecord>> = flowOf(downloadHistory)
    override fun observeNotifications(): Flow<List<NotificationItem>> = flowOf(notifications)
    override fun observeServiceStatuses(): Flow<List<ServiceStatus>> = flowOf(serviceStatuses)
}
