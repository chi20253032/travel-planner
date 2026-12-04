package com.example.core.i18n

import androidx.compose.runtime.Immutable

@Immutable
data class UiKitStrings(
    val diagTitle: String,
    val diagAllClear: String,
    val diagAlertCountFmt: String,
    val diagNextPrefix: String,
    val diagTimelineLabel: String,
    val diagPackingLabel: String,
    val diagMembersLabel: String,
    val diagSavedShioriLabel: String,
    val diagActionTimeline: String,
    val diagActionCare: String,
    val diagActionFood: String,
    val diagActionWallet: String,
    val shizukuStatusConnected: String,
    val shizukuStatusPermRequired: String,
    val shizukuStatusNotRunning: String,
    val shizukuStatusNotInstalled: String,
    val shizukuStatusUnsupported: String,
    val shizukuSummaryConnectedFmt: String,
    val shizukuSummaryPermRequiredFmt: String,
    val shizukuSummaryNotRunningFmt: String,
    val shizukuSummaryNotInstalled: String,
    val shizukuSummaryUnsupported: String,
    val shizukuReadyChip: String,
    val shizukuPermPrefix: String,
    val shizukuDozeExempt: String,
    val shizukuDozeRestricted: String,
    val shizukuBucketPrefix: String,
    val shizukuDexPrefix: String,
    val shizukuInstallerPrefix: String,
    val shizukuDiagNoteTitle: String,
    val shizukuExecutingBusy: String,
    val shizukuCheckingReleases: String,
    val shizukuDownloadingFmt: String,
    val shizukuVerifyingFmt: String,
    val shizukuInstallingFmt: String,
    val shizukuUpToDateFmt: String,
    val shizukuSha256Verified: String,
    val shizukuInstallNowBtn: String,
    val shizukuErrorPrefix: String,
    val shizukuDiagCopiedToast: String,
    val kaoShareUnavailableToast: String,
    val kaoOpenApkBadge: String,
    val weatherClear: String,
    val weatherPartlyCloudy: String,
    val weatherCloudy: String,
    val weatherFog: String,
    val weatherDrizzle: String,
    val weatherRain: String,
    val weatherSnow: String,
    val weatherShowers: String,
    val weatherSnowShowers: String,
    val weatherThunderstorm: String
)

@Immutable
data class HomeStrings(
    val createPlanDesc: String,
    val editPlanDesc: String,
    val liveProgressOn: String,
    val liveProgressStart: String,
    val liveProgressTitle: String,
    val liveProgressActiveSub: String,
    val liveProgressIdleSub: String,
    val statusPlanned: String,
    val statusConsidering: String,
    val statusBooked: String,
    val deletePlanBtn: String,
    val openFeatureCatalogBtn: String,
    val deletePlanDialogTitle: String,
    val deletePlanDialogBodyFmt: String,
    val deleteConfirmBtn: String,
    val quickActionsTitle: String,
    val quickActionsSubtitle: String,
    val tilePrintShioriTitle: String,
    val tilePrintShioriSub: String,
    val tileAiShioriTitle: String,
    val tileAiShioriSub: String,
    val tileMapTitle: String,
    val tileMapSub: String,
    val tileCrowdTitle: String,
    val tileCrowdSub: String,
    val tileHudTitle: String,
    val tileHudSub: String,
    val tileTaxiTitle: String,
    val tileTaxiSub: String,
    val tileWikiTitle: String,
    val tileWikiSub: String,
    val tileAstroTitle: String,
    val tileAstroSub: String,
    val tileVrTitle: String,
    val tileVrSub: String,
    val tileGamesTitle: String,
    val tileGamesSub: String,
    val tileSearchTitle: String,
    val tileSearchSub: String,
    val tileBtTitle: String,
    val tileBtSub: String,
    val weatherTitle: String,
    val weatherUpdatedFmt: String,
    val weatherSyncing: String,
    val weatherRefreshBtn: String,
    val weatherHomePrefix: String,
    val weatherDestPrefix: String,
    val weatherPrecipFmt: String,
    val wishTitle: String,
    val wishSubtitle: String,
    val wishNameHint: String,
    val wishNoteHint: String,
    val catSightseeing: String,
    val catGourmet: String,
    val catOnsen: String,
    val catExperience: String,
    val addWishBtn: String,
    val emptyWishTitle: String,
    val emptyWishSub: String,
    val wishToggleDesc: String,
    val deleteDesc: String
)

@Immutable
data class ItineraryStrings(
    val subTabTimeline: String,
    val subTabPacking: String,
    val subTabTrain: String,
    val subTabSpots: String,
    val addScheduleTitle: String,
    val undoBtn: String,
    val redoBtn: String,
    val dayLabelFmt: String,
    val dayInputHint: String,
    val timeInputHint: String,
    val activityInputHint: String,
    val noteInputHint: String,
    val rainyRerouteBtn: String,
    val addBtn: String,
    val sortChronoBtn: String,
    val deduplicateBtn: String,
    val openInteractiveMapBtn: String,
    val openDriverHudBtn: String,
    val emptyTimelineTitle: String,
    val emptyTimelineSub: String,
    val editScheduleDialogTitle: String,
    val scheduleDayLabel: String,
    val scheduleTimeLabel: String,
    val scheduleTitleLabel: String,
    val scheduleNoteLabel: String,
    val scheduleEditDesc: String,
    val scheduleDeleteDesc: String,
    val toastEnterScheduleTitle: String,
    val packingTitle: String,
    val packingCompletedFmt: String,
    val packingPresetLabel: String,
    val presetBasic: String,
    val presetInfant: String,
    val presetOnsen: String,
    val presetSummer: String,
    val packingFilterAll: String,
    val packingFilterUnchecked: String,
    val packingFilterChecked: String,
    val packingNameHint: String,
    val packingQtyHint: String,
    val toastEnterItemName: String,
    val emptyPackingTitle: String,
    val emptyPackingSub: String,
    val packingToggleDesc: String,
    val packingQtyUnitFmt: String,
    val shinkansenTitle: String,
    val shinkansenSubtitleFmt: String,
    val seatInputHint: String,
    val seatSavedChipFmt: String,
    val seatWindow: String,
    val seatAisle: String,
    val seatClear: String,
    val saveSeatsBtn: String,
    val toastSeatSavedFmt: String,
    val toastSeatClearedFmt: String,
    val blueprintsTitle: String,
    val applyBlueprintBtn: String,
    val spotRadarTitle: String,
    val spotRadarSub: String,
    val osmNearbyBtn: String,
    val regionAll: String,
    val regionKanto: String,
    val regionKansai: String,
    val regionHokkaido: String,
    val liveOsmTitleFmt: String,
    val addToScheduleBtn: String,
    val addToWishBtn: String
)

@Immutable
data class CareStrings(
    val subTabMembers: String,
    val subTabSafety: String,
    val subTabOnsen: String,
    val addMemberTitle: String,
    val memberNameHint: String,
    val roleDad: String,
    val roleMom: String,
    val roleChild: String,
    val roleGrandparent: String,
    val roleFriend: String,
    val allergyNotesHint: String,
    val addMemberBtn: String,
    val toastEnterMemberName: String,
    val allergyPassportTitle: String,
    val allergyPassportSub: String,
    val passportBloodLabel: String,
    val passportBloodHint: String,
    val passportAllergyHint: String,
    val passportClinicHint: String,
    val passportSaveBtn: String,
    val toastSavedPassportFmt: String,
    val deleteMemberDesc: String,
    val allergyDisplayFmt: String,
    val noneLabel: String,
    val medicalLineFmt: String,
    val sosTitle: String,
    val sosSub: String,
    val hydrationCardTitle: String,
    val hydrationCardSub: String,
    val hydrationProgressFmt: String,
    val drink150Btn: String,
    val drink300Btn: String,
    val careTimerIntervalFmt: String,
    val careTimerOff: String,
    val timerMinFmt: String,
    val timerOffChip: String,
    val emergencySosBtn: String,
    val emergencyHospitalBtn: String,
    val emergencySirenStop: String,
    val emergencySirenStart: String,
    val flashOff: String,
    val flashOn: String,
    val whistleBtn: String,
    val crowdGuardianBtn: String,
    val sirenActiveBadge: String,
    val triageTitle: String,
    val triageSubtitle: String,
    val onsenTitle: String,
    val onsenSubtitle: String,
    val bathIndoorKey: String,
    val bathOutdoorKey: String,
    val bathTypeManageTitle: String,
    val bathTypeHint: String,
    val toastBathRecordedFmt: String,
    val deleteBathDesc: String
)

@Immutable
data class FoodStrings(
    val subTabMeals: String,
    val subTabGourmet: String,
    val subTabShopping: String,
    val mealPlanTitle: String,
    val mealBreakfast: String,
    val mealLunch: String,
    val mealDinner: String,
    val mealSnack: String,
    val mealDayHint: String,
    val mealVenueHint: String,
    val mealMenuHint: String,
    val mealAllergyHint: String,
    val addMealBtn: String,
    val toastEnterVenue: String,
    val emptyMealsTitle: String,
    val emptyMealsSub: String,
    val mealHeaderFmt: String,
    val mealAllergyPrefixFmt: String,
    val deleteMealDesc: String,
    val localGourmetTitle: String,
    val localGourmetSub: String,
    val gourmetAreaFmt: String,
    val gourmetKidsSafe: String,
    val addToMealBtn: String,
    val currencyTitle: String,
    val jpyAmountHint: String,
    val souvenirBudgetTitle: String,
    val souvenirHint: String,
    val shoppingNoteFmt: String
)

@Immutable
data class WalletStrings(
    val subTabBudget: String,
    val subTabPhotos: String,
    val subTabStamps: String,
    val subTabCapsule: String,
    val toastPhotosAddedFmt: String,
    val budgetSummaryTitle: String,
    val budgetOverFmt: String,
    val budgetRemainingFmt: String,
    val plannedBudgetLabel: String,
    val actualSpentLabel: String,
    val overBudgetBadge: String,
    val budgetBalanceLabel: String,
    val transportLabel: String,
    val lodgingLabel: String,
    val foodLabel: String,
    val souvenirLabel: String,
    val updateBudgetBtn: String,
    val splitBillTitle: String,
    val splitBillSub: String,
    val expenseTitleHint: String,
    val expenseAmountHint: String,
    val paidByLabel: String,
    val expCatFood: String,
    val expCatTransport: String,
    val expCatLodging: String,
    val expCatSightseeing: String,
    val expCatSouvenir: String,
    val recordExpenseBtn: String,
    val toastEnterExpense: String,
    val settlementRouteLabel: String,
    val emptyExpenseTitle: String,
    val emptyExpenseSub: String,
    val paidByFmt: String,
    val deleteExpenseDesc: String,
    val photoAlbumTitle: String,
    val photoAlbumSub: String,
    val pickPhotosBtn: String,
    val emptyPhotosTitle: String,
    val emptyPhotosSub: String,
    val tripPhotoDesc: String,
    val deletePhotoDesc: String,
    val bingoTitle: String,
    val bingoSubtitleFmt: String,
    val stampBookTitle: String,
    val stampSpotHint: String,
    val stampActionBtn: String,
    val toastEnterStampSpot: String,
    val stampedByFmt: String,
    val deleteStampDesc: String,
    val capsuleTitle: String,
    val capsuleSub: String,
    val capsuleTitleHint: String,
    val capsuleYearHint: String,
    val capsuleMessageHint: String,
    val capsuleSealBtn: String,
    val toastEnterCapsule: String,
    val capsuleOpenYearFmt: String
)

