package com.example.ui.features

import com.example.core.uikit.CodeKeys
import com.example.core.uikit.NumberKeys
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ExpressiveDialogShell
import com.example.core.designsystem.ExpressiveEmptyState
import com.example.core.designsystem.ExpressiveGlassTextField
import com.example.core.designsystem.ExpressiveGradientButton
import com.example.core.designsystem.ExpressiveTonalButton
import com.example.core.designsystem.LiquidGlassCard
import com.example.core.i18n.SaidText as Text
import com.example.core.i18n.said
import com.example.core.platform.platformBase64Decode
import com.example.core.platform.platformCopyToClipboard
import com.example.core.platform.platformCurrentYear
import com.example.core.platform.platformDaysBetweenIsoDate
import com.example.core.platform.platformReadTicket
import com.example.core.platform.platformTicketDots
import com.example.core.platform.rememberPlatformImagePicker
import com.example.data.models.TimelineItem
import com.example.data.models.TravelPlan
import com.example.domain.BookingMail
import com.example.domain.TicketCode
import com.example.domain.TripBookings
import com.example.domain.TripDay
import com.example.ui.state.TravelPlannerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.floor

/** The code of a ticket as sharp as the screen allows, always dark on white: that is what readers expect. */
@Composable
fun TicketCodeImage(raw: String, modifier: Modifier = Modifier) {
    val dots = remember(raw) { TicketCode.parse(raw)?.let(::platformTicketDots) } ?: return
    val lines = dots.height < 10
    val shape = if (lines) 3f else dots.width.toFloat() / dots.height
    val label = said("予約のコード")
    Box(
        modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(20.dp)
            .semantics { contentDescription = label }
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(shape)) {
            // Whole pixels, so that no dot comes out thinner than its neighbour.
            val cell = floor(size.width / dots.width).coerceAtLeast(1f)
            val left = floor((size.width - cell * dots.width) / 2)
            val tall = if (lines) size.height else cell
            for (y in 0 until dots.height) {
                var x = 0
                while (x < dots.width) {
                    if (!dots[x, y]) { x++; continue }
                    val from = x
                    while (x < dots.width && dots[x, y]) x++
                    drawRect(Color.Black, Offset(left + from * cell, y * tall), Size((x - from) * cell, ceil(tall)))
                }
            }
        }
    }
}

