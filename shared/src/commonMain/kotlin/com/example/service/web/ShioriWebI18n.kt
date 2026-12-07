package com.example.service.web

import com.example.core.i18n.AppLanguage

data class WebStringsCore(
    val serverStartingTitle: String,
    val serverStartingBody: String,
    val serverPortError: String,
    val serverErrorTitle: String,
    val serverErrorFallback: String,
    val payloadTooLargeError: String,
    val defaultStickersCsv: String,
    val defaultNewPlanMemo: String,
    val errPlanNotFound: String,
    val errNoPlansToShare: String,
    val errNoPlan: String,
    val errCurrencyFetch: String,
    val errPoiSearch: String,
    val errWikiFetch: String,
    val errAiPhotoDefaultPrompt: String,
    val errAiPromptRequired: String,
    val errAiShioriGenFail: String,
    val errAiShioriRefineMissing: String,
    val errAiShioriRefineFail: String,
    val msgPlanCreatedFmt: String,
    val msgPlanDeleted: String,
    val msgChecklistAddedFmt: String,
    val msgGourmetAddedFmt: String,
    val msgUnsupportedImage: String,
    val msgInviteIssuedFmt: String,
    val msgInviteJoinedFmt: String,
    val msgInviteNotFoundFmt: String,
    val msgShioriSavedFmt: String,
    val msgShareImportFail: String,
    val msgShareImportOkFmt: String,
    val msgAllSorted: String,
    val msgSortedFmt: String,
    val defaultWebUser: String,
    val defaultTaxiStatusWeb: String,
    val defaultPassportUnset: String,
    val defaultPassportNone: String,
    val defaultCustomSpotWebNote: String,
    val defaultTaxiVehicle: String,
    val defaultTransportBoth: String,
    val defaultShinkansenTransport: String,
    val defaultUnplanned: String,
    val liveSyncing: String,
    val navAriaMain: String,
    val navAriaBottom: String,
    val navCollapseBtn: String,
    val planSelectAria: String,
    val deleteShort: String,
    val editShort: String,
    val addShort: String,
    val saveShort: String,
    val oledShort: String,
    val toggleThemeShort: String,
    val registeredPlansLabel: String,
    val countItemsFmt: String,
    val plannedCountFmt: String,
    val budgetChipFmt: String,
    val departureLabel: String,
    val destinationLabel: String,
    val daysAdjusting: String,
    val daysUntilFmt: String,
    val todayShort: String,
    val archiveShort: String,
    val createFirstTrip: String,
    val heroScoreTitle: String,
    val healthNoIssues: String,
    val checklistTapHint: String,
    val weatherTapUpdate: String,
    val fxBaseHint: String,
    val fxYenHint: String,
    val poiAll: String,
    val poiRestaurant: String,
    val poiPark: String,
    val poiToilet: String,
    val poiConvenience: String,
    val poiEmptyHint: String,
    val poiAreaHint: String,
    val blueprintsCountFmt: String,
    val oneTapCreate: String,
    val estCostFmt: String,
    val tlConflictWarnFmt: String,
    val tlUnsortedWarn: String,
    val tlConflictPill: String,
    val tlEditNoteHint: String,
    val tlNewActHint: String,
    val tlNewNoteHint: String,
    val tlEmpty: String,
    val carTopPickBadge: String,
    val carNumFmt: String,
    val carAssignFamily: String,
    val carClearSeat: String,
    val carEquipPrefix: String,
    val carStdEquip: String,
    val child1: String,
    val child2: String,
    val heightCurPrefix: String,
    val heightHint: String,
    val heightSoloPrefix: String,
    val heightAdultPrefix: String,
    val heightUnlimited: String,
    val heightWaitFmt: String,
    val heightBestFmt: String,
    val allergenExcludeFmt: String,
    val allergenExcludedLabel: String,
    val wishVisited: String,
    val wishWant: String,
    val wishEmpty: String,
    val wishNameHint: String,
    val wishAreaHint: String,
    val wishNoteHint: String,
    val foodEmpty: String,
    val foodNameHint: String,
    val foodNoteHint: String,
    val foodCostFmt: String,
    val packingOneTap: String,
    val crowdRadarInit: String,
    val crowdSpotNameHint: String,
    val crowdSpotNoteHint: String,
    val hydUnitFmt: String,
    val hydCup: String,
    val hydCan: String,
    val hydBottle: String,
    val onsenTimerLabel: String,
    val onsenTypesCountFmt: String,
    val onsenBathHint: String,
    val onsenAddBathBtn: String,
    val onsenTimesFmt: String,
    val onsenTotalFmt: String,
    val onsenNoMembers: String,
    val passportMotionPill: String,
    val passportNameHint: String,
    val passportAgeHint: String,
    val passportWeightHint: String,
    val passportTempHint: String,
    val passportMedsHint: String,
    val passportAllergyHint: String,
    val memberNameHint: String,
    val memberAddBtn: String
)