@Immutable
data class CollabStrings(
    val subTabFamily: String,
    val subTabShare: String,
    val subTabLab: String,
    val conflictGuardTitle: String,
    val conflictGuardSubFmt: String,
    val conflictApplyRemote: String,
    val conflictKeepLocal: String,
    val conflictDuplicate: String,
    val accountHubTitle: String,
    val accountHubSubFmt: String,
    val unsetName: String,
    val defaultRole: String,
    val manageAddBtn: String,
    val famGroupTitle: String,
    val famGroupSub: String,
    val badgeLiveSync: String,
    val badgeSignedIn: String,
    val badgeSignedOut: String,
    val cloudBusy: String,
    val googleSignInDesc: String,
    val googleSignInBtn: String,
    val toastSignInFailed: String,
    val signOutDesc: String,
    val famCodeLabelFmt: String,
    val toastCopiedCodeFmt: String,
    val syncNowBtn: String,
    val leaveSyncBtn: String,
    val joinedGroupsLabel: String,
    val newGroupHint: String,
    val createFamBtn: String,
    val joinCodeHint: String,
    val joinBtn: String,
    val toastEnterFamCode: String,
    val stickyTitle: String,
    val stickyHint: String,
    val stickyPostBtn: String,
    val toastEnterSticky: String,
    val deleteStickyDesc: String,
    val liveChatTitleFmt: String,
    val memoChatTitle: String,
    val emptyCloudChat: String,
    val emptyLocalChat: String,
    val chatInputHint: String,
    val chatSendBtn: String,
    val toastEnterMessage: String,
    val roomInviteTitle: String,
    val roomNumHint: String,
    val roomMembersHint: String,
    val addBtn: String,
    val toastEnterRoomMembers: String,
    val deleteRoomDesc: String,
    val inviteHint: String,
    val issueInviteBtn: String,
    val toastEnterInvite: String,
    val toastCopiedInviteFmt: String,
    val deleteInviteDesc: String,
    val fullBackupTitle: String,
    val fullBackupSub: String,
    val badgeAutoSaveOn: String,
    val badgeManualOnly: String,
    val autoSaveToggleLabel: String,
    val lastBackupFmt: String,
    val neverBackedUp: String,
    val cloudCommunicating: String,
    val backupNowBtn: String,
    val restoreNowBtn: String,
    val lanServerTitle: String,
    val lanServerSub: String,
    val serverPublishingFmt: String,
    val copyUrlBtn: String,
    val toastCopiedUrlFmt: String,
    val openInBrowserBtn: String,
    val stopServerBtn: String,
    val startServerBtn: String,
    val shioriStudioCardTitle: String,
    val shioriStudioCardSub: String,
    val savedCountFmt: String,
    val openPrintStudioBtn: String,
    val openAiCodeStudioBtn: String,
    val syncHubTitle: String,
    val syncHubSub: String,
    val openBtHubBtn: String,
    val addToGoogleCalendarBtn: String,
    val toastNeedPlanFirst: String,
    val toastNoCalendarApp: String,
    val deduplicateBtn: String,
    val labCardTitle: String,
    val labCardSub: String,
    val openAllSettingsBtn: String,
    val themeQuickSwitchBtn: String,
    val miniGamesBtn: String,
    val vrPanoramaBtn: String,
    val driverHudBtn: String,
    val wikiAudioBtn: String,
    val shioriPrintBtn: String,
    val telemetryAstroBtn: String,
    val statPlansFmt: String,
    val statShiorisFmt: String,
    val statExtensionsFmt: String,
    val statReadinessFmt: String,
    val diagnosticsTitle: String,
    val diagnosticsSub: String,
    val clearLogBtn: String,
    val statTimelineFmt: String,
    val statPackingFmt: String,
    val statMealsFmt: String,
    val statExpensesFmt: String,
    val statEventsFmt: String,
    val sortTimelineBtn: String,
    val emptyDiagnostics: String,
    val customStickerTitle: String,
    val customStickerHint: String,
    val toastEnterSticker: String,
    val extensionsTitle: String,
    val extensionsSub: String
)

@Immutable
data class ModalsStrings(
    val conflictDialogTitle: String,
    val conflictDialogBodyFmt: String,
    val conflictDialogHint: String,
    val conflictKeepLocalLong: String,
    val conflictDuplicateLong: String,
    val conflictApplyRemoteLong: String,
    val conflictDecideLater: String,
    val conflictBannerFmt: String,
    val conflictResolveBtn: String,
    val tripEditTitle: String,
    val tripNewTitle: String,
    val tripSub: String,
    val tripTitleHint: String,
    val tripDestHint: String,
    val tripHomeHint: String,
    val tripStartHint: String,
    val tripEndHint: String,
    val tripDaysHint: String,
    val tripTransportHint: String,
    val tripLodgingHint: String,
    val tripStatusLabel: String,
    val tripSaveBtn: String,
    val settingsSubTabsProfile: String,
    val settingsSubTabsAppearance: String,
    val settingsSubTabsSync: String,
    val settingsAccountTitle: String,
    val settingsCurrentFmt: String,
    val settingsNewNameHint: String,
    val settingsRoleHint: String,
    val settingsBioHint: String,
    val settingsAddAccountBtn: String,
    val settingsDeleteDesc: String,
    val settingsThemeSectionTitle: String,
    val settingsOledLabel: String,
    val settingsFlowBgLabel: String,
    val settingsHapticsLabel: String,
    val settingsFontScaleFmt: String,
    val settingsGradientSpeedFmt: String,
    val settingsBrowserTitle: String,
    val settingsExternalBrowserLabel: String,
    val settingsExternalBrowserSub: String,
    val settingsCloudSectionTitle: String,
    val settingsCloudSectionSub: String,
    val settingsSyncNowBtn: String,
    val settingsSignInBtn: String,
    val settingsRestoreNowBtn: String,
    val catalogTitle: String,
    val catalogSub: String,
    val catalogSectionScreens: String,
    val catalogSectionModules: String,
    val catalogQuickJump: String,
    val browserFallbackMsg: String,
    val browserOpenExternalBtn: String,
    val cmdTitle: String,
    val cmdSub: String,
    val cmdSearchHint: String,
    val cmdSearchClear: String,
    val cmdEmptyTitle: String,
    val cmdEmptySub: String,
    val btTitle: String,
    val btSub: String,
    val btTabNearby: String,
    val btTabCode: String,
    val btScanningLabel: String,
    val btStartScanBtn: String,
    val btStopScanBtn: String,
    val btOpenAdvertiseBtn: String,
    val btPermissionNeeded: String,
    val btSendSelectedPlansBtn: String,
    val btCodeMultiTitle: String,
    val btSelectPlansLabel: String,
    val btSelectAll: String,
    val btSelectNone: String,
    val btBundleReadyFmt: String,
    val btCopyMultiBtn: String,
    val btShareTextBtn: String,
    val btSaveJsonBtn: String,
    val btImportHint: String,
    val btPasteBtn: String,
    val btImportBtn: String,
    val btImportMarkdownBtn: String,
    val btToastCopiedCode: String,
    val btToastPasted: String,
    val btToastEnterCode: String,
    val btToastSelectOnePlan: String,
    val shioriStudioTitle: String,
    val shioriStudioAiSubFmt: String,
    val shioriStudioTplSubFmt: String,
    val shioriTabTemplate: String,
    val shioriTabAiCode: String,
    val shioriTabPreview: String,
    val shioriTemplateSection: String,
    val shioriBackToTemplate: String,
    val shioriPaperSection: String,
    val shioriInkSaverTitle: String,
    val shioriInkSaverSub: String,
    val shioriAccentLabel: String,
    val shioriCoverTitleHint: String,
    val shioriTaglineHint: String,
    val shioriIncludeSections: String,
    val shioriCheckPreviewBtn: String,
    val shioriAiStudioTitle: String,
    val shioriAiStudioSubFmt: String,
    val shioriStatLines: String,
    val shioriStatLinesFmt: String,
    val shioriStatSvg: String,
    val shioriStatSvgFmt: String,
    val shioriStatCss: String,
    val shioriStatCssOpt: String,
    val shioriStatCssStd: String,
    val shioriPresetTitle: String,
    val shioriPromptLabel: String,
    val shioriInkSaverOn: String,
    val shioriInkSaverColor: String,
    val shioriGenerating: String,
    val shioriGenerateBtn: String,
    val shioriRefineTitle: String,
    val shioriRefineSub: String,
    val shioriRefineHint: String,
    val shioriRefining: String,
    val shioriRefineBtn: String,
    val shioriSubPreview: String,
    val shioriSubCode: String,
    val shioriSubSavedFmt: String,
    val shioriSandboxBadge: String,
    val shioriCodeEditorTitle: String,
    val shioriApplyCodeBtn: String,
    val shioriSavedEmptyTitle: String,
    val shioriSavedEmptySub: String,
    val shioriModeAi: String,
    val shioriModeTpl: String,
    val shioriOpenBtn: String,
    val shioriPrintBtn: String,
    val shioriShareHtmlBtn: String,
    val shioriSaveBtn: String,
    val shioriWebViewUnavailable: String,
    val shioriSwatches: List<String>,
    val shioriQuickRefines: List<String>,
    val personaFriendly: String,
    val personaSafety: String,
    val personaGourmet: String,
    val personaKansai: String
)

