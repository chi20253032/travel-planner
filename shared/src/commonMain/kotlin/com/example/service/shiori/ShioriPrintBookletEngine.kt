package com.example.service.shiori

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppLocalization
import com.example.core.i18n.AppStrings
import com.example.core.i18n.CatalogTranslationsC
import com.example.core.i18n.localizeCrowdSpotCategory
import com.example.core.i18n.localizeMealType
import com.example.core.i18n.localizeRole
import com.example.core.i18n.localizeWishCategory
import com.example.core.platform.fmt
import com.example.core.platform.formatGrouped
import com.example.core.platform.platformCurrentDateIso
import com.example.data.catalog.BingoCellItem
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TravelCatalogs
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.Member
import com.example.data.models.RoomAllocation
import com.example.data.models.SettlementSummary
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.WishPlace

enum class ShioriBookletTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultAccentHex: String,
    val badgeGlyph: String
) {
    MAGAZINE_A4(
        id = "magazine_a4",
        title = "トラベルマガジン",
        subtitle = "雑誌見開き風・カラーA4決定版",
        defaultAccentHex = "#4F46E5",
        badgeGlyph = "book_open"
    ),
    CRAFT_NOTE(
        id = "craft_note",
        title = "旅ノート＆スタンプ帖",
        subtitle = "クラフト手帳風・切り取り切符デザイン",
        defaultAccentHex = "#B45309",
        badgeGlyph = "stamp"
    ),
    WA_MODERN(
        id = "wa_modern",
        title = "和モダン旅館パンフ",
        subtitle = "青い波の和柄・温泉やごちそうの旅に",
        defaultAccentHex = "#9F1239",
        badgeGlyph = "travel_onsen"
    ),
    KIDS_EXPLORER(
        id = "kids_explorer",
        title = "キッズ探検ブック",
        subtitle = "大きな文字＆印刷ビンゴカード付き",
        defaultAccentHex = "#0284C7",
        badgeGlyph = "bingo"
    ),
    POCKET_A5(
        id = "pocket_a5",
        title = "ポケットA5折りたたみ",
        subtitle = "持ち歩き2段組・超コンパクト構成",
        defaultAccentHex = "#059669",
        badgeGlyph = "map"
    ),
    MINIMAL_INK_SAVER(
        id = "minimal_ink_saver",
        title = "北欧ミニマル省インク",
        subtitle = "白黒プリンタでもくっきり美しい",
        defaultAccentHex = "#1E293B",
        badgeGlyph = "printer"
    );

    companion object {
        fun fromId(id: String?): ShioriBookletTemplate =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: MAGAZINE_A4
    }
}

enum class ShioriPaperSize(val id: String, val label: String, val cssPageRule: String) {
    A4_PORTRAIT("a4_portrait", "A4 縦", "A4 portrait"),
    A4_LANDSCAPE("a4_landscape", "A4 横見開き", "A4 landscape"),
    A5_BOOKLET("a5_booklet", "A5 コンパクト", "A5 portrait");

    companion object {
        fun fromId(id: String?): ShioriPaperSize =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: A4_PORTRAIT
    }
}

data class ShioriPrintOptions(
    val template: ShioriBookletTemplate = ShioriBookletTemplate.MAGAZINE_A4,
    val paperSize: ShioriPaperSize = ShioriPaperSize.A4_PORTRAIT,
    val accentColorHex: String = "#4F46E5",
    val customCoverTitle: String = "",
    val customTagline: String = "",
    val inkSaverMonochrome: Boolean = false,
    val includeTimeline: Boolean = true,
    val includeFoodAndAllergens: Boolean = true,
    val includePackingChecklist: Boolean = true,
    val includeBudgetAndSplit: Boolean = true,
    val includeCrowdSafetySpots: Boolean = true,
    val includeMembersAndRooms: Boolean = true,
    val includeMemoAndBingo: Boolean = true
)

data class ShioriTripSnapshot(
    val plan: TravelPlan,
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val members: List<Member> = emptyList(),
    val roomAllocations: List<RoomAllocation> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val budget: TravelBudget? = null,
    val expenses: List<ExpenseRecord> = emptyList(),
    val settlement: SettlementSummary = SettlementSummary(),
    val rendezvousSpots: List<RendezvousSpot> = TravelCatalogs.defaultCrowdRendezvousSpots,
    val bingoItems: List<BingoCellItem> = TravelCatalogs.cleanBingoItems,
    val familyGroupCode: String = ""
)

object ShioriPrintBookletEngine {