data class WebStringsOps(
    val walletBarAria: String,
    val walletPlanActualFmt: String,
    val walletOverFmt: String,
    val walletUpdateBudget: String,
    val walletExpTitleHint: String,
    val walletExpAmtHint: String,
    val walletExpPayerHint: String,
    val walletExpCatHint: String,
    val walletExpBtn: String,
    val walletPaidByFmt: String,
    val walletTaxiHeader: String,
    val walletTaxiCompare: String,
    val walletTaxiChildSeat: String,
    val walletTaxiOriginHint: String,
    val walletTaxiDestHint: String,
    val walletTaxiEmpty: String,
    val walletPhotoCountFmt: String,
    val walletPhotoAdd: String,
    val walletPhotoAlt: String,
    val walletPhotoEmpty: String,
    val walletBingoCountFmt: String,
    val walletBingoDoneFmt: String,
    val walletStampCountFmt: String,
    val walletStampNameHint: String,
    val walletStampByHint: String,
    val walletStampMemoHint: String,
    val walletStampBtn: String,
    val walletStampByFmt: String,
    val walletCapsuleCountFmt: String,
    val walletCapsuleUnlocked: String,
    val walletCapsuleWaitFmt: String,
    val walletCapsuleYearFmt: String,
    val walletCapsuleAuthorFmt: String,
    val walletCapsuleLockedFmt: String,
    val walletCapsuleTitleHint: String,
    val walletCapsuleAuthorHint: String,
    val walletCapsuleMsgHint: String,
    val walletCapsuleBtn: String,
    val collabInUse: String,
    val collabAdmin: String,
    val collabNoAccounts: String,
    val collabUserHint: String,
    val collabRoleHint: String,
    val collabPrefHint: String,
    val collabNoInvites: String,
    val collabInviteMetaFmt: String,
    val collabInviteContactHint: String,
    val collabInviteBtn: String,
    val collabRedeemBtn: String,
    val collabCodeHint: String,
    val collabRoomFmt: String,
    val collabRoomNumHint: String,
    val collabRoomNameHint: String,
    val collabRoomMembersHint: String,
    val collabRoomBtn: String,
    val collabStickyHint: String,
    val collabStickyBtn: String,
    val collabChatHint: String,
    val collabChatBtn: String,
    val collabLight: String,
    val collabDark: String,
    val collabNormalDark: String,
    val collabOled: String,
    val collabGradOn: String,
    val collabGradOff: String,
    val collabSaveSync: String,
    val collabLangLabel: String,
    val collabStickerHint: String,
    val collabShareCurrent: String,
    val collabShareAll: String,
    val collabAllJson: String,
    val collabShareBoxHint: String,
    val collabImportBtn: String,
    val collabKaoBody: String,
    val aiReadyBadge: String,
    val aiOffBadge: String,
    val aiActiveOpt: String,
    val aiKillOpt: String,
    val aiSaveCfg: String,
    val aiPromptHint: String,
    val aiAskBtn: String,
    val aiMemKeyHint: String,
    val aiMemValHint: String,
    val aiMemBtn: String,
    val toolsSubQuiz: String,
    val toolsSubPuzzle: String,
    val toolsSubSugoroku: String,
    val toolsBwHudInit: String,
    val toolsBwStartLog: String,
    val toolsBwUp: String,
    val toolsBwDown: String,
    val toolsBwLeft: String,
    val toolsBwRight: String,
    val toolsBwAtk: String,
    val toolsBwSword: String,
    val toolsBwShield: String,
    val toolsBwHeal: String,
    val toolsWikiHint: String,
    val toolsWikiGet: String,
    val toolsWikiPrompt: String,
    val toolsVrStereo: String,
    val toolsVrHint: String,
    val toolsMapTitle: String,
    val toolsHudStart: String,
    val toolsHudInit: String,
    val toolsSkyRefresh: String,
    val toolsSkyPrompt: String,
    val modalCreateSubmit: String,
    val modalTitleHint: String,
    val modalDestHint: String,
    val modalDaysHint: String,
    val modalEditTitle: String,
    val modalSaveChanges: String,
    val modalDeleteWarn: String,
    val modalDeletePlanBtn: String,
    val modalDeleteConfirm: String,
    val modalSettingsTitle: String,
    val modalSettingsSave: String,
    val modalHubSearchHint: String,
    val modalShioriSavedTabFmt: String,
    val modalShioriAiIntro: String,
    val modalShioriAiGenBtn: String,
    val modalShioriAiPromptHint: String,
    val modalShioriAiRefineHint: String,
    val modalShioriSavedLoading: String,
    val modalShioriSandbox: String,
    val modalShioriCodeBtn: String,
    val modalShioriSaveBtn: String,
    val modalShioriApplyCodeBtn: String,
    val modalCmdTitle: String,
    val modalCmdHint: String
)

