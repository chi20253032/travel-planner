package com.example.desktop;

import com.example.desktop.DesktopModels.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * HTTP LAN Bridge & GitHub Releases update client for Family Travel Planner Desktop.
 * Communicates with Android ShioriServerService (/api/desktop-snapshot, /api/import-sharecode, /api/ai-chat).
 */
public final class LanSyncClient {

    private final HttpClient http;

    public LanSyncClient() {
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public static String normalizeBaseUrl(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) throw new IllegalArgumentException("Server URL is empty");
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = "http://" + s;
        }
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    public DesktopSnapshot fetchDesktopSnapshot(String baseUrl) throws Exception {
        String url = normalizeBaseUrl(baseUrl) + "/api/desktop-snapshot";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + res.statusCode() + " from " + url);
        }
        return parseDesktopSnapshot(res.body());
    }

    public static DesktopSnapshot parseDesktopSnapshot(String rawJson) {
        Map<String, Object> root = MiniJson.parseObject(rawJson);
        DesktopSnapshot snap = new DesktopSnapshot();
        snap.versionName = MiniJson.str(root, "versionName", "");
        snap.versionCode = MiniJson.intVal(root, "versionCode", 0);
        snap.dataRevision = MiniJson.intVal(root, "dataRevision", 0);
        snap.serverUrl = MiniJson.str(root, "serverUrl", "");
        snap.languageCode = MiniJson.str(root, "languageCode", "en");
        snap.activeTravelId = MiniJson.intVal(root, "activeTravelId", 0);
        snap.shareCode = MiniJson.str(root, "shareCode", "");

        for (Object o : MiniJson.asArr(root.get("members"))) {
            Map<String, Object> mm = MiniJson.asObj(o);
            Member m = new Member();
            m.code = MiniJson.str(mm, "code", UUID.randomUUID().toString());
            m.name = MiniJson.str(mm, "name", "Member");
            m.role = MiniJson.str(mm, "role", "Member");
            m.colorHex = MiniJson.str(mm, "colorHex", "#4F46E5");
            snap.members.add(m);
        }

        if (!snap.shareCode.isBlank()) {
            try {
                snap.bundles.addAll(TripEngine.decodeAnyFromShareString(snap.shareCode));
            } catch (Exception ignored) {
                // Fallback to basic plan list below
            }
        }
        if (snap.bundles.isEmpty()) {
            for (Object o : MiniJson.asArr(root.get("plans"))) {
                Map<String, Object> p = MiniJson.asObj(o);
                TripBundle b = new TripBundle();
                b.plan.id = MiniJson.intVal(p, "id", 1);
                b.plan.title = MiniJson.str(p, "title", "");
                b.plan.destinations = MiniJson.str(p, "destinations", "");
                b.plan.year = MiniJson.str(p, "year", "2026");
                b.plan.days = MiniJson.str(p, "days", "");
                b.plan.transport = MiniJson.str(p, "transport", "");
                b.plan.accommodation = MiniJson.str(p, "accommodation", "");
                b.plan.reservationStatus = MiniJson.str(p, "reservationStatus", "");
                b.plan.memo = MiniJson.str(p, "memo", "");
                b.plan.startDateString = MiniJson.str(p, "startDateString", "");
                b.plan.homeLocation = MiniJson.str(p, "homeLocation", "");
                snap.bundles.add(b);
            }
        }

        // Enrich active trip with live Android expenses & sticky notes from active object
        Map<String, Object> active = MiniJson.asObj(root.get("active"));
        TripBundle activeTarget = null;
        for (TripBundle b : snap.bundles) {
            if (b.plan.id == snap.activeTravelId) {
                activeTarget = b;
                break;
            }
        }
        if (activeTarget != null && !active.isEmpty()) {
            activeTarget.stickyNotes.clear();
            for (Object no : MiniJson.asArr(active.get("stickyNotes"))) {
                Map<String, Object> nm = MiniJson.asObj(no);
                StickyNote n = new StickyNote();
                n.id = MiniJson.intVal(nm, "id", 1);
                n.travelId = activeTarget.plan.id;
                n.author = MiniJson.str(nm, "author", "");
                n.content = MiniJson.str(nm, "content", "");
                n.colorHex = MiniJson.str(nm, "colorHex", "#FEF08A");
                activeTarget.stickyNotes.add(n);
            }
            activeTarget.expenses.clear();
            for (Object eo : MiniJson.asArr(active.get("expenses"))) {
                Map<String, Object> em = MiniJson.asObj(eo);
                ExpenseRecord e = new ExpenseRecord();
                e.id = MiniJson.intVal(em, "id", 1);
                e.travelId = activeTarget.plan.id;
                e.title = MiniJson.str(em, "title", "");
                e.amount = MiniJson.longVal(em, "amount", 0L);
                e.paidByMember = MiniJson.str(em, "paidByMember", "");
                e.splitForMembers = MiniJson.str(em, "splitForMembers", "All");
                e.category = MiniJson.str(em, "category", "Other");
                e.date = MiniJson.str(em, "date", "");
                activeTarget.expenses.add(e);
            }
        }

        Map<String, Object> healthObj = MiniJson.asObj(active.get("health"));
        if (!healthObj.isEmpty()) {
            snap.activeHealth.score = MiniJson.intVal(healthObj, "score", 100);
            snap.activeHealth.grade = MiniJson.str(healthObj, "grade", "S");
            snap.activeHealth.summary = MiniJson.str(healthObj, "summary", "");
            snap.activeHealth.packingPercent = MiniJson.intVal(healthObj, "packingPercent", 0);
            snap.activeHealth.overBudget = MiniJson.boolVal(healthObj, "isOverBudget", false);
        }
        return snap;
    }

    public String pushShareCodeToAndroid(String baseUrl, List<TripBundle> bundles) throws Exception {
        if (bundles == null || bundles.isEmpty()) {
            throw new IllegalArgumentException("No trips to push");
        }
        String payload = TripEngine.encodeMultiToShareString(bundles);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("payload", payload);
        String json = MiniJson.stringify(body, false);

        String url = normalizeBaseUrl(baseUrl) + "/api/import-sharecode";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + res.statusCode() + ": " + res.body());
        }
        Map<String, Object> parsed = MiniJson.parseObject(res.body());
        return MiniJson.str(parsed, "message", "Synced " + bundles.size() + " trip(s)");
    }

    public Map<String, Object> askAndroidAi(String baseUrl, String prompt) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("prompt", prompt);
        String url = normalizeBaseUrl(baseUrl) + "/api/ai-chat";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(35))
                .header("Content-Type", "application/json; charset=utf-8")
                .POST(HttpRequest.BodyPublishers.ofString(MiniJson.stringify(body, false), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + res.statusCode() + ": " + res.body());
        }
        return MiniJson.parseObject(res.body());
    }

    public GitHubReleaseInfo fetchLatestGitHubRelease() throws Exception {
        String apiUrl = "https://api.github.com/repos/"
                + DesktopModels.GITHUB_OWNER + "/" + DesktopModels.GITHUB_REPO + "/releases/latest";
        HttpRequest req = HttpRequest.newBuilder(URI.create(apiUrl))
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "FamilyTravelPlanner-Desktop/" + DesktopModels.APP_VERSION)
                .GET()
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("GitHub API HTTP " + res.statusCode());
        }
        return parseGitHubReleaseJson(res.body());
    }

    public static GitHubReleaseInfo parseGitHubReleaseJson(String raw) {
        Map<String, Object> root = MiniJson.parseObject(raw);
        GitHubReleaseInfo info = new GitHubReleaseInfo();
        info.tagName = MiniJson.str(root, "tag_name", "");
        info.versionName = TripEngine.normalizeVer(info.tagName);
        info.htmlUrl = MiniJson.str(root, "html_url", "");
        info.releaseNotes = MiniJson.str(root, "body", "");

        for (Object o : MiniJson.asArr(root.get("assets"))) {
            Map<String, Object> a = MiniJson.asObj(o);
            String name = MiniJson.str(a, "name", "");
            String dl = MiniJson.str(a, "browser_download_url", "");
            long size = MiniJson.longVal(a, "size", 0L);
            if (name.toLowerCase(Locale.ROOT).endsWith(".exe")) {
                info.winInstallerName = name;
                info.winInstallerUrl = dl;
                info.winInstallerSize = size;
            } else if (name.toLowerCase(Locale.ROOT).endsWith(".apk")) {
                info.androidApkName = name;
                info.androidApkUrl = dl;
                info.androidApkSize = size;
            }
        }
        return info;
    }
}
