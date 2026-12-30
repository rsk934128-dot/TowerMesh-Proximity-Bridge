package com.example.ui

import com.example.data.AppLanguage

interface UiStrings {
    val navRadar: String
    val navPeers: String
    val navLogs: String
    val navSync: String
    val appSubtitle: String
    val onlineAutoSync: String
    val offlineStoreForward: String
    val sandboxBadge: String
    val sandboxBanner: String
    val scanNow: String
    val scanning: String
    val startBgRadar: String
    val stopBgRadar: String
    val bgRadarRunning: String
    val grantPermissions: String
    val permCardTitle: String
    val permCardDesc: String
    val activeTowerTitle: String
    val noTowerTitle: String
    val noTowerDesc: String
    val trySandboxHint: String
    val statTowers: String
    val statPeers: String
    val statQueuedLogs: String
    val statPendingMsgs: String
    val registeredLabel: String
    val neighborLabel: String
    val simReady: String
    val noSim: String
    val peersTitle: String
    val bleBridgeStart: String
    val bleBridgeStop: String
    val bleEnableBt: String
    val sameTowerBadge: String
    val sameAppBadge: String
    val noPeersTitle: String
    val noPeersDesc: String
    val composerTitle: String
    val messageHint: String
    val targetLabel: String
    val broadcastAll: String
    val sendQueue: String
    val sharePacket: String
    val transportAuto: String
    val transportBle: String
    val transportCell: String
    val transportCloud: String
    val messagesFeedTitle: String
    val noMessagesDesc: String
    val logsTitle: String
    val searchLogsHint: String
    val filterAll: String
    val filterPending: String
    val filterSynced: String
    val filterSandbox: String
    val exportJson: String
    val clearSynced: String
    val noLogsTitle: String
    val noLogsDesc: String
    val towerDetailTitle: String
    val delete: String
    val close: String
    val syncCenterTitle: String
    val syncPipelineTitle: String
    val stageCapture: String
    val stageQueue: String
    val stageSync: String
    val syncNow: String
    val syncing: String
    val autoSyncTitle: String
    val autoSyncDesc: String
    val endpointTitle: String
    val saveEndpoint: String
    val invalidUrl: String
    val endpointSaved: String
    val intervalTitle: String
    val sandboxToggleTitle: String
    val sandboxToggleDesc: String
    val languageTitle: String
    val themeTitle: String
    val themeDark: String
    val themeLight: String
    val themeSystem: String
    val historyTitle: String
    val clearHistory: String
    val noHistoryDesc: String
    val deviceSigLabel: String
    val carrierLabel: String
    val networkLabel: String
    val cellMatchingTitle: String
    val signalCenterTitle: String
    val signalCenterDesc: String
    val sendRingBtn: String
    val sendSosBtn: String
    val sendPingBtn: String
    val testRingBtn: String
    val incomingRingTitle: String
    val incomingSosTitle: String
    val incomingPingTitle: String
    val silenceRing: String
    val replyGotIt: String
    val lanListeningBadge: String
    val myCallerIdLabel: String
    val targetCallerIdHint: String
    val callerIdSaved: String
    val callerIdTitle: String
    val dialSimBtn: String
    val callerIdHardwareNote: String
    val autoRelayTitle: String
    val autoRelayDesc: String
    val hotspotReadyBadge: String
    val lanReadyBadge: String
    val relayRouteLabel: String
    val relayedCountLabel: String
    val bleServiceRunning: String
    val bleAdvertisingLabel: String
    val bleScanningLabel: String
    val bleSameAppCountLabel: String
    val bleSameTowerCountLabel: String
    val navNetOff: String
    val netOffTitle: String
    val netOffSubtitle: String
    val netOffNodeIdLabel: String
    val netOffNodeIdNote: String
    val netOffAlwaysActiveTitle: String
    val netOffAlwaysActiveDesc: String
    val netOffTxLabel: String
    val netOffRxLabel: String
    val netOffRelayLabel: String
    val netOffAirplaneOn: String
    val netOffAirplaneOff: String
    val netOffRadioReady: String
    val netOffRadioMissing: String
    val netOffBatteryLabel: String
    val netOffPowerSaver: String
    val netOffOpenBt: String
    val netOffOpenWifi: String
    val netOffOpenAirplane: String
    val netOffComposerTitle: String
    val netOffMessageHint: String
    val netOffSendPacketBtn: String
    val netOffFilterAll: String
    val netOffFilterTx: String
    val netOffFilterRx: String
    val netOffFilterRelay: String
    val netOffStreamTitle: String
    val netOffStreamEmpty: String
    val netOffRefreshStatus: String
    val netOffPowerReadyHint: String
    val netOffPowerSaveHint: String
    val emergencySectionTitle: String
    val emergencyStateEmergencyOnly: String
    val emergencyStateInService: String
    val emergencyStateOutOfService: String
    val emergencyStatePowerOff: String
    val emergencyStateUnknown: String
    val emergencyDial999Btn: String
    val emergencyBroadcastSosBtn: String
    val emergencyHardwareNote: String
    val multiDeviceRosterTitle: String
    val multiDeviceRosterEmpty: String
    val multiDeviceScanBtn: String
    val gnssTitle: String
    val gnssFixLocked: String
    val gnssSearching: String
    val gnssGpsOff: String
    val gnssPermRequired: String
    val gnssStandby: String
    val gnssVisibleLabel: String
    val gnssUsedInFixLabel: String
    val gnssAvgSignalLabel: String
    val gnssAccuracyLabel: String
    val gnssStartBtn: String
    val gnssStopBtn: String
    val gnssEnableGpsBtn: String
    val gnssShareCoords: String
    val gnssOfflineNote: String
    val signalExcellent: String
    val signalGood: String
    val signalFair: String
    val signalWeak: String
    val analyticsTitle: String
    val analyticsUniqueTowers: String
    val analyticsReadings: String
    val analyticsAvgSignal: String
    val analyticsViewGrouped: String
    val analyticsViewTimeline: String
    val analyticsTrendTitle: String
    val analyticsMin: String
    val analyticsAvg: String
    val analyticsMax: String
    val analyticsNeedMoreSamples: String
    val exportCsv: String
    val copyJson: String
    val copiedToast: String
    val pingAckTitle: String
    val pingAckWaiting: String
    val pingAckConfirmed: String
    val pingAckTimeout: String
    val pingDeviceBtn: String
    val simLockTitle: String
    val simLockSubtitle: String
    val simLockStatusOff: String
    val simLockStatusMatched: String
    val simLockStatusMissing: String
    val simLockStatusMismatch: String
    val simLockStatusHardware: String
    val simLockCurrentSimBtn: String
    val simLockDisableBtn: String
    val simLockOpenSystemBtn: String
    val simLockPinHint: String
    val simLockSavePinBtn: String
    val simLockRemovePinBtn: String
    val simLockUnlockTitle: String
    val simLockUnlockBtn: String
    val simLockWrongPin: String
    val simLockHardwareNote: String
    val singleNodeLockTitle: String
    val singleNodeLockPeerHint: String
    val singleNodeLockOnBtn: String
    val singleNodeLockOffBtn: String
    val singleNodeLockActive: String
    val singleNodeLockNote: String
    val radioTestToggleTitle: String
    val radioTestToggleDesc: String
    val radioTestOnBadge: String
    val radioTestOffBadge: String
    val radioTestRotateIdBtn: String
    val singleNodeMatchedPill: String
    val singleNodeMismatchPill: String
    val imeiLockTitle: String
    val imeiLockInputHint: String
    val imeiLockVerifyHint: String
    val imeiLockBtn: String
    val imeiLockVerifyUnlockBtn: String
    val imeiLockActivePill: String
    val imeiLockInvalidMsg: String
    val imeiLockMismatchMsg: String
    val imeiLockSavedMsg: String
    val imeiLockDialerBtn: String
    val imeiLockNote: String
    val shieldTitle: String
    val shieldLevelStrong: String
    val shieldLevelMedium: String
    val shieldLevelBasic: String
    val shieldLevelCooldown: String
    val shieldLevelTampered: String
    val shieldKeystoreBadge: String
    val shieldAppHmacBadge: String
    val shieldSealValidBadge: String
    val shieldLayer1Sim: String
    val shieldLayer2Imei: String
    val shieldLayer3Node: String
    val shieldLayer4Privacy: String
    val screenPrivacyTitle: String
    val screenPrivacyDesc: String
    val shieldCarrierNote: String
    val imeiTamperedMsg: String
    val imeiCooldownMsg: String
    val imeiAttemptsLeftPrefix: String
    val shieldOfflineMeshBadge: String
    val linkTestTitle: String
    val linkTestSubtitle: String
    val linkMyCodeLabel: String
    val linkCopyBtn: String
    val linkCopiedLabel: String
    val linkShareBtn: String
    val linkPasteHint: String
    val linkVerifyConnectBtn: String
    val linkConnectedPingBtn: String
    val linkConnectedPrefix: String
    val linkInvalidMsg: String
    val linkRunAuditBtn: String
    val linkAuditTimePrefix: String
    val linkCarrierTruthNote: String
    val bridgeTitle: String
    val bridgeSubtitle: String
    val bridgeSimLayerLabel: String
    val bridgeMeshLayerLabel: String
    val bridgeModeDual: String
    val bridgeModeOffline: String
    val bridgeModeSimOnly: String
    val bridgeModeStandby: String
    val bridgeFailoverActivePill: String
    val bridgeFailoverToggleTitle: String
    val bridgeFailoverToggleDesc: String
    val bridgeHonestNote: String
    val bridgeEcoTitle: String
    val bridgeEcoDesc: String
    val bridgeEcoBadge: String
    val remoteLockSendBtn: String
    val remoteUnlockSendBtn: String
    val remoteLockUnlinkBtn: String
    val remoteLockConsentTitle: String
    val remoteLockConsentDesc: String
    val remoteLockActiveBanner: String
    val remoteLockLocalOverrideBtn: String
    val remoteLockBlockedMsg: String
    val remoteLockHonestNote: String
}