    fun generateHtml(
        snapshot: ShioriTripSnapshot,
        options: ShioriPrintOptions = ShioriPrintOptions(),
        language: AppLanguage = AppLanguage.JA
    ): String {
        val strings = AppLocalization.stringsFor(language)
        val eff = AppLanguage.resolveEffective(language)
        val htmlLang = eff.bcp47Tag.ifBlank { "en" }
        val plan = snapshot.plan
        val coverTitle = options.customCoverTitle.ifBlank {
            if (eff == AppLanguage.JA) "${plan.title} 旅のしおり" else "${plan.title} - ${strings.extra.webNavShiori}"
        }
        val tagline = options.customTagline.ifBlank {
            listOfNotNull(
                plan.destinations.takeIf { it.isNotBlank() },
                plan.days.takeIf { it.isNotBlank() },
                plan.startDateString.takeIf { it.isNotBlank() }
            ).joinToString(" / ").ifBlank { strings.extra.printCoverSubtitleDefault }
        }
        val accent = normalizeHexColor(
            if (options.inkSaverMonochrome) "#1E293B"
            else options.accentColorHex.ifBlank { options.template.defaultAccentHex }
        )
        val palette = resolvePalette(options.template, accent, options.inkSaverMonochrome)

        val css = buildCss(options, palette)
        val coverHtml = buildCoverSection(snapshot, options, coverTitle, tagline, palette, strings)
        val overviewStrip = buildOverviewStrip(snapshot, strings)
        val timelineSection = if (options.includeTimeline) buildTimelineSection(snapshot.timeline, strings) else ""
        val foodSection = if (options.includeFoodAndAllergens) buildFoodAndWishSection(snapshot.foodPlans, snapshot.wishPlaces, strings) else ""
        val packingSection = if (options.includePackingChecklist) buildPackingSection(snapshot.checklist, strings) else ""
        val budgetSection = if (options.includeBudgetAndSplit) buildBudgetSection(snapshot.budget, snapshot.expenses, snapshot.settlement, strings) else ""
        val membersSection = if (options.includeMembersAndRooms) buildMembersRoomsStickySection(snapshot.members, snapshot.roomAllocations, snapshot.stickyNotes, strings) else ""
        val safetySection = if (options.includeCrowdSafetySpots) buildCrowdSafetySection(snapshot.rendezvousSpots, snapshot.familyGroupCode, strings) else ""
        val memoBingoSection = if (options.includeMemoAndBingo) buildMemoAndBingoSection(options.template, snapshot.bingoItems, strings) else ""

        val layoutClass = when {
            options.template == ShioriBookletTemplate.POCKET_A5 ||
                options.paperSize == ShioriPaperSize.A4_LANDSCAPE -> "two-col-flow"
            else -> "single-col-flow"
        }

        val rawHtml = """
            <!DOCTYPE html>
            <html lang="${esc(htmlLang)}">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>${esc(coverTitle)}</title>
              <style>$css</style>
            </head>
            <body class="tpl-${options.template.id} ${if (options.inkSaverMonochrome) "ink-saver" else ""}">
              <main class="booklet-root">
                $coverHtml
                $overviewStrip
                <div class="$layoutClass">
                  $timelineSection
                  $foodSection
                  $packingSection
                  $budgetSection
                  $membersSection
                  $safetySection
                </div>
                $memoBingoSection
                <footer class="booklet-footer">
                  <span>${esc(coverTitle)}</span>
                  <span>${esc(strings.extra.printMetaDates)}: ${platformCurrentDateIso()} ${if (snapshot.familyGroupCode.isNotBlank()) " / ${esc(strings.extra.printMetaGroup)}: ${esc(snapshot.familyGroupCode)}" else ""}</span>
                </footer>
              </main>
            </body>
            </html>
        """.trimIndent()

        return ShioriHtmlSanitizer.sanitize(rawHtml, coverTitle, language)
    }

    /**
     * Compact, structured plain-text summary of the trip fed to AI for HTML/CSS/SVG generation.
     */
    fun buildAiPromptDataContext(
        snapshot: ShioriTripSnapshot,
        language: AppLanguage = AppLanguage.JA
    ): String = buildString {
        val strings = AppLocalization.stringsFor(language)
        val unset = strings.services.defaultPlanUnset
        val p = snapshot.plan
        appendLine("[${strings.appTitle}]")
        appendLine("${strings.modals.tripTitleHint}: ${p.title}")
        appendLine("${strings.extra.printMetaDest}: ${p.destinations.ifBlank { unset }}")
        appendLine("${strings.modals.tripHomeHint}: ${p.homeLocation.ifBlank { unset }}")
        appendLine("${strings.extra.printMetaDates}: ${p.startDateString.ifBlank { p.year }} / ${p.days}")
        appendLine("${strings.extra.printMetaTransport}: ${p.transport} / ${strings.extra.printMetaLodging}: ${p.accommodation} (${p.reservationStatus})")
        if (p.memo.isNotBlank()) appendLine("${strings.extra.printColNote}: ${p.memo}")
        if (snapshot.familyGroupCode.isNotBlank()) appendLine("${strings.extra.printMetaGroup}: ${snapshot.familyGroupCode}")

        if (snapshot.members.isNotEmpty()) {
            appendLine("\n[${strings.extra.printTocMembers} (${snapshot.members.size})]")
            snapshot.members.forEach { m -> appendLine("- ${m.name} (${strings.localizeRole(m.role)})") }
        }
        if (snapshot.timeline.isNotEmpty()) {
            appendLine("\n[${strings.extra.printTocTimeline} (${snapshot.timeline.size})]")
            snapshot.timeline.sortedWith(compareBy({ it.day }, { it.time })).forEach { t ->
                appendLine("- ${strings.itinerary.dayLabelFmt.fmt(t.day)} ${t.time} ${t.activity}${if (t.note.isNotBlank()) " (${t.note})" else ""}")
            }
        }
        if (snapshot.foodPlans.isNotEmpty()) {
            appendLine("\n[${strings.extra.printTocFood} (${snapshot.foodPlans.size})]")
            com.example.domain.MealGuard.inOrder(snapshot.foodPlans).forEach { f ->
                val resv = if (f.isReserved) strings.extra.foodReservedChip else strings.extra.foodUnreservedChip
                appendLine("- ${strings.itinerary.dayLabelFmt.fmt(f.day)} [${strings.localizeMealType(f.mealType)}] ${f.restaurantName} ($resv)${if (f.note.isNotBlank()) " : ${f.note}" else ""}")
            }
        }
        if (snapshot.wishPlaces.isNotEmpty()) {
            appendLine("\n[${strings.extra.webWishTitle}]")
            snapshot.wishPlaces.take(10).forEach { w ->
                appendLine("- [${strings.localizeWishCategory(w.category)}] ${w.name}${if (w.note.isNotBlank()) " (${w.note})" else ""}")
            }
        }
        if (snapshot.checklist.isNotEmpty()) {
            appendLine("\n[${strings.extra.printTocChecklist} (${snapshot.checklist.size})]")
            snapshot.checklist.forEach { c ->
                appendLine("- [${if (c.isChecked) strings.extra.printDoneCheck else strings.extra.printTodoCheck}] ${c.name}")
            }
        }
        snapshot.budget?.let { b ->
            val total = b.transportCost + b.accommodationCost + b.foodCost + b.souvenirCost + b.otherCost
            appendLine("\n[${strings.extra.printTocBudget} (¥${total.formatGrouped()})]")
            appendLine("${strings.wallet.transportLabel}: ¥${b.transportCost.formatGrouped()} / ${strings.wallet.lodgingLabel}: ¥${b.accommodationCost.formatGrouped()} / ${strings.wallet.foodLabel}: ¥${b.foodCost.formatGrouped()} / ${strings.wallet.souvenirLabel}: ¥${b.souvenirCost.formatGrouped()} / ${strings.extra.printColItem}: ¥${b.otherCost.formatGrouped()}")
        }
        if (snapshot.settlement.payments.isNotEmpty()) {
            appendLine("${strings.extra.walletSettlementRouteTitle}: " + snapshot.settlement.payments.joinToString(", ") {
                "${it.fromMember} -> ${it.toMember} ¥${it.amount.formatGrouped()}"
            })
        }
        if (snapshot.roomAllocations.isNotEmpty()) {
            appendLine("\n[${strings.extra.webRoomsTitle}]")
            snapshot.roomAllocations.forEach { r -> appendLine("- ${r.roomNumber}: ${r.members}") }
        }
        if (snapshot.stickyNotes.isNotEmpty()) {
            appendLine("\n[${strings.extra.webStickyTitle}]")
            snapshot.stickyNotes.take(8).forEach { s -> appendLine("- ${s.author}: ${s.content}") }
        }
        val localizedSpots = CatalogTranslationsC.localizedRendezvousSpots(snapshot.rendezvousSpots, language)
        if (localizedSpots.isNotEmpty()) {
            appendLine("\n[${strings.extra.printTocCrowd}]")
            localizedSpots.take(4).forEach { sp ->
                appendLine("- [${strings.localizeCrowdSpotCategory(sp.category)}] ${sp.name}: ${sp.note}")
            }
        }
    }

