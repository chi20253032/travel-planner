package com.example.desktop;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;

/**
 * 9-language + System Auto localization dictionary for Family Travel Planner Desktop.
 * Mirrors Android AppLanguage codes: system, ja, en, zh-CN, zh-TW, ko, es, fr, de, pt.
 */
public final class DesktopI18n {

    public enum Lang {
        SYSTEM("system", "System Default"),
        JA("ja", "日本語"),
        EN("en", "English"),
        ZH_CN("zh-CN", "简体中文"),
        ZH_TW("zh-TW", "繁體中文"),
        KO("ko", "한국어"),
        ES("es", "Español"),
        FR("fr", "Français"),
        DE("de", "Deutsch"),
        PT("pt", "Português");

        public final String code;
        public final String nativeLabel;

        Lang(String code, String nativeLabel) {
            this.code = code;
            this.nativeLabel = nativeLabel;
        }

        public static Lang fromCode(String raw) {
            if (raw == null || raw.isBlank()) return SYSTEM;
            String norm = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-');
            return switch (norm) {
                case "ja", "jp" -> JA;
                case "en", "en-us", "en-gb" -> EN;
                case "zh-cn", "zh-hans", "zh" -> ZH_CN;
                case "zh-tw", "zh-hant", "zh-hk" -> ZH_TW;
                case "ko", "kr" -> KO;
                case "es" -> ES;
                case "fr" -> FR;
                case "de" -> DE;
                case "pt", "pt-br" -> PT;
                default -> SYSTEM;
            };
        }

        public static Lang resolveEffective(Lang selected) {
            return resolveEffective(selected, Locale.getDefault());
        }

        public static Lang resolveEffective(Lang selected, Locale locale) {
            if (selected != null && selected != SYSTEM) return selected;
            if (locale == null) return EN;
            String lang = locale.getLanguage().toLowerCase(Locale.ROOT);
            String country = locale.getCountry().toUpperCase(Locale.ROOT);
            String script = locale.getScript().toLowerCase(Locale.ROOT);
            return switch (lang) {
                case "ja" -> JA;
                case "zh" -> (script.contains("hant") || "TW".equals(country) || "HK".equals(country) || "MO".equals(country))
                        ? ZH_TW : ZH_CN;
                case "ko" -> KO;
                case "es" -> ES;
                case "fr" -> FR;
                case "de" -> DE;
                case "pt" -> PT;
                case "en" -> EN;
                default -> EN;
            };
        }
    }

    public static List<Lang> explicitLanguages() {
        return List.of(Lang.JA, Lang.EN, Lang.ZH_CN, Lang.ZH_TW, Lang.KO, Lang.ES, Lang.FR, Lang.DE, Lang.PT);
    }

    private static String pick(Lang l,
                               String ja, String en, String zhCn, String zhTw,
                               String ko, String es, String fr, String de, String pt) {
        return switch (Lang.resolveEffective(l)) {
            case JA -> ja;
            case EN, SYSTEM -> en;
            case ZH_CN -> zhCn;
            case ZH_TW -> zhTw;
            case KO -> ko;
            case ES -> es;
            case FR -> fr;
            case DE -> de;
            case PT -> pt;
        };
    }

    private final Lang lang;

    public DesktopI18n(Lang lang) {
        this.lang = Lang.resolveEffective(lang);
    }

    public Lang language() {
        return lang;
    }

    public String appTitle() {
        return pick(lang,
                "家族お出かけ・旅行プランナー",
                "Family Travel Planner",
                "家庭出游旅行规划师",
                "家庭出遊旅行規劃師",
                "가족 여행 플래너",
                "Planificador de Viajes en Familia",
                "Planificateur de Voyage en Famille",
                "Familien-Reiseplaner",
                "Planejador de Viagens em Família");
    }

    public String desktopEditionBadge() {
        return pick(lang,
                "Windows デスクトップ版 v6.1.0",
                "Windows Desktop Edition v6.1.0",
                "Windows 桌面版 v6.1.0",
                "Windows 桌面版 v6.1.0",
                "Windows 데스크톱 에디션 v6.1.0",
                "Edición Windows Desktop v6.1.0",
                "Édition Windows Desktop v6.1.0",
                "Windows-Desktop-Edition v6.1.0",
                "Edição Windows Desktop v6.1.0");
    }

    public String tabDashboard() {
        return pick(lang, "ホーム", "Dashboard", "首页", "首頁", "대시보드", "Inicio", "Accueil", "Übersicht", "Início");
    }

    public String tabTimeline() {
        return pick(lang, "タイムライン", "Timeline", "行程表", "行程表", "일정", "Itinerario", "Programme", "Zeitplan", "Roteiro");
    }

