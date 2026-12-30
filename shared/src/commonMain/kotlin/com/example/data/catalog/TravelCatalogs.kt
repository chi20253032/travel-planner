package com.example.data.catalog

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
data class TripBlueprint(
    val id: String,
    val emoji: String,
    val title: String,
    val destination: String,
    val daysLabel: String,
    val transport: String,
    val accommodation: String,
    val description: String,
    val estimatedTransportYen: Long,
    val estimatedAccomYen: Long,
    val estimatedFoodYen: Long,
    val timelineSteps: List<TimelineSeed>,
    val checklistItems: List<String>,
    val foodSuggestions: List<FoodSeed>
)

@Serializable
@Immutable
data class TimelineSeed(val day: Int, val time: String, val activity: String, val note: String)

@Serializable
@Immutable
data class FoodSeed(val day: Int, val mealType: String, val restaurant: String, val note: String)

@Serializable
@Immutable
data class ShinkansenCarInfo(
    val carNumber: Int,
    val carType: String,
    val hasWheelchairStrollerSpace: Boolean,
    val hasMultiPurposeRoom: Boolean,
    val hasDiaperChangingToilet: Boolean,
    val hasPowerOutletAllSeats: Boolean,
    val highlightNote: String
)

@Serializable
@Immutable
data class AttractionHeightRule(
    val id: String,
    val name: String,
    val parkCategory: String,
    val minHeightSoloCm: Int,
    val minHeightWithAdultCm: Int,
    val currentWaitMinutes: Int,
    val supportsBabySwitch: Boolean,
    val supportsStrollerInLine: Boolean,
    val bestTimeSlot: String,
    val tip: String
)

@Serializable
@Immutable
data class RegionalSouvenirGourmet(
    val id: String,
    val region: String,
    val category: String,
    val name: String,
    val stationOrSpot: String,
    val priceYen: Int,
    val allergens: List<String>,
    val kidFriendlyStars: Int,
    val shelfLifeDays: Int,
    val description: String
)

@Serializable
@Immutable
data class PediatricTriageGuide(
    val id: String,
    val symptomTitle: String,
    val emoji: String,
    val urgencyLevel: String,
    val urgencyCode: Int, // 0=green, 1=amber, 2=red
    val checkPoints: List<String>,
    val immediateActions: List<String>,
    val itemsNeeded: List<String>
)

@Serializable
@Immutable
data class ChildHealthPassport(
    val memberName: String,
    val ageLabel: String,
    val weightKg: Float,
    val normalTempC: Float,
    val latestTempC: Float,
    val regularMedications: String,
    val allergiesNote: String,
    val motionSicknessProne: Boolean
)

@Serializable
@Immutable
data class TimeCapsuleEntry(
    val id: String,
    val title: String,
    val targetOpenYear: Int,
    val author: String,
    val message: String,
    val memorySummary: String,
    val createdAt: String
)

@Serializable
@Immutable
data class BingoCellItem(
    val index: Int,
    val emoji: String,
    val title: String,
    val bonusPoints: Int,
    val isCompleted: Boolean = false
)

@Serializable
@Immutable
data class RendezvousSpot(
    val id: String,
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val note: String,
    val iconEmoji: String
)

@Serializable
@Immutable
data class ExtensionModule(
    val id: String,
    val name: String,
    val category: String,
    val emoji: String,
    val summary: String,
    val isCore: Boolean = false
)

private const val ODD_CAR = "トイレと洗面所のある車両"
private const val EVEN_CAR = "トイレは前後の奇数の号車にあります"

object TravelCatalogs {