    private data class PrintPalette(
        val accent: String,
        val accentSoft: String,
        val secondary: String,
        val pageBg: String,
        val cardBg: String,
        val border: String,
        val text: String,
        val muted: String,
        val headerBg: String,
        val headerText: String
    )

    private fun resolvePalette(
        template: ShioriBookletTemplate,
        accent: String,
        inkSaver: Boolean
    ): PrintPalette {
        if (inkSaver || template == ShioriBookletTemplate.MINIMAL_INK_SAVER) {
            return PrintPalette(
                accent = "#0F172A",
                accentSoft = "#F1F5F9",
                secondary = "#475569",
                pageBg = "#FFFFFF",
                cardBg = "#FFFFFF",
                border = "#94A3B8",
                text = "#0F172A",
                muted = "#475569",
                headerBg = "#FFFFFF",
                headerText = "#0F172A"
            )
        }
        return when (template) {
            ShioriBookletTemplate.MAGAZINE_A4 -> PrintPalette(
                accent = accent,
                accentSoft = "#EEF2FF",
                secondary = "#EC4899",
                pageBg = "#F8FAFC",
                cardBg = "#FFFFFF",
                border = "#CBD5E1",
                text = "#0F172A",
                muted = "#475569",
                headerBg = "linear-gradient(135deg, $accent, #7C3AED 55%, #EC4899)",
                headerText = "#FFFFFF"
            )
            ShioriBookletTemplate.CRAFT_NOTE -> PrintPalette(
                accent = accent,
                accentSoft = "#FEF3C7",
                secondary = "#0D9488",
                pageBg = "#FFFBF2",
                cardBg = "#FFFDF9",
                border = "#D6B88D",
                text = "#29180D",
                muted = "#6B4F3A",
                headerBg = "linear-gradient(135deg, #92400E, $accent)",
                headerText = "#FFFBEB"
            )
            ShioriBookletTemplate.WA_MODERN -> PrintPalette(
                accent = accent,
                accentSoft = "#FFF1F2",
                secondary = "#B45309",
                pageBg = "#FAF6F0",
                cardBg = "#FFFFFF",
                border = "#D4C5B0",
                text = "#1F1A17",
                muted = "#5C524A",
                headerBg = "linear-gradient(135deg, #4C0519, $accent 65%, #92400E)",
                headerText = "#FFF8F0"
            )
            ShioriBookletTemplate.KIDS_EXPLORER -> PrintPalette(
                accent = accent,
                accentSoft = "#E0F2FE",
                secondary = "#F59E0B",
                pageBg = "#F0F9FF",
                cardBg = "#FFFFFF",
                border = "#7DD3FC",
                text = "#0C4A6E",
                muted = "#33658A",
                headerBg = "linear-gradient(135deg, $accent, #10B981)",
                headerText = "#FFFFFF"
            )
            ShioriBookletTemplate.POCKET_A5 -> PrintPalette(
                accent = accent,
                accentSoft = "#ECFDF5",
                secondary = "#0284C7",
                pageBg = "#FFFFFF",
                cardBg = "#F8FAFC",
                border = "#A7F3D0",
                text = "#064E3B",
                muted = "#335C52",
                headerBg = "linear-gradient(135deg, #065F46, $accent)",
                headerText = "#FFFFFF"
            )
            ShioriBookletTemplate.MINIMAL_INK_SAVER -> PrintPalette(
                accent = "#0F172A",
                accentSoft = "#F1F5F9",
                secondary = "#475569",
                pageBg = "#FFFFFF",
                cardBg = "#FFFFFF",
                border = "#94A3B8",
                text = "#0F172A",
                muted = "#475569",
                headerBg = "#FFFFFF",
                headerText = "#0F172A"
            )
        }
    }

