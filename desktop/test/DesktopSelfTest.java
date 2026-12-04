package com.example.desktop;

import com.example.desktop.DesktopI18n.Lang;
import com.example.desktop.DesktopModels.*;
import com.example.desktop.GlassComponents.*;
import com.example.desktop.LiquidGlassTheme.ThemeId;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Pure JDK 21 automated self-test suite for Family Travel Planner Desktop Edition.
 */
public final class DesktopSelfTest {

    private static final Pattern KANA = Pattern.compile("[ぁ-んァ-ヶ]");
    private static final Pattern UNICODE_EMOJI = Pattern.compile("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]");

    public static void main(String[] args) throws Exception {
        testJsonRoundTrip();
        testShareCodeEncodeDecodeAndAndroidCompat();
        testMultilingualSplitSettlement();
        testTimelineSortingConflictAndHealth();
        testAllNineLanguagesAndZeroKanaLeaks();
        testBookletHtmlEscapingAndSafety();
        testLanSnapshotAndGitHubReleaseParsers();
        testDiskAtomicSaveAndLoad();
        testModernSetupInstallerAndLocalization();
        testHeadlessLayoutAndPaintAllGlassWidgets();
        FamilyTravelDesktopApp.runHeadlessSmokeTest();
        ModernSetupApp.runSmokeTest();
        System.out.println("ALL_DESKTOP_SELF_TESTS_PASSED");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError("Assertion failed: " + msg);
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }

    private static void testJsonRoundTrip() {
        Map<String, Object> sample = new LinkedHashMap<>();
        sample.put("title", "伊豆\"温泉\" \n旅");
        sample.put("count", 42L);
        sample.put("ok", true);
        sample.put("list", List.of("a", "b", 3L));
        String encoded = MiniJson.stringify(sample, true);
        Map<String, Object> decoded = MiniJson.parseObject(encoded);
        assertEquals("伊豆\"温泉\" \n旅", MiniJson.str(decoded, "title", ""), "JSON Unicode/escape roundtrip");
        assertEquals(42L, MiniJson.longVal(decoded, "count", 0L), "JSON number roundtrip");
        assertTrue(MiniJson.boolVal(decoded, "ok", false), "JSON boolean roundtrip");
    }

    private static void testShareCodeEncodeDecodeAndAndroidCompat() {
        AppState state = TripEngine.createDefaultAppState(Lang.JA);
        TripBundle original = state.trips.get(0);
        String single = TripEngine.encodeToShareString(original);
        assertTrue(single.startsWith("SHIORI3:"), "Expected SHIORI3 prefix");
        List<TripBundle> singleDec = TripEngine.decodeAnyFromShareString(single);
        assertEquals(1, singleDec.size(), "Single bundle count");
        assertEquals(original.plan.title, singleDec.get(0).plan.title, "Single bundle title");
        assertEquals(original.budget.accommodationCost, singleDec.get(0).budget.accommodationCost, "Budget roundtrip");

        TripBundle second = original.deepCopy();
        second.plan.id = 2;
        second.plan.title = "Kyoto Autumn";
        String multi = TripEngine.encodeMultiToShareString(List.of(original, second));
        assertTrue(multi.startsWith("SHIORI_MULTI3:"), "Expected SHIORI_MULTI3 prefix");
        List<TripBundle> multiDec = TripEngine.decodeAnyFromShareString(multi);
        assertEquals(2, multiDec.size(), "Multi bundle count");
        assertEquals("Kyoto Autumn", multiDec.get(1).plan.title, "Multi bundle 2 title");
    }