    val tripBlueprints = listOf(
        TripBlueprint(
            id = "bp_onsen",
            emoji = "travel_onsen",
            title = "伊豆・熱海 貸切温泉＆海鮮ファミリートリップ",
            destination = "静岡県熱海市・伊東",
            daysLabel = "1泊2日",
            transport = "特急踊り子・レンタカー",
            accommodation = "熱海オーシャンビュー温泉宿",
            description = "子ども向けプール・貸切風呂・駅近移動で安心の温泉満喫プラン。",
            estimatedTransportYen = 16000L,
            estimatedAccomYen = 46000L,
            estimatedFoodYen = 18000L,
            timelineSteps = listOf(
                TimelineSeed(1, "10:00", "特急踊り子で熱海へ出発", "車内で絵本・おやつタイム"),
                TimelineSeed(1, "12:00", "熱海駅前平和通り食べ歩き", "温泉まんじゅう＆海鮮丼"),
                TimelineSeed(1, "15:00", "温泉宿チェックイン＆貸切家族風呂", "湯温ぬるめ設定を事前相談"),
                TimelineSeed(2, "10:00", "アカオフォレスト＆海辺散歩", "ベビーカーでも巡回バスあり")
            ),
            checklistItems = listOf("タオル・着替え", "防水おむつ（プール用）", "保冷バッグ", "母子手帳・医療証"),
            foodSuggestions = listOf(
                FoodSeed(1, "昼食", "熱海駅前 海鮮食堂", "子ども用うどん・座敷席あり"),
                FoodSeed(1, "夕食", "宿の和会席（キッズプレート）", "卵・えび抜き対応可能")
            )
        ),
        TripBlueprint(
            id = "bp_park",
            emoji = "travel_park",
            title = "夢のテーマパーク＆ホテル連泊大冒険",
            destination = "千葉県舞浜 / 大阪ユニバーサルシティ",
            daysLabel = "2泊3日",
            transport = "新幹線・電車",
            accommodation = "オフィシャルファミリーホテル",
            description = "チャイルドスイッチ活用・ベビーカー優先ルート・休憩タイムを組み込んだ疲れ知らずプラン。",
            estimatedTransportYen = 34000L,
            estimatedAccomYen = 78000L,
            estimatedFoodYen = 26000L,
            timelineSteps = listOf(
                TimelineSeed(1, "08:30", "パーク開園ダッシュ＆人気ライド", "ベビーセンターの場所を最初に確認"),
                TimelineSeed(1, "13:00", "屋内ショー鑑賞＆お昼寝休憩", "パレード待ち時間に軽食"),
                TimelineSeed(2, "09:30", "身長別アトラクション巡り", "チャイルドスイッチフル活用"),
                TimelineSeed(3, "10:30", "お土産ショップ＆駅弁確保", "宅配便で大きい荷物を自宅へ")
            ),
            checklistItems = listOf("レインコート・ベビーカーカバー", "レジャーシート", "モバイルバッテリー2本", "水筒・補水ゼリー"),
            foodSuggestions = listOf(
                FoodSeed(1, "昼食", "パーク内ファミリーレストラン", "モバイルオーダー推奨"),
                FoodSeed(2, "夕食", "ホテルブッフェ", "離乳食温め・アレルギー表示完備")
            )
        ),
        TripBlueprint(
            id = "bp_fireworks",
            emoji = "fireworks",
            title = "なにわ淀川花火＆大阪下町グルメ満喫旅",
            destination = "大阪市淀川区・梅田・難波",
            daysLabel = "1泊2日",
            transport = "新幹線・大阪メトロ",
            accommodation = "梅田・中之島ファミリーホテル",
            description = "混雑時モード（オフライン合流レーダー）完全連携。迂回駅（JR塚本・中津）や迷子集合ポイントも標準搭載。",
            estimatedTransportYen = 28000L,
            estimatedAccomYen = 38000L,
            estimatedFoodYen = 19000L,
            timelineSteps = listOf(
                TimelineSeed(1, "11:00", "海遊館・天保山マーケットプレース", "授乳室・屋内クールスポット完備"),
                TimelineSeed(1, "16:30", "淀川河川敷 集合ポイント確認", "電波混雑前に家族で合流場所をレーダー登録"),
                TimelineSeed(1, "19:30", "なにわ淀川花火大会 観覧", "耳栓・光るブレスレット・虫よけ携帯"),
                TimelineSeed(1, "21:15", "塚本駅または中津駅ルートで分散退場", "ベビーカー安全優先の迂回ルート"),
                TimelineSeed(2, "10:30", "黒門市場・なんばグルメ散策", "たこ焼き・串カツ（キッズ席あり）")
            ),
            checklistItems = listOf("折りたたみクッション", "携帯ファン＆冷却タオル", "光るリストバンド（迷子防止）", "現金小銭（屋台・自販機用）", "経口補水液"),
            foodSuggestions = listOf(
                FoodSeed(1, "夕食", "花火会場前テイクアウト弁当＆屋台", "事前購入が混雑回避に有効"),
                FoodSeed(2, "昼食", "道頓堀 お好み焼き・たこ焼き", "座敷・子ども取り皿あり")
            )
        ),
        TripBlueprint(
            id = "bp_rainy",
            emoji = "weather_rain",
            title = "雨でも100%楽しい！全天候型水族館＆プラネタリウム",
            destination = "横浜みなとみらい・お台場",
            daysLabel = "日帰り〜1泊",
            transport = "マイカー・電車",
            accommodation = "みなとみらい直結ホテル",
            description = "屋内連絡通路で雨に濡れず移動できる！科学館・水族館・キッズパーク中心の安心プラン。",
            estimatedTransportYen = 9000L,
            estimatedAccomYen = 28000L,
            estimatedFoodYen = 12000L,
            timelineSteps = listOf(
                TimelineSeed(1, "10:00", "駅直結 水族館イルカショー", "ベビーカーのままエレベーター移動"),
                TimelineSeed(1, "12:30", "屋内フードコートでランチ", "席予約または11時台早め利用"),
                TimelineSeed(1, "14:30", "体験型科学ミュージアム＆プラネタリウム", "未就学児向けシートあり")
            ),
            checklistItems = listOf("折りたたみ傘＆レインポンチョ", "靴下替え", "タオル"),
            foodSuggestions = listOf(
                FoodSeed(1, "昼食", "駅直結モール ファミレス", "キッズメニュー＆アレルゲン一覧あり")
            )
        )
    )

