package com.example.core.i18n

import com.example.service.CheckInStateCode

data class V70StringPack(
    // Live Progress / Now & Next
    val nowNextTitle: String,
    val nowNextCurrentFmt: String,
    val nowNextUpcomingFmt: String,
    val nowNextCountdownMinFmt: String,
    val nowNextShift15Btn: String,
    val nowNextShift30Btn: String,
    val nowNextShiftDoneFmt: String,
    val nowNextNoSchedule: String,
    // AI Streaming / Structured / OCR
    val aiStreamingBadge: String,
    val aiStructuredPlanBtn: String,
    val aiReceiptScanBtn: String,
    val aiRetryBtn: String,
    val aiErrorBannerTitle: String,
    val aiReceiptPromptHint: String,
    // Drag Itinerary & Map Route
    val dragReorderHint: String,
    val moveUpDesc: String,
    val moveDownDesc: String,
    val moveNextDayBtn: String,
    val resolveCoordsBtn: String,
    val routeLegFmt: String,
    val routeTotalFmt: String,
    val mapZoomInDesc: String,
    val mapZoomOutDesc: String,
    val mapAddToDayBtn: String,
    val mapAddToWishBtn: String,
    val mapRouteTitle: String,
    val mapDetachWindowBtn: String,
    val shioriDetachWindowBtn: String,
    // Real-time Family Check-ins & Alerts & Conflict Merge
    val checkInSectionTitle: String,
    val checkInNoteHint: String,
    val checkInAreaHint: String,
    val checkInSendBtn: String,
    val checkInSafe: String,
    val checkInMoving: String,
    val checkInResting: String,
    val checkInArrived: String,
    val checkInNeedHelp: String,
    val familyAlertsTitle: String,
    val markAlertsReadBtn: String,
    val conflictMergeBothBtn: String,
    val conflictDiffFmt: String,
    // Desktop Multi-Window & File Drop & Tray
    val desktopDragDropHint: String,
    val desktopExportHtmlBtn: String,
    val desktopExportIcsBtn: String,
    val desktopImportFileBtn: String,
    val desktopFileImportedFmt: String,
    val desktopFileExportedFmt: String,
    val desktopUnsupportedFile: String
)

object V70Translations {

    fun checkInLabel(code: CheckInStateCode, lang: AppLanguage): String {
        val p = forLanguage(lang)
        return when (code) {
            CheckInStateCode.SAFE -> p.checkInSafe
            CheckInStateCode.MOVING -> p.checkInMoving
            CheckInStateCode.RESTING -> p.checkInResting
            CheckInStateCode.ARRIVED -> p.checkInArrived
            CheckInStateCode.NEED_HELP -> p.checkInNeedHelp
        }
    }

