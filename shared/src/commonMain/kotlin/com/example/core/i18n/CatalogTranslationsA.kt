package com.example.core.i18n

import com.example.core.designsystem.CustomGlyphs
import com.example.data.prefs.ExpressiveThemeId
import com.example.service.AiPresetsCatalog
import com.example.service.AiShioriStylePreset

object CatalogTranslations {

    fun localizedThemeName(themeId: ExpressiveThemeId, language: AppLanguage): String {
        val eff = AppLanguage.resolveEffective(language)
        return when (themeId) {
            ExpressiveThemeId.SAKURA_INDIGO -> when (eff) {
                AppLanguage.JA -> "サクラ・インディゴ"
                AppLanguage.EN -> "Sakura Indigo"
                AppLanguage.ZH_CN -> "樱花靛蓝"
                AppLanguage.ZH_TW -> "櫻花靛藍"
                AppLanguage.KO -> "사쿠라 인디고"
                AppLanguage.ES -> "Índigo Sakura"
                AppLanguage.FR -> "Indigo Sakura"
                AppLanguage.DE -> "Sakura Indigo"
                AppLanguage.PT -> "Índigo Sakura"
                else -> "Sakura Indigo"
            }
            ExpressiveThemeId.TAISHO_ROMAN -> when (eff) {
                AppLanguage.JA -> "大正ロマン・茜"
                AppLanguage.EN -> "Taisho Crimson"
                AppLanguage.ZH_CN -> "大正浪漫茜红"
                AppLanguage.ZH_TW -> "大正浪漫茜紅"
                AppLanguage.KO -> "다이쇼 로망 크림슨"
                AppLanguage.ES -> "Carmesí Taisho"
                AppLanguage.FR -> "Carmin Taisho"
                AppLanguage.DE -> "Taisho Karmesin"
                AppLanguage.PT -> "Carmesim Taisho"
                else -> "Taisho Crimson"
            }
            ExpressiveThemeId.CYBER_NEON -> when (eff) {
                AppLanguage.JA -> "オーロラ・サイバー"
                AppLanguage.EN -> "Aurora Cyber"
                AppLanguage.ZH_CN -> "极光赛博"
                AppLanguage.ZH_TW -> "極光賽博"
                AppLanguage.KO -> "오로라 사이버"
                AppLanguage.ES -> "Ciber Aurora"
                AppLanguage.FR -> "Cyber Aurore"
                AppLanguage.DE -> "Aurora Cyber"
                AppLanguage.PT -> "Cyber Aurora"
                else -> "Aurora Cyber"
            }
            ExpressiveThemeId.FOREST_PICNIC -> when (eff) {
                AppLanguage.JA -> "フォレスト・ピクニック"
                AppLanguage.EN -> "Forest Picnic"
                AppLanguage.ZH_CN -> "森林野餐"
                AppLanguage.ZH_TW -> "森林野餐"
                AppLanguage.KO -> "포레스트 피크닉"
                AppLanguage.ES -> "Picnic en el Bosque"
                AppLanguage.FR -> "Pique-nique Forêt"
                AppLanguage.DE -> "Waldpicknick"
                AppLanguage.PT -> "Piquenique na Floresta"
                else -> "Forest Picnic"
            }
            ExpressiveThemeId.COSMIC_SPACE -> when (eff) {
                AppLanguage.JA -> "コズミック・ナイト"
                AppLanguage.EN -> "Cosmic Night"
                AppLanguage.ZH_CN -> "星海深空"
                AppLanguage.ZH_TW -> "星海深空"
                AppLanguage.KO -> "코스믹 나이트"
                AppLanguage.ES -> "Noche Cósmica"
                AppLanguage.FR -> "Nuit Cosmique"
                AppLanguage.DE -> "Kosmische Nacht"
                AppLanguage.PT -> "Noite Cósmica"
                else -> "Cosmic Night"
            }
            ExpressiveThemeId.SUNSET_RESORT -> when (eff) {
                AppLanguage.JA -> "サンセット・リゾート"
                AppLanguage.EN -> "Sunset Resort"
                AppLanguage.ZH_CN -> "日落度假"
                AppLanguage.ZH_TW -> "日落度假"
                AppLanguage.KO -> "선셋 리조트"
                AppLanguage.ES -> "Resort Atardecer"
                AppLanguage.FR -> "Coucher de Soleil"
                AppLanguage.DE -> "Sunset Resort"
                AppLanguage.PT -> "Resort Pôr do Sol"
                else -> "Sunset Resort"
            }
            ExpressiveThemeId.KYOTO_MATCHA -> when (eff) {
                AppLanguage.JA -> "京都・抹茶モダン"
                AppLanguage.EN -> "Kyoto Matcha"
                AppLanguage.ZH_CN -> "京都抹茶雅韵"
                AppLanguage.ZH_TW -> "京都抹茶雅韻"
                AppLanguage.KO -> "교토 말차 모던"
                AppLanguage.ES -> "Matcha de Kioto"
                AppLanguage.FR -> "Matcha de Kyoto"
                AppLanguage.DE -> "Kyoto Matcha"
                AppLanguage.PT -> "Matcha de Kyoto"
                else -> "Kyoto Matcha"
            }
        }
    }

