package com.example.core.i18n

import com.example.data.catalog.AttractionHeightRule
import com.example.data.catalog.BingoCellItem
import com.example.data.catalog.ExtensionModule
import com.example.data.catalog.PediatricTriageGuide
import com.example.data.catalog.RegionalSouvenirGourmet
import com.example.data.catalog.RendezvousSpot
import com.example.data.catalog.TravelCatalogs

object CatalogTranslationsC {

    fun localizedAttractions(language: AppLanguage): List<AttractionHeightRule> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return TravelCatalogs.attractions
        return TravelCatalogs.attractions.map { item ->
            when (item.id) {
                "att_1" -> when (eff) {
                    AppLanguage.EN -> item.copy(
                        name = "Splash & Rapid Water Ride",
                        parkCategory = "Theme Park",
                        bestTimeSlot = "09:15 or after 19:30",
                        tip = "90cm+ can ride with an adult. Under 90cm: use Baby Switch so parents can swap turns quickly."
                    )
                    AppLanguage.ZH_CN -> item.copy(
                        name = "激流勇进水上项目",
                        parkCategory = "主题乐园",
                        bestTimeSlot = "09:15 或 19:30后",
                        tip = "身高90cm以上可由家长陪同乘坐；不足90cm可使用Baby Switch轮流体验。"
                    )
                    AppLanguage.ZH_TW -> item.copy(
                        name = "激流勇進水上設施",
                        parkCategory = "主題樂園",
                        bestTimeSlot = "09:15 或 19:30後",
                        tip = "90cm以上可由家長陪同搭乘；未滿90cm可用Baby Switch輪流乘坐。"
                    )
                    AppLanguage.KO -> item.copy(
                        name = "스플래시 급류 라이드",
                        parkCategory = "테마파크",
                        bestTimeSlot = "09:15 또는 19:30 이후",
                        tip = "90cm 이상 보호자 동반 탑승 가능. 90cm 미만은 베이비 스위치로 대기 시간을 줄이세요."
                    )
                    AppLanguage.ES -> item.copy(
                        name = "Atracción Rápidos de Agua",
                        parkCategory = "Parque Temático",
                        bestTimeSlot = "09:15 o desde 19:30",
                        tip = "Desde 90 cm con adulto. Menores de 90 cm: usar Baby Switch para turnarse."
                    )
                    AppLanguage.FR -> item.copy(
                        name = "Descente Aquatique Rapide",
                        parkCategory = "Parc à Thème",
                        bestTimeSlot = "09:15 ou après 19:30",
                        tip = "Dès 90 cm accompagné d'un adulte. Sinon, utilisez le Baby Switch pour alterner."
                    )
                    AppLanguage.DE -> item.copy(
                        name = "Wildwasser-Splashbahn",
                        parkCategory = "Freizeitpark",
                        bestTimeSlot = "09:15 oder ab 19:30",
                        tip = "Ab 90 cm mit Erwachsenem. Darunter Baby Switch zum schnellen Elternwechsel nutzen."
                    )
                    else -> item.copy(
                        name = "Passeio Aquático Radical",
                        parkCategory = "Parque Temático",
                        bestTimeSlot = "09:15 ou após 19:30",
                        tip = "A partir de 90 cm com adulto. Abaixo de 90 cm, use o Baby Switch."
                    )
                }
                "att_2" -> when (eff) {
                    AppLanguage.EN -> item.copy(
                        name = "Carousel & Flying Ride",
                        parkCategory = "Theme Park",
                        bestTimeSlot = "11:00-14:00 (during parade)",
                        tip = "Infants able to sit upright can enjoy with an adult from age 0."
                    )
                    AppLanguage.ZH_CN -> item.copy(
                        name = "旋转木马与空中飞椅",
                        parkCategory = "主题乐园",
                        bestTimeSlot = "11:00-14:00（巡游时段人少）",
                        tip = "只要能稳定独坐，0岁起即可在家长陪同下体验。"
                    )
                    AppLanguage.ZH_TW -> item.copy(
                        name = "旋轉木馬與飛天遊具",
                        parkCategory = "主題樂園",
                        bestTimeSlot = "11:00-14:00（遊行時段人較少）",
                        tip = "只要能穩定獨坐，0歲起即可由家長陪同遊玩。"
                    )
                    AppLanguage.KO -> item.copy(
                        name = "회전목마 & 플라잉 라이드",
                        parkCategory = "테마파크",
                        bestTimeSlot = "11:00~14:00 (퍼레이드 시간 추천)",
                        tip = "혼자 앉을 수 있다면 0세부터 보호자 동반 탑승이 가능합니다."
                    )
                    AppLanguage.ES -> item.copy(
                        name = "Carrusel y Vuelo Mágico",
                        parkCategory = "Parque Temático",
                        bestTimeSlot = "11:00-14:00 (durante desfile)",
                        tip = "Bebés que se sienten solos pueden subir con un adulto."
                    )
                    AppLanguage.FR -> item.copy(
                        name = "Carrousel & Manège Volant",
                        parkCategory = "Parc à Thème",
                        bestTimeSlot = "11:00-14:00 (pendant la parade)",
                        tip = "Accessible dès qu'un bébé tient assis seul avec un parent."
                    )
                    AppLanguage.DE -> item.copy(
                        name = "Karussell & Flugkarussell",
                        parkCategory = "Freizeitpark",
                        bestTimeSlot = "11:00-14:00 (während Parade)",
                        tip = "Sobald Kinder selbstständig sitzen können, mit Erwachsenem möglich."
                    )
                    else -> item.copy(
                        name = "Carrossel e Voo Mágico",
                        parkCategory = "Parque Temático",
                        bestTimeSlot = "11:00-14:00 (durante desfile)",
                        tip = "Bebês que sentam sozinhos já podem ir acompanhados."
                    )
                }
                "att_3" -> when (eff) {
                    AppLanguage.EN -> item.copy(
                        name = "Space Indoor Coaster",
                        parkCategory = "Theme Park",
                        bestTimeSlot = "At park open or Priority Pass",
                        tip = "Runs in the dark; a glow keychain helps reassure younger kids."
                    )
                    AppLanguage.ZH_CN -> item.copy(
                        name = "太空室内高速过山车",
                        parkCategory = "主题乐园",
                        bestTimeSlot = "刚开园或使用优先通行卡",
                        tip = "轨道位于黑暗室内，可提前给孩子准备发光挂件安心。"
                    )
                    AppLanguage.ZH_TW -> item.copy(
                        name = "太空室內高速雲霄飛車",
                        parkCategory = "主題樂園",
                        bestTimeSlot = "剛開園或搭配快速通關",
                        tip = "全程於黑暗室內行駛，可帶發光小吊飾讓孩子安心。"
                    )
                    AppLanguage.KO -> item.copy(
                        name = "스페이스 실내 고속 롤러코스터",
                        parkCategory = "테마파크",
                        bestTimeSlot = "개장 직후 또는 우선 탑승권",
                        tip = "어두운 실내 코스이므로 무서워하는 아이에게 야광 키링이 도움됩니다."
                    )
                    AppLanguage.ES -> item.copy(
                        name = "Montaña Rusa Espacial",
                        parkCategory = "Parque Temático",
                        bestTimeSlot = "Al abrir o con Pase Prioritario",
                        tip = "Recorrido a oscuras; un llavero luminoso tranquiliza a los niños."
                    )
                    AppLanguage.FR -> item.copy(
                        name = "Grand Huit Spatial Intérieur",
                        parkCategory = "Parc à Thème",
                        bestTimeSlot = "À l'ouverture ou Pass Prioritaire",
                        tip = "Se déroule dans le noir ; un porte-clé lumineux rassure les plus jeunes."
                    )
                    AppLanguage.DE -> item.copy(
                        name = "Weltraum-Indoor-Achterbahn",
                        parkCategory = "Freizeitpark",
                        bestTimeSlot = "Zur Öffnung oder Priority Pass",
                        tip = "Fährt im Dunkeln; ein Leuchtanhänger gibt jüngeren Kindern Sicherheit."
                    )
                    else -> item.copy(
                        name = "Montanha-Russa Espacial Coberta",
                        parkCategory = "Parque Temático",
                        bestTimeSlot = "Na abertura ou com Passe Prioritário",
                        tip = "Corre no escuro; um chaveiro luminoso ajuda a tranquilizar crianças."
                    )
                }
                "att_4" -> when (eff) {
                    AppLanguage.EN -> item.copy(
                        name = "Dolphin Show & Touch Pool",
                        parkCategory = "Aquarium / Park",
                        bestTimeSlot = "Claim priority spots 25m early",
                        tip = "Rows 1-4 are splash zones! Row 5 center aisle is easiest for strollers."
                    )
                    AppLanguage.ZH_CN -> item.copy(
                        name = "大型水槽海豚秀与互动池",
                        parkCategory = "水族馆・游乐园",
                        bestTimeSlot = "开演前25分钟占位",
                        tip = "前1-4排会溅水！第5排中间过道旁最方便婴儿车出入。"
                    )
                    AppLanguage.ZH_TW -> item.copy(
                        name = "大水槽海豚秀與體驗池",
                        parkCategory = "水族館・遊樂園",
                        bestTimeSlot = "開演前25分鐘卡位",
                        tip = "前1-4排是濺水區！第5排中央走道最方便嬰兒車進出。"
                    )
                    AppLanguage.KO -> item.copy(
                        name = "대형 수조 돌고래쇼 & 체험존",
                        parkCategory = "수족관・놀이공원",
                        bestTimeSlot = "공연 25분 전 우선석 확보",
                        tip = "1~4열은 물보라 구역! 5열 중앙 통로가 유모차 이동에 가장 편합니다."
                    )
                    AppLanguage.ES -> item.copy(
                        name = "Show de Delfines y Acuario",
                        parkCategory = "Acuario / Parque",
                        bestTimeSlot = "Llegar 25 min antes",
                        tip = "¡Filas 1-4 mojan! La fila 5 junto al pasillo es ideal para carritos."
                    )
                    AppLanguage.FR -> item.copy(
                        name = "Spectacle Dauphins & Bassin Tactile",
                        parkCategory = "Aquarium / Parc",
                        bestTimeSlot = "Arriver 25 min avant",
                        tip = "Rangs 1-4 : zone d'éclaboussures ! Rang 5 pratique pour les poussettes."
                    )
                    AppLanguage.DE -> item.copy(
                        name = "Delfin-Show & Streichelbecken",
                        parkCategory = "Aquarium / Park",
                        bestTimeSlot = "25 Min. vorher Platz sichern",
                        tip = "Reihe 1-4 sind Spritzwasserzone! Reihe 5 am Mittelgang optimal für Buggys."
                    )
                    else -> item.copy(
                        name = "Show de Golfinhos e Tanque Interativo",
                        parkCategory = "Aquário / Parque",
                        bestTimeSlot = "Chegar 25 min antes",
                        tip = "Fileiras 1-4 molham! Fileira 5 no corredor central facilita com carrinho."
                    )
                }
                else -> when (eff) {
                    AppLanguage.EN -> item.copy(
                        name = "Hakone Panoramic Ropeway",
                        parkCategory = "Nature / Ropeway",
                        bestTimeSlot = "Before 10:00 (clear Mt. Fuji view)",
                        tip = "Barrier-free gondola fits unfolded strollers. Pack candy or drinks for ear pressure."
                    )
                    AppLanguage.ZH_CN -> item.copy(
                        name = "箱根绝景全景空中缆车",
                        parkCategory = "自然・缆车",
                        bestTimeSlot = "10:00前（富士山清晰可见）",
                        tip = "无障碍吊厢可直接推入未折叠的婴儿车，备好润喉糖或水防耳鸣。"
                    )
                    AppLanguage.ZH_TW -> item.copy(
                        name = "箱根絕景全景空中纜車",
                        parkCategory = "自然・纜車",
                        bestTimeSlot = "10:00前（富士山最清晰）",
                        tip = "無障礙車廂免收嬰兒車即可搭乘，建議攜帶糖果或水緩解耳壓。"
                    )
                    AppLanguage.KO -> item.copy(
                        name = "하코네 절경 파노라마 로프웨이",
                        parkCategory = "자연・로프웨이",
                        bestTimeSlot = "오전 10시 전 (후지산 선명)",
                        tip = "유모차를 접지 않고 타는 배리어프리 곤돌라. 귀 멍멍함 대비 사탕·음료 지참!"
                    )
                    AppLanguage.ES -> item.copy(
                        name = "Teleférico Panorámico de Hakone",
                        parkCategory = "Naturaleza / Teleférico",
                        bestTimeSlot = "Antes de 10:00 (vista del Monte Fuji)",
                        tip = "Cabina accesible sin plegar el carrito. Lleva caramelos para los oídos."
                    )
                    AppLanguage.FR -> item.copy(
                        name = "Téléphérique Panoramique de Hakone",
                        parkCategory = "Nature / Téléphérique",
                        bestTimeSlot = "Avant 10:00 (vue nette sur le Mont Fuji)",
                        tip = "Cabine accessible sans plier la poussette. Prévoir bonbons ou eau pour les oreilles."
                    )
                    AppLanguage.DE -> item.copy(
                        name = "Hakone Panorama-Seilbahn",
                        parkCategory = "Natur / Seilbahn",
                        bestTimeSlot = "Vor 10:00 (klarer Fuji-Blick)",
                        tip = "Barrierefreie Gondel für ungefaltete Buggys. Bonbons für Druckausgleich einpacken!"
                    )
                    else -> item.copy(
                        name = "Teleférico Panorâmico de Hakone",
                        parkCategory = "Natureza / Teleférico",
                        bestTimeSlot = "Antes das 10:00 (Monte Fuji visível)",
                        tip = "Gôndola acessível sem dobrar o carrinho. Leve balas ou água para os ouvidos."
                    )
                }
            }
        }
    }

    fun localizedRegionalGourmets(language: AppLanguage): List<RegionalSouvenirGourmet> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return TravelCatalogs.regionalGourmets
        return TravelCatalogs.regionalGourmets.map { g ->
            when (g.id) {
                "ekiben_1" -> when (eff) {
                    AppLanguage.EN -> g.copy(category = "Ekiben", name = "Shinkansen E5 / Doctor Yellow Ceramic Bento", stationOrSpot = "Tokyo Station 'Matsuri' / Shinagawa / Shin-Yokohama", description = "Ceramic train container doubles as a kids plate or coin bank at home!")
                    AppLanguage.ZH_CN -> g.copy(category = "铁路便当", name = "新干线E5系・黄博士陶瓷便当", stationOrSpot = "东京站「驿弁屋 祭」/ 品川 / 新横滨", description = "吃完后陶瓷餐盒可带回家当餐盘或存钱罐，孩子超喜欢！")
                    AppLanguage.ZH_TW -> g.copy(category = "鐵路便當", name = "新幹線E5系・黃博士陶瓷便當", stationOrSpot = "東京站「駅弁屋 祭」/ 品川 / 新橫濱", description = "吃完後陶瓷盒可帶回家當餐盤或存錢筒，孩子最愛！")
                    AppLanguage.KO -> g.copy(category = "에키벤", name = "신칸센 E5계・닥터옐로우 도자기 도시락", stationOrSpot = "도쿄역 에키벤야 마쓰리 / 시나가와 / 신요코하마", description = "다 먹은 뒤 집에서 그릇이나 저금통으로 쓰는 도자기 용기!")
                    AppLanguage.ES -> g.copy(category = "Bento Estación", name = "Bento Cerámico Shinkansen E5 / Dr. Yellow", stationOrSpot = "Estación de Tokio / Shinagawa / Shin-Yokohama", description = "¡La caja de cerámica sirve en casa de plato infantil o hucha!")
                    AppLanguage.FR -> g.copy(category = "Ekiben", name = "Bento Céramique Shinkansen E5 / Dr Yellow", stationOrSpot = "Gare de Tokyo / Shinagawa / Shin-Yokohama", description = "Le coffret en céramique devient assiette ou tirelire à la maison !")
                    AppLanguage.DE -> g.copy(category = "Ekiben", name = "Shinkansen E5 / Doctor Yellow Keramik-Bento", stationOrSpot = "Bahnhof Tokio / Shinagawa / Shin-Yokohama", description = "Keramikbox dient zu Hause als Kinderteller oder Spardose!")
                    else -> g.copy(category = "Bento Estação", name = "Bento Cerâmico Shinkansen E5 / Dr. Yellow", stationOrSpot = "Estação Tóquio / Shinagawa / Shin-Yokohama", description = "O pote cerâmico vira prato ou cofrinho em casa!")
                }
                "ekiben_2" -> when (eff) {
                    AppLanguage.EN -> g.copy(category = "Ekiben", name = "Odawara Sea Bream Rice & Kuroge Wagyu Two-Tier", stationOrSpot = "Odawara / Hakone-Yumoto Station", description = "Sweet sea bream flakes and tender beef. Egg- and dairy-free, easy to share.")
                    AppLanguage.ZH_CN -> g.copy(category = "铁路便当", name = "小田原名物 鲷鱼饭与黑毛和牛双层便当", stationOrSpot = "小田原站 / 箱根汤本站", description = "香甜鲷鱼松搭配嫩滑和牛，不含蛋奶，方便亲子分食。")
                    AppLanguage.ZH_TW -> g.copy(category = "鐵路便當", name = "小田原名物 鯛魚飯與黑毛和牛雙層便當", stationOrSpot = "小田原站 / 箱根湯本站", description = "鮮甜鯛魚鬆與軟嫩和牛，無蛋無奶好分享。")
                    AppLanguage.KO -> g.copy(category = "에키벤", name = "오다와라 명물 도미밥 & 와규 2단 도시락", stationOrSpot = "오다와라역 / 하코네유모토역", description = "달콤한 도미 소보로와 부드러운 와규. 계란·우유 미사용!")
                    AppLanguage.ES -> g.copy(category = "Bento Estación", name = "Arroz de Besugo de Odawara y Wagyu 2 Pisos", stationOrSpot = "Estación Odawara / Hakone-Yumoto", description = "Pesca suave y carne tierna; sin huevo ni lácteos, ideal para compartir.")
                    AppLanguage.FR -> g.copy(category = "Ekiben", name = "Riz à la Daurade d'Odawara & Wagyu", stationOrSpot = "Gare d'Odawara / Hakone-Yumoto", description = "Daurade douce et bœuf wagyu tendre. Sans œuf ni lait.")
                    AppLanguage.DE -> g.copy(category = "Ekiben", name = "Odawara Doraden-Reis & Wagyu 2-stöckig", stationOrSpot = "Bahnhof Odawara / Hakone-Yumoto", description = "Milder Fisch und zartes Wagyu. Ohne Ei und Milch.")
                    else -> g.copy(category = "Bento Estação", name = "Arroz de Pargo de Odawara e Wagyu 2 Andares", stationOrSpot = "Estação Odawara / Hakone-Yumoto", description = "Peixe adocicado e carne macia, sem ovo ou leite.")
                }
                "sa_1" -> when (eff) {
                    AppLanguage.EN -> g.copy(category = "Highway Stop", name = "Ebina SA Melonpan & Hakone Farm Soft-Serve", stationOrSpot = "Tomei Expwy Ebina SA (Outbound)", description = "Crispy outside with rich melon cream inside! Great treat near the lawn plaza.")
                    AppLanguage.ZH_CN -> g.copy(category = "服务区美食", name = "海老名服务区招牌蜜瓜包与箱根牧场霜淇淋", stationOrSpot = "东名高速 海老名服务区(下行)", description = "外酥内含香浓蜜瓜奶油！可在服务区草坪旁悠闲享用的招牌甜点。")
                    AppLanguage.ZH_TW -> g.copy(category = "休息站美食", name = "海老名休息站招牌哈密瓜麵包＆牧場霜淇淋", stationOrSpot = "東名高速 海老名休息站(下行)", description = "外酥內含香濃哈密瓜奶油！草皮廣場旁最佳小憩甜品。")
                    AppLanguage.KO -> g.copy(category = "휴게소 맛집", name = "에비나 SA 메론빵 & 하코네 목장 아이스크림", stationOrSpot = "도메이 고속도로 에비나 SA (하행)", description = "겉바속촉 멜론 크림빵! 잔디 광장에서 쉬기 딱 좋습니다.")
                    AppLanguage.ES -> g.copy(category = "Área de Servicio", name = "Melonpan de Ebina y Helado de Hakone", stationOrSpot = "Autopista Tomei Á.S. Ebina", description = "Crujiente por fuera con crema de melón; ideal para descansar en el césped.")
                    AppLanguage.FR -> g.copy(category = "Aire Autoroute", name = "Melonpan d'Ebina & Glace de Hakone", stationOrSpot = "Autoroute Tomei Aire d'Ebina", description = "Croustillant à l'extérieur et fondant au melon ; parfait sur la pelouse.")
                    AppLanguage.DE -> g.copy(category = "Raststätte", name = "Ebina SA Melonpan & Hakone-Softeis", stationOrSpot = "Tomei Raststätte Ebina SA", description = "Außen knusprig, innen mit Melonencreme! Toll zur Pause im Grünen.")
                    else -> g.copy(category = "Parada de Rodovia", name = "Melonpan de Ebina e Sorvete de Hakone", stationOrSpot = "Rodovia Tomei Parada Ebina", description = "Crocante por fora e recheio cremoso; ótimo para pausa no gramado.")
                }
                "souv_1" -> when (eff) {
                    AppLanguage.EN -> g.copy(category = "Sweets & Gifts", name = "Hakone Yumochi (Chimoto) 10-Piece Box", stationOrSpot = "Hakone-Yumoto Station Street", description = "Fluffy yuzu-scented mochi classic. Individually wrapped for family & grandparents.")
                    AppLanguage.ZH_CN -> g.copy(category = "铭菓伴手礼", name = "箱根汤饼（Chimoto）独立包装10入", stationOrSpot = "箱根汤本商店街", description = "带有清香柚子味、松软如云的白玉名点，独立包装送长辈同事最合适。")
                    AppLanguage.ZH_TW -> g.copy(category = "銘菓伴手禮", name = "箱根湯餅（Chimoto）獨立包裝10入", stationOrSpot = "箱根湯本商店街", description = "散發清香柚子味、綿密如雲的箱根代表名產。")
                    AppLanguage.KO -> g.copy(category = "명과·기념품", name = "하코네 유모치 (치모토) 개별포장 10입", stationOrSpot = "하코네유모토 역 앞 거리", description = "폭신한 식감에 유자 향이 은은한 하코네 대표 화과자.")
                    AppLanguage.ES -> g.copy(category = "Dulces y Regalos", name = "Hakone Yumochi (Chimoto) Caja x10", stationOrSpot = "Calle de Hakone-Yumoto", description = "Mochi esponjoso con aroma de yuzu en envase individual.")
                    AppLanguage.FR -> g.copy(category = "Douceurs", name = "Hakone Yumochi (Chimoto) Boîte de 10", stationOrSpot = "Rue devant gare Hakone-Yumoto", description = "Mochi aérien au parfum de yuzu, emballé individuellement.")
                    AppLanguage.DE -> g.copy(category = "Süßes & Souvenir", name = "Hakone Yumochi (Chimoto) 10er-Box", stationOrSpot = "Ladenstraße Hakone-Yumoto", description = "Flaumiger Mochi mit Yuzu-Note, einzeln verpackt als Mitbringsel.")
                    else -> g.copy(category = "Doces e Lembranças", name = "Hakone Yumochi (Chimoto) Caixa c/ 10", stationOrSpot = "Rua de Hakone-Yumoto", description = "Mochi fofinho com aroma de yuzu embalado individualmente.")
                }
                "souv_2" -> when (eff) {
                    AppLanguage.EN -> g.copy(category = "Ekiben", name = "Hippari Dako-Meshi Octopus Pot Bento", stationOrSpot = "Shin-Osaka / Kyoto / Kobe Station", description = "Simmered octopus and seasonal veggies packed in an octopus-trap ceramic pot!")
                    AppLanguage.ZH_CN -> g.copy(category = "铁路便当", name = "章鱼陶罐饭（淡路屋）特制陶壶", stationOrSpot = "新大阪站 / 京都站 / 神户站", description = "满满焖炖章鱼与时令蔬菜，章鱼壶陶器可留作旅行纪念。")
                    AppLanguage.ZH_TW -> g.copy(category = "鐵路便當", name = "章魚陶罐飯（淡路屋）特製陶壺", stationOrSpot = "新大阪站 / 京都站 / 神戶站", description = "滿滿燉煮章魚與時蔬，陶壺本身是非常有趣的旅行紀念品。")
                    AppLanguage.KO -> g.copy(category = "에키벤", name = "문어 항아리 도시락 (아와지야)", stationOrSpot = "신오사카역 / 교토역 / 고베역", description = "문어 조림과 계절 채소가 가득! 문어 항아리 도자기는 기념품으로 인기.")
                    AppLanguage.ES -> g.copy(category = "Bento Estación", name = "Arroz con Pulpo en Vasija (Awajiya)", stationOrSpot = "Est. Shin-Osaka / Kioto / Kobe", description = "Pulpo guisado y verduras en una original vasija cerámica de recuerdo.")
                    AppLanguage.FR -> g.copy(category = "Ekiben", name = "Riz au Poulpe en Pot Céramique (Awajiya)", stationOrSpot = "Gares Shin-Osaka / Kyoto / Kobe", description = "Poulpe mijoté et légumes dans un joli pot réutilisable en souvenir.")
                    AppLanguage.DE -> g.copy(category = "Ekiben", name = "Oktopus-Reis im Tontopf (Awajiya)", stationOrSpot = "Bhf Shin-Osaka / Kyoto / Kobe", description = "Geschmorter Oktopus & Gemüse in einem Sammel-Keramiktopf.")
                    else -> g.copy(category = "Bento Estação", name = "Arroz com Polvo no Pote (Awajiya)", stationOrSpot = "Estações Shin-Osaka / Kyoto / Kobe", description = "Polvo cozido e legumes em um pote de cerâmica colecionável.")
                }
                else -> when (eff) {
                    AppLanguage.EN -> g.copy(category = "Sweets & Gifts", name = "Hokkaido Cheese Omelette & Shiroi Koibito", stationOrSpot = "New Chitose Airport / Sapporo Station", description = "Melt-in-your-mouth soufflé cheesecake and crisp cookies; easy to share.")
                    AppLanguage.ZH_CN -> g.copy(category = "铭菓伴手礼", name = "北海道生乳芝士蛋糕卷与白色恋人", stationOrSpot = "新千岁机场 / 札幌站", description = "入口即化的舒芙蕾芝士与经典夹心饼干，独立包装超好分享！")
                    AppLanguage.ZH_TW -> g.copy(category = "銘菓伴手禮", name = "北海道生乳起司歐姆蕾＆白色戀人", stationOrSpot = "新千歲機場 / 札幌站", description = "入口即化的舒芙蕾起司與經典夾心餅乾，分送親友首選！")
                    AppLanguage.KO -> g.copy(category = "명과·기념품", name = "홋카이도 생치즈 오믈렛 & 시로이 코이비토", stationOrSpot = "신치토세 공항 / 삿포로역", description = "사르르 녹는 수플레 치즈와 개별포장 랑그드샤 과자!")
                    AppLanguage.ES -> g.copy(category = "Dulces y Regalos", name = "Soufflé de Queso de Hokkaido y Shiroi Koibito", stationOrSpot = "Aeropuerto Shin-Chitose / Sapporo", description = "Pastel ligero de queso y galletas crujientes en paquetes individuales.")
                    AppLanguage.FR -> g.copy(category = "Douceurs", name = "Soufflé au Fromage d'Hokkaido & Shiroi Koibito", stationOrSpot = "Aéroport Shin-Chitose / Sapporo", description = "Gâteau fondant au fromage et biscuits fins faciles à offrir.")
                    AppLanguage.DE -> g.copy(category = "Süßes & Souvenir", name = "Hokkaido Käsesoufflé & Shiroi Koibito", stationOrSpot = "Flughafen Neu-Chitose / Sapporo", description = "Zarter Soufflé-Käsekuchen und einzeln verpackte Kekse.")
                    else -> g.copy(category = "Doces e Lembranças", name = "Suflê de Queijo de Hokkaido e Shiroi Koibito", stationOrSpot = "Aeroporto Shin-Chitose / Sapporo", description = "Bolo leve de queijo e biscoitos embalados individualmente.")
                }
            }
        }
    }

    fun localizedTriageGuides(language: AppLanguage): List<PediatricTriageGuide> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return TravelCatalogs.triageGuides
        return TravelCatalogs.triageGuides.map { t ->
            when (t.id) {
                "tri_fever" -> when (eff) {
                    AppLanguage.EN -> t.copy(
                        symptomTitle = "Sudden Fever (38.0°C / 100.4°F+)",
                        urgencyLevel = "See a clinic today (#8000 Pediatric Line in JP)",
                        checkPoints = listOf("Is the baby under 3 months old? (Seek urgent care immediately)", "Taking small sips of fluids & urinating?", "Alert & making eye contact?", "Any seizures or bluish lips?"),
                        immediateActions = listOf("Dress lightly to prevent overheating (warm if shivering)", "Give 1 tsp oral rehydration solution every 5 minutes", "Borrow thermometer/ice pack from hotel front desk"),
                        itemsNeeded = listOf("Kids fever reducer", "Cooling gel sheets", "Oral rehydration drink", "Insurance/ID cards")
                    )
                    AppLanguage.ZH_CN -> t.copy(
                        symptomTitle = "突发高烧（38.0℃以上）",
                        urgencyLevel = "建议当日就诊（日本可拨 #8000 儿科咨询）",
                        checkPoints = listOf("是否为3个月以下婴儿发烧？（未满3个月请立即就医）", "能否少量多次喝水并正常排尿？", "呼唤时有眼神交流和反应吗？", "有无抽搐或嘴唇发紫？"),
                        immediateActions = listOf("适度减少衣物散热（若四肢冰凉发抖则先保暖）", "每5分钟喂一小勺口服补液盐", "向酒店前台借体温计和冰枕，确认夜间急诊"),
                        itemsNeeded = listOf("儿童退烧药", "退热贴・冰袋", "口服补液盐", "母子手册・医保凭证")
                    )
                    AppLanguage.ZH_TW -> t.copy(
                        symptomTitle = "突發高燒（38.0℃以上）",
                        urgencyLevel = "建議當日就醫（日本可撥 #8000 兒童諮詢）",
                        checkPoints = listOf("是否為3個月以下嬰兒發燒？（未滿3個月請立即就醫）", "能否少量飲水並正常排尿？", "喚叫時是否有反應與眼神交流？", "有無抽搐或嘴唇發紫？"),
                        immediateActions = listOf("減少衣物幫助散熱（若發冷手腳冰冷則適度保暖）", "每5分鐘補充一小匙電解質補液", "向飯店櫃檯借體溫計與冰枕"),
                        itemsNeeded = listOf("兒童退燒藥", "退熱貼・保冷劑", "電解質液", "健保醫療證件")
                    )
                    AppLanguage.KO -> t.copy(
                        symptomTitle = "갑작스러운 고열 (38.0℃ 이상)",
                        urgencyLevel = "당일 진료 권장 (일본 #8000 소아 상담)",
                        checkPoints = listOf("생후 3개월 미만 영아인가요? (즉시 병원 방문)", "수분을 조금씩 섭취하고 소변을 보나요?", "불렀을 때 눈을 맞추고 반응하나요?", "경련이나 입술이 파래지는 증상은 없나요?"),
                        immediateActions = listOf("열이 갇히지 않게 가볍게 입히기 (오한 시엔 보온)", "5분마다 경구수액 한 스푼씩 보충", "프런트에 얼음베개·체온계 요청 및 야간 병원 확인"),
                        itemsNeeded = listOf("어린이 해열제", "쿨링시트·아이스팩", "경구수액", "건강보험·여권")
                    )
                    AppLanguage.ES -> t.copy(
                        symptomTitle = "Fiebre repentina (≥ 38.0°C)",
                        urgencyLevel = "Consultar médico hoy (#8000 pediatría)",
                        checkPoints = listOf("¿Menor de 3 meses? (Urgencias inmediatas)", "¿Bebe líquidos y orina con normalidad?", "¿Responde y mantiene contacto visual?", "¿Sin convulsiones ni labios azulados?"),
                        immediateActions = listOf("Aligerar ropa si tiene calor (abrigar si tiembla)", "Dar 1 cucharadita de suero cada 5 minutos", "Pedir termómetro o bolsa de hielo en recepción"),
                        itemsNeeded = listOf("Antitérmico infantil", "Parches fríos", "Suero oral", "Tarjeta sanitaria")
                    )
                    AppLanguage.FR -> t.copy(
                        symptomTitle = "Fièvre soudaine (≥ 38,0°C)",
                        urgencyLevel = "Consulter aujourd'hui (#8000 pédiatrie)",
                        checkPoints = listOf("Nourrisson de moins de 3 mois ? (Urgences)", "Boit-il un peu et urine-t-il normalement ?", "Est-il réactif avec contact visuel ?", "Absence de convulsions ou lèvres bleues ?"),
                        immediateActions = listOf("Découvrir légèrement pour évacuer la chaleur", "Donner 1 c. à café de soluté toutes les 5 min", "Demander thermomètre et glace à la réception"),
                        itemsNeeded = listOf("Antipyrétique enfant", "Compresses fraîches", "Soluté réhydratant", "Carte santé")
                    )
                    AppLanguage.DE -> t.copy(
                        symptomTitle = "Plötzliches Fieber (ab 38,0°C)",
                        urgencyLevel = "Heute ärztlich abklären (#8000 Kinderarzt-Info)",
                        checkPoints = listOf("Kind unter 3 Monaten? (Sofort zum Arzt)", "Nimmt es Flüssigkeit auf und hat nasse Windeln?", "Reagiert es mit Blickkontakt?", "Keine Krämpfe oder blauen Lippen?"),
                        immediateActions = listOf("Leicht anziehen gegen Wärmestau", "Alle 5 Min. 1 Teelöffel Elektrolytlösung geben", "Fieberthermometer & Kühlpack an der Rezeption leihen"),
                        itemsNeeded = listOf("Kinder-Fiebermittel", "Kühlpads", "Elektrolyt-Lösung", "Versicherungskarte")
                    )
                    else -> t.copy(
                        symptomTitle = "Febre súbita (38,0°C ou mais)",
                        urgencyLevel = "Avaliação médica hoje (#8000 pediatria)",
                        checkPoints = listOf("Bebê com menos de 3 meses? (Ir ao pronto-socorro)", "Aceita líquidos em pequenos goles?", "Responde ao chamado e faz contato visual?", "Sem convulsões ou lábios arroxeados?"),
                        immediateActions = listOf("Vestir roupas leves para dissipar calor", "Dar 1 colher de soro oral a cada 5 minutos", "Pedir termômetro e bolsa de gelo na recepção"),
                        itemsNeeded = listOf("Antitérmico infantil", "Compressas frias", "Soro oral", "Documentos médicos")
                    )
                }
                "tri_motion" -> when (eff) {
                    AppLanguage.EN -> t.copy(
                        symptomTitle = "Motion Sickness & Nausea",
                        urgencyLevel = "Observation & Self-Care",
                        checkPoints = listOf("Ensure vomiting did not follow a head injury", "Check if skin color improves after resting"),
                        immediateActions = listOf("Open window for fresh air and loosen tight belts", "Recline slightly and look at distant horizon (no screens)", "Rest stomach for 30 min, rinse mouth, sip cool water"),
                        itemsNeeded = listOf("Motion bags", "Wet wipes & spare shirt", "Kids motion-sickness tablets", "Cool water")
                    )
                    AppLanguage.ZH_CN -> t.copy(
                        symptomTitle = "晕车・恶心・呕吐",
                        urgencyLevel = "观察与居家护理",
                        checkPoints = listOf("是否排除头部撞击后的呕吐？", "呕吐后脸色是否逐渐恢复红润？"),
                        immediateActions = listOf("开窗通入新鲜空气，松开安全带或衣领", "侧卧休息并眺望远方景色（停止看屏幕或看书）", "静养约30分钟、漱口后少量多次饮水"),
                        itemsNeeded = listOf("呕吐袋", "湿巾与换洗衣物", "儿童晕车药", "清凉饮用水")
                    )
                    AppLanguage.ZH_TW -> t.copy(
                        symptomTitle = "暈車・噁心・嘔吐",
                        urgencyLevel = "觀察與居家照護",
                        checkPoints = listOf("確認非頭部撞擊後的嘔吐", "嘔吐後臉色是否逐漸恢復"),
                        immediateActions = listOf("開窗透氣並放鬆衣物與安全帶", "側躺休息並看遠處風景（暫停看手機書本）", "休息30分鐘、漱口後分次補水"),
                        itemsNeeded = listOf("清潔袋", "濕紙巾與替換衣物", "兒童暈車藥", "冷水")
                    )
                    AppLanguage.KO -> t.copy(
                        symptomTitle = "멀미・메스꺼움・구토",
                        urgencyLevel = "경과 관찰 및 셀프 케어",
                        checkPoints = listOf("머리를 심하게 부딪힌 뒤의 구토가 아닌가요?", "토한 뒤 안색이 서서히 돌아오고 있나요?"),
                        immediateActions = listOf("창문을 열어 환기하고 옷·벨트를 느슨하게 풀기", "옆으로 눕히고 먼 풍경 보기 (스마트폰·책 중단)", "30분간 속을 진정시킨 뒤 물 한 모금씩 섭취"),
                        itemsNeeded = listOf("위생 봉투", "물티슈와 여벌 옷", "어린이 멀미약", "시원한 물")
                    )
                    AppLanguage.ES -> t.copy(
                        symptomTitle = "Mareo en viaje y náuseas",
                        urgencyLevel = "Observación y autocuidado",
                        checkPoints = listOf("¿No fue tras un golpe en la cabeza?", "¿Mejora el color tras descansar?"),
                        immediateActions = listOf("Abrir ventana para aire fresco y aflojar cinturón", "Mirar al horizonte lejano (sin pantallas ni libros)", "Reposar 30 min y beber agua en pequeños sorbos"),
                        itemsNeeded = listOf("Bolsas de mareo", "Toallitas y muda", "Biodramina infantil", "Agua fría")
                    )
                    AppLanguage.FR -> t.copy(
                        symptomTitle = "Mal des transports & nausées",
                        urgencyLevel = "Surveillance & repos",
                        checkPoints = listOf("Vérifier l'absence de choc à la tête", "Le teint s'améliore-t-il après repos ?"),
                        immediateActions = listOf("Ouvrir la fenêtre et desserrer les vêtements", "Regarder au loin (pas d'écran ni de livre)", "Attendre 30 min puis réhydrater à petites gorgées"),
                        itemsNeeded = listOf("Sacs vomitoires", "Lingettes & rechange", "Antinauséeux enfant", "Eau fraîche")
                    )
                    AppLanguage.DE -> t.copy(
                        symptomTitle = "Reiseübelkeit & Erbrechen",
                        urgencyLevel = "Beobachten & Selbsthilfe",
                        checkPoints = listOf("Kein vorheriger Sturz auf den Kopf?", "Bessert sich die Gesichtsfarbe nach Pause?"),
                        immediateActions = listOf("Fenster öffnen und enge Kleidung lockern", "In die Ferne schauen (keine Bildschirme/Bücher)", "30 Min. Magenruhe, dann schluckweise Wasser"),
                        itemsNeeded = listOf("Spucktüten", "Feuchttücher & Ersatzshirt", "Reisekaugummi Kinder", "Kühles Wasser")
                    )
                    else -> t.copy(
                        symptomTitle = "Enjoo de viagem e náusea",
                        urgencyLevel = "Observação e cuidados",
                        checkPoints = listOf("Não houve pancada na cabeça antes?", "A cor do rosto melhora após repouso?"),
                        immediateActions = listOf("Abrir janela para ar fresco e afrouxar roupas", "Olhar para o horizonte distante (sem telas)", "Aguardar 30 min e oferecer água aos poucos"),
                        itemsNeeded = listOf("Saquinhos higiênicos", "Lenços e troca", "Remédio de enjoo infantil", "Água fresca")
                    )
                }
                else -> when (eff) {
                    AppLanguage.EN -> t.copy(
                        symptomTitle = "Post-Meal Hives or Wheezing (Allergy Alert)",
                        urgencyLevel = "CALL EMERGENCY (119 / Use EpiPen)",
                        checkPoints = listOf("Any noisy breathing, wheezing, or barking cough?", "Full-body hives, swollen lips/eyelids, or severe tummy pain?"),
                        immediateActions = listOf("Inject prescribed EpiPen into outer thigh without delay", "Lay flat with legs slightly raised (on side if vomiting)", "Call 119 immediately and show dish ingredient photos to medics"),
                        itemsNeeded = listOf("EpiPen / antihistamine", "Photo of meal ingredients", "Health insurance / ID")
                    )
                    AppLanguage.ZH_CN -> t.copy(
                        symptomTitle = "餐后荨麻疹或咳嗽喘息（疑似严重过敏）",
                        urgencyLevel = "立即拨打急救 (119 / 准备肾上腺素笔)",
                        checkPoints = listOf("是否出现呼吸困难、哮鸣音或犬吠样咳嗽？", "是否全身泛红、嘴唇眼睑肿胀或剧烈腹痛？"),
                        immediateActions = listOf("若备有医生处方肾上腺素笔，立即在大腿外侧注射", "平躺并略微抬高双脚（呕吐时将头侧偏）", "立即拨打119急救，向医护人员出示餐食配料照片"),
                        itemsNeeded = listOf("肾上腺素笔 / 抗组胺药", "餐食配料成分照片", "医保与身份证明")
                    )
                    AppLanguage.ZH_TW -> t.copy(
                        symptomTitle = "餐後蕁麻疹或喘咳（疑似過敏反應）",
                        urgencyLevel = "立即叫救護車 (119 / 準備腎上腺素筆)",
                        checkPoints = listOf("是否呼吸困難、喘鳴或狗吠樣咳嗽？", "是否全身紅腫、嘴唇眼皮浮腫或劇烈腹痛？"),
                        immediateActions = listOf("若有處方腎上腺素自動注射筆請立即施打於大腿外側", "平躺並微墊高雙腳（嘔吐時臉朝側邊）", "立刻撥打119並出示餐點成分紀錄給救護人員"),
                        itemsNeeded = listOf("腎上腺素筆 / 抗組織胺", "餐點成分照片", "健保與身分證件")
                    )
                    AppLanguage.KO -> t.copy(
                        symptomTitle = "식후 두드러기・기침 (알레르기 의심)",
                        urgencyLevel = "즉시 응급 신고 (119 / 에피펜 확인)",
                        checkPoints = listOf("숨쉬기 힘들거나 쌕쌕거리는 소리가 나나요?", "온몸 발진, 입술·눈꺼풀 붓기, 심한 복통이 있나요?"),
                        immediateActions = listOf("에피펜 처방이 있다면 지체 없이 허벅지 바깥쪽에 주사", "다리를 살짝 높이고 눕히기 (구토 시 고개 옆으로)", "즉시 119 신고 후 섭취한 음식 원재료 사진 전달"),
                        itemsNeeded = listOf("에피펜 / 항히스타민제", "음식 성분표 사진", "보험증・신분증")
                    )
                    AppLanguage.ES -> t.copy(
                        symptomTitle = "Urticaria o tos tras comer (Posible alergia)",
                        urgencyLevel = "URGENCIAS INMEDIATAS (119 / EpiPen)",
                        checkPoints = listOf("¿Dificultad para respirar o sibilancias?", "¿Ronchas generalizadas, hinchazón de labios o dolor fuerte?"),
                        immediateActions = listOf("Aplicar EpiPen en el muslo externo si está prescrito", "Tumbar con piernas ligeramente elevadas (de lado si vomita)", "Llamar al 119 y mostrar foto de ingredientes"),
                        itemsNeeded = listOf("EpiPen / antihistamínico", "Foto de ingredientes", "Tarjeta sanitaria")
                    )
                    AppLanguage.FR -> t.copy(
                        symptomTitle = "Urticaire ou toux après repas (Allergie)",
                        urgencyLevel = "APPELER LES SECOURS (119 / Anapen)",
                        checkPoints = listOf("Respiration sifflante ou difficile ?", "Plaques étendues, lèvres/paupières gonflées ou douleur ?"),
                        immediateActions = listOf("Injecter l'auto-injecteur dans la cuisse sans attendre", "Allonger jambes surélevées (sur le côté si vomissements)", "Appeler le 119 et montrer la liste d'ingrédients"),
                        itemsNeeded = listOf("Auto-injecteur / antihistaminique", "Photo des ingrédients", "Carte d'assurance")
                    )
                    AppLanguage.DE -> t.copy(
                        symptomTitle = "Nesselsucht oder Husten nach dem Essen (Allergie)",
                        urgencyLevel = "SOFORT NOTRUF (119 / Adrenalin-Pen)",
                        checkPoints = listOf("Atemnot, Pfeifen oder bellender Husten?", "Schwellung an Lippen/Lidern oder starker Ausschlag?"),
                        immediateActions = listOf("Verschriebenen Notfall-Pen sofort in den äußeren Oberschenkel", "Flach lagern mit leicht erhöhten Beinen (bei Übelkeit Seitenlage)", "Sofort Notruf 119 wählen und Zutatenfoto zeigen"),
                        itemsNeeded = listOf("Notfall-Pen / Antihistaminikum", "Foto der Speisezutaten", "Versicherungskarte")
                    )
                    else -> t.copy(
                        symptomTitle = "Urticária ou tosse após refeição (Alergia)",
                        urgencyLevel = "EMERGÊNCIA IMEDIATA (119 / EpiPen)",
                        checkPoints = listOf("Falta de ar, chiado ou tosse intensa?", "Inchaço nos lábios/pálpebras ou manchas pelo corpo?"),
                        immediateActions = listOf("Aplicar EpiPen prescrito na lateral da coxa sem hesitar", "Deitar com pernas levemente elevadas", "Ligar 119 e mostrar foto dos ingredientes"),
                        itemsNeeded = listOf("EpiPen / antialérgico", "Foto dos ingredientes", "Documento de saúde")
                    )
                }
            }
        }
    }

    fun localizedBingoItems(items: List<BingoCellItem>, language: AppLanguage): List<BingoCellItem> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return items
        return items.map { cell ->
            val localizedTitle = when (cell.index) {
                0 -> mapCell(eff, "Try local soft-serve", "吃当地特色冰淇淋", "吃當地特色霜淇淋", "지역 특산 소프트아이스크림", "Probar helado local", "Goûter la glace locale", "Lokales Softeis essen", "Provar sorvete local")
                1 -> mapCell(eff, "Photo at comic cutout board", "与趣味立牌合影", "在立牌看板拍紀念照", "포토존 패널 기념촬영", "Foto en panel divertido", "Photo au panneau ludique", "Foto an der Fotowand", "Foto no painel divertido")
                2 -> mapCell(eff, "Collect a station stamp", "盖一枚车站纪念章", "蓋一個車站紀念章", "역·시설 스탬프 찍기", "Sellar pasaporte en estación", "Tamponner un carnet en gare", "Bahnhofsstempel sammeln", "Carimbar selo da estação")
                3 -> mapCell(eff, "Enjoy footbath or onsen", "体验足汤或泡温泉", "體驗足湯或泡溫泉", "족욕 또는 온천 즐기기", "Disfrutar baño de pies/onsen", "Profiter d'un onsen/bain de pieds", "Fußbad oder Onsen genießen", "Aproveitar termas ou escalda-pés")
                4 -> mapCell(eff, "Spot a unique train or bus", "发现特色电车或巴士", "發現特別列車或巴士", "특별한 기차나 버스 발견", "Ver un tren o bus especial", "Repérer un train ou bus original", "Besonderen Zug/Bus entdecken", "Avistar trem ou ônibus diferente")
                5 -> mapCell(eff, "Visit a shrine or lookout", "参拜神社或看绝景展望台", "參拜神社或登高看絕景", "신사·전망대 절경 감상", "Visitar santuario o mirador", "Visiter sanctuaire ou belvédère", "Schrein oder Aussichtspunkt", "Visitar santuário ou mirante")
                6 -> mapCell(eff, "Finish a regional specialty", "品尝完当地特色美食", "完食當地特色美食", "지역 명물 요리 완식하기", "Probar plato típico regional", "Finir un plat régional", "Regionale Spezialität essen", "Saborear prato típico")
                7 -> mapCell(eff, "Pick matching family souvenirs", "买全家同款纪念品", "買全家同款伴手禮", "가족 커플 기념품 사기", "Elegir recuerdo familiar", "Acheter souvenir en famille", "Familiensouvenir kaufen", "Escolher lembrança em família")
                8 -> mapCell(eff, "Stargaze or enjoy night view", "观赏夜空星星或夜景", "欣賞夜空星星或夜景", "밤하늘 별 또는 야경 감상", "Ver estrellas o vista nocturna", "Observer étoiles ou vue de nuit", "Sterne oder Nachtblick sehen", "Observar estrelas ou vista noturna")
                else -> cell.title
            }
            cell.copy(title = localizedTitle)
        }
    }

    fun localizedRendezvousSpots(spots: List<RendezvousSpot>, language: AppLanguage): List<RendezvousSpot> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return spots
        return spots.map { s ->
            when (s.id) {
                "crowd_info_desk" -> when (eff) {
                    AppLanguage.EN -> s.copy(name = "Venue Information / Lost Child Desk", category = "Info Desk", note = "Reliable meeting mark near first-aid room. Save live GPS coordinates on arrival.")
                    AppLanguage.ZH_CN -> s.copy(name = "会场・设施综合问讯处", category = "综合问讯", note = "靠近寻人中心与救护室的标准会合点，到达后可一键更新实测GPS坐标。")
                    AppLanguage.ZH_TW -> s.copy(name = "會場・設施綜合服務台", category = "綜合服務台", note = "鄰近失物尋人中心與救護室，抵達後可儲存實測GPS座標。")
                    AppLanguage.KO -> s.copy(name = "행사장・시설 종합 안내소", category = "종합 안내", note = "미아 보호소와 의무실 근처 기본 합류 지점. 도착 후 현재 GPS로 갱신하세요.")
                    AppLanguage.ES -> s.copy(name = "Punto de Información / Niños Perdidos", category = "Información", note = "Referencia segura junto a primeros auxilios. Guarda tu GPS real al llegar.")
                    AppLanguage.FR -> s.copy(name = "Accueil / Point Information", category = "Accueil", note = "Repère fiable près du poste de secours. Enregistrez votre GPS réel sur place.")
                    AppLanguage.DE -> s.copy(name = "Veranstaltungs-Info / Fundbüro", category = "Infopunkt", note = "Sicherer Treffpunkt nahe Erste Hilfe. Bei Ankunft mit Live-GPS aktualisieren.")
                    else -> s.copy(name = "Balcão de Informações do Local", category = "Informações", note = "Ponto clássico perto de primeiros socorros. Salve o GPS real ao chegar.")
                }
                "crowd_station_outside" -> when (eff) {
                    AppLanguage.EN -> s.copy(name = "Nearest Station Concourse (Outside Gates)", category = "Station Gate", note = "Ticket gates get congested with weak signal—meet slightly outside the exits.")
                    AppLanguage.ZH_CN -> s.copy(name = "最近车站检票口外通道", category = "车站出口", note = "站内检票口易拥堵且信号差，建议出站后在稍宽敞的标志物旁会合。")
                    AppLanguage.ZH_TW -> s.copy(name = "最近車站驗票口外廣場", category = "車站出口", note = "驗票口內易人擠人且訊號差，建議出站後於寬敞處會合。")
                    AppLanguage.KO -> s.copy(name = "가장 가까운 역 개찰구 밖 광장", category = "역 개찰구", note = "개찰구 안쪽은 혼잡하고 통신이 느리므로 개찰구 밖 표지판 근처 권장.")
                    AppLanguage.ES -> s.copy(name = "Exterior de torniquetes de la estación", category = "Estación", note = "Los andenes se saturan; mejor reunirse justo fuera de las salidas.")
                    AppLanguage.FR -> s.copy(name = "Parvis extérieur de la gare", category = "Gare", note = "Les portiques saturent vite ; privilégiez l'extérieur de la sortie.")
                    AppLanguage.DE -> s.copy(name = "Bahnhofsvorplatz (außerhalb Schranken)", category = "Bahnhof", note = "An den Sperren staut es sich; Treffpunkt lieber draußen wählen.")
                    else -> s.copy(name = "Saguão Externo da Estação", category = "Estação", note = "Catracas congestionam rápido; encontrem-se do lado de fora das saídas.")
                }
                "crowd_detour_station" -> when (eff) {
                    AppLanguage.EN -> s.copy(name = "Next-Stop Detour Station / Side Exit", category = "Detour Route", note = "Dispersed exit route when main station restricts entry—safer with strollers.")
                    AppLanguage.ZH_CN -> s.copy(name = "相邻一站分流车站 / 备用出口", category = "绕行路线", note = "主站限流时使用的分散退场路线，推婴儿车或带幼童出行更安全。")
                    AppLanguage.ZH_TW -> s.copy(name = "鄰近一站分流車站 / 備用出口", category = "繞行路線", note = "主站實施管制時的安全分流路線，方便嬰兒車安全移動。")
                    AppLanguage.KO -> s.copy(name = "한 정거장 옆 우회 역・별도 출구", category = "우회 경로", note = "메인 역 입장 제한 시 분산 퇴장용. 유모차 동반 시 안전한 이동 경로.")
                    AppLanguage.ES -> s.copy(name = "Estación alternativa / Salida secundaria", category = "Ruta Desvío", note = "Ruta de dispersión más segura para carritos si hay control de acceso.")
                    AppLanguage.FR -> s.copy(name = "Gare voisine de délestage", category = "Déviation", note = "Itinéraire plus fluide pour poussettes en cas de régulation de foule.")
                    AppLanguage.DE -> s.copy(name = "Nachbarbahnhof / Nebenausgang", category = "Ausweichroute", note = "Ruhigere Ausweichroute mit Kinderwagen bei Überfüllung.")
                    else -> s.copy(name = "Estação Alternativa / Saída Lateral", category = "Rota Desvio", note = "Rota mais calma com carrinho se a estação principal restringir acesso.")
                }
                "crowd_parking_bus" -> when (eff) {
                    AppLanguage.EN -> s.copy(name = "Parking & Drop-Off Rotary", category = "Pickup Zone", note = "Meeting point outside traffic-restricted zones for car or taxi pickup.")
                    AppLanguage.ZH_CN -> s.copy(name = "停车场 / 接送环岛附近", category = "接送・停车", note = "自驾或叫车会合地标，设在交通管制区外围更方便汇合。")
                    AppLanguage.ZH_TW -> s.copy(name = "停車場 / 接送圓環附近", category = "接送・停車", note = "開車或搭計程車會合地標，建議設於交通管制區外側。")
                    AppLanguage.KO -> s.copy(name = "주차장・픽업 로터리 부근", category = "픽업·주차", note = "차량·택시 탑승 합류 지점. 교통 통제 구역 바깥쪽에 두면 원활합니다.")
                    AppLanguage.ES -> s.copy(name = "Aparcamiento / Rotonda de recogida", category = "Recogida", note = "Fuera del perímetro cortado al tráfico para subir al coche o taxi.")
                    AppLanguage.FR -> s.copy(name = "Parking / Rond-point dépose", category = "Dépose", note = "Hors zone piétonne régulée pour retrouver voiture ou taxi.")
                    AppLanguage.DE -> s.copy(name = "Parkplatz / Abhol-Rondell", category = "Abholzone", note = "Außerhalb von Sperrzonen gelegen für Abholung per Auto oder Taxi.")
                    else -> s.copy(name = "Estacionamento / Rotatória de Embarque", category = "Embarque", note = "Ponto fora de bloqueios viários para embarcar em carro ou táxi.")
                }
                "crowd_landmark_plaza" -> when (eff) {
                    AppLanguage.EN -> s.copy(name = "Plaza Clock Tower / Tall Monument", category = "Landmark", note = "Easy to spot from far away in dense crowds. Pair with SOS strobe offline.")
                    AppLanguage.ZH_CN -> s.copy(name = "广场钟楼 / 大型雕塑下", category = "地标建筑", note = "人群中远距离也能轻松辨认的高大标志物，无信号时配合闪光SOS会合。")
                    AppLanguage.ZH_TW -> s.copy(name = "廣場鐘樓 / 大型地標下", category = "地標建築", note = "人群中遠處也能一眼認出的高大地標，無訊號時搭配閃光SOS會合。")
                    AppLanguage.KO -> s.copy(name = "광장 시계탑・대형 조형물 아래", category = "랜드마크", note = "인파 속에서도 멀리서 잘 보이는 높은 지형지물.")
                    AppLanguage.ES -> s.copy(name = "Torre del Reloj / Monumento de la Plaza", category = "Monumento", note = "Muy visible a distancia entre multitudes. Combínalo con flash SOS.")
                    AppLanguage.FR -> s.copy(name = "Horloge de la Place / Grand Monument", category = "Repère", note = "Repère visible de loin dans la foule. À combiner avec le flash SOS.")
                    AppLanguage.DE -> s.copy(name = "Uhrturm / Großes Denkmal am Platz", category = "Wahrzeichen", note = "In großen Menschenmengen weithin sichtbar.")
                    else -> s.copy(name = "Torre do Relógio / Monumento da Praça", category = "Marco", note = "Fácil de avistar de longe em multidões; combine com o sinal SOS.")
                }
                else -> s
            }
        }
    }

    fun localizedExtensionModules(language: AppLanguage): List<ExtensionModule> {
        val eff = AppLanguage.resolveEffective(language)
        if (eff == AppLanguage.JA) return TravelCatalogs.extensionModules
        return TravelCatalogs.extensionModules.map { m ->
            when (m.id) {
                "ext_currency" -> m.copy(
                    name = mapCell(eff, "Live FX Converter", "实时汇率换算", "即時匯率換算", "실시간 환율 변환", "Conversor de Divisas", "Convertisseur Devises", "Live-Währungsrechner", "Conversor de Câmbio"),
                    category = mapCell(eff, "Finance", "旅行・财务", "旅行・財務", "여행·예산", "Finanzas", "Finances", "Finanzen", "Finanças"),
                    summary = mapCell(eff, "Real-time exchange rates via Frankfurter API", "通过 Frankfurter API 实时获取多币种汇率", "透過 Frankfurter API 即時取得各國匯率", "Frankfurter API로 주요 통화 환율 실시간 조회", "Tipos de cambio reales vía Frankfurter API", "Taux de change en direct via Frankfurter API", "Live-Wechselkurse über die Frankfurter API", "Taxas de câmbio em tempo real via Frankfurter API")
                )
                "ext_packing_auto" -> m.copy(
                    name = mapCell(eff, "Smart Packing Generator", "智能行李清单一键生成", "智慧行李清單產生器", "스마트 준비물 자동 생성", "Generador de Equipaje", "Générateur de Bagages", "Smarte Packliste", "Gerador de Bagagem"),
                    category = mapCell(eff, "Prep", "准备・整理", "準備・整理", "준비·정리", "Preparación", "Préparation", "Vorbereitung", "Preparo"),
                    summary = mapCell(eff, "Tailored packing items by season, destination & kids", "根据目的地、季节与儿童年龄智能推荐行李", "依目的地、季節與孩童年齡推薦必備清單", "목적지·계절·아이 연령별 맞춤 준비물 추천", "Sugerencias automáticas según destino y clima", "Liste adaptée à la destination, saison et enfants", "Packvorschläge nach Ziel, Saison und Alter", "Sugestões automáticas por destino e clima")
                )
                "ext_weather_cache" -> m.copy(
                    name = mapCell(eff, "Offline Weather Cache", "离线气象缓存", "離線天氣快取", "오프라인 날씨 캐시", "Caché Meteorológica", "Cache Météo Hors-ligne", "Offline-Wettercache", "Cache Climático Offline"),
                    category = mapCell(eff, "Weather", "气象・防灾", "氣象・防災", "날씨·방재", "Clima", "Météo", "Wetter", "Clima"),
                    summary = mapCell(eff, "Persists Open-Meteo forecasts for offline use", "本地保存 Open-Meteo 预报，无信号也能看", "本地留存 Open-Meteo 預報，無訊號仍可檢視", "Open-Meteo 예보를 로컬 저장해 오프라인 확인", "Guarda pronósticos Open-Meteo para modo offline", "Conserve les prévisions Open-Meteo hors-ligne", "Speichert Open-Meteo-Daten für Offline-Zugriff", "Salva previsões do Open-Meteo para uso offline")
                )
                "ext_calendar_sync" -> m.copy(
                    name = mapCell(eff, "Google Calendar Bridge", "日历日程一键同步", "行事曆一鍵同步", "구글 캘린더 연동", "Enlace Google Calendar", "Synchro Google Agenda", "Google Kalender-Sync", "Sincronizar Agenda"),
                    category = mapCell(eff, "Integration", "外部联动", "外部連動", "외부 연동", "Integración", "Intégration", "Integration", "Integração"),
                    summary = mapCell(eff, "Push trip dates directly into Android Calendar", "一键将旅行行程导入系统日历应用", "一鍵將行程匯入系統日曆 App", "여행 일정을 기본 캘린더 앱에 즉시 등록", "Envía fechas del viaje al calendario del teléfono", "Ajoute les dates dans l'agenda Android", "Trägt Reisetermine direkt in den Kalender ein", "Envia datas da viagem ao calendário Android")
                )
                "ext_yodogawa_offline" -> m.copy(
                    name = mapCell(eff, "Crowd Guardian (Offline Radar)", "防走失拥挤雷达", "防走失人潮雷達", "혼잡 방어 오프라인 레이더", "Radar Antipedidos Offline", "Radar Foule Hors-ligne", "Offline-Schutzradar", "Radar Offline Antiperdidos"),
                    category = mapCell(eff, "Safety", "安全・防灾", "安全・防災", "안전·방재", "Seguridad", "Sécurité", "Sicherheit", "Segurança"),
                    summary = mapCell(eff, "Compass, GPS meetup radar & SOS whistle for zero-signal venues", "弱网人潮专用：磁力指南针、合流点与SOS求救哨", "弱網人潮專用：磁羅盤、會合座標與SOS求救哨", "무통신·혼잡 구역용 나침반, 합류 레이더 & SOS 호루라기", "Brújula, GPS de encuentro y silbato SOS sin cobertura", "Boussole, ralliement GPS et sifflet SOS hors-ligne", "Kompass, GPS-Treffpunkt und SOS-Pfeife ohne Netz", "Bússola, encontro GPS e apito SOS sem internet")
                )
                "ext_tts_guide" -> m.copy(
                    name = mapCell(eff, "AI Voice Tour Guide", "AI语音景点导览", "AI語音景點導覽", "AI 음성 투어 가이드", "Audioguía IA por Voz", "Audioguide IA Vocal", "KI-Sprachtourführer", "Audioguia por Voz IA"),
                    category = mapCell(eff, "Audio", "观光・语音", "觀光・語音", "관광·음성", "Audio", "Audio", "Audio", "Áudio"),
                    summary = mapCell(eff, "Reads Wikipedia landmarks aloud via Android TTS", "调用系统语音引擎朗读沿途Wikipedia百科解说", "透過系統語音朗讀 Wikipedia 景點知識", "안드로이드 TTS로 위키백과 명소 해설 낭독", "Lee resúmenes de Wikipedia en voz alta con TTS", "Lit les fiches Wikipédia à voix haute via TTS", "Liest Wikipedia-Sehenswürdigkeiten per TTS vor", "Lê atrações da Wikipédia em voz alta via TTS")
                )
                else -> m.copy(
                    name = mapCell(eff, "Stargazing & Moon Monitor", "星空与月相监测", "星空與月相監測", "별자리 & 달 위상 모니터", "Monitor Lunar y Estrellas", "Moniteur Lune & Étoiles", "Sternenhimmel & Mondphase", "Monitor Lunar e Estrelas"),
                    category = mapCell(eff, "Astronomy", "自然・天文", "自然・天文", "자연·천문", "Astronomía", "Astronomie", "Astronomie", "Astronomia"),
                    summary = mapCell(eff, "Julian-date moon phase + Open-Meteo sunrise/sunset", "儒略日计算精确月龄并结合日出日落时间", "儒略日精算月齡並結合日出日落時間", "율리우스일 기반 월령 계산과 일출/일몰 정보", "Fase lunar juliana y amanecer/atardecer Open-Meteo", "Phase lunaire julienne + lever/coucher du soleil", "Mondphase & Sonnenauf-/untergang über Open-Meteo", "Fase lunar juliana e nascer/pôr do sol")
                )
            }
        }
    }

    private fun mapCell(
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