    fun forLanguage(lang: AppLanguage): V70StringPack = when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> JA
        AppLanguage.EN -> EN
        AppLanguage.ZH_CN -> ZH_CN
        AppLanguage.ZH_TW -> ZH_TW
        AppLanguage.KO -> KO
        AppLanguage.ES -> ES
        AppLanguage.FR -> FR
        AppLanguage.DE -> DE
        AppLanguage.PT -> PT
        AppLanguage.SYSTEM -> JA
    }

    private val JA = V70StringPack(
        nowNextTitle = "Now & Next ライブ進行",
        nowNextCurrentFmt = "進行中: %s (%s)",
        nowNextUpcomingFmt = "次の予定: %s (%s)",
        nowNextCountdownMinFmt = "あと %d 分",
        nowNextShift15Btn = "以降 +15分",
        nowNextShift30Btn = "以降 +30分",
        nowNextShiftDoneFmt = "以降の予定 %d 件を +%d 分シフトしました",
        nowNextNoSchedule = "タイムラインに行程を追加するとリアルタイム進行が表示されます",
        aiStreamingBadge = "ストリーミング応答中...",
        aiStructuredPlanBtn = "JSON工程を一括生成",
        aiReceiptScanBtn = "レシート画像OCR",
        aiRetryBtn = "再試行",
        aiErrorBannerTitle = "AI応答エラー",
        aiReceiptPromptHint = "添付画像からレシート明細・金額・カテゴリを自動解析",
        dragReorderHint = "ドラッグまたは上下ボタンで順番・移動区間を調整できます",
        moveUpDesc = "ひとつ上へ移動",
        moveDownDesc = "ひとつ下へ移動",
        moveNextDayBtn = "翌日へ",
        resolveCoordsBtn = "経路・座標を計測",
        routeLegFmt = "約 %.1f km / 徒歩・移動 約%d分",
        routeTotalFmt = "ルート総延長 約 %.1f km (%d地点連結)",
        mapZoomInDesc = "地図を拡大",
        mapZoomOutDesc = "地図を縮小",
        mapAddToDayBtn = "Day %d 行程へ",
        mapAddToWishBtn = "行きたい場所へ",
        mapRouteTitle = "行程ルート連動ビュー",
        mapDetachWindowBtn = "別ウィンドウ",
        shioriDetachWindowBtn = "別ウィンドウでプレビュー",
        checkInSectionTitle = "家族ライブチェックイン＆通知",
        checkInNoteHint = "ひとこと状況メモ（例: ホーム到着）",
        checkInAreaHint = "エリア名（例: 京都駅八条口）",
        checkInSendBtn = "ステータス送信",
        checkInSafe = "無事・合流OK",
        checkInMoving = "移動中",
        checkInResting = "休憩中",
        checkInArrived = "現地到着",
        checkInNeedHelp = "要連絡・迷子",
        familyAlertsTitle = "家族ライブ通知フィード",
        markAlertsReadBtn = "既読にする",
        conflictMergeBothBtn = "双方をマージ統合",
        conflictDiffFmt = "端末: 行程%d / 持ち物%d / 支出%d ・ クラウド: 行程%d / 持ち物%d / 支出%d",
        desktopDragDropHint = ".json / .ics / 画像ファイルをウィンドウへドロップして取り込み可能",
        desktopExportHtmlBtn = "HTML保存",
        desktopExportIcsBtn = "ICS保存",
        desktopImportFileBtn = "ファイル取込",
        desktopFileImportedFmt = "ファイルを取り込みました: %s",
        desktopFileExportedFmt = "ファイルへ保存しました: %s",
        desktopUnsupportedFile = "未対応の形式です (.json / .ics / 画像に対応)"
    )

    private val EN = V70StringPack(
        nowNextTitle = "Now & Next Live Progress",
        nowNextCurrentFmt = "Now: %s (%s)",
        nowNextUpcomingFmt = "Up Next: %s (%s)",
        nowNextCountdownMinFmt = "in %d min",
        nowNextShift15Btn = "Delay +15m",
        nowNextShift30Btn = "Delay +30m",
        nowNextShiftDoneFmt = "Shifted %d upcoming stop(s) by +%d min",
        nowNextNoSchedule = "Add timeline stops to unlock live countdown & delay shift",
        aiStreamingBadge = "Streaming live tokens...",
        aiStructuredPlanBtn = "Auto-Build JSON Plan",
        aiReceiptScanBtn = "Receipt OCR",
        aiRetryBtn = "Retry",
        aiErrorBannerTitle = "AI Request Error",
        aiReceiptPromptHint = "Extract amount, merchant & category from a receipt photo",
        dragReorderHint = "Drag cards or use arrows to reorder stops and transit legs",
        moveUpDesc = "Move stop up",
        moveDownDesc = "Move stop down",
        moveNextDayBtn = "Next Day",
        resolveCoordsBtn = "Compute Route",
        routeLegFmt = "~%.1f km / ~%d min leg",
        routeTotalFmt = "Route span ~%.1f km (%d mapped stops)",
        mapZoomInDesc = "Zoom in",
        mapZoomOutDesc = "Zoom out",
        mapAddToDayBtn = "Add to Day %d",
        mapAddToWishBtn = "Save Wish Spot",
        mapRouteTitle = "Itinerary Route Overlay",
        mapDetachWindowBtn = "Pop Out Window",
        shioriDetachWindowBtn = "Pop Out Preview",
        checkInSectionTitle = "Family Live Check-Ins & Alerts",
        checkInNoteHint = "Quick status note (e.g. At Gate B)",
        checkInAreaHint = "Area label (e.g. Kyoto Station)",
        checkInSendBtn = "Send Check-In",
        checkInSafe = "Safe",
        checkInMoving = "Moving",
        checkInResting = "Resting",
        checkInArrived = "Arrived",
        checkInNeedHelp = "Need Help",
        familyAlertsTitle = "Family Activity Alerts",
        markAlertsReadBtn = "Mark Read",
        conflictMergeBothBtn = "Merge Both Non-Duplicates",
        conflictDiffFmt = "Local: %d stops / %d packing / %d exp • Cloud: %d / %d / %d",
        desktopDragDropHint = "Drop .json, .ics, or photo files onto this window to import",
        desktopExportHtmlBtn = "Save HTML",
        desktopExportIcsBtn = "Save ICS",
        desktopImportFileBtn = "Import File",
        desktopFileImportedFmt = "Imported file: %s",
        desktopFileExportedFmt = "Saved to: %s",
        desktopUnsupportedFile = "Unsupported file type (supports .json, .ics, images)"
    )

    private val ZH_CN = EN.copy(
        nowNextTitle = "当前与下一站实时进度",
        nowNextCurrentFmt = "进行中: %s (%s)",
        nowNextUpcomingFmt = "下一站: %s (%s)",
        nowNextCountdownMinFmt = "还有 %d 分钟",
        nowNextShift15Btn = "顺延 +15分",
        nowNextShift30Btn = "顺延 +30分",
        nowNextShiftDoneFmt = "已将 %d 项后续行程顺延 +%d 分钟",
        nowNextNoSchedule = "添加行程项目后即可显示实时倒计时",
        aiStreamingBadge = "流式生成中...",
        aiStructuredPlanBtn = "结构化生成行程",
        aiReceiptScanBtn = "小票图片识别",
        aiRetryBtn = "重试",
        aiErrorBannerTitle = "AI 响应错误",
        dragReorderHint = "可拖动卡片或点击箭头调整行程顺序",
        resolveCoordsBtn = "计算路线距离",
        mapAddToDayBtn = "加入第 %d 天",
        mapAddToWishBtn = "加入心愿地",
        mapDetachWindowBtn = "独立窗口",
        checkInSectionTitle = "家庭实时报平安与通知",
        checkInSendBtn = "发送状态",
        checkInSafe = "安全",
        checkInMoving = "移动中",
        checkInResting = "休息中",
        checkInArrived = "已到达",
        checkInNeedHelp = "需协助",
        familyAlertsTitle = "家庭实时动态",
        markAlertsReadBtn = "全部已读",
        conflictMergeBothBtn = "智能合并双方更改",
        desktopDragDropHint = "支持将 .json / .ics / 图片拖入窗口直接导入"
    )

    private val ZH_TW = EN.copy(
        nowNextTitle = "目前與下一站即時進度",
        nowNextCurrentFmt = "進行中: %s (%s)",
        nowNextUpcomingFmt = "下一站: %s (%s)",
        nowNextCountdownMinFmt = "還有 %d 分鐘",
        nowNextShift15Btn = "順延 +15分",
        nowNextShift30Btn = "順延 +30分",
        nowNextShiftDoneFmt = "已將 %d 項後續行程順延 +%d 分鐘",
        nowNextNoSchedule = "新增行程項目後即可顯示即時倒數",
        aiStreamingBadge = "串流生成中...",
        aiStructuredPlanBtn = "結構化產生行程",
        aiReceiptScanBtn = "收據圖片辨識",
        aiRetryBtn = "重試",
        aiErrorBannerTitle = "AI 回應錯誤",
        dragReorderHint = "可拖曳卡片或使用箭頭調整行程順序",
        resolveCoordsBtn = "計算路線距離",
        mapAddToDayBtn = "加入第 %d 天",
        mapAddToWishBtn = "加入願望清單",
        mapDetachWindowBtn = "獨立視窗",
        checkInSectionTitle = "家庭即時報平安與通知",
        checkInSendBtn = "傳送狀態",
        checkInSafe = "安全",
        checkInMoving = "移動中",
        checkInResting = "休息中",
        checkInArrived = "已抵達",
        checkInNeedHelp = "需要協助",
        familyAlertsTitle = "家庭即時動態",
        markAlertsReadBtn = "標為已讀",
        conflictMergeBothBtn = "智慧合併雙方變更",
        desktopDragDropHint = "可將 .json / .ics / 圖片拖曳至此視窗匯入"
    )

    private val KO = EN.copy(
        nowNextTitle = "현재 & 다음 일정 실시간",
        nowNextCurrentFmt = "진행 중: %s (%s)",
        nowNextUpcomingFmt = "다음 일정: %s (%s)",
        nowNextCountdownMinFmt = "%d분 남음",
        nowNextShift15Btn = "이후 +15분",
        nowNextShift30Btn = "이후 +30분",
        nowNextShiftDoneFmt = "이후 일정 %d건을 +%d분 미뤘습니다",
        aiStreamingBadge = "실시간 응답 스트리밍 중...",
        aiStructuredPlanBtn = "구조화 일정 자동 생성",
        aiReceiptScanBtn = "영수증 OCR 스캔",
        aiRetryBtn = "다시 시도",
        aiErrorBannerTitle = "AI 응답 오류",
        dragReorderHint = "카드를 드래그하거나 화살표로 순서를 변경할 수 있습니다",
        resolveCoordsBtn = "경로 거리 계산",
        mapAddToDayBtn = "Day %d 일정 추가",
        mapAddToWishBtn = "위시 장소 추가",
        mapDetachWindowBtn = "새 창 열기",
        checkInSectionTitle = "가족 실시간 체크인 & 알림",
        checkInSendBtn = "상태 전송",
        checkInSafe = "안전",
        checkInMoving = "이동 중",
        checkInResting = "휴식 중",
        checkInArrived = "도착",
        checkInNeedHelp = "도움 필요",
        familyAlertsTitle = "가족 활동 알림",
        markAlertsReadBtn = "읽음 처리",
        conflictMergeBothBtn = "양쪽 변경 병합",
        desktopDragDropHint = ".json / .ics / 이미지 파일을 창으로 끌어다 놓아 가져오기"
    )

    private val ES = EN.copy(
        nowNextTitle = "Progreso en vivo Ahora y Siguiente",
        nowNextShift15Btn = "Retrasar +15m",
        nowNextShift30Btn = "Retrasar +30m",
        aiStreamingBadge = "Transmitiendo respuesta en vivo...",
        aiStructuredPlanBtn = "Generar plan JSON",
        aiReceiptScanBtn = "OCR de recibo",
        aiRetryBtn = "Reintentar",
        resolveCoordsBtn = "Calcular ruta",
        mapAddToDayBtn = "Añadir al Día %d",
        mapAddToWishBtn = "Guardar lugar",
        mapDetachWindowBtn = "Ventana aparte",
        checkInSectionTitle = "Check-in familiar en vivo",
        checkInSendBtn = "Enviar estado",
        checkInSafe = "Seguro",
        checkInMoving = "En camino",
        checkInResting = "Descansando",
        checkInArrived = "Llegó",
        checkInNeedHelp = "Ayuda",
        conflictMergeBothBtn = "Combinar ambos cambios"
    )

    private val FR = EN.copy(
        nowNextTitle = "Suivi en direct Maintenant & Suivant",
        nowNextShift15Btn = "Décaler +15m",
        nowNextShift30Btn = "Décaler +30m",
        aiStreamingBadge = "Réponse en direct...",
        aiStructuredPlanBtn = "Plan JSON auto",
        aiReceiptScanBtn = "OCR reçu",
        aiRetryBtn = "Réessayer",
        resolveCoordsBtn = "Calculer itinéraire",
        mapAddToDayBtn = "Ajouter au Jour %d",
        mapAddToWishBtn = "Enregistrer le lieu",
        mapDetachWindowBtn = "Fenêtre séparée",
        checkInSectionTitle = "Statuts famille en direct",
        checkInSendBtn = "Envoyer statut",
        checkInSafe = "En sécurité",
        checkInMoving = "En trajet",
        checkInResting = "En pause",
        checkInArrived = "Arrivé",
        checkInNeedHelp = "Aide requise",
        conflictMergeBothBtn = "Fusionner les deux"
    )

    private val DE = EN.copy(
        nowNextTitle = "Live-Fortschritt Jetzt & Nächster Halt",
        nowNextShift15Btn = "Später +15m",
        nowNextShift30Btn = "Später +30m",
        aiStreamingBadge = "Live-Antwort wird gestreamt...",
        aiStructuredPlanBtn = "JSON-Plan erstellen",
        aiReceiptScanBtn = "Beleg-OCR",
        aiRetryBtn = "Erneut",
        resolveCoordsBtn = "Route berechnen",
        mapAddToDayBtn = "Zu Tag %d",
        mapAddToWishBtn = "Merkliste",
        mapDetachWindowBtn = "Eigenes Fenster",
        checkInSectionTitle = "Familien-Check-in & Alarme",
        checkInSendBtn = "Status senden",
        checkInSafe = "Sicher",
        checkInMoving = "Unterwegs",
        checkInResting = "Pause",
        checkInArrived = "Angekommen",
        checkInNeedHelp = "Hilfe nötig",
        conflictMergeBothBtn = "Beide zusammenführen"
    )

    private val PT = EN.copy(
        nowNextTitle = "Progresso ao vivo Agora e Próximo",
        nowNextShift15Btn = "Atrasar +15m",
        nowNextShift30Btn = "Atrasar +30m",
        aiStreamingBadge = "Transmitindo resposta ao vivo...",
        aiStructuredPlanBtn = "Gerar plano JSON",
        aiReceiptScanBtn = "OCR de recibo",
        aiRetryBtn = "Tentar novamente",
        resolveCoordsBtn = "Calcular rota",
        mapAddToDayBtn = "Adicionar ao Dia %d",
        mapAddToWishBtn = "Salvar local",
        mapDetachWindowBtn = "Nova janela",
        checkInSectionTitle = "Check-in familiar ao vivo",
        checkInSendBtn = "Enviar status",
        checkInSafe = "Seguro",
        checkInMoving = "Em trânsito",
        checkInResting = "Descansando",
        checkInArrived = "Chegou",
        checkInNeedHelp = "Precisa de ajuda",
        conflictMergeBothBtn = "Mesclar ambas alterações"
    )
}