@Immutable
data class ToolsGamesStrings(
    val crowdTitle: String,
    val crowdSub: String,
    val crowdLiveGpsBtn: String,
    val crowdSavedListTitle: String,
    val crowdNavigateBtn: String,
    val crowdSpeakBtn: String,
    val crowdAddCustomTitle: String,
    val crowdCustomNameHint: String,
    val crowdCustomNoteHint: String,
    val crowdSaveCustomBtn: String,
    val crowdSosTitle: String,
    val hudTitle: String,
    val hudSub: String,
    val hudSpeedLabel: String,
    val hudDistanceLabel: String,
    val hudNextStopPrefix: String,
    val hudNextNone: String,
    val hudSpeakingBadge: String,
    val hudReadNextBtn: String,
    val hudOpenNavBtn: String,
    val hudNoNavApp: String,
    val mapTitle: String,
    val mapSub: String,
    val mapCoordsFmt: String,
    val mapGpsRefreshBtn: String,
    val mapExternalBtn: String,
    val mapOsmTitle: String,
    val mapOpenOsmBtn: String,
    val mapFilterAll: String,
    val mapFilterPark: String,
    val mapFilterFood: String,
    val mapFilterShop: String,
    val taxiTitle: String,
    val taxiSub: String,
    val taxiPickupHint: String,
    val taxiDestHint: String,
    val taxiAreaNoteFmt: String,
    val taxiLaunchBtn: String,
    val taxiHistoryTitle: String,
    val astroTitle: String,
    val astroSub: String,
    val astroDeviceSection: String,
    val astroBatteryFmt: String,
    val astroNetworkLabel: String,
    val astroMoonSection: String,
    val astroMoonAgeFmt: String,
    val astroStargazingScore: String,
    val vrTitle: String,
    val vrSub: String,
    val vrResetBtn: String,
    val vrAzimuthFmt: String,
    val vrSensorBadge: String,
    val vrSensorWaiting: String,
    val vrScenerySelect: String,
    val vrSceneFuji: String,
    val vrSceneAtami: String,
    val vrSceneArashiyama: String,
    val vrSceneStarry: String,
    val wikiTitle: String,
    val wikiSub: String,
    val wikiQueryHint: String,
    val wikiSearchBtn: String,
    val wikiLoading: String,
    val wikiSpeakBtn: String,
    val wikiStopSpeakBtn: String,
    val wikiReadFullBtn: String,
    val gamesHubTitle: String,
    val gamesHubSub: String,
    val gameTabBedwars: String,
    val gameTabQuiz: String,
    val gameTabOthello: String,
    val gameTabDice: String,
    val bedwarsTitle: String,
    val bedwarsSub: String,
    val bedwarsBlueBed: String,
    val bedwarsRedBed: String,
    val bedwarsResetBtn: String,
    val bedwarsLogHint: String,
    val bedwarsAlive: String,
    val bedwarsBroken: String,
    val bedwarsBuildBtn: String,
    val bedwarsAttackBtn: String,
    val bedwarsRepairBtn: String,
    val bedwarsTapHint: String,
    val quizScoreFmt: String,
    val quizFinishedTitle: String,
    val quizPlayAgainBtn: String,
    val quizItems: List<QuizQuestionData>,
    val othelloTurnBlack: String,
    val othelloTurnWhite: String,
    val othelloResetBtn: String,
    val othelloScoreFmt: String,
    val othelloNoMoves: String,
    val diceTitle: String,
    val diceSub: String,
    val diceCurrentResultFmt: String,
    val diceRollBtn: String,
    val diceItems: List<String>
)

@Immutable
data class QuizQuestionData(
    val question: String,
    val options: List<String>,
    val correctIndex: Int
)

@Immutable
data class ServiceStrings(
    val greetingAiChat: String,
    val syncLocalOnly: String,
    val syncSignedInNoGroup: String,
    val syncSignInHint: String,
    val syncConnectingFmt: String,
    val syncLoadGroupError: String,
    val syncRealtimeActiveFmt: String,
    val syncShioriError: String,
    val syncInProgress: String,
    val syncCompleteFmt: String,
    val syncErrorShort: String,
    val toastSyncSuccessFmt: String,
    val toastSyncFailFmt: String,
    val toastNeedAuthAndGroup: String,
    val toastSelectOnePlan: String,
    val toastMultiSyncSuccessFmt: String,
    val toastSignInDoneFmt: String,
    val toastSignInError: String,
    val toastSignedOut: String,
    val toastCreateGroupNeedAuth: String,
    val toastGroupCreatedFmt: String,
    val toastCreateErrorFmt: String,
    val toastInvalidFamCode: String,
    val toastJoinNeedAuthFmt: String,
    val toastJoinedGroupFmt: String,
    val toastJoinError: String,
    val toastSwitchedGroupFmt: String,
    val toastStoppedGroupSync: String,
    val toastChatSendErrorFmt: String,
    val toastWelcomeReady: String,
    val toastAccountSwitchedFmt: String,
    val toastEnterDisplayName: String,
    val toastAccountSavedFmt: String,
    val toastCannotDeleteLastAccount: String,
    val toastAccountDeletedFmt: String,
    val weatherOfflineError: String,
    val toastCurrencyErrorFmt: String,
    val toastOsmFoundFmt: String,
    val toastOsmErrorFmt: String,
    val toastPlanCreated: String,
    val toastPlanUpdated: String,
    val toastBlueprintCreatedFmt: String,
    val toastPlanDeletedFmt: String,
    val toastEnterActivityTitle: String,
    val toastNeedPlanFirst: String,
    val toastScheduleUpdatedFmt: String,
    val toastTimelineUndo: String,
    val toastTimelineRedo: String,
    val toastNoTimelineToReroute: String,
    val toastRainyRerouteDoneFmt: String,
    val toastNoOutdoorSpots: String,
    val toastSortNeedTwo: String,
    val toastAlreadySorted: String,
    val toastSortedChrono: String,
    val toastDiagnosticsCleared: String,
    val toastNotifPermRequired: String,
    val toastLiveUpdatesPromotedHint: String,
    val toastLiveUpdatesStopped: String,
    val toastShizukuNeededDiag: String,
    val toastShizukuDiagUpdatedFmt: String,
    val toastShizukuDiagErrorFmt: String,
    val toastShizukuNeededPerm: String,
    val toastShizukuPermFail: String,
    val toastShizukuNeededBattery: String,
    val toastShizukuBatteryFail: String,
    val toastShizukuNeededDex: String,
    val toastShizukuDexFail: String,
    val toastShizukuNeededBucket: String,
    val toastShizukuBucketFail: String,
    val toastShizukuNeededCache: String,
    val toastShizukuCacheFail: String,
    val toastUpdateRequiresShizuku: String,
    val toastUpdateAvailableFmt: String,
    val toastUpToDateFmt: String,
    val toastUpdateInstalledFmt: String,
    val toastUpdateErrorFmt: String,
    val toastUpdateAbortedShizuku: String,
    val toastMemberAddedFmt: String,
    val toastEnterBathType: String,
    val toastBathTypeExistsFmt: String,
    val toastBathTypeAddedFmt: String,
    val toastBathTypeMinOne: String,
    val toastBathTypeDeletedFmt: String,
    val toastPackingAddedFmt: String,
    val toastBudgetUpdated: String,
    val toastExpenseSavedFmt: String,
    val toastCloudAutoSaveOn: String,
    val toastCloudAutoSaveOff: String,
    val toastBackupNeedAuth: String,
    val toastBackupSuccessFmt: String,
    val toastBackupErrorFmt: String,
    val toastRestoreNeedAuth: String,
    val toastRestoreReadErrorFmt: String,
    val toastBackupNotFound: String,
    val toastBackupInvalid: String,
    val toastRestoreSuccessFmt: String,
    val toastDeduplicateDoneFmt: String,
    val toastDeduplicateNone: String,
    val toastStampAddedFmt: String,
    val toastCapsuleSealedFmt: String,
    val toastSpotSavedFmt: String,
    val toastShioriUpdated: String,
    val toastShioriSavedFmt: String,
    val toastShioriDeleted: String,
    val toastAiReset: String,
    val toastAiBusy: String,
    val toastAiKillSwitch: String,
    val toastAiAppliedSingleFmt: String,
    val toastAiDuplicateSingleFmt: String,
    val toastAiAppliedMultiFmt: String,
    val toastConflictsApplyRemoteFmt: String,
    val toastConflictsKeepLocalFmt: String,
    val toastConflictsDuplicateFmt: String,
    val shioriGeneratedOk: String,
    val shioriRefinedOk: String,
    val shioriEmptyErr: String,
    val shioriTimeoutErr: String,
    val shioriFailErrFmt: String,
    val aiTimeoutErr: String,
    val aiFailErrFmt: String,
    val liveWaitingTimeline: String,
    val liveActionUnpin: String,
    val liveChannelName: String,
    val liveChannelDesc: String,
    val liveTitlePrefix: String,
    val liveNextPrefixFmt: String,
    val liveProgressPrefixFmt: String,
    val liveChipDone: String,
    val alertChannelName: String,
    val alertChannelDesc: String,
    val serverChannelName: String,
    val serverChannelDesc: String,
    val serverRunningTitle: String,
    val serverRunningBodyFmt: String,
    val updateUnknownSize: String,
    val shizukuPermFailGuide: String,
    val shizukuNotRunningGuide: String,
    val shizukuInstallFailFmt: String,
    val shizukuGrantedFmt: String,
    val shizukuBatteryAdded: String,
    val shizukuBatteryRemoved: String,
    val shizukuDexDone: String,
    val shizukuBucketDone: String,
    val shizukuCacheDone: String,
    val defaultPlanTitle: String,
    val defaultPlanDest: String,
    val defaultPlanDays: String,
    val defaultPlanUnset: String,
    val defaultGroupName: String,
    val defaultRoleLeader: String,
    val defaultRoleFamily: String,
    val defaultSelfAuthor: String,
    val defaultInvitePending: String,
    val defaultInviteJoined: String,
    val defaultRoomName: String,
    val defaultTaxCalledStatus: String,
    val defaultMilestoneTitle: String,
    val defaultCustomSpotNote: String,
    val checklistInfant: List<String>,
    val checklistOnsen: List<String>,
    val checklistSummer: List<String>,
    val checklistBasic: List<String>,
    val wikiLangSubdomain: String,
    val osmAcceptLanguage: String,
    val networkOffline: String,
    val networkWifi: String,
    val networkCellular: String,
    val moonNew: String,
    val moonCrescent: String,
    val moonFirstQuarter: String,
    val moonWaxingGibbous: String,
    val moonFull: String,
    val moonWaningGibbous: String,
    val moonLastQuarter: String,
    val moonWaningCrescent: String,
    val stargazeExcellent: String,
    val stargazeGood: String,
    val stargazeFair: String,
    val stargazeCloudy: String
)