    public String tabChecklist() {
        return pick(lang, "持ち物・グルメ", "Packing & Spots", "清单与美食", "清單與美食", "준비물·맛집", "Equipaje y Sitios", "Bagages & Restos", "Packliste & Orte", "Bagagem & Locais");
    }

    public String tabBudget() {
        return pick(lang, "予算・精算", "Budget & Split", "预算与分摊", "預算與分攤", "예산·정산", "Presupuesto", "Budget & Partage", "Budget", "Orçamento");
    }

    public String tabMembers() {
        return pick(lang, "家族・メモ", "Members & Notes", "成员与便签", "成員與便籤", "멤버·메모", "Familia y Notas", "Membres & Notes", "Familie & Notizen", "Membros & Notas");
    }

    public String tabPrint() {
        return pick(lang, "印刷しおり", "Print Booklet", "打印手册", "列印手冊", "인쇄 책자", "Folleto PDF", "Livret PDF", "Druck-Heft", "Livreto PDF");
    }

    public String tabSync() {
        return pick(lang, "LAN連携・設定", "LAN Sync & Settings", "局域网同步与设置", "區網同步與設定", "LAN 동기화·설정", "Sync LAN y Ajustes", "Synchro LAN & Réglages", "LAN-Sync & Setup", "Sync LAN & Config");
    }

    public String btnNewTrip() {
        return pick(lang, "新しい旅", "New Trip", "新建行程", "新增行程", "새 여행", "Nuevo Viaje", "Nouveau Voyage", "Neue Reise", "Nova Viagem");
    }

    public String btnEditTrip() {
        return pick(lang, "旅行編集", "Edit Trip", "编辑行程", "編輯行程", "여행 편집", "Editar Viaje", "Modifier Voyage", "Reise bearbeiten", "Editar Viagem");
    }

    public String btnDeleteTrip() {
        return pick(lang, "削除", "Delete", "删除", "刪除", "삭제", "Eliminar", "Supprimer", "Löschen", "Excluir");
    }

    public String btnUndo() {
        return pick(lang, "元に戻す", "Undo", "撤销", "復原", "실행 취소", "Deshacer", "Annuler", "Rückgängig", "Desfazer");
    }

    public String btnRedo() {
        return pick(lang, "やり直す", "Redo", "重做", "重做", "다시 실행", "Rehacer", "Rétablir", "Wiederholen", "Refazer");
    }

    public String btnSaveNow() {
        return pick(lang, "保存", "Save", "保存", "儲存", "저장", "Guardar", "Enregistrer", "Speichern", "Salvar");
    }

    public String btnExportShareCode() {
        return pick(lang, "共有コード出力", "Export Share Code", "导出分享码", "匯出分享碼", "공유 코드 내보내기", "Exportar Código", "Exporter Code", "Code exportieren", "Exportar Código");
    }

    public String btnImportShareCode() {
        return pick(lang, "共有コード取込", "Import Share Code", "导入分享码", "匯入分享碼", "공유 코드 가져오기", "Importar Código", "Importer Code", "Code importieren", "Importar Código");
    }

    public String btnExportJson() {
        return pick(lang, "JSON書出", "Export JSON", "导出 JSON", "匯出 JSON", "JSON 내보내기", "Exportar JSON", "Exporter JSON", "JSON Export", "Exportar JSON");
    }

    public String btnImportJson() {
        return pick(lang, "JSON読込", "Import JSON", "导入 JSON", "匯入 JSON", "JSON 가져오기", "Importar JSON", "Importer JSON", "JSON Import", "Importar JSON");
    }

    public String btnPullAndroid() {
        return pick(lang, "Androidから受信", "Pull from Android", "从 Android 拉取", "從 Android 拉取", "Android에서 가져오기", "Traer de Android", "Recevoir d'Android", "Von Android laden", "Puxar do Android");
    }

    public String btnPushAndroid() {
        return pick(lang, "Androidへ送信", "Push to Android", "推送到 Android", "推送到 Android", "Android로 보내기", "Enviar a Android", "Envoyer vers Android", "An Android senden", "Enviar para Android");
    }

    public String btnOpenBrowser() {
        return pick(lang, "ブラウザでしおりを開く", "Open Booklet in Browser", "在浏览器中打开手册", "在瀏覽器開啟手冊", "브라우저에서 책자 열기", "Abrir folleto en navegador", "Ouvrir livret dans navigateur", "Heft im Browser öffnen", "Abrir livreto no navegador");
    }

    public String btnSaveHtml() {
        return pick(lang, "HTML保存", "Save HTML File", "保存 HTML 文件", "儲存 HTML 檔案", "HTML 파일 저장", "Guardar HTML", "Enregistrer HTML", "HTML speichern", "Salvar HTML");
    }