    /** The sixteen cars of the N700 series between Tokyo and Hakata. Toilets are in the cars with odd numbers. */
    val shinkansenCars = listOf(
        ShinkansenCarInfo(1, "自由席", false, false, true, false, "トイレ・洗面所あり。先頭車両で子どもに人気！"),
        ShinkansenCarInfo(2, "自由席", false, false, false, false, EVEN_CAR),
        ShinkansenCarInfo(3, "指定席", false, false, true, false, "「のぞみ」は指定席、「ひかり」「こだま」は自由席のことが多い車両"),
        ShinkansenCarInfo(4, "指定席", false, false, false, false, EVEN_CAR),
        ShinkansenCarInfo(5, "指定席", false, false, true, false, ODD_CAR),
        ShinkansenCarInfo(6, "指定席", false, false, false, false, EVEN_CAR),
        ShinkansenCarInfo(7, "指定席 (S Work)", false, false, true, true, "全席コンセント完備"),
        ShinkansenCarInfo(8, "グリーン車", false, false, false, true, "広々フットレスト・静音快適空間"),
        ShinkansenCarInfo(9, "グリーン車", false, false, true, true, ODD_CAR),
        ShinkansenCarInfo(10, "グリーン車", false, false, false, true, EVEN_CAR),
        ShinkansenCarInfo(11, "指定席 (ファミリー最推奨)", true, true, true, false, "多目的室（授乳可）・大型おむつ替えトイレあり"),
        ShinkansenCarInfo(12, "指定席", false, false, false, false, "11号車多目的室の隣で乳幼児連れに最適"),
        ShinkansenCarInfo(13, "指定席", false, false, true, false, ODD_CAR),
        ShinkansenCarInfo(14, "指定席", false, false, false, false, EVEN_CAR),
        ShinkansenCarInfo(15, "指定席", false, false, true, false, ODD_CAR),
        ShinkansenCarInfo(16, "指定席", false, false, false, false, "東京行きの先頭、新大阪・博多行きのいちばん後ろの車両")
    )

