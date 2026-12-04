package com.example.core.i18n

import com.example.core.foundation.DiagnosticCategory
import java.util.Locale

fun AppStrings.bcp47Locale(): Locale {
    val eff = AppLanguage.resolveEffective(language)
    val tag = eff.bcp47Tag.ifBlank { Locale.getDefault().toLanguageTag() }
    return Locale.forLanguageTag(tag)
}

fun AppStrings.localizeChecklistPreset(raw: String): String = when (raw.trim()) {
    "基本セット" -> itinerary.presetBasic
    "乳幼児" -> itinerary.presetInfant
    "温泉" -> itinerary.presetOnsen
    "花火・夏" -> itinerary.presetSummer
    else -> raw
}

fun AppStrings.localizeInviteStatus(raw: String): String {
    val eff = AppLanguage.resolveEffective(language)
    if (eff == AppLanguage.JA) return raw
    return when (raw.trim()) {
        "招待中" -> services.defaultInvitePending
        "参加確定" -> services.defaultInviteJoined
        else -> raw
    }
}

fun AppStrings.localizeInvitePermission(raw: String): String {
    val eff = AppLanguage.resolveEffective(language)
    if (eff == AppLanguage.JA) return raw
    return when (raw.trim()) {
        "編集可", "編集可能" -> when (eff) {
            AppLanguage.EN -> "Can Edit"; AppLanguage.ZH_CN -> "可编辑"; AppLanguage.ZH_TW -> "可編輯"; AppLanguage.KO -> "편집 가능"
            AppLanguage.ES -> "Puede editar"; AppLanguage.FR -> "Modification"; AppLanguage.DE -> "Bearbeitbar"; else -> "Pode editar"
        }
        "閲覧のみ" -> when (eff) {
            AppLanguage.EN -> "View Only"; AppLanguage.ZH_CN -> "仅查看"; AppLanguage.ZH_TW -> "僅檢視"; AppLanguage.KO -> "보기 전용"
            AppLanguage.ES -> "Solo lectura"; AppLanguage.FR -> "Lecture seule"; AppLanguage.DE -> "Nur Lesen"; else -> "Somente leitura"
        }
        "管理者" -> when (eff) {
            AppLanguage.EN -> "Admin"; AppLanguage.ZH_CN -> "管理员"; AppLanguage.ZH_TW -> "管理員"; AppLanguage.KO -> "관리자"
            AppLanguage.ES -> "Admin"; AppLanguage.FR -> "Admin"; AppLanguage.DE -> "Admin"; else -> "Admin"
        }
        else -> raw
    }
}

fun AppStrings.localizeDiagnosticCategory(category: DiagnosticCategory): String {
    val eff = AppLanguage.resolveEffective(language)
    if (eff == AppLanguage.JA) return category.label
    return when (category) {
        DiagnosticCategory.SYNC -> collab.subTabShare
        DiagnosticCategory.API -> "API"
        DiagnosticCategory.AI -> "AI"
        DiagnosticCategory.SHIORI -> when (eff) {
            AppLanguage.EN -> "Booklet"; AppLanguage.ZH_CN -> "手册"; AppLanguage.ZH_TW -> "手冊"; AppLanguage.KO -> "가이드북"
            AppLanguage.ES -> "Folleto"; AppLanguage.FR -> "Carnet"; AppLanguage.DE -> "Heft"; else -> "Livreto"
        }
        DiagnosticCategory.SYSTEM -> when (eff) {
            AppLanguage.EN -> "System"; AppLanguage.ZH_CN -> "系统"; AppLanguage.ZH_TW -> "系統"; AppLanguage.KO -> "시스템"
            AppLanguage.ES -> "Sistema"; AppLanguage.FR -> "Système"; AppLanguage.DE -> "System"; else -> "Sistema"
        }
    }
}

fun AppStrings.localizeAiProposalType(type: String): String {
    return when (type.trim().uppercase()) {
        "ADD_TIMELINE" -> searchTypeTimelineSafe()
        "ADD_CHECKLIST" -> extra.searchTypeChecklist
        "ADD_FOOD" -> extra.searchTypeFood
        "ADD_WISH" -> extra.searchTypeWish
        "ADD_EXPENSE" -> extra.searchTypeExpense
        "SAVE_MEMORY" -> aiMemoryTitle
        else -> type
    }
}

private fun AppStrings.searchTypeTimelineSafe(): String = extra.searchTypeTimeline