private object BanglaStrings : UiStrings {
    override val navRadar = "রাডার"
    override val navPeers = "পিয়ার"
    override val navLogs = "লগ"
    override val navSync = "সিঙ্ক"
    override val appSubtitle = "সেল টাওয়ার প্রক্সিমিটি ও হাইব্রিড মেশ"
    override val onlineAutoSync = "অনলাইন • অটো-সিঙ্ক"
    override val offlineStoreForward = "অফলাইন • স্টোর ও ফরওয়ার্ড"
    override val sandboxBadge = "SANDBOX"
    override val sandboxBanner = "স্যান্ডবক্স টেস্ট মোড চালু আছে — নিচের টেস্ট টাওয়ার ও পিয়ার ডেটা শুধু পরীক্ষার জন্য।"
    override val scanNow = "এখনই স্ক্যান"
    override val scanning = "স্ক্যান হচ্ছে..."
    override val startBgRadar = "ব্যাকগ্রাউন্ড রাডার চালু"
    override val stopBgRadar = "ব্যাকগ্রাউন্ড রাডার বন্ধ"
    override val bgRadarRunning = "Foreground Service সক্রিয় আছে"
    override val grantPermissions = "অনুমতি দিন"
    override val permCardTitle = "টাওয়ার ও ব্লুটুথ স্ক্যানের অনুমতি প্রয়োজন"
    override val permCardDesc = "TelephonyManager থেকে সেল টাওয়ার আইডি (MCC, MNC, LAC, Cell ID) এবং BLE থেকে আশেপাশের ডিভাইস খুঁজতে লোকেশন ও ব্লুটুথ অনুমতি দিন।"
    override val activeTowerTitle = "সক্রিয় সেল টাওয়ার সিগন্যাল"
    override val noTowerTitle = "কোনো সেল টাওয়ার সিগন্যাল পাওয়া যায়নি"
    override val noTowerDesc = "এই ডিভাইসে সেলুলার রেডিও নেই অথবা সিগন্যাল সীমিত। বাস্তব ফোনে সিম না থাকলেও টাওয়ার ডেটা দেখা যাবে।"
    override val trySandboxHint = "টেস্ট করতে স্যান্ডবক্স চালু করুন"
    override val statTowers = "টাওয়ার"
    override val statPeers = "পিয়ার"
    override val statQueuedLogs = "কিউ লগ"
    override val statPendingMsgs = "পেন্ডিং মেসেজ"
    override val registeredLabel = "REGISTERED"
    override val neighborLabel = "NEIGHBOR"
    override val simReady = "SIM সক্রিয়"
    override val noSim = "SIM নেই (রেডিও মোড)"
    override val peersTitle = "কাছাকাছি ডিভাইস ও BLE ব্রিজ"
    override val bleBridgeStart = "BLE ব্রিজ চালু করুন"
    override val bleBridgeStop = "BLE ব্রিজ বন্ধ করুন"
    override val bleEnableBt = "ব্লুটুথ চালু করুন"
    override val sameTowerBadge = "একই টাওয়ার"
    override val sameAppBadge = "CellMesh"
    override val noPeersTitle = "এখনও কোনো পিয়ার পাওয়া যায়নি"
    override val noPeersDesc = "অন্য একটি CellMesh ফোনে BLE ব্রিজ চালু করুন অথবা স্যান্ডবক্স মোডে Cell ID ম্যাচিং পরীক্ষা করুন।"
    override val composerTitle = "Store & Forward মেসেজ পাঠান"
    override val messageHint = "জরুরি স্ট্যাটাস বা সিগন্যাল মেসেজ লিখুন..."
    override val targetLabel = "প্রাপক"
    override val broadcastAll = "সকল পিয়ার (Broadcast)"
    override val sendQueue = "কিউ ও পাঠান"
    override val sharePacket = "শেয়ার"
    override val transportAuto = "হাইব্রিড"
    override val transportBle = "BLE P2P"
    override val transportCell = "Cell ম্যাচ"
    override val transportCloud = "ক্লাউড সিঙ্ক"
    override val messagesFeedTitle = "মেশ মেসেজ কিউ ও ইতিহাস"
    override val noMessagesDesc = "অফলাইনে পাঠানো মেসেজ এখানে Room DB-তে সুরক্ষিত থাকবে।"
    override val logsTitle = "লোকাল সেল টাওয়ার অডিট লগ"
    override val searchLogsHint = "Cell ID, MCC, অপারেটর খুঁজুন..."
    override val filterAll = "সব"
    override val filterPending = "পেন্ডিং"
    override val filterSynced = "সিঙ্কড"
    override val filterSandbox = "স্যান্ডবক্স"
    override val exportJson = "JSON এক্সপোর্ট"
    override val clearSynced = "সিঙ্কড মুছুন"
    override val noLogsTitle = "কোনো টাওয়ার লগ নেই"
    override val noLogsDesc = "রাডার স্ক্যান করলে প্রতিটি সেল টাওয়ারের আইডি ও টাইমস্ট্যাম্প এখানে সংরক্ষিত হবে।"
    override val towerDetailTitle = "টাওয়ার সিগন্যাল বিস্তারিত"
    override val delete = "মুছে ফেলুন"
    override val close = "বন্ধ"
    override val syncCenterTitle = "হাইব্রিড সিঙ্ক ও সেটিংস"
    override val syncPipelineTitle = "Store & Forward পাইপলাইন"
    override val stageCapture = "ক্যাপচার"
    override val stageQueue = "লোকাল কিউ"
    override val stageSync = "ক্লাউড সিঙ্ক"
    override val syncNow = "এখনই সিঙ্ক করুন"
    override val syncing = "সিঙ্ক হচ্ছে..."
    override val autoSyncTitle = "ইন্টারনেট পেলে অটো-সিঙ্ক"
    override val autoSyncDesc = "Wi-Fi বা সিম ডেটা চালু হলে পেন্ডিং লগ ও মেসেজ স্বয়ংক্রিয়ভাবে সার্ভারে পাঠাবে।"
    override val endpointTitle = "সিঙ্ক সার্ভার URL"
    override val saveEndpoint = "সংরক্ষণ"
    override val invalidUrl = "সঠিক https:// বা http:// URL দিন"
    override val endpointSaved = "এন্ডপয়েন্ট সংরক্ষিত হয়েছে"
    override val intervalTitle = "ব্যাকগ্রাউন্ড স্ক্যান বিরতি"
    override val sandboxToggleTitle = "স্যান্ডবক্স টেস্ট মোড"
    override val sandboxToggleDesc = "সিম/রেডিও ছাড়া ডিভাইসে Cell ID ম্যাচিং ও Store-and-Forward পরীক্ষা করতে টেস্ট ডেটা দেখান।"
    override val languageTitle = "ভাষা / Language"
    override val themeTitle = "থিম"
    override val themeDark = "ডার্ক"
    override val themeLight = "লাইট"
    override val themeSystem = "সিস্টেম"
    override val historyTitle = "সিঙ্ক ও নেটওয়ার্ক ইভেন্ট লগ"
    override val clearHistory = "পরিষ্কার"
    override val noHistoryDesc = "অনলাইন/অফলাইন পরিবর্তন ও সিঙ্ক ফলাফল এখানে দেখা যাবে।"
    override val deviceSigLabel = "ডিভাইস সিগনেচার"
    override val carrierLabel = "অপারেটর"
    override val networkLabel = "নেটওয়ার্ক"
    override val cellMatchingTitle = "Cell ID ম্যাচিং ও D2D রিলে"
    override val signalCenterTitle = "যেকোনো নেটওয়ার্কে রিং ও সিগন্যাল"
    override val signalCenterDesc = "BLE, Wi-Fi/Hotspot LAN এবং অনলাইন কিউ ব্যবহার করে অন্য ফোনে রিংটোন ও সিগন্যাল পাঠান।"
    override val sendRingBtn = "রিং পাঠান"
    override val sendSosBtn = "SOS সিগন্যাল"
    override val sendPingBtn = "পিং"
    override val testRingBtn = "নিজের ফোনে রিং টেস্ট করুন"
    override val incomingRingTitle = "ইনকামিং রিং সিগন্যাল!"
    override val incomingSosTitle = "জরুরি SOS সিগন্যাল!"
    override val incomingPingTitle = "মেশ পিং পাওয়া গেছে"
    override val silenceRing = "রিং বন্ধ করুন"
    override val replyGotIt = "পেয়েছি (Ping পাঠান)"
    override val lanListeningBadge = "LAN রিসিভার চালু"
    override val myCallerIdLabel = "আমার ভার্চুয়াল কলার আইডি"
    override val targetCallerIdHint = "টার্গেট কলার আইডি (খালি = সবাই)"
    override val callerIdSaved = "কলার আইডি সংরক্ষিত হয়েছে"
    override val callerIdTitle = "ভার্চুয়াল কলার আইডি (Mesh ID)"
    override val dialSimBtn = "SIM ডায়াল"
    override val callerIdHardwareNote = "অ্যান্ড্রয়েড ও টেলিকম নিয়মে অ্যাপ সরাসরি আসল সিম স্পুফ করতে পারে না; তাই এটি রেডিও IC সিগন্যাল (Cell ID/dBm) পড়ে নিজস্ব ভার্চুয়াল কলার আইডি দিয়ে BLE, LAN ও অনলাইনে যোগাযোগ করে।"
    override val autoRelayTitle = "অটো-রিলে (মেশ ব্রিজ)"
    override val autoRelayDesc = "অন্য কলার আইডির জন্য আসা অফলাইন সিগন্যাল হটস্পট ও BLE দিয়ে স্বয়ংক্রিয়ভাবে ফরওয়ার্ড করবে (সর্বোচ্চ ৩ হপ)।"
    override val hotspotReadyBadge = "HOTSPOT READY"
    override val lanReadyBadge = "LAN READY"
    override val relayRouteLabel = "1. Hotspot/LAN → 2. BLE → 3. Relay Hop"
    override val relayedCountLabel = "রিলে হয়েছে"
    override val bleServiceRunning = "BLE ব্যাকগ্রাউন্ড সার্ভিস চালু"
    override val bleAdvertisingLabel = "বিজ্ঞাপন (Advertising)"
    override val bleScanningLabel = "স্ক্যানিং (Scanning)"
    override val bleSameAppCountLabel = "CellMesh"
    override val bleSameTowerCountLabel = "একই টাওয়ার"
    override val navNetOff = "নেট-অফ"
    override val netOffTitle = "নেট-অফ অ্যাপ-টু-অ্যাপ পার্টিশন"
    override val netOffSubtitle = "সিম বা ইন্টারনেট ছাড়াই একসাথে পাঠানো (TX), গ্রহণ (RX) ও রিলে"
    override val netOffNodeIdLabel = "ভার্চুয়াল নোড আইডি (IMEI-স্টাইল)"
    override val netOffNodeIdNote = "নিরাপত্তা ও অ্যান্ড্রয়েড ১০+ নিয়মের কারণে অ্যাপ আসল হার্ডওয়্যার IMEI বা সিম নেটওয়ার্ক স্পুফ করতে পারে না। তাই ডিভাইসের নিজস্ব ভার্চুয়াল নোড আইডি দিয়ে Hotspot/LAN ও Bluetooth LE-এর মাধ্যমে প্লেন মোডেও (Wi-Fi/BT চালু থাকলে) অ্যাপ-টু-অ্যাপ কাজ করে।"
    override val netOffAlwaysActiveTitle = "অলওয়েজ-এক্টিভ নেট-অফ ট্রান্সসিভার"
    override val netOffAlwaysActiveDesc = "চালু রাখলে BLE স্ক্যান/বিজ্ঞাপন, Hotspot/LAN লিসেনার ও অটো-রিলে একসাথে সক্রিয় থাকবে।"
    override val netOffTxLabel = "TX পাঠানো"
    override val netOffRxLabel = "RX গ্রহণ"
    override val netOffRelayLabel = "রিলে হপ"
    override val netOffAirplaneOn = "এয়ারপ্লেন চালু"
    override val netOffAirplaneOff = "এয়ারপ্লেন বন্ধ"
    override val netOffRadioReady = "অফলাইন রেডিও প্রস্তুত"
    override val netOffRadioMissing = "BT বা Wi-Fi/Hotspot চালু করুন"
    override val netOffBatteryLabel = "ব্যাটারি"
    override val netOffPowerSaver = "পাওয়ার সেভার"
    override val netOffOpenBt = "ব্লুটুথ"
    override val netOffOpenWifi = "Wi-Fi/হটস্পট"
    override val netOffOpenAirplane = "প্লেন মোড"
    override val netOffComposerTitle = "অফলাইন অ্যাপ-টু-অ্যাপ প্যাকেট পাঠান"
    override val netOffMessageHint = "ইন্টারনেট ছাড়াই পাঠানোর মেসেজ লিখুন..."
    override val netOffSendPacketBtn = "নেট-অফ পাঠান"
    override val netOffFilterAll = "সব"
    override val netOffFilterTx = "TX পাঠানো"
    override val netOffFilterRx = "RX গ্রহণ"
    override val netOffFilterRelay = "রিলে"
    override val netOffStreamTitle = "নেট-অফ প্যাকেট স্ট্রিম"
    override val netOffStreamEmpty = "এখনও কোনো অফলাইন TX/RX প্যাকেট নেই।"
    override val netOffRefreshStatus = "স্ট্যাটাস রিফ্রেশ"
    override val netOffPowerReadyHint = "ডিভাইসের শক্তি রিলে ব্রিজ চালানোর জন্য যথেষ্ট।"
    override val netOffPowerSaveHint = "ব্যাটারি কম বা পাওয়ার সেভার চালু — প্রয়োজনে চার্জারে রাখুন।"
    override val emergencySectionTitle = "ইমারজেন্সি সার্ভিস ও মাল্টি-ডিভাইস সনাক্তকরণ"
    override val emergencyStateEmergencyOnly = "শুধু ইমারজেন্সি কল (SIM নেই/সিম বন্ধ)"
    override val emergencyStateInService = "সেলুলার সার্ভিস সক্রিয়"
    override val emergencyStateOutOfService = "সার্ভিসের বাইরে"
    override val emergencyStatePowerOff = "রেডিও বন্ধ (প্লেন মোড)"
    override val emergencyStateUnknown = "স্ট্যাটাস অজানা"
    override val emergencyDial999Btn = "৯৯৯ ডায়াল"
    override val emergencyBroadcastSosBtn = "সব ডিভাইসে SOS"
    override val emergencyHardwareNote = "অ্যান্ড্রয়েড ও টেলিকম নিরাপত্তায় কোনো অ্যাপ OS-এর সিস্টেম ইমারজেন্সি কল (999/911) চ্যানেলে কাস্টম ডেটা বা অ্যাপ-টু-অ্যাপ সিগন্যাল পাঠাতে পারে না। তাই এখানে আসল Emergency ServiceState পড়া হয় এবং Hotspot/LAN ও BLE দিয়ে একাধিক CellMesh ডিভাইস সনাক্ত ও SOS ব্রডকাস্ট করা হয়।"
    override val multiDeviceRosterTitle = "সনাক্তকৃত নেট-অফ ডিভাইসসমূহ"
    override val multiDeviceRosterEmpty = "এখনও একাধিক ডিভাইস পাওয়া যায়নি। অন্য ফোনে CellMesh খুলে একই Hotspot/Wi-Fi বা Bluetooth চালু রাখুন।"
    override val multiDeviceScanBtn = "মাল্টি-ডিভাইস স্ক্যান"
    override val gnssTitle = "জিপিএস ও স্যাটেলাইট চেকার"
    override val gnssFixLocked = "FIX LOCKED"
    override val gnssSearching = "খুঁজছে..."
    override val gnssGpsOff = "GPS বন্ধ"
    override val gnssPermRequired = "অনুমতি প্রয়োজন"
    override val gnssStandby = "স্ট্যান্ডবাই"
    override val gnssVisibleLabel = "দৃশ্যমান স্যাটেলাইট"
    override val gnssUsedInFixLabel = "ফিক্সে ব্যবহৃত"
    override val gnssAvgSignalLabel = "গড় সিগন্যাল"
    override val gnssAccuracyLabel = "সঠিকতা"
    override val gnssStartBtn = "স্যাটেলাইট চেক শুরু"
    override val gnssStopBtn = "বন্ধ করুন"
    override val gnssEnableGpsBtn = "GPS চালু"
    override val gnssShareCoords = "শেয়ার"
    override val gnssOfflineNote = "GPS/GNSS স্যাটেলাইট ইন্টারনেট ও সিম ছাড়াই সরাসরি কাজ করে — দ্রুত লকের জন্য খোলা আকাশের নিচে পরীক্ষা করুন।"
    override val signalExcellent = "চমৎকার"
    override val signalGood = "ভালো"
    override val signalFair = "মাঝারি"
    override val signalWeak = "দুর্বল"
    override val analyticsTitle = "টাওয়ার অ্যানালিটিক্স"
    override val analyticsUniqueTowers = "মোট টাওয়ার"
    override val analyticsReadings = "মোট রিডিং"
    override val analyticsAvgSignal = "গড় সিগন্যাল"
    override val analyticsViewGrouped = "টাওয়ার অনুযায়ী"
    override val analyticsViewTimeline = "সময়ক্রমে"
    override val analyticsTrendTitle = "সিগন্যাল ট্রেন্ড (dBm)"
    override val analyticsMin = "সর্বনিম্ন"
    override val analyticsAvg = "গড়"
    override val analyticsMax = "সর্বোচ্চ"
    override val analyticsNeedMoreSamples = "গ্রাফ পূর্ণ করতে একই টাওয়ারের অন্তত ২টি স্ক্যান প্রয়োজন।"
    override val exportCsv = "CSV"
    override val copyJson = "কপি"
    override val copiedToast = "JSON কপি হয়েছে"
    override val pingAckTitle = "লাইভ পিং ও ডেলিভারি ACK"
    override val pingAckWaiting = "ACK অপেক্ষায়..."
    override val pingAckConfirmed = "ডেলিভারি নিশ্চিত"
    override val pingAckTimeout = "কোনো ACK মেলেনি"
    override val pingDeviceBtn = "Ping"
    override val simLockTitle = "সিম লক ও অপারেটর গার্ড"
    override val simLockSubtitle = "সিম বদল বা অননুমোদিত অপারেটর শনাক্তকরণ ও অ্যাপ PIN সুরক্ষা"
    override val simLockStatusOff = "সিম লক বন্ধ"
    override val simLockStatusMatched = "লক মিলছে ✓"
    override val simLockStatusMissing = "লক করা সিম পাওয়া যায়নি"
    override val simLockStatusMismatch = "সিম/অপারেটর মেলেনি!"
    override val simLockStatusHardware = "হার্ডওয়্যার সিম লক সক্রিয়"
    override val simLockCurrentSimBtn = "বর্তমান সিম লক করুন"
    override val simLockDisableBtn = "লক বন্ধ"
    override val simLockOpenSystemBtn = "Android SIM Lock সেটিংস"
    override val simLockPinHint = "৪–৬ সংখ্যার গার্ড PIN"
    override val simLockSavePinBtn = "PIN সেভ"
    override val simLockRemovePinBtn = "PIN মুছুন"
    override val simLockUnlockTitle = "সিম গার্ড লক"
    override val simLockUnlockBtn = "আনলক"
    override val simLockWrongPin = "ভুল PIN — আবার চেষ্টা করুন"
    override val simLockHardwareNote = "সাধারণ অ্যান্ড্রয়েড অ্যাপ ফিজিক্যাল সিম বা ক্যারিয়ার মডেম লক/আনলক করতে পারে না। হার্ডওয়্যার SIM PIN দিতে উপরের Android সেটিংস ব্যবহার করুন; CellMesh সফটওয়্যার সিম/অপারেটর গার্ড ও PIN লক দেয়।"
    override val singleNodeLockTitle = "সিঙ্গেল নোড আইডি লক (IMEI-স্টাইল)"
    override val singleNodeLockPeerHint = "ঐচ্ছিক সিঙ্গেল পেয়ার Caller ID (যেমন CM-1A2B)"
    override val singleNodeLockOnBtn = "সিঙ্গেল লক চালু"
    override val singleNodeLockOffBtn = "আনলক"
    override val singleNodeLockActive = "সিঙ্গেল লক সক্রিয় ✓"
    override val singleNodeLockNote = "Android ১০+ এ হার্ডওয়্যার IMEI পড়া বা লক করা যায় না। এটি শুধু আপনার একক ১৫-ডিজিটের সফটওয়্যার নোড আইডি (99-...) ও ঐচ্ছিক ১-টু-১ পেয়ারে সিগন্যাল সীমাবদ্ধ রাখে (SOS নিরাপত্তার জন্য সবসময় চালু থাকে)।"
    override val radioTestToggleTitle = "রেডিও নেটওয়ার্ক টেস্ট (ভার্চুয়াল মোড)"
    override val radioTestToggleDesc = "চালু করলে টেস্ট টাওয়ার ও আলাদা ভার্চুয়াল নোড আইডি (99-...) সক্রিয় হবে।"
    override val radioTestOnBadge = "TEST MODE"
    override val radioTestOffBadge = "LIVE"
    override val radioTestRotateIdBtn = "নতুন ভার্চুয়াল ID"
    override val singleNodeMatchedPill = "আইডি মিলছে ✓"
    override val singleNodeMismatchPill = "আইডি মেলেনি!"
    override val imeiLockTitle = "ম্যানুয়াল IMEI লক (১৫ ডিজিট)"
    override val imeiLockInputHint = "আপনার ১৫-ডিজিটের IMEI লিখুন"
    override val imeiLockVerifyHint = "আনলক করতে লক করা IMEI লিখুন"
    override val imeiLockBtn = "IMEI লক করুন"
    override val imeiLockVerifyUnlockBtn = "যাচাই / আনলক"
    override val imeiLockActivePill = "IMEI লকড ✓"
    override val imeiLockInvalidMsg = "সঠিক ১৫-ডিজিটের IMEI দিন (Luhn চেক ব্যর্থ)"
    override val imeiLockMismatchMsg = "IMEI মেলেনি!"
    override val imeiLockSavedMsg = "IMEI হ্যাশ করে নিরাপদে লক হয়েছে ✓"
    override val imeiLockDialerBtn = "*#06#"
    override val imeiLockNote = "অ্যাপ নিজে থেকে IMEI পড়ে না বা বাইরে পাঠায় না। আপনার দেওয়া ১৫-ডিজিটের IMEI Luhn চেক করে শুধু শেষ ৪ ডিজিট ও এনক্রিপ্টেড হ্যাশ ফোনে লোকালি লক রাখা হয়।"
    override val shieldTitle = "৪-লেয়ার IMEI সিকিউরিটি শিল্ড"
    override val shieldLevelStrong = "শক্তিশালী"
    override val shieldLevelMedium = "মাঝারি"
    override val shieldLevelBasic = "সাধারণ"
    override val shieldLevelCooldown = "লকআউট কুলডাউন"
    override val shieldLevelTampered = "সতর্কতা: ডেটা পরিবর্তিত!"
    override val shieldKeystoreBadge = "KEYSTORE HMAC"
    override val shieldAppHmacBadge = "APP HMAC"
    override val shieldSealValidBadge = "SEAL VALID ✓"
    override val shieldLayer1Sim = "লেয়ার ১: সিম / অপারেটর গার্ড (MCC-MNC)"
    override val shieldLayer2Imei = "লেয়ার ২: ১৫-ডিজিট IMEI লক (Keystore HMAC)"
    override val shieldLayer3Node = "লেয়ার ৩: সিঙ্গেল নোড আইডি সিল (99-...)"
    override val shieldLayer4Privacy = "লেয়ার ৪: স্ক্রিনশট/রেকর্ডিং সুরক্ষা (FLAG_SECURE)"
    override val screenPrivacyTitle = "স্ক্রিনশট ও রেকর্ডিং সুরক্ষা"
    override val screenPrivacyDesc = "চালু করলে অন্য অ্যাপ বা স্ক্রিনশট এই অ্যাপের ডেটা ক্যাপচার করতে পারবে না।"
    override val shieldCarrierNote = "সিম কোম্পানির নেটওয়ার্ক-সাইড IMEI ব্ল্যাকলিস্ট শুধু টেলিকম অপারেটর ও Android OS নিয়ন্ত্রণ করে। এই ৪টি লেয়ার CellMesh অ্যাপের ডেটা ও আনলক নিরাপত্তা হার্ডওয়্যার Keystore HMAC ও অ্যান্টি-ব্রুটফোর্স কুলডাউন দিয়ে শক্তিশালী করে।"
    override val imeiTamperedMsg = "সিকিউরিটি সিল মেলেনি — বাইরের পরিবর্তন শনাক্ত হয়েছে!"
    override val imeiCooldownMsg = "অনেকবার ভুল চেষ্টা হয়েছে। অপেক্ষা করুন:"
    override val imeiAttemptsLeftPrefix = "IMEI মেলেনি! বাকি চেষ্টা:"
    override val shieldOfflineMeshBadge = "অফলাইন ক্যারিয়ার-মুক্ত মেস ✓"
    override val linkTestTitle = "লিংক ও ক্যারিয়ার প্রাইভেসি টেস্ট"
    override val linkTestSubtitle = "IMEI ছাড়াই ২টি ফোন লিংক করে Ping ও প্রাইভেসি যাচাই করুন"
    override val linkMyCodeLabel = "আমার লিংক কোড (IMEI মুক্ত)"
    override val linkCopyBtn = "লিংক কপি"
    override val linkCopiedLabel = "কপি হয়েছে ✓"
    override val linkShareBtn = "শেয়ার"
    override val linkPasteHint = "অন্য ফোনের cellmesh://pair?... লিংক পেস্ট করুন"
    override val linkVerifyConnectBtn = "যাচাই ও লিংক"
    override val linkConnectedPingBtn = "Ping টেস্ট"
    override val linkConnectedPrefix = "লিংকড পিয়ার:"
    override val linkInvalidMsg = "অবৈধ বা পরিবর্তিত লিংক কোড!"
    override val linkRunAuditBtn = "ক্যারিয়ার প্রাইভেসি অডিট চালান"
    override val linkAuditTimePrefix = "সর্বশেষ টেস্ট:"
    override val linkCarrierTruthNote = "সিম কোম্পানি শুধু ফোনের হার্ডওয়্যার মডেম দেখে — CellMesh-এর IMEI হ্যাশ, ভার্চুয়াল Node ID (99-...) বা লিংক কোড কখনোই ক্যারিয়ারের কাছে যায় না। দুইটি ফোনে লিংক শেয়ার করে Ping টেস্ট করলে সরাসরি অফলাইন সিগনেচার কাজ করছে কিনা দেখা যাবে।"
    override val bridgeTitle = "সিম-সমান্তরাল ব্রিজ লেয়ার"
    override val bridgeSubtitle = "ফিজিক্যাল সিমের পাশাপাশি আলাদা অফলাইন কানেকশন লেয়ার"
    override val bridgeSimLayerLabel = "সিম / সেলুলার"
    override val bridgeMeshLayerLabel = "CellMesh ব্রিজ"
    override val bridgeModeDual = "DUAL BRIDGE"
    override val bridgeModeOffline = "OFFLINE BRIDGE"
    override val bridgeModeSimOnly = "SIM / CLOUD"
    override val bridgeModeStandby = "STANDBY"
    override val bridgeFailoverActivePill = "সিম নেই/সীমিত — অটো-ফেইলওভার ব্রিজ সক্রিয় ✓"
    override val bridgeFailoverToggleTitle = "অটো-ফেইলওভার ব্রিজ"
    override val bridgeFailoverToggleDesc = "সিম বা নেটওয়ার্ক বন্ধ হলে স্বয়ংক্রিয়ভাবে Hotspot/LAN ও BLE লেয়ারে সুইচ করবে।"
    override val bridgeHonestNote = "Android অ্যাপ সরাসরি সিম কার্ড বা মডেম ফার্মওয়্যারের ভেতরে যুক্ত হতে পারে না; তাই এটি সিমের পাশাপাশি একটি আলাদা অ্যাপ-লেভেল প্যারালাল ব্রিজ লেয়ার হিসেবে কাজ করে।"
    override val bridgeEcoTitle = "ইকো রেডিও ও লো-RAM মোড"
    override val bridgeEcoDesc = "হ্যান্ডশেক স্ট্যাটাস ক্যাশ করে ব্যাকগ্রাউন্ড পিং/স্ক্যান ৩০ সেকেন্ডে নামিয়ে RAM ও রেডিও IC-এর চাপ কমায়।"
    override val bridgeEcoBadge = "ECO 30s"
    override val remoteLockSendBtn = "পিয়ারে লক"
    override val remoteUnlockSendBtn = "আনলক পাঠান"
    override val remoteLockUnlinkBtn = "আনলিংক"
    override val remoteLockConsentTitle = "পেয়ার্ড ডিভাইস থেকে পরিবর্তন লক"
    override val remoteLockConsentDesc = "চালু রাখলে শুধু লিংক করা ডিভাইসটি LAN/Hotspot-এ এই অ্যাপের সেটিংস পরিবর্তন লক/আনলক করতে পারবে।"
    override val remoteLockActiveBanner = "পরিবর্তন লক সক্রিয় — পেয়ার্ড ডিভাইস থেকে লক করা হয়েছে"
    override val remoteLockLocalOverrideBtn = "লোকালি আনলক"
    override val remoteLockBlockedMsg = "পেয়ার্ড ডিভাইসের লক চালু থাকায় এই পরিবর্তনটি ব্লক করা হয়েছে!"
    override val remoteLockHonestNote = "এটি শুধু উভয়ের সম্মতিতে CellMesh অ্যাপের ভেতরের সেটিংস (Caller ID, সিম লক, নোড আইডি) লক/আনলক করে; অন্য ফোনের Android সিস্টেম, হার্ডওয়্যার IMEI বা সিম কার্ড লক করে না।"
}