    public String readinessPulseTitle() {
        return pick(lang, "旅行準備パルス＆診断", "Trip Readiness Pulse", "出行准备脉冲与诊断", "行程準備脈衝與診斷", "여행 준비 펄스", "Pulso de Preparación", "Préparation du Voyage", "Reisebereitschaft", "Pulso de Preparo");
    }

    public String btnSortTimeline() {
        return pick(lang, "時刻順に自動整列", "Auto-Sort Chronologically", "按时间自动排序", "依時間自動排序", "시간순 자동 정렬", "Ordenar por hora", "Trier par heure", "Nach Zeit sortieren", "Ordenar por horário");
    }

    public String btnAddItem() {
        return pick(lang, "追加", "Add", "添加", "新增", "추가", "Añadir", "Ajouter", "Hinzufügen", "Adicionar");
    }

    public String btnDeleteSelected() {
        return pick(lang, "選択を削除", "Delete Selected", "删除选中", "刪除選取", "선택 삭제", "Eliminar selección", "Supprimer sélection", "Auswahl löschen", "Excluir seleção");
    }

    public String labelDestinations() {
        return pick(lang, "目的地", "Destinations", "目的地", "目的地", "목적지", "Destinos", "Destinations", "Reiseziele", "Destinos");
    }

    public String labelDates() {
        return pick(lang, "日程・日数", "Dates / Duration", "日期与天数", "日期與天數", "일정/기간", "Fechas / Duración", "Dates / Durée", "Daten / Dauer", "Datas / Duração");
    }

    public String labelTransport() {
        return pick(lang, "移動手段", "Transport", "交通工具", "交通工具", "교통수단", "Transporte", "Transport", "Verkehrsmittel", "Transporte");
    }

    public String labelAccommodation() {
        return pick(lang, "宿泊先", "Accommodation", "住宿地点", "住宿地點", "숙소", "Alojamiento", "Hébergement", "Unterkunft", "Hospedagem");
    }

    public String labelStatus() {
        return pick(lang, "予約状況", "Status", "预订状态", "預訂狀態", "예약 상태", "Estado", "Statut", "Status", "Status");
    }

    public String labelHomeOrigin() {
        return pick(lang, "出発拠点", "Origin", "出发地", "出發地", "출발지", "Origen", "Départ", "Startort", "Origem");
    }

    public String labelMemo() {
        return pick(lang, "メモ", "Memo", "备注", "備註", "메모", "Notas", "Mémo", "Notiz", "Observações");
    }

    public String labelDay() {
        return pick(lang, "日目", "Day", "第几天", "第幾天", "일차", "Día", "Jour", "Tag", "Dia");
    }

    public String labelTime() {
        return pick(lang, "時刻 (HH:mm)", "Time (HH:mm)", "时间 (HH:mm)", "時間 (HH:mm)", "시간 (HH:mm)", "Hora (HH:mm)", "Heure (HH:mm)", "Zeit (HH:mm)", "Hora (HH:mm)");
    }

    public String labelActivity() {
        return pick(lang, "予定・スポット", "Activity / Spot", "活动/景点", "活動/景點", "일정/장소", "Actividad / Lugar", "Activité / Lieu", "Aktivität / Ort", "Atividade / Local");
    }

    public String labelNote() {
        return pick(lang, "詳細メモ", "Note", "详细说明", "詳細說明", "메모", "Detalle", "Note", "Hinweis", "Nota");
    }

    public String labelPackingList() {
        return pick(lang, "持ち物チェックリスト", "Packing Checklist", "行李清单", "行李清單", "준비물 체크리스트", "Lista de Equipaje", "Liste de Bagages", "Packliste", "Lista de Bagagem");
    }

    public String labelFoodPlans() {
        return pick(lang, "グルメ・食事予定", "Dining Plans", "餐饮安排", "餐飲安排", "식사·맛집 계획", "Comidas y Restaurantes", "Repas & Restaurants", "Essen & Restaurants", "Refeições");
    }

    public String labelWishPlaces() {
        return pick(lang, "行きたいスポット", "Wish Spots", "想去景点", "想去景點", "가고 싶은 곳", "Lugares Deseados", "Lieux Souhaités", "Wunschorte", "Locais Desejados");
    }

    public String labelBudgetBreakdown() {
        return pick(lang, "予算内訳", "Budget Allocation", "预算分配", "預算分配", "예산 배분", "Desglose de Presupuesto", "Répartition du Budget", "Budgetaufteilung", "Divisão de Orçamento");
    }

    public String labelExpenseLog() {
        return pick(lang, "立替支出＆割り勘精算", "Expenses & Split Settlement", "垫付支出与分摊结算", "代墊支出與分攤結算", "지출 내역 및 더치페이 정산", "Gastos y Liquidación", "Dépenses & Remboursements", "Ausgaben & Abrechnung", "Despesas e Acerto");
    }