    val attractions = listOf(
        AttractionHeightRule(
            id = "att_1",
            name = "スプラッシュ系・急流ライド",
            parkCategory = "テーマパーク",
            minHeightSoloCm = 117,
            minHeightWithAdultCm = 90,
            currentWaitMinutes = 65,
            supportsBabySwitch = true,
            supportsStrollerInLine = false,
            bestTimeSlot = "09:15 または 19:30以降",
            tip = "90cm以上なら保護者同伴で乗車OK。90cm未満のお子様がいる場合はチャイルドスイッチで待ち時間短縮可能。"
        ),
        AttractionHeightRule(
            id = "att_2",
            name = "メリーゴーランド＆空飛ぶライド",
            parkCategory = "テーマパーク",
            minHeightSoloCm = 102,
            minHeightWithAdultCm = 0,
            currentWaitMinutes = 25,
            supportsBabySwitch = false,
            supportsStrollerInLine = true,
            bestTimeSlot = "11:00〜14:00 (パレード中が狙い目)",
            tip = "一人座りが安定していれば0歳から保護者同伴で楽しめます。"
        ),
        AttractionHeightRule(
            id = "att_3",
            name = "スペース・屋内高速コースター",
            parkCategory = "テーマパーク",
            minHeightSoloCm = 122,
            minHeightWithAdultCm = 102,
            currentWaitMinutes = 80,
            supportsBabySwitch = true,
            supportsStrollerInLine = false,
            bestTimeSlot = "開園直後 または プライオリティパス活用",
            tip = "暗い空間を走るため、怖がりなお子様には光るキーホルダー等があると安心。"
        ),
        AttractionHeightRule(
            id = "att_4",
            name = "大水槽ドルフィンショー＆体験水槽",
            parkCategory = "水族館・遊園地",
            minHeightSoloCm = 0,
            minHeightWithAdultCm = 0,
            currentWaitMinutes = 15,
            supportsBabySwitch = false,
            supportsStrollerInLine = true,
            bestTimeSlot = "開演25分前に優先スペース確保",
            tip = "前列1〜4列目は水しぶきゾーン！5列目中央通路側がベビーカーでも出入りしやすいです。"
        ),
        AttractionHeightRule(
            id = "att_5",
            name = "箱根・絶景パノラマロープウェイ",
            parkCategory = "自然・ロープウェイ",
            minHeightSoloCm = 0,
            minHeightWithAdultCm = 0,
            currentWaitMinutes = 20,
            supportsBabySwitch = false,
            supportsStrollerInLine = true,
            bestTimeSlot = "10:00前（富士山くっきり）",
            tip = "ベビーカーを畳まず乗れるバリアフリーゴンドラ。耳抜き用に飴や飲み物を携帯！"
        )
    )

    val regionalGourmets = listOf(
        RegionalSouvenirGourmet(
            id = "ekiben_1",
            region = "関東・箱根",
            category = "駅弁",
            name = "新幹線E5系・ドクターイエロー陶器弁当",
            stationOrSpot = "東京駅「駅弁屋 祭」/ 品川 / 新横浜",
            priceYen = 1380,
            allergens = listOf("卵", "乳", "小麦"),
            kidFriendlyStars = 5,
            shelfLifeDays = 1,
            description = "食べた後も自宅でお皿や貯金箱として使える陶器製！子どもに大人気。"
        ),
        RegionalSouvenirGourmet(
            id = "ekiben_2",
            region = "関東・箱根",
            category = "駅弁",
            name = "小田原名物 鯛めし＆黒毛和牛二段重",
            stationOrSpot = "小田原駅 / 箱根湯本駅",
            priceYen = 1580,
            allergens = listOf("小麦", "大豆"),
            kidFriendlyStars = 4,
            shelfLifeDays = 1,
            description = "甘い鯛そぼろと柔らか和牛。卵・乳不使用で取り分けやすい駅弁。"
        ),
        RegionalSouvenirGourmet(
            id = "sa_1",
            region = "関東・箱根",
            category = "SAグルメ",
            name = "海老名SA名物 メロンパン＆箱根牧場ソフト",
            stationOrSpot = "東名高速 海老名SA (下り)",
            priceYen = 980,
            allergens = listOf("卵", "乳", "小麦"),
            kidFriendlyStars = 5,
            shelfLifeDays = 2,
            description = "外はサクサク中はメロンクリーム入り！芝生広場でのリフレッシュに。"
        ),
        RegionalSouvenirGourmet(
            id = "souv_1",
            region = "関東・箱根",
            category = "銘菓・お土産",
            name = "箱根湯もち（ちもと）個包装10個入",
            stationOrSpot = "箱根湯本駅前通り",
            priceYen = 2600,
            allergens = listOf("卵"),
            kidFriendlyStars = 5,
            shelfLifeDays = 4,
            description = "白玉粉のふわふわ食感に柚子が香る箱根代表銘菓。祖父母・職場向けにも推奨。"
        ),
        RegionalSouvenirGourmet(
            id = "souv_2",
            region = "関西・京都",
            category = "駅弁",
            name = "ひっぱりだこ飯（淡路屋）特製陶器壺",
            stationOrSpot = "新大阪駅 / 京都駅 / 神戸駅",
            priceYen = 1380,
            allergens = listOf("小麦", "大豆"),
            kidFriendlyStars = 4,
            shelfLifeDays = 1,
            description = "真ダコの旨煮と季節の野菜がぎっしり！蛸壺型陶器は持ち帰り記念に。"
        ),
        RegionalSouvenirGourmet(
            id = "souv_3",
            region = "北海道・東北",
            category = "銘菓・お土産",
            name = "北海道生食感チーズオムレット＆白い恋人",
            stationOrSpot = "新千歳空港 / 札幌駅",
            priceYen = 2480,
            allergens = listOf("卵", "乳", "小麦"),
            kidFriendlyStars = 5,
            shelfLifeDays = 14,
            description = "とろけるスフレチーズとラングドシャ。個包装で配りやすさ抜群！"
        )
    )