fun AppStrings.localizeCrowdSpotCategory(raw: String): String {
    val eff = AppLanguage.resolveEffective(language)
    if (eff == AppLanguage.JA) return raw
    return when (raw.trim()) {
        "救護・医療" -> when (eff) {
            AppLanguage.EN -> "First Aid"; AppLanguage.ZH_CN -> "医疗救助"; AppLanguage.ZH_TW -> "醫療救護"; AppLanguage.KO -> "구호·의료"
            AppLanguage.ES -> "Primeros auxilios"; AppLanguage.FR -> "Secours"; AppLanguage.DE -> "Erste Hilfe"; else -> "Primeiros socorros"
        }
        "交番・案内" -> when (eff) {
            AppLanguage.EN -> "Info / Police"; AppLanguage.ZH_CN -> "警务与咨询"; AppLanguage.ZH_TW -> "警務與諮詢"; AppLanguage.KO -> "안내·파출소"
            AppLanguage.ES -> "Policía / Info"; AppLanguage.FR -> "Police / Info"; AppLanguage.DE -> "Polizei / Info"; else -> "Polícia / Info"
        }
        "授乳・休憩" -> when (eff) {
            AppLanguage.EN -> "Nursing / Rest"; AppLanguage.ZH_CN -> "母婴室与休息"; AppLanguage.ZH_TW -> "哺乳室與休息"; AppLanguage.KO -> "수유실·휴식"
            AppLanguage.ES -> "Lactancia / Descanso"; AppLanguage.FR -> "Allaitement / Repos"; AppLanguage.DE -> "Stillraum / Pause"; else -> "Fraldário / Pausa"
        }
        "迷子集合", "集合地点" -> when (eff) {
            AppLanguage.EN -> "Meetup Point"; AppLanguage.ZH_CN -> "走失集合点"; AppLanguage.ZH_TW -> "走失會合點"; AppLanguage.KO -> "미아 집결지"
            AppLanguage.ES -> "Punto encuentro"; AppLanguage.FR -> "Point rencontre"; AppLanguage.DE -> "Treffpunkt"; else -> "Ponto encontro"
        }
        "カスタム" -> extra.modalCrowdCustomCategoryLabel
        else -> raw
    }
}

fun AppStrings.localizeOsmCategory(raw: String): String {
    val eff = AppLanguage.resolveEffective(language)
    if (eff == AppLanguage.JA) {
        return when (raw.trim().lowercase()) {
            "restaurant" -> "レストラン"
            "cafe" -> "カフェ"
            "fast_food" -> "ファストフード"
            "toilets" -> "トイレ"
            "pharmacy" -> "薬局"
            "clinic" -> "クリニック"
            "hospital" -> "病院"
            "attraction" -> "観光名所"
            "museum" -> "博物館・美術館"
            "viewpoint" -> "展望スポット"
            "theme_park" -> "テーマパーク"
            "hotel" -> "ホテル・宿"
            else -> raw
        }
    }
    return when (raw.trim().lowercase()) {
        "restaurant" -> when (eff) {
            AppLanguage.EN -> "Restaurant"; AppLanguage.ZH_CN -> "餐厅"; AppLanguage.ZH_TW -> "餐廳"; AppLanguage.KO -> "레스토랑"
            AppLanguage.ES -> "Restaurante"; AppLanguage.FR -> "Restaurant"; AppLanguage.DE -> "Restaurant"; else -> "Restaurante"
        }
        "cafe" -> when (eff) {
            AppLanguage.EN -> "Cafe"; AppLanguage.ZH_CN -> "咖啡馆"; AppLanguage.ZH_TW -> "咖啡廳"; AppLanguage.KO -> "카페"
            AppLanguage.ES -> "Cafetería"; AppLanguage.FR -> "Café"; AppLanguage.DE -> "Café"; else -> "Café"
        }
        "fast_food" -> when (eff) {
            AppLanguage.EN -> "Fast Food"; AppLanguage.ZH_CN -> "快餐"; AppLanguage.ZH_TW -> "速食"; AppLanguage.KO -> "패스트푸드"
            AppLanguage.ES -> "Comida rápida"; AppLanguage.FR -> "Restauration rapide"; AppLanguage.DE -> "Schnellrestaurant"; else -> "Lanchonete"
        }
        "toilets" -> when (eff) {
            AppLanguage.EN -> "Restroom"; AppLanguage.ZH_CN -> "洗手间"; AppLanguage.ZH_TW -> "洗手間"; AppLanguage.KO -> "화장실"
            AppLanguage.ES -> "Baños"; AppLanguage.FR -> "Toilettes"; AppLanguage.DE -> "WC"; else -> "Banheiros"
        }
        "pharmacy" -> when (eff) {
            AppLanguage.EN -> "Pharmacy"; AppLanguage.ZH_CN -> "药房"; AppLanguage.ZH_TW -> "藥局"; AppLanguage.KO -> "약국"
            AppLanguage.ES -> "Farmacia"; AppLanguage.FR -> "Pharmacie"; AppLanguage.DE -> "Apotheke"; else -> "Farmácia"
        }
        "clinic", "hospital" -> when (eff) {
            AppLanguage.EN -> "Medical"; AppLanguage.ZH_CN -> "医疗机构"; AppLanguage.ZH_TW -> "醫療診所"; AppLanguage.KO -> "병원·의원"
            AppLanguage.ES -> "Clínica"; AppLanguage.FR -> "Clinique"; AppLanguage.DE -> "Klinik"; else -> "Clínica"
        }
        "attraction", "スポット" -> when (eff) {
            AppLanguage.EN -> "Attraction"; AppLanguage.ZH_CN -> "景点"; AppLanguage.ZH_TW -> "景點"; AppLanguage.KO -> "명소"
            AppLanguage.ES -> "Atracción"; AppLanguage.FR -> "Attraction"; AppLanguage.DE -> "Sehenswürdigkeit"; else -> "Atração"
        }
        "museum" -> when (eff) {
            AppLanguage.EN -> "Museum"; AppLanguage.ZH_CN -> "博物馆"; AppLanguage.ZH_TW -> "博物館"; AppLanguage.KO -> "박물관"
            AppLanguage.ES -> "Museo"; AppLanguage.FR -> "Musée"; AppLanguage.DE -> "Museum"; else -> "Museu"
        }
        "viewpoint" -> when (eff) {
            AppLanguage.EN -> "Viewpoint"; AppLanguage.ZH_CN -> "观景台"; AppLanguage.ZH_TW -> "觀景台"; AppLanguage.KO -> "전망대"
            AppLanguage.ES -> "Mirador"; AppLanguage.FR -> "Belvédère"; AppLanguage.DE -> "Aussichtspunkt"; else -> "Mirante"
        }
        "theme_park" -> when (eff) {
            AppLanguage.EN -> "Theme Park"; AppLanguage.ZH_CN -> "主题乐园"; AppLanguage.ZH_TW -> "主題樂園"; AppLanguage.KO -> "테마파크"
            AppLanguage.ES -> "Parque temático"; AppLanguage.FR -> "Parc d'attractions"; AppLanguage.DE -> "Freizeitpark"; else -> "Parque temático"
        }
        "hotel" -> when (eff) {
            AppLanguage.EN -> "Hotel"; AppLanguage.ZH_CN -> "酒店"; AppLanguage.ZH_TW -> "飯店"; AppLanguage.KO -> "호텔"
            AppLanguage.ES -> "Hotel"; AppLanguage.FR -> "Hôtel"; AppLanguage.DE -> "Hotel"; else -> "Hotel"
        }
        else -> raw
    }
}