    public String labelTotalBudget() {
        return pick(lang, "予算合計", "Planned Budget", "计划总预算", "計畫總預算", "계획 예산", "Presupuesto total", "Budget prévu", "Geplantes Budget", "Orçamento total");
    }

    public String labelTotalSpent() {
        return pick(lang, "実支出合計", "Actual Spent", "实际支出", "實際支出", "실제 지출", "Gasto real", "Dépenses réelles", "Tatsächliche Ausgaben", "Gasto real");
    }

    public String labelSettlementSummary() {
        return pick(lang, "精算送金プラン", "Settlement Transfers", "结算转账建议", "結算轉帳建議", "정산 송금 안내", "Pagos de liquidación", "Virements d'équilibre", "Ausgleichszahlungen", "Pagamentos de acerto");
    }

    public String labelSettlementBalanced() {
        return pick(lang, "精算済み（差額ゼロ）", "All balanced (zero debt)", "已结清（无差额）", "已結清（無差額）", "모두 정산됨", "Todo equilibrado", "Tout est équilibré", "Alles ausgeglichen", "Tudo equilibrado");
    }

    public String labelAndroidServerUrl() {
        return pick(lang, "Android LAN サーバーURL", "Android LAN Server URL", "Android 局域网服务器地址", "Android 區網伺服器網址", "Android LAN 서버 URL", "URL servidor LAN Android", "URL serveur LAN Android", "Android-LAN-Server-URL", "URL servidor LAN Android");
    }

    public String labelAiRelayTitle() {
        return pick(lang, "Android Gemini AI ブリッジ", "Android Gemini AI Bridge", "Android Gemini AI 桥接", "Android Gemini AI 橋接", "Android Gemini AI 브리지", "Puente Gemini AI Android", "Passerelle Gemini AI Android", "Android Gemini-AI-Brücke", "Ponte Gemini AI Android");
    }

    public String labelLanguage() {
        return pick(lang, "表示言語", "Display Language", "显示语言", "顯示語言", "표시 언어", "Idioma", "Langue", "Sprache", "Idioma");
    }

    public String labelTheme() {
        return pick(lang, "カラーテーマ", "Color Theme", "配色主题", "配色主題", "컬러 테마", "Tema de color", "Thème", "Farbschema", "Tema de cores");
    }

    public String labelDarkMode() {
        return pick(lang, "ダークグラスモード", "Dark Glass Mode", "深色玻璃模式", "深色玻璃模式", "다크 글래스 모드", "Modo Cristal Oscuro", "Mode Verre Sombre", "Dark-Glass-Modus", "Modo Vidro Escuro");
    }

    public String labelUpdateSection() {
        return pick(lang, "GitHub Releases アップデート確認", "GitHub Releases Update Check", "GitHub Releases 更新检查", "GitHub Releases 更新檢查", "GitHub Releases 업데이트 확인", "Comprobar actualizaciones GitHub", "Vérifier mises à jour GitHub", "GitHub Releases Update-Check", "Verificar atualizações GitHub");
    }

    public String btnCheckUpdates() {
        return pick(lang, "最新リリースを確認", "Check GitHub Releases", "检查最新版本", "檢查最新版本", "최신 릴리스 확인", "Comprobar ahora", "Vérifier maintenant", "Jetzt prüfen", "Verificar agora");
    }

    public String alertTimelineOverlap() {
        return pick(lang, "時刻の重複または間隔不足が検出されました", "Overlapping or tight-buffer timeline items detected", "检测到时间重叠或间隔过短的行程", "偵測到時間重疊或間隔過短的行程", "일정 시간이 겹치거나 간격이 너무 좁습니다", "Hay eventos superpuestos o muy seguidos", "Chevauchement ou délai trop court détecté", "Überschneidende oder sehr knappe Zeiten erkannt", "Eventos sobrepostos ou com intervalo curto");
    }

    public String alertTimelineUnsorted() {
        return pick(lang, "タイムラインが時刻順に並んでいません", "Timeline is not chronologically ordered", "行程未按时间顺序排列", "行程未依時間順序排列", "일정이 시간순으로 정렬되지 않았습니다", "El itinerario no está ordenado por hora", "Le programme n'est pas trié par heure", "Zeitplan ist nicht chronologisch sortiert", "O roteiro não está em ordem cronológica");
    }

    public String alertOverBudget() {
        return pick(lang, "実支出が計画予算を超過しています", "Actual spending exceeds planned budget", "实际支出已超出计划预算", "實際支出已超過計畫預算", "실제 지출이 계획 예산을 초과했습니다", "El gasto real supera el presupuesto", "Les dépenses dépassent le budget prévu", "Ausgaben überschreiten das Budget", "Gastos excedem o orçamento");
    }