    private fun buildCss(options: ShioriPrintOptions, p: PrintPalette): String {
        val baseFontSize = when {
            options.template == ShioriBookletTemplate.KIDS_EXPLORER -> "14.5px"
            options.template == ShioriBookletTemplate.POCKET_A5 ||
                options.paperSize == ShioriPaperSize.A5_BOOKLET -> "11.5px"
            else -> "13px"
        }
        val craftGridBg = if (options.template == ShioriBookletTemplate.CRAFT_NOTE && !options.inkSaverMonochrome) {
            "background-image: radial-gradient(rgba(146,64,14,0.16) 1px, transparent 1px); background-size: 16px 16px;"
        } else ""
        val fontFamily = if (options.template == ShioriBookletTemplate.WA_MODERN) {
            "\"Hiragino Mincho ProN\", \"Yu Mincho\", \"Noto Serif\", \"Noto Serif JP\", serif"
        } else {
            "system-ui, -apple-system, \"Segoe UI\", Roboto, \"Noto Sans\", \"Noto Sans JP\", \"Noto Sans SC\", \"Noto Sans TC\", \"Noto Sans KR\", sans-serif"
        }

        return """
        @page { size: ${options.paperSize.cssPageRule}; margin: 10mm; }
        * { box-sizing: border-box; }
        html, body {
          margin: 0; padding: 0;
          background: ${p.pageBg};
          $craftGridBg
          color: ${p.text};
          font-family: $fontFamily;
          font-size: $baseFontSize;
          line-height: 1.55;
          -webkit-print-color-adjust: exact;
          print-color-adjust: exact;
        }
        .booklet-root {
          max-width: 920px;
          margin: 0 auto;
          padding: 18px;
        }
        .cover-hero {
          position: relative;
          overflow: hidden;
          border-radius: 22px;
          padding: 24px 26px;
          background: ${p.headerBg};
          color: ${p.headerText};
          border: ${if (options.inkSaverMonochrome || options.template == ShioriBookletTemplate.MINIMAL_INK_SAVER) "2px solid #0F172A" else "1px solid ${p.border}"};
          margin-bottom: 14px;
        }
        .cover-top-row {
          display: flex;
          justify-content: space-between;
          align-items: center;
          gap: 12px;
          flex-wrap: wrap;
        }
        .cover-eyebrow {
          display: inline-block;
          font-size: 0.78em;
          font-weight: 800;
          letter-spacing: 0.12em;
          text-transform: uppercase;
          padding: 4px 11px;
          border-radius: 999px;
          background: ${if (options.inkSaverMonochrome || options.template == ShioriBookletTemplate.MINIMAL_INK_SAVER) "#F1F5F9" else "rgba(255,255,255,0.20)"};
          border: 1px solid ${if (options.inkSaverMonochrome || options.template == ShioriBookletTemplate.MINIMAL_INK_SAVER) "#CBD5E1" else "rgba(255,255,255,0.38)"};
        }
        .cover-title {
          margin: 10px 0 6px 0;
          font-size: 1.9em;
          line-height: 1.25;
          font-weight: 900;
        }
        .cover-sub {
          margin: 0;
          opacity: 0.92;
          font-size: 0.96em;
        }
        .cover-art {
          width: 112px;
          height: 82px;
          flex-shrink: 0;
        }
        .overview-strip {
          display: grid;
          grid-template-columns: repeat(4, minmax(0, 1fr));
          gap: 8px;
          margin-bottom: 14px;
        }
        .ov-cell {
          background: ${p.cardBg};
          border: 1px solid ${p.border};
          border-radius: 14px;
          padding: 9px 11px;
        }
        .ov-label { font-size: 0.74em; color: ${p.muted}; font-weight: 700; display: block; }
        .ov-val { font-size: 0.96em; font-weight: 800; color: ${p.text}; word-break: break-word; }
        .single-col-flow { display: flex; flex-direction: column; gap: 12px; }
        .two-col-flow { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; align-items: start; }
        .sec-card {
          background: ${p.cardBg};
          border: 1.2px solid ${p.border};
          border-radius: 18px;
          padding: 14px 16px;
          break-inside: avoid;
        }
        .tpl-craft_note .sec-card { border-style: dashed; border-width: 1.5px; }
        .tpl-wa_modern .sec-card { border-radius: 6px; border-top: 3px solid ${p.accent}; }
        .sec-title {
          display: flex;
          align-items: center;
          justify-content: space-between;
          gap: 8px;
          margin: 0 0 10px 0;
          padding-bottom: 6px;
          border-bottom: 1.5px solid ${p.accentSoft};
          font-size: 1.12em;
          font-weight: 900;
          color: ${p.accent};
        }
        .sec-title-left { display: inline-flex; align-items: center; gap: 7px; }
        .day-badge {
          display: inline-block;
          margin: 8px 0 6px 0;
          padding: 2px 10px;
          border-radius: 999px;
          background: ${p.accent};
          color: #FFFFFF;
          font-size: 0.8em;
          font-weight: 800;
        }
        .tl-item {
          display: grid;
          grid-template-columns: 58px 14px 1fr;
          gap: 8px;
          align-items: start;
          padding: 5px 0;
          border-bottom: 1px dotted ${p.border};
        }
        .tl-item:last-child { border-bottom: none; }
        .tl-time { font-weight: 900; color: ${p.accent}; font-variant-numeric: tabular-nums; }
        .tl-dot { width: 10px; height: 10px; border-radius: 50%; background: ${p.accent}; margin-top: 5px; }
        .tl-title { font-weight: 800; }
        .tl-note { font-size: 0.86em; color: ${p.muted}; margin-top: 2px; }
        .check-grid {
          display: grid;
          grid-template-columns: repeat(2, minmax(0, 1fr));
          gap: 6px 12px;
        }
        .check-row {
          display: flex;
          align-items: center;
          gap: 7px;
          padding: 4px 6px;
          border-radius: 8px;
          background: ${p.accentSoft};
        }
        .check-box {
          width: 15px; height: 15px;
          border: 1.8px solid ${p.accent};
          border-radius: 4px;
          display: inline-flex;
          align-items: center;
          justify-content: center;
          flex-shrink: 0;
          font-size: 11px;
          font-weight: 900;
          background: #FFFFFF;
          color: ${p.accent};
        }
        .table-clean { width: 100%; border-collapse: collapse; font-size: 0.92em; }
        .table-clean th, .table-clean td {
          text-align: left;
          padding: 6px 8px;
          border-bottom: 1px solid ${p.border};
        }
        .table-clean th { color: ${p.muted}; font-size: 0.84em; background: ${p.accentSoft}; }
        .num { text-align: right !important; font-weight: 800; font-variant-numeric: tabular-nums; }
        .pill-row { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 4px; }
        .pill {
          display: inline-block;
          padding: 3px 10px;
          border-radius: 999px;
          background: ${p.accentSoft};
          border: 1px solid ${p.border};
          font-size: 0.84em;
          font-weight: 700;
        }
        .bingo-print-grid {
          display: grid;
          grid-template-columns: repeat(3, 1fr);
          gap: 6px;
          margin-top: 8px;
        }
        .bingo-box {
          border: 1.5px solid ${p.accent};
          border-radius: 10px;
          padding: 8px 6px;
          text-align: center;
          min-height: 54px;
          display: flex;
          flex-direction: column;
          justify-content: center;
          font-size: 0.82em;
          font-weight: 700;
          background: ${p.cardBg};
        }
        .memo-lines { margin-top: 8px; }
        .memo-line { height: 24px; border-bottom: 1px dashed ${p.border}; }
        .booklet-footer {
          margin-top: 14px;
          padding-top: 8px;
          border-top: 1px solid ${p.border};
          display: flex;
          justify-content: space-between;
          font-size: 0.8em;
          color: ${p.muted};
        }
        .svg-ic { display: inline-block; vertical-align: middle; flex-shrink: 0; }
        @media (max-width: 640px) {
          .overview-strip { grid-template-columns: repeat(2, minmax(0, 1fr)); }
          .two-col-flow { grid-template-columns: 1fr; }
          .check-grid { grid-template-columns: 1fr; }
        }
        @media print {
          body { background: #FFFFFF !important; }
          .booklet-root { max-width: none; padding: 0; }
          .sec-card, .cover-hero, .ov-cell { break-inside: avoid; page-break-inside: avoid; }
        }
        """.trimIndent()
    }