@Immutable
data class ScreenExtraCoreStrings(
    // Splash, Onboarding & AI Concierge extra
    val splashTagline: String,
    val splashLoadingStep0: String,
    val splashLoadingStep1: String,
    val splashLoadingStep2: String,
    val splashStep0Title: String,
    val splashStep0Body: String,
    val splashStep1Title: String,
    val splashStep1Body: String,
    val splashStep2Title: String,
    val splashStep2Body: String,
    val splashNextBtn: String,
    val splashPrevBtn: String,
    val aiNoApiBannerTitle: String,
    val aiNoApiBannerBody: String,
    val aiProposalDayTimeFmt: String,
    val aiProposalAmountFmt: String,
    val aiLiveStatus: String,
    val syncConnectedChip: String,
    val syncNotJoinedChip: String,

    // HomeDashboard extra
    val homeFamSyncTitleFmt: String,
    val homeFamCodeSubFmt: String,
    val homeShareManageBtn: String,
    val homeDaysAdjusting: String,
    val homeEmptyPlanTitle: String,
    val homeEmptyPlanHint: String,
    val homeNewPlanBtn: String,
    val homeFromTemplateBtn: String,
    val homeEditBtn: String,
    val homeJoinFamBtn: String,
    val homeShioriStudioTitle: String,
    val homeShioriSavedFmt: String,
    val homeShioriPrintBtn: String,
    val homeShioriAiCodeBtn: String,
    val homeWeatherOfflineCacheHint: String,
    val homeIntegratedToolsTitle: String,
    val homeToolShioriLabel: String,
    val homeToolAiCodeLabel: String,
    val homeToolCrowdLabel: String,
    val homeToolMapLabel: String,
    val homeToolHudLabel: String,
    val homeToolTaxiLabel: String,
    val homeToolWikiLabel: String,
    val homeToolGamesLabel: String,
    val homeBlueprintsTitle: String,
    val homeApplyBlueprintBtn: String,
    val homeOsmAndFxTitle: String,
    val homeFxRateFmt: String,
    val homeAddPoiBtn: String,
    val homeAddSpotTitleHint: String,

    // Itinerary extra
    val itSubTimeline: String,
    val itSubShinkansen: String,
    val itSubAttractions: String,
    val itSortChronoBtn: String,
    val itMapRouteBtn: String,
    val itTaxiBtn: String,
    val itHudBtn: String,
    val itRainyRerouteBtn: String,
    val itSearchPlaceholder: String,
    val itFilterAllFmt: String,
    val itConflictTitleFmt: String,
    val itConflictExact: String,
    val itConflictTightFmt: String,
    val itSortNowBtn: String,
    val itTimeWarnBadge: String,
    val itShinkansenCarFmt: String,
    val itShinkansenMultipurpose: String,
    val itShinkansenStroller: String,
    val itShinkansenChangingTable: String,
    val itShinkansenOutlets: String,
    val itSelectMemberSeatHint: String,
    val itSeatRowFmt: String,
    val itAisleLabel: String,
    val itChildHeightFmt: String,
    val itRideSoloOkFmt: String,
    val itRideCompanionOkFmt: String,
    val itRideTooShortFmt: String,
    val itWaitTimeFmt: String,
    val itRiderSwitchOk: String,
    val itStrollerQueueOk: String,
    val itBestTimeFmt: String,
    val itDayPickerFmt: String,

    // CareAndSafety extra
    val careKpiHydration: String,
    val careKpiMembers: String,
    val careKpiPassports: String,
    val careMemberCountFmt: String,
    val careItemCountFmt: String,
    val careCrowdModeBtn: String,
    val careTargetMlFmt: String,
    val careResetBtn: String,
    val careTimerRemainFmt: String,
    val careTimerPauseBtn: String,
    val careTimer15StartBtn: String,
    val careTimer15ResetBtn: String,
    val careBathDoneToast: String,
    val careRegisteredBathsFmt: String,
    val careBathTotalFmt: String,
    val careNurse8000Btn: String,
    val careCall119Btn: String,
    val carePharmacySearchBtn: String,
    val careDialErrorFmt: String,
    val careEmptyMembers: String,
    val careAgeYearsFmt: String,
    val careTempFmt: String,
    val careMedsAllergyFmt: String,
    val careNoAllergy: String,
    val careTriageCheckHeading: String,
    val careTriageActionHeading: String,

    // FoodAndShopping extra
    val foodSubMeals: String,
    val foodSubGourmet: String,
    val foodSubPacking: String,
    val foodReservedRatioFmt: String,
    val foodReservedChip: String,
    val foodUnreservedChip: String,
    val foodDeliveryHubTitle: String,
    val foodDeliverySub: String,
    val foodFetchNearbyBtn: String,
    val foodOpenUberBtn: String,
    val foodOpenDemaekanBtn: String,
    val foodSearchTabelogBtn: String,
    val foodAddToScheduleShort: String,
    val foodFilterAllFmt: String,
    val foodFilterUncheckedFmt: String,
    val foodFilterCheckedFmt: String,
    val foodPresetQuickLabel: String,
    val foodShelfLifeDaysFmt: String,
    val foodAllergenFmt: String,
    val foodAddToPlanBtn: String,
    val foodToggleCheckDesc: String,
    val foodToggleReserveDesc: String,

    // WalletAndMemories extra
    val walletSubBudget: String,
    val walletSubPhotos: String,
    val walletSubStamps: String,
    val walletSubCapsule: String,
    val walletCategoryBreakdownTitle: String,
    val walletNoSettlementNeeded: String,
    val walletRecordExpenseBtn: String,
    val walletSplitTargetFmt: String,
    val walletSettlementArrowFmt: String,
    val walletSettlementRouteTitle: String,
    val walletStampActionBtn: String,
    val walletExpensePaidByFmt: String,
    val walletSplitTargetAll: String,

    // CollabAndTools extra
    val collabMemberStatusChipFmt: String,
    val collabConflictBannerSub: String,
    val collabSwitchGroupBtn: String,
    val collabStopSyncBtn: String,
    val collabAccountSwitchHint: String,
    val collabSwitchBtn: String,
    val collabNoStickyYet: String,
    val collabNoRoomsYet: String,
    val collabNoInvitesYet: String,
    val collabCopyInviteBtn: String,
    val collabShareTitleFmt: String,
    val collabBluetoothHint: String,
    val collabCalAddingMsg: String,
    val collabCalDoneMsg: String,
    val collabQuickLaunchTitle: String,
    val collabDiagnosticsLogHeading: String,
    val collabStickerSelectLabel: String,
    val collabCustomStickerAddBtn: String,
    val collabExtensionActive: String,
    val collabExtensionInactive: String,
    val collabLiveCountFmt: String
)

@Immutable
data class ScreenExtraFeatureStrings(
    // Modals, Tools & Mini-Games extra
    val modalEditPlanBtn: String,
    val modalNewPlanDesc: String,
    val modalPrefsSectionTitle: String,
    val modalLanguageSectionTitle: String,
    val modalLanguageRestartHint: String,
    val modalHapticsDesc: String,
    val modalFontSizeLabel: String,
    val modalShioriTitlePlaceholder: String,
    val modalShioriTaglinePlaceholder: String,
    val modalShioriCustomStickerHint: String,
    val modalShioriSectionsTitle: String,
    val modalShioriSecPlan: String,
    val modalShioriSecTimeline: String,
    val modalShioriSecChecklist: String,
    val modalShioriSecFood: String,
    val modalShioriSecBudget: String,
    val modalShioriSecEmergency: String,
    val modalShioriAiStylePromptLabel: String,
    val modalShioriAiRefineLabel: String,
    val modalShioriSavedTitleFmt: String,
    val modalShioriPrintErrorFmt: String,
    val modalShioriPrintedToast: String,
    val modalShioriSavedToast: String,
    val modalBtPermissionMissing: String,
    val modalBtScanBtn: String,
    val modalBtListenBtn: String,
    val modalBtNoPeers: String,
    val modalBtBondedChip: String,
    val modalBtDiscoveredChip: String,
    val modalBtSendChip: String,
    val modalBtSelectedPlansFmt: String,
    val modalBtSelectAllBtn: String,
    val modalBtClearAllBtn: String,
    val modalBtShareCodeTitle: String,
    val modalBtImportHint: String,
    val modalBtImportBtn: String,
    val modalBtMarkdownImportBtn: String,
    val modalBtExportMarkdownBtn: String,
    val modalBtExportJsonBtn: String,
    val modalCrowdCoordsFmt: String,
    val modalCrowdCustomCategoryLabel: String,
    val modalCrowdAddedToastFmt: String,
    val modalCrowdSpeakTemplateFmt: String,
    val modalHudGpsPermBtn: String,
    val modalHudGpsPermGranted: String,
    val modalHudKmhUnit: String,
    val modalHudDistanceKmFmt: String,
    val modalHudSpeakNextFmt: String,
    val modalHudSpeakReady: String,
    val modalMapOsmAttribution: String,
    val modalMapCenterBtn: String,
    val modalMapOpenExternalNavBtn: String,
    val modalMapCategoryAll: String,
    val modalMapCategoryPlan: String,
    val modalMapCategoryCrowd: String,
    val modalMapCategoryOsm: String,
    val modalTaxiChildSeatToggle: String,
    val modalTaxiQuoteEtaFmt: String,
    val modalTaxiQuoteFareFmt: String,
    val modalTaxiAppSchemeNote: String,
    val modalTaxiNoHistory: String,
    val modalTaxiHistoryRowFmt: String,
    val modalAstroBatteryPercentFmt: String,
    val modalAstroTempFmt: String,
    val modalAstroMemoryFmt: String,
    val modalAstroStorageFmt: String,
    val modalAstroTrafficFmt: String,
    val modalAstroSunTimesFmt: String,
    val modalAstroCloudCoverFmt: String,
    val modalAstroMoonIllumFmt: String,
    val modalVrTiltHint: String,
    val modalVrManualDragHint: String,
    val modalWikiDefaultQuery: String,
    val modalWikiOpenBrowserBtn: String,
    val modalWikiSpeechRateLabel: String,
    val modalGamesTabSlidePuzzle: String,
    val modalGamesTabSugoroku: String,
    val modalGamesTabMaze: String,
    val bedwarsGoldFmt: String,
    val bedwarsTurnFmt: String,
    val bedwarsPhaseActive: String,
    val bedwarsPhaseWinBlue: String,
    val bedwarsPhaseWinRed: String,
    val bedwarsMsgStart: String,
    val bedwarsMsgBuildOk: String,
    val bedwarsMsgNoGoldBuild: String,
    val bedwarsMsgRepairOk: String,
    val bedwarsMsgNoGoldRepair: String,
    val bedwarsMsgAttackWinFmt: String,
    val bedwarsMsgAttackBlocked: String,
    val bedwarsMsgNoGoldAttack: String,
    val bedwarsMsgAiAttackBreak: String,
    val bedwarsMsgAiAttackHit: String,
    val bedwarsMsgAiFortify: String,
    val bedwarsMsgReset: String,
    val puzzleTitle: String,
    val puzzleSub: String,
    val puzzleMovesFmt: String,
    val puzzleSolvedBanner: String,
    val puzzleShuffleBtn: String,
    val sugorokuTitle: String,
    val sugorokuSub: String,
    val sugorokuGoalTitleFmt: String,
    val sugorokuStepFmt: String,
    val sugorokuRollBtn: String,
    val sugorokuRestartBtn: String,
    val sugorokuEvents: List<String>,
    val mazeTitle: String,
    val mazeSub: String,
    val mazeMovesFmt: String,
    val mazeClearBanner: String,
    val mazeResetBtn: String
)