    public String alertNoTimeline() {
        return pick(lang, "タイムラインの予定がまだ登録されていません", "No timeline events added yet", "尚未添加行程活动", "尚未新增行程活動", "등록된 일정이 아직 없습니다", "Aún no hay eventos en el itinerario", "Aucune étape ajoutée au programme", "Noch keine Zeitplan-Einträge vorhanden", "Nenhum evento no roteiro ainda");
    }

    public String readinessPerfect() {
        return pick(lang, "完璧な旅行準備状態です！", "Trip preparation looks great!", "出行准备状态非常完善！", "出行準備狀態非常完善！", "완벽한 여행 준비 상태입니다!", "¡Preparación excelente!", "Préparation au top !", "Hervorragend vorbereitet!", "Preparação excelente!");
    }

    public String msgAllTokensPrompt() {
        return pick(lang, "全員", "All", "全部", "全部", "전체", "Todos", "Tous", "Alle", "Todos");
    }

    public String bookletHeaderSubtitle() {
        return pick(lang, "オフライン印刷用 旅のしおり", "Printable Travel Booklet", "可打印旅行手册", "可列印旅行手冊", "인쇄용 여행 책자", "Folleto de Viaje Imprimible", "Livret de Voyage Imprimable", "Druckbares Reiseheft", "Livreto de Viagem Imprimível");
    }

    public String statusSavedOk() {
        return pick(lang, "ローカルデータを保存しました", "Saved locally", "已保存到本地", "已儲存至本機", "로컬에 저장되었습니다", "Guardado localmente", "Enregistré localement", "Lokal gespeichert", "Salvo localmente");
    }

    public String starterTitle() {
        return pick(lang, "家族みんなで温泉リラックス旅", "Family Hot-Spring & Nature Trip", "家庭温泉休闲之旅", "家庭溫泉休閒之旅", "가족 온천 힐링 여행", "Viaje Familiar Termal y Naturaleza", "Séjour Familial Thermes & Nature", "Familien-Wellness- & Naturreise", "Viagem em Família Termas e Natureza");
    }

    public String starterDest() {
        return pick(lang, "伊豆・修善寺", "Kyoto & Arashiyama", "京都与岚山", "京都與嵐山", "교토 & 아라시야마", "Kioto y Arashiyama", "Kyoto & Arashiyama", "Kyoto & Arashiyama", "Quioto e Arashiyama");
    }

    public String starterDays() {
        return pick(lang, "1泊2日", "2D / 1N", "2天1晚", "2天1夜", "1박 2일", "2 días / 1 noche", "2J / 1N", "2 Tage / 1 Nacht", "2 dias / 1 noite");
    }

    public String starterTransport() {
        return pick(lang, "新幹線・電車", "Bullet Train", "高铁/动车", "高鐵/新幹線", "고속열차", "Tren rápido", "Train rapide", "Schnellzug", "Trem rápido");
    }

    public String starterAccom() {
        return pick(lang, "温泉リゾート旅館", "Riverside Ryokan Inn", "温泉度假旅馆", "溫泉度假旅館", "온천 료칸 호텔", "Posada Ryokan", "Auberge Ryokan", "Ryokan-Hotel", "Pousada Ryokan");
    }

    public String starterStatusConfirmed() {
        return pick(lang, "予約済み", "Confirmed", "已预订", "已預訂", "예약 완료", "Confirmado", "Confirmé", "Bestätigt", "Confirmado");
    }

    public String starterOrigin() {
        return pick(lang, "東京駅", "Tokyo Station", "东京站", "東京車站", "도쿄역", "Estación Central", "Gare Centrale", "Hauptbahnhof", "Estação Central");
    }

    public String starterMember1() {
        return pick(lang, "パパ", "Alex", "爸爸", "爸爸", "아빠", "Carlos", "Marc", "Lukas", "Lucas");
    }

    public String starterMember2() {
        return pick(lang, "ママ", "Maya", "妈妈", "媽媽", "엄마", "Elena", "Claire", "Anna", "Mariana");
    }

    public String starterStep1() {
        return pick(lang, "出発＆駅でお弁当購入", "Departure & station bento stop", "出发与购买车站便当", "出發與購買車站便當", "출발 및 도시락 구매", "Salida y almuerzo en estación", "Départ & panier-repas", "Abfahrt & Reiseproviant", "Partida e lanche na estação");
    }

    public String starterStep2() {
        return pick(lang, "旅館チェックイン・散策", "Hotel check-in & riverside walk", "办理入住与河畔漫步", "辦理入住與河畔漫步", "체크인 및 산책", "Check-in y paseo", "Enregistrement & promenade", "Check-in & Spaziergang", "Check-in e passeio");
    }