    private fun buildCoverSection(
        snapshot: ShioriTripSnapshot,
        options: ShioriPrintOptions,
        title: String,
        tagline: String,
        p: PrintPalette,
        strings: AppStrings
    ): String {
        val stroke = if (options.inkSaverMonochrome || options.template == ShioriBookletTemplate.MINIMAL_INK_SAVER) "#0F172A" else "#FFFFFF"
        val coverSvg = when (options.template) {
            ShioriBookletTemplate.WA_MODERN -> """
                <svg class="cover-art" viewBox="0 0 120 84" fill="none" xmlns="http://www.w3.org/2000/svg">
                  <circle cx="90" cy="24" r="14" stroke="$stroke" stroke-width="2" fill="none" opacity="0.85"/>
                  <path d="M12 68 Q30 48 48 68 T84 68 T112 68" stroke="$stroke" stroke-width="2" fill="none" opacity="0.7"/>
                  <path d="M12 76 Q30 56 48 76 T84 76 T112 76" stroke="$stroke" stroke-width="1.6" fill="none" opacity="0.45"/>
                  <path d="M24 26 H68 M30 35 H62 M36 26 V58 M56 26 V58" stroke="$stroke" stroke-width="2.5" stroke-linecap="round"/>
                </svg>
            """.trimIndent()
            ShioriBookletTemplate.KIDS_EXPLORER -> """
                <svg class="cover-art" viewBox="0 0 120 84" fill="none" xmlns="http://www.w3.org/2000/svg">
                  <circle cx="60" cy="42" r="28" stroke="$stroke" stroke-width="2.5" stroke-dasharray="5 4"/>
                  <polygon points="60,18 67,38 86,42 67,46 60,66 53,46 34,42 53,38" stroke="$stroke" stroke-width="2" fill="none"/>
                  <circle cx="22" cy="22" r="5" stroke="$stroke" stroke-width="2"/>
                  <circle cx="100" cy="64" r="6" stroke="$stroke" stroke-width="2"/>
                </svg>
            """.trimIndent()
            else -> """
                <svg class="cover-art" viewBox="0 0 120 84" fill="none" xmlns="http://www.w3.org/2000/svg">
                  <path d="M10 70 L42 26 L68 58 L84 38 L112 70 Z" stroke="$stroke" stroke-width="2.2" stroke-linejoin="round" fill="none"/>
                  <circle cx="88" cy="20" r="9" stroke="$stroke" stroke-width="2"/>
                  <path d="M16 74 H104" stroke="$stroke" stroke-width="2" stroke-linecap="round" stroke-dasharray="4 4"/>
                </svg>
            """.trimIndent()
        }

        val famPill = if (snapshot.familyGroupCode.isNotBlank()) {
            """<span class="cover-eyebrow">${esc(strings.extra.printMetaGroup)}: ${esc(snapshot.familyGroupCode)}</span>"""
        } else ""

        return """
        <header class="cover-hero">
          <div class="cover-top-row">
            <div style="flex:1;min-width:220px;">
              <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
                <span class="cover-eyebrow">${esc(strings.extra.webAppTitle)}</span>
                $famPill
              </div>
              <h1 class="cover-title">${esc(title)}</h1>
              <p class="cover-sub">${esc(tagline)}</p>
            </div>
            $coverSvg
          </div>
        </header>
        """.trimIndent()
    }

