package com.example.core.i18n

import com.example.data.catalog.FoodSeed
import com.example.data.catalog.ShinkansenCarInfo
import com.example.data.catalog.TimelineSeed
import com.example.data.catalog.TravelCatalogs
import com.example.data.catalog.TripBlueprint

object CatalogTranslationsB {

    fun localizedTripBlueprints(language: AppLanguage): List<TripBlueprint> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return TravelCatalogs.tripBlueprints
        return TravelCatalogs.tripBlueprints.map { bp ->
            when (bp.id) {
                "bp_onsen" -> when (eff) {
                    AppLanguage.EN -> bp.copy(
                        title = "Izu & Atami Private Onsen & Seafood Family Trip",
                        destination = "Atami / Ito, Shizuoka",
                        daysLabel = "2 Days / 1 Night",
                        transport = "Limited Express Odoriko / Rental Car",
                        accommodation = "Atami Ocean View Onsen Ryokan",
                        description = "Relaxing hot-spring retreat with kids' pool, private family bath, and station-front seafood.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Depart on Limited Express Odoriko to Atami", "Picture books & snacks onboard"),
                            TimelineSeed(1, "12:00", "Atami Heiwa-dori street food walk", "Onsen steamed buns & seafood bowl"),
                            TimelineSeed(1, "15:00", "Ryokan check-in & private family bath", "Ask staff for milder bath temperature"),
                            TimelineSeed(2, "10:00", "Acao Forest & coastal stroll", "Stroller-friendly shuttle bus")
                        ),
                        checklistItems = listOf("Towels & spare clothes", "Swim diapers", "Cooler bag", "Health cards"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Atami Station Seafood Diner", "Kids udon & tatami seating"),
                            FoodSeed(1, "夕食", "Ryokan Kaiseki (Kids Plate)", "Egg/shrimp-free option available")
                        )
                    )
                    AppLanguage.ZH_CN -> bp.copy(
                        title = "伊豆・热海 包场温泉与海鲜亲子之旅",
                        destination = "静冈县热海市・伊东",
                        daysLabel = "2天1晚",
                        transport = "舞女号特急 / 租车",
                        accommodation = "热海海景温泉旅馆",
                        description = "含儿童戏水池、家庭包场私汤与车站周边海鲜美食的安心温泉方案。",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "搭乘特急舞女号前往热海", "车上准备绘本和小零食"),
                            TimelineSeed(1, "12:00", "热海站前平和通商店街边走边吃", "温泉馒头与海鲜盖饭"),
                            TimelineSeed(1, "15:00", "办理温泉旅馆入住 & 家庭私汤", "提前请店家调温至微温"),
                            TimelineSeed(2, "10:00", "Acao森林公园与海边散步", "园区巴士方便婴儿车上下")
                        ),
                        checklistItems = listOf("毛巾与换洗衣物", "游泳防水纸尿裤", "保温冷袋", "医疗卡与保险凭证"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "热海站前海鲜食堂", "提供儿童乌冬面与榻榻米座"),
                            FoodSeed(1, "夕食", "旅馆日式会席（儿童套餐）", "可备注去除鸡蛋与虾类")
                        )
                    )
                    AppLanguage.ZH_TW -> bp.copy(
                        title = "伊豆・熱海 包場溫泉與海鮮親子之旅",
                        destination = "靜岡縣熱海市・伊東",
                        daysLabel = "2天1夜",
                        transport = "舞孃號特急 / 租車",
                        accommodation = "熱海海景溫泉旅館",
                        description = "含兒童戲水池、家庭包場湯屋與車站周邊海鮮美食的安心溫泉方案。",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "搭乘特急舞孃號前往熱海", "車上準備繪本與小點心"),
                            TimelineSeed(1, "12:00", "熱海站前平和通商店街散步美食", "溫泉饅頭與海鮮丼"),
                            TimelineSeed(1, "15:00", "溫泉旅館入住 & 家庭包場湯屋", "事先請旅館調整溫水"),
                            TimelineSeed(2, "10:00", "Acao森林與海邊散步", "園區巴士支援嬰兒車")
                        ),
                        checklistItems = listOf("毛巾與換洗衣物", "游泳防水尿布", "保冷袋", "健保醫療卡"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "熱海站前海鮮食堂", "備有兒童烏龍麵與塌塌米席"),
                            FoodSeed(1, "夕食", "旅館日式會席（兒童餐）", "可對應無蛋無蝦調整")
                        )
                    )
                    AppLanguage.KO -> bp.copy(
                        title = "이즈・아타미 프라이빗 온천 & 해산물 가족 여행",
                        destination = "시즈오카 아타미・이토",
                        daysLabel = "1박 2일",
                        transport = "특급 오도리코 / 렌터카",
                        accommodation = "아타미 오션뷰 온천 료칸",
                        description = "어린이 수영장, 가족 전세탕, 역 앞 해산물을 편하게 즐기는 온천 플랜.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "특급 오도리코로 아타미 출발", "열차 내 그림책과 간식 타임"),
                            TimelineSeed(1, "12:00", "아타미 역 앞 먹거리 산책", "온천 만주 & 해산물 덮밥"),
                            TimelineSeed(1, "15:00", "료칸 체크인 & 가족 전세탕", "아이 맞춤 미온 사전 요청"),
                            TimelineSeed(2, "10:00", "아카오 포레스트 & 해변 산책", "유모차 탑승 셔틀 운행")
                        ),
                        checklistItems = listOf("수건과 여벌 옷", "방수 기저귀", "보냉 가방", "의료 수첩"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "아타미 역 앞 해산물 식당", "어린이 우동·좌식 좌석"),
                            FoodSeed(1, "夕食", "료칸 가이세키 (키즈 메뉴)", "계란·새우 제외 대응 가능")
                        )
                    )
                    AppLanguage.ES -> bp.copy(
                        title = "Escapada Familiar Onsen y Mariscos en Izu y Atami",
                        destination = "Atami / Ito, Shizuoka",
                        daysLabel = "2 Días / 1 Noche",
                        transport = "Tren Odoriko / Coche de alquiler",
                        accommodation = "Ryokan con vista al mar en Atami",
                        description = "Plan termal tranquilo con baño privado familiar, piscina infantil y mariscos.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Salida en expreso Odoriko a Atami", "Cuentos y merienda en el tren"),
                            TimelineSeed(1, "12:00", "Paseo gastronómico en Atami", "Bolitas onsen y bol de marisco"),
                            TimelineSeed(1, "15:00", "Check-in y baño privado familiar", "Solicitar agua templada"),
                            TimelineSeed(2, "10:00", "Acao Forest y paseo costero", "Bus accesible con carrito")
                        ),
                        checklistItems = listOf("Toallas y muda", "Pañales de agua", "Bolsa térmica", "Tarjetas médicas"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Restaurante marinero en Atami", "Udon infantil y tatami"),
                            FoodSeed(1, "夕食", "Cena Kaiseki infantil", "Adaptable sin huevo ni gamba")
                        )
                    )
                    AppLanguage.FR -> bp.copy(
                        title = "Séjour Famille Onsen Privé & Fruits de Mer à Izu",
                        destination = "Atami / Ito, Shizuoka",
                        daysLabel = "2 Jours / 1 Nuit",
                        transport = "Train Odoriko / Voiture de location",
                        accommodation = "Ryokan vue océan à Atami",
                        description = "Escapade thermale avec bain privé familial, bassin enfants et gastronomie.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Départ en express Odoriko vers Atami", "Livres et goûter à bord"),
                            TimelineSeed(1, "12:00", "Balade gourmande devant la gare", "Buns thermaux et bols marins"),
                            TimelineSeed(1, "15:00", "Check-in et bain privé en famille", "Demander eau tiède pour enfants"),
                            TimelineSeed(2, "10:00", "Acao Forest et promenade côtière", "Navette compatible poussette")
                        ),
                        checklistItems = listOf("Serviettes et rechanges", "Couches de bain", "Sac isotherme", "Cartes santé"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Bistrot marin d'Atami", "Menu udon enfant & tatami"),
                            FoodSeed(1, "夕食", "Menu Kaiseki enfant", "Option sans œuf ni crevette")
                        )
                    )
                    AppLanguage.DE -> bp.copy(
                        title = "Izu & Atami Privates Onsen & Meeresfrüchte-Familienreise",
                        destination = "Atami / Ito, Shizuoka",
                        daysLabel = "2 Tage / 1 Nacht",
                        transport = "Odoriko Express / Mietwagen",
                        accommodation = "Atami Meerblick-Ryokan",
                        description = "Entspannter Thermalurlaub mit privatem Familienbad und Kinderbecken.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Abfahrt mit dem Odoriko nach Atami", "Bücher & Snacks im Zug"),
                            TimelineSeed(1, "12:00", "Streetfood-Bummel am Bahnhof", "Onsen-Brötchen & Fischschale"),
                            TimelineSeed(1, "15:00", "Check-in & privates Familienbad", "Milde Temperatur anfragen"),
                            TimelineSeed(2, "10:00", "Acao Forest & Küstenspaziergang", "Buggyfreundlicher Shuttle")
                        ),
                        checklistItems = listOf("Handtücher & Wechselkleidung", "Schwimmwindeln", "Kühltasche", "Krankenkarten"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Fischlokal am Bahnhof Atami", "Kinder-Udon & Tatami"),
                            FoodSeed(1, "夕食", "Ryokan Kaiseki Kinderteller", "Ohne Ei/Garnele möglich")
                        )
                    )
                    else -> bp.copy(
                        title = "Viagem em Família: Onsen Privado e Frutos do Mar em Izu",
                        destination = "Atami / Ito, Shizuoka",
                        daysLabel = "2 Dias / 1 Noite",
                        transport = "Expresso Odoriko / Carro alugado",
                        accommodation = "Ryokan com vista para o mar em Atami",
                        description = "Roteiro relaxante com banho termal privado para família e piscina infantil.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Embarque no expresso Odoriko para Atami", "Livros e lanches no trem"),
                            TimelineSeed(1, "12:00", "Caminhada gastronômica em Atami", "Doces termais e tigela de frutos do mar"),
                            TimelineSeed(1, "15:00", "Check-in e banho privativo em família", "Pedir água morna"),
                            TimelineSeed(2, "10:00", "Acao Forest e passeio na orla", "Ônibus acessível para carrinho")
                        ),
                        checklistItems = listOf("Toalhas e trocas", "Fraldas de água", "Bolsa térmica", "Documentos médicos"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Restaurante em frente à estação", "Udon infantil e tatami"),
                            FoodSeed(1, "夕食", "Jantar Kaiseki infantil", "Opção sem ovo e camarão")
                        )
                    )
                }

                "bp_park" -> when (eff) {
                    AppLanguage.EN -> bp.copy(
                        title = "Theme Park & Multi-Night Official Hotel Adventure",
                        destination = "Maihama, Chiba / Universal City, Osaka",
                        daysLabel = "3 Days / 2 Nights",
                        transport = "Shinkansen / Rail",
                        accommodation = "Official Family Resort Hotel",
                        description = "Built for Rider Switch, stroller-friendly loops, and midday nap breaks without burnout.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "08:30", "Park rope drop & top rides", "Locate Baby Care Center first"),
                            TimelineSeed(1, "13:00", "Indoor theater show & rest break", "Snack while waiting for parade"),
                            TimelineSeed(2, "09:30", "Height-matched rides loop", "Use Baby Switch at thrill rides"),
                            TimelineSeed(3, "10:30", "Souvenirs & station bento pickup", "Ship bulky luggage home")
                        ),
                        checklistItems = listOf("Rain ponchos & stroller cover", "Picnic mat", "2x power banks", "Water bottles & jelly"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "In-park Family Restaurant", "Mobile order recommended"),
                            FoodSeed(2, "夕食", "Hotel Buffet", "Baby food warmer & allergen chart")
                        )
                    )
                    AppLanguage.ZH_CN -> bp.copy(
                        title = "梦幻主题乐园与官方酒店连住大冒险",
                        destination = "千叶舞滨 / 大阪环球影城",
                        daysLabel = "3天2晚",
                        transport = "新干线 / 电车",
                        accommodation = "官方亲子酒店",
                        description = "包含儿童轮流乘坐(Baby Switch)、婴儿车无障碍路线与午间室内休整的高效轻松方案。",
                        timelineSteps = listOf(
                            TimelineSeed(1, "08:30", "开园入场与热门项目", "先确认婴儿护理中心位置"),
                            TimelineSeed(1, "13:00", "室内剧场演出与午休", "花车巡游候场时补充点心"),
                            TimelineSeed(2, "09:30", "按身高分组打卡项目", "充分利用轮流乘坐服务"),
                            TimelineSeed(3, "10:30", "纪念品采购与车站便当", "大件行李可直接快递回家")
                        ),
                        checklistItems = listOf("雨衣与婴儿车防雨罩", "野餐垫", "2个充电宝", "水壶与能量冻"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "园区家庭餐厅", "建议使用手机点餐"),
                            FoodSeed(2, "夕食", "酒店自助餐", "提供辅食加热与过敏原表")
                        )
                    )
                    AppLanguage.ZH_TW -> bp.copy(
                        title = "夢幻主題樂園與官方飯店連住大冒險",
                        destination = "千葉舞濱 / 大阪環球影城",
                        daysLabel = "3天2夜",
                        transport = "新幹線 / 電車",
                        accommodation = "官方親子飯店",
                        description = "善用輪流搭乘服務、嬰兒車無障礙動線與午間休息的輕鬆玩法。",
                        timelineSteps = listOf(
                            TimelineSeed(1, "08:30", "開園入場與人氣設施", "先確認育嬰中心位置"),
                            TimelineSeed(1, "13:00", "室內劇場與午休補充體力", "花車遊行前先吃點心"),
                            TimelineSeed(2, "09:30", "依身高挑選遊樂設施", "活用輪流搭乘服務"),
                            TimelineSeed(3, "10:30", "伴手禮選購與車站便當", "大件行李宅配寄回家")
                        ),
                        checklistItems = listOf("雨衣與嬰兒車雨罩", "野餐墊", "行動電源兩顆", "水壺與補水果凍"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "園區親子餐廳", "建議先手機點餐"),
                            FoodSeed(2, "夕食", "飯店自助餐", "提供副食品加熱與過敏標示")
                        )
                    )
                    AppLanguage.KO -> bp.copy(
                        title = "꿈의 테마파크 & 공식 호텔 연박 대모험",
                        destination = "치바 마이하마 / 오사카 유니버설",
                        daysLabel = "2박 3일",
                        transport = "신칸센 / 전철",
                        accommodation = "공식 패밀리 호텔",
                        description = "차일드 스위치, 유모차 우선 동선, 낮잠 휴식을 넣은 체력 안배 코스.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "08:30", "오픈런 & 인기 어트랙션", "베이비 센터 위치부터 확인"),
                            TimelineSeed(1, "13:00", "실내 쇼 관람 & 낮잠 휴식", "퍼레이드 대기 중 간식"),
                            TimelineSeed(2, "09:30", "키 맞춤 어트랙션 투어", "베이비 스위치 적극 활용"),
                            TimelineSeed(3, "10:30", "기념품 쇼핑 & 역 도시락", "큰 짐은 택배 배송")
                        ),
                        checklistItems = listOf("우비·유모차 커버", "피크닉 매트", "보조배터리 2개", "물병·젤리"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "파크 내 패밀리 레스토랑", "모바일 오더 권장"),
                            FoodSeed(2, "夕食", "호텔 뷔페", "이유식 데우기 & 알레르기 안내")
                        )
                    )
                    AppLanguage.ES -> bp.copy(
                        title = "Aventura en Parque Temático y Hotel Oficial",
                        destination = "Maihama, Chiba / Universal City, Osaka",
                        daysLabel = "3 Días / 2 Noches",
                        transport = "Tren Bala / Tren",
                        accommodation = "Hotel Oficial Familiar",
                        description = "Diseñado con Rider Switch, rutas para carrito y pausas de descanso.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "08:30", "Apertura del parque y atracciones top", "Ubicar Centro de Bebés primero"),
                            TimelineSeed(1, "13:00", "Show interior y pausa de descanso", "Merienda antes del desfile"),
                            TimelineSeed(2, "09:30", "Atracciones por estatura", "Usar Baby Switch en filas"),
                            TimelineSeed(3, "10:30", "Compras y bentos de estación", "Enviar maletas por mensajería")
                        ),
                        checklistItems = listOf("Chubasqueros y funda carrito", "Manta picnic", "2 baterías externas", "Agua y gelatina"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Restaurante familiar del parque", "Usar pedido móvil"),
                            FoodSeed(2, "夕食", "Bufet del hotel", "Calienta-potitos y guía alérgenos")
                        )
                    )
                    AppLanguage.FR -> bp.copy(
                        title = "Aventure Parc à Thème & Hôtel Officiel",
                        destination = "Maihama, Chiba / Universal City, Osaka",
                        daysLabel = "3 Jours / 2 Nuits",
                        transport = "Shinkansen / Train",
                        accommodation = "Hôtel Officiel Famille",
                        description = "Optimisé avec Baby Switch, boucles poussette et pauses sieste.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "08:30", "Ouverture du parc & attractions clés", "Repérer l'espace bébé"),
                            TimelineSeed(1, "13:00", "Spectacle en salle & pause", "Goûter avant la parade"),
                            TimelineSeed(2, "09:30", "Circuit par taille minimale", "Activer le Baby Switch"),
                            TimelineSeed(3, "10:30", "Boutiques & bentos de gare", "Expédier les valises")
                        ),
                        checklistItems = listOf("Ponchos & housse poussette", "Nappe pique-nique", "2 batteries externes", "Gourdes"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Restaurant familial du parc", "Commande mobile conseillée"),
                            FoodSeed(2, "夕食", "Buffet de l'hôtel", "Chauffe-biberon & allergènes")
                        )
                    )
                    AppLanguage.DE -> bp.copy(
                        title = "Freizeitpark & Offizielles Familienhotel-Abenteuer",
                        destination = "Maihama / Universal City Osaka",
                        daysLabel = "3 Tage / 2 Nächte",
                        transport = "Shinkansen / Bahn",
                        accommodation = "Offizielles Familienhotel",
                        description = "Mit Baby-Switch, Kinderwagen-Routen und festen Erholungspausen.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "08:30", "Parköffnung & Top-Bahnen", "Baby-Center zuerst prüfen"),
                            TimelineSeed(1, "13:00", "Indoor-Show & Mittagspause", "Snack vor der Parade"),
                            TimelineSeed(2, "09:30", "Attraktionen nach Größe", "Baby Switch nutzen"),
                            TimelineSeed(3, "10:30", "Souvenirs & Bahnhof-Bento", "Großes Gepäck vorschicken")
                        ),
                        checklistItems = listOf("Regenponchos & Verdeck", "Picknickdecke", "2 Powerbanks", "Trinkflaschen"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Park-Familienrestaurant", "Mobile Order empfohlen"),
                            FoodSeed(2, "夕食", "Hotel-Buffet", "Babykostwärmer & Allergenliste")
                        )
                    )
                    else -> bp.copy(
                        title = "Aventura em Parque Temático e Hotel Oficial",
                        destination = "Maihama, Chiba / Universal City, Osaka",
                        daysLabel = "3 Dias / 2 Noites",
                        transport = "Trem-bala / Trem",
                        accommodation = "Hotel Oficial da Família",
                        description = "Planejado com Rider Switch, rotas para carrinho e pausas de descanso.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "08:30", "Abertura do parque e brinquedos principais", "Checar Espaço Bebê primeiro"),
                            TimelineSeed(1, "13:00", "Show coberto e descanso", "Lanche antes do desfile"),
                            TimelineSeed(2, "09:30", "Atrações por altura", "Usar troca de pais (Baby Switch)"),
                            TimelineSeed(3, "10:30", "Lembranças e marmita na estação", "Despachar malas grandes")
                        ),
                        checklistItems = listOf("Capas de chuva", "Toalha de piquenique", "2 carregadores portáteis", "Garrafas de água"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Restaurante familiar no parque", "Pedir pelo celular"),
                            FoodSeed(2, "夕食", "Buffet do hotel", "Tabela de alérgenos completa")
                        )
                    )
                }

                "bp_fireworks" -> when (eff) {
                    AppLanguage.EN -> bp.copy(
                        title = "Yodogawa Fireworks & Osaka Street Food Tour",
                        destination = "Yodogawa / Umeda / Namba, Osaka",
                        daysLabel = "2 Days / 1 Night",
                        transport = "Shinkansen / Osaka Metro",
                        accommodation = "Umeda Family Hotel",
                        description = "Integrated with Crowd Guardian radar & detour stations (Tsukamoto / Nakatsu) for safe family exit.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "11:00", "Kaiyukan Aquarium & Tempozan", "Nursing rooms & cool indoor break"),
                            TimelineSeed(1, "16:30", "Confirm Yodogawa meeting radar point", "Save spot before signal congestion"),
                            TimelineSeed(1, "19:30", "Watch Yodogawa Fireworks Festival", "Bring earplugs, glow bands & repellent"),
                            TimelineSeed(1, "21:15", "Staggered exit via Tsukamoto / Nakatsu", "Safer stroller detour route"),
                            TimelineSeed(2, "10:30", "Kuromon Market & Namba street food", "Takoyaki & kushikatsu (kids seating)")
                        ),
                        checklistItems = listOf("Folding cushions", "Handheld fan & cooling towel", "Glow wristbands", "Cash coins for stalls", "Oral rehydration drink"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "夕食", "Pre-bought takeout bento", "Avoid peak food queues"),
                            FoodSeed(2, "昼食", "Dotonbori Okonomiyaki & Takoyaki", "Tatami & kids bowls")
                        )
                    )
                    AppLanguage.ZH_CN -> bp.copy(
                        title = "淀川花火大会与大阪平民美食之旅",
                        destination = "大阪市淀川区・梅田・难波",
                        daysLabel = "2天1晚",
                        transport = "新干线 / 大阪地铁",
                        accommodation = "梅田・中之岛亲子酒店",
                        description = "深度联动拥挤防走失雷达与分流退场车站（JR冢本・中津），守护亲子夜间观演安全。",
                        timelineSteps = listOf(
                            TimelineSeed(1, "11:00", "海游馆与天保山商业广场", "哺乳室与室内清凉避暑"),
                            TimelineSeed(1, "16:30", "确认淀川会合点坐标", "信号拥挤前提前在雷达标记集合点"),
                            TimelineSeed(1, "19:30", "观赏浪速淀川花火大会", "携带儿童耳塞、夜光手环与防蚊喷雾"),
                            TimelineSeed(1, "21:15", "经冢本站或中津站分散退场", "婴儿车更安全的绕行退场路线"),
                            TimelineSeed(2, "10:30", "黑门市场与难波美食漫步", "章鱼烧与炸串（有儿童座）")
                        ),
                        checklistItems = listOf("折叠坐垫", "手持风扇与冰巾", "荧光防走失手环", "摊位零钱现金", "口服补液盐"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "夕食", "会场外提前购买便当小吃", "提前备餐避开高峰长队"),
                            FoodSeed(2, "昼食", "道顿堀大阪烧与章鱼烧", "提供榻榻米与儿童餐具")
                        )
                    )
                    AppLanguage.ZH_TW -> bp.copy(
                        title = "淀川花火大會與大阪平民美食之旅",
                        destination = "大阪市淀川區・梅田・難波",
                        daysLabel = "2天1夜",
                        transport = "新幹線 / 大阪地鐵",
                        accommodation = "梅田・中之島親子飯店",
                        description = "完整連動人潮防走失雷達與分流離場車站（JR塚本・中津），確保親子觀賞安全。",
                        timelineSteps = listOf(
                            TimelineSeed(1, "11:00", "海遊館與天保山廣場", "育嬰室與室內空調休息"),
                            TimelineSeed(1, "16:30", "確認淀川河川會合點", "訊號擁擠前先登錄雷達座標"),
                            TimelineSeed(1, "19:30", "觀賞浪速淀川花火大會", "備妥耳塞、發光手環與防蚊液"),
                            TimelineSeed(1, "21:15", "經塚本站或中津站分流散場", "嬰兒車友善安全繞行路線"),
                            TimelineSeed(2, "10:30", "黑門市場與難波美食散步", "章魚燒與串炸（含兒童座）")
                        ),
                        checklistItems = listOf("折疊坐墊", "隨身風扇與涼感巾", "發光識別手環", "攤販零錢", "電解質補水飲"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "夕食", "會場外帶便當與小吃", "事前購買避開人潮"),
                            FoodSeed(2, "昼食", "道頓堀大阪燒與章魚燒", "附塌塌米與兒童餐具")
                        )
                    )
                    AppLanguage.KO -> bp.copy(
                        title = "나니와 요도가와 불꽃축제 & 오사카 먹방",
                        destination = "오사카 요도가와・우메다・난바",
                        daysLabel = "1박 2일",
                        transport = "신칸센 / 오사카 메트로",
                        accommodation = "우메다 패밀리 호텔",
                        description = "혼잡 레이더와 우회 역(츠카모토·나카츠) 분산 귀가 경로가 기본 탑재된 안전 플랜.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "11:00", "가이유칸 수족관 & 덴포잔", "수유실 및 시원한 실내 휴식"),
                            TimelineSeed(1, "16:30", "강변 합류 지점 레이더 등록", "통신 혼잡 전 가족 집합 위치 저장"),
                            TimelineSeed(1, "19:30", "요도가와 불꽃축제 관람", "귀마개·야광 팔찌·벌레 퇴치제 지참"),
                            TimelineSeed(1, "21:15", "츠카모토역/나카츠역 우회 퇴장", "유모차 안전 분산 이동 경로"),
                            TimelineSeed(2, "10:30", "구로몬 시장 & 난바 길거리 음식", "타코야키·쿠시카츠")
                        ),
                        checklistItems = listOf("접이식 방석", "휴대용 선풍기", "야광 팔찌", "현금 동전", "이온음료"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "夕食", "사전 구매 도시락 & 포장마차", "혼잡 전 미리 구매 추천"),
                            FoodSeed(2, "昼食", "도톤보리 오코노미야키", "좌식 및 어린이 식기 구비")
                        )
                    )
                    AppLanguage.ES -> bp.copy(
                        title = "Fuegos de Yodogawa y Ruta Gastronómica en Osaka",
                        destination = "Yodogawa / Umeda / Namba, Osaka",
                        daysLabel = "2 Días / 1 Noche",
                        transport = "Tren Bala / Metro de Osaka",
                        accommodation = "Hotel Familiar en Umeda",
                        description = "Incluye puntos de encuentro offline y rutas de desvío por estaciones tranquilas.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "11:00", "Acuario Kaiyukan y Tempozan", "Sala de lactancia y descanso interior"),
                            TimelineSeed(1, "16:30", "Confirmar punto de encuentro en radar", "Guardar coordenadas antes de saturación"),
                            TimelineSeed(1, "19:30", "Festival de Fuegos de Yodogawa", "Tapones, pulseras de luz y repelente"),
                            TimelineSeed(1, "21:15", "Salida escalonada vía Tsukamoto", "Desvío seguro con carrito"),
                            TimelineSeed(2, "10:30", "Mercado Kuromon y Namba", "Takoyaki y brochetas infantiles")
                        ),
                        checklistItems = listOf("Cojines plegables", "Miniventilador", "Pulseras brillantes", "Monedas sueltas", "Sueros hidratantes"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "夕食", "Comida para llevar anticipada", "Evita colas en hora punta"),
                            FoodSeed(2, "昼食", "Okonomiyaki en Dotonbori", "Mesas tatami y platos infantiles")
                        )
                    )
                    AppLanguage.FR -> bp.copy(
                        title = "Feux d'artifice de Yodogawa & Street-Food Osaka",
                        destination = "Yodogawa / Umeda / Namba, Osaka",
                        daysLabel = "2 Jours / 1 Nuit",
                        transport = "Shinkansen / Métro d'Osaka",
                        accommodation = "Hôtel Famille à Umeda",
                        description = "Intègre le radar foule hors-ligne et l'évacuation par les gares de délestage.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "11:00", "Aquarium Kaiyukan & Tempozan", "Espace allaitement et pause fraîcheur"),
                            TimelineSeed(1, "16:30", "Valider le point de ralliement radar", "Enregistrer avant la saturation réseau"),
                            TimelineSeed(1, "19:30", "Feux d'artifice de Yodogawa", "Bouchons d'oreille et bracelets lumineux"),
                            TimelineSeed(1, "21:15", "Sortie fluide via gare de Tsukamoto", "Itinéraire sûr pour poussettes"),
                            TimelineSeed(2, "10:30", "Marché Kuromon & Namba", "Takoyaki & brochettes")
                        ),
                        checklistItems = listOf("Coussins pliables", "Mini ventilateur", "Bracelets lumineux", "Monnaie", "Boisson réhydratante"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "夕食", "Bentos achetés à l'avance", "Évite l'attente aux stands"),
                            FoodSeed(2, "昼食", "Okonomiyaki à Dotonbori", "Places tatami & vaisselle enfant")
                        )
                    )
                    AppLanguage.DE -> bp.copy(
                        title = "Yodogawa Feuerwerk & Osaka Streetfood-Tour",
                        destination = "Yodogawa / Umeda / Namba, Osaka",
                        daysLabel = "2 Tage / 1 Nacht",
                        transport = "Shinkansen / Osaka Metro",
                        accommodation = "Umeda Familienhotel",
                        description = "Mit Offline-Sammelpunkt-Radar und Ausweichbahnhöfen (Tsukamoto/Nakatsu).",
                        timelineSteps = listOf(
                            TimelineSeed(1, "11:00", "Kaiyukan Aquarium & Tempozan", "Stillraum & kühle Pause"),
                            TimelineSeed(1, "16:30", "Treffpunkt am Fluss im Radar setzen", "Vor Funküberlastung speichern"),
                            TimelineSeed(1, "19:30", "Yodogawa Feuerwerk ansehen", "Gehörschutz & Leuchtarmbänder"),
                            TimelineSeed(1, "21:15", "Geordnete Abreise über Tsukamoto", "Sicherer Buggy-Ausweichweg"),
                            TimelineSeed(2, "10:30", "Kuromon Markt & Namba Food", "Takoyaki & Spieße")
                        ),
                        checklistItems = listOf("Sitzkissen", "Mini-Ventilator", "Leuchtbänder", "Kleingeld", "Elektrolyt-Drink"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "夕食", "Vorab gekaufte Bento-Box", "Vermeidet Warteschlangen"),
                            FoodSeed(2, "昼食", "Dotonbori Okonomiyaki", "Tatami & Kindergeschirr")
                        )
                    )
                    else -> bp.copy(
                        title = "Fogos de Yodogawa e Gastronomia em Osaka",
                        destination = "Yodogawa / Umeda / Namba, Osaka",
                        daysLabel = "2 Dias / 1 Noite",
                        transport = "Trem-bala / Metrô de Osaka",
                        accommodation = "Hotel Familiar em Umeda",
                        description = "Integrado ao radar de multidão offline e rotas alternativas seguras.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "11:00", "Aquário Kaiyukan e Tempozan", "Fraldário e pausa com ar-condicionado"),
                            TimelineSeed(1, "16:30", "Confirmar ponto de encontro no radar", "Salvar antes de o sinal congestionar"),
                            TimelineSeed(1, "19:30", "Show de Fogos de Yodogawa", "Protetor auricular e pulseiras neon"),
                            TimelineSeed(1, "21:15", "Saída por Tsukamoto / Nakatsu", "Rota alternativa segura para carrinho"),
                            TimelineSeed(2, "10:30", "Mercado Kuromon e Namba", "Takoyaki e espetinhos")
                        ),
                        checklistItems = listOf("Almofadas dobráveis", "Miniventilador", "Pulseiras luminosas", "Moedas", "Soro hidratante"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "夕食", "Marmitas compradas antes", "Evita filas no horário de pico"),
                            FoodSeed(2, "昼食", "Okonomiyaki em Dotonbori", "Tatami e pratos infantis")
                        )
                    )
                }

                else -> when (eff) {
                    AppLanguage.EN -> bp.copy(
                        title = "Rain-Proof Aquarium & Planetarium Indoor Day",
                        destination = "Minato Mirai / Odaiba",
                        daysLabel = "Day Trip - 1 Night",
                        transport = "Car / Train",
                        accommodation = "Station-Connected Hotel",
                        description = "100% weatherproof indoor walkways connecting aquarium, science museum, and dining.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Direct-access Aquarium Dolphin Show", "Elevator-accessible with strollers"),
                            TimelineSeed(1, "12:30", "Indoor Food Court Lunch", "Book ahead or eat early at 11:00"),
                            TimelineSeed(1, "14:30", "Hands-on Science Museum & Planetarium", "Toddler-friendly seating available")
                        ),
                        checklistItems = listOf("Folding umbrella & poncho", "Spare socks", "Hand towels"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Mall Family Diner", "Kids menu & full allergen list")
                        )
                    )
                    AppLanguage.ZH_CN -> bp.copy(
                        title = "雨天也100%好玩！全天候水族馆与天文馆",
                        destination = "横滨港未来 / 台场",
                        daysLabel = "一日游～1晚",
                        transport = "自驾 / 电车",
                        accommodation = "车站直连酒店",
                        description = "室内连廊全天候防雨！串联赛科学馆、水族馆与儿童乐园的安心方案。",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "车站直连水族馆海豚秀", "婴儿车可全程乘坐电梯通行"),
                            TimelineSeed(1, "12:30", "室内美食广场午餐", "建议提前预约或11点错峰用餐"),
                            TimelineSeed(1, "14:30", "体验式科学馆与天文馆", "提供低龄儿童专座")
                        ),
                        checklistItems = listOf("折叠伞与雨披", "备用袜子", "擦手巾"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "商场直连亲子餐厅", "附儿童套餐与完整过敏原清单")
                        )
                    )
                    AppLanguage.ZH_TW -> bp.copy(
                        title = "雨天也100%好玩！全室內水族館與天文館",
                        destination = "橫濱港未來 / 台場",
                        daysLabel = "一日遊～1夜",
                        transport = "自駕 / 電車",
                        accommodation = "車站直通飯店",
                        description = "全室內連通道免淋雨！結合科學館、水族館與兒童空間。",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "車站直通水族館海豚秀", "推嬰兒車可全程搭電梯移動"),
                            TimelineSeed(1, "12:30", "室內美食街午餐", "建議11點提早用餐免排隊"),
                            TimelineSeed(1, "14:30", "互動科學館與星象儀", "設有幼童觀賞席")
                        ),
                        checklistItems = listOf("折疊傘與雨衣", "替換襪子", "毛巾"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "商場親子餐廳", "提供兒童餐與過敏原一覽")
                        )
                    )
                    AppLanguage.KO -> bp.copy(
                        title = "비 와도 100% 즐거운 실내 수족관 & 플라네타리움",
                        destination = "요코하마 미나토미라이 / 오다이바",
                        daysLabel = "당일~1박",
                        transport = "자차 / 전철",
                        accommodation = "역 직결 호텔",
                        description = "실내 연결 통로로 비 맞지 않고 이동! 과학관·수족관 중심 안심 플랜.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "역 직결 수족관 돌고래쇼", "유모차 엘리베이터 이동 가능"),
                            TimelineSeed(1, "12:30", "실내 푸드코트 점심", "11시대 이른 식사 추천"),
                            TimelineSeed(1, "14:30", "체험형 과학관 & 천체투영관", "유아 전용 좌석 보유")
                        ),
                        checklistItems = listOf("접이식 우산·우비", "여분 양말", "수건"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "쇼핑몰 패밀리 레스토랑", "어린이 메뉴 & 알레르기 표기")
                        )
                    )
                    AppLanguage.ES -> bp.copy(
                        title = "Día Cubierto Perfecto: Acuario y Planetario",
                        destination = "Minato Mirai / Odaiba",
                        daysLabel = "Día completo - 1 Noche",
                        transport = "Coche / Tren",
                        accommodation = "Hotel conectado a estación",
                        description = "Accesos 100% bajo techo sin mojarse entre acuario, museo de ciencia y comida.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Show de delfines en acuario cubierto", "Acceso directo en ascensor"),
                            TimelineSeed(1, "12:30", "Comida en zona gastronómica", "Comer temprano a las 11:30"),
                            TimelineSeed(1, "14:30", "Museo de Ciencia y Planetario", "Asientos adaptados para peques")
                        ),
                        checklistItems = listOf("Paraguas y chubasquero", "Calcetines de repuesto", "Toallas"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Restaurante familiar del centro", "Menú infantil y alérgenos")
                        )
                    )
                    AppLanguage.FR -> bp.copy(
                        title = "Journée Pluie 100% Intérieure : Aquarium & Planétarium",
                        destination = "Minato Mirai / Odaiba",
                        daysLabel = "1 Jour - 1 Nuit",
                        transport = "Voiture / Train",
                        accommodation = "Hôtel relié à la gare",
                        description = "Galeries couvertes sans une goutte de pluie : aquarium, sciences et aire de jeux.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Spectacle de dauphins en intérieur", "Ascenseurs pour poussettes"),
                            TimelineSeed(1, "12:30", "Déjeuner au food-court couvert", "Déjeuner tôt vers 11h30"),
                            TimelineSeed(1, "14:30", "Musée des sciences & Planétarium", "Séances jeunes enfants")
                        ),
                        checklistItems = listOf("Parapluie et poncho", "Chaussettes de rechange", "Serviettes"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Restaurant familial du centre", "Menu enfant & allergènes")
                        )
                    )
                    AppLanguage.DE -> bp.copy(
                        title = "Regenfestes Indoor-Programm: Aquarium & Planetarium",
                        destination = "Minato Mirai / Odaiba",
                        daysLabel = "Tagesausflug - 1 Nacht",
                        transport = "Auto / Bahn",
                        accommodation = "Direkt angebundenes Hotel",
                        description = "Überdachte Passagen verbinden Aquarium, Science Museum und Familienrestaurants.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Delfin-Show im Aquarium", "Barrierefrei mit Aufzug"),
                            TimelineSeed(1, "12:30", "Mittagessen im Food-Court", "Früh ab 11:30 Uhr essen"),
                            TimelineSeed(1, "14:30", "Science Museum & Planetarium", "Kleinkindgerechte Plätze")
                        ),
                        checklistItems = listOf("Taschenschirm & Poncho", "Ersatzsocken", "Handtücher"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Familienrestaurant im Center", "Kindermenü & Allergenliste")
                        )
                    )
                    else -> bp.copy(
                        title = "Dia Coberto Perfeito: Aquário e Planetário",
                        destination = "Minato Mirai / Odaiba",
                        daysLabel = "Bate-volta - 1 Noite",
                        transport = "Carro / Trem",
                        accommodation = "Hotel conectado à estação",
                        description = "Passarelas 100% cobertas entre aquário, museu de ciências e praça de alimentação.",
                        timelineSteps = listOf(
                            TimelineSeed(1, "10:00", "Show de golfinhos no aquário", "Elevador direto para carrinho"),
                            TimelineSeed(1, "12:30", "Almoço na praça de alimentação", "Almoçar cedo por volta das 11:30"),
                            TimelineSeed(1, "14:30", "Museu de Ciências e Planetário", "Sessões adaptadas para crianças")
                        ),
                        checklistItems = listOf("Guarda-chuva e capa", "Meias extras", "Toalhas"),
                        foodSuggestions = listOf(
                            FoodSeed(1, "昼食", "Restaurante familiar do shopping", "Menu infantil e tabela de alérgenos")
                        )
                    )
                }
            }
        }
    }

    fun localizedShinkansenCars(language: AppLanguage): List<ShinkansenCarInfo> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return TravelCatalogs.shinkansenCars
        return TravelCatalogs.shinkansenCars.map { car ->
            val (type, note) = when (car.carNumber) {
                1 -> when (eff) {
                    AppLanguage.EN -> "Non-Reserved" to "Restrooms & sinks onboard. Lead car loved by kids!"
                    AppLanguage.ZH_CN -> "自由席" to "设洗手间与洗漱台，车头视野受孩子喜爱！"
                    AppLanguage.ZH_TW -> "自由席" to "設有洗手間與洗手台，車頭深受孩子喜愛！"
                    AppLanguage.KO -> "자유석" to "화장실·세면대 구비. 선두 차량이라 아이들에게 인기!"
                    AppLanguage.ES -> "Sin reserva" to "Aseos disponibles. ¡El vagón delantero encanta a los niños!"
                    AppLanguage.FR -> "Sans réservation" to "Toilettes et lavabos. Voiture de tête adorée des enfants !"
                    AppLanguage.DE -> "Freie Platzwahl" to "WC & Waschbereich vorhanden. Spitzenwagen begeistert Kinder!"
                    else -> "Sem reserva" to "Banheiros disponíveis. Vagão frontal favorito das crianças!"
                }
                3 -> when (eff) {
                    AppLanguage.EN -> "Non-Reserved" to "Often positioned close to platform stairs"
                    AppLanguage.ZH_CN -> "自由席" to "常靠近站台楼梯，上下车便利"
                    AppLanguage.ZH_TW -> "自由席" to "通常鄰近月台樓梯，上下車方便"
                    AppLanguage.KO -> "자유석" to "승강장 계단과 가까운 편이라 이동이 편리"
                    AppLanguage.ES -> "Sin reserva" to "Suele quedar cerca de las escaleras del andén"
                    AppLanguage.FR -> "Sans réservation" to "Souvent proche des escaliers du quai"
                    AppLanguage.DE -> "Freie Platzwahl" to "Oft direkt nahe der Bahnsteigtreppen"
                    else -> "Sem reserva" to "Geralmente próximo às escadas da plataforma"
                }
                5 -> when (eff) {
                    AppLanguage.EN -> "Reserved" to "Easy access to kiosks and vending machines"
                    AppLanguage.ZH_CN -> "指定席" to "靠近贩卖亭与自动售货机"
                    AppLanguage.ZH_TW -> "指定席" to "鄰近販賣部與自動販賣機"
                    AppLanguage.KO -> "지정석" to "매점·자판기 접근이 편리한 차량"
                    AppLanguage.ES -> "Reservado" to "Fácil acceso a tienda y máquinas expendedoras"
                    AppLanguage.FR -> "Réservé" to "Proche des distributeurs et points de vente"
                    AppLanguage.DE -> "Reserviert" to "Kurzer Weg zu Verkaufsstand und Automaten"
                    else -> "Reservado" to "Fácil acesso a quiosques e máquinas"
                }
                7 -> when (eff) {
                    AppLanguage.EN -> "Reserved (S Work)" to "Power outlets available at every seat"
                    AppLanguage.ZH_CN -> "指定席 (S Work)" to "全座席配备电源插座"
                    AppLanguage.ZH_TW -> "指定席 (S Work)" to "全座位配備電源插座"
                    AppLanguage.KO -> "지정석 (S Work)" to "전 좌석 콘센트 완비"
                    AppLanguage.ES -> "Reservado (S Work)" to "Enchufes en todos los asientos"
                    AppLanguage.FR -> "Réservé (S Work)" to "Prises électriques à chaque place"
                    AppLanguage.DE -> "Reserviert (S Work)" to "Steckdosen an jedem Sitzplatz"
                    else -> "Reservado (S Work)" to "Tomadas em todos os assentos"
                }
                8 -> when (eff) {
                    AppLanguage.EN -> "Green Car" to "Spacious legroom, footrests & quiet cabin"
                    AppLanguage.ZH_CN -> "绿色车厢" to "宽敞脚踏空间与静音舒适车厢"
                    AppLanguage.ZH_TW -> "綠色車廂" to "寬敞腳踏空間與靜音舒適車廂"
                    AppLanguage.KO -> "그린카 (특실)" to "넓은 발받침과 조용하고 쾌적한 객실"
                    AppLanguage.ES -> "Green Car (Primera)" to "Reposapiés amplios y cabina silenciosa"
                    AppLanguage.FR -> "Green Car (1re cl.)" to "Grand espace jambes et cabine calme"
                    AppLanguage.DE -> "Green Car (1. Kl.)" to "Große Beinfreiheit & ruhiger Innenraum"
                    else -> "Green Car (1ª cl.)" to "Espaço amplo, apoio para os pés e silêncio"
                }
                11 -> when (eff) {
                    AppLanguage.EN -> "Reserved (Best for Families)" to "Multi-purpose room (nursing), large diaper restroom & oversize baggage seats"
                    AppLanguage.ZH_CN -> "指定席（亲子最推荐）" to "配备多功能哺乳室、大型换尿布洗手间及特大行李位"
                    AppLanguage.ZH_TW -> "指定席（親子最推薦）" to "配備多功能哺乳室、大型換尿布洗手間與特大行李位"
                    AppLanguage.KO -> "지정석 (가족 최추천)" to "다목적실(수유 가능), 대형 기저귀 교체 화장실 및 특대 수하물석 완비"
                    AppLanguage.ES -> "Reservado (Ideal Familias)" to "Sala multiusos (lactancia), baño amplio con cambiador y equipaje XL"
                    AppLanguage.FR -> "Réservé (Idéal Famille)" to "Salle polyvalente (allaitement), WC table à langer & bagages XL"
                    AppLanguage.DE -> "Reserviert (Top für Familien)" to "Mehrzweckraum (Stillen), großer Wickelraum & XL-Gepäckplätze"
                    else -> "Reservado (Ideal p/ Famílias)" to "Sala multiuso (amamentação), trocador amplo e assentos p/ bagagem"
                }
                12 -> when (eff) {
                    AppLanguage.EN -> "Reserved" to "Next to Car 11 multi-purpose room — ideal with infants"
                    AppLanguage.ZH_CN -> "指定席" to "紧邻11号车厢多功能室，适合携带婴幼儿"
                    AppLanguage.ZH_TW -> "指定席" to "緊鄰11號車廂多功能室，極適合帶嬰幼兒"
                    AppLanguage.KO -> "지정석" to "11호차 다목적실 바로 옆이라 영유아 동반에 최적"
                    AppLanguage.ES -> "Reservado" to "Junto a la sala multiusos del vagón 11; ideal con bebés"
                    AppLanguage.FR -> "Réservé" to "À côté de la salle polyvalente voiture 11 — idéal avec bébé"
                    AppLanguage.DE -> "Reserviert" to "Direkt neben dem Mehrzweckraum in Wagen 11"
                    else -> "Reservado" to "Ao lado da sala multiuso do vagão 11 — ótimo com bebês"
                }
                else -> when (eff) {
                    AppLanguage.EN -> "Reserved" to "Rearmost car with oversized luggage area"
                    AppLanguage.ZH_CN -> "指定席" to "车尾车厢，设有特大行李存放区"
                    AppLanguage.ZH_TW -> "指定席" to "車尾車廂，設有特大行李空間"
                    AppLanguage.KO -> "지정석" to "맨 뒤 차량 · 특대 수하물 공간 구비"
                    AppLanguage.ES -> "Reservado" to "Último vagón con zona para equipaje grande"
                    AppLanguage.FR -> "Réservé" to "Dernière voiture avec espace grands bagages"
                    AppLanguage.DE -> "Reserviert" to "Letzter Wagen mit großem Gepäckbereich"
                    else -> "Reservado" to "Último vagão com espaço para bagagens grandes"
                }
            }
            car.copy(carType = type, highlightNote = note)
        }
    }
}