fun AppStrings.localizedArcadeThemes(): List<String> = listOf(
    toolsGames.gameTabDice,
    toolsGames.gameTabQuiz,
    toolsGames.gameTabBedwars,
    extra.modalGamesTabSlidePuzzle,
    extra.modalGamesTabSugoroku,
    extra.modalGamesTabMaze
)

object V61Translations {
    private fun pick(
        lang: AppLanguage,
        ja: String,
        en: String,
        zhCn: String,
        zhTw: String,
        ko: String,
        es: String,
        fr: String,
        de: String,
        pt: String
    ): String = when (AppLanguage.resolveEffective(lang)) {
        AppLanguage.JA -> ja
        AppLanguage.EN -> en
        AppLanguage.ZH_CN -> zhCn
        AppLanguage.ZH_TW -> zhTw
        AppLanguage.KO -> ko
        AppLanguage.ES -> es
        AppLanguage.FR -> fr
        AppLanguage.DE -> de
        AppLanguage.PT -> pt
        AppLanguage.SYSTEM -> en
    }

    fun shizukuFullTuneUpBtn(lang: AppLanguage): String = pick(
        lang,
        ja = "1タップ完全最適化 (権限+Doze+Active+ART)",
        en = "1-Tap Full Tune-Up (Perms+Doze+Active+ART)",
        zhCn = "一键全套优化 (权限+省电白名单+Active+ART)",
        zhTw = "一鍵全套最佳化 (權限+省電白名單+Active+ART)",
        ko = "원탭 전체 최적화 (권한+Doze+Active+ART)",
        es = "Optimización 1 toque (Permisos+Doze+Active+ART)",
        fr = "Optimisation 1 clic (Droits+Doze+Active+ART)",
        de = "1-Klick-Volloptimierung (Rechte+Doze+Active+ART)",
        pt = "Otimização 1 toque (Permissões+Doze+Active+ART)"
    )

    fun shizukuTuneUpNeeded(lang: AppLanguage): String = pick(
        lang,
        ja = "1タップ完全最適化を実行するにはShizuku接続が必要です",
        en = "Shizuku connection is required to run 1-Tap Full Tune-Up",
        zhCn = "需要连接 Shizuku 才能运行一键全套优化",
        zhTw = "需要連線 Shizuku 才能執行一鍵全套最佳化",
        ko = "원탭 전체 최적화를 실행하려면 Shizuku 연결이 필요합니다",
        es = "Se requiere conexión Shizuku para la optimización en 1 toque",
        fr = "Connexion Shizuku requise pour l'optimisation en 1 clic",
        de = "Shizuku-Verbindung für 1-Klick-Volloptimierung erforderlich",
        pt = "Conexão Shizuku necessária para otimização em 1 toque"
    )