@Immutable
data class ScreenExtraSystemStrings(
    // Domain Analytics & Search
    val analyticsScoreGreat: String,
    val analyticsScoreGood: String,
    val analyticsScoreFair: String,
    val analyticsScoreNeedsWork: String,
    val analyticsAlertNoTimelineTitle: String,
    val analyticsAlertNoTimelineDesc: String,
    val analyticsAlertUnpackedTitle: String,
    val analyticsAlertUnpackedDescFmt: String,
    val analyticsAlertUnbookedTitle: String,
    val analyticsAlertUnbookedDescFmt: String,
    val analyticsAlertOverBudgetTitle: String,
    val analyticsAlertOverBudgetDescFmt: String,
    val analyticsAlertConflictTitle: String,
    val analyticsAlertConflictDescFmt: String,
    val analyticsAlertTightTitle: String,
    val analyticsAlertTightDescFmt: String,
    val analyticsAlertZeroMembersTitle: String,
    val analyticsAlertZeroMembersDesc: String,
    val searchTypePlan: String,
    val searchTypeTimeline: String,
    val searchTypeChecklist: String,
    val searchTypeFood: String,
    val searchTypeWish: String,
    val searchTypeMember: String,
    val searchTypeSticky: String,
    val searchTypeExpense: String,
    val searchTypeShiori: String,
    val searchTypeAction: String,
    val searchCmdNewPlan: String,
    val searchCmdShioriPrint: String,
    val searchCmdShioriAi: String,
    val searchCmdMap: String,
    val searchCmdTaxi: String,
    val searchCmdCrowd: String,
    val searchCmdHud: String,
    val searchCmdWiki: String,
    val searchCmdAstro: String,
    val searchCmdVr: String,
    val searchCmdGames: String,
    val searchCmdBt: String,
    val searchCmdSettings: String,
    val searchCmdLang: String,

    // Print Booklet & LAN Web SPA
    val printCoverSubtitleDefault: String,
    val printTocTimeline: String,
    val printTocChecklist: String,
    val printTocFood: String,
    val printTocBudget: String,
    val printTocMembers: String,
    val printTocRooms: String,
    val printTocStamps: String,
    val printTocCrowd: String,
    val printTocEmergency: String,
    val printColTime: String,
    val printColActivity: String,
    val printColNote: String,
    val printColItem: String,
    val printColStatus: String,
    val printColVenue: String,
    val printColPayer: String,
    val printColAmount: String,
    val printEmergencyGuideTitle: String,
    val printDoneCheck: String,
    val printTodoCheck: String,
    val printBudgetTotalFmt: String,
    val printMetaDest: String,
    val printMetaDates: String,
    val printMetaTransport: String,
    val printMetaLodging: String,
    val printMetaGroup: String,
    val webAppTitle: String,
    val webSyncBannerConnectedFmt: String,
    val webSyncBannerLocal: String,
    val webNavHome: String,
    val webNavTimeline: String,
    val webNavChecklist: String,
    val webNavFood: String,
    val webNavBudget: String,
    val webNavFamily: String,
    val webNavTools: String,
    val webNavShiori: String,
    val webRefreshBtn: String,
    val webSelectPlanLabel: String,
    val webAddBtn: String,
    val webDeleteBtn: String,
    val webSavedToast: String,
    val webErrorToast: String,
    val webTtsPlayBtn: String,
    val webTtsStopBtn: String,
    val webMapOpenBtn: String,
    val webSearchPlaceholder: String,
    val webNoItems: String,
    val webReadinessFmt: String,
    val webMembersTitle: String,
    val webRoomsTitle: String,
    val webChatTitle: String,
    val webStickyTitle: String,
    val webExpenseTitle: String,
    val webWishTitle: String,
    val webStampTitle: String,
    val webPrintBookletBtn: String,
    val webDownloadHtmlBtn: String,
    val webAiStudioLinkHint: String,

    // Android Auto Car App
    val carScreenTitle: String,
    val carActiveTripFmt: String,
    val carNoTrip: String,
    val carNextStopFmt: String,
    val carNoNextStop: String,
    val carDriveHudTitle: String,
    val carDriveHudSub: String,
    val carRendezvousTitle: String,
    val carRendezvousSubFmt: String,
    val carReadTimelineAction: String,
    val carRefreshAction: String,
    val carDrivingRestrictedHint: String,

    // Services & Telemetry & Network
    val locUnacquired: String,
    val locPermMissing: String,
    val locWaitingGps: String,
    val locProviderMissing: String,
    val locFixCompleteFmt: String,
    val locLatLonFmt: String,
    val netOfflineChip: String,
    val netWifiChip: String,
    val netCellularOkChip: String,
    val netCellularSlowChip: String,
    val netEthernetChip: String,
    val netOtherChip: String,
    val netCircuitOpenMsgFmt: String,
    val taxiGoName: String,
    val taxiUberName: String,
    val taxiDidiName: String,
    val taxiSrideName: String,
    val taxiVehicleStandard: String,
    val taxiVehicleChildSeat: String,
    val taxiAreaTokyo: String,
    val taxiAreaOsaka: String,
    val taxiAreaRegional: String,
    val taxiStatusCalled: String,
    val calIntentTitle: String,
    val calNoAppError: String,
    val calEmptyTimelineError: String,
    val authErrNotInit: String,
    val authErrNoClientId: String,
    val authErrCancelled: String,
    val authErrNoAccount: String,
    val authErrFailedFmt: String,
    val btDeviceDefaultName: String,
    val btBondedDefaultName: String,
    val btNoHardware: String,
    val btNoPerm: String,
    val btDisabled: String,
    val btSendSuccessFmt: String,
    val btSendFailFmt: String,
    val btRecvSuccess: String,
    val btRecvEmpty: String,
    val btRecvFailFmt: String,
    val shizukuDiagSummaryFmt: String,
    val shizukuUnsupportedOldApi: String,
    val shizukuPermDenied: String,
    val shizukuPkgNotFound: String,
    val shareErrInvalidPrefixFmt: String,
    val shareErrDecodeFail: String,
    val shareErrEmptyPlans: String,
    val shareErrBadJson: String,
    val shareErrUploadFmt: String,
    val shareErrDownloadFmt: String,
    val shareMdDest: String,
    val shareMdDates: String,
    val shareMdTransport: String,
    val shareMdLodging: String,
    val shareMdMemo: String,
    val shareMdTimeline: String,
    val shareMdChecklist: String,
    val shareMdFood: String,
    val osmApiErrorFmt: String,
    val osmNoteCuisineFmt: String,
    val osmNoteChangingTable: String,
    val osmNoteWheelchair: String,
    val osmNoteHoursFmt: String,
    val osmNoteDefault: String,
    val wikiNotFound: String,
    val wikiFetchFailFmt: String,
    val wikiNoExtract: String,
    val fxErrorFmt: String,
    val weatherHttpErrorFmt: String,
    val weatherCacheNoteFmt: String,
    val shioriAiSystemError: String,
    val shioriAiSummaryOk: String,
    val shioriAiSummaryRefined: String,
    val apkDownloadFailFmt: String,
    val apkEmptyBodyErr: String,
    val apkSha256MismatchErr: String,
    val apkNoMatchingAssetErr: String
)

