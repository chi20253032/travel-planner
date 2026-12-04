package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.i18n.bcp47Locale

object ShioriWebJsI18n {

    private data class QuizJsItem(val q: String, val opts: List<String>, val ans: Int)

    private data class CmdDef(
        val id: String,
        val title: String,
        val sub: String,
        val cat: String,
        val kw: String
    )

    private fun jsonQuote(value: String): String = buildString(value.length + 2) {
        append('"')
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003C")
                else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
        append('"')
    }

    fun buildJsI18nJson(language: AppLanguage, strings: AppStrings, web: WebStrings): String {
        val eff = AppLanguage.resolveEffective(language)
        val langTag = strings.bcp47Locale().toLanguageTag()

        val root = linkedMapOf<String, String>()
        root.put("langTag", langTag)
        root.put("copiedPrefix", "${strings.copy}: ")
        root.put("codePrefix", "ID: ")
        root.put("darkOn", web.collabDark)
        root.put("darkOff", web.collabLight)
        root.put("oledOn", web.collabOled)
        root.put("oledOff", web.collabNormalDark)
        root.put("themeChanged", strings.services.toastShioriUpdated)
        root.put("networkErr", strings.services.networkOffline)
        root.put("planSwitched", strings.settingsTitle)
        root.put("blueprintCreated", strings.itinerary.applyBlueprintBtn)
        root.put("appliedToast", strings.save)
        root.put("savedToast", strings.extra.webSavedToast)
        root.put("weatherLoading", strings.home.weatherSyncing)
        root.put("weatherEmpty", strings.extra.webNoItems)
        root.put("weatherPrecipFmt", strings.home.weatherPrecipFmt)
        root.put("weatherHome", strings.home.weatherHomePrefix)
        root.put("weatherDest", strings.home.weatherDestPrefix)
        root.put("fxLoading", strings.food.currencyTitle)
        root.put("fxErr", web.errCurrencyFetch)
        root.put("fxDateLabel", strings.food.currencyTitle)
        root.put("poiLoading", strings.toolsGames.mapOsmTitle)
        root.put("poiEmpty", strings.extra.homeWeatherOfflineCacheHint)
        root.put("poiAddBtn", web.addShort)
        root.put("poiAddedToast", strings.extra.webSavedToast)
        root.put("defaultSeatMember", web.child1)
        root.put("carLabelPrefix", web.carNumFmt.replace("%d", ""))
        root.put("carSeatSuffix", "")
        root.put("carEquipPrefix", web.carEquipPrefix)
        root.put("rowSuffix", "")
        root.put("emptySeat", web.carClearSeat)
        root.put("seatsSaved", strings.extra.webSavedToast)
        root.put("rideSoloOk", strings.extra.itRideSoloOkFmt.replace("%d", ""))
        root.put("rideAdultOk", strings.extra.itRideCompanionOkFmt.replace("%d", ""))
        root.put("rideNoFmt", strings.extra.itRideTooShortFmt)
        root.put("geoUnsupported", strings.extra.locProviderMissing)
        root.put("geoOkPrefix", strings.extra.locFixCompleteFmt.replace("%.4f", ""))
        root.put("geoFallback", strings.extra.locUnacquired)
        root.put("sosStartBtn", strings.care.whistleBtn)
        root.put("sosStopBtn", strings.care.emergencySirenStop)
        root.put("sosAudioErr", strings.extra.calNoAppError)
        root.put("onsenDoneToast", strings.extra.careBathDoneToast)
        root.put("taxiLoading", web.walletTaxiCompare)
        root.put("taxiSiteBtn", strings.extra.modalWikiOpenBrowserBtn)
        root.put("taxiSaveBtn", web.walletExpBtn)
        root.put("taxiSavedToast", strings.extra.webSavedToast)
        root.put("photoMissing", strings.extra.aiNoApiBannerBody)
        root.put("photoAdded", strings.extra.webSavedToast)
        root.put("genFail", strings.extra.webErrorToast)
        root.put("importEmpty", web.collabShareBoxHint)
        root.put("importedToast", strings.extra.webSavedToast)
        root.put("aiPromptMissing", web.errAiPromptRequired)
        root.put("aiYou", strings.aiUserLabel)
        root.put("aiGuide", strings.aiAssistantLabel)
        root.put("aiSystem", strings.extra.aiLiveStatus)
        root.put("aiPhotoAlt", strings.aiPhotoAttachedBadge)
        root.put("aiThinking", strings.aiThinkingLabel)
        root.put("aiErr", web.errAiShioriGenFail)
        root.put("aiNetErr", strings.extra.webErrorToast)
        root.put("aiApplyBtn", strings.aiApplyAllBtn)
        root.put("aiAppliedToast", strings.extra.webSavedToast)
        root.put("shioriPreviewErr", web.errAiShioriGenFail)
        root.put("shioriGenBusy", strings.aiThinkingLabel)
        root.put("shioriGenDone", strings.services.shioriGeneratedOk)
        root.put("shioriRefineMissing", web.errAiShioriRefineMissing)
        root.put("shioriNoPreview", web.modalShioriSavedLoading)
        root.put("shioriRefineBusy", strings.aiThinkingLabel)
        root.put("shioriRefineDone", strings.services.shioriRefinedOk)
        root.put("shioriCodeApplied", strings.extra.webSavedToast)
        root.put("shioriPrintEmpty", strings.extra.webNoItems)
        root.put("shioriPrintErr", strings.extra.webErrorToast)
        root.put("shioriDlDone", strings.extra.webSavedToast)
        root.put("shioriSavedEmpty", strings.extra.webNoItems)
        root.put("shioriBadgeAi", strings.aiCodedShiori)
        root.put("shioriBadgeTpl", strings.printShioriPdf)
        root.put("shioriOpenBtn", strings.aiShioriOpenBtn)
        root.put("shioriDeleteBtn", web.deleteShort)
        root.put("shioriLoadedToast", strings.extra.webSavedToast)
        root.put("shioriSaveFirst", strings.extra.webNoItems)
        root.put("shioriSavedToast", strings.extra.webSavedToast)
        root.put("shioriDeletedToast", strings.services.toastShioriDeleted)
        root.put("wikiLoading", strings.toolsGames.wikiLoading)
        root.put("wikiMissing", strings.extra.wikiNotFound)
        root.put("wikiOpenBtn", strings.extra.modalWikiOpenBrowserBtn)
        root.put("wikiFetchFirst", strings.extra.wikiNotFound)
        root.put("wikiNoSpeech", strings.extra.calNoAppError)
        root.put("hudNoGps", strings.extra.locProviderMissing)
        root.put("skyLoading", strings.toolsGames.astroTitle)
        root.put("cmdNoHits", strings.extra.webNoItems)
        root.put("carNumFmt", web.carNumFmt.replace("%d", "{n}"))
        root.put("defaultOrigin", web.walletTaxiOriginHint)
        root.put("defaultDest", web.walletTaxiDestHint)
        root.put("taxiFarePrefix", "~¥")
        root.put("taxiEtaFmt", strings.extra.modalTaxiQuoteEtaFmt.replace("%d", "{m}"))
        root.put("fxDatePrefix", "${strings.food.currencyTitle}: ")
        root.put("weatherHighLabel", "H")
        root.put("weatherLowLabel", "L")
        root.put("weatherPrecipLabel", strings.home.weatherPrecipFmt.replace("%d", "{p}"))
        root.put("geoOkFmt", "${strings.extra.locFixCompleteFmt.replace("%.4f", "{v}")}")
        root.put("aiProposalHeaderFmt", "${strings.aiTitle} ({n})")
        root.put("shioriDefaultTitle", strings.printShioriPdf)
        root.put("shioriDefaultPromptLabel", strings.printShioriPdf)
        root.put("shioriTplStatsFmt", "${strings.modals.shioriTabTemplate} ({n})")
        root.put("shioriAiStatsFmt", "${strings.aiCodedShiori}: {l}L / SVG {s}")
        root.put("shioriRefineStatsFmt", "${strings.modals.shioriRefineBtn}: {l}L / SVG {s}")
        root.put("shioriCodeEditedFmt", "${strings.modals.shioriApplyCodeBtn} ({n})")
        root.put("shioriLoadedBadgePrefix", "${strings.aiShioriOpenBtn}: ")
        root.put("shioriLoadedToastFmt", "${strings.aiShioriOpenBtn}: {t}")

        val localizedExtra = when (eff) {
            AppLanguage.JA -> mapOf(
                "tabPrefix" to "タブ: ",
                "tabCatData" to "登録データ",
                "appUpdatedToast" to "アプリ本体の最新変更を反映しました",
                "remoteUpdatedToast" to "他の端末からの更新を反映しました",
                "carSeatKeySuffix" to "号車-",
                "rowLabelSuffix" to "列",
                "emptySeatLabel" to "空席",
                "rideSoloBadge" to "単独OK",
                "rideAdultBadge" to "保護者同伴OK",
                "rideNoBadgeFmt" to "まだ乗れません ({h}cm〜)",
                "latLabel" to "緯度",
                "lonLabel" to "経度",
                "moonAgeLabel" to "月齢",
                "dayUnit" to "日",
                "illumLabel" to "輝面率",
                "skyScoreLabel" to "星空指数",
                "sunriseLabel" to "日の出",
                "sunsetLabel" to "日の入",
                "batteryLabel" to "端末電池",
                "bwHudFmt" to "HP:{php} | 鉄:{iron} | エメラルド:{em} | 防壁:{sh}",
                "bwBedBroken" to "敵の赤いベッドを破壊しました！",
                "bwHitFmt" to "敵に {atk} ダメージ！(残りHP {ehp})",
                "bwVictory" to "VICTORY! 敵のベッド破壊＆制圧完了！",
                "bwDefeat" to "敗北… 自陣ベッド破壊後に倒されました",
                "bwMoveCloser" to "もう少し敵か赤ベッドに近づいて攻撃しよう！",
                "bwSwordOk" to "石の剣を装備しました！(攻撃力30)",
                "bwShieldOk" to "黒曜石で自陣ベッドを防衛強化しました！",
                "bwHealOk" to "金リンゴでHPを回復しました！",
                "bwNoRes" to "資源が不足しています",
                "quizLabel" to "問題",
                "quizScoreLabel" to "スコア",
                "quizPtsUnit" to "点",
                "quizCorrect" to "正解！ +100点",
                "quizWrongFmt" to "残念！正解は「{ans}」",
                "puzMovesFmt" to "手数: {n}",
                "puzSolved" to " ・クリア！",
                "sgInit" to "サイコロを振って観光地ゴールを目指そう！",
                "sgHudFmt" to "旅コイン: {c} | ゴールまで残り: {r}マス",
                "sgRollFmt" to "出目: {r}",
                "sgGoal" to "ゴール到達！ご褒美ボーナス +500コイン！",
                "sgStepFmt" to "{r}マス進み、旅コイン +{b} を獲得！",
                "weatherHighLabel" to "最高",
                "weatherLowLabel" to "最低"
            )
            AppLanguage.EN -> mapOf(
                "tabPrefix" to "Tab: ",
                "tabCatData" to "Trip Data",
                "appUpdatedToast" to "Updated from the Android app",
                "remoteUpdatedToast" to "Synced changes from another device",
                "carSeatKeySuffix" to "-",
                "rowLabelSuffix" to " Row",
                "emptySeatLabel" to "Open",
                "rideSoloBadge" to "Solo OK",
                "rideAdultBadge" to "With Adult OK",
                "rideNoBadgeFmt" to "Min {h}cm",
                "latLabel" to "Lat",
                "lonLabel" to "Lon",
                "moonAgeLabel" to "Moon Age",
                "dayUnit" to "d",
                "illumLabel" to "Lit",
                "skyScoreLabel" to "Sky Score",
                "sunriseLabel" to "Sunrise",
                "sunsetLabel" to "Sunset",
                "batteryLabel" to "Battery",
                "bwHudFmt" to "HP:{php} | Iron:{iron} | Emerald:{em} | Wall:{sh}",
                "bwBedBroken" to "Destroyed the enemy Red Bed!",
                "bwHitFmt" to "Dealt {atk} DMG! (Enemy HP {ehp})",
                "bwVictory" to "VICTORY! Enemy bed destroyed & eliminated!",
                "bwDefeat" to "DEFEAT... Knocked out after losing your bed",
                "bwMoveCloser" to "Move closer to the enemy or Red Bed to attack!",
                "bwSwordOk" to "Equipped Stone Sword! (ATK 30)",
                "bwShieldOk" to "Fortified Blue Bed with Obsidian!",
                "bwHealOk" to "Golden Apple restored HP!",
                "bwNoRes" to "Not enough resources",
                "quizLabel" to "Q",
                "quizScoreLabel" to "Score",
                "quizPtsUnit" to "pt",
                "quizCorrect" to "Correct! +100pt",
                "quizWrongFmt" to "Answer: \"{ans}\"",
                "puzMovesFmt" to "Moves: {n}",
                "puzSolved" to " — Solved!",
                "sgInit" to "Roll the dice to reach the family travel goal!",
                "sgHudFmt" to "Coins: {c} | Goal: {r} steps left",
                "sgRollFmt" to "Rolled: {r}",
                "sgGoal" to "Goal reached! +500 bonus coins!",
                "sgStepFmt" to "Moved {r} steps and earned +{b} coins!"
            )
            AppLanguage.ZH_CN -> mapOf(
                "tabPrefix" to "标签页: ",
                "tabCatData" to "行程数据",
                "appUpdatedToast" to "已同步 App 最新修改",
                "remoteUpdatedToast" to "已同步其他设备的更新",
                "carSeatKeySuffix" to "号车-",
                "rowLabelSuffix" to "排",
                "emptySeatLabel" to "空位",
                "rideSoloBadge" to "可独乘",
                "rideAdultBadge" to "家长陪同",
                "rideNoBadgeFmt" to "需满 {h}cm",
                "latLabel" to "纬度",
                "lonLabel" to "经度",
                "moonAgeLabel" to "月龄",
                "dayUnit" to "天",
                "illumLabel" to "亮面",
                "skyScoreLabel" to "观星指数",
                "sunriseLabel" to "日出",
                "sunsetLabel" to "日落",
                "batteryLabel" to "电量",
                "bwHudFmt" to "生命:{php} | 铁:{iron} | 绿宝石:{em} | 护墙:{sh}",
                "bwBedBroken" to "已摧毁敌方红床！",
                "bwHitFmt" to "造成 {atk} 伤害！(敌方生命 {ehp})",
                "bwVictory" to "胜利！敌床已破并击败对手！",
                "bwDefeat" to "失败… 我方床铺已被破坏",
                "bwMoveCloser" to "请再靠近敌方或红床一点再攻击！",
                "bwSwordOk" to "已装备石剑！(攻击力30)",
                "bwShieldOk" to "已用黑曜石加固我方床铺！",
                "bwHealOk" to "使用金苹果恢复生命！",
                "bwNoRes" to "资源不足",
                "quizLabel" to "第",
                "quizScoreLabel" to "得分",
                "quizPtsUnit" to "分",
                "quizCorrect" to "答对了！+100分",
                "quizWrongFmt" to "遗憾！正确答案是「{ans}」",
                "puzMovesFmt" to "步数: {n}",
                "puzSolved" to " · 通关！",
                "sgInit" to "掷骰子向旅游终点出发吧！",
                "sgHudFmt" to "旅行币: {c} | 距终点: {r} 格",
                "sgRollFmt" to "点数: {r}",
                "sgGoal" to "抵达终点！奖励 +500 旅行币！",
                "sgStepFmt" to "前进 {r} 格，获得 +{b} 旅行币！",
                "weatherHighLabel" to "最高",
                "weatherLowLabel" to "最低"
            )
            AppLanguage.ZH_TW -> mapOf(
                "tabPrefix" to "分頁: ",
                "tabCatData" to "行程資料",
                "appUpdatedToast" to "已套用 App 最新變更",
                "remoteUpdatedToast" to "已同步其他裝置的更新",
                "carSeatKeySuffix" to "號車-",
                "rowLabelSuffix" to "排",
                "emptySeatLabel" to "空位",
                "rideSoloBadge" to "可獨乘",
                "rideAdultBadge" to "家長陪同",
                "rideNoBadgeFmt" to "需達 {h}cm",
                "latLabel" to "緯度",
                "lonLabel" to "經度",
                "moonAgeLabel" to "月齡",
                "dayUnit" to "天",
                "illumLabel" to "亮面率",
                "skyScoreLabel" to "觀星指數",
                "sunriseLabel" to "日出",
                "sunsetLabel" to "日落",
                "batteryLabel" to "電量",
                "bwHudFmt" to "HP:{php} | 鐵:{iron} | 綠寶石:{em} | 護牆:{sh}",
                "bwBedBroken" to "成功破壞敵方紅床！",
                "bwHitFmt" to "造成 {atk} 點傷害！(敵方HP {ehp})",
                "bwVictory" to "勝利！敵床已毀並擊敗對手！",
                "bwDefeat" to "戰敗… 我方床鋪已被破壞",
                "bwMoveCloser" to "請靠近敵方或紅床再攻擊！",
                "bwSwordOk" to "已裝備石劍！(攻擊力30)",
                "bwShieldOk" to "已用黑曜石加固床鋪！",
                "bwHealOk" to "金蘋果已恢復體力！",
                "bwNoRes" to "資源不足",
                "quizLabel" to "問題",
                "quizScoreLabel" to "分數",
                "quizPtsUnit" to "分",
                "quizCorrect" to "答對了！+100分",
                "quizWrongFmt" to "可惜！正確答案是「{ans}」",
                "puzMovesFmt" to "步數: {n}",
                "puzSolved" to " · 過關！",
                "sgInit" to "擲骰子朝旅遊終點邁進吧！",
                "sgHudFmt" to "旅幣: {c} | 距終點: {r} 格",
                "sgRollFmt" to "骰子: {r}",
                "sgGoal" to "抵達終點！獎勵 +500 旅幣！",
                "sgStepFmt" to "前進 {r} 格，獲得 +{b} 旅幣！",
                "weatherHighLabel" to "最高",
                "weatherLowLabel" to "最低"
            )
            AppLanguage.KO -> mapOf(
                "tabPrefix" to "탭: ",
                "tabCatData" to "등록 데이터",
                "appUpdatedToast" to "앱의 최신 변경사항을 반영했습니다",
                "remoteUpdatedToast" to "다른 기기의 업데이트를 반영했습니다",
                "carSeatKeySuffix" to "호차-",
                "rowLabelSuffix" to "열",
                "emptySeatLabel" to "빈자리",
                "rideSoloBadge" to "단독 가능",
                "rideAdultBadge" to "보호자 동반",
                "rideNoBadgeFmt" to "{h}cm부터 가능",
                "latLabel" to "위도",
                "lonLabel" to "경도",
                "moonAgeLabel" to "월령",
                "dayUnit" to "일",
                "illumLabel" to "밝기",
                "skyScoreLabel" to "별지수",
                "sunriseLabel" to "일출",
                "sunsetLabel" to "일몰",
                "batteryLabel" to "배터리",
                "bwHudFmt" to "HP:{php} | 철:{iron} | 에메랄드:{em} | 방벽:{sh}",
                "bwBedBroken" to "적의 빨간 침대를 파괴했습니다!",
                "bwHitFmt" to "적에게 {atk} 피해! (남은 HP {ehp})",
                "bwVictory" to "승리! 적 침대 파괴 및 제압 완료!",
                "bwDefeat" to "패배… 침대 파괴 후 쓰러졌습니다",
                "bwMoveCloser" to "적이나 빨간 침대에 더 가까이 다가가세요!",
                "bwSwordOk" to "돌검을 장착했습니다! (공격력 30)",
                "bwShieldOk" to "흑요석으로 침대 방어를 강화했습니다!",
                "bwHealOk" to "황금사과로 체력을 회복했습니다!",
                "bwNoRes" to "자원이 부족합니다",
                "quizLabel" to "문제",
                "quizScoreLabel" to "점수",
                "quizPtsUnit" to "점",
                "quizCorrect" to "정답! +100점",
                "quizWrongFmt" to "아쉽네요! 정답은 「{ans}」",
                "puzMovesFmt" to "이동: {n}",
                "puzSolved" to " · 클리어!",
                "sgInit" to "주사위를 굴려 여행 골인 지점으로 출발!",
                "sgHudFmt" to "여행 코인: {c} | 남은 칸: {r}",
                "sgRollFmt" to "주사위: {r}",
                "sgGoal" to "골인! 보너스 +500 코인!",
                "sgStepFmt" to "{r}칸 이동해 +{b} 코인을 얻었습니다!",
                "weatherHighLabel" to "최고",
                "weatherLowLabel" to "최저"
            )
            AppLanguage.ES -> mapOf(
                "tabPrefix" to "Pestaña: ",
                "tabCatData" to "Datos del viaje",
                "appUpdatedToast" to "Actualizado desde la app Android",
                "remoteUpdatedToast" to "Sincronizado desde otro dispositivo",
                "carSeatKeySuffix" to "-",
                "rowLabelSuffix" to " F",
                "emptySeatLabel" to "Libre",
                "rideSoloBadge" to "Solo OK",
                "rideAdultBadge" to "Con adulto",
                "rideNoBadgeFmt" to "Mín {h}cm",
                "latLabel" to "Lat",
                "lonLabel" to "Lon",
                "moonAgeLabel" to "Edad lunar",
                "dayUnit" to "d",
                "illumLabel" to "Ilum.",
                "skyScoreLabel" to "Cielo",
                "sunriseLabel" to "Alba",
                "sunsetLabel" to "Ocaso",
                "batteryLabel" to "Batería",
                "bwHudFmt" to "HP:{php} | Hierro:{iron} | Esmeralda:{em} | Muro:{sh}",
                "bwBedBroken" to "¡Has destruido la cama roja!",
                "bwHitFmt" to "¡{atk} de daño! (HP {ehp})",
                "bwVictory" to "¡VICTORIA! ¡Cama destruida y rival vencido!",
                "bwDefeat" to "DERROTA... Te vencieron sin tu cama",
                "bwMoveCloser" to "¡Acércate al enemigo o a la cama roja!",
                "bwSwordOk" to "¡Espada de piedra equipada! (ATQ 30)",
                "bwShieldOk" to "¡Cama reforzada con obsidiana!",
                "bwHealOk" to "¡Manzana dorada usada!",
                "bwNoRes" to "Faltan recursos",
                "quizLabel" to "P",
                "quizScoreLabel" to "Puntos",
                "quizPtsUnit" to "pt",
                "quizCorrect" to "¡Correcto! +100pt",
                "quizWrongFmt" to "Correcta: «{ans}»",
                "puzMovesFmt" to "Mov.: {n}",
                "puzSolved" to " — ¡Resuelto!",
                "sgInit" to "¡Tira el dado para llegar a la meta!",
                "sgHudFmt" to "Monedas: {c} | Faltan: {r}",
                "sgRollFmt" to "Dado: {r}",
                "sgGoal" to "¡Meta alcanzada! +500 monedas!",
                "sgStepFmt" to "¡Avanzas {r} casillas y ganas +{b}!"
            )
            AppLanguage.FR -> mapOf(
                "tabPrefix" to "Onglet : ",
                "tabCatData" to "Données",
                "appUpdatedToast" to "Mis à jour depuis l'app Android",
                "remoteUpdatedToast" to "Synchronisé depuis un autre appareil",
                "carSeatKeySuffix" to "-",
                "rowLabelSuffix" to " R",
                "emptySeatLabel" to "Libre",
                "rideSoloBadge" to "Seul OK",
                "rideAdultBadge" to "Accomp. OK",
                "rideNoBadgeFmt" to "Min {h}cm",
                "latLabel" to "Lat",
                "lonLabel" to "Lon",
                "moonAgeLabel" to "Lune",
                "dayUnit" to "j",
                "illumLabel" to "Écl.",
                "skyScoreLabel" to "Ciel",
                "sunriseLabel" to "Lever",
                "sunsetLabel" to "Coucher",
                "batteryLabel" to "Batterie",
                "bwHudFmt" to "PV:{php} | Fer:{iron} | Émer.:{em} | Mur:{sh}",
                "bwBedBroken" to "Lit rouge détruit !",
                "bwHitFmt" to "{atk} dégâts ! (PV {ehp})",
                "bwVictory" to "VICTOIRE ! Lit ennemi détruit !",
                "bwDefeat" to "DÉFAITE... Vous avez été vaincu sans lit",
                "bwMoveCloser" to "Approchez-vous de l'ennemi ou du lit rouge !",
                "bwSwordOk" to "Épée en pierre équipée ! (ATQ 30)",
                "bwShieldOk" to "Lit renforcé avec de l'obsidienne !",
                "bwHealOk" to "Pomme dorée consommée !",
                "bwNoRes" to "Ressources insuffisantes",
                "quizLabel" to "Q",
                "quizScoreLabel" to "Score",
                "quizPtsUnit" to "pt",
                "quizCorrect" to "Bravo ! +100pt",
                "quizWrongFmt" to "Réponse : « {ans} »",
                "puzMovesFmt" to "Coups : {n}",
                "puzSolved" to " — Gagné !",
                "sgInit" to "Lancez le dé vers la destination !",
                "sgHudFmt" to "Pièces : {c} | Reste : {r} cases",
                "sgRollFmt" to "Dé : {r}",
                "sgGoal" to "Arrivée ! Bonus +500 pièces !",
                "sgStepFmt" to "+{r} cases, +{b} pièces !"
            )
            AppLanguage.DE -> mapOf(
                "tabPrefix" to "Tab: ",
                "tabCatData" to "Reisedaten",
                "appUpdatedToast" to "Von Android-App aktualisiert",
                "remoteUpdatedToast" to "Von anderem Gerät synchronisiert",
                "carSeatKeySuffix" to "-",
                "rowLabelSuffix" to " R",
                "emptySeatLabel" to "Frei",
                "rideSoloBadge" to "Allein OK",
                "rideAdultBadge" to "Mit Erw.",
                "rideNoBadgeFmt" to "Ab {h}cm",
                "latLabel" to "Lat",
                "lonLabel" to "Lon",
                "moonAgeLabel" to "Mondalter",
                "dayUnit" to "T",
                "illumLabel" to "Licht",
                "skyScoreLabel" to "Himmel",
                "sunriseLabel" to "Aufg.",
                "sunsetLabel" to "Unterg.",
                "batteryLabel" to "Akku",
                "bwHudFmt" to "LP:{php} | Eisen:{iron} | Smaragd:{em} | Wand:{sh}",
                "bwBedBroken" to "Rotes Bett zerstört!",
                "bwHitFmt" to "{atk} Schaden! (LP {ehp})",
                "bwVictory" to "SIEG! Gegnerisches Bett zerstört!",
                "bwDefeat" to "NIEDERLAGE... Ohne Bett besiegt",
                "bwMoveCloser" to "Geh näher ans rote Bett oder den Gegner!",
                "bwSwordOk" to "Steinschwert ausgerüstet! (ANG 30)",
                "bwShieldOk" to "Bett mit Obsidian gesichert!",
                "bwHealOk" to "Goldener Apfel geheilt!",
                "bwNoRes" to "Nicht genug Ressourcen",
                "quizLabel" to "F",
                "quizScoreLabel" to "Punkte",
                "quizPtsUnit" to "Pkt",
                "quizCorrect" to "Richtig! +100 Pkt",
                "quizWrongFmt" to "Richtig: „{ans}“",
                "puzMovesFmt" to "Züge: {n}",
                "puzSolved" to " — Gelöst!",
                "sgInit" to "Würfle zum Familien-Reiseziel!",
                "sgHudFmt" to "Münzen: {c} | Noch {r} Felder",
                "sgRollFmt" to "Wurf: {r}",
                "sgGoal" to "Ziel erreicht! +500 Bonusmünzen!",
                "sgStepFmt" to "{r} Felder weiter, +{b} Münzen!"
            )
            AppLanguage.PT -> mapOf(
                "tabPrefix" to "Aba: ",
                "tabCatData" to "Dados",
                "appUpdatedToast" to "Atualizado pelo app Android",
                "remoteUpdatedToast" to "Sincronizado de outro aparelho",
                "carSeatKeySuffix" to "-",
                "rowLabelSuffix" to " F",
                "emptySeatLabel" to "Livre",
                "rideSoloBadge" to "Sozinho OK",
                "rideAdultBadge" to "Com adulto",
                "rideNoBadgeFmt" to "Mín {h}cm",
                "latLabel" to "Lat",
                "lonLabel" to "Lon",
                "moonAgeLabel" to "Lua",
                "dayUnit" to "d",
                "illumLabel" to "Luz",
                "skyScoreLabel" to "Céu",
                "sunriseLabel" to "Nascer",
                "sunsetLabel" to "Pôr",
                "batteryLabel" to "Bateria",
                "bwHudFmt" to "HP:{php} | Ferro:{iron} | Esm.:{em} | Muro:{sh}",
                "bwBedBroken" to "Cama vermelha destruída!",
                "bwHitFmt" to "{atk} de dano! (HP {ehp})",
                "bwVictory" to "VITÓRIA! Cama destruída!",
                "bwDefeat" to "DERROTA... Derrotado sem sua cama",
                "bwMoveCloser" to "Chegue mais perto do rival ou cama vermelha!",
                "bwSwordOk" to "Espada de pedra equipada! (ATQ 30)",
                "bwShieldOk" to "Cama protegida com obsidiana!",
                "bwHealOk" to "Maçã dourada usada!",
                "bwNoRes" to "Recursos insuficientes",
                "quizLabel" to "P",
                "quizScoreLabel" to "Pontos",
                "quizPtsUnit" to "pt",
                "quizCorrect" to "Certo! +100pt",
                "quizWrongFmt" to "Resposta: \"{ans}\"",
                "puzMovesFmt" to "Jogadas: {n}",
                "puzSolved" to " — Resolvido!",
                "sgInit" to "Role o dado para chegar ao destino!",
                "sgHudFmt" to "Moedas: {c} | Faltam: {r}",
                "sgRollFmt" to "Dado: {r}",
                "sgGoal" to "Chegou! +500 moedas de bônus!",
                "sgStepFmt" to "Avançou {r} casas e ganhou +{b} moedas!"
            )
            AppLanguage.SYSTEM -> emptyMap()
        }
        localizedExtra.forEach { (k, v) -> root[k] = v }

        return buildString {
            append('{')
            root.entries.forEachIndexed { idx, (k, v) ->
                if (idx > 0) append(',')
                append(jsonQuote(k)).append(':').append(jsonQuote(v))
            }
            append(",\"quizData\":[")
            quizQuestions(eff).forEachIndexed { qi, q ->
                if (qi > 0) append(',')
                append("{\"q\":").append(jsonQuote(q.q))
                append(",\"opts\":[")
                q.opts.forEachIndexed { oi, opt ->
                    if (oi > 0) append(',')
                    append(jsonQuote(opt))
                }
                append("],\"ans\":").append(q.ans).append('}')
            }
            append("],\"cmds\":[")
            commandsFor(eff, strings, web).forEachIndexed { ci, c ->
                if (ci > 0) append(',')
                append("{\"id\":").append(jsonQuote(c.id))
                append(",\"title\":").append(jsonQuote(c.title))
                append(",\"sub\":").append(jsonQuote(c.sub))
                append(",\"cat\":").append(jsonQuote(c.cat))
                append(",\"kw\":").append(jsonQuote(c.kw)).append('}')
            }
            append("]}")
        }
    }

