package com.example.desktop;

import com.example.desktop.DesktopI18n.Lang;
import com.example.desktop.DesktopModels.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Core desktop engine mirroring Android TripAnalyticsEngine, TravelRepository settlement,
 * and CloudShareCodeManager (SHIORI3: / SHIORI_MULTI3:) wire format.
 */
public final class TripEngine {

    private TripEngine() {}

    public static final String SHARE_PREFIX = "SHIORI3:";
    public static final String MULTI_SHARE_PREFIX = "SHIORI_MULTI3:";

    private static final Set<String> SPLIT_ALL_TOKENS = Set.of(
            "全員", "all", "everyone", "全部", "전체", "todos", "tous", "alle"
    );

    public static boolean isSplitAllToken(String raw) {
        if (raw == null || raw.isBlank()) return true;
        return SPLIT_ALL_TOKENS.contains(raw.trim().toLowerCase(Locale.ROOT));
    }

    public static int parseMinutes(String hhmm) {
        if (hhmm == null || hhmm.isBlank()) return 99 * 60;
        String[] parts = hhmm.trim().split(":");
        if (parts.length != 2) return 99 * 60;
        try {
            int h = Integer.parseInt(parts[0].replaceAll("[^0-9]", ""));
            int m = Integer.parseInt(parts[1].replaceAll("[^0-9]", ""));
            if (h < 0 || h > 23 || m < 0 || m > 59) return 99 * 60;
            return h * 60 + m;
        } catch (NumberFormatException ignored) {
            return 99 * 60;
        }
    }

    public static List<TimelineItem> sortTimelineChronologically(List<TimelineItem> items) {
        List<TimelineItem> sorted = new ArrayList<>();
        for (TimelineItem t : items) sorted.add(t.copy());
        sorted.sort(Comparator
                .comparingInt((TimelineItem t) -> t.day)
                .thenComparingInt(t -> parseMinutes(t.time))
                .thenComparingInt(t -> t.id));
        return sorted;
    }

    public static boolean isTimelineSorted(List<TimelineItem> items) {
        if (items.size() <= 1) return true;
        for (int i = 1; i < items.size(); i++) {
            TimelineItem prev = items.get(i - 1);
            TimelineItem curr = items.get(i);
            if (prev.day > curr.day) return false;
            if (prev.day == curr.day && parseMinutes(prev.time) > parseMinutes(curr.time)) return false;
        }
        return true;
    }

    public static int countTimelineConflicts(List<TimelineItem> items) {
        List<TimelineItem> sorted = sortTimelineChronologically(items);
        int conflicts = 0;
        for (int i = 1; i < sorted.size(); i++) {
            TimelineItem a = sorted.get(i - 1);
            TimelineItem b = sorted.get(i);
            if (a.day == b.day) {
                int mA = parseMinutes(a.time);
                int mB = parseMinutes(b.time);
                if (mA < 24 * 60 && mB < 24 * 60) {
                    int gap = mB - mA;
                    if (gap >= 0 && gap < 15) conflicts++;
                }
            }
        }
        return conflicts;
    }