    private static void testMultilingualSplitSettlement() {
        Member m1 = new Member(); m1.name = "Alice";
        Member m2 = new Member(); m2.name = "Bob";
        Member m3 = new Member(); m3.name = "Charlie";

        ExpenseRecord e1 = new ExpenseRecord(); e1.amount = 9000L; e1.paidByMember = "Alice"; e1.splitForMembers = "All";
        ExpenseRecord e2 = new ExpenseRecord(); e2.amount = 3000L; e2.paidByMember = "Bob"; e2.splitForMembers = "全員";
        ExpenseRecord e3 = new ExpenseRecord(); e3.amount = 3000L; e3.paidByMember = "Alice"; e3.splitForMembers = "Todos";

        SettlementSummary summary = TripEngine.calculateSettlement(List.of(e1, e2, e3), List.of(m1, m2, m3));
        assertEquals(15000L, summary.totalExpense, "Total expense");
        assertEquals(7000L, summary.memberBalanceMap.get("Alice"), "Alice net");
        assertEquals(-2000L, summary.memberBalanceMap.get("Bob"), "Bob net");
        assertEquals(-5000L, summary.memberBalanceMap.get("Charlie"), "Charlie net");
        long transferred = summary.payments.stream().mapToLong(p -> p.amount).sum();
        assertEquals(7000L, transferred, "Balanced payment sum");
    }

    private static void testTimelineSortingConflictAndHealth() {
        TripBundle b = new TripBundle();
        b.plan.title = "Test Trip";
        TimelineItem t1 = new TimelineItem(); t1.day = 1; t1.time = "14:00"; t1.activity = "B";
        TimelineItem t2 = new TimelineItem(); t2.day = 1; t2.time = "10:00"; t2.activity = "A";
        TimelineItem t3 = new TimelineItem(); t3.day = 1; t3.time = "10:05"; t3.activity = "Overlap";
        b.timeline.addAll(List.of(t1, t2, t3));

        assertTrue(!TripEngine.isTimelineSorted(b.timeline), "Should detect unsorted timeline");
        assertEquals(1, TripEngine.countTimelineConflicts(b.timeline), "Should detect 5-min gap conflict");

        HealthReport h = TripEngine.analyzeHealth(b, new DesktopI18n(Lang.EN));
        assertTrue(h.score < 90, "Unsorted + conflicting timeline should lower score");

        b.timeline = TripEngine.sortTimelineChronologically(b.timeline);
        assertEquals("A", b.timeline.get(0).activity, "Sorted first");
        assertEquals("B", b.timeline.get(2).activity, "Sorted last");
    }

    private static void testAllNineLanguagesAndZeroKanaLeaks() {
        List<Lang> langs = DesktopI18n.explicitLanguages();
        assertEquals(9, langs.size(), "Expected 9 explicit languages");
        Set<String> titles = new HashSet<>();
        for (Lang l : langs) {
            DesktopI18n i = new DesktopI18n(l);
            List<String> fields = List.of(
                    i.appTitle(), i.desktopEditionBadge(), i.tabDashboard(), i.tabTimeline(),
                    i.tabChecklist(), i.tabBudget(), i.tabMembers(), i.tabPrint(), i.tabSync(),
                    i.btnNewTrip(), i.btnPullAndroid(), i.btnPushAndroid(), i.readinessPulseTitle(),
                    i.alertTimelineOverlap(), i.readinessPerfect()
            );
            for (String s : fields) {
                assertTrue(s != null && !s.isBlank(), "Blank localization for " + l);
                if (l != Lang.JA) {
                    assertTrue(!KANA.matcher(s).find(), "Japanese kana leaked in " + l + ": " + s);
                }
            }
            titles.add(i.tabTimeline());
        }
        assertTrue(titles.size() >= 7, "Expected localized distinct timeline labels across languages");
    }

    private static void testBookletHtmlEscapingAndSafety() {
        TripBundle b = TripEngine.createDefaultAppState(Lang.EN).trips.get(0);
        b.plan.title = "Trip <script>alert(1)</script> & Co";
        String html = ShioriHtmlExporter.generateBookletHtml(b, List.of(), new DesktopI18n(Lang.EN), "#4F46E5", false);
        assertTrue(html.startsWith("<!DOCTYPE html>"), "DOCTYPE check");
        assertTrue(!html.contains("<script>"), "XSS script tag must be escaped");
        assertTrue(html.contains("&lt;script&gt;"), "Escaped entity expected");
        assertTrue(!UNICODE_EMOJI.matcher(html).find(), "Zero Unicode emojis in HTML");
    }