    private fun quizQuestions(eff: AppLanguage): List<QuizJsItem> = when (eff) {
        AppLanguage.JA -> listOf(
            QuizJsItem("日本の都道府県の中で、温泉源泉数がもっとも多いのは？", listOf("大分県", "静岡県", "群馬県"), 0),
            QuizJsItem("新幹線で多目的室（授乳・体調不良時優先）が多く配置されている号車は？", listOf("1号車", "11号車", "16号車"), 1),
            QuizJsItem("花火大会や大規模イベントで電波が繋がらない時に使える方角確認手段は？", listOf("端末の磁気コンパス＋オフラインGPS", "クラウド自動同期", "SMS連打"), 0),
            QuizJsItem("子どもの急な発熱や受診判断を夜間に相談できる日本の短縮ダイヤルは？", listOf("#7119", "#8000", "#9110"), 1)
        )
        AppLanguage.EN -> listOf(
            QuizJsItem("Which Japanese prefecture has the highest number of hot spring sources?", listOf("Oita", "Shizuoka", "Gunma"), 0),
            QuizJsItem("Which Shinkansen car usually houses the nursing/priority multipurpose room?", listOf("Car 1", "Car 11", "Car 16"), 1),
            QuizJsItem("Which navigation method still works reliably when festival crowds overload mobile networks?", listOf("Device compass + offline GPS", "Cloud auto-sync", "Repeated SMS"), 0),
            QuizJsItem("What is Japan's nighttime pediatric telephone consultation number for sudden child fever?", listOf("#7119", "#8000", "#9110"), 1)
        )
        AppLanguage.ZH_CN -> listOf(
            QuizJsItem("日本哪一个县拥有的温泉源泉数量最多？", listOf("大分县", "静冈县", "群马县"), 0),
            QuizJsItem("新干线中多功能室（哺乳或身体不适优先）通常设在几号车厢？", listOf("1号车", "11号车", "16号车"), 1),
            QuizJsItem("人潮拥挤导致手机断网时，仍可用来确认方向的手段是？", listOf("手机磁力指南针 + 离线GPS", "云端自动同步", "连发短信"), 0),
            QuizJsItem("日本夜间可咨询孩子突发发烧或就医判断的短号热线是？", listOf("#7119", "#8000", "#9110"), 1)
        )
        AppLanguage.ZH_TW -> listOf(
            QuizJsItem("日本哪一個縣擁有最多溫泉源泉數？", listOf("大分縣", "靜岡縣", "群馬縣"), 0),
            QuizJsItem("新幹線多功能室（哺乳・身體不適優先）通常設在哪節車廂？", listOf("1號車", "11號車", "16號車"), 1),
            QuizJsItem("活動人潮過多導致無網路訊號時，仍能辨識方向的工具是？", listOf("裝置磁力羅盤 + 離線 GPS", "雲端自動同步", "狂傳簡訊"), 0),
            QuizJsItem("日本夜間兒童突發發燒可撥打哪支小兒醫療諮詢專線？", listOf("#7119", "#8000", "#9110"), 1)
        )
        AppLanguage.KO -> listOf(
            QuizJsItem("일본의 현 중 온천 원천 수가 가장 많은 곳은?", listOf("오이타현", "시즈오카현", "군마현"), 0),
            QuizJsItem("신칸센에서 수유·응급용 다목적실이 주로 배치되는 호차는?", listOf("1호차", "11호차", "16호차"), 1),
            QuizJsItem("인파가 몰려 통신이 끊겼을 때 방향을 확인하는 수단은?", listOf("자기 나침반 + 오프라인 GPS", "클라우드 자동 동기화", "문자 연속 발송"), 0),
            QuizJsItem("일본에서 야간 어린이 급발열 상담을 받을 수 있는 단축 번호는?", listOf("#7119", "#8000", "#9110"), 1)
        )
        AppLanguage.ES -> listOf(
            QuizJsItem("¿Qué prefectura japonesa tiene más manantiales termales?", listOf("Oita", "Shizuoka", "Gunma"), 0),
            QuizJsItem("¿Qué vagón del Shinkansen suele incluir la sala multiusos para lactancia?", listOf("Vagón 1", "Vagón 11", "Vagón 16"), 1),
            QuizJsItem("¿Qué ayuda a orientarse cuando la red móvil falla en grandes eventos?", listOf("Brújula magnética + GPS sin conexión", "Sincronización en la nube", "Enviar SMS"), 0),
            QuizJsItem("¿Cuál es la línea nocturna de consulta pediátrica en Japón?", listOf("#7119", "#8000", "#9110"), 1)
        )
        AppLanguage.FR -> listOf(
            QuizJsItem("Quelle préfecture japonaise compte le plus de sources thermales ?", listOf("Oita", "Shizuoka", "Gunma"), 0),
            QuizJsItem("Dans quelle voiture du Shinkansen se trouve la salle polyvalente (allaitement) ?", listOf("Voiture 1", "Voiture 11", "Voiture 16"), 1),
            QuizJsItem("Comment s'orienter quand le réseau mobile sature dans la foule ?", listOf("Boussole + GPS hors-ligne", "Synchro cloud", "Envoi de SMS"), 0),
            QuizJsItem("Quel numéro abrégé japonais joindre la nuit pour la fièvre d'un enfant ?", listOf("#7119", "#8000", "#9110"), 1)
        )
        AppLanguage.DE -> listOf(
            QuizJsItem("Welche japanische Präfektur hat die meisten heißen Quellen?", listOf("Oita", "Shizuoka", "Gunma"), 0),
            QuizJsItem("In welchem Shinkansen-Wagen liegt meist der Mehrzweck-/Stillraum?", listOf("Wagen 1", "Wagen 11", "Wagen 16"), 1),
            QuizJsItem("Womit findet man sich bei Netzüberlastung sicher zurecht?", listOf("Kompass + Offline-GPS", "Cloud-Sync", "SMS-Versand"), 0),
            QuizJsItem("Wie lautet Japans Kinder-Notfallberatung am Abend?", listOf("#7119", "#8000", "#9110"), 1)
        )
        else -> listOf(
            QuizJsItem("Qual prefeitura do Japão possui mais nascentes termais?", listOf("Oita", "Shizuoka", "Gunma"), 0),
            QuizJsItem("Em qual vagão do Shinkansen costuma ficar a sala multiuso de amamentação?", listOf("Vagão 1", "Vagão 11", "Vagão 16"), 1),
            QuizJsItem("O que continua funcionando para orientação mesmo sem sinal de celular?", listOf("Bússola magnética + GPS offline", "Sincronização na nuvem", "SMS"), 0),
            QuizJsItem("Qual é o número noturno de orientação pediátrica no Japão?", listOf("#7119", "#8000", "#9110"), 1)
        )
    }