    fun localizedThemeTagline(themeId: ExpressiveThemeId, language: AppLanguage): String {
        val eff = AppLanguage.resolveEffective(language)
        return when (themeId) {
            ExpressiveThemeId.SAKURA_INDIGO -> when (eff) {
                AppLanguage.JA -> "春風と夜空の澄んだグラデーション"
                AppLanguage.EN -> "Crisp gradient of spring breeze and night sky"
                AppLanguage.ZH_CN -> "春风与夜空的清澈渐变"
                AppLanguage.ZH_TW -> "春風與夜空的澄澈漸層"
                AppLanguage.KO -> "봄바람과 밤하늘의 맑은 그라데이션"
                AppLanguage.ES -> "Degradado nítido de brisa primaveral y cielo nocturno"
                AppLanguage.FR -> "Dégradé pur de brise printanière et ciel nocturne"
                AppLanguage.DE -> "Klarer Verlauf aus Frühlingsbrise und Nachthimmel"
                AppLanguage.PT -> "Gradiente nítido de brisa de primavera e céu noturno"
                else -> "Crisp gradient of spring breeze and night sky"
            }
            ExpressiveThemeId.TAISHO_ROMAN -> when (eff) {
                AppLanguage.JA -> "和のぬくもりと琥珀の湯けむり"
                AppLanguage.EN -> "Warm Japanese heritage and amber hot-spring mist"
                AppLanguage.ZH_CN -> "和风温润与琥珀温泉雾霭"
                AppLanguage.ZH_TW -> "和風溫潤與琥珀溫泉霧靄"
                AppLanguage.KO -> "전통의 온기와 호박빛 온천 김"
                AppLanguage.ES -> "Calidez tradicional japonesa y bruma termal ámbar"
                AppLanguage.FR -> "Chaleur japonaise et brume thermale ambrée"
                AppLanguage.DE -> "Japanische Wärme und bernsteinfarbener Thermalnebel"
                AppLanguage.PT -> "Calor japonês tradicional e névoa termal âmbar"
                else -> "Warm Japanese heritage and amber hot-spring mist"
            }
            ExpressiveThemeId.CYBER_NEON -> when (eff) {
                AppLanguage.JA -> "鮮烈なシアンとネオンバイオレット"
                AppLanguage.EN -> "Vivid cyan and neon violet glow"
                AppLanguage.ZH_CN -> "炫彩青绿与霓虹紫光"
                AppLanguage.ZH_TW -> "炫彩青綠與霓虹紫光"
                AppLanguage.KO -> "선명한 시안과 네온 바이올렛"
                AppLanguage.ES -> "Cian vibrante y brillo violeta neón"
                AppLanguage.FR -> "Cyan vif et éclat violet néon"
                AppLanguage.DE -> "Lebhaftes Cyan und Neon-Violett"
                AppLanguage.PT -> "Ciano vívido e brilho violeta neon"
                else -> "Vivid cyan and neon violet glow"
            }
            ExpressiveThemeId.FOREST_PICNIC -> when (eff) {
                AppLanguage.JA -> "新緑と陽光が弾むアウトドア"
                AppLanguage.EN -> "Fresh greenery and sunlit outdoor energy"
                AppLanguage.ZH_CN -> "新绿与阳光跃动的户外风格"
                AppLanguage.ZH_TW -> "新綠與陽光躍動的戶外風格"
                AppLanguage.KO -> "신록과 햇살이 어우러진 아웃도어"
                AppLanguage.ES -> "Verde fresco y energía soleada al aire libre"
                AppLanguage.FR -> "Verdure fraîche et lumière du plein air"
                AppLanguage.DE -> "Frisches Grün und sonnige Outdoor-Stimmung"
                AppLanguage.PT -> "Verde fresco e energia ensolarada ao ar livre"
                else -> "Fresh greenery and sunlit outdoor energy"
            }
            ExpressiveThemeId.COSMIC_SPACE -> when (eff) {
                AppLanguage.JA -> "深海と星空の静謐なガラス"
                AppLanguage.EN -> "Serene glass inspired by deep sea and starlight"
                AppLanguage.ZH_CN -> "深海与星空的静谧玻璃质感"
                AppLanguage.ZH_TW -> "深海與星空的靜謐玻璃質感"
                AppLanguage.KO -> "심해와 별빛의 고요한 글래스"
                AppLanguage.ES -> "Cristal sereno entre mar profundo y estrellas"
                AppLanguage.FR -> "Verre paisible entre abysses et ciel étoilé"
                AppLanguage.DE -> "Ruhiges Glas aus Tiefsee und Sternenlicht"
                AppLanguage.PT -> "Vidro sereno inspirado no mar profundo e estrelas"
                else -> "Serene glass inspired by deep sea and starlight"
            }
            ExpressiveThemeId.SUNSET_RESORT -> when (eff) {
                AppLanguage.JA -> "夕凪とコーラルが溶ける海辺の光"
                AppLanguage.EN -> "Evening calm and coral twilight over the shore"
                AppLanguage.ZH_CN -> "暮色珊瑚海滨光影"
                AppLanguage.ZH_TW -> "暮色珊瑚海濱光影"
                AppLanguage.KO -> "노을과 코랄빛이 녹아드는 해변"
                AppLanguage.ES -> "Calma vespertina y luz coral frente al mar"
                AppLanguage.FR -> "Calme du soir et reflets corail sur la plage"
                AppLanguage.DE -> "Abendstille und Korallenlicht am Meer"
                AppLanguage.PT -> "Calmaria do entardecer e luz coral à beira-mar"
                else -> "Evening calm and coral twilight over the shore"
            }
            ExpressiveThemeId.KYOTO_MATCHA -> when (eff) {
                AppLanguage.JA -> "深緑の茶庭と金箔の上質な静けさ"
                AppLanguage.EN -> "Deep tea-garden green with refined gold accents"
                AppLanguage.ZH_CN -> "深绿茶庭与金箔的雅致静谧"
                AppLanguage.ZH_TW -> "深綠茶庭與金箔的雅致靜謐"
                AppLanguage.KO -> "짙은 차 정원과 금박의 고요한 품격"
                AppLanguage.ES -> "Verde profundo de jardín de té con toques dorados"
                AppLanguage.FR -> "Vert profond de jardin de thé et touches dorées"
                AppLanguage.DE -> "Tiefes Teegarten-Grün mit edlen Goldakzenten"
                AppLanguage.PT -> "Verde profundo de jardim de chá e detalhes dourados"
                else -> "Deep tea-garden green with refined gold accents"
            }
        }
    }

    fun localizedShioriTemplateTitle(id: String, language: AppLanguage): String {
        val eff = AppLanguage.resolveEffective(language)
        return when (id) {
            "magazine_a4" -> when (eff) {
                AppLanguage.JA -> "トラベルマガジン"
                AppLanguage.EN -> "Travel Magazine"
                AppLanguage.ZH_CN -> "旅行杂志"
                AppLanguage.ZH_TW -> "旅行雜誌"
                AppLanguage.KO -> "트래블 매거진"
                AppLanguage.ES -> "Revista de Viajes"
                AppLanguage.FR -> "Magazine Voyage"
                AppLanguage.DE -> "Reisemagazin"
                AppLanguage.PT -> "Revista de Viagem"
                else -> "Travel Magazine"
            }
            "craft_note" -> when (eff) {
                AppLanguage.JA -> "旅ノート＆スタンプ帖"
                AppLanguage.EN -> "Craft Note & Stamps"
                AppLanguage.ZH_CN -> "旅行手账与印章册"
                AppLanguage.ZH_TW -> "旅行手帳與印章冊"
                AppLanguage.KO -> "여행 노트 & 스탬프북"
                AppLanguage.ES -> "Cuaderno Craft y Sellos"
                AppLanguage.FR -> "Carnet Craft & Tampons"
                AppLanguage.DE -> "Reisenotiz & Stempel"
                AppLanguage.PT -> "Caderno Craft e Carimbos"
                else -> "Craft Note & Stamps"
            }
            "wa_modern" -> when (eff) {
                AppLanguage.JA -> "和モダン旅館パンフ"
                AppLanguage.EN -> "Modern Ryokan Pamphlet"
                AppLanguage.ZH_CN -> "和风现代旅馆手册"
                AppLanguage.ZH_TW -> "和風現代旅館手冊"
                AppLanguage.KO -> "모던 료칸 팸플릿"
                AppLanguage.ES -> "Folleto Ryokan Moderno"
                AppLanguage.FR -> "Brochure Ryokan Moderne"
                AppLanguage.DE -> "Moderner Ryokan-Prospekt"
                AppLanguage.PT -> "Folheto Ryokan Moderno"
                else -> "Modern Ryokan Pamphlet"
            }
            "kids_explorer" -> when (eff) {
                AppLanguage.JA -> "キッズ探検ブック"
                AppLanguage.EN -> "Kids Explorer Book"
                AppLanguage.ZH_CN -> "儿童探险手册"
                AppLanguage.ZH_TW -> "兒童探險手冊"
                AppLanguage.KO -> "키즈 탐험 북"
                AppLanguage.ES -> "Libro Explorador Infantil"
                AppLanguage.FR -> "Carnet Explorateur Enfants"
                AppLanguage.DE -> "Kinder-Entdeckerbuch"
                AppLanguage.PT -> "Guia Explorador Infantil"
                else -> "Kids Explorer Book"
            }
            "pocket_a5" -> when (eff) {
                AppLanguage.JA -> "ポケットA5折りたたみ"
                AppLanguage.EN -> "Pocket A5 Foldable"
                AppLanguage.ZH_CN -> "便携A5折叠手册"
                AppLanguage.ZH_TW -> "便攜A5摺疊手冊"
                AppLanguage.KO -> "포켓 A5 접이식"
                AppLanguage.ES -> "Plegable de Bolsillo A5"
                AppLanguage.FR -> "Dépliant Poche A5"
                AppLanguage.DE -> "A5-Taschenfaltblatt"
                AppLanguage.PT -> "Dobrável de Bolso A5"
                else -> "Pocket A5 Foldable"
            }
            else -> when (eff) {
                AppLanguage.JA -> "北欧ミニマル省インク"
                AppLanguage.EN -> "Nordic Minimal Eco-Ink"
                AppLanguage.ZH_CN -> "北欧极简省墨版"
                AppLanguage.ZH_TW -> "北歐極簡省墨版"
                AppLanguage.KO -> "북유럽 미니멀 절약 잉크"
                AppLanguage.ES -> "Nórdico Minimalista Eco"
                AppLanguage.FR -> "Minimaliste Nordique Éco"
                AppLanguage.DE -> "Nordisch Minimal Spar-Tinte"
                AppLanguage.PT -> "Nórdico Minimalista Eco"
                else -> "Nordic Minimal Eco-Ink"
            }
        }
    }