data class WebStrings(
    val core: WebStringsCore,
    val ops: WebStringsOps
) {
    val serverStartingTitle: String get() = core.serverStartingTitle
    val serverStartingBody: String get() = core.serverStartingBody
    val serverPortError: String get() = core.serverPortError
    val serverErrorTitle: String get() = core.serverErrorTitle
    val serverErrorFallback: String get() = core.serverErrorFallback
    val payloadTooLargeError: String get() = core.payloadTooLargeError
    val defaultStickersCsv: String get() = core.defaultStickersCsv
    val defaultNewPlanMemo: String get() = core.defaultNewPlanMemo
    val errPlanNotFound: String get() = core.errPlanNotFound
    val errNoPlansToShare: String get() = core.errNoPlansToShare
    val errNoPlan: String get() = core.errNoPlan
    val errCurrencyFetch: String get() = core.errCurrencyFetch
    val errPoiSearch: String get() = core.errPoiSearch
    val errWikiFetch: String get() = core.errWikiFetch
    val errAiPhotoDefaultPrompt: String get() = core.errAiPhotoDefaultPrompt
    val errAiPromptRequired: String get() = core.errAiPromptRequired
    val errAiShioriGenFail: String get() = core.errAiShioriGenFail
    val errAiShioriRefineMissing: String get() = core.errAiShioriRefineMissing
    val errAiShioriRefineFail: String get() = core.errAiShioriRefineFail
    val msgPlanCreatedFmt: String get() = core.msgPlanCreatedFmt
    val msgPlanDeleted: String get() = core.msgPlanDeleted
    val msgChecklistAddedFmt: String get() = core.msgChecklistAddedFmt
    val msgGourmetAddedFmt: String get() = core.msgGourmetAddedFmt
    val msgUnsupportedImage: String get() = core.msgUnsupportedImage
    val msgInviteIssuedFmt: String get() = core.msgInviteIssuedFmt
    val msgInviteJoinedFmt: String get() = core.msgInviteJoinedFmt
    val msgInviteNotFoundFmt: String get() = core.msgInviteNotFoundFmt
    val msgShioriSavedFmt: String get() = core.msgShioriSavedFmt
    val msgShareImportFail: String get() = core.msgShareImportFail
    val msgShareImportOkFmt: String get() = core.msgShareImportOkFmt
    val msgAllSorted: String get() = core.msgAllSorted
    val msgSortedFmt: String get() = core.msgSortedFmt
    val defaultWebUser: String get() = core.defaultWebUser
    val defaultTaxiStatusWeb: String get() = core.defaultTaxiStatusWeb
    val defaultPassportUnset: String get() = core.defaultPassportUnset
    val defaultPassportNone: String get() = core.defaultPassportNone
    val defaultCustomSpotWebNote: String get() = core.defaultCustomSpotWebNote
    val defaultTaxiVehicle: String get() = core.defaultTaxiVehicle
    val defaultTransportBoth: String get() = core.defaultTransportBoth
    val defaultShinkansenTransport: String get() = core.defaultShinkansenTransport
    val defaultUnplanned: String get() = core.defaultUnplanned
    val liveSyncing: String get() = core.liveSyncing
    val navAriaMain: String get() = core.navAriaMain
    val navAriaBottom: String get() = core.navAriaBottom
    val navCollapseBtn: String get() = core.navCollapseBtn
    val planSelectAria: String get() = core.planSelectAria
    val deleteShort: String get() = core.deleteShort
    val editShort: String get() = core.editShort
    val addShort: String get() = core.addShort
    val saveShort: String get() = core.saveShort
    val oledShort: String get() = core.oledShort
    val toggleThemeShort: String get() = core.toggleThemeShort
    val registeredPlansLabel: String get() = core.registeredPlansLabel
    val countItemsFmt: String get() = core.countItemsFmt
    val plannedCountFmt: String get() = core.plannedCountFmt
    val budgetChipFmt: String get() = core.budgetChipFmt
    val departureLabel: String get() = core.departureLabel
    val destinationLabel: String get() = core.destinationLabel
    val daysAdjusting: String get() = core.daysAdjusting
    val daysUntilFmt: String get() = core.daysUntilFmt
    val todayShort: String get() = core.todayShort
    val archiveShort: String get() = core.archiveShort
    val createFirstTrip: String get() = core.createFirstTrip
    val heroScoreTitle: String get() = core.heroScoreTitle
    val healthNoIssues: String get() = core.healthNoIssues
    val checklistTapHint: String get() = core.checklistTapHint
    val weatherTapUpdate: String get() = core.weatherTapUpdate
    val fxBaseHint: String get() = core.fxBaseHint
    val fxYenHint: String get() = core.fxYenHint
    val poiAll: String get() = core.poiAll
    val poiRestaurant: String get() = core.poiRestaurant
    val poiPark: String get() = core.poiPark
    val poiToilet: String get() = core.poiToilet
    val poiConvenience: String get() = core.poiConvenience
    val poiEmptyHint: String get() = core.poiEmptyHint
    val poiAreaHint: String get() = core.poiAreaHint
    val blueprintsCountFmt: String get() = core.blueprintsCountFmt
    val oneTapCreate: String get() = core.oneTapCreate
    val estCostFmt: String get() = core.estCostFmt
    val tlConflictWarnFmt: String get() = core.tlConflictWarnFmt
    val tlUnsortedWarn: String get() = core.tlUnsortedWarn
    val tlConflictPill: String get() = core.tlConflictPill
    val tlEditNoteHint: String get() = core.tlEditNoteHint
    val tlNewActHint: String get() = core.tlNewActHint
    val tlNewNoteHint: String get() = core.tlNewNoteHint
    val tlEmpty: String get() = core.tlEmpty
    val carTopPickBadge: String get() = core.carTopPickBadge
    val carNumFmt: String get() = core.carNumFmt
    val carAssignFamily: String get() = core.carAssignFamily
    val carClearSeat: String get() = core.carClearSeat
    val carEquipPrefix: String get() = core.carEquipPrefix
    val carStdEquip: String get() = core.carStdEquip
    val child1: String get() = core.child1
    val child2: String get() = core.child2
    val heightCurPrefix: String get() = core.heightCurPrefix
    val heightHint: String get() = core.heightHint
    val heightSoloPrefix: String get() = core.heightSoloPrefix
    val heightAdultPrefix: String get() = core.heightAdultPrefix
    val heightUnlimited: String get() = core.heightUnlimited
    val heightWaitFmt: String get() = core.heightWaitFmt
    val heightBestFmt: String get() = core.heightBestFmt
    val allergenExcludeFmt: String get() = core.allergenExcludeFmt
    val allergenExcludedLabel: String get() = core.allergenExcludedLabel
    val wishVisited: String get() = core.wishVisited
    val wishWant: String get() = core.wishWant
    val wishEmpty: String get() = core.wishEmpty
    val wishNameHint: String get() = core.wishNameHint
    val wishAreaHint: String get() = core.wishAreaHint
    val wishNoteHint: String get() = core.wishNoteHint
    val foodEmpty: String get() = core.foodEmpty
    val foodNameHint: String get() = core.foodNameHint
    val foodNoteHint: String get() = core.foodNoteHint
    val foodCostFmt: String get() = core.foodCostFmt
    val packingOneTap: String get() = core.packingOneTap
    val crowdRadarInit: String get() = core.crowdRadarInit
    val crowdSpotNameHint: String get() = core.crowdSpotNameHint
    val crowdSpotNoteHint: String get() = core.crowdSpotNoteHint
    val hydUnitFmt: String get() = core.hydUnitFmt
    val hydCup: String get() = core.hydCup
    val hydCan: String get() = core.hydCan
    val hydBottle: String get() = core.hydBottle
    val onsenTimerLabel: String get() = core.onsenTimerLabel
    val onsenTypesCountFmt: String get() = core.onsenTypesCountFmt
    val onsenBathHint: String get() = core.onsenBathHint
    val onsenAddBathBtn: String get() = core.onsenAddBathBtn
    val onsenTimesFmt: String get() = core.onsenTimesFmt
    val onsenTotalFmt: String get() = core.onsenTotalFmt
    val onsenNoMembers: String get() = core.onsenNoMembers
    val passportMotionPill: String get() = core.passportMotionPill
    val passportNameHint: String get() = core.passportNameHint
    val passportAgeHint: String get() = core.passportAgeHint
    val passportWeightHint: String get() = core.passportWeightHint
    val passportTempHint: String get() = core.passportTempHint
    val passportMedsHint: String get() = core.passportMedsHint
    val passportAllergyHint: String get() = core.passportAllergyHint
    val memberNameHint: String get() = core.memberNameHint
    val memberAddBtn: String get() = core.memberAddBtn

    val walletBarAria: String get() = ops.walletBarAria
    val walletPlanActualFmt: String get() = ops.walletPlanActualFmt
    val walletOverFmt: String get() = ops.walletOverFmt
    val walletUpdateBudget: String get() = ops.walletUpdateBudget
    val walletExpTitleHint: String get() = ops.walletExpTitleHint
    val walletExpAmtHint: String get() = ops.walletExpAmtHint
    val walletExpPayerHint: String get() = ops.walletExpPayerHint
    val walletExpCatHint: String get() = ops.walletExpCatHint
    val walletExpBtn: String get() = ops.walletExpBtn
    val walletPaidByFmt: String get() = ops.walletPaidByFmt
    val walletTaxiHeader: String get() = ops.walletTaxiHeader
    val walletTaxiCompare: String get() = ops.walletTaxiCompare
    val walletTaxiChildSeat: String get() = ops.walletTaxiChildSeat
    val walletTaxiOriginHint: String get() = ops.walletTaxiOriginHint
    val walletTaxiDestHint: String get() = ops.walletTaxiDestHint
    val walletTaxiEmpty: String get() = ops.walletTaxiEmpty
    val walletPhotoCountFmt: String get() = ops.walletPhotoCountFmt
    val walletPhotoAdd: String get() = ops.walletPhotoAdd
    val walletPhotoAlt: String get() = ops.walletPhotoAlt
    val walletPhotoEmpty: String get() = ops.walletPhotoEmpty
    val walletBingoCountFmt: String get() = ops.walletBingoCountFmt
    val walletBingoDoneFmt: String get() = ops.walletBingoDoneFmt
    val walletStampCountFmt: String get() = ops.walletStampCountFmt
    val walletStampNameHint: String get() = ops.walletStampNameHint
    val walletStampByHint: String get() = ops.walletStampByHint
    val walletStampMemoHint: String get() = ops.walletStampMemoHint
    val walletStampBtn: String get() = ops.walletStampBtn
    val walletStampByFmt: String get() = ops.walletStampByFmt
    val walletCapsuleCountFmt: String get() = ops.walletCapsuleCountFmt
    val walletCapsuleUnlocked: String get() = ops.walletCapsuleUnlocked
    val walletCapsuleWaitFmt: String get() = ops.walletCapsuleWaitFmt
    val walletCapsuleYearFmt: String get() = ops.walletCapsuleYearFmt
    val walletCapsuleAuthorFmt: String get() = ops.walletCapsuleAuthorFmt
    val walletCapsuleLockedFmt: String get() = ops.walletCapsuleLockedFmt
    val walletCapsuleTitleHint: String get() = ops.walletCapsuleTitleHint
    val walletCapsuleAuthorHint: String get() = ops.walletCapsuleAuthorHint
    val walletCapsuleMsgHint: String get() = ops.walletCapsuleMsgHint
    val walletCapsuleBtn: String get() = ops.walletCapsuleBtn
    val collabInUse: String get() = ops.collabInUse
    val collabAdmin: String get() = ops.collabAdmin
    val collabNoAccounts: String get() = ops.collabNoAccounts
    val collabUserHint: String get() = ops.collabUserHint
    val collabRoleHint: String get() = ops.collabRoleHint
    val collabPrefHint: String get() = ops.collabPrefHint
    val collabNoInvites: String get() = ops.collabNoInvites
    val collabInviteMetaFmt: String get() = ops.collabInviteMetaFmt
    val collabInviteContactHint: String get() = ops.collabInviteContactHint
    val collabInviteBtn: String get() = ops.collabInviteBtn
    val collabRedeemBtn: String get() = ops.collabRedeemBtn
    val collabCodeHint: String get() = ops.collabCodeHint
    val collabRoomFmt: String get() = ops.collabRoomFmt
    val collabRoomNumHint: String get() = ops.collabRoomNumHint
    val collabRoomNameHint: String get() = ops.collabRoomNameHint
    val collabRoomMembersHint: String get() = ops.collabRoomMembersHint
    val collabRoomBtn: String get() = ops.collabRoomBtn
    val collabStickyHint: String get() = ops.collabStickyHint
    val collabStickyBtn: String get() = ops.collabStickyBtn
    val collabChatHint: String get() = ops.collabChatHint
    val collabChatBtn: String get() = ops.collabChatBtn
    val collabLight: String get() = ops.collabLight
    val collabDark: String get() = ops.collabDark
    val collabNormalDark: String get() = ops.collabNormalDark
    val collabOled: String get() = ops.collabOled
    val collabGradOn: String get() = ops.collabGradOn
    val collabGradOff: String get() = ops.collabGradOff
    val collabSaveSync: String get() = ops.collabSaveSync
    val collabLangLabel: String get() = ops.collabLangLabel
    val collabStickerHint: String get() = ops.collabStickerHint
    val collabShareCurrent: String get() = ops.collabShareCurrent
    val collabShareAll: String get() = ops.collabShareAll
    val collabAllJson: String get() = ops.collabAllJson
    val collabShareBoxHint: String get() = ops.collabShareBoxHint
    val collabImportBtn: String get() = ops.collabImportBtn
    val collabKaoBody: String get() = ops.collabKaoBody
    val aiReadyBadge: String get() = ops.aiReadyBadge
    val aiOffBadge: String get() = ops.aiOffBadge
    val aiActiveOpt: String get() = ops.aiActiveOpt
    val aiKillOpt: String get() = ops.aiKillOpt
    val aiSaveCfg: String get() = ops.aiSaveCfg
    val aiPromptHint: String get() = ops.aiPromptHint
    val aiAskBtn: String get() = ops.aiAskBtn
    val aiMemKeyHint: String get() = ops.aiMemKeyHint
    val aiMemValHint: String get() = ops.aiMemValHint
    val aiMemBtn: String get() = ops.aiMemBtn
    val toolsSubQuiz: String get() = ops.toolsSubQuiz
    val toolsSubPuzzle: String get() = ops.toolsSubPuzzle
    val toolsSubSugoroku: String get() = ops.toolsSubSugoroku
    val toolsBwHudInit: String get() = ops.toolsBwHudInit
    val toolsBwStartLog: String get() = ops.toolsBwStartLog
    val toolsBwUp: String get() = ops.toolsBwUp
    val toolsBwDown: String get() = ops.toolsBwDown
    val toolsBwLeft: String get() = ops.toolsBwLeft
    val toolsBwRight: String get() = ops.toolsBwRight
    val toolsBwAtk: String get() = ops.toolsBwAtk
    val toolsBwSword: String get() = ops.toolsBwSword
    val toolsBwShield: String get() = ops.toolsBwShield
    val toolsBwHeal: String get() = ops.toolsBwHeal
    val toolsWikiHint: String get() = ops.toolsWikiHint
    val toolsWikiGet: String get() = ops.toolsWikiGet
    val toolsWikiPrompt: String get() = ops.toolsWikiPrompt
    val toolsVrStereo: String get() = ops.toolsVrStereo
    val toolsVrHint: String get() = ops.toolsVrHint
    val toolsMapTitle: String get() = ops.toolsMapTitle
    val toolsHudStart: String get() = ops.toolsHudStart
    val toolsHudInit: String get() = ops.toolsHudInit
    val toolsSkyRefresh: String get() = ops.toolsSkyRefresh
    val toolsSkyPrompt: String get() = ops.toolsSkyPrompt
    val modalCreateSubmit: String get() = ops.modalCreateSubmit
    val modalTitleHint: String get() = ops.modalTitleHint
    val modalDestHint: String get() = ops.modalDestHint
    val modalDaysHint: String get() = ops.modalDaysHint
    val modalEditTitle: String get() = ops.modalEditTitle
    val modalSaveChanges: String get() = ops.modalSaveChanges
    val modalDeleteWarn: String get() = ops.modalDeleteWarn
    val modalDeletePlanBtn: String get() = ops.modalDeletePlanBtn
    val modalDeleteConfirm: String get() = ops.modalDeleteConfirm
    val modalSettingsTitle: String get() = ops.modalSettingsTitle
    val modalSettingsSave: String get() = ops.modalSettingsSave
    val modalHubSearchHint: String get() = ops.modalHubSearchHint
    val modalShioriSavedTabFmt: String get() = ops.modalShioriSavedTabFmt
    val modalShioriAiIntro: String get() = ops.modalShioriAiIntro
    val modalShioriAiGenBtn: String get() = ops.modalShioriAiGenBtn
    val modalShioriAiPromptHint: String get() = ops.modalShioriAiPromptHint
    val modalShioriAiRefineHint: String get() = ops.modalShioriAiRefineHint
    val modalShioriSavedLoading: String get() = ops.modalShioriSavedLoading
    val modalShioriSandbox: String get() = ops.modalShioriSandbox
    val modalShioriCodeBtn: String get() = ops.modalShioriCodeBtn
    val modalShioriSaveBtn: String get() = ops.modalShioriSaveBtn
    val modalShioriApplyCodeBtn: String get() = ops.modalShioriApplyCodeBtn
    val modalCmdTitle: String get() = ops.modalCmdTitle
    val modalCmdHint: String get() = ops.modalCmdHint
}

object ShioriWebI18n {

    fun forLanguage(language: AppLanguage): WebStrings = when (AppLanguage.resolveEffective(language)) {
        AppLanguage.JA -> ShioriWebI18nJaEn.ja
        AppLanguage.EN -> ShioriWebI18nJaEn.en
        AppLanguage.ZH_CN -> ShioriWebI18nCjk.zhCn
        AppLanguage.ZH_TW -> ShioriWebI18nCjk.zhTw
        AppLanguage.KO -> ShioriWebI18nKoEs.ko
        AppLanguage.ES -> ShioriWebI18nKoEs.es
        AppLanguage.FR -> ShioriWebI18nFrDe.fr
        AppLanguage.DE -> ShioriWebI18nFrDe.de
        AppLanguage.PT -> ShioriWebI18nPt.pt
        AppLanguage.SYSTEM -> ShioriWebI18nJaEn.en
    }
}
