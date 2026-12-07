package com.example.service.web

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings

object ShioriWebJsI18n {

    internal data class QuizJsItem(val q: String, val opts: List<String>, val ans: Int)

    internal data class CmdDef(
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
                else -> if (ch.code < 0x20) {
                    append("\\u")
                    append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    fun buildJsI18nJson(language: AppLanguage, strings: AppStrings, web: WebStrings): String {
        val eff = AppLanguage.resolveEffective(language)
        val langTag = eff.bcp47Tag.ifBlank { "en" }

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
        root.put("geoOkFmt", strings.extra.locFixCompleteFmt.replace("%.4f", "{v}"))
        root.put("aiProposalHeaderFmt", "${strings.aiTitle} ({n})")
        root.put("shioriDefaultTitle", strings.printShioriPdf)
        root.put("shioriDefaultPromptLabel", strings.printShioriPdf)
        root.put("shioriTplStatsFmt", "${strings.modals.shioriTabTemplate} ({n})")
        root.put("shioriAiStatsFmt", "${strings.aiCodedShiori}: {l}L / SVG {s}")
        root.put("shioriRefineStatsFmt", "${strings.modals.shioriRefineBtn}: {l}L / SVG {s}")
        root.put("shioriCodeEditedFmt", "${strings.modals.shioriApplyCodeBtn} ({n})")
        root.put("shioriLoadedBadgePrefix", "${strings.aiShioriOpenBtn}: ")
        root.put("shioriLoadedToastFmt", "${strings.aiShioriOpenBtn}: {t}")

        ShioriWebJsI18nPacks.localizedExtraFor(eff).forEach { (k, v) -> root[k] = v }

        return buildString {
            append('{')
            root.entries.forEachIndexed { idx, (k, v) ->
                if (idx > 0) append(',')
                append(jsonQuote(k)).append(':').append(jsonQuote(v))
            }
            append(",\"quizData\":[")
            ShioriWebJsI18nPacks.quizQuestions(eff).forEachIndexed { qi, q ->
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
            ShioriWebJsI18nPacks.commandsFor(eff, strings, web).forEachIndexed { ci, c ->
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
}