    val triageGuides = listOf(
        PediatricTriageGuide(
            id = "tri_fever",
            symptomTitle = "急な発熱（38.0℃以上）",
            emoji = "temp",
            urgencyLevel = "本日中に受診検討 (#8000相談)",
            urgencyCode = 1,
            checkPoints = listOf(
                "生後3ヶ月未満の発熱か？（3ヶ月未満は直ちに受診）",
                "水分が少しずつでも摂れているか・おしっこが出ているか",
                "呼びかけに反応し、視線が合うか",
                "けいれん・唇の紫色（チアノーゼ）がないか"
            ),
            immediateActions = listOf(
                "薄着にして熱がこもらないようにする（手足が冷たい悪寒時は温める）",
                "経口補水液をティースプーン1杯ずつ5分おきに与える",
                "フロントで氷枕・体温計を借り、#8000で夜間休日当番医を確認"
            ),
            itemsNeeded = listOf("子ども用解熱鎮痛剤", "冷却シート・保冷剤", "経口補水液", "母子手帳・医療証")
        ),
        PediatricTriageGuide(
            id = "tri_motion",
            symptomTitle = "乗り物酔い・吐き気・嘔吐",
            emoji = "travel_car",
            urgencyLevel = "経過観察・セルフケア",
            urgencyCode = 0,
            checkPoints = listOf(
                "頭を強くぶつけた後の嘔吐ではないか？",
                "吐いた後に顔色が少しずつ戻ってきているか"
            ),
            immediateActions = listOf(
                "窓を開けて新鮮な空気を入れ、ベルトや衣服を緩める",
                "横向きに寝かせ、遠くの景色を見せる（画面・本は中止）",
                "30分ほど胃を休め、うがい後に一口ずつ水分補給"
            ),
            itemsNeeded = listOf("エチケット袋", "おしぼり・着替え", "子ども用酔い止め", "冷たい水")
        ),
        PediatricTriageGuide(
            id = "tri_allergy",
            symptomTitle = "食後のじんましん・咳き込み（アレルギー疑い）",
            emoji = "warning",
            urgencyLevel = "直ちに救急受診 (119 / エピペン確認)",
            urgencyCode = 2,
            checkPoints = listOf(
                "呼吸が苦しそう（ゼーゼー・犬が吠えるような咳）か？",
                "全身の赤み・唇や瞼の腫れ・激しい腹痛があるか？"
            ),
            immediateActions = listOf(
                "エピペンを処方されている場合は躊躇せず太もも外側に注射する",
                "足を少し高くして仰向けに寝かせる（嘔吐時は顔を横向き）",
                "直ちに119番通報し、食べた料理の原材料メモ・写真を救急隊へ見せる"
            ),
            itemsNeeded = listOf("エピペン / 抗ヒスタミン頓服薬", "食べたメニューの成分写真", "保険証・医療証")
        )
    )

    val defaultPassports = listOf(
        ChildHealthPassport(
            memberName = "ゆうと",
            ageLabel = "6歳",
            weightKg = 21.0f,
            normalTempC = 36.6f,
            latestTempC = 36.5f,
            regularMedications = "なし（乗り物酔い予備あり）",
            allergiesNote = "なし",
            motionSicknessProne = true
        ),
        ChildHealthPassport(
            memberName = "ひまり",
            ageLabel = "3歳",
            weightKg = 14.2f,
            normalTempC = 36.7f,
            latestTempC = 36.7f,
            regularMedications = "保湿剤",
            allergiesNote = "そば・ピーナッツ注意",
            motionSicknessProne = false
        )
    )

    val defaultCapsules = listOf(
        TimeCapsuleEntry(
            id = "cap_1",
            title = "家族みんなの初めての箱根旅行",
            targetOpenYear = 2028,
            author = "パパ & ママ",
            message = "ゆうととひまりが大きくなったら、また同じ温泉に入ろうね！",
            memorySummary = "箱根彫刻の森・芦ノ湖海賊船",
            createdAt = "2026-11-12"
        )
    )