    public static SettlementSummary calculateSettlement(List<ExpenseRecord> expenses, List<Member> members) {
        SettlementSummary summary = new SettlementSummary();
        if (expenses == null || expenses.isEmpty()) return summary;

        LinkedHashSet<String> participants = new LinkedHashSet<>();
        if (members != null) {
            for (Member m : members) {
                if (m.name != null && !m.name.isBlank()) participants.add(m.name.trim());
            }
        }
        for (ExpenseRecord exp : expenses) {
            if (exp.paidByMember != null && !exp.paidByMember.isBlank()) {
                participants.add(exp.paidByMember.trim());
            }
            if (!isSplitAllToken(exp.splitForMembers)) {
                for (String part : exp.splitForMembers.split(",")) {
                    String s = part.trim();
                    if (!s.isEmpty()) participants.add(s);
                }
            }
        }
        if (participants.isEmpty()) participants.add("Member");

        for (String name : participants) {
            summary.memberPaidMap.put(name, 0L);
            summary.memberTargetMap.put(name, 0L);
        }

        List<String> allParticipants = new ArrayList<>(participants);
        for (ExpenseRecord exp : expenses) {
            if (exp.amount <= 0L) continue;
            summary.totalExpense += exp.amount;
            String payer = (exp.paidByMember == null || exp.paidByMember.isBlank())
                    ? allParticipants.get(0) : exp.paidByMember.trim();
            summary.memberPaidMap.put(payer, summary.memberPaidMap.getOrDefault(payer, 0L) + exp.amount);

            List<String> targets;
            if (isSplitAllToken(exp.splitForMembers)) {
                targets = allParticipants;
            } else {
                targets = new ArrayList<>();
                for (String part : exp.splitForMembers.split(",")) {
                    String s = part.trim();
                    if (!s.isEmpty()) targets.add(s);
                }
                if (targets.isEmpty()) targets = allParticipants;
            }

            long share = exp.amount / targets.size();
            long rem = exp.amount % targets.size();
            for (int i = 0; i < targets.size(); i++) {
                String t = targets.get(i);
                long extra = (i < rem) ? 1L : 0L;
                summary.memberTargetMap.put(t, summary.memberTargetMap.getOrDefault(t, 0L) + share + extra);
            }
        }

        List<String> debtors = new ArrayList<>();
        List<Long> debtorAmt = new ArrayList<>();
        List<String> creditors = new ArrayList<>();
        List<Long> creditorAmt = new ArrayList<>();

        for (String name : participants) {
            long net = summary.memberPaidMap.getOrDefault(name, 0L)
                    - summary.memberTargetMap.getOrDefault(name, 0L);
            summary.memberBalanceMap.put(name, net);
            if (net < 0) {
                debtors.add(name);
                debtorAmt.add(-net);
            } else if (net > 0) {
                creditors.add(name);
                creditorAmt.add(net);
            }
        }

        // Greedy descending match
        List<Integer> dOrder = new ArrayList<>();
        for (int i = 0; i < debtors.size(); i++) dOrder.add(i);
        dOrder.sort((a, b) -> Long.compare(debtorAmt.get(b), debtorAmt.get(a)));

        List<Integer> cOrder = new ArrayList<>();
        for (int i = 0; i < creditors.size(); i++) cOrder.add(i);
        cOrder.sort((a, b) -> Long.compare(creditorAmt.get(b), creditorAmt.get(a)));

        int dIdx = 0, cIdx = 0;
        while (dIdx < dOrder.size() && cIdx < cOrder.size()) {
            int di = dOrder.get(dIdx);
            int ci = cOrder.get(cIdx);
            long dVal = debtorAmt.get(di);
            long cVal = creditorAmt.get(ci);
            long transfer = Math.min(dVal, cVal);
            if (transfer > 0) {
                summary.payments.add(new SettlementPayment(debtors.get(di), creditors.get(ci), transfer));
            }
            dVal -= transfer;
            cVal -= transfer;
            debtorAmt.set(di, dVal);
            creditorAmt.set(ci, cVal);
            if (dVal == 0) dIdx++;
            if (cVal == 0) cIdx++;
        }

        return summary;
    }