    fun localizedShioriTemplateSubtitle(id: String, language: AppLanguage): String {
        val eff = AppLanguage.resolveEffective(language)
        return when (id) {
            "magazine_a4" -> when (eff) {
                AppLanguage.JA -> "雑誌見開き風・カラーA4決定版"
                AppLanguage.EN -> "Editorial spread layout · full-color A4"
                AppLanguage.ZH_CN -> "杂志跨页排版 · 彩色A4标准版"
                AppLanguage.ZH_TW -> "雜誌跨頁排版 · 彩色A4標準版"
                AppLanguage.KO -> "잡지 펼침 레이아웃 · 컬러 A4"
                AppLanguage.ES -> "Maquetación editorial · A4 a color"
                AppLanguage.FR -> "Mise en page magazine · A4 couleur"
                AppLanguage.DE -> "Magazin-Layout · vollfarbiges A4"
                AppLanguage.PT -> "Layout editorial · A4 colorido"
                else -> "Editorial spread layout · full-color A4"
            }
            "craft_note" -> when (eff) {
                AppLanguage.JA -> "クラフト手帳風・切り取り切符デザイン"
                AppLanguage.EN -> "Scrapbook style with ticket-stub borders"
                AppLanguage.ZH_CN -> "牛皮纸手账风 · 撕票边框设计"
                AppLanguage.ZH_TW -> "牛皮紙手帳風 · 撕票邊框設計"
                AppLanguage.KO -> "크래프트 수첩 · 티켓 절취선 디자인"
                AppLanguage.ES -> "Estilo cuaderno craft con bordes de boleto"
                AppLanguage.FR -> "Style carnet craft avec bordures billet"
                AppLanguage.DE -> "Craft-Notizbuch mit Ticket-Stanzung"
                AppLanguage.PT -> "Estilo caderno craft com bordas de bilhete"
                else -> "Scrapbook style with ticket-stub borders"
            }
            "wa_modern" -> when (eff) {
                AppLanguage.JA -> "青い波の和柄・温泉やごちそうの旅に"
                AppLanguage.EN -> "Seigaiha SVG motif · ideal for hot springs & dining"
                AppLanguage.ZH_CN -> "青海波SVG纹样 · 适合温泉与美食"
                AppLanguage.ZH_TW -> "青海波SVG紋樣 · 適合溫泉與美食"
                AppLanguage.KO -> "세이가이하 SVG 문양 · 온천과 미식용"
                AppLanguage.ES -> "Motivo SVG Seigaiha · ideal para onsen"
                AppLanguage.FR -> "Motif SVG Seigaiha · idéal onsen et gastronomie"
                AppLanguage.DE -> "Seigaiha-SVG-Muster · für Onsen & Kulinarik"
                AppLanguage.PT -> "Motivo SVG Seigaiha · ideal para termas"
                else -> "Seigaiha SVG motif · ideal for hot springs & dining"
            }
            "kids_explorer" -> when (eff) {
                AppLanguage.JA -> "大きな文字＆印刷ビンゴカード付き"
                AppLanguage.EN -> "Large readable type & printable bingo card"
                AppLanguage.ZH_CN -> "大字体设计 · 含可打印宾果卡"
                AppLanguage.ZH_TW -> "大字體設計 · 含可列印賓果卡"
                AppLanguage.KO -> "큰 글자 & 인쇄용 빙고 카드 포함"
                AppLanguage.ES -> "Texto grande y tarjeta de bingo imprimible"
                AppLanguage.FR -> "Grands caractères et grille bingo imprimable"
                AppLanguage.DE -> "Große Schrift & druckbare Bingo-Karte"
                AppLanguage.PT -> "Texto grande e cartela de bingo imprimível"
                else -> "Large readable type & printable bingo card"
            }
            "pocket_a5" -> when (eff) {
                AppLanguage.JA -> "持ち歩き2段組・超コンパクト構成"
                AppLanguage.EN -> "2-column portable layout · ultra compact"
                AppLanguage.ZH_CN -> "双栏便携排版 · 超紧凑结构"
                AppLanguage.ZH_TW -> "雙欄便攜排版 · 超緊湊結構"
                AppLanguage.KO -> "휴대용 2단 구성 · 초소형 편집"
                AppLanguage.ES -> "Diseño portátil a 2 columnas · compacto"
                AppLanguage.FR -> "Mise en page portable 2 colonnes · compact"
                AppLanguage.DE -> "Tragbares 2-Spalten-Layout · kompakt"
                AppLanguage.PT -> "Layout portátil 2 colunas · compacto"
                else -> "2-column portable layout · ultra compact"
            }
            else -> when (eff) {
                AppLanguage.JA -> "白黒プリンタでもくっきり美しい"
                AppLanguage.EN -> "Crisp line-art optimized for B&W printers"
                AppLanguage.ZH_CN -> "黑白打印机也能清晰精致呈现"
                AppLanguage.ZH_TW -> "黑白印表機也能清晰精緻呈現"
                AppLanguage.KO -> "흑백 프린터에서도 선명한 미니멀 디자인"
                AppLanguage.ES -> "Líneas nítidas ideales para impresión B/N"
                AppLanguage.FR -> "Lignes nettes optimisées impression N&B"
                AppLanguage.DE -> "Klare Linien für Schwarz-Weiß-Drucker"
                AppLanguage.PT -> "Linhas nítidas para impressão P&B"
                else -> "Crisp line-art optimized for B&W printers"
            }
        }
    }

    fun localizedShioriPaperLabel(id: String, language: AppLanguage): String {
        val eff = AppLanguage.resolveEffective(language)
        return when (id) {
            "a4_portrait" -> when (eff) {
                AppLanguage.JA -> "A4 縦"
                AppLanguage.EN -> "A4 Portrait"
                AppLanguage.ZH_CN -> "A4 竖版"
                AppLanguage.ZH_TW -> "A4 直式"
                AppLanguage.KO -> "A4 세로"
                AppLanguage.ES -> "A4 Vertical"
                AppLanguage.FR -> "A4 Portrait"
                AppLanguage.DE -> "A4 Hochformat"
                AppLanguage.PT -> "A4 Retrato"
                else -> "A4 Portrait"
            }
            "a4_landscape" -> when (eff) {
                AppLanguage.JA -> "A4 横見開き"
                AppLanguage.EN -> "A4 Spread"
                AppLanguage.ZH_CN -> "A4 横版跨页"
                AppLanguage.ZH_TW -> "A4 橫式跨頁"
                AppLanguage.KO -> "A4 가로 펼침"
                AppLanguage.ES -> "A4 Horizontal"
                AppLanguage.FR -> "A4 Paysage"
                AppLanguage.DE -> "A4 Querformat"
                AppLanguage.PT -> "A4 Paisagem"
                else -> "A4 Spread"
            }
            else -> when (eff) {
                AppLanguage.JA -> "A5 コンパクト"
                AppLanguage.EN -> "A5 Compact"
                AppLanguage.ZH_CN -> "A5 便携"
                AppLanguage.ZH_TW -> "A5 輕巧"
                AppLanguage.KO -> "A5 콤팩트"
                AppLanguage.ES -> "A5 Compacto"
                AppLanguage.FR -> "A5 Compact"
                AppLanguage.DE -> "A5 Kompakt"
                AppLanguage.PT -> "A5 Compacto"
                else -> "A5 Compact"
            }
        }
    }