    fun shizukuTuneUpSummaryFmt(lang: AppLanguage): String = pick(
        lang,
        ja = "完全最適化完了: 権限 %d/%d ｜ Doze=%s ｜ Bucket=%s ｜ ART=%s",
        en = "Full Tune-Up done: Perms %d/%d | Doze=%s | Bucket=%s | ART=%s",
        zhCn = "全套优化完成: 权限 %d/%d | Doze=%s | Bucket=%s | ART=%s",
        zhTw = "全套最佳化完成: 權限 %d/%d | Doze=%s | Bucket=%s | ART=%s",
        ko = "전체 최적화 완료: 권한 %d/%d | Doze=%s | Bucket=%s | ART=%s",
        es = "Optimización completa: Permisos %d/%d | Doze=%s | Bucket=%s | ART=%s",
        fr = "Optimisation terminée : Droits %d/%d | Doze=%s | Bucket=%s | ART=%s",
        de = "Volloptimierung fertig: Rechte %d/%d | Doze=%s | Bucket=%s | ART=%s",
        pt = "Otimização concluída: Permissões %d/%d | Doze=%s | Bucket=%s | ART=%s"
    )

    fun apkInsufficientStorageFmt(lang: AppLanguage): String = pick(
        lang,
        ja = "端末の空き容量が不足しています（必要: 約%dMB / 空き: %dMB）",
        en = "Not enough free storage (required: ~%d MB / free: %d MB)",
        zhCn = "设备可用存储空间不足（需要: 约%d MB / 可用: %d MB）",
        zhTw = "裝置可用儲存空間不足（需要: 約%d MB / 可用: %d MB）",
        ko = "기기 저장 공간이 부족합니다 (필요: 약 %dMB / 여유: %dMB)",
        es = "Espacio insuficiente (necesario: ~%d MB / libre: %d MB)",
        fr = "Espace libre insuffisant (requis : ~%d Mo / libre : %d Mo)",
        de = "Zu wenig Speicherplatz (benötigt: ~%d MB / frei: %d MB)",
        pt = "Espaço livre insuficiente (necessário: ~%d MB / livre: %d MB)"
    )

    fun progressStripTitle(lang: AppLanguage): String = pick(
        lang,
        ja = "v6.1 旅行準備パルス",
        en = "v6.1 Trip Readiness Pulse",
        zhCn = "v6.1 出行准备脉冲",
        zhTw = "v6.1 行程準備脈衝",
        ko = "v6.1 여행 준비 펄스",
        es = "Pulso de preparación v6.1",
        fr = "Préparation voyage v6.1",
        de = "v6.1 Reisebereitschaft",
        pt = "Pulso de preparo v6.1"
    )

    fun progressStripPackingFmt(lang: AppLanguage): String = pick(
        lang,
        ja = "パッキング %d/%d (%d%%) ｜ 未解消アラート %d件",
        en = "Packing %d/%d (%d%%) | Alerts: %d",
        zhCn = "行李清单 %d/%d (%d%%) | 提示: %d",
        zhTw = "行李清單 %d/%d (%d%%) | 提醒: %d",
        ko = "짐 챙기기 %d/%d (%d%%) | 알림: %d",
        es = "Equipaje %d/%d (%d%%) | Alertas: %d",
        fr = "Bagages %d/%d (%d%%) | Alertes : %d",
        de = "Packliste %d/%d (%d%%) | Hinweise: %d",
        pt = "Bagagem %d/%d (%d%%) | Alertas: %d"
    )

    fun progressStripAiFixBtn(lang: AppLanguage): String = pick(
        lang,
        ja = "AI自動改善",
        en = "AI Quick Fix",
        zhCn = "AI 一键优化",
        zhTw = "AI 一鍵最佳化",
        ko = "AI 자동 개선",
        es = "Mejora IA",
        fr = "Optimiser IA",
        de = "KI-Optimierung",
        pt = "Otimizar IA"
    )