    public static HealthReport analyzeHealth(TripBundle bundle, DesktopI18n i18n) {
        HealthReport report = new HealthReport();
        if (bundle == null) return report;
        int score = 100;

        report.totalPacking = bundle.checklist.size();
        for (ChecklistItem c : bundle.checklist) {
            if (c.isChecked) report.packedCount++;
        }
        report.packingPercent = report.totalPacking == 0
                ? 0 : (int) Math.round((report.packedCount * 100.0) / report.totalPacking);
        if (report.totalPacking == 0) {
            score -= 10;
        } else if (report.packingPercent < 100) {
            score -= Math.min(18, (100 - report.packingPercent) / 5);
        }

        if (bundle.timeline.isEmpty()) {
            score -= 25;
            report.alerts.add(new TripAlert("no_timeline", true, i18n.alertNoTimeline()));
        } else {
            report.sortedChronologically = isTimelineSorted(bundle.timeline);
            if (!report.sortedChronologically) {
                score -= 12;
                report.alerts.add(new TripAlert("unsorted", false, i18n.alertTimelineUnsorted()));
            }
            report.overlapCount = countTimelineConflicts(bundle.timeline);
            if (report.overlapCount > 0) {
                score -= Math.min(20, report.overlapCount * 8);
                report.alerts.add(new TripAlert("overlap", true, i18n.alertTimelineOverlap()));
            }
        }

        report.plannedBudget = bundle.budget != null ? bundle.budget.total() : 0L;
        long spent = 0L;
        for (ExpenseRecord e : bundle.expenses) spent += Math.max(0L, e.amount);
        report.actualSpent = spent;
        if (report.plannedBudget > 0 && spent > report.plannedBudget) {
            report.overBudget = true;
            score -= 15;
            report.alerts.add(new TripAlert("over_budget", true, i18n.alertOverBudget()));
        }

        report.score = Math.max(0, Math.min(100, score));
        report.grade = report.score >= 90 ? "S"
                : report.score >= 78 ? "A"
                : report.score >= 62 ? "B"
                : report.score >= 45 ? "C" : "D";
        report.summary = report.alerts.isEmpty() ? i18n.readinessPerfect() : report.alerts.get(0).message;
        return report;
    }

    // --- Wire-Compatible SHIORI3 / SHIORI_MULTI3 & JSON Serialization ---