private object EnglishStrings : UiStrings {
    override val navRadar = "Radar"
    override val navPeers = "Peers"
    override val navLogs = "Logs"
    override val navSync = "Sync"
    override val appSubtitle = "Cell Tower Proximity & Hybrid Mesh"
    override val onlineAutoSync = "Online • Auto-Sync"
    override val offlineStoreForward = "Offline • Store & Forward"
    override val sandboxBadge = "SANDBOX"
    override val sandboxBanner = "Sandbox Test Mode is active — sample tower and peer records are clearly tagged for testing."
    override val scanNow = "Scan Now"
    override val scanning = "Scanning..."
    override val startBgRadar = "Start Background Radar"
    override val stopBgRadar = "Stop Background Radar"
    override val bgRadarRunning = "Foreground Service active"
    override val grantPermissions = "Grant Permissions"
    override val permCardTitle = "Location & Bluetooth Permissions Needed"
    override val permCardDesc = "Allow Location (for TelephonyManager Cell ID telemetry) and Bluetooth LE (for nearby peer discovery) to run live proximity scans."
    override val activeTowerTitle = "Active Cell Tower Telemetry"
    override val noTowerTitle = "No Cell Tower Signal Detected"
    override val noTowerDesc = "This device or emulator returned no cell info. Physical phones can read nearby tower IDs even without a SIM card."
    override val trySandboxHint = "Enable Sandbox to Test"
    override val statTowers = "Towers"
    override val statPeers = "Peers"
    override val statQueuedLogs = "Queued Logs"
    override val statPendingMsgs = "Pending Msgs"
    override val registeredLabel = "REGISTERED"
    override val neighborLabel = "NEIGHBOR"
    override val simReady = "SIM Ready"
    override val noSim = "No SIM (Radio Mode)"
    override val peersTitle = "Nearby Devices & BLE Bridge"
    override val bleBridgeStart = "Start BLE Bridge"
    override val bleBridgeStop = "Stop BLE Bridge"
    override val bleEnableBt = "Turn On Bluetooth"
    override val sameTowerBadge = "Same Tower"
    override val sameAppBadge = "CellMesh"
    override val noPeersTitle = "No Nearby Peers Found Yet"
    override val noPeersDesc = "Start the BLE bridge on another CellMesh phone or enable Sandbox Mode to test Cell ID matching."
    override val composerTitle = "Send Store & Forward Packet"
    override val messageHint = "Write an emergency status or mesh message..."
    override val targetLabel = "Recipient"
    override val broadcastAll = "All Peers (Broadcast)"
    override val sendQueue = "Queue & Send"
    override val sharePacket = "Share"
    override val transportAuto = "Hybrid"
    override val transportBle = "BLE P2P"
    override val transportCell = "Cell Match"
    override val transportCloud = "Cloud Sync"
    override val messagesFeedTitle = "Mesh Message Queue & Feed"
    override val noMessagesDesc = "Offline messages stay safely queued in Room DB until relayed or synced."
    override val logsTitle = "Local Cell Tower Audit Log"
    override val searchLogsHint = "Search Cell ID, MCC, operator..."
    override val filterAll = "All"
    override val filterPending = "Pending"
    override val filterSynced = "Synced"
    override val filterSandbox = "Sandbox"
    override val exportJson = "Export JSON"
    override val clearSynced = "Clear Synced"
    override val noLogsTitle = "No Tower Logs Yet"
    override val noLogsDesc = "Tap Scan Now on the Radar tab to record cell tower telemetry locally."
    override val towerDetailTitle = "Tower Telemetry Details"
    override val delete = "Delete"
    override val close = "Close"
    override val syncCenterTitle = "Hybrid Sync & Settings"
    override val syncPipelineTitle = "Store & Forward Pipeline"
    override val stageCapture = "Capture"
    override val stageQueue = "Local Queue"
    override val stageSync = "Cloud Sync"
    override val syncNow = "Sync Now"
    override val syncing = "Syncing..."
    override val autoSyncTitle = "Auto-Sync on Reconnect"
    override val autoSyncDesc = "Automatically uploads queued logs and messages whenever Wi-Fi or SIM data returns."
    override val endpointTitle = "Sync Server URL"
    override val saveEndpoint = "Save"
    override val invalidUrl = "Enter a valid https:// or http:// URL"
    override val endpointSaved = "Endpoint saved"
    override val intervalTitle = "Background Scan Interval"
    override val sandboxToggleTitle = "Sandbox Test Mode"
    override val sandboxToggleDesc = "Show labeled test towers & peers to try Cell ID matching and Store-and-Forward without a SIM."
    override val languageTitle = "Language / ভাষা"
    override val themeTitle = "Theme"
    override val themeDark = "Dark"
    override val themeLight = "Light"
    override val themeSystem = "System"
    override val historyTitle = "Sync & Network Event Log"
    override val clearHistory = "Clear"
    override val noHistoryDesc = "Online/offline transitions and HTTP sync results appear here."
    override val deviceSigLabel = "Device Signature"
    override val carrierLabel = "Carrier"
    override val networkLabel = "Network"
    override val cellMatchingTitle = "Cell ID Matching & D2D Relay"
    override val signalCenterTitle = "Any-Network Ring & Signal"
    override val signalCenterDesc = "Send a ringtone alert or SOS ping simultaneously via BLE, Wi-Fi/Hotspot LAN, and hybrid sync queue."
    override val sendRingBtn = "Send Ring"
    override val sendSosBtn = "SOS Alert"
    override val sendPingBtn = "Ping"
    override val testRingBtn = "Test Ringtone Alert"
    override val incomingRingTitle = "Incoming Ring Signal!"
    override val incomingSosTitle = "Emergency SOS Signal!"
    override val incomingPingTitle = "Mesh Ping Received"
    override val silenceRing = "Silence Ring"
    override val replyGotIt = "Got It (Send Ping)"
    override val lanListeningBadge = "LAN Listener Active"
    override val myCallerIdLabel = "My Virtual Caller ID"
    override val targetCallerIdHint = "Target Caller ID (blank = Broadcast)"
    override val callerIdSaved = "Caller ID saved"
    override val callerIdTitle = "Virtual Caller ID (Mesh ID)"
    override val dialSimBtn = "Dial SIM"
    override val callerIdHardwareNote = "Android hardware cannot spoof a physical SIM or carrier radio; the app reads cellular IC telemetry (Cell ID/dBm) and routes rings using its own Virtual Caller ID over BLE, LAN, and online sync."
    override val autoRelayTitle = "Auto-Relay (Mesh Bridge)"
    override val autoRelayDesc = "Automatically forwards Net-Off packets targeted at another Caller ID over Hotspot & BLE (max 3 hops)."
    override val hotspotReadyBadge = "HOTSPOT READY"
    override val lanReadyBadge = "LAN READY"
    override val relayRouteLabel = "1. Hotspot/LAN → 2. BLE → 3. Relay Hop"
    override val relayedCountLabel = "Relayed"
    override val bleServiceRunning = "BLE Foreground Service active"
    override val bleAdvertisingLabel = "Advertising"
    override val bleScanningLabel = "Scanning"
    override val bleSameAppCountLabel = "CellMesh"
    override val bleSameTowerCountLabel = "Same Tower"
    override val navNetOff = "Net-Off"
    override val netOffTitle = "Net-Off App-to-App Partition"
    override val netOffSubtitle = "Simultaneous offline send (TX), receive (RX) & relay without SIM or internet"
    override val netOffNodeIdLabel = "Virtual Node ID (IMEI-style)"
    override val netOffNodeIdNote = "Android 10+ blocks reading hardware IMEI or spoofing real carrier SIM networks. This partition uses a software Virtual Node ID with real Hotspot/LAN and Bluetooth LE radios for zero-SIM App-to-App communication (works in Airplane Mode once BT/Wi-Fi is turned back on)."
    override val netOffAlwaysActiveTitle = "Always-Active Net-Off Transceiver"
    override val netOffAlwaysActiveDesc = "Keeps BLE advertising/scanning, Hotspot/LAN UDP listener, and auto-relay running together."
    override val netOffTxLabel = "TX Sent"
    override val netOffRxLabel = "RX Recv"
    override val netOffRelayLabel = "Relay"
    override val netOffAirplaneOn = "Airplane ON"
    override val netOffAirplaneOff = "Airplane OFF"
    override val netOffRadioReady = "Offline Radio Ready"
    override val netOffRadioMissing = "Enable BT or Wi-Fi/Hotspot"
    override val netOffBatteryLabel = "Battery"
    override val netOffPowerSaver = "Power Saver"
    override val netOffOpenBt = "Bluetooth"
    override val netOffOpenWifi = "Wi-Fi/Hotspot"
    override val netOffOpenAirplane = "Airplane"
    override val netOffComposerTitle = "Send Offline App-to-App Packet"
    override val netOffMessageHint = "Write a zero-internet packet message..."
    override val netOffSendPacketBtn = "Send Net-Off"
    override val netOffFilterAll = "All"
    override val netOffFilterTx = "TX Sent"
    override val netOffFilterRx = "RX Recv"
    override val netOffFilterRelay = "Relay"
    override val netOffStreamTitle = "Net-Off Packet Stream"
    override val netOffStreamEmpty = "No offline TX/RX packets yet."
    override val netOffRefreshStatus = "Refresh Status"
    override val netOffPowerReadyHint = "Device power is healthy for continuous relay bridging."
    override val netOffPowerSaveHint = "Battery is low or Power Saver is active — plug in for continuous relay."
    override val emergencySectionTitle = "Emergency Service & Multi-Device Detection"
    override val emergencyStateEmergencyOnly = "EMERGENCY ONLY (No SIM / Limited)"
    override val emergencyStateInService = "Cellular In Service"
    override val emergencyStateOutOfService = "Out of Service"
    override val emergencyStatePowerOff = "Radio Off (Airplane Mode)"
    override val emergencyStateUnknown = "State Unknown"
    override val emergencyDial999Btn = "Dial 999"
    override val emergencyBroadcastSosBtn = "SOS All Devices"
    override val emergencyHardwareNote = "Android does not allow apps to inject custom packets into OS emergency calls (999/911). CellMesh reads real TelephonyManager ServiceState for awareness and detects multiple offline devices over Hotspot/LAN and BLE radios."
    override val multiDeviceRosterTitle = "Detected Net-Off Devices"
    override val multiDeviceRosterEmpty = "No multiple peers detected yet. Open CellMesh on another phone with the same Hotspot/Wi-Fi or Bluetooth enabled."
    override val multiDeviceScanBtn = "Scan Devices"
    override val gnssTitle = "GPS & Satellite Checker"
    override val gnssFixLocked = "FIX LOCKED"
    override val gnssSearching = "SEARCHING"
    override val gnssGpsOff = "GPS OFF"
    override val gnssPermRequired = "PERM NEEDED"
    override val gnssStandby = "STANDBY"
    override val gnssVisibleLabel = "Visible Sats"
    override val gnssUsedInFixLabel = "Used in Fix"
    override val gnssAvgSignalLabel = "Avg Signal"
    override val gnssAccuracyLabel = "Accuracy"
    override val gnssStartBtn = "Check Satellites"
    override val gnssStopBtn = "Stop Check"
    override val gnssEnableGpsBtn = "Enable GPS"
    override val gnssShareCoords = "Share"
    override val gnssOfflineNote = "GPS/GNSS satellites work offline with zero SIM and zero internet — test outdoors with a clear sky view for fastest lock."
    override val signalExcellent = "EXCELLENT"
    override val signalGood = "GOOD"
    override val signalFair = "FAIR"
    override val signalWeak = "WEAK"
    override val analyticsTitle = "Tower Analytics"
    override val analyticsUniqueTowers = "Towers"
    override val analyticsReadings = "Readings"
    override val analyticsAvgSignal = "Avg Signal"
    override val analyticsViewGrouped = "By Tower"
    override val analyticsViewTimeline = "Timeline"
    override val analyticsTrendTitle = "Signal Trend (dBm)"
    override val analyticsMin = "Min"
    override val analyticsAvg = "Avg"
    override val analyticsMax = "Max"
    override val analyticsNeedMoreSamples = "Scan this tower at least twice to draw a signal line."
    override val exportCsv = "CSV"
    override val copyJson = "Copy"
    override val copiedToast = "JSON copied"
    override val pingAckTitle = "Live Ping & Delivery ACK"
    override val pingAckWaiting = "Waiting for ACK..."
    override val pingAckConfirmed = "ACK Confirmed"
    override val pingAckTimeout = "Timed out (no ACK)"
    override val pingDeviceBtn = "Ping"
    override val simLockTitle = "SIM Lock & Operator Guard"
    override val simLockSubtitle = "Detect SIM/operator changes and protect CellMesh with a PIN"
    override val simLockStatusOff = "SIM Lock Off"
    override val simLockStatusMatched = "Locked • Matched ✓"
    override val simLockStatusMissing = "Locked SIM Missing"
    override val simLockStatusMismatch = "SIM / Operator Mismatch!"
    override val simLockStatusHardware = "Hardware SIM Lock Active"
    override val simLockCurrentSimBtn = "Lock Current SIM"
    override val simLockDisableBtn = "Disable Lock"
    override val simLockOpenSystemBtn = "Android SIM Lock Settings"
    override val simLockPinHint = "4–6 digit guard PIN"
    override val simLockSavePinBtn = "Save PIN"
    override val simLockRemovePinBtn = "Remove PIN"
    override val simLockUnlockTitle = "SIM Guard Locked"
    override val simLockUnlockBtn = "Unlock"
    override val simLockWrongPin = "Incorrect PIN — try again"
    override val simLockHardwareNote = "Regular Android apps cannot lock/unlock physical SIM cards or carrier modems. Use Android Settings above for hardware SIM PIN lock; CellMesh provides software SIM/operator binding and swap-guard PIN protection."
    override val singleNodeLockTitle = "Single Node ID Lock (IMEI-Style)"
    override val singleNodeLockPeerHint = "Optional single paired Caller ID (e.g. CM-1A2B)"
    override val singleNodeLockOnBtn = "Enable Single Lock"
    override val singleNodeLockOffBtn = "Unlock"
    override val singleNodeLockActive = "Single Lock Active ✓"
    override val singleNodeLockNote = "Android 10+ blocks apps from reading or locking hardware IMEI. This binds CellMesh to one private 15-digit software Node ID (99-...) and an optional 1-to-1 peer (SOS always bypasses for safety)."
    override val radioTestToggleTitle = "Radio Network Test (Virtual Mode)"
    override val radioTestToggleDesc = "Enable labeled test towers and a separate virtual 99-... Node ID."
    override val radioTestOnBadge = "TEST MODE"
    override val radioTestOffBadge = "LIVE"
    override val radioTestRotateIdBtn = "Rotate Virtual ID"
    override val singleNodeMatchedPill = "ID Matched ✓"
    override val singleNodeMismatchPill = "ID Mismatch!"
    override val imeiLockTitle = "Manual IMEI Lock (15-Digit)"
    override val imeiLockInputHint = "Enter 15-digit IMEI to lock"
    override val imeiLockVerifyHint = "Re-enter locked IMEI to unlock"
    override val imeiLockBtn = "Lock IMEI"
    override val imeiLockVerifyUnlockBtn = "Verify & Unlock"
    override val imeiLockActivePill = "IMEI Locked ✓"
    override val imeiLockInvalidMsg = "Enter a valid 15-digit IMEI (Luhn check failed)"
    override val imeiLockMismatchMsg = "IMEI does not match!"
    override val imeiLockSavedMsg = "IMEI hashed & locked locally ✓"
    override val imeiLockDialerBtn = "*#06#"
    override val imeiLockNote = "CellMesh never reads or transmits your IMEI. Your entered 15-digit IMEI is Luhn-verified and stored locally only as a salted SHA-256 hash plus the last 4 digits."
    override val shieldTitle = "4-Layer IMEI Security Shield"
    override val shieldLevelStrong = "STRONG"
    override val shieldLevelMedium = "MEDIUM"
    override val shieldLevelBasic = "BASIC"
    override val shieldLevelCooldown = "COOLDOWN"
    override val shieldLevelTampered = "TAMPER ALERT!"
    override val shieldKeystoreBadge = "KEYSTORE HMAC"
    override val shieldAppHmacBadge = "APP HMAC"
    override val shieldSealValidBadge = "SEAL VALID ✓"
    override val shieldLayer1Sim = "Layer 1: SIM / Operator Guard (MCC-MNC)"
    override val shieldLayer2Imei = "Layer 2: 15-Digit IMEI Lock (Keystore HMAC)"
    override val shieldLayer3Node = "Layer 3: Single Node ID Seal (99-...)"
    override val shieldLayer4Privacy = "Layer 4: Screen Capture Shield (FLAG_SECURE)"
    override val screenPrivacyTitle = "Screenshot & Recording Shield"
    override val screenPrivacyDesc = "Blocks screenshots and screen capture over CellMesh screens."
    override val shieldCarrierNote = "Carrier network IMEI blacklists are controlled solely by telecom operators and the OS. These 4 layers strongly harden CellMesh locally with Android Keystore HMAC, a tamper seal, and brute-force lockout."
    override val imeiTamperedMsg = "Integrity seal mismatch — external tampering detected!"
    override val imeiCooldownMsg = "Too many failed attempts. Wait:"
    override val imeiAttemptsLeftPrefix = "IMEI mismatch! Attempts left:"
    override val shieldOfflineMeshBadge = "Offline Carrier-Free Mesh ✓"
    override val linkTestTitle = "Link & Carrier Privacy Test"
    override val linkTestSubtitle = "Link 2 phones without exposing IMEI, run Ping & privacy audit"
    override val linkMyCodeLabel = "My Shareable Link (Zero IMEI)"
    override val linkCopyBtn = "Copy Link"
    override val linkCopiedLabel = "Copied ✓"
    override val linkShareBtn = "Share"
    override val linkPasteHint = "Paste peer's cellmesh://pair?... link"
    override val linkVerifyConnectBtn = "Verify & Link"
    override val linkConnectedPingBtn = "Ping Test"
    override val linkConnectedPrefix = "Linked Peer:"
    override val linkInvalidMsg = "Invalid or tampered pairing link!"
    override val linkRunAuditBtn = "Run Carrier Privacy Audit"
    override val linkAuditTimePrefix = "Last check:"
    override val linkCarrierTruthNote = "Carriers only see your phone's modem hardware — CellMesh's IMEI hash, virtual 99-... Node ID, and link codes are never sent over cellular. Link two phones to verify live signed offline Ping/ACK."
    override val bridgeTitle = "SIM-Parallel Bridge Layer"
    override val bridgeSubtitle = "Separate connection layer running alongside your SIM"
    override val bridgeSimLayerLabel = "SIM / Cellular"
    override val bridgeMeshLayerLabel = "CellMesh Layer"
    override val bridgeModeDual = "DUAL BRIDGE"
    override val bridgeModeOffline = "OFFLINE BRIDGE"
    override val bridgeModeSimOnly = "SIM / CLOUD"
    override val bridgeModeStandby = "STANDBY"
    override val bridgeFailoverActivePill = "SIM absent/restricted — Auto-Failover Bridge active ✓"
    override val bridgeFailoverToggleTitle = "Auto-Failover Bridge"
    override val bridgeFailoverToggleDesc = "Automatically routes via Hotspot/LAN & BLE when SIM or cellular drops."
    override val bridgeHonestNote = "Android keeps SIM card and modem firmware isolated, so this operates as a separate application-level parallel bridge layer right alongside your SIM."
    override val bridgeEcoTitle = "Eco Radio & Low-RAM Mode"
    override val bridgeEcoDesc = "Caches connection state and throttles background wakeups to 30s to ease RAM and RF IC load."
    override val bridgeEcoBadge = "ECO 30s"
    override val remoteLockSendBtn = "Lock Peer"
    override val remoteUnlockSendBtn = "Send Unlock"
    override val remoteLockUnlinkBtn = "Unlink"
    override val remoteLockConsentTitle = "Allow Paired Device Change Lock"
    override val remoteLockConsentDesc = "Lets your linked peer lock/unlock in-app CellMesh changes over signed Hotspot/LAN packets."
    override val remoteLockActiveBanner = "Change Lock Active — Locked by paired device"
    override val remoteLockLocalOverrideBtn = "Local Unlock"
    override val remoteLockBlockedMsg = "Blocked: paired device change lock is active!"
    override val remoteLockHonestNote = "Only locks/unlocks settings inside CellMesh between mutually paired devices over Hotspot/LAN — never locks another phone's OS, hardware IMEI, or physical SIM."
}

fun stringsFor(language: AppLanguage): UiStrings =
    if (language == AppLanguage.BN) BanglaStrings else EnglishStrings