    fun aiQuickFixPrompt(lang: AppLanguage, tripTitle: String, score: Int, alertsSummary: String): String = pick(
        lang,
        ja = "旅行「$tripTitle」（準備度 $score/100）を改善するため、不足している予定・持ち物・注意点を具体的に提案し、必要に応じて <db_actions> も出力してください。現在のアラート: $alertsSummary",
        en = "Improve trip \"$tripTitle\" (readiness $score/100). Suggest concrete missing schedule items, packing essentials, and budget tips, including <db_actions> where helpful. Current alerts: $alertsSummary",
        zhCn = "请优化行程“$tripTitle”（准备度 $score/100），补充缺失的日程、必带物品与预算建议，并在合适时输出 <db_actions>。当前提示：$alertsSummary",
        zhTw = "請最佳化行程「$tripTitle」（準備度 $score/100），補充缺少的行程、必帶物品與預算建議，並在合適時輸出 <db_actions>。目前提醒：$alertsSummary",
        ko = "여행 \"$tripTitle\"(준비도 $score/100)을 개선할 수 있도록 부족한 일정·준비물·예산 팁을 제안하고 필요하면 <db_actions>를 포함해 주세요. 현재 알림: $alertsSummary",
        es = "Mejora el viaje \"$tripTitle\" (preparación $score/100). Sugiere actividades, equipaje y consejos de presupuesto, incluyendo <db_actions> si ayuda. Alertas: $alertsSummary",
        fr = "Améliore le voyage \"$tripTitle\" (préparation $score/100). Propose étapes, bagages et conseils budget avec <db_actions> si utile. Alertes : $alertsSummary",
        de = "Verbessere die Reise \"$tripTitle\" (Bereitschaft $score/100). Schlage fehlende Punkte, Packliste und Budgettipps inkl. <db_actions> vor. Hinweise: $alertsSummary",
        pt = "Melhore a viagem \"$tripTitle\" (prontidão $score/100). Sugira itens de roteiro, bagagem e orçamento com <db_actions> quando útil. Alertas: $alertsSummary"
    )

    fun aiErrorBubbleFmt(lang: AppLanguage): String = pick(
        lang,
        ja = "AI応答の取得中に問題が発生しました（%s）。通信状況や設定を確認してもう一度お試しください。",
        en = "Could not complete AI response (%s). Please check connectivity/settings and try again.",
        zhCn = "获取 AI 回复时出错（%s）。请检查网络或设置后重试。",
        zhTw = "取得 AI 回覆時發生錯誤（%s）。請檢查網路或設定後重試。",
        ko = "AI 응답을 가져오는 중 오류가 발생했습니다 (%s). 네트워크 또는 설정을 확인한 후 다시 시도해 주세요.",
        es = "No se pudo completar la respuesta de IA (%s). Revisa tu conexión e inténtalo de nuevo.",
        fr = "Impossible d'obtenir la réponse IA (%s). Vérifiez la connexion et réessayez.",
        de = "KI-Antwort fehlgeschlagen (%s). Bitte Verbindung/Einstellungen prüfen und erneut versuchen.",
        pt = "Não foi possível obter a resposta da IA (%s). Verifique a conexão e tente novamente."
    )

    fun windowsCompanionBadge(lang: AppLanguage): String = pick(
        lang,
        ja = "Windowsデスクトップ版 LAN同期対応 (/api/desktop-snapshot)",
        en = "Windows Desktop LAN Sync Ready (/api/desktop-snapshot)",
        zhCn = "支持 Windows 桌面版局域网同步 (/api/desktop-snapshot)",
        zhTw = "支援 Windows 桌面版區網同步 (/api/desktop-snapshot)",
        ko = "Windows 데스크톱 LAN 동기화 지원 (/api/desktop-snapshot)",
        es = "Sincronización LAN Windows lista (/api/desktop-snapshot)",
        fr = "Synchro LAN Windows prête (/api/desktop-snapshot)",
        de = "Windows-Desktop LAN-Sync bereit (/api/desktop-snapshot)",
        pt = "Sincronização LAN Windows pronta (/api/desktop-snapshot)"
    )

    fun obtainiumManagedTitle(lang: AppLanguage): String = pick(
        lang,
        ja = "Obtainium で更新管理中（競合防止モード）",
        en = "Updates Managed by Obtainium (Conflict Guard Active)",
        zhCn = "已由 Obtainium 接管更新（防冲突模式）",
        zhTw = "已由 Obtainium 接管更新（防衝突模式）",
        ko = "Obtainium에서 업데이트 관리 중 (충돌 방지)",
        es = "Actualizaciones gestionadas por Obtainium (Sin conflictos)",
        fr = "Mises à jour gérées par Obtainium (Anti-conflit actif)",
        de = "Updates über Obtainium verwaltet (Konfliktschutz aktiv)",
        pt = "Atualizações gerenciadas pelo Obtainium (Sem conflitos)"
    )

    fun obtainiumManagedBody(lang: AppLanguage): String = pick(
        lang,
        ja = "Obtainium が検出されたため、起動時のアプリ内自動チェックを休止して更新の競合を防いでいます。",
        en = "Obtainium is installed on this device, so startup auto-checks inside the app are paused to avoid duplicate prompts or installer conflicts.",
        zhCn = "检测到已安装 Obtainium，已自动暂停应用启动时内置更新检查以避免重复弹窗或安装冲突。",
        zhTw = "偵測到已安裝 Obtainium，已自動暫停啟動時內建更新檢查以避免重複提示或安裝衝突。",
        ko = "Obtainium이 설치되어 있어 중복 알림 및 설치 충돌을 막기 위해 앱 내 자동 업데이트 확인을 일시 중지했습니다.",
        es = "Se detectó Obtainium en el dispositivo; la comprobación automática interna está en pausa para evitar conflictos.",
        fr = "Obtainium est installé : la vérification automatique intégrée est mise en pause pour éviter tout conflit.",
        de = "Obtainium ist installiert; die automatische In-App-Prüfung pausiert, um Update-Konflikte zu vermeiden.",
        pt = "Obtainium detectado neste aparelho; a verificação automática interna está pausada para evitar conflitos."
    )