    public String starterStep3() {
        return pick(lang, "チェックアウト・お土産購入", "Morning stroll & souvenir shopping", "退房与伴手礼采购", "退房與伴手禮採購", "체크아웃 및 기념품 쇼핑", "Compras y regreso", "Achats & retour", "Souvenirs & Rückfahrt", "Compras e retorno");
    }

    public String starterPack1() {
        return pick(lang, "モバイルバッテリー", "Power bank & USB-C cables", "充电宝与数据线", "行動電源與充電線", "보조배터리와 케이블", "Batería portátil y cables", "Batterie externe & câbles", "Powerbank & Kabel", "Bateria portátil e cabos");
    }

    public String starterPack2() {
        return pick(lang, "折りたたみ傘", "Compact umbrella", "折叠伞", "摺疊傘", "접이식 우산", "Paraguas plegable", "Parapluie compact", "Taschenschirm", "Guarda-chuva compacto");
    }

    public String catTransport() {
        return pick(lang, "交通", "Transport", "交通", "交通", "교통", "Transporte", "Transport", "Verkehr", "Transporte");
    }

    public String catAccom() {
        return pick(lang, "宿泊", "Lodging", "住宿", "住宿", "숙박", "Alojamiento", "Hébergement", "Unterkunft", "Hospedagem");
    }

    public String catFood() {
        return pick(lang, "飲食", "Dining", "餐饮", "餐飲", "식비", "Comida", "Repas", "Essen", "Alimentação");
    }

    public String catSouvenir() {
        return pick(lang, "お土産", "Souvenir", "伴手礼", "伴手禮", "기념품", "Recuerdos", "Souvenirs", "Souvenirs", "Lembranças");
    }

    public String catOther() {
        return pick(lang, "その他", "Other", "其他", "其他", "기타", "Otros", "Autres", "Sonstiges", "Outros");
    }