    private static void testLanSnapshotAndGitHubReleaseParsers() {
        String snapJson = """
                {
                  "ok": true,
                  "versionName": "6.1.0",
                  "versionCode": 9,
                  "activeTravelId": 7,
                  "members": [{"code":"m1","name":"Dad","role":"Parent","colorHex":"#4F46E5"}],
                  "plans": [{"id":7,"title":"Okinawa Trip","destinations":"Naha","days":"3D2N"}],
                  "active": {
                    "health": {"score": 94, "grade": "S", "summary": "Ready", "packingPercent": 100, "isOverBudget": false},
                    "expenses": [{"id":1,"title":"Flight","amount":50000,"paidByMember":"Dad","splitForMembers":"All"}]
                  }
                }
                """;
        DesktopSnapshot snap = LanSyncClient.parseDesktopSnapshot(snapJson);
        assertEquals("6.1.0", snap.versionName, "Snapshot version");
        assertEquals(7, snap.activeTravelId, "Snapshot active id");
        assertEquals("Okinawa Trip", snap.bundles.get(0).plan.title, "Snapshot plan title");
        assertEquals(94, snap.activeHealth.score, "Snapshot health score");
        assertEquals(50000L, snap.bundles.get(0).expenses.get(0).amount, "Snapshot expense enrichment");

        String releaseJson = """
                {
                  "tag_name": "v6.1.0",
                  "html_url": "https://github.com/chi20253032/travel-planner/releases/tag/v6.1.0",
                  "assets": [
                    {"name":"travel-planner.apk","browser_download_url":"https://example/app.apk","size":12000},
                    {"name":"FamilyTravelPlanner-Setup.exe","browser_download_url":"https://example/setup.exe","size":45000}
                  ]
                }
                """;
        GitHubReleaseInfo rel = LanSyncClient.parseGitHubReleaseJson(releaseJson);
        assertEquals("6.1.0", rel.versionName, "GitHub release version");
        assertEquals("FamilyTravelPlanner-Setup.exe", rel.winInstallerName, "Windows installer asset parsed");
        assertEquals("travel-planner.apk", rel.androidApkName, "Android APK asset parsed");
        assertTrue(TripEngine.compareSemVer("v6.2.0", "6.1.0") > 0, "SemVer compare");
    }