    fun localizedAiShioriStylePresets(language: AppLanguage): List<AiShioriStylePreset> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return AiPresetsCatalog.AI_SHIORI_STYLE_PRESETS
        return AiPresetsCatalog.AI_SHIORI_STYLE_PRESETS.map { preset ->
            val (label, badge, prompt) = when (preset.id) {
                "editorial_magazine" -> when (eff) {
                    AppLanguage.EN -> Triple("Editorial Magazine", "Magazine", "Create a refined 2-column travel magazine feature with issue badge, geometric inline SVG cover graphic, daily timeline bars, budget meter, and gourmet spotlight.")
                    AppLanguage.ZH_CN -> Triple("杂志编辑风", "期刊风", "采用精致双栏旅行杂志版式，包含刊号徽章、几何内联SVG封面图、每日时间轴、预算进度条与美食专栏。")
                    AppLanguage.ZH_TW -> Triple("雜誌編輯風", "期刊風", "採用精緻雙欄旅行雜誌版式，包含刊號徽章、幾何內聯SVG封面圖、每日時間軸、預算進度條與美食專欄。")
                    AppLanguage.KO -> Triple("매거진 에디토리얼", "잡지풍", "세련된 2단 여행 매거진 레이아웃: 호수 배지, 기하학 인라인 SVG 표지, 일별 타임라인, 예산 바 차트, 맛집 특집을 구성하세요.")
                    AppLanguage.ES -> Triple("Revista Editorial", "Revista", "Diseño editorial de 2 columnas con insignia de edición, gráfico SVG de portada, línea de tiempo, gráfico de presupuesto y sección gourmet.")
                    AppLanguage.FR -> Triple("Magazine Éditorial", "Magazine", "Mise en page 2 colonnes raffinée avec badge de numéro, couverture SVG géométrique, chronologie, jauge budget et encart gastronomie.")
                    AppLanguage.DE -> Triple("Reisemagazin", "Magazin", "Edles 2-Spalten-Magazinlayout mit Ausgaben-Badge, geometrischem SVG-Cover, Zeitplan-Leisten, Budgetbalken und Gourmet-Tipps.")
                    else -> Triple("Revista Editorial", "Revista", "Layout editorial em 2 colunas com selo de edição, capa SVG geométrica, linha do tempo diária, barra de orçamento e destaque gastronômico.")
                }
                "craft_ticket_note" -> when (eff) {
                    AppLanguage.EN -> Triple("Craft Note & Ticket", "Journal", "Craft-paper journal style with perforated ticket borders, SVG stamp frames, handwritten margin notes, dotted dividers, and printable packing checkboxes.")
                    AppLanguage.ZH_CN -> Triple("牛皮手账与车票", "手账风", "牛皮纸与车票打孔虚线设计，包含SVG印章框、手写风笔记栏与可打印行李勾选框。")
                    AppLanguage.ZH_TW -> Triple("牛皮手帳與車票", "手帳風", "牛皮紙與車票打孔虛線設計，包含SVG印章框、手寫風筆記欄與可列印行李勾選框。")
                    AppLanguage.KO -> Triple("여행 노트 & 티켓", "수첩풍", "크래프트지와 티켓 절취선 디자인, SVG 스탬프 프레임, 손글씨 여백 메모, 체크박스 구성.")
                    AppLanguage.ES -> Triple("Cuaderno y Boleto", "Diario", "Estilo papel craft y boleto perforado, marcos de sello SVG, notas manuscritas y casillas imprimibles.")
                    AppLanguage.FR -> Triple("Carnet & Billet", "Carnet", "Style papier craft et billet perforé, tampons SVG, notes manuscrites et cases à cocher imprimables.")
                    AppLanguage.DE -> Triple("Craft-Notiz & Ticket", "Notizbuch", "Kraftpapier-Design mit perforiertem Ticket-Rand, SVG-Stempeln, Notizfeldern und druckbaren Checklisten.")
                    else -> Triple("Caderno & Bilhete", "Diário", "Estilo papel craft e bilhete picotado, carimbos SVG, espaço para notas e caixas de seleção imprimíveis.")
                }
                "wa_modern_onsen" -> when (eff) {
                    AppLanguage.EN -> Triple("Modern Ryokan", "Ryokan", "Japanese luxury ryokan brochure aesthetic with subtle inline SVG seigaiha waves, vermilion & ink palette, vertical accent headers, and dining/onsen boxes.")
                    AppLanguage.ZH_CN -> Triple("和风现代温泉案内", "和风册", "日式高级旅馆画册质感，点缀内联SVG青海波纹样、朱红墨色配色与温泉/膳食介绍框。")
                    AppLanguage.ZH_TW -> Triple("和風現代溫泉導覽", "和風冊", "日式高級旅館畫冊質感，點綴內聯SVG青海波紋樣、朱紅墨色配色與溫泉/膳食介紹框。")
                    AppLanguage.KO -> Triple("모던 료칸 온천 안내", "전통 책자", "고급 일본 료칸 팸플릿 스타일: 세이가이하 SVG 문양, 주홍과 먹색 배색, 온천·식사 안내 박스.")
                    AppLanguage.ES -> Triple("Ryokan Moderno", "Folleto", "Estética de ryokan japonés con ondas SVG Seigaiha, paleta bermellón y tinta, e información termal y gastronómica.")
                    AppLanguage.FR -> Triple("Ryokan Moderne", "Brochure", "Esthétique ryokan japonaise avec vagues SVG Seigaiha, palette vermillon et encre, et encadrés bains et repas.")
                    AppLanguage.DE -> Triple("Moderner Ryokan", "Prospekt", "Japanische Ryokan-Broschüre mit dezenten Seigaiha-SVG-Wellen, Zinnober-Tusche-Farben und Onsen-/Menüboxen.")
                    else -> Triple("Ryokan Moderno", "Folheto", "Estética de ryokan japonês com ondas SVG Seigaiha, paleta vermelhão e nanquim, e quadros de termas e refeições.")
                }
                "kids_adventure_map" -> when (eff) {
                    AppLanguage.EN -> Triple("Kids Explorer Book", "Family", "Kid-friendly explorer booklet with SVG compass & stars, rounded bold cards, mission bingo grid, and an emergency contact cut-out card.")
                    AppLanguage.ZH_CN -> Triple("儿童探险指南", "亲子向", "孩子爱不释手的探险手册，含SVG指南针与星星、大圆角卡片、任务宾果表与防走失紧急联系卡。")
                    AppLanguage.ZH_TW -> Triple("兒童探險指南", "親子向", "孩子愛不釋手的探險手冊，含SVG指南針與星星、大圓角卡片、任務賓果表與防走失緊急聯絡卡。")
                    AppLanguage.KO -> Triple("어린이 탐험 가이드", "가족용", "아이들이 들고 다니고 싶은 탐험 북: SVG 나침반과 별, 큰 카드, 미션 빙고, 미아 방지 비상 연락 카드.")
                    AppLanguage.ES -> Triple("Guía Explorador", "Familiar", "Folleto de aventuras para niños con brújula SVG, tarjetas redondeadas, bingo de misiones y tarjeta de contacto de emergencia.")
                    AppLanguage.FR -> Triple("Guide Explorateur", "Famille", "Carnet d'aventure pour enfants avec boussole SVG, grandes cartes, grille bingo et fiche contact d'urgence.")
                    AppLanguage.DE -> Triple("Kinder-Entdecker", "Familie", "Kinderfreundliches Entdeckerheft mit SVG-Kompass, großen Karten, Missions-Bingo und Notfallkontakt-Karte.")
                    else -> Triple("Guia Explorador", "Família", "Livreto de exploração infantil com bússola SVG, cartões grandes, tabela de bingo e cartão de contato de emergência.")
                }
                "nordic_minimal_mono" -> when (eff) {
                    AppLanguage.EN -> Triple("Nordic Eco-Ink", "B&W Print", "Nordic minimal layout tailored for black-and-white laser printers: crisp hairlines, generous whitespace, strong typography, and line-art SVG illustrations.")
                    AppLanguage.ZH_CN -> Triple("北欧极简省墨", "黑白最优", "专为黑白激光打印机优化的北欧极简风格：细腻线条、充足留白、精致排版与线稿SVG插画。")
                    AppLanguage.ZH_TW -> Triple("北歐極簡省墨", "黑白最優", "專為黑白雷射印表機優化的北歐極簡風格：細膩線條、充足留白、精緻排版與線稿SVG插畫。")
                    AppLanguage.KO -> Triple("북유럽 미니멀 절약형", "흑백 최적", "흑백 프린터에서도 매우 깔끔한 북유럽 미니멀 디자인: 얇은 선, 넉넉한 여백, 선화 SVG 일러스트.")
                    AppLanguage.ES -> Triple("Nórdico Minimal B/N", "Ahorro Tinta", "Diseño minimalista nórdico ideal para impresión B/N: líneas finas, espacios amplios, tipografía clara e ilustraciones SVG lineales.")
                    AppLanguage.FR -> Triple("Nordique Minimal N&B", "Éco-encre", "Design minimaliste nordique optimisé N&B : filets fins, grands blancs, typographie forte et illustrations SVG au trait.")
                    AppLanguage.DE -> Triple("Nordisch Schwarz-Weiß", "Spar-Druck", "Nordisch minimalistisches Design für S/W-Drucker: feine Linien, viel Weißraum und Line-Art-SVG-Grafiken.")
                    else -> Triple("Nórdico Minimal P&B", "Eco-tinta", "Design minimalista nórdico otimizado para impressão P&B: linhas finas, amplo respiro, tipografia limpa e SVG linear.")
                }
                else -> when (eff) {
                    AppLanguage.EN -> Triple("Retro Rail Timetable", "Railfan", "Classic railway timetable booklet featuring SVG station-sign headers, crisp tabular departure grids, transfer notes, and station bento picks.")
                    AppLanguage.ZH_CN -> Triple("复古铁道时刻表", "铁道风", "复古铁路时刻表指南风格，带站名牌SVG页眉、清晰等宽发车表格、换乘备忘与铁路便当推荐。")
                    AppLanguage.ZH_TW -> Triple("復古鐵道時刻表", "鐵道風", "復古鐵路時刻表指南風格，帶站名牌SVG頁眉、清晰等寬發車表格、轉乘備忘與鐵路便當推薦。")
                    AppLanguage.KO -> Triple("레트로 철도 시간표", "기차여행", "클래식 철도 시간표 책자풍: 역명판 SVG 헤더, 정갈한 시각표 그리드, 환승 메모 및 역 도시락 추천.")
                    AppLanguage.ES -> Triple("Horario Ferroviario", "Ferroviario", "Guía retro de horarios ferroviarios con cabecera tipo estación SVG, tabla de salidas, transbordos y gastronomía local.")
                    AppLanguage.FR -> Triple("Indicateur Ferroviaire", "Ferroviaire", "Livret horaire ferroviaire rétro avec panneau de gare SVG, grille horaire précise, notes de correspondance et spécialités.")
                    AppLanguage.DE -> Triple("Retro-Kursbuch", "Bahnreise", "Klassisches Bahn-Kursbuch mit SVG-Bahnhofsschild, präzisem Fahrplanraster, Umsteigehinweisen und Spezialitätenliste.")
                    else -> Triple("Tabela Ferroviária", "Ferrovia", "Livreto retrô de horários de trem com placa de estação SVG, grade de partidas, notas de baldeação e dicas gastronômicas.")
                }
            }
            preset.copy(label = label, badge = badge, prompt = prompt)
        }
    }

    fun localizedGlyphLabel(key: String, language: AppLanguage): String {
        val glyph = CustomGlyphs.resolve(key)
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return glyph.label
        return when (glyph.key) {
            "avatar_fox" -> map9(eff, "Fox", "狐狸", "狐狸", "여우", "Zorro", "Renard", "Fuchs", "Raposa")
            "avatar_bear" -> map9(eff, "Bear", "小熊", "小熊", "곰", "Oso", "Ours", "Bär", "Urso")
            "avatar_rabbit" -> map9(eff, "Rabbit", "兔子", "兔子", "토끼", "Conejo", "Lapin", "Hase", "Coelho")
            "avatar_panda" -> map9(eff, "Panda", "熊猫", "熊貓", "판다", "Panda", "Panda", "Panda", "Panda")
            "avatar_lion" -> map9(eff, "Lion", "狮子", "獅子", "사자", "León", "Lion", "Löwe", "Leão")
            "avatar_penguin" -> map9(eff, "Penguin", "企鹅", "企鵝", "펭귄", "Pingüino", "Pingouin", "Pinguin", "Pinguim")
            "avatar_cat" -> map9(eff, "Cat", "猫咪", "貓咪", "고양이", "Gato", "Chat", "Katze", "Gato")
            "avatar_owl" -> map9(eff, "Owl", "猫头鹰", "貓頭鷹", "부엉이", "Búho", "Hibou", "Eule", "Coruja")
            "avatar_chick" -> map9(eff, "Chick", "小鸡", "小雞", "병아리", "Pollito", "Poussin", "Küken", "Pintinho")
            "avatar_member" -> map9(eff, "Member", "成员", "成員", "멤버", "Miembro", "Membre", "Mitglied", "Membro")
            "avatar_family" -> map9(eff, "Family", "家庭", "家庭", "가족", "Familia", "Famille", "Familie", "Família")
            "weather_sun" -> map9(eff, "Sunny", "晴朗", "晴朗", "맑음", "Soleado", "Ensoleillé", "Sonnig", "Ensolarado")
            "weather_partly_cloudy" -> map9(eff, "Partly Cloudy", "多云", "多雲", "구름 조금", "Parcial", "Éclaircies", "Heiter", "Parcial")
            "weather_cloud" -> map9(eff, "Cloudy", "阴天", "陰天", "흐림", "Nublado", "Nuageux", "Bewölkt", "Nublado")
            "weather_fog" -> map9(eff, "Fog", "有雾", "有霧", "안개", "Niebla", "Brouillard", "Nebel", "Nevoeiro")
            "weather_rain" -> map9(eff, "Rain", "下雨", "下雨", "비", "Lluvia", "Pluie", "Regen", "Chuva")
            "weather_snow" -> map9(eff, "Snow", "下雪", "下雪", "눈", "Nieve", "Neige", "Schnee", "Neve")
            "weather_thunder" -> map9(eff, "Thunder", "雷雨", "雷雨", "뇌우", "Tormenta", "Orage", "Gewitter", "Trovoada")
            "moon_new" -> map9(eff, "New Moon", "新月", "新月", "삭", "Luna Nueva", "Nouvelle Lune", "Neumond", "Lua Nova")
            "moon_crescent" -> map9(eff, "Crescent", "蛾眉月", "眉月", "초승달", "Creciente", "Croissant", "Mondsichel", "Crescente")
            "moon_half" -> map9(eff, "Half Moon", "上弦月", "上弦月", "반달", "Cuarto", "Demi-lune", "Halbmond", "Quarto")
            "moon_gibbous" -> map9(eff, "Gibbous", "盈凸月", "盈凸月", "보름 전", "Gibosa", "Gibbeuse", "Dreiviertel", "Gibosa")
            "moon_full" -> map9(eff, "Full Moon", "满月", "滿月", "보름달", "Luna Llena", "Pleine Lune", "Vollmond", "Lua Cheia")
            "travel_plane" -> map9(eff, "Flight", "飞机", "飛機", "비행기", "Avión", "Avion", "Flugzeug", "Avião")
            "travel_shinkansen" -> map9(eff, "Bullet Train", "新干线", "新幹線", "고속열차", "Tren Bala", "TGV / Shinkansen", "Hochgeschw.-Zug", "Trem-Bala")
            "travel_train" -> map9(eff, "Train", "电车", "電車", "기차", "Tren", "Train", "Zug", "Trem")
            "travel_car" -> map9(eff, "Car", "汽车", "汽車", "자동차", "Coche", "Voiture", "Auto", "Carro")
            "travel_taxi" -> map9(eff, "Taxi", "出租车", "計程車", "택시", "Taxi", "Taxi", "Taxi", "Táxi")
            "travel_hotel" -> map9(eff, "Hotel", "住宿", "住宿", "숙소", "Hotel", "Hôtel", "Hotel", "Hotel")
            "travel_torii" -> map9(eff, "Shrine", "神社景点", "神社景點", "명소", "Santuario", "Sanctuaire", "Schrein", "Santuário")
            "travel_onsen" -> map9(eff, "Hot Spring", "温泉", "溫泉", "온천", "Aguas Termales", "Sources Chaudes", "Thermalbad", "Termas")
            "travel_fireworks" -> map9(eff, "Fireworks", "烟花", "煙火", "불꽃축제", "Fuegos", "Feu d'artifice", "Feuerwerk", "Fogos")
            "travel_park" -> map9(eff, "Theme Park", "乐园", "樂園", "테마파크", "Parque", "Parc", "Freizeitpark", "Parque")
            "travel_mount" -> map9(eff, "Mountain", "山景", "山景", "산·전망", "Montaña", "Montagne", "Berg", "Montanha")
            "food_bento" -> map9(eff, "Dining", "美食便当", "美食便當", "식사·도시락", "Comida", "Repas", "Essen", "Refeição")
            "food_sweet" -> map9(eff, "Sweets", "甜品", "甜點", "디저트", "Postres", "Desserts", "Süßes", "Doces")
            "gift" -> map9(eff, "Souvenir", "伴手礼", "伴手禮", "기념품", "Recuerdos", "Souvenirs", "Souvenir", "Lembrança")
            "backpack" -> map9(eff, "Packing", "行李", "行李", "준비물", "Equipaje", "Bagages", "Gepäck", "Bagagem")
            "baby" -> map9(eff, "Kids", "亲子儿童", "親子兒童", "유아·아동", "Niños", "Enfants", "Kinder", "Crianças")
            "shield" -> map9(eff, "Safety", "安全守护", "安全守護", "안전", "Seguridad", "Sécurité", "Sicherheit", "Segurança")
            "thermometer" -> map9(eff, "Fever", "体温", "體溫", "체온", "Fiebre", "Fièvre", "Fieber", "Febre")
            "hospital" -> map9(eff, "Hospital", "医院", "醫院", "병원", "Hospital", "Hôpital", "Krankenhaus", "Hospital")
            "medical" -> map9(eff, "First Aid", "急救", "急救", "응급처치", "Primeros Aux.", "Premiers Sec.", "Erste Hilfe", "Primeiros Soc.")
            "water" -> map9(eff, "Hydration", "饮水", "飲水", "수분", "Hidratación", "Hydratation", "Wasser", "Hidratação")
            "siren" -> map9(eff, "Siren", "警报", "警報", "경보", "Sirena", "Sirène", "Sirene", "Sirene")
            "whistle" -> map9(eff, "Whistle", "口哨", "哨音", "호루라기", "Silbato", "Sifflet", "Pfeife", "Apito")
            "flashlight" -> map9(eff, "Light", "手电", "手電筒", "손전등", "Linterna", "Lampe", "Taschenlampe", "Lanterna")
            "check_green" -> map9(eff, "Done", "完成", "完成", "완료", "Listo", "Fait", "Fertig", "Feito")
            "warn_amber" -> map9(eff, "Caution", "注意", "注意", "주의", "Aviso", "Attention", "Hinweis", "Atenção")
            "alert_red" -> map9(eff, "Alert", "警戒", "警戒", "경고", "Alerta", "Alerte", "Alarm", "Alerta")
            "wallet" -> map9(eff, "Wallet", "钱包", "錢包", "지갑", "Cartera", "Budget", "Geldbörse", "Carteira")
            "coin" -> map9(eff, "Expense", "费用", "費用", "비용", "Gasto", "Dépense", "Kosten", "Despesa")
            "currency" -> map9(eff, "Currency", "汇率", "匯率", "환율", "Divisas", "Devises", "Währung", "Câmbio")
            "camera" -> map9(eff, "Photo", "照片", "照片", "사진", "Foto", "Photo", "Foto", "Foto")
            "stamp" -> map9(eff, "Stamp", "印章", "印章", "스탬프", "Sello", "Tampon", "Stempel", "Carimbo")
            "capsule" -> map9(eff, "Time Capsule", "时间胶囊", "時光膠囊", "타임캡슐", "Cápsula", "Capsule", "Zeitkapsel", "Cápsula")
            "bingo" -> map9(eff, "Bingo", "宾果", "賓果", "빙고", "Bingo", "Bingo", "Bingo", "Bingo")
            "home" -> map9(eff, "Home", "首页", "首頁", "홈", "Inicio", "Accueil", "Start", "Início")
            "calendar" -> map9(eff, "Schedule", "日程", "日程", "일정", "Horario", "Agenda", "Zeitplan", "Agenda")
            "map" -> map9(eff, "Map", "地图", "地圖", "지도", "Mapa", "Carte", "Karte", "Mapa")
            "pin" -> map9(eff, "Spot", "地点", "地點", "장소", "Lugar", "Lieu", "Ort", "Local")
            "globe" -> map9(eff, "Web Share", "网页分享", "網頁分享", "웹 공유", "Web", "Web", "Web", "Web")
            "chat" -> map9(eff, "Chat", "聊天", "聊天", "채팅", "Chat", "Chat", "Chat", "Chat")
            "sticky" -> map9(eff, "Sticky", "便签", "便利貼", "메모", "Nota", "Mémo", "Notiz", "Nota")
            "sparkles" -> map9(eff, "AI Guide", "AI助手", "AI助理", "AI 가이드", "Guía IA", "Guide IA", "KI-Guide", "Guia IA")
            "telescope" -> map9(eff, "Stargazing", "星空", "星空", "별자리", "Estrellas", "Étoiles", "Sterne", "Estrelas")
            "headphones" -> map9(eff, "Audio Guide", "语音导览", "語音導覽", "오디오", "Audio", "Audio", "Audio", "Áudio")
            "vr_goggles" -> map9(eff, "VR View", "VR全景", "VR全景", "VR 뷰", "Vista VR", "Vue VR", "VR-Ansicht", "Visão VR")
            "gamepad" -> map9(eff, "Mini Games", "小游戏", "小遊戲", "미니게임", "Minijuegos", "Mini-jeux", "Minispiele", "Minijogos")
            "sword" -> map9(eff, "Battle", "对战", "對戰", "배틀", "Batalla", "Combat", "Kampf", "Batalha")
            "brain" -> map9(eff, "Quiz", "问答", "問答", "퀴즈", "Quiz", "Quiz", "Quiz", "Quiz")
            "puzzle" -> map9(eff, "Puzzle", "拼图", "拼圖", "퍼즐", "Puzle", "Puzzle", "Puzzle", "Quebra-cabeça")
            "dice" -> map9(eff, "Dice", "骰子", "骰子", "주사위", "Dado", "Dé", "Würfel", "Dado")
            "trophy" -> map9(eff, "Goal", "成就", "成就", "달성", "Logro", "Succès", "Erfolg", "Conquista")
            "palette" -> map9(eff, "Theme", "主题", "主題", "테마", "Tema", "Thème", "Thema", "Tema")
            "settings" -> map9(eff, "Settings", "设置", "設定", "설정", "Ajustes", "Paramètres", "Einstellungen", "Ajustes")
            "lock" -> map9(eff, "Lock", "锁定", "鎖定", "잠금", "Bloqueo", "Verrou", "Sperre", "Bloqueio")
            "sync" -> map9(eff, "Sync", "同步", "同步", "동기화", "Sincronizar", "Synchro", "Sync", "Sincronizar")
            "bluetooth" -> "Bluetooth"
            "device" -> map9(eff, "Device", "设备", "裝置", "기기", "Dispositivo", "Appareil", "Gerät", "Dispositivo")
            "bolt" -> map9(eff, "Power", "电源", "電源", "전원", "Energía", "Énergie", "Strom", "Energia")
            "star" -> map9(eff, "Favorite", "收藏", "收藏", "즐겨찾기", "Favorito", "Favori", "Favorit", "Favorito")
            "search" -> map9(eff, "Search", "搜索", "搜尋", "검색", "Buscar", "Rechercher", "Suche", "Buscar")
            "printer" -> map9(eff, "Print", "打印", "列印", "인쇄", "Imprimir", "Imprimer", "Drucken", "Imprimir")
            "book_open" -> map9(eff, "Booklet", "手册", "手冊", "가이드북", "Folleto", "Livret", "Heft", "Livreto")
            "code_spark" -> map9(eff, "AI Code", "AI代码", "AI程式碼", "AI 코드", "Código IA", "Code IA", "KI-Code", "Código IA")
            "compass_rose" -> map9(eff, "Compass", "指南针", "指南針", "나침반", "Brújula", "Boussole", "Kompass", "Bússola")
            "check_shield" -> map9(eff, "Verified", "已验证", "已驗證", "검증됨", "Verificado", "Vérifié", "Geprüft", "Verificado")
            else -> glyph.label
        }
    }

    fun localizedKeepAndroidOpenShareMessage(language: AppLanguage = AppLanguage.EN): String {
        val url = "https://keepandroidopen.org"
        val tag = "#KeepAndroidOpen #Android"
        return when (AppLanguage.resolveEffective(language)) {
            AppLanguage.JA -> buildString {
                appendLine("Androidの自由なアプリ導入（サイドロード・GitHub Releases・Obtainium・Shizuku連携等の独立配布）を守ろう。")
                appendLine("端末の所有者が自分で選んだアプリを自由にインストールできるオープンなAndroidの未来を支持します。")
                appendLine()
                appendLine("詳細・賛同はこちら: $url")
                append(tag)
            }
            AppLanguage.EN -> buildString {
                appendLine("Keep Android Open: protect open APK distribution, sideloading, GitHub Releases, Obtainium, and Shizuku tools.")
                appendLine("Device owners should always be free to install software of their choice.")
                appendLine()
                appendLine("Learn more: $url")
                append(tag)
            }
            AppLanguage.ZH_CN -> buildString {
                appendLine("守护开放的 Android：支持自由 APK 安装、侧载、GitHub Releases、Obtainium 与 Shizuku 生态。")
                appendLine("设备所有者应当始终有权自由选择并安装自己信赖的软件。")
                appendLine()
                appendLine("了解更多与支持行动: $url")
                append(tag)
            }
            AppLanguage.ZH_TW -> buildString {
                appendLine("守護開放的 Android：支持自由 APK 安裝、側載、GitHub Releases、Obtainium 與 Shizuku 生態。")
                appendLine("裝置擁有者應始終有權自由選擇並安裝自己信賴的軟體。")
                appendLine()
                appendLine("了解更多與響應連署: $url")
                append(tag)
            }
            AppLanguage.KO -> buildString {
                appendLine("개방형 Android 지키기: 자유로운 APK 배포, 사이드로딩, GitHub Releases, Obtainium, Shizuku 생태계를 응원합니다.")
                appendLine("기기 소유자는 자신이 선택한 소프트웨어를 자유롭게 설치할 수 있어야 합니다.")
                appendLine()
                appendLine("자세히 보기: $url")
                append(tag)
            }
            AppLanguage.ES -> buildString {
                appendLine("Mantengamos Android Abierto: defiende la distribución libre de APK, GitHub Releases, Obtainium y herramientas Shizuku.")
                appendLine("Cada usuario debe ser libre de instalar el software que elija en su dispositivo.")
                appendLine()
                appendLine("Más información: $url")
                append(tag)
            }
            AppLanguage.FR -> buildString {
                appendLine("Gardons Android Ouvert : protégez la distribution libre d'APK, le sideloading, GitHub Releases, Obtainium et Shizuku.")
                appendLine("Chaque propriétaire d'appareil doit rester libre d'installer les applications de son choix.")
                appendLine()
                appendLine("En savoir plus : $url")
                append(tag)
            }
            AppLanguage.DE -> buildString {
                appendLine("Keep Android Open: Schützt freie APK-Verteilung, Sideloading, GitHub Releases, Obtainium und Shizuku-Tools.")
                appendLine("Gerätebesitzer sollten immer selbst entscheiden dürfen, welche Software sie installieren.")
                appendLine()
                appendLine("Mehr erfahren: $url")
                append(tag)
            }
            AppLanguage.PT -> buildString {
                appendLine("Mantenha o Android Aberto: proteja a distribuição livre de APKs, sideloading, GitHub Releases, Obtainium e Shizuku.")
                appendLine("Quem é dono do aparelho deve ser livre para instalar o software que escolher.")
                appendLine()
                appendLine("Saiba mais: $url")
                append(tag)
            }
            AppLanguage.SYSTEM -> localizedKeepAndroidOpenShareMessage(AppLanguage.EN)
        }
    }

    private fun map9(
        eff: AppLanguage,
        en: String,
        zhCn: String,
        zhTw: String,
        ko: String,
        es: String,
        fr: String,
        de: String,
        pt: String
    ): String = when (eff) {
        AppLanguage.EN -> en
        AppLanguage.ZH_CN -> zhCn
        AppLanguage.ZH_TW -> zhTw
        AppLanguage.KO -> ko
        AppLanguage.ES -> es
        AppLanguage.FR -> fr
        AppLanguage.DE -> de
        AppLanguage.PT -> pt
        else -> en
    }
}