    private fun buildOverviewStrip(snapshot: ShioriTripSnapshot, strings: AppStrings): String {
        val p = snapshot.plan
        val unset = strings.services.defaultPlanUnset
        val totalBudget = snapshot.budget?.let {
            it.transportCost + it.accommodationCost + it.foodCost + it.souvenirCost + it.otherCost
        } ?: 0L
        return """
        <section class="overview-strip">
          <div class="ov-cell"><span class="ov-label">${esc(strings.extra.printMetaDest)}</span><span class="ov-val">${esc(p.destinations.ifBlank { unset })}</span></div>
          <div class="ov-cell"><span class="ov-label">${esc(strings.extra.printMetaTransport)}</span><span class="ov-val">${esc(p.transport.ifBlank { unset })}</span></div>
          <div class="ov-cell"><span class="ov-label">${esc(strings.extra.printMetaLodging)}</span><span class="ov-val">${esc(p.accommodation.ifBlank { unset })}</span></div>
          <div class="ov-cell"><span class="ov-label">${esc(strings.extra.careKpiMembers)} / ${esc(strings.wallet.plannedBudgetLabel)}</span><span class="ov-val">${esc(strings.extra.careMemberCountFmt.fmt(snapshot.members.size))} / ¥${totalBudget.formatGrouped()}</span></div>
        </section>
        """.trimIndent()
    }

    private fun buildTimelineSection(timeline: List<TimelineItem>, strings: AppStrings): String {
        val body = if (timeline.isEmpty()) {
            """<p style="margin:0;color:#64748b;">${esc(strings.extra.webNoItems)}</p>"""
        } else {
            timeline.groupBy { it.day }.entries.sortedBy { it.key }.joinToString("") { (day, items) ->
                val rows = items.sortedBy { it.time }.joinToString("") { item ->
                    """
                    <div class="tl-item">
                      <div class="tl-time">${esc(item.time)}</div>
                      <div class="tl-dot"></div>
                      <div>
                        <div class="tl-title">${esc(item.activity)}</div>
                        ${if (item.note.isNotBlank()) """<div class="tl-note">${esc(item.note)}</div>""" else ""}
                      </div>
                    </div>
                    """.trimIndent()
                }
                """<div><span class="day-badge">${esc(strings.itinerary.dayLabelFmt.fmt(day))}</span>$rows</div>"""
            }
        }
        return """
        <section class="sec-card">
          <h2 class="sec-title"><span class="sec-title-left">${inlineSvg("calendar")} ${esc(strings.extra.printTocTimeline)}</span><span style="font-size:0.78em;">${timeline.size}</span></h2>
          $body
        </section>
        """.trimIndent()
    }

    private fun buildFoodAndWishSection(
        foodPlans: List<FoodPlan>,
        wishPlaces: List<WishPlace>,
        strings: AppStrings
    ): String {
        val foodHtml = if (foodPlans.isEmpty()) {
            """<p style="margin:0 0 8px 0;color:#64748b;">${esc(strings.extra.webNoItems)}</p>"""
        } else {
            val rows = com.example.domain.MealGuard.inOrder(foodPlans).joinToString("") { f ->
                val status = if (f.isReserved) strings.extra.foodReservedChip else strings.extra.foodUnreservedChip
                """<tr><td>${esc(strings.itinerary.dayLabelFmt.fmt(f.day))} ${esc(strings.localizeMealType(f.mealType))}</td><td><strong>${esc(f.restaurantName)}</strong>${if (f.note.isNotBlank()) "<br><small>${esc(f.note)}</small>" else ""}</td><td>${esc(status)}</td></tr>"""
            }
            """<table class="table-clean"><thead><tr><th>${esc(strings.extra.printMetaDates)}</th><th>${esc(strings.extra.printColVenue)}</th><th>${esc(strings.extra.printColStatus)}</th></tr></thead><tbody>$rows</tbody></table>"""
        }
        val wishHtml = if (wishPlaces.isEmpty()) "" else {
            val chips = wishPlaces.joinToString("") { w ->
                """<span class="pill">[${esc(strings.localizeWishCategory(w.category))}] ${esc(w.name)}</span>"""
            }
            """<div style="margin-top:10px;"><strong style="font-size:0.86em;">${esc(strings.extra.webWishTitle)}</strong><div class="pill-row">$chips</div></div>"""
        }
        return """
        <section class="sec-card">
          <h2 class="sec-title"><span class="sec-title-left">${inlineSvg("food")} ${esc(strings.extra.printTocFood)}</span><span style="font-size:0.78em;">${foodPlans.size}</span></h2>
          $foodHtml
          $wishHtml
        </section>
        """.trimIndent()
    }