    private static void testDiskAtomicSaveAndLoad() throws Exception {
        Path tmp = Files.createTempFile("ftp_desktop_state_", ".json");
        try {
            AppState s = TripEngine.createDefaultAppState(Lang.FR);
            s.darkMode = true;
            TripEngine.saveAppState(tmp, s);
            AppState loaded = TripEngine.loadAppState(tmp, Lang.EN);
            assertEquals("fr", loaded.languageCode, "Saved language preserved");
            assertTrue(loaded.darkMode, "Saved darkMode preserved");
            assertEquals(1, loaded.trips.size(), "Saved trip count");
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static void testModernSetupInstallerAndLocalization() throws Exception {
        for (Lang l : DesktopI18n.explicitLanguages()) {
            DesktopI18n i = new DesktopI18n(l);
            assertTrue(!i.setupHeroDesc().contains("M3E") && !i.setupHeroDesc().contains("M3 Expressive"),
                    "Legacy M3E branding must be removed from setupHeroDesc for " + l);
            List<String> setupStrings = List.of(
                    i.setupTitle(), i.setupHeroHeading(), i.setupHeroDesc(),
                    i.setupStepWelcome(), i.setupStepInitialConfig(), i.setupInitialHeading(),
                    i.setupOwnerLabel(), i.setupLanUrlLabel(), i.setupStarterTripOpt(),
                    i.setupGlassModeLight(), i.setupGlassModeDark(), i.setupPreviewBadge(),
                    i.setupSavePrefsProgress(), i.setupStepOptions(), i.setupStepInstalling(),
                    i.setupStepDone(), i.setupBtnNext(), i.setupBtnInstallNow(),
                    i.setupDoneHeading(), i.setupUninstallTitle(), i.setupUninstallPrompt()
            );
            for (String s : setupStrings) {
                assertTrue(s != null && !s.isBlank(), "Blank setup string for " + l);
                if (l != Lang.JA) {
                    assertTrue(!KANA.matcher(s).find(), "Japanese kana leaked in setup string for " + l + ": " + s);
                }
            }
        }

        // Pre-Install Config Test 1: Fresh install without starter trip
        Path prefsNoStarter = Files.createTempFile("ftp_preinstall_nostarter_", ".json");
        Files.deleteIfExists(prefsNoStarter);
        try {
            ModernSetupApp.writePreInstallConfig(
                    prefsNoStarter,
                    Lang.FR,
                    "SAKURA_SPRING",
                    true,
                    "Sophie",
                    "http://192.168.10.55:8080",
                    false
            );
            AppState rawLoaded = TripEngine.appStateFromJson(Files.readString(prefsNoStarter));
            assertEquals("fr", rawLoaded.languageCode, "Pre-install language");
            assertEquals("SAKURA_SPRING", rawLoaded.themeId, "Pre-install theme");
            assertTrue(rawLoaded.darkMode, "Pre-install darkMode");
            assertEquals("http://192.168.10.55:8080", rawLoaded.androidLanUrl, "Pre-install LAN URL");
            assertEquals("Sophie", rawLoaded.members.get(0).name, "Pre-install owner member name");
            assertEquals(0, rawLoaded.trips.size(), "Expected zero trips when includeStarterTrip=false");
        } finally {
            Files.deleteIfExists(prefsNoStarter);
        }

        // Pre-Install Config Test 2: Fresh install with starter trip + upgrade install preserves trips
        Path prefsWithStarter = Files.createTempFile("ftp_preinstall_starter_", ".json");
        Files.deleteIfExists(prefsWithStarter);
        try {
            ModernSetupApp.writePreInstallConfig(
                    prefsWithStarter,
                    Lang.EN,
                    "FOREST_ZEN",
                    false,
                    "Kenji",
                    "http://10.0.0.12:8080",
                    true
            );
            AppState first = TripEngine.loadAppState(prefsWithStarter, Lang.JA);
            assertEquals(1, first.trips.size(), "Starter trip created");
            assertEquals("Kenji", first.members.get(0).name, "Owner updated");
            assertEquals("Kenji", first.trips.get(0).expenses.get(0).paidByMember, "Starter expense payer updated");

            // Add custom trip and re-run pre-install config (upgrade path)
            first.trips.get(0).plan.title = "Custom Upgraded Hokkaido Trip";
            TripEngine.saveAppState(prefsWithStarter, first);

            ModernSetupApp.writePreInstallConfig(
                    prefsWithStarter,
                    Lang.JA,
                    "CYBER_NEON",
                    true,
                    "Yuki",
                    "http://192.168.1.99:8080",
                    false
            );
            AppState upgraded = TripEngine.loadAppState(prefsWithStarter, Lang.EN);
            assertEquals(1, upgraded.trips.size(), "Existing trip preserved on upgrade");
            assertEquals("Custom Upgraded Hokkaido Trip", upgraded.trips.get(0).plan.title, "Existing trip title preserved");
            assertEquals("ja", upgraded.languageCode, "Upgraded language applied");
            assertEquals("CYBER_NEON", upgraded.themeId, "Upgraded theme applied");
            assertTrue(upgraded.darkMode, "Upgraded darkMode applied");
            assertEquals("Yuki", upgraded.members.get(0).name, "Upgraded owner applied");
        } finally {
            Files.deleteIfExists(prefsWithStarter);
        }

        Path src = Files.createTempDirectory("ftp_setup_src_");
        Path dst = Files.createTempDirectory("ftp_setup_dst_");
        try {
            Files.createDirectories(src.resolve("app"));
            Files.writeString(src.resolve("app/sample.txt"), "hello-v6.1");
            Files.writeString(src.resolve("FamilyTravelPlanner.exe"), "stub");
            List<Integer> pcts = new ArrayList<>();
            long bytes = ModernSetupApp.performDirectoryInstall(src, dst, (pct, rel) -> pcts.add(pct));
            assertTrue(bytes > 0, "Copied bytes must be positive");
            assertTrue(!pcts.isEmpty() && pcts.get(pcts.size() - 1) == 100, "Final progress should reach 100%");
            assertEquals("hello-v6.1", Files.readString(dst.resolve("app/sample.txt")), "Nested file copied");
            assertTrue(Files.exists(dst.resolve("FamilyTravelPlanner.exe")), "Root file copied");
        } finally {
            try (var s1 = Files.walk(src)) { s1.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
            try (var s2 = Files.walk(dst)) { s2.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
    }

    private static void testHeadlessLayoutAndPaintAllGlassWidgets() {
        BufferedImage canvasImg = new BufferedImage(900, 650, BufferedImage.TYPE_INT_ARGB);
        BufferedImage tinyImg = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);

        for (ThemeId tid : ThemeId.values()) {
            for (boolean dark : new boolean[]{false, true}) {
                LiquidGlassTheme t = LiquidGlassTheme.create(tid.id, dark);

                AuroraCanvas root = new AuroraCanvas(t, new BorderLayout(10, 10));
                GlassCard card = new GlassCard(t, new FlowLayout(), 16, 20);
                GradientButton primaryBtn = new GradientButton("Primary", t, true);
                GradientButton secondaryBtn = new GradientButton("Secondary", t, false);
                GradientButton disabledBtn = new GradientButton("Disabled", t, true);
                disabledBtn.setEnabled(false);
                GlassIconButton iconBtn = new GlassIconButton("×", t);
                GlassTextField field = new GlassTextField("Tokyo", t);
                GlassCheckBox check = new GlassCheckBox("Enable", true, t);
                GlassComboBox<String> combo = new GlassComboBox<>(new String[]{"A", "B", "C"}, t);
                ScoreRingWidget ring = new ScoreRingWidget(t);
                ring.update(88, "A", t);
                BudgetBarWidget bar = new BudgetBarWidget(t);
                TravelBudget tb = new TravelBudget();
                tb.transportCost = 10000L; tb.accommodationCost = 20000L; tb.foodCost = 8000L;
                bar.update(tb, t);
                LiquidProgressBar progress = new LiquidProgressBar(t);
                progress.setProgress(65, t);
                JTextArea area = new JTextArea("Line 1\nLine 2");
                GlassComponents.styleTextArea(area, t, false);
                GlassScrollPane scroll = GlassComponents.glassScroll(area, t);

                card.add(primaryBtn);
                card.add(secondaryBtn);
                card.add(disabledBtn);
                card.add(iconBtn);
                card.add(field);
                card.add(check);
                card.add(combo);
                card.add(ring);
                card.add(bar);
                card.add(progress);
                root.add(card, BorderLayout.NORTH);
                root.add(scroll, BorderLayout.CENTER);

                // Layout & paint at normal desktop bounds
                root.setBounds(0, 0, 900, 650);
                root.doLayout();
                Graphics2D gNormal = canvasImg.createGraphics();
                try {
                    Color fgBefore = primaryBtn.getForeground();
                    root.paint(gNormal);
                    assertEquals(fgBefore, primaryBtn.getForeground(), "paintComponent must not mutate button foreground");
                } finally {
                    gNormal.dispose();
                }

                // Layout & paint at degenerate 0x0 and 1x1 bounds
                for (int sz : new int[]{0, 1}) {
                    root.setBounds(0, 0, sz, sz);
                    root.doLayout();
                    Graphics2D gTiny = tinyImg.createGraphics();
                    try {
                        root.paint(gTiny);
                    } finally {
                        gTiny.dispose();
                    }
                }
            }
        }
    }
}