    fun obtainiumOpenBtn(lang: AppLanguage): String = pick(
        lang,
        ja = "Obtainium を開く",
        en = "Open Obtainium",
        zhCn = "打开 Obtainium",
        zhTw = "開啟 Obtainium",
        ko = "Obtainium 열기",
        es = "Abrir Obtainium",
        fr = "Ouvrir Obtainium",
        de = "Obtainium öffnen",
        pt = "Abrir Obtainium"
    )

    fun obtainiumOverrideCheckBtn(lang: AppLanguage): String = pick(
        lang,
        ja = "手動で今すぐ確認する",
        en = "Check Manually Anyway",
        zhCn = "仍要手动立即检查",
        zhTw = "仍要手動立即檢查",
        ko = "수동으로 지금 확인",
        es = "Comprobar manualmente",
        fr = "Vérifier manuellement",
        de = "Trotzdem manuell prüfen",
        pt = "Verificar manualmente"
    )

    fun noObtainiumAutoCheckBadge(lang: AppLanguage): String = pick(
        lang,
        ja = "Obtainium未導入：GitHub自動更新チェック有効",
        en = "No Obtainium Detected: Auto-Check Active",
        zhCn = "未安装 Obtainium：已启用自动更新检查",
        zhTw = "未安裝 Obtainium：已啟用自動更新檢查",
        ko = "Obtainium 미설치: 자동 업데이트 확인 활성",
        es = "Sin Obtainium: Autocomprobación activa",
        fr = "Sans Obtainium : Vérification auto active",
        de = "Ohne Obtainium: Auto-Update-Check aktiv",
        pt = "Sem Obtainium: Verificação automática ativa"
    )

    fun downloadApkBrowserBtn(lang: AppLanguage): String = pick(
        lang,
        ja = "ブラウザでAPKをダウンロード",
        en = "Download APK in Browser",
        zhCn = "在浏览器下载 APK",
        zhTw = "在瀏覽器下載 APK",
        ko = "브라우저에서 APK 다운로드",
        es = "Descargar APK en navegador",
        fr = "Télécharger l'APK (Navigateur)",
        de = "APK im Browser laden",
        pt = "Baixar APK no navegador"
    )

    fun homeUpdateAvailableFmt(lang: AppLanguage): String = pick(
        lang,
        ja = "新しいバージョン %s が利用可能です",
        en = "New version %s is available",
        zhCn = "发现新版本 %s",
        zhTw = "發現新版本 %s",
        ko = "새 버전 %s 출시됨",
        es = "Nueva versión %s disponible",
        fr = "Nouvelle version %s disponible",
        de = "Neue Version %s verfügbar",
        pt = "Nova versão %s disponível"
    )

    fun homeUpdateActionHint(lang: AppLanguage): String = pick(
        lang,
        ja = "Shizuku未接続でもブラウザから更新、またはShizukuでサイレント更新できます",
        en = "Update via Shizuku silent install or download directly in your browser",
        zhCn = "可使用 Shizuku 静默安装或直接通过浏览器下载更新",
        zhTw = "可使用 Shizuku 靜默安裝或直接透過瀏覽器下載更新",
        ko = "Shizuku 자동 설치 또는 브라우저 직접 다운로드로 업데이트할 수 있습니다",
        es = "Actualiza silenciosamente con Shizuku o descarga el APK en el navegador",
        fr = "Installez silencieusement via Shizuku ou téléchargez depuis le navigateur",
        de = "Per Shizuku lautlos installieren oder direkt im Browser herunterladen",
        pt = "Atualize silenciosamente via Shizuku ou baixe pelo navegador"
    )

    fun onboardingWorkspaceStepTitle(lang: AppLanguage): String = pick(
        lang,
        ja = "外観・更新・初期設定",
        en = "Workspace & Update Setup",
        zhCn = "外观与更新初始设置",
        zhTw = "外觀與更新初始設定",
        ko = "화면·업데이트 초기 설정",
        es = "Ajuste visual y actualizaciones",
        fr = "Apparence et mises à jour",
        de = "Design- & Update-Setup",
        pt = "Ajuste visual e atualizações"
    )