    private fun buildPackingSection(checklist: List<ChecklistItem>, strings: AppStrings): String {
        val done = checklist.count { it.isChecked }
        val body = if (checklist.isEmpty()) {
            """<p style="margin:0;color:#64748b;">${esc(strings.extra.webNoItems)}</p>"""
        } else {
            val rows = checklist.joinToString("") { item ->
                val mark = if (item.isChecked) "✓" else ""
                """<div class="check-row"><span class="check-box">$mark</span><span>${esc(item.name)}</span></div>"""
            }
            """<div class="check-grid">$rows</div>"""
        }
        return """
        <section class="sec-card">
          <h2 class="sec-title"><span class="sec-title-left">${inlineSvg("check")} ${esc(strings.extra.printTocChecklist)}</span><span style="font-size:0.78em;">$done / ${checklist.size}</span></h2>
          $body
        </section>
        """.trimIndent()
    }

    private fun buildBudgetSection(
        budget: TravelBudget?,
        expenses: List<ExpenseRecord>,
        settlement: SettlementSummary,
        strings: AppStrings
    ): String {
        val items = listOf(
            strings.wallet.transportLabel to (budget?.transportCost ?: 0L),
            strings.wallet.lodgingLabel to (budget?.accommodationCost ?: 0L),
            strings.wallet.foodLabel to (budget?.foodCost ?: 0L),
            strings.wallet.souvenirLabel to (budget?.souvenirCost ?: 0L),
            strings.extra.printColItem to (budget?.otherCost ?: 0L)
        )
        val total = items.sumOf { it.second }
        val maxVal = items.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
        val svgBars = buildString {
            append("""<svg width="100%" viewBox="0 0 360 108" xmlns="http://www.w3.org/2000/svg" style="display:block;margin-bottom:8px;">""")
            items.forEachIndexed { idx, (label, amount) ->
                val y = 6 + idx * 20
                val barW = ((amount.toDouble() / maxVal.toDouble()) * 185.0).toInt().coerceAtLeast(if (amount > 0) 6 else 2)
                append("""<text x="0" y="${y + 12}" font-size="10.5" fill="#334155" font-weight="700">${esc(label.take(12))}</text>""")
                append("""<rect x="84" y="$y" width="185" height="14" rx="5" fill="#E2E8F0"/>""")
                append("""<rect x="84" y="$y" width="$barW" height="14" rx="5" fill="#4F46E5"/>""")
                append("""<text x="356" y="${y + 12}" font-size="11" text-anchor="end" fill="#0F172A" font-weight="800">¥${amount.formatGrouped()}</text>""")
            }
            append("</svg>")
        }

        val settleHtml = if (settlement.payments.isNotEmpty()) {
            val rows = settlement.payments.joinToString("") { p ->
                """<tr><td>${esc(p.fromMember)} -> ${esc(p.toMember)}</td><td class="num">¥${p.amount.formatGrouped()}</td></tr>"""
            }
            """<div style="margin-top:8px;"><strong style="font-size:0.86em;">${esc(strings.extra.walletSettlementRouteTitle)} (¥${settlement.totalExpense.formatGrouped()})</strong><table class="table-clean"><tbody>$rows</tbody></table></div>"""
        } else if (expenses.isNotEmpty()) {
            """<p style="margin:6px 0 0 0;font-size:0.86em;color:#475569;">${esc(strings.extra.webExpenseTitle)}: ${com.example.domain.Settlement.costs(expenses).size} (¥${com.example.domain.Settlement.costs(expenses).sumOf { it.amount }.formatGrouped()})</p>"""
        } else ""

        return """
        <section class="sec-card">
          <h2 class="sec-title"><span class="sec-title-left">${inlineSvg("wallet")} ${esc(strings.extra.printTocBudget)}</span><span style="font-size:0.78em;">¥${total.formatGrouped()}</span></h2>
          $svgBars
          $settleHtml
        </section>
        """.trimIndent()
    }

