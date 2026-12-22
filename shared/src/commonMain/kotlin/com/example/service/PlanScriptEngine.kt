package com.example.service

import com.example.core.platform.platformCurrentTimeMillis
import com.example.data.models.AiAgentMemory
import com.example.data.models.ChecklistItem
import com.example.data.models.ExpenseRecord
import com.example.data.models.FoodPlan
import com.example.data.models.GroupChatMessage
import com.example.data.models.Member
import com.example.data.models.OnsenPlan
import com.example.data.models.RoomAllocation
import com.example.data.models.StickyNote
import com.example.data.models.TimelineItem
import com.example.data.models.TravelBudget
import com.example.data.models.TravelPlan
import com.example.data.models.TravelStamp
import com.example.data.models.WishPlace
import com.example.data.prefs.AppPreferencesState
import com.example.data.prefs.ExpressiveThemeId
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Complete immutable snapshot of an active travel plan & editable preferences.
 * Plan scripts execute strictly against this sandboxed in-memory snapshot before
 * any persistence occurs, guaranteeing safe dry-run verification and one-tap undo.
 */
@Serializable
data class PlanScriptSnapshot(
    val plan: TravelPlan? = null,
    val timeline: List<TimelineItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val foodPlans: List<FoodPlan> = emptyList(),
    val wishPlaces: List<WishPlace> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    val budget: TravelBudget? = null,
    val members: List<Member> = emptyList(),
    val rooms: List<RoomAllocation> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList(),
    val onsenPlans: List<OnsenPlan> = emptyList(),
    val stamps: List<TravelStamp> = emptyList(),
    val chatMessages: List<GroupChatMessage> = emptyList(),
    val agentMemories: List<AiAgentMemory> = emptyList(),
    val prefs: AppPreferencesState = AppPreferencesState()
)

@Serializable
data class PlanScriptOp(
    val op: String, // add, update, delete, toggle, clear_day, clear_checked, shift_day_minutes, sort, adjust
    val target: String, // plan, timeline, checklist, food, wish, expense, budget, member, room, sticky, onsen, stamp, chat, memory, prefs
    val id: String? = null,
    val match: String? = null,
    val day: Int? = null,
    val time: String? = null,
    val title: String? = null,
    val name: String? = null,
    val text: String? = null,
    val note: String? = null,
    val category: String? = null,
    val amount: Long? = null,
    val role: String? = null,
    val done: Boolean? = null,
    val deltaMinutes: Int? = null,
    val delta: Int? = null,
    val fields: Map<String, String> = emptyMap()
)

@Serializable
data class PlanScriptAssert(
    val target: String,
    val condition: String, // count_gte, count_lte, count_eq, exists, not_exists, field_eq, field_contains, total_lte, total_gte
    val match: String? = null,
    val id: String? = null,
    val day: Int? = null,
    val field: String? = null,
    val value: String? = null,
    val number: Long? = null
)

@Serializable
data class PlanScriptDocument(
    val description: String = "",
    val operations: List<PlanScriptOp> = emptyList(),
    val assertions: List<PlanScriptAssert> = emptyList()
)

@Serializable
data class PlanScriptOpLog(
    val index: Int,
    val target: String,
    val op: String,
    val status: String, // OK, SKIPPED, ERROR
    val message: String
)

@Serializable
data class PlanScriptDiffEntry(
    val target: String,
    val action: String, // ADD, UPDATE, DELETE
    val summary: String,
    val before: String = "",
    val after: String = ""
)

@Serializable
data class PlanScriptAssertResult(
    val target: String,
    val condition: String,
    val passed: Boolean,
    val message: String
)

data class PlanScriptDryRunReport(
    val description: String,
    val operationLogs: List<PlanScriptOpLog>,
    val diffs: List<PlanScriptDiffEntry>,
    val assertionResults: List<PlanScriptAssertResult>,
    val integrityWarnings: List<String>,
    val errors: List<String>,
    val sourceSnapshot: PlanScriptSnapshot,
    val resultSnapshot: PlanScriptSnapshot
) {
    val allAssertionsPassed: Boolean get() = assertionResults.all { it.passed }
    val allPassed: Boolean get() = errors.isEmpty() && allAssertionsPassed
    val hasChanges: Boolean get() = diffs.isNotEmpty()
}

/**
 * Sandboxed, Play-Policy compliant Plan Script DSL interpreter & verifier.
 * Zero dynamic code loading (.dex/.jar/.so), zero shell execution, zero reflection.
 */
object PlanScriptEngine {

    const val MAX_OPERATIONS = 200
    const val MAX_ASSERTIONS = 80
    private val TIME_HH_MM_REGEX = Regex("^([01]?\\d|2[0-3]):[0-5]\\d$")