    public Map<String, String> summaryLabelsMap() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("dest", labelDestinations());
        m.put("dates", labelDates());
        m.put("transport", labelTransport());
        m.put("accom", labelAccommodation());
        m.put("origin", labelHomeOrigin());
        m.put("memo", labelMemo());
        return m;
    }

    // --- Custom Liquid Glass Windows Installer Localization ---

    public String setupTitle() {
        return pick(lang,
                "Family Travel Planner セットアップ",
                "Family Travel Planner Setup",
                "Family Travel Planner 安装向导",
                "Family Travel Planner 安裝精靈",
                "Family Travel Planner 설치",
                "Instalador de Family Travel Planner",
                "Programme d'installation Family Travel Planner",
                "Family Travel Planner Setup",
                "Instalador Family Travel Planner");
    }

    public String setupHeroHeading() {
        return pick(lang,
                "家族の旅を、ひとつのガラス空間へ。",
                "Your Family Journeys, Reimagined on Windows.",
                "将全家人的旅行灵感，装进澄澈的液态玻璃空间。",
                "將全家人的旅行靈感，裝進澄澈的液態玻璃空間。",
                "가족의 모든 여행을 하나의 리퀴드 글래스 공간에.",
                "Tus viajes en familia, reinventados en Windows.",
                "Vos voyages en famille réinventés sur Windows.",
                "Ihre Familienreisen neu gedacht für Windows.",
                "Suas viagens em família reinventadas no Windows.");
    }

    public String setupHeroDesc() {
        return pick(lang,
                "Pure Liquid Glass UI・9言語・Android Wi-Fi双方向同期・AI旅のしおりを標準搭載。Java不要のスタンドアロン版をすぐにお使いのPCへ導入できます。",
                "Includes Pure Liquid Glass UI Kit, 9 languages, bidirectional Android Wi-Fi sync, and printable Shiori booklets with a bundled standalone runtime.",
                "内置 Pure Liquid Glass 界面、9国语言、Android Wi-Fi 双向同步与可打印旅行手册，自带运行环境，开箱即用。",
                "內建 Pure Liquid Glass 介面、9種語言、Android Wi-Fi 雙向同步與可列印旅行手冊，內含執行環境，開箱即用。",
                "Pure Liquid Glass UI, 9개 언어, Android Wi-Fi 양방향 동기화 및 인쇄용 책자까지 자바 설치 없이 바로 사용할 수 있습니다.",
                "Incluye interfaz Pure Liquid Glass, 9 idiomas, sincronización Wi-Fi con Android y folletos imprimibles sin instalar Java aparte.",
                "Inclut l'interface Pure Liquid Glass, 9 langues, synchro Wi-Fi Android et livrets imprimables avec moteur intégré.",
                "Enthält Pure Liquid Glass UI, 9 Sprachen, Android-WLAN-Sync und druckbare Reisehefte inklusive eigenständiger Laufzeit.",
                "Inclui interface Pure Liquid Glass, 9 idiomas, sincronização Wi-Fi Android e livretos imprimíveis com runtime integrado.");
    }

    public String setupStepWelcome() {
        return pick(lang, "ようこそ", "Welcome", "欢迎", "歡迎", "시작", "Inicio", "Bienvenue", "Willkommen", "Início");
    }

    public String setupStepOptions() {
        return pick(lang, "インストール先", "Location", "安装位置", "安裝位置", "설치 경로", "Ubicación", "Emplacement", "Speicherort", "Local");
    }

    public String setupStepInstalling() {
        return pick(lang, "インストール中", "Installing", "正在安装", "正在安裝", "설치 중", "Instalando", "Installation", "Installiere", "Instalando");
    }

    public String setupStepDone() {
        return pick(lang, "完了", "Complete", "完成", "完成", "완료", "Listo", "Terminé", "Fertig", "Concluído");
    }

    public String setupBtnNext() {
        return pick(lang, "次へ進む", "Continue", "下一步", "下一步", "다음", "Continuar", "Continuer", "Weiter", "Continuar");
    }

    public String setupBtnBack() {
        return pick(lang, "戻る", "Back", "返回", "返回", "이전", "Atrás", "Retour", "Zurück", "Voltar");
    }

    public String setupBtnInstallNow() {
        return pick(lang, "今すぐインストール", "Install Now", "立即安装", "立即安裝", "지금 설치", "Instalar ahora", "Installer maintenant", "Jetzt installieren", "Instalar agora");
    }

    public String setupBtnBrowse() {
        return pick(lang, "フォルダ選択...", "Browse...", "浏览...", "瀏覽...", "찾아보기...", "Examinar...", "Parcourir...", "Durchsuchen...", "Procurar...");
    }

    public String setupOptDesktopIcon() {
        return pick(lang, "デスクトップにショートカットを作成", "Create Desktop shortcut", "创建桌面快捷方式", "建立桌面捷徑", "바탕 화면 바로 가기 만들기", "Crear acceso directo en el escritorio", "Créer un raccourci sur le Bureau", "Desktop-Verknüpfung erstellen", "Criar atalho na Área de Trabalho");
    }

    public String setupOptStartMenu() {
        return pick(lang, "スタートメニューに登録", "Add to Windows Start Menu", "添加到开始菜单", "新增至開始功能表", "시작 메뉴에 등록", "Añadir al Menú Inicio", "Ajouter au menu Démarrer", "Zum Startmenü hinzufügen", "Adicionar ao Menu Iniciar");
    }

    public String setupOptRegistryUninstall() {
        return pick(lang, "Windows「インストール済みアプリ」へ登録（標準アンインストール対応）", "Register in Windows Installed Apps (clean uninstaller)", "注册到 Windows 已安装应用列表（支持标准卸载）", "註冊至 Windows 已安裝應用程式（支援標準解除安裝）", "Windows 설치된 앱 목록에 등록 (깔끔한 제거 지원)", "Registrar en Aplicaciones instaladas de Windows", "Inscrire dans Applications installées Windows", "In Windows Installierte Apps registrieren", "Registrar em Aplicativos Instalados do Windows");
    }

    public String setupOptLaunchAfter() {
        return pick(lang, "完了後に Family Travel Planner を起動", "Launch Family Travel Planner after setup", "安装完成后立即启动应用", "安裝完成後立即啟動程式", "설치 완료 후 앱 실행", "Iniciar Family Travel Planner al finalizar", "Lancer Family Travel Planner après l'installation", "App nach der Einrichtung starten", "Iniciar Family Travel Planner ao concluir");
    }

    public String setupDoneHeading() {
        return pick(lang, "インストールが完了しました！", "Installation Complete!", "安装已成功完成！", "安裝已成功完成！", "설치가 완료되었습니다!", "¡Instalación completada!", "Installation terminée !", "Installation abgeschlossen!", "Instalação concluída!");
    }

    public String setupBtnLaunchFinish() {
        return pick(lang, "起動して完了", "Launch & Finish", "启动并完成", "啟動並完成", "실행 및 완료", "Iniciar y finalizar", "Lancer et terminer", "Starten & Beenden", "Iniciar e concluir");
    }

    public String setupBtnClose() {
        return pick(lang, "閉じる", "Close", "关闭", "關閉", "닫기", "Cerrar", "Fermer", "Schließen", "Fechar");
    }

    public String setupStepInitialConfig() {
        return pick(lang, "初期設定", "Initial Setup", "初始设置", "初始設定", "초기 설정", "Ajuste inicial", "Configuration", "Einrichtung", "Ajuste inicial");
    }

    public String setupInitialHeading() {
        return pick(lang,
                "インストール前の初期設定（プレビュー即時反映）",
                "Configure Your Workspace Before Installing",
                "安装前初始配置（实时预览）",
                "安裝前初始設定（即時預覽）",
                "설치 전 초기 설정 (실시간 미리보기)",
                "Configura tu espacio antes de instalar",
                "Configurez votre espace avant l'installation",
                "Arbeitsbereich vor der Installation einrichten",
                "Configure seu espaço antes de instalar");
    }

    public String setupOwnerLabel() {
        return pick(lang,
                "代表者・家族リーダー名",
                "Lead Traveler / Owner Name",
                "家庭代表 / 领队名称",
                "家庭代表 / 領隊名稱",
                "대표 여행자 이름",
                "Nombre del responsable",
                "Nom du responsable",
                "Name der Hauptperson",
                "Nome do responsável");
    }

    public String setupLanUrlLabel() {
        return pick(lang,
                "Android LAN 同期サーバーURL（任意）",
                "Android LAN Sync URL (optional)",
                "Android 局域网同步地址（可选）",
                "Android 區網同步網址（選填）",
                "Android LAN 동기화 URL (선택)",
                "URL sincronización LAN Android",
                "URL synchro LAN Android",
                "Android-LAN-Sync-URL (optional)",
                "URL de sincronização LAN Android");
    }

    public String setupStarterTripOpt() {
        return pick(lang,
                "サンプルの家族旅行プランを初期作成する",
                "Create a starter family trip itinerary",
                "初始化示例家庭旅行行程",
                "建立範例家庭旅行行程",
                "샘플 가족 여행 일정 함께 만들기",
                "Crear un itinerario familiar inicial",
                "Créer un voyage familial d'exemple",
                "Beispiel-Familienreise vorab anlegen",
                "Criar um roteiro familiar inicial");
    }

    public String setupGlassModeLight() {
        return pick(lang, "ライトグラス", "Light Glass", "浅色玻璃", "淺色玻璃", "라이트 글래스", "Cristal claro", "Verre clair", "Helles Glas", "Vidro claro");
    }

    public String setupGlassModeDark() {
        return pick(lang, "ダークグラス", "Dark Glass", "深色玻璃", "深色玻璃", "다크 글래스", "Cristal oscuro", "Verre sombre", "Dunkles Glas", "Vidro escuro");
    }

    public String setupPreviewBadge() {
        return pick(lang,
                "この初期設定は %APPDATA% に保存され、初回起動時から即適用されます。",
                "Saved straight into %APPDATA% so the app launches already configured.",
                "配置将直接写入 %APPDATA%，安装后打开即可使用。",
                "設定將直接寫入 %APPDATA%，安裝後開啟即可使用。",
                "설정이 %APPDATA%에 바로 저장되어 첫 실행부터 즉시 적용됩니다.",
                "Se guarda en %APPDATA% para iniciar la aplicación ya configurada.",
                "Enregistré dans %APPDATA% pour un premier lancement prêt à l'emploi.",
                "Wird direkt in %APPDATA% gespeichert und beim Start sofort geladen.",
                "Salvo direto em %APPDATA% para iniciar o app já configurado.");
    }

    public String setupSavePrefsProgress() {
        return pick(lang,
                "初期設定を %APPDATA% へ保存中...",
                "Writing initial workspace preferences...",
                "正在保存初始工作区设置...",
                "正在儲存初始工作區設定...",
                "초기 작업 공간 설정 저장 중...",
                "Guardando configuración inicial...",
                "Enregistrement de la configuration initiale...",
                "Startkonfiguration wird gespeichert...",
                "Salvando configuração inicial...");
    }

    public String setupUninstallTitle() {
        return pick(lang, "アンインストール", "Uninstall Family Travel Planner", "卸载向导", "解除安裝精靈", "프로그램 제거", "Desinstalar", "Désinstaller", "Deinstallieren", "Desinstalar");
    }

    public String setupUninstallPrompt() {
        return pick(lang, "ショートカット・登録情報およびインストール先フォルダを削除しますか？（旅行データは %APPDATA% に安全に保持されます）", "Remove shortcuts, app registration, and program files? Your saved trips in %APPDATA% remain safe.", "将删除快捷方式、注册信息与程序文件（您保存在 %APPDATA% 的行程数据不受影响）。", "將移除捷徑、登錄資訊與程式檔案（您儲存在 %APPDATA% 的行程資料會安全保留）。", "바로 가기, 앱 등록 및 프로그램 파일을 제거할까요? (%APPDATA%의 여행 데이터는 안전하게 유지됩니다)", "¿Eliminar accesos directos y archivos de programa? Tus viajes en %APPDATA% se conservan.", "Supprimer les raccourcis et fichiers du programme ? Vos voyages dans %APPDATA% sont conservés.", "Verknüpfungen und Programmdateien entfernen? Ihre Reisedaten in %APPDATA% bleiben erhalten.", "Remover atalhos e arquivos do programa? Suas viagens em %APPDATA% permanecem salvas.");
    }
}