    private fun buildMembersRoomsStickySection(
        members: List<Member>,
        rooms: List<RoomAllocation>,
        stickies: List<StickyNote>,
        strings: AppStrings
    ): String {
        val memChips = if (members.isEmpty()) """<span class="pill">${esc(strings.extra.careEmptyMembers)}</span>"""
        else members.joinToString("") { m -> """<span class="pill">${esc(m.name)} (${esc(strings.localizeRole(m.role))})</span>""" }

        val roomHtml = if (rooms.isEmpty()) "" else {
            val rows = rooms.joinToString("") { r ->
                """<tr><td><strong>${esc(r.roomNumber)}</strong></td><td>${esc(r.members)}</td></tr>"""
            }
            """<div style="margin-top:8px;"><strong style="font-size:0.86em;">${esc(strings.extra.webRoomsTitle)}</strong><table class="table-clean"><tbody>$rows</tbody></table></div>"""
        }

        val stickyHtml = if (stickies.isEmpty()) "" else {
            val rows = stickies.take(8).joinToString("") { s ->
                """<div style="padding:4px 0;border-bottom:1px dotted #cbd5e1;"><strong>${esc(s.author)}:</strong> ${esc(s.content)}</div>"""
            }
            """<div style="margin-top:8px;"><strong style="font-size:0.86em;">${esc(strings.extra.webStickyTitle)}</strong>$rows</div>"""
        }

        return """
        <section class="sec-card">
          <h2 class="sec-title"><span class="sec-title-left">${inlineSvg("users")} ${esc(strings.extra.printTocMembers)}</span><span style="font-size:0.78em;">${esc(strings.extra.careMemberCountFmt.fmt(members.size))}</span></h2>
          <div class="pill-row">$memChips</div>
          $roomHtml
          $stickyHtml
        </section>
        """.trimIndent()
    }

    private fun buildCrowdSafetySection(
        spots: List<RendezvousSpot>,
        famCode: String,
        strings: AppStrings
    ): String {
        val localizedSpots = CatalogTranslationsC.localizedRendezvousSpots(spots, strings.language)
        val rows = localizedSpots.take(5).joinToString("") { sp ->
            """<tr><td><strong>${esc(sp.name)}</strong><br><small>${esc(sp.note)}</small></td><td>${esc(strings.localizeCrowdSpotCategory(sp.category))}</td></tr>"""
        }
        return """
        <section class="sec-card">
          <h2 class="sec-title"><span class="sec-title-left">${inlineSvg("shield")} ${esc(strings.extra.printTocCrowd)}</span></h2>
          <table class="table-clean"><thead><tr><th>${esc(strings.extra.printColActivity)}</th><th>${esc(strings.extra.printColStatus)}</th></tr></thead><tbody>$rows</tbody></table>
          <div class="pill-row" style="margin-top:8px;">
            <span class="pill">${esc(strings.extra.careNurse8000Btn)}</span>
            <span class="pill">${esc(strings.extra.careCall119Btn)} / #7119</span>
            ${if (famCode.isNotBlank()) """<span class="pill">${esc(strings.extra.printMetaGroup)}: ${esc(famCode)}</span>""" else ""}
          </div>
        </section>
        """.trimIndent()
    }

    private fun buildMemoAndBingoSection(
        template: ShioriBookletTemplate,
        bingoItems: List<BingoCellItem>,
        strings: AppStrings
    ): String {
        val localizedBingo = CatalogTranslationsC.localizedBingoItems(bingoItems, strings.language)
        val bingoBlock = if (template == ShioriBookletTemplate.KIDS_EXPLORER || localizedBingo.isNotEmpty()) {
            val cells = localizedBingo.sortedBy { it.index }.take(9).joinToString("") { b ->
                val doneMark = if (b.isCompleted) " [${strings.extra.printDoneCheck}]" else ""
                """<div class="bingo-box"><span>${esc(b.title)}${esc(doneMark)}</span></div>"""
            }
            """
            <section class="sec-card" style="margin-top:12px;">
              <h2 class="sec-title"><span class="sec-title-left">${inlineSvg("star")} ${esc(strings.extra.printTocStamps)}</span></h2>
              <div class="bingo-print-grid">$cells</div>
            </section>
            """.trimIndent()
        } else ""

        return """
        $bingoBlock
        <section class="sec-card" style="margin-top:12px;">
          <h2 class="sec-title"><span class="sec-title-left">${inlineSvg("note")} ${esc(strings.extra.webStickyTitle)} — ${esc(strings.extra.printColNote)}</span></h2>
          <div class="memo-lines">
            <div class="memo-line"></div>
            <div class="memo-line"></div>
            <div class="memo-line"></div>
            <div class="memo-line"></div>
          </div>
        </section>
        """.trimIndent()
    }

    private fun inlineSvg(name: String): String {
        val path = when (name) {
            "calendar" -> """<rect x="3" y="4" width="18" height="17" rx="3"/><path d="M3 9h18M8 2v4M16 2v4"/>"""
            "food" -> """<rect x="3" y="6" width="18" height="12" rx="3"/><path d="M10 6v12M14 10h4M14 14h4"/>"""
            "check" -> """<rect x="3" y="3" width="18" height="18" rx="4"/><path d="M8 12.5l2.8 2.8L16.5 9"/>"""
            "wallet" -> """<rect x="3" y="6" width="18" height="13" rx="3"/><path d="M15 12.5h6"/>"""
            "users" -> """<circle cx="9" cy="8" r="3"/><circle cx="16" cy="9" r="2.5"/><path d="M4 19c0-3 2.5-5 5-5s5 2 5 5"/>"""
            "shield" -> """<path d="M12 3l7 3v5c0 4.5-3 8.5-7 10-4-1.5-7-5.5-7-10V6z"/>"""
            "star" -> """<polygon points="12 3 14.9 8.8 21 9.6 16.5 13.9 17.6 20 12 17 6.4 20 7.5 13.9 3 9.6 9.1 8.8"/>"""
            else -> """<path d="M4 4h16v12l-4 4H4z"/><path d="M8 9h8M8 13h5"/>"""
        }
        return """<svg class="svg-ic" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">$path</svg>"""
    }

    private fun normalizeHexColor(raw: String): String {
        val trimmed = raw.trim()
        return if (Regex("^#[0-9a-fA-F]{6}$").matches(trimmed)) trimmed else "#4F46E5"
    }

    private fun esc(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