@Immutable
data class ScreenExtraStrings(
    val core: ScreenExtraCoreStrings,
    val features: ScreenExtraFeatureStrings,
    val system: ScreenExtraSystemStrings
) {
    val splashTagline: String get() = core.splashTagline
    val splashLoadingStep0: String get() = core.splashLoadingStep0
    val splashLoadingStep1: String get() = core.splashLoadingStep1
    val splashLoadingStep2: String get() = core.splashLoadingStep2
    val splashStep0Title: String get() = core.splashStep0Title
    val splashStep0Body: String get() = core.splashStep0Body
    val splashStep1Title: String get() = core.splashStep1Title
    val splashStep1Body: String get() = core.splashStep1Body
    val splashStep2Title: String get() = core.splashStep2Title
    val splashStep2Body: String get() = core.splashStep2Body
    val splashNextBtn: String get() = core.splashNextBtn
    val splashPrevBtn: String get() = core.splashPrevBtn
    val aiNoApiBannerTitle: String get() = core.aiNoApiBannerTitle
    val aiNoApiBannerBody: String get() = core.aiNoApiBannerBody
    val aiProposalDayTimeFmt: String get() = core.aiProposalDayTimeFmt
    val aiProposalAmountFmt: String get() = core.aiProposalAmountFmt
    val aiLiveStatus: String get() = core.aiLiveStatus
    val syncConnectedChip: String get() = core.syncConnectedChip
    val syncNotJoinedChip: String get() = core.syncNotJoinedChip
    val homeFamSyncTitleFmt: String get() = core.homeFamSyncTitleFmt
    val homeFamCodeSubFmt: String get() = core.homeFamCodeSubFmt
    val homeShareManageBtn: String get() = core.homeShareManageBtn
    val homeDaysAdjusting: String get() = core.homeDaysAdjusting
    val homeEmptyPlanTitle: String get() = core.homeEmptyPlanTitle
    val homeEmptyPlanHint: String get() = core.homeEmptyPlanHint
    val homeNewPlanBtn: String get() = core.homeNewPlanBtn
    val homeFromTemplateBtn: String get() = core.homeFromTemplateBtn
    val homeEditBtn: String get() = core.homeEditBtn
    val homeJoinFamBtn: String get() = core.homeJoinFamBtn
    val homeShioriStudioTitle: String get() = core.homeShioriStudioTitle
    val homeShioriSavedFmt: String get() = core.homeShioriSavedFmt
    val homeShioriPrintBtn: String get() = core.homeShioriPrintBtn
    val homeShioriAiCodeBtn: String get() = core.homeShioriAiCodeBtn
    val homeWeatherOfflineCacheHint: String get() = core.homeWeatherOfflineCacheHint
    val homeIntegratedToolsTitle: String get() = core.homeIntegratedToolsTitle
    val homeToolShioriLabel: String get() = core.homeToolShioriLabel
    val homeToolAiCodeLabel: String get() = core.homeToolAiCodeLabel
    val homeToolCrowdLabel: String get() = core.homeToolCrowdLabel
    val homeToolMapLabel: String get() = core.homeToolMapLabel
    val homeToolHudLabel: String get() = core.homeToolHudLabel
    val homeToolTaxiLabel: String get() = core.homeToolTaxiLabel
    val homeToolWikiLabel: String get() = core.homeToolWikiLabel
    val homeToolGamesLabel: String get() = core.homeToolGamesLabel
    val homeBlueprintsTitle: String get() = core.homeBlueprintsTitle
    val homeApplyBlueprintBtn: String get() = core.homeApplyBlueprintBtn
    val homeOsmAndFxTitle: String get() = core.homeOsmAndFxTitle
    val homeFxRateFmt: String get() = core.homeFxRateFmt
    val homeAddPoiBtn: String get() = core.homeAddPoiBtn
    val homeAddSpotTitleHint: String get() = core.homeAddSpotTitleHint
    val itSubTimeline: String get() = core.itSubTimeline
    val itSubShinkansen: String get() = core.itSubShinkansen
    val itSubAttractions: String get() = core.itSubAttractions
    val itSortChronoBtn: String get() = core.itSortChronoBtn
    val itMapRouteBtn: String get() = core.itMapRouteBtn
    val itTaxiBtn: String get() = core.itTaxiBtn
    val itHudBtn: String get() = core.itHudBtn
    val itRainyRerouteBtn: String get() = core.itRainyRerouteBtn
    val itSearchPlaceholder: String get() = core.itSearchPlaceholder
    val itFilterAllFmt: String get() = core.itFilterAllFmt
    val itConflictTitleFmt: String get() = core.itConflictTitleFmt
    val itConflictExact: String get() = core.itConflictExact
    val itConflictTightFmt: String get() = core.itConflictTightFmt
    val itSortNowBtn: String get() = core.itSortNowBtn
    val itTimeWarnBadge: String get() = core.itTimeWarnBadge
    val itShinkansenCarFmt: String get() = core.itShinkansenCarFmt
    val itShinkansenMultipurpose: String get() = core.itShinkansenMultipurpose
    val itShinkansenStroller: String get() = core.itShinkansenStroller
    val itShinkansenChangingTable: String get() = core.itShinkansenChangingTable
    val itShinkansenOutlets: String get() = core.itShinkansenOutlets
    val itSelectMemberSeatHint: String get() = core.itSelectMemberSeatHint
    val itSeatRowFmt: String get() = core.itSeatRowFmt
    val itAisleLabel: String get() = core.itAisleLabel
    val itChildHeightFmt: String get() = core.itChildHeightFmt
    val itRideSoloOkFmt: String get() = core.itRideSoloOkFmt
    val itRideCompanionOkFmt: String get() = core.itRideCompanionOkFmt
    val itRideTooShortFmt: String get() = core.itRideTooShortFmt
    val itWaitTimeFmt: String get() = core.itWaitTimeFmt
    val itRiderSwitchOk: String get() = core.itRiderSwitchOk
    val itStrollerQueueOk: String get() = core.itStrollerQueueOk
    val itBestTimeFmt: String get() = core.itBestTimeFmt
    val itDayPickerFmt: String get() = core.itDayPickerFmt
    val careKpiHydration: String get() = core.careKpiHydration
    val careKpiMembers: String get() = core.careKpiMembers
    val careKpiPassports: String get() = core.careKpiPassports
    val careMemberCountFmt: String get() = core.careMemberCountFmt
    val careItemCountFmt: String get() = core.careItemCountFmt
    val careCrowdModeBtn: String get() = core.careCrowdModeBtn
    val careTargetMlFmt: String get() = core.careTargetMlFmt
    val careResetBtn: String get() = core.careResetBtn
    val careTimerRemainFmt: String get() = core.careTimerRemainFmt
    val careTimerPauseBtn: String get() = core.careTimerPauseBtn
    val careTimer15StartBtn: String get() = core.careTimer15StartBtn
    val careTimer15ResetBtn: String get() = core.careTimer15ResetBtn
    val careBathDoneToast: String get() = core.careBathDoneToast
    val careRegisteredBathsFmt: String get() = core.careRegisteredBathsFmt
    val careBathTotalFmt: String get() = core.careBathTotalFmt
    val careNurse8000Btn: String get() = core.careNurse8000Btn
    val careCall119Btn: String get() = core.careCall119Btn
    val carePharmacySearchBtn: String get() = core.carePharmacySearchBtn
    val careDialErrorFmt: String get() = core.careDialErrorFmt
    val careEmptyMembers: String get() = core.careEmptyMembers
    val careAgeYearsFmt: String get() = core.careAgeYearsFmt
    val careTempFmt: String get() = core.careTempFmt
    val careMedsAllergyFmt: String get() = core.careMedsAllergyFmt
    val careNoAllergy: String get() = core.careNoAllergy
    val careTriageCheckHeading: String get() = core.careTriageCheckHeading
    val careTriageActionHeading: String get() = core.careTriageActionHeading
    val foodSubMeals: String get() = core.foodSubMeals
    val foodSubGourmet: String get() = core.foodSubGourmet
    val foodSubPacking: String get() = core.foodSubPacking
    val foodReservedRatioFmt: String get() = core.foodReservedRatioFmt
    val foodReservedChip: String get() = core.foodReservedChip
    val foodUnreservedChip: String get() = core.foodUnreservedChip
    val foodDeliveryHubTitle: String get() = core.foodDeliveryHubTitle
    val foodDeliverySub: String get() = core.foodDeliverySub
    val foodFetchNearbyBtn: String get() = core.foodFetchNearbyBtn
    val foodOpenUberBtn: String get() = core.foodOpenUberBtn
    val foodOpenDemaekanBtn: String get() = core.foodOpenDemaekanBtn
    val foodSearchTabelogBtn: String get() = core.foodSearchTabelogBtn
    val foodAddToScheduleShort: String get() = core.foodAddToScheduleShort
    val foodFilterAllFmt: String get() = core.foodFilterAllFmt
    val foodFilterUncheckedFmt: String get() = core.foodFilterUncheckedFmt
    val foodFilterCheckedFmt: String get() = core.foodFilterCheckedFmt
    val foodPresetQuickLabel: String get() = core.foodPresetQuickLabel
    val foodShelfLifeDaysFmt: String get() = core.foodShelfLifeDaysFmt
    val foodAllergenFmt: String get() = core.foodAllergenFmt
    val foodAddToPlanBtn: String get() = core.foodAddToPlanBtn
    val foodToggleCheckDesc: String get() = core.foodToggleCheckDesc
    val foodToggleReserveDesc: String get() = core.foodToggleReserveDesc
    val walletSubBudget: String get() = core.walletSubBudget
    val walletSubPhotos: String get() = core.walletSubPhotos
    val walletSubStamps: String get() = core.walletSubStamps
    val walletSubCapsule: String get() = core.walletSubCapsule
    val walletCategoryBreakdownTitle: String get() = core.walletCategoryBreakdownTitle
    val walletNoSettlementNeeded: String get() = core.walletNoSettlementNeeded
    val walletRecordExpenseBtn: String get() = core.walletRecordExpenseBtn
    val walletSplitTargetFmt: String get() = core.walletSplitTargetFmt
    val walletSettlementArrowFmt: String get() = core.walletSettlementArrowFmt
    val walletSettlementRouteTitle: String get() = core.walletSettlementRouteTitle
    val walletStampActionBtn: String get() = core.walletStampActionBtn
    val walletExpensePaidByFmt: String get() = core.walletExpensePaidByFmt
    val walletSplitTargetAll: String get() = core.walletSplitTargetAll
    val collabMemberStatusChipFmt: String get() = core.collabMemberStatusChipFmt
    val collabConflictBannerSub: String get() = core.collabConflictBannerSub
    val collabSwitchGroupBtn: String get() = core.collabSwitchGroupBtn
    val collabStopSyncBtn: String get() = core.collabStopSyncBtn
    val collabAccountSwitchHint: String get() = core.collabAccountSwitchHint
    val collabSwitchBtn: String get() = core.collabSwitchBtn
    val collabNoStickyYet: String get() = core.collabNoStickyYet
    val collabNoRoomsYet: String get() = core.collabNoRoomsYet
    val collabNoInvitesYet: String get() = core.collabNoInvitesYet
    val collabCopyInviteBtn: String get() = core.collabCopyInviteBtn
    val collabShareTitleFmt: String get() = core.collabShareTitleFmt
    val collabBluetoothHint: String get() = core.collabBluetoothHint
    val collabCalAddingMsg: String get() = core.collabCalAddingMsg
    val collabCalDoneMsg: String get() = core.collabCalDoneMsg
    val collabQuickLaunchTitle: String get() = core.collabQuickLaunchTitle
    val collabDiagnosticsLogHeading: String get() = core.collabDiagnosticsLogHeading
    val collabStickerSelectLabel: String get() = core.collabStickerSelectLabel
    val collabCustomStickerAddBtn: String get() = core.collabCustomStickerAddBtn
    val collabExtensionActive: String get() = core.collabExtensionActive
    val collabExtensionInactive: String get() = core.collabExtensionInactive
    val collabLiveCountFmt: String get() = core.collabLiveCountFmt

    val modalEditPlanBtn: String get() = features.modalEditPlanBtn
    val modalNewPlanDesc: String get() = features.modalNewPlanDesc
    val modalPrefsSectionTitle: String get() = features.modalPrefsSectionTitle
    val modalLanguageSectionTitle: String get() = features.modalLanguageSectionTitle
    val modalLanguageRestartHint: String get() = features.modalLanguageRestartHint
    val modalHapticsDesc: String get() = features.modalHapticsDesc
    val modalFontSizeLabel: String get() = features.modalFontSizeLabel
    val modalShioriTitlePlaceholder: String get() = features.modalShioriTitlePlaceholder
    val modalShioriTaglinePlaceholder: String get() = features.modalShioriTaglinePlaceholder
    val modalShioriCustomStickerHint: String get() = features.modalShioriCustomStickerHint
    val modalShioriSectionsTitle: String get() = features.modalShioriSectionsTitle
    val modalShioriSecPlan: String get() = features.modalShioriSecPlan
    val modalShioriSecTimeline: String get() = features.modalShioriSecTimeline
    val modalShioriSecChecklist: String get() = features.modalShioriSecChecklist
    val modalShioriSecFood: String get() = features.modalShioriSecFood
    val modalShioriSecBudget: String get() = features.modalShioriSecBudget
    val modalShioriSecEmergency: String get() = features.modalShioriSecEmergency
    val modalShioriAiStylePromptLabel: String get() = features.modalShioriAiStylePromptLabel
    val modalShioriAiRefineLabel: String get() = features.modalShioriAiRefineLabel
    val modalShioriSavedTitleFmt: String get() = features.modalShioriSavedTitleFmt
    val modalShioriPrintErrorFmt: String get() = features.modalShioriPrintErrorFmt
    val modalShioriPrintedToast: String get() = features.modalShioriPrintedToast
    val modalShioriSavedToast: String get() = features.modalShioriSavedToast
    val modalBtPermissionMissing: String get() = features.modalBtPermissionMissing
    val modalBtScanBtn: String get() = features.modalBtScanBtn
    val modalBtListenBtn: String get() = features.modalBtListenBtn
    val modalBtNoPeers: String get() = features.modalBtNoPeers
    val modalBtBondedChip: String get() = features.modalBtBondedChip
    val modalBtDiscoveredChip: String get() = features.modalBtDiscoveredChip
    val modalBtSendChip: String get() = features.modalBtSendChip
    val modalBtSelectedPlansFmt: String get() = features.modalBtSelectedPlansFmt
    val modalBtSelectAllBtn: String get() = features.modalBtSelectAllBtn
    val modalBtClearAllBtn: String get() = features.modalBtClearAllBtn
    val modalBtShareCodeTitle: String get() = features.modalBtShareCodeTitle
    val modalBtImportHint: String get() = features.modalBtImportHint
    val modalBtImportBtn: String get() = features.modalBtImportBtn
    val modalBtMarkdownImportBtn: String get() = features.modalBtMarkdownImportBtn
    val modalBtExportMarkdownBtn: String get() = features.modalBtExportMarkdownBtn
    val modalBtExportJsonBtn: String get() = features.modalBtExportJsonBtn
    val modalCrowdCoordsFmt: String get() = features.modalCrowdCoordsFmt
    val modalCrowdCustomCategoryLabel: String get() = features.modalCrowdCustomCategoryLabel
    val modalCrowdAddedToastFmt: String get() = features.modalCrowdAddedToastFmt
    val modalCrowdSpeakTemplateFmt: String get() = features.modalCrowdSpeakTemplateFmt
    val modalHudGpsPermBtn: String get() = features.modalHudGpsPermBtn
    val modalHudGpsPermGranted: String get() = features.modalHudGpsPermGranted
    val modalHudKmhUnit: String get() = features.modalHudKmhUnit
    val modalHudDistanceKmFmt: String get() = features.modalHudDistanceKmFmt
    val modalHudSpeakNextFmt: String get() = features.modalHudSpeakNextFmt
    val modalHudSpeakReady: String get() = features.modalHudSpeakReady
    val modalMapOsmAttribution: String get() = features.modalMapOsmAttribution
    val modalMapCenterBtn: String get() = features.modalMapCenterBtn
    val modalMapOpenExternalNavBtn: String get() = features.modalMapOpenExternalNavBtn
    val modalMapCategoryAll: String get() = features.modalMapCategoryAll
    val modalMapCategoryPlan: String get() = features.modalMapCategoryPlan
    val modalMapCategoryCrowd: String get() = features.modalMapCategoryCrowd
    val modalMapCategoryOsm: String get() = features.modalMapCategoryOsm
    val modalTaxiChildSeatToggle: String get() = features.modalTaxiChildSeatToggle
    val modalTaxiQuoteEtaFmt: String get() = features.modalTaxiQuoteEtaFmt
    val modalTaxiQuoteFareFmt: String get() = features.modalTaxiQuoteFareFmt
    val modalTaxiAppSchemeNote: String get() = features.modalTaxiAppSchemeNote
    val modalTaxiNoHistory: String get() = features.modalTaxiNoHistory
    val modalTaxiHistoryRowFmt: String get() = features.modalTaxiHistoryRowFmt
    val modalAstroBatteryPercentFmt: String get() = features.modalAstroBatteryPercentFmt
    val modalAstroTempFmt: String get() = features.modalAstroTempFmt
    val modalAstroMemoryFmt: String get() = features.modalAstroMemoryFmt
    val modalAstroStorageFmt: String get() = features.modalAstroStorageFmt
    val modalAstroTrafficFmt: String get() = features.modalAstroTrafficFmt
    val modalAstroSunTimesFmt: String get() = features.modalAstroSunTimesFmt
    val modalAstroCloudCoverFmt: String get() = features.modalAstroCloudCoverFmt
    val modalAstroMoonIllumFmt: String get() = features.modalAstroMoonIllumFmt
    val modalVrTiltHint: String get() = features.modalVrTiltHint
    val modalVrManualDragHint: String get() = features.modalVrManualDragHint
    val modalWikiDefaultQuery: String get() = features.modalWikiDefaultQuery
    val modalWikiOpenBrowserBtn: String get() = features.modalWikiOpenBrowserBtn
    val modalWikiSpeechRateLabel: String get() = features.modalWikiSpeechRateLabel
    val modalGamesTabSlidePuzzle: String get() = features.modalGamesTabSlidePuzzle
    val modalGamesTabSugoroku: String get() = features.modalGamesTabSugoroku
    val modalGamesTabMaze: String get() = features.modalGamesTabMaze
    val bedwarsGoldFmt: String get() = features.bedwarsGoldFmt
    val bedwarsTurnFmt: String get() = features.bedwarsTurnFmt
    val bedwarsPhaseActive: String get() = features.bedwarsPhaseActive
    val bedwarsPhaseWinBlue: String get() = features.bedwarsPhaseWinBlue
    val bedwarsPhaseWinRed: String get() = features.bedwarsPhaseWinRed
    val bedwarsMsgStart: String get() = features.bedwarsMsgStart
    val bedwarsMsgBuildOk: String get() = features.bedwarsMsgBuildOk
    val bedwarsMsgNoGoldBuild: String get() = features.bedwarsMsgNoGoldBuild
    val bedwarsMsgRepairOk: String get() = features.bedwarsMsgRepairOk
    val bedwarsMsgNoGoldRepair: String get() = features.bedwarsMsgNoGoldRepair
    val bedwarsMsgAttackWinFmt: String get() = features.bedwarsMsgAttackWinFmt
    val bedwarsMsgAttackBlocked: String get() = features.bedwarsMsgAttackBlocked
    val bedwarsMsgNoGoldAttack: String get() = features.bedwarsMsgNoGoldAttack
    val bedwarsMsgAiAttackBreak: String get() = features.bedwarsMsgAiAttackBreak
    val bedwarsMsgAiAttackHit: String get() = features.bedwarsMsgAiAttackHit
    val bedwarsMsgAiFortify: String get() = features.bedwarsMsgAiFortify
    val bedwarsMsgReset: String get() = features.bedwarsMsgReset
    val puzzleTitle: String get() = features.puzzleTitle
    val puzzleSub: String get() = features.puzzleSub
    val puzzleMovesFmt: String get() = features.puzzleMovesFmt
    val puzzleSolvedBanner: String get() = features.puzzleSolvedBanner
    val puzzleShuffleBtn: String get() = features.puzzleShuffleBtn
    val sugorokuTitle: String get() = features.sugorokuTitle
    val sugorokuSub: String get() = features.sugorokuSub
    val sugorokuGoalTitleFmt: String get() = features.sugorokuGoalTitleFmt
    val sugorokuStepFmt: String get() = features.sugorokuStepFmt
    val sugorokuRollBtn: String get() = features.sugorokuRollBtn
    val sugorokuRestartBtn: String get() = features.sugorokuRestartBtn
    val sugorokuEvents: List<String> get() = features.sugorokuEvents
    val mazeTitle: String get() = features.mazeTitle
    val mazeSub: String get() = features.mazeSub
    val mazeMovesFmt: String get() = features.mazeMovesFmt
    val mazeClearBanner: String get() = features.mazeClearBanner
    val mazeResetBtn: String get() = features.mazeResetBtn

    val analyticsScoreGreat: String get() = system.analyticsScoreGreat
    val analyticsScoreGood: String get() = system.analyticsScoreGood
    val analyticsScoreFair: String get() = system.analyticsScoreFair
    val analyticsScoreNeedsWork: String get() = system.analyticsScoreNeedsWork
    val analyticsAlertNoTimelineTitle: String get() = system.analyticsAlertNoTimelineTitle
    val analyticsAlertNoTimelineDesc: String get() = system.analyticsAlertNoTimelineDesc
    val analyticsAlertUnpackedTitle: String get() = system.analyticsAlertUnpackedTitle
    val analyticsAlertUnpackedDescFmt: String get() = system.analyticsAlertUnpackedDescFmt
    val analyticsAlertUnbookedTitle: String get() = system.analyticsAlertUnbookedTitle
    val analyticsAlertUnbookedDescFmt: String get() = system.analyticsAlertUnbookedDescFmt
    val analyticsAlertOverBudgetTitle: String get() = system.analyticsAlertOverBudgetTitle
    val analyticsAlertOverBudgetDescFmt: String get() = system.analyticsAlertOverBudgetDescFmt
    val analyticsAlertConflictTitle: String get() = system.analyticsAlertConflictTitle
    val analyticsAlertConflictDescFmt: String get() = system.analyticsAlertConflictDescFmt
    val analyticsAlertTightTitle: String get() = system.analyticsAlertTightTitle
    val analyticsAlertTightDescFmt: String get() = system.analyticsAlertTightDescFmt
    val analyticsAlertZeroMembersTitle: String get() = system.analyticsAlertZeroMembersTitle
    val analyticsAlertZeroMembersDesc: String get() = system.analyticsAlertZeroMembersDesc
    val searchTypePlan: String get() = system.searchTypePlan
    val searchTypeTimeline: String get() = system.searchTypeTimeline
    val searchTypeChecklist: String get() = system.searchTypeChecklist
    val searchTypeFood: String get() = system.searchTypeFood
    val searchTypeWish: String get() = system.searchTypeWish
    val searchTypeMember: String get() = system.searchTypeMember
    val searchTypeSticky: String get() = system.searchTypeSticky
    val searchTypeExpense: String get() = system.searchTypeExpense
    val searchTypeShiori: String get() = system.searchTypeShiori
    val searchTypeAction: String get() = system.searchTypeAction
    val searchCmdNewPlan: String get() = system.searchCmdNewPlan
    val searchCmdShioriPrint: String get() = system.searchCmdShioriPrint
    val searchCmdShioriAi: String get() = system.searchCmdShioriAi
    val searchCmdMap: String get() = system.searchCmdMap
    val searchCmdTaxi: String get() = system.searchCmdTaxi
    val searchCmdCrowd: String get() = system.searchCmdCrowd
    val searchCmdHud: String get() = system.searchCmdHud
    val searchCmdWiki: String get() = system.searchCmdWiki
    val searchCmdAstro: String get() = system.searchCmdAstro
    val searchCmdVr: String get() = system.searchCmdVr
    val searchCmdGames: String get() = system.searchCmdGames
    val searchCmdBt: String get() = system.searchCmdBt
    val searchCmdSettings: String get() = system.searchCmdSettings
    val searchCmdLang: String get() = system.searchCmdLang
    val printCoverSubtitleDefault: String get() = system.printCoverSubtitleDefault
    val printTocTimeline: String get() = system.printTocTimeline
    val printTocChecklist: String get() = system.printTocChecklist
    val printTocFood: String get() = system.printTocFood
    val printTocBudget: String get() = system.printTocBudget
    val printTocMembers: String get() = system.printTocMembers
    val printTocRooms: String get() = system.printTocRooms
    val printTocStamps: String get() = system.printTocStamps
    val printTocCrowd: String get() = system.printTocCrowd
    val printTocEmergency: String get() = system.printTocEmergency
    val printColTime: String get() = system.printColTime
    val printColActivity: String get() = system.printColActivity
    val printColNote: String get() = system.printColNote
    val printColItem: String get() = system.printColItem
    val printColStatus: String get() = system.printColStatus
    val printColVenue: String get() = system.printColVenue
    val printColPayer: String get() = system.printColPayer
    val printColAmount: String get() = system.printColAmount
    val printEmergencyGuideTitle: String get() = system.printEmergencyGuideTitle
    val printDoneCheck: String get() = system.printDoneCheck
    val printTodoCheck: String get() = system.printTodoCheck
    val printBudgetTotalFmt: String get() = system.printBudgetTotalFmt
    val printMetaDest: String get() = system.printMetaDest
    val printMetaDates: String get() = system.printMetaDates
    val printMetaTransport: String get() = system.printMetaTransport
    val printMetaLodging: String get() = system.printMetaLodging
    val printMetaGroup: String get() = system.printMetaGroup
    val webAppTitle: String get() = system.webAppTitle
    val webSyncBannerConnectedFmt: String get() = system.webSyncBannerConnectedFmt
    val webSyncBannerLocal: String get() = system.webSyncBannerLocal
    val webNavHome: String get() = system.webNavHome
    val webNavTimeline: String get() = system.webNavTimeline
    val webNavChecklist: String get() = system.webNavChecklist
    val webNavFood: String get() = system.webNavFood
    val webNavBudget: String get() = system.webNavBudget
    val webNavFamily: String get() = system.webNavFamily
    val webNavTools: String get() = system.webNavTools
    val webNavShiori: String get() = system.webNavShiori
    val webRefreshBtn: String get() = system.webRefreshBtn
    val webSelectPlanLabel: String get() = system.webSelectPlanLabel
    val webAddBtn: String get() = system.webAddBtn
    val webDeleteBtn: String get() = system.webDeleteBtn
    val webSavedToast: String get() = system.webSavedToast
    val webErrorToast: String get() = system.webErrorToast
    val webTtsPlayBtn: String get() = system.webTtsPlayBtn
    val webTtsStopBtn: String get() = system.webTtsStopBtn
    val webMapOpenBtn: String get() = system.webMapOpenBtn
    val webSearchPlaceholder: String get() = system.webSearchPlaceholder
    val webNoItems: String get() = system.webNoItems
    val webReadinessFmt: String get() = system.webReadinessFmt
    val webMembersTitle: String get() = system.webMembersTitle
    val webRoomsTitle: String get() = system.webRoomsTitle
    val webChatTitle: String get() = system.webChatTitle
    val webStickyTitle: String get() = system.webStickyTitle
    val webExpenseTitle: String get() = system.webExpenseTitle
    val webWishTitle: String get() = system.webWishTitle
    val webStampTitle: String get() = system.webStampTitle
    val webPrintBookletBtn: String get() = system.webPrintBookletBtn
    val webDownloadHtmlBtn: String get() = system.webDownloadHtmlBtn
    val webAiStudioLinkHint: String get() = system.webAiStudioLinkHint
    val carScreenTitle: String get() = system.carScreenTitle
    val carActiveTripFmt: String get() = system.carActiveTripFmt
    val carNoTrip: String get() = system.carNoTrip
    val carNextStopFmt: String get() = system.carNextStopFmt
    val carNoNextStop: String get() = system.carNoNextStop
    val carDriveHudTitle: String get() = system.carDriveHudTitle
    val carDriveHudSub: String get() = system.carDriveHudSub
    val carRendezvousTitle: String get() = system.carRendezvousTitle
    val carRendezvousSubFmt: String get() = system.carRendezvousSubFmt
    val carReadTimelineAction: String get() = system.carReadTimelineAction
    val carRefreshAction: String get() = system.carRefreshAction
    val carDrivingRestrictedHint: String get() = system.carDrivingRestrictedHint
    val locUnacquired: String get() = system.locUnacquired
    val locPermMissing: String get() = system.locPermMissing
    val locWaitingGps: String get() = system.locWaitingGps
    val locProviderMissing: String get() = system.locProviderMissing
    val locFixCompleteFmt: String get() = system.locFixCompleteFmt
    val locLatLonFmt: String get() = system.locLatLonFmt
    val netOfflineChip: String get() = system.netOfflineChip
    val netWifiChip: String get() = system.netWifiChip
    val netCellularOkChip: String get() = system.netCellularOkChip
    val netCellularSlowChip: String get() = system.netCellularSlowChip
    val netEthernetChip: String get() = system.netEthernetChip
    val netOtherChip: String get() = system.netOtherChip
    val netCircuitOpenMsgFmt: String get() = system.netCircuitOpenMsgFmt
    val taxiGoName: String get() = system.taxiGoName
    val taxiUberName: String get() = system.taxiUberName
    val taxiDidiName: String get() = system.taxiDidiName
    val taxiSrideName: String get() = system.taxiSrideName
    val taxiVehicleStandard: String get() = system.taxiVehicleStandard
    val taxiVehicleChildSeat: String get() = system.taxiVehicleChildSeat
    val taxiAreaTokyo: String get() = system.taxiAreaTokyo
    val taxiAreaOsaka: String get() = system.taxiAreaOsaka
    val taxiAreaRegional: String get() = system.taxiAreaRegional
    val taxiStatusCalled: String get() = system.taxiStatusCalled
    val calIntentTitle: String get() = system.calIntentTitle
    val calNoAppError: String get() = system.calNoAppError
    val calEmptyTimelineError: String get() = system.calEmptyTimelineError
    val authErrNotInit: String get() = system.authErrNotInit
    val authErrNoClientId: String get() = system.authErrNoClientId
    val authErrCancelled: String get() = system.authErrCancelled
    val authErrNoAccount: String get() = system.authErrNoAccount
    val authErrFailedFmt: String get() = system.authErrFailedFmt
    val btDeviceDefaultName: String get() = system.btDeviceDefaultName
    val btBondedDefaultName: String get() = system.btBondedDefaultName
    val btNoHardware: String get() = system.btNoHardware
    val btNoPerm: String get() = system.btNoPerm
    val btDisabled: String get() = system.btDisabled
    val btSendSuccessFmt: String get() = system.btSendSuccessFmt
    val btSendFailFmt: String get() = system.btSendFailFmt
    val btRecvSuccess: String get() = system.btRecvSuccess
    val btRecvEmpty: String get() = system.btRecvEmpty
    val btRecvFailFmt: String get() = system.btRecvFailFmt
    val shizukuDiagSummaryFmt: String get() = system.shizukuDiagSummaryFmt
    val shizukuUnsupportedOldApi: String get() = system.shizukuUnsupportedOldApi
    val shizukuPermDenied: String get() = system.shizukuPermDenied
    val shizukuPkgNotFound: String get() = system.shizukuPkgNotFound
    val shareErrInvalidPrefixFmt: String get() = system.shareErrInvalidPrefixFmt
    val shareErrDecodeFail: String get() = system.shareErrDecodeFail
    val shareErrEmptyPlans: String get() = system.shareErrEmptyPlans
    val shareErrBadJson: String get() = system.shareErrBadJson
    val shareErrUploadFmt: String get() = system.shareErrUploadFmt
    val shareErrDownloadFmt: String get() = system.shareErrDownloadFmt
    val shareMdDest: String get() = system.shareMdDest
    val shareMdDates: String get() = system.shareMdDates
    val shareMdTransport: String get() = system.shareMdTransport
    val shareMdLodging: String get() = system.shareMdLodging
    val shareMdMemo: String get() = system.shareMdMemo
    val shareMdTimeline: String get() = system.shareMdTimeline
    val shareMdChecklist: String get() = system.shareMdChecklist
    val shareMdFood: String get() = system.shareMdFood
    val osmApiErrorFmt: String get() = system.osmApiErrorFmt
    val osmNoteCuisineFmt: String get() = system.osmNoteCuisineFmt
    val osmNoteChangingTable: String get() = system.osmNoteChangingTable
    val osmNoteWheelchair: String get() = system.osmNoteWheelchair
    val osmNoteHoursFmt: String get() = system.osmNoteHoursFmt
    val osmNoteDefault: String get() = system.osmNoteDefault
    val wikiNotFound: String get() = system.wikiNotFound
    val wikiFetchFailFmt: String get() = system.wikiFetchFailFmt
    val wikiNoExtract: String get() = system.wikiNoExtract
    val fxErrorFmt: String get() = system.fxErrorFmt
    val weatherHttpErrorFmt: String get() = system.weatherHttpErrorFmt
    val weatherCacheNoteFmt: String get() = system.weatherCacheNoteFmt
    val shioriAiSystemError: String get() = system.shioriAiSystemError
    val shioriAiSummaryOk: String get() = system.shioriAiSummaryOk
    val shioriAiSummaryRefined: String get() = system.shioriAiSummaryRefined
    val apkDownloadFailFmt: String get() = system.apkDownloadFailFmt
    val apkEmptyBodyErr: String get() = system.apkEmptyBodyErr
    val apkSha256MismatchErr: String get() = system.apkSha256MismatchErr
    val apkNoMatchingAssetErr: String get() = system.apkNoMatchingAssetErr
}