fun AppStrings.localizeRole(raw: String): String = when (raw.trim()) {
    "パパ" -> care.roleDad
    "ママ" -> care.roleMom
    "子ども" -> care.roleChild
    "祖父母" -> care.roleGrandparent
    "友人" -> care.roleFriend
    "代表" -> services.defaultRoleLeader
    "家族" -> services.defaultRoleFamily
    "家族グループ" -> services.defaultGroupName
    else -> raw
}

fun AppStrings.localizeMealType(raw: String): String = when (raw.trim()) {
    "朝食" -> food.mealBreakfast
    "昼食" -> food.mealLunch
    "夕食" -> food.mealDinner
    "おやつ" -> food.mealSnack
    else -> raw
}

fun AppStrings.localizeWishCategory(raw: String): String = when (raw.trim()) {
    "観光" -> home.catSightseeing
    "グルメ" -> home.catGourmet
    "温泉" -> home.catOnsen
    "体験" -> home.catExperience
    "その他" -> when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> "その他"
        AppLanguage.EN -> "Other"
        AppLanguage.ZH_CN -> "其他"
        AppLanguage.ZH_TW -> "其他"
        AppLanguage.KO -> "기타"
        AppLanguage.ES -> "Otros"
        AppLanguage.FR -> "Autre"
        AppLanguage.DE -> "Sonstiges"
        else -> "Outros"
    }
    else -> raw
}

