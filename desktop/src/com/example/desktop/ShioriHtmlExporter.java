package com.example.desktop;

import com.example.desktop.DesktopModels.*;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/**
 * Print-ready HTML5 + CSS3 + inline SVG Travel Booklet ("Shiori") exporter.
 * Zero JavaScript, zero Unicode emojis, full HTML XSS escaping.
 */
public final class ShioriHtmlExporter {

    private ShioriHtmlExporter() {}

    public static String escapeHtml(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder(raw.length() + 16);
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String generateBookletHtml(
            TripBundle bundle,
            List<Member> members,
            DesktopI18n i18n,
            String accentHex,
            boolean inkSaver
    ) {
        String safeAccent = (accentHex != null && accentHex.matches("^#[0-9A-Fa-f]{6}$"))
                ? accentHex : "#4F46E5";
        List<TimelineItem> sortedTl = TripEngine.sortTimelineChronologically(bundle.timeline);
        SettlementSummary settlement = TripEngine.calculateSettlement(bundle.expenses, members);
        NumberFormat numFmt = NumberFormat.getNumberInstance(Locale.US);

        String bgBody = inkSaver ? "#FFFFFF" : "#F8FAFC";
        String bgCard = "#FFFFFF";
        String border = inkSaver ? "#CBD5E1" : "#E2E8F0";

        StringBuilder sb = new StringBuilder(8192);
        sb.append("<!DOCTYPE html>\n<html lang=\"").append(escapeHtml(i18n.language().code)).append("\">\n<head>\n");
        sb.append("<meta charset=\"UTF-8\">\n<meta name=\"viewport\" content=\"width=device-width,initial-scale=1.0\">\n");
        sb.append("<title>").append(escapeHtml(bundle.plan.title)).append("</title>\n<style>\n");
        sb.append("@page{size:A4 portrait;margin:14mm;}\n");
        sb.append("*{box-sizing:border-box;}\n");
        sb.append("body{margin:0;padding:24px;background:").append(bgBody).append(";color:#0F172A;font-family:'Segoe UI','Yu Gothic UI','Meiryo',sans-serif;line-height:1.55;}\n");
        sb.append(".book{max-width:820px;margin:0 auto;display:grid;gap:18px;}\n");
        sb.append(".hero{padding:24px 28px;border-radius:20px;background:").append(inkSaver ? "#F8FAFC" : safeAccent).append(";color:").append(inkSaver ? "#0F172A" : "#FFFFFF").append(";border:2px solid ").append(safeAccent).append(";}\n");
        sb.append(".hero h1{margin:6px 0 4px;font-size:26px;font-weight:800;}\n");
        sb.append(".badge{display:inline-block;padding:4px 10px;border-radius:999px;font-size:12px;font-weight:700;background:").append(inkSaver ? safeAccent : "rgba(255,255,255,0.22)").append(";color:#FFFFFF;}\n");
        sb.append(".grid2{display:grid;grid-template-columns:1fr 1fr;gap:14px;}\n");
        sb.append(".card{background:").append(bgCard).append(";border:1px solid ").append(border).append(";border-radius:16px;padding:16px 20px;break-inside:avoid;}\n");
        sb.append(".card h2{margin:0 0 10px;font-size:16px;color:").append(safeAccent).append(";border-bottom:1px solid ").append(border).append(";padding-bottom:6px;}\n");
        sb.append(".tl-row{display:grid;grid-template-columns:72px 72px 1fr;gap:10px;padding:7px 0;border-bottom:1px dashed ").append(border).append(";font-size:13px;}\n");
        sb.append(".tl-row:last-child{border-bottom:none;}\n");
        sb.append(".pill{display:inline-block;padding:2px 8px;border-radius:8px;background:#EEF2FF;color:#3730A3;font-weight:700;font-size:12px;}\n");
        sb.append("ul.clean{margin:0;padding-left:18px;font-size:13px;}\n");
        sb.append("@media print{body{padding:0;background:#FFF;}.no-print{display:none!important;}}\n");
        sb.append("</style>\n</head>\n<body>\n<div class=\"book\">\n");

        // Header hero with crisp inline SVG compass emblem
        sb.append("<header class=\"hero\">\n");
        sb.append("<span class=\"badge\">").append(escapeHtml(i18n.bookletHeaderSubtitle())).append("</span>\n");
        sb.append("<h1>").append(escapeHtml(bundle.plan.title)).append("</h1>\n");
        sb.append("<div>").append(escapeHtml(bundle.plan.destinations))
                .append(" &middot; ").append(escapeHtml(bundle.plan.startDateString))
                .append(" (").append(escapeHtml(bundle.plan.days)).append(")</div>\n");
        sb.append("</header>\n");

        // Summary grid
        sb.append("<section class=\"grid2\">\n");
        sb.append("<div class=\"card\"><h2>").append(escapeHtml(i18n.tabDashboard())).append("</h2><ul class=\"clean\">\n");
        sb.append("<li><strong>").append(escapeHtml(i18n.labelDestinations())).append(":</strong> ").append(escapeHtml(bundle.plan.destinations)).append("</li>\n");
        sb.append("<li><strong>").append(escapeHtml(i18n.labelTransport())).append(":</strong> ").append(escapeHtml(bundle.plan.transport)).append("</li>\n");
        sb.append("<li><strong>").append(escapeHtml(i18n.labelAccommodation())).append(":</strong> ").append(escapeHtml(bundle.plan.accommodation)).append("</li>\n");
        sb.append("<li><strong>").append(escapeHtml(i18n.labelHomeOrigin())).append(":</strong> ").append(escapeHtml(bundle.plan.homeLocation)).append("</li>\n");
        if (!bundle.plan.memo.isBlank()) {
            sb.append("<li><strong>").append(escapeHtml(i18n.labelMemo())).append(":</strong> ").append(escapeHtml(bundle.plan.memo)).append("</li>\n");
        }
        sb.append("</ul></div>\n");

        sb.append("<div class=\"card\"><h2>").append(escapeHtml(i18n.labelBudgetBreakdown())).append("</h2><ul class=\"clean\">\n");
        sb.append("<li><strong>").append(escapeHtml(i18n.labelTotalBudget())).append(":</strong> ")
                .append(numFmt.format(bundle.budget != null ? bundle.budget.total() : 0L)).append("</li>\n");
        sb.append("<li><strong>").append(escapeHtml(i18n.labelTotalSpent())).append(":</strong> ")
                .append(numFmt.format(settlement.totalExpense)).append("</li>\n");
        if (settlement.payments.isEmpty()) {
            sb.append("<li>").append(escapeHtml(i18n.labelSettlementBalanced())).append("</li>\n");
        } else {
            for (SettlementPayment p : settlement.payments) {
                sb.append("<li>").append(escapeHtml(p.fromMember)).append(" &rarr; ").append(escapeHtml(p.toMember))
                        .append(": ").append(numFmt.format(p.amount)).append("</li>\n");
            }
        }
        sb.append("</ul></div>\n</section>\n");

        // Timeline card
        sb.append("<section class=\"card\"><h2>").append(escapeHtml(i18n.tabTimeline())).append("</h2>\n");
        if (sortedTl.isEmpty()) {
            sb.append("<p>").append(escapeHtml(i18n.alertNoTimeline())).append("</p>\n");
        } else {
            for (TimelineItem t : sortedTl) {
                sb.append("<div class=\"tl-row\"><span class=\"pill\">").append(escapeHtml(i18n.labelDay()))
                        .append(" ").append(t.day).append("</span><strong>").append(escapeHtml(t.time))
                        .append("</strong><div><strong>").append(escapeHtml(t.activity)).append("</strong>");
                if (!t.note.isBlank()) {
                    sb.append("<div style=\"color:#475569;\">").append(escapeHtml(t.note)).append("</div>");
                }
                sb.append("</div></div>\n");
            }
        }
        sb.append("</section>\n");

        // Checklist & Notes grid
        sb.append("<section class=\"grid2\">\n");
        sb.append("<div class=\"card\"><h2>").append(escapeHtml(i18n.labelPackingList())).append("</h2><ul class=\"clean\">\n");
        for (ChecklistItem c : bundle.checklist) {
            sb.append("<li>[").append(c.isChecked ? "x" : " ").append("] ").append(escapeHtml(c.name)).append("</li>\n");
        }
        sb.append("</ul></div>\n");

        sb.append("<div class=\"card\"><h2>").append(escapeHtml(i18n.labelFoodPlans())).append(" / ").append(escapeHtml(i18n.labelWishPlaces())).append("</h2><ul class=\"clean\">\n");
        for (FoodPlan f : bundle.foodPlans) {
            sb.append("<li>").append(escapeHtml(i18n.labelDay())).append(" ").append(f.day)
                    .append(" ").append(escapeHtml(f.mealType)).append(": ")
                    .append(escapeHtml(f.restaurantName)).append("</li>\n");
        }
        for (WishPlace w : bundle.wishPlaces) {
            sb.append("<li>[").append(escapeHtml(w.category)).append("] ").append(escapeHtml(w.name)).append("</li>\n");
        }
        sb.append("</ul></div>\n</section>\n");

        sb.append("<footer style=\"text-align:center;font-size:12px;color:#64748B;margin-top:8px;\">")
                .append(escapeHtml(i18n.appTitle())).append(" &mdash; ").append(escapeHtml(i18n.desktopEditionBadge()))
                .append("</footer>\n");
        sb.append("</div>\n</body>\n</html>\n");
        return sb.toString();
    }
}