    private fun commandsFor(eff: AppLanguage, s: AppStrings, web: WebStrings): List<CmdDef> {
        val catAct = s.extra.searchTypeAction
        val catNav = when (eff) {
            AppLanguage.JA -> "画面移動"
            AppLanguage.EN -> "Navigate"
            AppLanguage.ZH_CN -> "页面切换"
            AppLanguage.ZH_TW -> "畫面切換"
            AppLanguage.KO -> "화면 이동"
            AppLanguage.ES -> "Navegar"
            AppLanguage.FR -> "Navigation"
            AppLanguage.DE -> "Navigation"
            else -> "Navegar"
        }
        val jaOnly = eff == AppLanguage.JA
        fun kw(base: String, jaExtra: String): String = if (jaOnly) "$base $jaExtra" else base
        return listOf(
            CmdDef("cmd_print", s.extra.searchCmdShioriPrint, s.extra.homeShioriPrintBtn, catAct, kw("print pdf shiori booklet", "印刷 しおり")),
            CmdDef("cmd_ai_shiori", s.extra.searchCmdShioriAi, s.extra.homeShioriAiCodeBtn, catAct, kw("ai html css svg shiori code", "コード")),
            CmdDef("cmd_sort_tl", s.extra.itSortChronoBtn, s.extra.itSortNowBtn, catAct, kw("sort timeline chrono", "時刻 整列 並び替え")),
            CmdDef("cmd_rainy", s.extra.itRainyRerouteBtn, s.itinerary.rainyRerouteBtn, catAct, kw("rain rainy indoor route", "雨 屋内")),
            CmdDef("cmd_crowd", s.extra.searchCmdCrowd, s.care.crowdGuardianBtn, catNav, kw("crowd radar sos whistle", "混雑 レーダー")),
            CmdDef("cmd_wallet", s.wallet.subTabBudget, s.wallet.settlementRouteLabel, catNav, kw("budget wallet split expense", "予算 精算")),
            CmdDef("cmd_ai_nav", s.aiTitle, s.aiSubtitle, catNav, kw("ai concierge gemini chat memory", "旅ナビ")),
            CmdDef("cmd_new_plan", s.extra.searchCmdNewPlan, s.extra.modalNewPlanDesc, catAct, kw("new plan create", "新規 作成")),
            CmdDef("cmd_theme", web.modalSettingsTitle, s.settingsSubtitle, catAct, kw("theme dark oled language", "テーマ 言語")),
            CmdDef("cmd_dedup", s.collab.deduplicateBtn, s.collab.syncHubSub, catAct, kw("dedup clean duplicates", "重複 整理"))
        )
    }
}