fun AppStrings.localizeReservationStatus(raw: String): String = when (raw.trim()) {
    "計画中" -> home.statusPlanned
    "検討中" -> home.statusConsidering
    "手配中" -> when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> "手配中"
        AppLanguage.EN -> "Arranging"
        AppLanguage.ZH_CN -> "预订中"
        AppLanguage.ZH_TW -> "預訂中"
        AppLanguage.KO -> "예약 진행"
        AppLanguage.ES -> "En trámite"
        AppLanguage.FR -> "En cours"
        AppLanguage.DE -> "In Buchung"
        else -> "Em reserva"
    }
    "予約済み", "予約済" -> home.statusBooked
    else -> raw
}

fun AppStrings.localizeBathType(raw: String): String = when (raw.trim()) {
    "内湯" -> care.bathIndoorKey
    "露天" -> care.bathOutdoorKey
    else -> raw
}

fun AppStrings.localizeExpenseCategory(raw: String): String = when (raw.trim()) {
    "飲食" -> wallet.expCatFood
    "交通" -> wallet.expCatTransport
    "宿泊" -> wallet.expCatLodging
    "観光" -> wallet.expCatSightseeing
    "お土産" -> wallet.expCatSouvenir
    "精算" -> when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> "精算"
        AppLanguage.ZH_CN -> "结清"
        AppLanguage.ZH_TW -> "結清"
        AppLanguage.KO -> "정산"
        AppLanguage.ES -> "Liquidación"
        AppLanguage.FR -> "Remboursement"
        AppLanguage.DE -> "Ausgleich"
        AppLanguage.PT -> "Acerto"
        else -> "Settled up"
    }
    "その他" -> when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> "その他"
        AppLanguage.EN -> "Other"
        AppLanguage.ZH_CN -> "其他"
        AppLanguage.ZH_TW -> "其他"
        AppLanguage.KO -> "기타"
        AppLanguage.ES -> "Otros"
        AppLanguage.FR -> "Autres"
        AppLanguage.DE -> "Sonstiges"
        else -> "Outros"
    }
    else -> raw
}