    public static Map<String, Object> bundleToPortableMap(TripBundle b) {
        Map<String, Object> planMap = new LinkedHashMap<>();
        planMap.put("id", b.plan.id);
        planMap.put("title", b.plan.title);
        planMap.put("destinations", b.plan.destinations);
        planMap.put("year", b.plan.year);
        planMap.put("days", b.plan.days);
        planMap.put("transport", b.plan.transport);
        planMap.put("accommodation", b.plan.accommodation);
        planMap.put("reservationStatus", b.plan.reservationStatus);
        planMap.put("memo", b.plan.memo);
        planMap.put("startDateString", b.plan.startDateString);
        planMap.put("homeLocation", b.plan.homeLocation);
        planMap.put("syncId", b.plan.syncId);
        planMap.put("updatedAt", b.plan.updatedAt);

        List<Map<String, Object>> tl = new ArrayList<>();
        for (TimelineItem t : b.timeline) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.id);
            m.put("travelId", b.plan.id);
            m.put("day", t.day);
            m.put("time", t.time);
            m.put("activity", t.activity);
            m.put("note", t.note);
            tl.add(m);
        }

        List<Map<String, Object>> ck = new ArrayList<>();
        for (ChecklistItem c : b.checklist) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id);
            m.put("travelId", b.plan.id);
            m.put("name", c.name);
            m.put("isChecked", c.isChecked);
            ck.add(m);
        }

        List<Map<String, Object>> fd = new ArrayList<>();
        for (FoodPlan f : b.foodPlans) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", f.id);
            m.put("travelId", b.plan.id);
            m.put("day", f.day);
            m.put("mealType", f.mealType);
            m.put("restaurantName", f.restaurantName);
            m.put("time", f.time);
            m.put("isReserved", f.isReserved);
            m.put("note", f.note);
            m.put("cost", f.cost);
            fd.add(m);
        }

        List<Map<String, Object>> wp = new ArrayList<>();
        for (WishPlace w : b.wishPlaces) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", w.id);
            m.put("travelId", b.plan.id);
            m.put("name", w.name);
            m.put("category", w.category);
            m.put("area", w.area);
            m.put("priority", w.priority);
            m.put("isVisited", w.isVisited);
            m.put("note", w.note);
            wp.add(m);
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", 3);
        root.put("plan", planMap);
        root.put("timeline", tl);
        root.put("checklist", ck);
        root.put("foodPlans", fd);
        root.put("wishPlaces", wp);
        if (b.budget != null) {
            Map<String, Object> bg = new LinkedHashMap<>();
            bg.put("travelId", b.plan.id);
            bg.put("transportCost", b.budget.transportCost);
            bg.put("accommodationCost", b.budget.accommodationCost);
            bg.put("foodCost", b.budget.foodCost);
            bg.put("souvenirCost", b.budget.souvenirCost);
            bg.put("otherCost", b.budget.otherCost);
            root.put("budget", bg);
        }
        return root;
    }

    public static TripBundle portableMapToBundle(Map<String, Object> root) {
        TripBundle b = new TripBundle();
        b.version = MiniJson.intVal(root, "version", 3);
        Map<String, Object> p = MiniJson.asObj(root.get("plan"));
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
        String syncId = MiniJson.str(p, "syncId", "");
        if (!syncId.isEmpty()) b.plan.syncId = syncId;
        b.plan.updatedAt = MiniJson.longVal(p, "updatedAt", System.currentTimeMillis());

        int idx = 1;
        for (Object o : MiniJson.asArr(root.get("timeline"))) {
            Map<String, Object> m = MiniJson.asObj(o);
            TimelineItem t = new TimelineItem();
            t.id = MiniJson.intVal(m, "id", idx++);
            t.travelId = b.plan.id;
            t.day = MiniJson.intVal(m, "day", 1);
            t.time = MiniJson.str(m, "time", "09:00");
            t.activity = MiniJson.str(m, "activity", "");
            t.note = MiniJson.str(m, "note", "");
            b.timeline.add(t);
        }

        idx = 1;
        for (Object o : MiniJson.asArr(root.get("checklist"))) {
            Map<String, Object> m = MiniJson.asObj(o);
            ChecklistItem c = new ChecklistItem();
            c.id = MiniJson.intVal(m, "id", idx++);
            c.travelId = b.plan.id;
            c.name = MiniJson.str(m, "name", "");
            c.isChecked = MiniJson.boolVal(m, "isChecked", false);
            b.checklist.add(c);
        }

        idx = 1;
        for (Object o : MiniJson.asArr(root.get("foodPlans"))) {
            Map<String, Object> m = MiniJson.asObj(o);
            FoodPlan f = new FoodPlan();
            f.id = MiniJson.intVal(m, "id", idx++);
            f.travelId = b.plan.id;
            f.day = MiniJson.intVal(m, "day", 1);
            f.mealType = MiniJson.str(m, "mealType", "昼食");
            f.restaurantName = MiniJson.str(m, "restaurantName", "");
            f.time = MiniJson.str(m, "time", "");
            f.isReserved = MiniJson.boolVal(m, "isReserved", false);
            f.cost = MiniJson.longVal(m, "cost", 0L);
            f.note = MiniJson.str(m, "note", "");
            b.foodPlans.add(f);
        }

        idx = 1;
        for (Object o : MiniJson.asArr(root.get("wishPlaces"))) {
            Map<String, Object> m = MiniJson.asObj(o);
            WishPlace w = new WishPlace();
            w.id = MiniJson.intVal(m, "id", idx++);
            w.travelId = b.plan.id;
            w.name = MiniJson.str(m, "name", "");
            w.category = MiniJson.str(m, "category", "観光");
            w.area = MiniJson.str(m, "area", "");
            w.priority = MiniJson.intVal(m, "priority", 3);
            w.isVisited = MiniJson.boolVal(m, "isVisited", false);
            w.note = MiniJson.str(m, "note", "");
            b.wishPlaces.add(w);
        }

        Object bgObj = root.get("budget");
        if (bgObj instanceof Map<?, ?>) {
            Map<String, Object> bg = MiniJson.asObj(bgObj);
            b.budget.travelId = b.plan.id;
            b.budget.transportCost = MiniJson.longVal(bg, "transportCost", 0L);
            b.budget.accommodationCost = MiniJson.longVal(bg, "accommodationCost", 0L);
            b.budget.foodCost = MiniJson.longVal(bg, "foodCost", 0L);
            b.budget.souvenirCost = MiniJson.longVal(bg, "souvenirCost", 0L);
            b.budget.otherCost = MiniJson.longVal(bg, "otherCost", 0L);
        }
        return b;
    }

    public static String encodeToShareString(TripBundle bundle) {
        String json = MiniJson.stringify(bundleToPortableMap(bundle), false);
        return SHARE_PREFIX + gzipBase64(json);
    }

    public static String encodeMultiToShareString(List<TripBundle> bundles) {
        if (bundles.size() == 1) return encodeToShareString(bundles.get(0));
        List<Map<String, Object>> plans = new ArrayList<>();
        for (TripBundle b : bundles) plans.add(bundleToPortableMap(b));
        Map<String, Object> multi = new LinkedHashMap<>();
        multi.put("version", 3);
        multi.put("plans", plans);
        return MULTI_SHARE_PREFIX + gzipBase64(MiniJson.stringify(multi, false));
    }

    public static List<TripBundle> decodeAnyFromShareString(String raw) {
        if (raw == null) throw new IllegalArgumentException("Empty share string");
        String trimmed = raw.trim();
        if (trimmed.startsWith(MULTI_SHARE_PREFIX)) {
            String json = gunzipBase64(trimmed.substring(MULTI_SHARE_PREFIX.length()));
            Map<String, Object> root = MiniJson.parseObject(json);
            List<TripBundle> res = new ArrayList<>();
            for (Object o : MiniJson.asArr(root.get("plans"))) {
                res.add(portableMapToBundle(MiniJson.asObj(o)));
            }
            if (res.isEmpty()) throw new IllegalArgumentException("No plans found in SHIORI_MULTI3 payload");
            return res;
        }
        if (trimmed.startsWith(SHARE_PREFIX)) {
            String json = gunzipBase64(trimmed.substring(SHARE_PREFIX.length()));
            return List.of(portableMapToBundle(MiniJson.parseObject(json)));
        }
        if (trimmed.startsWith("{")) {
            Map<String, Object> root = MiniJson.parseObject(trimmed);
            if (root.containsKey("plans")) {
                List<TripBundle> res = new ArrayList<>();
                for (Object o : MiniJson.asArr(root.get("plans"))) {
                    res.add(portableMapToBundle(MiniJson.asObj(o)));
                }
                if (!res.isEmpty()) return res;
            }
            return List.of(portableMapToBundle(root));
        }
        throw new IllegalArgumentException("Share code must start with SHIORI3:, SHIORI_MULTI3:, or JSON '{'");
    }

    private static String gzipBase64(String utf8) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (GZIPOutputStream gz = new GZIPOutputStream(bos)) {
                gz.write(utf8.getBytes(StandardCharsets.UTF_8));
            }
            return Base64.getEncoder().encodeToString(bos.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("GZIP encode failed", e);
        }
    }

    private static String gunzipBase64(String b64) {
        try {
            byte[] compressed = Base64.getMimeDecoder().decode(b64.trim());
            try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
                return new String(gis.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid compressed share code", e);
        }
    }

    // --- Full Desktop AppState JSON Persistence ---

    public static AppState loadAppState(Path path, Lang fallbackLang) {
        if (Files.exists(path)) {
            try {
                String raw = Files.readString(path, StandardCharsets.UTF_8);
                AppState loaded = appStateFromJson(raw);
                if (!loaded.trips.isEmpty()) return loaded;
            } catch (Exception ignored) {
                // Corrupt file falls back cleanly to starter template
            }
        }
        return createDefaultAppState(fallbackLang);
    }

    public static void saveAppState(Path path, AppState state) throws IOException {
        MiniJson.atomicWriteUtf8(path, appStateToJson(state));
    }

    public static String appStateToJson(AppState s) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("version", DesktopModels.APP_VERSION);
        root.put("languageCode", s.languageCode);
        root.put("themeId", s.themeId);
        root.put("darkMode", s.darkMode);
        root.put("androidLanUrl", s.androidLanUrl);
        root.put("activeTripId", s.activeTripId);

        List<Map<String, Object>> mList = new ArrayList<>();
        for (Member m : s.members) {
            Map<String, Object> mm = new LinkedHashMap<>();
            mm.put("code", m.code);
            mm.put("name", m.name);
            mm.put("role", m.role);
            mm.put("colorHex", m.colorHex);
            mList.add(mm);
        }
        root.put("members", mList);

        List<Map<String, Object>> trips = new ArrayList<>();
        for (TripBundle b : s.trips) {
            Map<String, Object> bm = bundleToPortableMap(b);
            List<Map<String, Object>> notes = new ArrayList<>();
            for (StickyNote n : b.stickyNotes) {
                Map<String, Object> nm = new LinkedHashMap<>();
                nm.put("id", n.id);
                nm.put("author", n.author);
                nm.put("content", n.content);
                nm.put("colorHex", n.colorHex);
                notes.add(nm);
            }
            bm.put("stickyNotes", notes);

            List<Map<String, Object>> exps = new ArrayList<>();
            for (ExpenseRecord e : b.expenses) {
                Map<String, Object> em = new LinkedHashMap<>();
                em.put("id", e.id);
                em.put("title", e.title);
                em.put("amount", e.amount);
                em.put("paidByMember", e.paidByMember);
                em.put("splitForMembers", e.splitForMembers);
                em.put("category", e.category);
                em.put("date", e.date);
                exps.add(em);
            }
            bm.put("expenses", exps);
            trips.add(bm);
        }
        root.put("trips", trips);
        return MiniJson.stringify(root, true);
    }

    public static AppState appStateFromJson(String raw) {
        Map<String, Object> root = MiniJson.parseObject(raw);
        AppState s = new AppState();
        s.languageCode = MiniJson.str(root, "languageCode", "system");
        s.themeId = MiniJson.str(root, "themeId", "OCEAN_TWILIGHT");
        s.darkMode = MiniJson.boolVal(root, "darkMode", false);
        s.androidLanUrl = MiniJson.str(root, "androidLanUrl", "http://192.168.1.100:8080");
        s.activeTripId = MiniJson.intVal(root, "activeTripId", 1);

        for (Object o : MiniJson.asArr(root.get("members"))) {
            Map<String, Object> mm = MiniJson.asObj(o);
            Member m = new Member();
            m.code = MiniJson.str(mm, "code", UUID.randomUUID().toString());
            m.name = MiniJson.str(mm, "name", "Member");
            m.role = MiniJson.str(mm, "role", "Member");
            m.colorHex = MiniJson.str(mm, "colorHex", "#4F46E5");
            s.members.add(m);
        }

        for (Object o : MiniJson.asArr(root.get("trips"))) {
            Map<String, Object> bm = MiniJson.asObj(o);
            TripBundle b = portableMapToBundle(bm);
            int idx = 1;
            for (Object no : MiniJson.asArr(bm.get("stickyNotes"))) {
                Map<String, Object> nm = MiniJson.asObj(no);
                StickyNote n = new StickyNote();
                n.id = MiniJson.intVal(nm, "id", idx++);
                n.travelId = b.plan.id;
                n.author = MiniJson.str(nm, "author", "");
                n.content = MiniJson.str(nm, "content", "");
                n.colorHex = MiniJson.str(nm, "colorHex", "#FEF08A");
                b.stickyNotes.add(n);
            }
            idx = 1;
            for (Object eo : MiniJson.asArr(bm.get("expenses"))) {
                Map<String, Object> em = MiniJson.asObj(eo);
                ExpenseRecord e = new ExpenseRecord();
                e.id = MiniJson.intVal(em, "id", idx++);
                e.travelId = b.plan.id;
                e.title = MiniJson.str(em, "title", "");
                e.amount = MiniJson.longVal(em, "amount", 0L);
                e.paidByMember = MiniJson.str(em, "paidByMember", "");
                e.splitForMembers = MiniJson.str(em, "splitForMembers", "All");
                e.category = MiniJson.str(em, "category", "Other");
                e.date = MiniJson.str(em, "date", "");
                b.expenses.add(e);
            }
            s.trips.add(b);
        }
        return s;
    }

    public static AppState createDefaultAppState(Lang lang) {
        DesktopI18n i18n = new DesktopI18n(lang);
        AppState state = new AppState();
        state.languageCode = lang.code;

        Member m1 = new Member();
        m1.code = "m1";
        m1.name = i18n.starterMember1();
        m1.role = i18n.starterMember1();
        m1.colorHex = "#4F46E5";

        Member m2 = new Member();
        m2.code = "m2";
        m2.name = i18n.starterMember2();
        m2.role = i18n.starterMember2();
        m2.colorHex = "#EC4899";

        state.members.add(m1);
        state.members.add(m2);

        TripBundle b = new TripBundle();
        b.plan.id = 1;
        b.plan.title = i18n.starterTitle();
        b.plan.destinations = i18n.starterDest();
        b.plan.year = "2026";
        b.plan.days = i18n.starterDays();
        b.plan.transport = i18n.starterTransport();
        b.plan.accommodation = i18n.starterAccom();
        b.plan.reservationStatus = i18n.starterStatusConfirmed();
        b.plan.homeLocation = i18n.starterOrigin();
        b.plan.startDateString = "2026-08-20";
        b.plan.memo = i18n.readinessPerfect();

        TimelineItem t1 = new TimelineItem();
        t1.id = 1; t1.travelId = 1; t1.day = 1; t1.time = "09:30"; t1.activity = i18n.starterStep1();
        TimelineItem t2 = new TimelineItem();
        t2.id = 2; t2.travelId = 1; t2.day = 1; t2.time = "15:00"; t2.activity = i18n.starterStep2();
        TimelineItem t3 = new TimelineItem();
        t3.id = 3; t3.travelId = 1; t3.day = 2; t3.time = "10:30"; t3.activity = i18n.starterStep3();
        b.timeline.addAll(List.of(t1, t2, t3));

        ChecklistItem c1 = new ChecklistItem();
        c1.id = 1; c1.travelId = 1; c1.name = i18n.starterPack1(); c1.isChecked = true;
        ChecklistItem c2 = new ChecklistItem();
        c2.id = 2; c2.travelId = 1; c2.name = i18n.starterPack2(); c2.isChecked = false;
        b.checklist.addAll(List.of(c1, c2));

        b.budget.travelId = 1;
        b.budget.transportCost = 24000L;
        b.budget.accommodationCost = 48000L;
        b.budget.foodCost = 18000L;
        b.budget.souvenirCost = 10000L;
        b.budget.otherCost = 5000L;

        ExpenseRecord e1 = new ExpenseRecord();
        e1.id = 1; e1.travelId = 1; e1.title = i18n.catTransport();
        e1.amount = 24000L; e1.paidByMember = m1.name; e1.splitForMembers = i18n.msgAllTokensPrompt();
        e1.category = i18n.catTransport();
        b.expenses.add(e1);

        state.trips.add(b);
        state.activeTripId = 1;
        return state;
    }

    public static int compareSemVer(String remoteTagOrVer, String localVer) {
        String a = normalizeVer(remoteTagOrVer);
        String b = normalizeVer(localVer);
        String[] ap = a.split("\\.");
        String[] bp = b.split("\\.");
        int len = Math.max(ap.length, bp.length);
        for (int i = 0; i < len; i++) {
            int av = i < ap.length ? safeInt(ap[i]) : 0;
            int bv = i < bp.length ? safeInt(bp[i]) : 0;
            if (av != bv) return Integer.compare(av, bv);
        }
        return 0;
    }

    public static String normalizeVer(String raw) {
        if (raw == null) return "0.0.0";
        String s = raw.trim().replaceFirst("^[vV]", "");
        int dash = s.indexOf('-');
        if (dash >= 0) s = s.substring(0, dash);
        return s.isEmpty() ? "0.0.0" : s;
    }

    private static int safeInt(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); }
        catch (NumberFormatException ignored) { return 0; }
    }
}