    val jsonCodec: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = false
        prettyPrint = true
    }

    /**
     * Extracts `<plan_script>...</plan_script>`, fenced JSON, or raw JSON object/array from any AI output.
     */
    fun extractPlanScriptJson(rawText: String): String? {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return null

        val tagRegex = Regex("<plan_script>\\s*([\\s\\S]*?)\\s*</plan_script>", RegexOption.IGNORE_CASE)
        tagRegex.find(trimmed)?.let { return it.groupValues[1].trim() }

        val fenceRegex = Regex("```(?:json|planscript)?\\s*([\\s\\S]*?)\\s*```", RegexOption.IGNORE_CASE)
        fenceRegex.find(trimmed)?.let { return it.groupValues[1].trim() }

        val firstObj = trimmed.indexOf('{')
        val lastObj = trimmed.lastIndexOf('}')
        val firstArr = trimmed.indexOf('[')
        val lastArr = trimmed.lastIndexOf(']')

        return when {
            firstObj >= 0 && lastObj > firstObj && (firstArr < 0 || firstObj < firstArr) ->
                trimmed.substring(firstObj, lastObj + 1).trim()
            firstArr >= 0 && lastArr > firstArr ->
                trimmed.substring(firstArr, lastArr + 1).trim()
            else -> null
        }
    }

    fun parseScript(rawInput: String): Result<PlanScriptDocument> = runCatching {
        val extracted = extractPlanScriptJson(rawInput)
            ?: throw IllegalArgumentException("JSON形式のプランスクリプトが見つかりませんでした。")
        val element = jsonCodec.parseToJsonElement(extracted)
        when (element) {
            is JsonObject -> {
                if ("operations" in element || "assertions" in element) {
                    jsonCodec.decodeFromString<PlanScriptDocument>(extracted)
                } else {
                    // Accept a single operation object for convenience
                    val single = jsonCodec.decodeFromString<PlanScriptOp>(extracted)
                    PlanScriptDocument(description = "Single operation", operations = listOf(single))
                }
            }
            is JsonArray -> {
                val ops = jsonCodec.decodeFromString<List<PlanScriptOp>>(extracted)
                PlanScriptDocument(description = "Batch operations (${ops.size})", operations = ops)
            }
            else -> throw IllegalArgumentException("スクリプトのルートは JSON オブジェクトまたは配列である必要があります。")
        }
    }

    fun sampleScriptJson(snapshot: PlanScriptSnapshot): String {
        val nextDay = 1
        val doc = PlanScriptDocument(
            description = "サンプル：1日目の予定追加・持ち物追加・予算確認（検証付き）",
            operations = listOf(
                PlanScriptOp(
                    op = "add",
                    target = "timeline",
                    day = nextDay,
                    time = "15:00",
                    title = "お土産＆カフェ休憩",
                    note = "家族でゆっくり休憩"
                ),
                PlanScriptOp(
                    op = "add",
                    target = "checklist",
                    name = "モバイルバッテリー"
                ),
                PlanScriptOp(
                    op = "add",
                    target = "expense",
                    title = "カフェ代見込み",
                    category = "飲食",
                    amount = 2400L,
                    note = "家族全員分"
                )
            ),
            assertions = listOf(
                PlanScriptAssert(
                    target = "timeline",
                    condition = "exists",
                    match = "カフェ休憩"
                ),
                PlanScriptAssert(
                    target = "checklist",
                    condition = "exists",
                    match = "モバイルバッテリー"
                ),
                PlanScriptAssert(
                    target = "timeline",
                    condition = "count_gte",
                    day = nextDay,
                    number = (snapshot.timeline.count { it.day == nextDay } + 1).toLong()
                )
            )
        )
        return jsonCodec.encodeToString(doc)
    }

    /**
     * Generates a complete copyable prompt for external AIs (ChatGPT, Claude, etc.)
     * with schema specification and current active plan IDs/state.
     */
    fun buildExternalAiPromptTemplate(
        snapshot: PlanScriptSnapshot,
        userRequest: String = "（ここに変更したい内容を書いてください）"
    ): String {
        val plan = snapshot.plan
        val budget = snapshot.budget
        val compactTimeline = snapshot.timeline.take(40).joinToString("\n") {
            "  - id=${it.id} day=${it.day} time=${it.time} activity=${it.activity} note=${it.note}"
        }.ifBlank { "  (なし)" }
        val compactChecklist = snapshot.checklist.take(40).joinToString("\n") {
            "  - id=${it.id} done=${it.isChecked} name=${it.name}"
        }.ifBlank { "  (なし)" }
        val compactFood = snapshot.foodPlans.take(30).joinToString("\n") {
            "  - id=${it.id} day=${it.day} meal=${it.mealType} name=${it.restaurantName} time=${it.time} cost=${it.cost} reserved=${it.isReserved}"
        }.ifBlank { "  (なし)" }
        val compactWish = snapshot.wishPlaces.take(30).joinToString("\n") {
            "  - id=${it.id} name=${it.name} category=${it.category} area=${it.area} visited=${it.isVisited}"
        }.ifBlank { "  (なし)" }
        val compactExpenses = snapshot.expenses.take(30).joinToString("\n") {
            "  - id=${it.id} title=${it.title} amount=${it.amount} category=${it.category} paidBy=${it.paidByMember}"
        }.ifBlank { "  (なし)" }
        val compactMembers = snapshot.members.joinToString(", ") { "${it.code}:${it.name}(${it.role})" }.ifBlank { "(なし)" }
        val compactRooms = snapshot.rooms.joinToString("; ") { "id=${it.id} ${it.roomNumber} ${it.roomName} [${it.members}]" }.ifBlank { "(なし)" }
        val compactNotes = snapshot.stickyNotes.take(20).joinToString("; ") { "id=${it.id} ${it.author}:${it.content}" }.ifBlank { "(なし)" }
        val compactMemories = snapshot.agentMemories.take(20).joinToString("; ") { "id=${it.id} ${it.memoryKey}=${it.memoryValue}" }.ifBlank { "(なし)" }

        return """
            あなたは旅行プラン編集スクリプト（PlanScript JSON）を書くエンジニアです。
            以下の現在の旅行プランを、依頼内容に沿って変更し、さらに変更結果を検証する assertions も含む有効な JSON 1つだけを `<plan_script>...</plan_script>` で出力してください。

            [依頼内容]
            $userRequest

            [現在のプラン状態]
            - plan: title="${plan?.title.orEmpty()}", destinations="${plan?.destinations.orEmpty()}", days="${plan?.days.orEmpty()}", startDateString="${plan?.startDateString.orEmpty()}", transport="${plan?.transport.orEmpty()}", accommodation="${plan?.accommodation.orEmpty()}", reservationStatus="${plan?.reservationStatus.orEmpty()}", homeLocation="${plan?.homeLocation.orEmpty()}", memo="${plan?.memo.orEmpty()}"
            - budget: transportCost=${budget?.transportCost ?: 0}, accommodationCost=${budget?.accommodationCost ?: 0}, foodCost=${budget?.foodCost ?: 0}, souvenirCost=${budget?.souvenirCost ?: 0}, otherCost=${budget?.otherCost ?: 0}
            - prefs: themeId=${snapshot.prefs.themeId.name}, isDarkMode=${snapshot.prefs.isDarkMode}, appLanguageCode=${snapshot.prefs.appLanguageCode}, aiModel=${snapshot.prefs.aiModel}, shioriCustomTitle="${snapshot.prefs.shioriCustomTitle}"
            - members: $compactMembers
            - rooms: $compactRooms
            - timeline:
            $compactTimeline
            - checklist:
            $compactChecklist
            - food:
            $compactFood
            - wish:
            $compactWish
            - expense:
            $compactExpenses
            - sticky: $compactNotes
            - memory: $compactMemories

            [使用可能な JSON スキーマ]
            {
              "description": "変更内容の簡潔な説明",
              "operations": [
                {
                  "op": "add | update | delete | toggle | clear_day | clear_checked | shift_day_minutes | sort | adjust",
                  "target": "plan | timeline | checklist | food | wish | expense | budget | member | room | sticky | onsen | stamp | chat | memory | prefs",
                  "id": "既存項目のID（update/delete/toggle時に使用可）",
                  "match": "タイトル等の部分一致文字列（idが不明な時）",
                  "day": 1,
                  "time": "10:30",
                  "title": "名前・活動名",
                  "name": "持ち物名など",
                  "text": "チャットや付箋本文",
                  "note": "メモ・詳細",
                  "category": "カテゴリ",
                  "amount": 3500,
                  "role": "役割",
                  "done": true,
                  "deltaMinutes": 30,
                  "delta": 1,
                  "fields": { "任意フィールド名": "値" }
                }
              ],
              "assertions": [
                {
                  "target": "plan | timeline | checklist | food | wish | expense | budget | member | room | sticky | onsen | stamp | chat | memory | prefs",
                  "condition": "count_gte | count_lte | count_eq | exists | not_exists | field_eq | field_contains | total_lte | total_gte",
                  "match": "検証対象の部分一致文字列",
                  "day": 1,
                  "field": "title / transportCost / isDarkMode など",
                  "value": "期待値",
                  "number": 1
                }
              ]
            }
            ※ target="prefs" で変更可能: themeId, isDarkMode, oledBlack, appLanguageCode, aiModel(gemini-helium または gemini-4-hydrogen), aiPersona, aiTemperature, shioriCustomTitle, shioriThemeColor, hydrationTargetMl
            ※ target="plan" で変更可能: title, destinations, year, days, transport, accommodation, reservationStatus, memo, startDateString, homeLocation
            ※ target="budget" で変更可能: transportCost, accommodationCost, foodCost, souvenirCost, otherCost
            ※ target="timeline" の fields: day, time, activity, note, transitNote, latitude, longitude
            ※ 必ず JSON 内にコメントを書かず、有効な JSON のみを `<plan_script>...</plan_script>` で出力してください。
        """.trimIndent()
    }

    /**
     * Executes a script purely against an immutable snapshot, returning full diffs,
     * operation logs, structural warnings, and assertion pass/fail verification.
     */
    fun executeDryRun(snapshot: PlanScriptSnapshot, rawInput: String): PlanScriptDryRunReport {
        val parsed = parseScript(rawInput).getOrElse { ex ->
            return PlanScriptDryRunReport(
                description = "",
                operationLogs = emptyList(),
                diffs = emptyList(),
                assertionResults = emptyList(),
                integrityWarnings = emptyList(),
                errors = listOf(ex.message ?: "JSON解析エラー"),
                sourceSnapshot = snapshot,
                resultSnapshot = snapshot
            )
        }
        return executeDryRun(snapshot, parsed)
    }

    fun executeDryRun(snapshot: PlanScriptSnapshot, doc: PlanScriptDocument): PlanScriptDryRunReport {
        val travelId = snapshot.plan?.id ?: 0
        var plan = snapshot.plan
        val timeline = snapshot.timeline.toMutableList()
        val checklist = snapshot.checklist.toMutableList()
        val foodPlans = snapshot.foodPlans.toMutableList()
        val wishPlaces = snapshot.wishPlaces.toMutableList()
        val expenses = snapshot.expenses.toMutableList()
        var budget = snapshot.budget ?: TravelBudget(travelId = travelId)
        val members = snapshot.members.toMutableList()
        val rooms = snapshot.rooms.toMutableList()
        val stickyNotes = snapshot.stickyNotes.toMutableList()
        val onsenPlans = snapshot.onsenPlans.toMutableList()
        val stamps = snapshot.stamps.toMutableList()
        val chatMessages = snapshot.chatMessages.toMutableList()
        val agentMemories = snapshot.agentMemories.toMutableList()
        var prefs = snapshot.prefs

        var nextTempId = -1
        fun allocId(): Int = nextTempId--

        val logs = mutableListOf<PlanScriptOpLog>()
        val diffs = mutableListOf<PlanScriptDiffEntry>()
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (doc.operations.size > MAX_OPERATIONS) {
            errors.add("安全制限により、1回の実行上限は $MAX_OPERATIONS 操作です（現在: ${doc.operations.size}）。")
            return PlanScriptDryRunReport(
                description = doc.description,
                operationLogs = logs,
                diffs = diffs,
                assertionResults = emptyList(),
                integrityWarnings = warnings,
                errors = errors,
                sourceSnapshot = snapshot,
                resultSnapshot = snapshot
            )
        }

        doc.operations.forEachIndexed { idx, rawOp ->
            val op = rawOp.op.trim().lowercase()
            val target = normalizeTarget(rawOp.target)

            fun ok(msg: String) = logs.add(PlanScriptOpLog(idx + 1, target, op, "OK", msg))
            fun skip(msg: String) = logs.add(PlanScriptOpLog(idx + 1, target, op, "SKIPPED", msg))
            fun fail(msg: String) {
                errors.add("#${idx + 1} [$target.$op] $msg")
                logs.add(PlanScriptOpLog(idx + 1, target, op, "ERROR", msg))
            }

            try {
                when (target) {
                    "plan" -> {
                        val current = plan ?: run {
                            fail("アクティブな旅行プランがありません。")
                            return@forEachIndexed
                        }
                        if (op != "update") {
                            fail("plan で許可される操作は update のみです。")
                            return@forEachIndexed
                        }
                        val beforeSummary = "${current.title} / ${current.destinations} / ${current.days}"
                        val f = rawOp.fields
                        val updated = current.copy(
                            title = f["title"] ?: rawOp.title ?: current.title,
                            destinations = f["destinations"] ?: current.destinations,
                            year = f["year"] ?: current.year,
                            days = f["days"] ?: current.days,
                            transport = f["transport"] ?: current.transport,
                            accommodation = f["accommodation"] ?: current.accommodation,
                            reservationStatus = f["reservationStatus"] ?: current.reservationStatus,
                            memo = f["memo"] ?: rawOp.note ?: current.memo,
                            startDateString = f["startDateString"] ?: current.startDateString,
                            homeLocation = f["homeLocation"] ?: current.homeLocation,
                            updatedAt = platformCurrentTimeMillis()
                        )
                        if (updated.title.isBlank()) {
                            fail("プランの title を空にすることはできません。")
                            return@forEachIndexed
                        }
                        plan = updated
                        val afterSummary = "${updated.title} / ${updated.destinations} / ${updated.days}"
                        diffs.add(PlanScriptDiffEntry("plan", "UPDATE", updated.title, beforeSummary, afterSummary))
                        ok("プラン情報を更新しました。")
                    }

                    "timeline" -> when (op) {
                        "add" -> {
                            val title = (rawOp.title ?: rawOp.name ?: rawOp.fields["activity"] ?: rawOp.fields["title"]).orEmpty().trim()
                            if (title.isBlank()) { fail("activity/title が空です。"); return@forEachIndexed }
                            val day = (rawOp.day ?: rawOp.fields["day"]?.toIntOrNull() ?: 1).coerceIn(1, 30)
                            val time = (rawOp.time ?: rawOp.fields["time"]).orEmpty().trim().ifBlank { "10:00" }
                            val note = (rawOp.note ?: rawOp.fields["note"]).orEmpty().trim()
                            val transitNote = rawOp.fields["transitNote"].orEmpty().trim()
                            val lat = rawOp.fields["latitude"]?.toDoubleOrNull()
                            val lon = rawOp.fields["longitude"]?.toDoubleOrNull()
                            val nextOrder = com.example.domain.TripAnalyticsEngine.nextSortOrderForDay(timeline, day)
                            val item = TimelineItem(
                                id = allocId(),
                                travelId = travelId,
                                day = day,
                                time = time,
                                activity = title,
                                note = note,
                                sortOrder = nextOrder,
                                latitude = lat,
                                longitude = lon,
                                transitNote = transitNote
                            )
                            timeline.add(item)
                            diffs.add(PlanScriptDiffEntry("timeline", "ADD", "Day$day $time $title", "", note))
                            ok("タイムライン追加: Day$day $time $title")
                        }
                        "update" -> {
                            val i = findIndex(timeline, rawOp, { it.id.toString() }, { "${it.activity} ${it.note} ${it.time}" })
                            if (i < 0) { skip("一致するタイムライン項目が見つかりません。"); return@forEachIndexed }
                            val cur = timeline[i]
                            val f = rawOp.fields
                            val nextDay = (rawOp.day ?: f["day"]?.toIntOrNull() ?: cur.day).coerceIn(1, 30)
                            val nextSortOrder = if (nextDay != cur.day) {
                                com.example.domain.TripAnalyticsEngine.nextSortOrderForDay(timeline.filterNot { it === cur }, nextDay)
                            } else {
                                cur.sortOrder
                            }
                            val next = cur.copy(
                                day = nextDay,
                                time = (rawOp.time ?: f["time"] ?: cur.time).trim(),
                                activity = (rawOp.title ?: rawOp.name ?: f["activity"] ?: f["title"] ?: cur.activity).trim(),
                                note = (rawOp.note ?: f["note"] ?: cur.note).trim(),
                                sortOrder = nextSortOrder,
                                transitNote = (f["transitNote"] ?: cur.transitNote).trim(),
                                latitude = f["latitude"]?.toDoubleOrNull() ?: cur.latitude,
                                longitude = f["longitude"]?.toDoubleOrNull() ?: cur.longitude
                            )
                            if (next.activity.isBlank()) { fail("activity を空にできません。"); return@forEachIndexed }
                            timeline[i] = next
                            diffs.add(PlanScriptDiffEntry("timeline", "UPDATE", next.activity, "Day${cur.day} ${cur.time} ${cur.activity}", "Day${next.day} ${next.time} ${next.activity}"))
                            ok("タイムライン更新: ${next.activity}")
                        }
                        "delete" -> {
                            val i = findIndex(timeline, rawOp, { it.id.toString() }, { "${it.activity} ${it.note} ${it.time}" })
                            if (i < 0) { skip("削除対象のタイムライン項目が見つかりません。"); return@forEachIndexed }
                            val removed = timeline.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("timeline", "DELETE", removed.activity, "Day${removed.day} ${removed.time} ${removed.activity}", "(削除)"))
                            ok("タイムライン削除: ${removed.activity}")
                        }
                        "clear_day" -> {
                            val day = (rawOp.day ?: rawOp.fields["day"]?.toIntOrNull() ?: -1)
                            if (day <= 0) { fail("clear_day には有効な day が必要です。"); return@forEachIndexed }
                            val removed = timeline.filter { it.day == day }
                            timeline.removeAll { it.day == day }
                            if (removed.isNotEmpty()) {
                                diffs.add(PlanScriptDiffEntry("timeline", "DELETE", "Day$day の予定を一括削除", "${removed.size}件", "0件"))
                            }
                            ok("Day$day のタイムライン ${removed.size} 件を削除")
                        }
                        "shift_day_minutes" -> {
                            val day = (rawOp.day ?: rawOp.fields["day"]?.toIntOrNull() ?: 1)
                            val delta = rawOp.deltaMinutes ?: rawOp.delta ?: rawOp.fields["deltaMinutes"]?.toIntOrNull() ?: 0
                            var changed = 0
                            timeline.indices.forEach { idxT ->
                                val item = timeline[idxT]
                                if (item.day == day) {
                                    val mins = parseTimeMinutes(item.time)
                                    if (mins != null) {
                                        val nextMins = (mins + delta).coerceIn(0, 23 * 60 + 59)
                                        val nextTime = formatMinutes(nextMins)
                                        if (nextTime != item.time) {
                                            timeline[idxT] = item.copy(time = nextTime)
                                            changed++
                                        }
                                    }
                                }
                            }
                            if (changed > 0) {
                                diffs.add(PlanScriptDiffEntry("timeline", "UPDATE", "Day$day を ${if (delta >= 0) "+" else ""}${delta}分シフト", "${changed}件", "時刻更新済み"))
                            }
                            ok("Day$day の ${changed} 件を ${delta} 分シフト")
                        }
                        "sort" -> {
                            val sorted = com.example.domain.TripAnalyticsEngine.sortTimelineChronologically(timeline)
                            timeline.clear()
                            timeline.addAll(sorted)
                            diffs.add(PlanScriptDiffEntry("timeline", "UPDATE", "タイムラインを時刻順に整列", "", "${sorted.size}件"))
                            ok("タイムラインを時刻順に整列しました。")
                        }
                        else -> fail("未対応の timeline 操作: $op")
                    }

                    "checklist" -> when (op) {
                        "add" -> {
                            val name = (rawOp.name ?: rawOp.title ?: rawOp.fields["name"]).orEmpty().trim()
                            if (name.isBlank()) { fail("name/title が空です。"); return@forEachIndexed }
                            val done = rawOp.done ?: rawOp.fields["isChecked"]?.toBooleanStrictOrNull() ?: false
                            checklist.add(ChecklistItem(id = allocId(), travelId = travelId, name = name, isChecked = done))
                            diffs.add(PlanScriptDiffEntry("checklist", "ADD", name, "", if (done) "完了" else "未完了"))
                            ok("持ち物追加: $name")
                        }
                        "update", "toggle" -> {
                            val i = findIndex(checklist, rawOp, { it.id.toString() }, { it.name })
                            if (i < 0) { skip("一致する持ち物がありません。"); return@forEachIndexed }
                            val cur = checklist[i]
                            val nextDone = when {
                                rawOp.done != null -> rawOp.done
                                rawOp.fields["isChecked"] != null -> rawOp.fields["isChecked"]?.toBooleanStrictOrNull() ?: cur.isChecked
                                op == "toggle" -> !cur.isChecked
                                else -> cur.isChecked
                            }
                            val nextName = (rawOp.name ?: rawOp.title ?: rawOp.fields["name"] ?: cur.name).trim()
                            if (nextName.isBlank()) { fail("name を空にできません。"); return@forEachIndexed }
                            checklist[i] = cur.copy(name = nextName, isChecked = nextDone)
                            diffs.add(PlanScriptDiffEntry("checklist", "UPDATE", nextName, "${cur.name}(${if (cur.isChecked) "済" else "未"})", "$nextName(${if (nextDone) "済" else "未"})"))
                            ok("持ち物更新: $nextName")
                        }
                        "delete" -> {
                            val i = findIndex(checklist, rawOp, { it.id.toString() }, { it.name })
                            if (i < 0) { skip("削除対象の持ち物がありません。"); return@forEachIndexed }
                            val rem = checklist.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("checklist", "DELETE", rem.name, rem.name, "(削除)"))
                            ok("持ち物削除: ${rem.name}")
                        }
                        "clear_checked" -> {
                            val cnt = checklist.count { it.isChecked }
                            checklist.removeAll { it.isChecked }
                            if (cnt > 0) diffs.add(PlanScriptDiffEntry("checklist", "DELETE", "チェック済み持ち物を整理", "${cnt}件", "0件"))
                            ok("チェック済み持ち物 ${cnt} 件を削除")
                        }
                        else -> fail("未対応の checklist 操作: $op")
                    }

                    "food" -> when (op) {
                        "add" -> {
                            val name = (rawOp.title ?: rawOp.name ?: rawOp.fields["restaurantName"]).orEmpty().trim()
                            if (name.isBlank()) { fail("title/name が空です。"); return@forEachIndexed }
                            val day = (rawOp.day ?: rawOp.fields["day"]?.toIntOrNull() ?: 1).coerceIn(1, 30)
                            val meal = (rawOp.category ?: rawOp.fields["mealType"]).orEmpty().ifBlank { "ランチ" }
                            val time = (rawOp.time ?: rawOp.fields["time"]).orEmpty()
                            val cost = (rawOp.amount ?: rawOp.fields["cost"]?.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                            val reserved = rawOp.done ?: rawOp.fields["isReserved"]?.toBooleanStrictOrNull() ?: false
                            val note = (rawOp.note ?: rawOp.fields["note"]).orEmpty()
                            foodPlans.add(
                                FoodPlan(
                                    id = allocId(), travelId = travelId, day = day,
                                    mealType = meal, restaurantName = name, time = time,
                                    isReserved = reserved, note = note, cost = cost
                                )
                            )
                            diffs.add(PlanScriptDiffEntry("food", "ADD", "Day$day $meal $name", "", "¥$cost"))
                            ok("グルメ追加: $name")
                        }
                        "update", "toggle" -> {
                            val i = findIndex(foodPlans, rawOp, { it.id.toString() }, { "${it.restaurantName} ${it.mealType}" })
                            if (i < 0) { skip("一致するグルメ予定がありません。"); return@forEachIndexed }
                            val cur = foodPlans[i]
                            val f = rawOp.fields
                            val nextReserved = when {
                                rawOp.done != null -> rawOp.done
                                f["isReserved"] != null -> f["isReserved"]?.toBooleanStrictOrNull() ?: cur.isReserved
                                op == "toggle" -> !cur.isReserved
                                else -> cur.isReserved
                            }
                            val next = cur.copy(
                                day = (rawOp.day ?: f["day"]?.toIntOrNull() ?: cur.day).coerceIn(1, 30),
                                mealType = rawOp.category ?: f["mealType"] ?: cur.mealType,
                                restaurantName = (rawOp.title ?: rawOp.name ?: f["restaurantName"] ?: cur.restaurantName).trim(),
                                time = rawOp.time ?: f["time"] ?: cur.time,
                                isReserved = nextReserved,
                                note = rawOp.note ?: f["note"] ?: cur.note,
                                cost = (rawOp.amount ?: f["cost"]?.toLongOrNull() ?: cur.cost).coerceAtLeast(0L)
                            )
                            foodPlans[i] = next
                            diffs.add(PlanScriptDiffEntry("food", "UPDATE", next.restaurantName, cur.restaurantName, "予約:${next.isReserved} ¥${next.cost}"))
                            ok("グルメ更新: ${next.restaurantName}")
                        }
                        "delete" -> {
                            val i = findIndex(foodPlans, rawOp, { it.id.toString() }, { "${it.restaurantName} ${it.mealType}" })
                            if (i < 0) { skip("削除対象のグルメ予定がありません。"); return@forEachIndexed }
                            val rem = foodPlans.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("food", "DELETE", rem.restaurantName, rem.restaurantName, "(削除)"))
                            ok("グルメ削除: ${rem.restaurantName}")
                        }
                        else -> fail("未対応の food 操作: $op")
                    }

                    "wish" -> when (op) {
                        "add" -> {
                            val name = (rawOp.title ?: rawOp.name ?: rawOp.fields["name"]).orEmpty().trim()
                            if (name.isBlank()) { fail("title/name が空です。"); return@forEachIndexed }
                            val cat = (rawOp.category ?: rawOp.fields["category"]).orEmpty().ifBlank { "観光" }
                            val area = rawOp.fields["area"].orEmpty()
                            val prio = (rawOp.fields["priority"]?.toIntOrNull() ?: 3).coerceIn(1, 5)
                            val visited = rawOp.done ?: rawOp.fields["isVisited"]?.toBooleanStrictOrNull() ?: false
                            val note = (rawOp.note ?: rawOp.fields["note"]).orEmpty()
                            wishPlaces.add(
                                WishPlace(
                                    id = allocId(), travelId = travelId, name = name,
                                    category = cat, area = area, priority = prio,
                                    isVisited = visited, note = note
                                )
                            )
                            diffs.add(PlanScriptDiffEntry("wish", "ADD", name, "", "$cat $area"))
                            ok("行きたい場所追加: $name")
                        }
                        "update", "toggle" -> {
                            val i = findIndex(wishPlaces, rawOp, { it.id.toString() }, { "${it.name} ${it.area}" })
                            if (i < 0) { skip("一致するスポットがありません。"); return@forEachIndexed }
                            val cur = wishPlaces[i]
                            val f = rawOp.fields
                            val nextVisited = when {
                                rawOp.done != null -> rawOp.done
                                f["isVisited"] != null -> f["isVisited"]?.toBooleanStrictOrNull() ?: cur.isVisited
                                op == "toggle" -> !cur.isVisited
                                else -> cur.isVisited
                            }
                            val next = cur.copy(
                                name = (rawOp.title ?: rawOp.name ?: f["name"] ?: cur.name).trim(),
                                category = rawOp.category ?: f["category"] ?: cur.category,
                                area = f["area"] ?: cur.area,
                                priority = (f["priority"]?.toIntOrNull() ?: cur.priority).coerceIn(1, 5),
                                isVisited = nextVisited,
                                note = rawOp.note ?: f["note"] ?: cur.note
                            )
                            wishPlaces[i] = next
                            diffs.add(PlanScriptDiffEntry("wish", "UPDATE", next.name, cur.name, "訪問済:${next.isVisited}"))
                            ok("行きたい場所更新: ${next.name}")
                        }
                        "delete" -> {
                            val i = findIndex(wishPlaces, rawOp, { it.id.toString() }, { "${it.name} ${it.area}" })
                            if (i < 0) { skip("削除対象のスポットがありません。"); return@forEachIndexed }
                            val rem = wishPlaces.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("wish", "DELETE", rem.name, rem.name, "(削除)"))
                            ok("行きたい場所削除: ${rem.name}")
                        }
                        else -> fail("未対応の wish 操作: $op")
                    }

                    "expense" -> when (op) {
                        "add" -> {
                            val title = (rawOp.title ?: rawOp.name ?: rawOp.fields["title"]).orEmpty().trim()
                            if (title.isBlank()) { fail("title が空です。"); return@forEachIndexed }
                            val amount = rawOp.amount ?: rawOp.fields["amount"]?.toLongOrNull() ?: 0L
                            if (amount < 0L) { fail("amount に負の値は指定できません。"); return@forEachIndexed }
                            val cat = (rawOp.category ?: rawOp.fields["category"]).orEmpty().ifBlank { "飲食" }
                            val paidBy = rawOp.fields["paidByMember"] ?: rawOp.fields["paidBy"] ?: members.firstOrNull()?.name ?: "パパ"
                            val splitFor = rawOp.fields["splitForMembers"] ?: rawOp.fields["splitFor"] ?: "全員"
                            val date = rawOp.fields["date"].orEmpty()
                            expenses.add(
                                ExpenseRecord(
                                    id = allocId(), travelId = travelId, title = title,
                                    amount = amount, paidByMember = paidBy,
                                    splitForMembers = splitFor, category = cat, date = date
                                )
                            )
                            diffs.add(PlanScriptDiffEntry("expense", "ADD", title, "", "¥$amount ($cat)"))
                            ok("出費追加: $title ¥$amount")
                        }
                        "update" -> {
                            val i = findIndex(expenses, rawOp, { it.id.toString() }, { "${it.title} ${it.category}" })
                            if (i < 0) { skip("一致する出費がありません。"); return@forEachIndexed }
                            val cur = expenses[i]
                            val f = rawOp.fields
                            val nextAmount = rawOp.amount ?: f["amount"]?.toLongOrNull() ?: cur.amount
                            if (nextAmount < 0L) { fail("amount に負の値は指定できません。"); return@forEachIndexed }
                            val next = cur.copy(
                                title = (rawOp.title ?: rawOp.name ?: f["title"] ?: cur.title).trim(),
                                amount = nextAmount,
                                category = rawOp.category ?: f["category"] ?: cur.category,
                                paidByMember = f["paidByMember"] ?: f["paidBy"] ?: cur.paidByMember,
                                splitForMembers = f["splitForMembers"] ?: f["splitFor"] ?: cur.splitForMembers,
                                date = f["date"] ?: cur.date
                            )
                            expenses[i] = next
                            diffs.add(PlanScriptDiffEntry("expense", "UPDATE", next.title, "¥${cur.amount}", "¥${next.amount}"))
                            ok("出費更新: ${next.title}")
                        }
                        "delete" -> {
                            val i = findIndex(expenses, rawOp, { it.id.toString() }, { "${it.title} ${it.category}" })
                            if (i < 0) { skip("削除対象の出費がありません。"); return@forEachIndexed }
                            val rem = expenses.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("expense", "DELETE", rem.title, "¥${rem.amount}", "(削除)"))
                            ok("出費削除: ${rem.title}")
                        }
                        else -> fail("未対応の expense 操作: $op")
                    }

                    "budget" -> {
                        if (op != "update") { fail("budget で許可される操作は update のみです。"); return@forEachIndexed }
                        val f = rawOp.fields
                        val beforeTotal = totalBudget(budget)
                        val next = budget.copy(
                            transportCost = (f["transportCost"]?.toLongOrNull() ?: budget.transportCost).coerceAtLeast(0L),
                            accommodationCost = (f["accommodationCost"]?.toLongOrNull() ?: budget.accommodationCost).coerceAtLeast(0L),
                            foodCost = (f["foodCost"]?.toLongOrNull() ?: budget.foodCost).coerceAtLeast(0L),
                            souvenirCost = (f["souvenirCost"]?.toLongOrNull() ?: budget.souvenirCost).coerceAtLeast(0L),
                            otherCost = (f["otherCost"]?.toLongOrNull() ?: budget.otherCost).coerceAtLeast(0L)
                        )
                        budget = next
                        diffs.add(PlanScriptDiffEntry("budget", "UPDATE", "旅行予算", "¥$beforeTotal", "¥${totalBudget(next)}"))
                        ok("予算を更新: ¥${totalBudget(next)}")
                    }

                    "member" -> when (op) {
                        "add" -> {
                            val name = (rawOp.name ?: rawOp.title ?: rawOp.fields["name"]).orEmpty().trim()
                            if (name.isBlank()) { fail("name が空です。"); return@forEachIndexed }
                            val code = (rawOp.id ?: rawOp.fields["code"] ?: "m_${platformCurrentTimeMillis()}_${members.size + 1}").trim()
                            val role = (rawOp.role ?: rawOp.fields["role"]).orEmpty().ifBlank { "メンバー" }
                            val avatar = rawOp.fields["avatar"].orEmpty().ifBlank { "avatar_member" }
                            val color = rawOp.fields["colorHex"].orEmpty().ifBlank { "#3B82F6" }
                            if (members.any { it.code == code }) {
                                skip("メンバー $code は既に存在します。")
                            } else {
                                members.add(Member(code = code, name = name, role = role, avatar = avatar, colorHex = color))
                                diffs.add(PlanScriptDiffEntry("member", "ADD", name, "", role))
                                ok("メンバー追加: $name")
                            }
                        }
                        "update" -> {
                            val i = findIndex(members, rawOp, { it.code }, { "${it.name} ${it.role}" })
                            if (i < 0) { skip("一致するメンバーがいません。"); return@forEachIndexed }
                            val cur = members[i]
                            val next = cur.copy(
                                name = (rawOp.name ?: rawOp.title ?: rawOp.fields["name"] ?: cur.name).trim(),
                                role = rawOp.role ?: rawOp.fields["role"] ?: cur.role,
                                colorHex = rawOp.fields["colorHex"] ?: cur.colorHex
                            )
                            members[i] = next
                            diffs.add(PlanScriptDiffEntry("member", "UPDATE", next.name, "${cur.name}(${cur.role})", "${next.name}(${next.role})"))
                            ok("メンバー更新: ${next.name}")
                        }
                        "delete" -> {
                            val i = findIndex(members, rawOp, { it.code }, { "${it.name} ${it.role}" })
                            if (i < 0) { skip("削除対象のメンバーがいません。"); return@forEachIndexed }
                            val rem = members.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("member", "DELETE", rem.name, rem.name, "(削除)"))
                            ok("メンバー削除: ${rem.name}")
                        }
                        else -> fail("未対応の member 操作: $op")
                    }

                    "room" -> when (op) {
                        "add" -> {
                            val num = (rawOp.fields["roomNumber"] ?: rawOp.id ?: "101").trim()
                            val rName = (rawOp.title ?: rawOp.name ?: rawOp.fields["roomName"]).orEmpty().trim()
                            val rMembers = (rawOp.fields["members"] ?: rawOp.text).orEmpty().trim()
                            val note = (rawOp.note ?: rawOp.fields["note"]).orEmpty().trim()
                            rooms.add(RoomAllocation(id = allocId(), travelId = travelId, roomNumber = num, roomName = rName, members = rMembers, note = note))
                            diffs.add(PlanScriptDiffEntry("room", "ADD", "$num $rName".trim(), "", rMembers))
                            ok("部屋割り追加: $num $rName")
                        }
                        "update" -> {
                            val i = findIndex(rooms, rawOp, { it.id.toString() }, { "${it.roomNumber} ${it.roomName} ${it.members}" })
                            if (i < 0) { skip("一致する部屋割りがありません。"); return@forEachIndexed }
                            val cur = rooms[i]
                            val next = cur.copy(
                                roomNumber = rawOp.fields["roomNumber"] ?: cur.roomNumber,
                                roomName = rawOp.title ?: rawOp.name ?: rawOp.fields["roomName"] ?: cur.roomName,
                                members = rawOp.fields["members"] ?: rawOp.text ?: cur.members,
                                note = rawOp.note ?: rawOp.fields["note"] ?: cur.note
                            )
                            rooms[i] = next
                            diffs.add(PlanScriptDiffEntry("room", "UPDATE", "${next.roomNumber} ${next.roomName}".trim(), cur.members, next.members))
                            ok("部屋割り更新: ${next.roomNumber}")
                        }
                        "delete" -> {
                            val i = findIndex(rooms, rawOp, { it.id.toString() }, { "${it.roomNumber} ${it.roomName} ${it.members}" })
                            if (i < 0) { skip("削除対象の部屋割りがありません。"); return@forEachIndexed }
                            val rem = rooms.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("room", "DELETE", "${rem.roomNumber} ${rem.roomName}".trim(), rem.members, "(削除)"))
                            ok("部屋割り削除: ${rem.roomNumber}")
                        }
                        else -> fail("未対応の room 操作: $op")
                    }

                    "sticky" -> when (op) {
                        "add" -> {
                            val content = (rawOp.text ?: rawOp.note ?: rawOp.title ?: rawOp.fields["content"]).orEmpty().trim()
                            if (content.isBlank()) { fail("text/content が空です。"); return@forEachIndexed }
                            val author = rawOp.fields["author"] ?: members.firstOrNull()?.name ?: "AI"
                            val color = rawOp.fields["colorHex"] ?: "#FEF08A"
                            stickyNotes.add(StickyNote(id = allocId(), travelId = travelId, author = author, content = content, colorHex = color))
                            diffs.add(PlanScriptDiffEntry("sticky", "ADD", content.take(36), "", author))
                            ok("付箋追加: ${content.take(24)}")
                        }
                        "update" -> {
                            val i = findIndex(stickyNotes, rawOp, { it.id.toString() }, { "${it.content} ${it.author}" })
                            if (i < 0) { skip("一致する付箋がありません。"); return@forEachIndexed }
                            val cur = stickyNotes[i]
                            val next = cur.copy(
                                content = (rawOp.text ?: rawOp.note ?: rawOp.fields["content"] ?: cur.content).trim(),
                                author = rawOp.fields["author"] ?: cur.author,
                                colorHex = rawOp.fields["colorHex"] ?: cur.colorHex
                            )
                            stickyNotes[i] = next
                            diffs.add(PlanScriptDiffEntry("sticky", "UPDATE", next.content.take(30), cur.content.take(20), next.content.take(20)))
                            ok("付箋更新")
                        }
                        "delete" -> {
                            val i = findIndex(stickyNotes, rawOp, { it.id.toString() }, { "${it.content} ${it.author}" })
                            if (i < 0) { skip("削除対象の付箋がありません。"); return@forEachIndexed }
                            val rem = stickyNotes.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("sticky", "DELETE", rem.content.take(30), rem.content.take(20), "(削除)"))
                            ok("付箋削除")
                        }
                        else -> fail("未対応の sticky 操作: $op")
                    }

                    "onsen" -> when (op) {
                        "add", "update", "adjust" -> {
                            val memberMatch = (rawOp.id ?: rawOp.match ?: rawOp.fields["memberCode"] ?: rawOp.name).orEmpty().trim()
                            val member = members.firstOrNull {
                                it.code.equals(memberMatch, ignoreCase = true) ||
                                    (memberMatch.isNotBlank() && it.name.contains(memberMatch, ignoreCase = true))
                            } ?: members.firstOrNull()
                            val memberCode = member?.code ?: memberMatch.ifBlank { "main" }
                            val bathType = (rawOp.category ?: rawOp.fields["bathType"]).orEmpty().ifBlank { prefs.customBathTypes.firstOrNull() ?: "内湯" }
                            val delta = rawOp.delta ?: rawOp.fields["delta"]?.toIntOrNull() ?: 1
                            val idxO = onsenPlans.indexOfFirst { it.memberCode == memberCode }
                            val existing = if (idxO >= 0) onsenPlans[idxO] else OnsenPlan(
                                id = allocId(), travelId = travelId, memberCode = memberCode,
                                totalTimes = 0, typeATimes = 0, typeBTimes = 0
                            )
                            val updated = existing.withAdjustedBathCount(bathType, delta, prefs.customBathTypes)
                            if (idxO >= 0) onsenPlans[idxO] = updated else onsenPlans.add(updated)
                            diffs.add(PlanScriptDiffEntry("onsen", if (idxO >= 0) "UPDATE" else "ADD", "$memberCode / $bathType", "${existing.totalTimes}回", "${updated.totalTimes}回"))
                            ok("温泉記録更新: $memberCode $bathType (${if (delta >= 0) "+" else ""}$delta)")
                        }
                        else -> fail("未対応の onsen 操作: $op")
                    }

                    "stamp" -> when (op) {
                        "add" -> {
                            val title = (rawOp.title ?: rawOp.name ?: rawOp.fields["title"]).orEmpty().trim()
                            if (title.isBlank()) { fail("title が空です。"); return@forEachIndexed }
                            val cat = (rawOp.category ?: rawOp.fields["spotCategory"]).orEmpty().ifBlank { "観光地" }
                            val byName = rawOp.fields["stampedByName"] ?: members.firstOrNull()?.name ?: "パパ"
                            val memo = (rawOp.note ?: rawOp.fields["memo"]).orEmpty()
                            stamps.add(TravelStamp(id = allocId(), travelId = travelId, title = title, spotCategory = cat, stampedByName = byName, memo = memo))
                            diffs.add(PlanScriptDiffEntry("stamp", "ADD", title, "", cat))
                            ok("スタンプ追加: $title")
                        }
                        "delete" -> {
                            val i = findIndex(stamps, rawOp, { it.id.toString() }, { it.title })
                            if (i < 0) { skip("削除対象のスタンプがありません。"); return@forEachIndexed }
                            val rem = stamps.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("stamp", "DELETE", rem.title, rem.title, "(削除)"))
                            ok("スタンプ削除: ${rem.title}")
                        }
                        else -> fail("未対応の stamp 操作: $op")
                    }

                    "chat" -> when (op) {
                        "add" -> {
                            val msg = (rawOp.text ?: rawOp.note ?: rawOp.title ?: rawOp.fields["messageText"]).orEmpty().trim()
                            if (msg.isBlank()) { fail("text が空です。"); return@forEachIndexed }
                            val sender = rawOp.fields["sender"] ?: "AIエージェント"
                            chatMessages.add(GroupChatMessage(id = allocId(), travelId = travelId, sender = sender, messageText = msg))
                            diffs.add(PlanScriptDiffEntry("chat", "ADD", msg.take(36), "", sender))
                            ok("チャット投稿: ${msg.take(24)}")
                        }
                        "delete" -> {
                            val i = findIndex(chatMessages, rawOp, { it.id.toString() }, { it.messageText })
                            if (i < 0) { skip("削除対象のチャットがありません。"); return@forEachIndexed }
                            val rem = chatMessages.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("chat", "DELETE", rem.messageText.take(30), rem.messageText.take(20), "(削除)"))
                            ok("チャット削除")
                        }
                        else -> fail("未対応の chat 操作: $op")
                    }

                    "memory" -> when (op) {
                        "add" -> {
                            val key = (rawOp.title ?: rawOp.name ?: rawOp.fields["memoryKey"]).orEmpty().trim()
                            val value = (rawOp.note ?: rawOp.text ?: rawOp.fields["memoryValue"]).orEmpty().trim()
                            if (key.isBlank() || value.isBlank()) { fail("memoryKey(title) と memoryValue(note) が必要です。"); return@forEachIndexed }
                            val cat = (rawOp.category ?: rawOp.fields["category"]).orEmpty().ifBlank { "FAMILY_PREFERENCE" }
                            agentMemories.add(AiAgentMemory(id = allocId(), category = cat, memoryKey = key, memoryValue = value))
                            diffs.add(PlanScriptDiffEntry("memory", "ADD", key, "", value))
                            ok("AI記憶追加: $key")
                        }
                        "delete" -> {
                            val i = findIndex(agentMemories, rawOp, { it.id.toString() }, { "${it.memoryKey} ${it.memoryValue}" })
                            if (i < 0) { skip("削除対象のAI記憶がありません。"); return@forEachIndexed }
                            val rem = agentMemories.removeAt(i)
                            diffs.add(PlanScriptDiffEntry("memory", "DELETE", rem.memoryKey, rem.memoryValue, "(削除)"))
                            ok("AI記憶削除: ${rem.memoryKey}")
                        }
                        else -> fail("未対応の memory 操作: $op")
                    }

                    "prefs" -> {
                        if (op != "update") { fail("prefs で許可される操作は update のみです。"); return@forEachIndexed }
                        val f = rawOp.fields
                        var next = prefs
                        f["themeId"]?.let { raw ->
                            ExpressiveThemeId.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.let {
                                next = next.copy(themeId = it)
                            }
                        }
                        f["isDarkMode"]?.toBooleanStrictOrNull()?.let { next = next.copy(isDarkMode = it) }
                        f["darkMode"]?.toBooleanStrictOrNull()?.let { next = next.copy(isDarkMode = it) }
                        f["oledBlack"]?.toBooleanStrictOrNull()?.let { next = next.copy(oledBlack = it) }
                        f["appLanguageCode"]?.takeIf { it.isNotBlank() }?.let { next = next.copy(appLanguageCode = it) }
                        f["aiModel"]?.takeIf { it.isNotBlank() }?.let { next = next.copy(aiModel = AiPresetsCatalog.normalizeModelName(it)) }
                        f["aiPersona"]?.takeIf { it.isNotBlank() }?.let { next = next.copy(aiPersona = it) }
                        f["aiTemperature"]?.toFloatOrNull()?.let { next = next.copy(aiTemperature = it.coerceIn(0f, 1.3f)) }
                        f["shioriCustomTitle"]?.let { next = next.copy(shioriCustomTitle = it) }
                        f["shioriThemeColor"]?.takeIf { it.startsWith("#") && it.length in 4..9 }?.let { next = next.copy(shioriThemeColor = it) }
                        f["hydrationTargetMl"]?.toIntOrNull()?.let { next = next.copy(hydrationTargetMl = it.coerceIn(200, 10000)) }

                        if (next != prefs) {
                            diffs.add(PlanScriptDiffEntry("prefs", "UPDATE", "アプリ・しおり・AI設定", prefs.aiModel, next.aiModel))
                            prefs = next
                        }
                        ok("設定を更新しました。")
                    }

                    else -> fail("未知のターゲットです: ${rawOp.target}")
                }
            } catch (e: Exception) {
                fail(e.message ?: "実行エラー")
            }
        }

        // Structural integrity checks (automatic safety verification)
        timeline.forEach {
            if (it.time.isNotBlank() && !TIME_HH_MM_REGEX.matches(it.time)) {
                warnings.add("タイムライン「${it.activity}」の時刻形式が HH:mm ではありません (${it.time})")
            }
        }
        val duplicateTimes = timeline.groupBy { it.day to it.time }.filter { it.key.second.isNotBlank() && it.value.size > 1 }
        duplicateTimes.forEach { (dayTime, items) ->
            warnings.add("Day${dayTime.first} ${dayTime.second} に ${items.size} 件の予定が重複しています。")
        }

        val resultSnapshot = PlanScriptSnapshot(
            plan = plan,
            timeline = timeline,
            checklist = checklist,
            foodPlans = foodPlans,
            wishPlaces = wishPlaces,
            expenses = expenses,
            budget = budget,
            members = members,
            rooms = rooms,
            stickyNotes = stickyNotes,
            onsenPlans = onsenPlans,
            stamps = stamps,
            chatMessages = chatMessages,
            agentMemories = agentMemories,
            prefs = prefs
        )

        val assertResults = doc.assertions.take(MAX_ASSERTIONS).map { assertion ->
            evaluateAssertion(resultSnapshot, assertion)
        }
        if (doc.assertions.size > MAX_ASSERTIONS) {
            warnings.add("assertions が上限 ($MAX_ASSERTIONS) を超えたため先頭 $MAX_ASSERTIONS 件のみ検証しました。")
        }

        return PlanScriptDryRunReport(
            description = doc.description,
            operationLogs = logs,
            diffs = diffs,
            assertionResults = assertResults,
            integrityWarnings = warnings,
            errors = errors,
            sourceSnapshot = snapshot,
            resultSnapshot = resultSnapshot
        )
    }

    private fun evaluateAssertion(snapshot: PlanScriptSnapshot, a: PlanScriptAssert): PlanScriptAssertResult {
        val target = normalizeTarget(a.target)
        val cond = a.condition.trim().lowercase()
        val match = a.match?.trim().orEmpty()
        val field = a.field?.trim().orEmpty()
        val expected = a.value?.trim().orEmpty()

        fun countForTarget(): Long = when (target) {
            "timeline" -> snapshot.timeline.count { a.day == null || it.day == a.day }.toLong()
            "checklist" -> snapshot.checklist.count { a.value == null || it.isChecked.toString().equals(a.value, true) }.toLong()
            "food" -> snapshot.foodPlans.count { a.day == null || it.day == a.day }.toLong()
            "wish" -> snapshot.wishPlaces.size.toLong()
            "expense" -> snapshot.expenses.size.toLong()
            "member" -> snapshot.members.size.toLong()
            "room" -> snapshot.rooms.size.toLong()
            "sticky" -> snapshot.stickyNotes.size.toLong()
            "onsen" -> snapshot.onsenPlans.sumOf { it.totalTimes }.toLong()
            "stamp" -> snapshot.stamps.size.toLong()
            "chat" -> snapshot.chatMessages.size.toLong()
            "memory" -> snapshot.agentMemories.size.toLong()
            else -> if (snapshot.plan != null) 1L else 0L
        }

        fun matchesAny(): Boolean {
            if (match.isBlank() && a.id.isNullOrBlank()) return countForTarget() > 0
            return when (target) {
                "timeline" -> snapshot.timeline.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && "${it.activity} ${it.note}".contains(match, true)) }
                "checklist" -> snapshot.checklist.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && it.name.contains(match, true)) }
                "food" -> snapshot.foodPlans.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && it.restaurantName.contains(match, true)) }
                "wish" -> snapshot.wishPlaces.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && it.name.contains(match, true)) }
                "expense" -> snapshot.expenses.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && it.title.contains(match, true)) }
                "member" -> snapshot.members.any { (a.id != null && it.code == a.id) || (match.isNotBlank() && it.name.contains(match, true)) }
                "room" -> snapshot.rooms.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && "${it.roomNumber} ${it.roomName} ${it.members}".contains(match, true)) }
                "sticky" -> snapshot.stickyNotes.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && it.content.contains(match, true)) }
                "stamp" -> snapshot.stamps.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && it.title.contains(match, true)) }
                "chat" -> snapshot.chatMessages.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && it.messageText.contains(match, true)) }
                "memory" -> snapshot.agentMemories.any { (a.id != null && it.id.toString() == a.id) || (match.isNotBlank() && "${it.memoryKey} ${it.memoryValue}".contains(match, true)) }
                else -> false
            }
        }

        fun fieldValue(): String? = when (target) {
            "plan" -> snapshot.plan?.let { p ->
                when (field) {
                    "title" -> p.title
                    "destinations" -> p.destinations
                    "days" -> p.days
                    "transport" -> p.transport
                    "accommodation" -> p.accommodation
                    "reservationStatus" -> p.reservationStatus
                    "startDateString" -> p.startDateString
                    "homeLocation" -> p.homeLocation
                    "memo" -> p.memo
                    else -> null
                }
            }
            "budget" -> snapshot.budget?.let { b ->
                when (field) {
                    "transportCost" -> b.transportCost.toString()
                    "accommodationCost" -> b.accommodationCost.toString()
                    "foodCost" -> b.foodCost.toString()
                    "souvenirCost" -> b.souvenirCost.toString()
                    "otherCost" -> b.otherCost.toString()
                    "total" -> totalBudget(b).toString()
                    else -> null
                }
            }
            "prefs" -> when (field) {
                "themeId" -> snapshot.prefs.themeId.name
                "isDarkMode", "darkMode" -> snapshot.prefs.isDarkMode.toString()
                "aiModel" -> snapshot.prefs.aiModel
                "appLanguageCode" -> snapshot.prefs.appLanguageCode
                "shioriCustomTitle" -> snapshot.prefs.shioriCustomTitle
                else -> null
            }
            else -> null
        }

        val totalForTarget: Long = when (target) {
            "budget" -> snapshot.budget?.let { totalBudget(it) } ?: 0L
            "expense" -> snapshot.expenses.sumOf { it.amount }
            "food" -> snapshot.foodPlans.sumOf { it.cost }
            else -> countForTarget()
        }

        return when (cond) {
            "count_gte" -> {
                val n = a.number ?: expected.toLongOrNull() ?: 1L
                val actual = countForTarget()
                PlanScriptAssertResult(target, cond, actual >= n, "件数 $actual >= $n")
            }
            "count_lte" -> {
                val n = a.number ?: expected.toLongOrNull() ?: 0L
                val actual = countForTarget()
                PlanScriptAssertResult(target, cond, actual <= n, "件数 $actual <= $n")
            }
            "count_eq" -> {
                val n = a.number ?: expected.toLongOrNull() ?: 0L
                val actual = countForTarget()
                PlanScriptAssertResult(target, cond, actual == n, "件数 $actual == $n")
            }
            "exists" -> {
                val ok = matchesAny()
                PlanScriptAssertResult(target, cond, ok, if (ok) "一致項目あり: $match" else "一致項目が見つかりません: $match")
            }
            "not_exists" -> {
                val ok = !matchesAny()
                PlanScriptAssertResult(target, cond, ok, if (ok) "削除/不在を確認: $match" else "項目が残っています: $match")
            }
            "field_eq" -> {
                val actual = fieldValue()
                val ok = actual != null && actual.equals(expected, ignoreCase = true)
                PlanScriptAssertResult(target, cond, ok, "$field: 実際='${actual ?: "(null)"}' / 期待='$expected'")
            }
            "field_contains" -> {
                val actual = fieldValue()
                val ok = actual != null && actual.contains(expected, ignoreCase = true)
                PlanScriptAssertResult(target, cond, ok, "$field: '${actual ?: "(null)"}' に '$expected' を含むか")
            }
            "total_lte" -> {
                val n = a.number ?: expected.toLongOrNull() ?: 0L
                PlanScriptAssertResult(target, cond, totalForTarget <= n, "合計 ¥$totalForTarget <= ¥$n")
            }
            "total_gte" -> {
                val n = a.number ?: expected.toLongOrNull() ?: 0L
                PlanScriptAssertResult(target, cond, totalForTarget >= n, "合計 ¥$totalForTarget >= ¥$n")
            }
            else -> PlanScriptAssertResult(target, cond, false, "未対応の検証条件: $cond")
        }
    }

    private fun normalizeTarget(raw: String): String = when (raw.trim().lowercase()) {
        "plan", "trip", "travelplan" -> "plan"
        "timeline", "itinerary", "schedule" -> "timeline"
        "checklist", "packing", "items" -> "checklist"
        "food", "foods", "meal", "meals", "restaurant" -> "food"
        "wish", "wishes", "wishplace", "wishplaces", "spot" -> "wish"
        "expense", "expenses", "cost" -> "expense"
        "budget" -> "budget"
        "member", "members" -> "member"
        "room", "rooms", "roomallocation" -> "room"
        "sticky", "note", "notes", "stickynote" -> "sticky"
        "onsen", "bath" -> "onsen"
        "stamp", "stamps" -> "stamp"
        "chat", "message", "messages" -> "chat"
        "memory", "memories", "ai_memory" -> "memory"
        "prefs", "preferences", "settings" -> "prefs"
        else -> raw.trim().lowercase()
    }

    private fun <T> findIndex(
        list: List<T>,
        op: PlanScriptOp,
        idOf: (T) -> String,
        textOf: (T) -> String
    ): Int {
        val targetId = op.id?.trim().orEmpty()
        if (targetId.isNotBlank()) {
            val byId = list.indexOfFirst { idOf(it) == targetId }
            if (byId >= 0) return byId
        }
        val query = (op.match ?: op.title ?: op.name ?: op.text).orEmpty().trim()
        if (query.isNotBlank()) {
            return list.indexOfFirst { textOf(it).contains(query, ignoreCase = true) }
        }
        return -1
    }

    private fun totalBudget(b: TravelBudget): Long =
        b.transportCost + b.accommodationCost + b.foodCost + b.souvenirCost + b.otherCost

    private fun parseTimeMinutes(time: String): Int? {
        val m = TIME_HH_MM_REGEX.matchEntire(time.trim()) ?: return null
        val parts = time.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val min = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return h * 60 + min
    }

    private fun formatMinutes(total: Int): String {
        val h = (total / 60).coerceIn(0, 23)
        val m = (total % 60).coerceIn(0, 59)
        return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    }
}