fun AppStrings.localizeRegion(raw: String): String = when (raw.trim()) {
    "すべて" -> itinerary.regionAll
    "関東・箱根" -> itinerary.regionKanto
    "関西・京都" -> itinerary.regionKansai
    "北海道・東北" -> itinerary.regionHokkaido
    else -> raw
}

fun AppStrings.localizeAllergen(raw: String): String {
    val eff = AppLanguage.resolveEffective(language)
    if (eff == AppLanguage.JA) return raw
    return when (raw.trim()) {
        "卵" -> when (eff) {
            AppLanguage.EN -> "Egg"; AppLanguage.ZH_CN -> "蛋"; AppLanguage.ZH_TW -> "蛋"; AppLanguage.KO -> "계란"
            AppLanguage.ES -> "Huevo"; AppLanguage.FR -> "Œuf"; AppLanguage.DE -> "Ei"; else -> "Ovo"
        }
        "乳" -> when (eff) {
            AppLanguage.EN -> "Dairy"; AppLanguage.ZH_CN -> "乳制品"; AppLanguage.ZH_TW -> "乳製品"; AppLanguage.KO -> "유제품"
            AppLanguage.ES -> "Lácteos"; AppLanguage.FR -> "Lait"; AppLanguage.DE -> "Milch"; else -> "Leite"
        }
        "小麦" -> when (eff) {
            AppLanguage.EN -> "Wheat"; AppLanguage.ZH_CN -> "小麦"; AppLanguage.ZH_TW -> "小麥"; AppLanguage.KO -> "밀"
            AppLanguage.ES -> "Trigo"; AppLanguage.FR -> "Blé"; AppLanguage.DE -> "Weizen"; else -> "Trigo"
        }
        "大豆" -> when (eff) {
            AppLanguage.EN -> "Soy"; AppLanguage.ZH_CN -> "大豆"; AppLanguage.ZH_TW -> "大豆"; AppLanguage.KO -> "대두"
            AppLanguage.ES -> "Soja"; AppLanguage.FR -> "Soja"; AppLanguage.DE -> "Soja"; else -> "Soja"
        }
        "そば" -> when (eff) {
            AppLanguage.EN -> "Buckwheat"; AppLanguage.ZH_CN -> "荞麦"; AppLanguage.ZH_TW -> "蕎麥"; AppLanguage.KO -> "메밀"
            AppLanguage.ES -> "Trigo sarraceno"; AppLanguage.FR -> "Sarrasin"; AppLanguage.DE -> "Buchweizen"; else -> "Trigo-sarraceno"
        }
        "ピーナッツ", "落花生" -> when (eff) {
            AppLanguage.EN -> "Peanut"; AppLanguage.ZH_CN -> "花生"; AppLanguage.ZH_TW -> "花生"; AppLanguage.KO -> "땅콩"
            AppLanguage.ES -> "Cacahuete"; AppLanguage.FR -> "Arachide"; AppLanguage.DE -> "Erdnuss"; else -> "Amendoim"
        }
        "えび" -> when (eff) {
            AppLanguage.EN -> "Shrimp"; AppLanguage.ZH_CN -> "虾"; AppLanguage.ZH_TW -> "蝦"; AppLanguage.KO -> "새우"
            AppLanguage.ES -> "Camarón"; AppLanguage.FR -> "Crevette"; AppLanguage.DE -> "Garnele"; else -> "Camarão"
        }
        "かに" -> when (eff) {
            AppLanguage.EN -> "Crab"; AppLanguage.ZH_CN -> "蟹"; AppLanguage.ZH_TW -> "蟹"; AppLanguage.KO -> "게"
            AppLanguage.ES -> "Cangrejo"; AppLanguage.FR -> "Crabe"; AppLanguage.DE -> "Krabbe"; else -> "Caranguejo"
        }
        else -> raw
    }
}

fun AppStrings.localizePersona(raw: String): String = when (raw.trim()) {
    "優しい家族コンシェルジュ" -> modals.personaFriendly
    "子連れ安全プロフェッショナル" -> modals.personaSafety
    "グルメ＆穴場ハンター" -> modals.personaGourmet
    "関西弁ガイド" -> modals.personaKansai
    else -> raw
}

fun AppStrings.weatherForCode(code: Int): String = when (code) {
    0 -> uiKit.weatherClear
    1, 2 -> uiKit.weatherPartlyCloudy
    3 -> uiKit.weatherCloudy
    45, 48 -> uiKit.weatherFog
    51, 53, 55 -> uiKit.weatherDrizzle
    61, 63, 65, 66, 67 -> uiKit.weatherRain
    71, 73, 75, 77 -> uiKit.weatherSnow
    80, 81, 82 -> uiKit.weatherShowers
    85, 86 -> uiKit.weatherSnowShowers
    95, 96, 99 -> uiKit.weatherThunderstorm
    else -> uiKit.weatherPartlyCloudy
}