/** Number, check-in and code of one booking, for the counter or the gate. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BookingFacts(stop: TimelineItem, large: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (stop.checkIn.isNotBlank()) Text("チェックイン ${stop.checkIn}", style = MaterialTheme.typography.titleMedium)
        if (stop.bookingNo.isNotBlank()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("予約番号", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.Text(
                        stop.bookingNo, fontWeight = FontWeight.Bold,
                        style = if (large) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                        modifier = Modifier.testTag("booking_no")
                    )
                }
                val label = said("予約番号")
                ExpressiveTonalButton(text = "コピー", icon = Icons.Default.ContentCopy, onClick = { platformCopyToClipboard(label, stop.bookingNo) })
            }
        }
        if (stop.ticketCode.isNotBlank()) {
            TicketCodeImage(
                stop.ticketCode,
                Modifier.align(Alignment.CenterHorizontally).then(if (large) Modifier.widthIn(max = 420.dp) else Modifier.width(220.dp)).testTag("booking_code")
            )
        }
    }
}

private fun dayOf(plan: TravelPlan?, timeline: List<TimelineItem>, dateIso: String): Int? {
    plan ?: return null
    val start = platformDaysBetweenIsoDate(plan.startDateString.trim()) ?: return null
    val day = (platformDaysBetweenIsoDate(dateIso) ?: return null) - start + 1
    return day.toInt().takeIf { it in 1..TripDay.length(plan, timeline) }
}

/** Every booking of the trip in one place, and new ones from a mail that is pasted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookingsModal(controller: TravelPlannerController, onDismiss: () -> Unit) {
    val state by controller.uiState.collectAsState()
    var draft by remember { mutableStateOf<TimelineItem?>(null) }
    var pasting by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    val booked = remember(state.timeline) { TripBookings.of(state.timeline) }
    val empty = TimelineItem(travelId = state.activePlan?.id ?: 0, day = 1, time = "", activity = "")

    ExpressiveDialogShell(title = "予約をまとめて見る", subtitle = "予約番号・チェックイン・QR", emoji = "calendar", onDismiss = onDismiss) {
        Column(
            Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()).testTag("bookings"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val editing = draft
            when {
                editing != null -> BookingEditor(
                    controller, editing, hint, onBack = { draft = null },
                    onSave = { controller.saveBooking(it); draft = null }
                )
                pasting -> MailReader(onBack = { pasting = false }) { mail ->
                    val year = state.activePlan?.startDateString?.take(4)?.toIntOrNull() ?: platformCurrentYear()
                    val read = BookingMail.read(mail, year) { dayOf(state.activePlan, state.timeline, it) }
                    if (read == null) {
                        controller.showToast("このメールから予約を読み取れませんでした。手で入れることもできます")
                    } else {
                        val stop = TripBookings.stopFor(read, state.timeline)
                        hint = when {
                            stop != null -> "すでにある予定「${stop.activity}」に付けます"
                            read.dateIso != null && read.day == null -> "メールの日付 ${read.dateIso} は、この旅行の日程の外です。日を確かめてください"
                            read.dateIso == null -> "メールに日付が見つかりません。日を確かめてください"
                            else -> "読み取った内容を確かめて、保存してください"
                        }
                        draft = (stop ?: empty.copy(day = read.day ?: 1, time = read.time, activity = read.title, note = read.note)).let {
                            it.copy(time = it.time.ifBlank { read.time }, bookingNo = read.bookingNo.ifBlank { it.bookingNo }, checkIn = read.checkIn.ifBlank { it.checkIn })
                        }
                        pasting = false
                    }
                }
                else -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveGradientButton(
                            text = "予約メールを貼り付ける", icon = Icons.Default.Mail, onClick = { pasting = true },
                            modifier = Modifier.testTag("booking_paste")
                        )
                        ExpressiveTonalButton(
                            text = "手で入れる", icon = Icons.Default.Add, onClick = { hint = ""; draft = empty },
                            modifier = Modifier.testTag("booking_new")
                        )
                    }
                    if (booked.isEmpty()) {
                        ExpressiveEmptyState(
                            glyph = "calendar", title = said("予約はまだありません"),
                            subtitle = said("宿やお店の予約メールをそのまま貼ると、日付や番号を読み取ります"),
                            actionLabel = said("予約メールを貼り付ける"), onAction = { pasting = true }
                        )
                    }
                    booked.forEach { stop ->
                        LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth().testTag("booking_${stop.id}")) {
                            Text("${stop.day}日目 ${stop.time}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(stop.activity, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            BookingFacts(stop, large = false, Modifier.padding(vertical = 6.dp))
                            ExpressiveTonalButton(text = "直す", icon = Icons.Default.Edit, onClick = { hint = ""; draft = stop })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MailReader(onBack: () -> Unit, onRead: (String) -> Unit) {
    var mail by remember { mutableStateOf("") }
    Text("予約メールの文章を全部コピーして、ここに貼り付けてください", style = MaterialTheme.typography.bodyLarge)
    ExpressiveGlassTextField(
        value = mail, onValueChange = { mail = it }, label = { Text("メールの文章") }, singleLine = false,
        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 280.dp).testTag("booking_mail")
    )
    Text("読み取りはこの端末の中だけで行います。文章はどこにも送りません", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressiveTonalButton(text = "もどる", onClick = onBack)
        ExpressiveGradientButton(text = "読み取る", icon = Icons.Default.Check, enabled = mail.isNotBlank(), onClick = { onRead(mail) }, modifier = Modifier.testTag("booking_read"))
    }
}

@Composable
private fun BookingEditor(controller: TravelPlannerController, start: TimelineItem, hint: String, onBack: () -> Unit, onSave: (TimelineItem) -> Unit) {
    var stop by remember(start) { mutableStateOf(start) }
    var day by remember(start) { mutableStateOf(start.day.toString()) }
    val scope = rememberCoroutineScope()
    val pick = rememberPlatformImagePicker(maxItems = 1, includeBase64 = true) { picked ->
        val picture = picked.firstOrNull()?.base64Data ?: return@rememberPlatformImagePicker
        scope.launch {
            val code = withContext(Dispatchers.Default) { runCatching { platformReadTicket(platformBase64Decode(picture)) }.getOrNull() }
            if (code != null) stop = stop.copy(ticketCode = code.toString())
            else controller.showToast("この画像からコードを読み取れませんでした。コードの所だけを大きく写した画像で試してください")
        }
    }
    if (hint.isNotEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    ExpressiveGlassTextField(
        value = stop.activity, onValueChange = { stop = stop.copy(activity = it) }, label = { Text("宿・お店・乗り物の名前") }, singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("booking_name")
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressiveGlassTextField(
            value = day, onValueChange = { day = it.filter(Char::isDigit).take(2) }, keyboardOptions = NumberKeys, label = { Text("日目") }, singleLine = true, modifier = Modifier.width(90.dp)
        )
        ExpressiveGlassTextField(value = stop.time, onValueChange = { stop = stop.copy(time = it) }, keyboardOptions = NumberKeys, label = { Text("時刻") }, singleLine = true, modifier = Modifier.weight(1f))
        ExpressiveGlassTextField(
            value = stop.checkIn, onValueChange = { stop = stop.copy(checkIn = it) }, keyboardOptions = NumberKeys, label = { Text("チェックイン") }, singleLine = true, modifier = Modifier.weight(1f)
        )
    }
    ExpressiveGlassTextField(
        value = stop.bookingNo, onValueChange = { stop = stop.copy(bookingNo = it) }, keyboardOptions = CodeKeys, label = { Text("予約番号") }, singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("booking_number")
    )
    ExpressiveGlassTextField(value = stop.note, onValueChange = { stop = stop.copy(note = it) }, label = { Text("メモ") }, modifier = Modifier.fillMaxWidth())
    if (stop.ticketCode.isNotBlank()) TicketCodeImage(stop.ticketCode, Modifier.width(220.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressiveTonalButton(
            text = if (stop.ticketCode.isBlank()) "QR・バーコードの画像を選ぶ" else "画像を選び直す", icon = Icons.Default.QrCode2, onClick = pick,
            modifier = Modifier.testTag("booking_pick_code")
        )
        if (stop.ticketCode.isNotBlank()) ExpressiveTonalButton(text = "外す", onClick = { stop = stop.copy(ticketCode = "") })
    }
    Text("画像はコードとして読み取り、いつでもくっきり描き直して表示します", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ExpressiveTonalButton(text = "もどる", onClick = onBack)
        ExpressiveGradientButton(
            text = "保存", icon = Icons.Default.Check, enabled = stop.activity.isNotBlank(),
            onClick = {
                onSave(
                    stop.copy(
                        activity = stop.activity.trim(), note = stop.note.trim(), bookingNo = stop.bookingNo.trim(), checkIn = stop.checkIn.trim(),
                        day = (day.toIntOrNull() ?: 1).coerceIn(1, 99), time = stop.time.trim().ifEmpty { stop.checkIn.trim().ifEmpty { "10:00" } }
                    )
                )
            },
            modifier = Modifier.testTag("booking_save")
        )
    }
}