    fun onboardingRestoreTitle(lang: AppLanguage): String = pick(
        lang,
        ja = "Windows版・他端末からの引き継ぎ (任意)",
        en = "Restore from Windows / Share Code (optional)",
        zhCn = "从 Windows 版或其它设备导入（可选）",
        zhTw = "從 Windows 版或其他裝置匯入（選填）",
        ko = "Windows PC·다른 기기에서 복원 (선택)",
        es = "Restaurar desde Windows / Código (opcional)",
        fr = "Restaurer depuis Windows / Code (facultatif)",
        de = "Von Windows / Share-Code wiederherstellen",
        pt = "Restaurar do Windows / Código (opcional)"
    )

    fun onboardingRestoreHint(lang: AppLanguage): String = pick(
        lang,
        ja = "SHIORI3: / SHIORI_MULTI3: / JSON を貼り付け",
        en = "Paste SHIORI3: / SHIORI_MULTI3: / JSON backup",
        zhCn = "粘贴 SHIORI3: / SHIORI_MULTI3: / JSON",
        zhTw = "貼上 SHIORI3: / SHIORI_MULTI3: / JSON",
        ko = "SHIORI3: / SHIORI_MULTI3: / JSON 붙여넣기",
        es = "Pega SHIORI3: / SHIORI_MULTI3: / JSON",
        fr = "Collez SHIORI3: / SHIORI_MULTI3: / JSON",
        de = "SHIORI3: / SHIORI_MULTI3: / JSON einfügen",
        pt = "Cole SHIORI3: / SHIORI_MULTI3: / JSON"
    )

    fun onboardingOledBlackLabel(lang: AppLanguage): String = pick(
        lang,
        ja = "OLED ピュアブラック背景",
        en = "OLED Pure Black Background",
        zhCn = "OLED 纯黑背景",
        zhTw = "OLED 純黑背景",
        ko = "OLED 순수 블랙 배경",
        es = "Fondo negro puro OLED",
        fr = "Fond noir pur OLED",
        de = "OLED Tiefschwarz",
        pt = "Fundo preto puro OLED"
    )

    fun onboardingAutoUpdateTitle(lang: AppLanguage): String = pick(
        lang,
        ja = "自動アップデート確認",
        en = "Automatic Update Check",
        zhCn = "自动检查更新",
        zhTw = "自動檢查更新",
        ko = "자동 업데이트 확인",
        es = "Comprobación automática",
        fr = "Vérification automatique",
        de = "Automatische Update-Prüfung",
        pt = "Verificação automática"
    )

    fun onboardingFirstTripTitle(lang: AppLanguage): String = pick(
        lang,
        ja = "最初の旅を初期登録＆最終確認",
        en = "Quick-Start First Trip & Review",
        zhCn = "快速创建首趟行程与确认",
        zhTw = "快速建立首趟行程與確認",
        ko = "첫 여행 바로 만들기 및 확인",
        es = "Primer viaje y resumen inicial",
        fr = "Premier voyage et aperçu",
        de = "Erste Reise & Übersicht",
        pt = "Primeira viagem e resumo"
    )

    fun onboardingFirstTripNameLabel(lang: AppLanguage): String = pick(
        lang,
        ja = "最初の旅のタイトル（空欄ならサンプルをそのまま使用）",
        en = "First Trip Title (blank keeps starter itinerary)",
        zhCn = "首趟行程标题（留空将使用示例行程）",
        zhTw = "首趟行程標題（留空將使用範例行程）",
        ko = "첫 여행 제목 (비워 두면 샘플 일정 사용)",
        es = "Título del viaje (vacío usa el de ejemplo)",
        fr = "Titre du voyage (vide garde l'exemple)",
        de = "Reisetitel (leer übernimmt Beispielreise)",
        pt = "Título da viagem (vazio usa o modelo)"
    )

    fun onboardingFirstTripDestLabel(lang: AppLanguage): String = pick(
        lang,
        ja = "目的地（例：伊豆・京都・沖縄）",
        en = "Destination (e.g. Kyoto, Hawaii, Paris)",
        zhCn = "目的地（如：京都、冲绳、新加坡）",
        zhTw = "目的地（如：京都、沖繩、東京）",
        ko = "목적지 (예: 교토, 제주, 오사카)",
        es = "Destino (ej. Kioto, Madrid, París)",
        fr = "Destination (ex. Kyoto, Nice, Rome)",
        de = "Reiseziel (z. B. Kyoto, Wien, München)",
        pt = "Destino (ex. Quioto, Lisboa, Gramado)"
    )

    fun onboardingSummaryTitle(lang: AppLanguage): String = pick(
        lang,
        ja = "初期設定プレビュー",
        en = "Initial Setup Summary",
        zhCn = "初始配置预览",
        zhTw = "初始設定預覽",
        ko = "초기 설정 미리보기",
        es = "Resumen de configuración inicial",
        fr = "Aperçu de configuration initiale",
        de = "Einrichtungs-Vorschau",
        pt = "Resumo da configuração inicial"
    )