    val cleanBingoItems = listOf(
        BingoCellItem(0, "food_icecream", "ご当地ソフトを食べる", 100, false),
        BingoCellItem(1, "camera", "顔出しパネルで記念撮影", 150, false),
        BingoCellItem(2, "check", "駅や施設のスタンプを押す", 100, false),
        BingoCellItem(3, "travel_onsen", "足湯または温泉に入る", 150, false),
        BingoCellItem(4, "travel_train", "珍しい電車・バスを発見", 120, false),
        BingoCellItem(5, "travel_shrine", "神社や展望台で絶景を見る", 150, false),
        BingoCellItem(6, "food_bento", "地域の特産グルメを完食", 100, false),
        BingoCellItem(7, "gift", "家族お揃いのお土産を買う", 200, false),
        BingoCellItem(8, "star", "夜空の星や夜景を観察する", 150, false)
    )

    val defaultCrowdRendezvousSpots = listOf(
        RendezvousSpot(
            id = "crowd_info_desk",
            name = "会場・施設 総合案内（インフォメーション前）",
            category = "総合案内",
            latitude = 35.6812,
            longitude = 139.7671,
            note = "迷子センターや救護室に近い定番の集合目印。到着後に現在地GPSを「保存」して実測座標へ更新できます。",
            iconEmoji = "pin"
        ),
        RendezvousSpot(
            id = "crowd_station_outside",
            name = "最寄り駅 改札外コンコース",
            category = "駅改札",
            latitude = 35.6818,
            longitude = 139.7661,
            note = "駅構内・改札付近は人が滞留し電波も混み合うため、改札を出て少し離れた目印付近を合流先に推奨。",
            iconEmoji = "travel_train"
        ),
        RendezvousSpot(
            id = "crowd_detour_station",
            name = "ひと駅隣の迂回駅・別出口",
            category = "迂回ルート",
            latitude = 35.6845,
            longitude = 139.7745,
            note = "メイン駅が入場規制された際に使う分散退場ルート。ベビーカーや小さいお子さま連れでも安全に移動しやすい経路。",
            iconEmoji = "travel_shinkansen"
        ),
        RendezvousSpot(
            id = "crowd_parking_bus",
            name = "駐車場・送迎ロータリー付近",
            category = "送迎・駐車",
            latitude = 35.6780,
            longitude = 139.7640,
            note = "マイカーやタクシー合流時の目印。交通規制エリアの外側に設定しておくとスムーズに合流できます。",
            iconEmoji = "travel_car"
        ),
        RendezvousSpot(
            id = "crowd_landmark_plaza",
            name = "広場の時計台・大型モニュメント下",
            category = "ランドマーク",
            latitude = 35.6801,
            longitude = 139.7695,
            note = "人混みの中でも遠くから視認しやすい高い建物や看板の下。圏外時はSOS光合図と併用して合流。",
            iconEmoji = "shield"
        )
    )

    val extensionModules = listOf(
        ExtensionModule("ext_currency", "リアルタイム為替換算", "旅行・会計", "currency", "Frankfurter API で主要外貨レートをリアルタイム取得", isCore = true),
        ExtensionModule("ext_packing_auto", "スマート持ち物自動生成", "準備・整理", "packing", "旅行先・季節・子ども年齢に応じた持ち物を自動提案", isCore = true),
        ExtensionModule("ext_weather_cache", "オフライン気象キャッシュ", "天気・防災", "weather_partly", "Open-Meteo取得結果をローカル永続化し圏外でも参照"),
        ExtensionModule("ext_calendar_sync", "Googleカレンダー連携", "外部連携", "calendar", "予定をAndroid標準カレンダーIntentへ即登録"),
        ExtensionModule("ext_yodogawa_offline", "混雑時モード（オフライン防衛）", "安全・防災", "shield", "圏外・混雑エリア向け磁気コンパス＆GPS合流・SOSホイッスル機能"),
        ExtensionModule("ext_tts_guide", "AI音声ツアーガイド", "観光・音声", "audio", "Android標準TextToSpeechでWikipedia豆知識を朗読"),
        ExtensionModule("ext_astronomy", "星空＆月齢モニター", "自然・天文", "moon_crescent", "ユリウス日計算による月齢とOpen-Meteo日の出/日の入")
    )
}