    fun onboardingSummaryReadyDesc(lang: AppLanguage): String = pick(
        lang,
        ja = "この初期設定は端末に保存され、最初の画面からすぐに適用されます。",
        en = "Your workspace preferences save immediately so the app opens ready to plan.",
        zhCn = "设置将立即保存到本机，进入应用即可直接开始规划。",
        zhTw = "設定將立即儲存至本機，進入應用即可開始規劃。",
        ko = "설정이 기기에 즉시 저장되어 시작 화면부터 바로 적용됩니다.",
        es = "Tu configuración se guarda al instante para empezar a planificar de inmediato.",
        fr = "Vos préférences sont enregistrées pour démarrer immédiatement.",
        de = "Ihre Einstellungen werden direkt gespeichert und sofort angewendet.",
        pt = "Suas preferências são salvas agora para iniciar tudo configurado."
    )

    fun onboardingShareCodeInvalid(lang: AppLanguage): String = pick(
        lang,
        ja = "共有コードの形式を認識できませんでした（SHIORI3: / JSON を確認してください）",
        en = "Unrecognized share code format (check SHIORI3: or JSON)",
        zhCn = "未能识别分享码格式（请确认 SHIORI3: 或 JSON）",
        zhTw = "無法辨識分享碼格式（請確認 SHIORI3: 或 JSON）",
        ko = "공유 코드 형식을 인식할 수 없습니다 (SHIORI3: 또는 JSON 확인)",
        es = "Formato de código no reconocido (verifica SHIORI3: o JSON)",
        fr = "Format de code non reconnu (vérifiez SHIORI3: ou JSON)",
        de = "Share-Code-Format nicht erkannt (SHIORI3: oder JSON prüfen)",
        pt = "Formato de código não reconhecido (verifique SHIORI3: ou JSON)"
    )

    fun normalizeFoodMealType(raw: String): String {
        val t = raw.trim().lowercase()
        return when {
            t.isBlank() -> "昼食"
            t.contains("朝") || t.contains("breakfast") || t.contains("早") || t.contains("아침") ||
                t.contains("desayuno") || t.contains("petit") || t.contains("frühstück") || t.contains("café da") -> "朝食"
            t.contains("夕") || t.contains("夜") || t.contains("dinner") || t.contains("晚") || t.contains("저녁") ||
                t.contains("cena") || t.contains("dîner") || t.contains("abend") || t.contains("jantar") -> "夕食"
            t.contains("おやつ") || t.contains("間食") || t.contains("snack") || t.contains("cafe") || t.contains("茶") ||
                t.contains("点心") || t.contains("간식") || t.contains("merienda") || t.contains("goûter") || t.contains("lanche") -> "おやつ"
            else -> "昼食"
        }
    }

    fun normalizeWishCategory(raw: String): String {
        val t = raw.trim().lowercase()
        return when {
            t.isBlank() -> "観光"
            t.contains("グルメ") || t.contains("食") || t.contains("food") || t.contains("dining") || t.contains("gourmet") ||
                t.contains("餐") || t.contains("美食") || t.contains("맛집") || t.contains("comida") || t.contains("essen") -> "グルメ"
            t.contains("温泉") || t.contains("湯") || t.contains("onsen") || t.contains("spa") || t.contains("hot spring") ||
                t.contains("溫") || t.contains("온천") || t.contains("termas") -> "温泉"
            t.contains("体験") || t.contains("activity") || t.contains("experience") || t.contains("体验") || t.contains("體驗") ||
                t.contains("체험") || t.contains("actividad") || t.contains("activité") || t.contains("erlebnis") || t.contains("atividade") -> "体験"
            else -> "観光"
        }
    }

    fun normalizeExpenseCategory(raw: String): String {
        val t = raw.trim().lowercase()
        return when {
            t.isBlank() -> "その他"
            t.contains("飲食") || t.contains("食") || t.contains("food") || t.contains("dining") || t.contains("meal") ||
                t.contains("餐") || t.contains("식비") || t.contains("comida") || t.contains("repas") || t.contains("essen") -> "飲食"
            t.contains("交通") || t.contains("transport") || t.contains("train") || t.contains("taxi") || t.contains("rail") ||
                t.contains("교통") || t.contains("transporte") || t.contains("verkehr") -> "交通"
            t.contains("宿泊") || t.contains("ホテル") || t.contains("宿") || t.contains("lodging") || t.contains("hotel") ||
                t.contains("accomm") || t.contains("住") || t.contains("숙박") || t.contains("alojamiento") || t.contains("hébergement") ||
                t.contains("unterkunft") || t.contains("hospedagem") -> "宿泊"
            t.contains("土産") || t.contains("souvenir") || t.contains("gift") || t.contains("伴手") || t.contains("기념") ||
                t.contains("recuerdo") || t.contains("andenken") || t.contains("lembrança") -> "お土産"
            else -> "その他"
        }
    }
}

