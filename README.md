<div align="center">

<img src="docs/images/app_icon.jpg" alt="CellMesh App Icon" width="112" style="border-radius: 24px;" />

# CellMesh

**সেল টাওয়ার প্রক্সিমিটি রাডার, অফলাইন (Net-Off) অ্যাপ-টু-অ্যাপ মেশ ও হাইব্রিড Store-and-Forward**  
*Cell Tower Proximity Radar, Offline App-to-App Mesh & Hybrid Store-and-Forward for Android*

![Platform](https://img.shields.io/badge/Platform-Android%20(API%2024%2B)-10B981?style=flat-square&logo=android)
![Language](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-06B6D4?style=flat-square&logo=kotlin)
![UI](https://img.shields.io/badge/UI-Material%203-0EA5E9?style=flat-square)
![Database](https://img.shields.io/badge/Storage-Room%20DB%20v2%20(WAL)-F59E0B?style=flat-square)
![Transport](https://img.shields.io/badge/Offline-Hotspot%20%E2%80%A2%20BLE%20P2P-10B981?style=flat-square)
![Language Support](https://img.shields.io/badge/Language-%E0%A6%AC%E0%A6%BE%E0%A6%82%E0%A6%B2%E0%A6%BE%20%7C%20English-6366F1?style=flat-square)

<br/>

<img src="docs/images/hero_banner.jpg" alt="CellMesh Hero Banner" width="100%" />

</div>

---

## পরিচিতি (Overview)

**CellMesh** হলো একটি আধুনিক **Android (Kotlin + Jetpack Compose + Material 3)** অ্যাপ, যা মোবাইলের আসল রেডিও সেন্সর (`TelephonyManager`, `Bluetooth LE`, এবং `Wi-Fi / Mobile Hotspot LAN`) ব্যবহার করে ইন্টারনেট ছাড়াই (**Net-Off**) কাছাকাছি ডিভাইস সনাক্ত, রিং/SOS সিগন্যাল বিনিময় এবং সেল টাওয়ার টেলিমেট্রি সংরক্ষণ করে। ইন্টারনেট ফিরে এলে সংরক্ষিত সকল লগ ও মেসেজ স্বয়ংক্রিয়ভাবে সার্ভারে **Store-and-Forward** পদ্ধতিতে সিঙ্ক হয়।

*CellMesh combines read-only cellular tower telemetry, continuous Bluetooth LE peer discovery, zero-internet Hotspot/LAN multi-hop relaying, and transactional Room DB Store-and-Forward synchronization in a bilingual (`বাংলা` / `English`) Material 3 interface.*

---

## প্রধান ফিচারসমূহ (Key Features)

| ট্যাব / মডিউল | বাংলা বিবরণ | English Summary |
| :--- | :--- | :--- |
| **রাডার (Radar)** | আসল `TelephonyManager` দিয়ে আশেপাশের LTE / 5G NR / GSM / WCDMA সেল টাওয়ার স্ক্যান (`MCC`, `MNC`, `LAC/TAC`, `Cell ID`, `PCI`, `dBm`), লাইভ রাডার অ্যানিমেশন ও `RadarForegroundService` ব্যাকগ্রাউন্ড লগিং। | Live cell tower radar canvas, SIM/radio status, fresh modem scan (`requestCellInfoUpdate`), and persistent background logging service. |
| **পিয়ার (Peers)** | ডেডিকেটেড `BleMeshForegroundService` (`connectedDevice` ফোরগ্রাউন্ড সার্ভিস) দিয়ে BLE বিজ্ঞাপন ও স্ক্যানিং, একই টাওয়ার (`Cell ID`) ম্যাচিং এবং Store-and-Forward মেসেজ কম্পোজার। | Background Bluetooth LE advertising/scanning service, same-tower peer correlation, live scanning/advertising chips, and P2P queue composer. |
| **নেট-অফ (Net-Off)** | সিম বা ইন্টারনেট ছাড়াই একসাথে **TX (পাঠানো), RX (গ্রহণ) ও রিলে** করার আলাদা পার্টিশন। এতে রয়েছে **Virtual Node ID** (`99-XXXX-XXXXXX-XXX`), **Emergency ServiceState**, মাল্টি-ডিভাইস রোস্টার, `SOS` ব্রডকাস্ট, নিরাপদ `999` ডায়ালার, এয়ারপ্লেন মোড ও ব্যাটারি পাওয়ার মনিটর। | Dedicated full-duplex offline partition with software Virtual Node ID, read-only OS `ServiceState`, multi-device `PEER_HELLO` roster, SOS broadcast, `ACTION_DIAL` `999` shortcut, and Airplane/battery readiness checks. |
| **লগ (Logs)** | সার্চ ও ফিল্টারসহ (`All`, `Pending`, `Synced`, `Sandbox`) লোকাল Room DB সেল টাওয়ার অডিট লগ এবং JSON এক্সপোর্ট। | Searchable, filterable local tower telemetry audit log with per-record detail view and JSON export. |
| **সিঙ্ক (Sync)** | `OkHttp`-ভিত্তিক হাইব্রিড ব্যাচ আপলোড পাইপলাইন, কাস্টম সার্ভার URL, **Virtual Caller ID** এডিটর, **Auto-Sync**, **Auto-Relay (Mesh Bridge)** সুইচ, স্যান্ডবক্স মোড, ভাষা (`বাংলা`/`English`) ও থিম (`Dark`/`Light`/`System`) সেটিংস। | Visual 3-stage sync pipeline, configurable endpoint, Virtual Caller ID, Auto-Sync & Auto-Relay toggles, Sandbox Mode, bilingual & theme controls. |

---

## অফলাইন মাল্টি-হপ মেশ রিলে (Net-Off Relay Architecture)

<img src="docs/images/mesh_relay.jpg" alt="CellMesh Offline Multi-Hop Mesh Relay" width="100%" />

ইন্টারনেট না থাকলেও সিগন্যাল ও প্যাকেট নিচের অগ্রাধিকার ক্রমে কাজ করে:

1. **Hotspot / Wi-Fi LAN UDP Broadcast (Port `49152`)** — প্রাথমিক দ্রুতগতির অফলাইন মাধ্যম (`cellmesh-signal-v1` ও মাল্টি-ডিভাইস `cellmesh-hello-v1` হার্টবিট)।
2. **Bluetooth LE Alert Beacon Fallback** — হটস্পট/Wi-Fi না থাকলেও কম্প্যাক্ট BLE সার্ভিস ডেটা (`0000c312-...`) দিয়ে কাছাকাছি ডিভাইসে `RING`, `SOS`, ও `PING` পৌঁছে দেয়।
3. **Identifier-Based Multi-Hop Auto-Relay (`MAX_HOPS = 3`)** — কোনো প্যাকেট অন্য **Virtual Caller ID**-এর জন্য হলে মাঝখানের ফোন রিং না বাজিয়েই তা স্বয়ংক্রিয়ভাবে হটস্পট ও BLE দিয়ে ফরওয়ার্ড করে। `packetId` ডুপ্লিকেট চেকিংয়ের কারণে কোনো ইনফিনিট লুপ তৈরি হয় না।

```mermaid
flowchart LR
    A["Phone A\n(CM-NODE-A)"] -->|"1. Hotspot/LAN UDP\n(Hop 0)"| B["Phone B\n(Auto-Relay Bridge)"]
    B -->|"2. Identifier Match?\nNo → Forward (Hop 1)"| C["Phone C\n(CM-NODE-C)"]
    B -.->|"BLE Beacon Fallback\n(0000c312)"| C
    A -.->|"PEER_HELLO Heartbeat"| B
    C -.->|"Room DB Dedup\n(packetId unique)"| D["Ringtone / SOS Alert\n+ Local Log"]
```

---

## Store-and-Forward ও Room Database v2

<img src="docs/images/store_forward.jpg" alt="CellMesh Store and Forward Pipeline" width="100%" />

CellMesh অফলাইন-প্রথম (**Offline-First**) আর্কিটেকচারে **Room Database v2 (WAL Mode)** ব্যবহার করে:

- **৪টি ডোমেইন DAO**: `CellTowerTelemetryDao`, `PeerMessageDao`, `NearbyPeerDao`, `SyncAuditDao`
- **নন-ডেস্ট্রাকটিভ মাইগ্রেশন**: `MIGRATION_1_2` সহ ভার্সন আপগ্রেড সুরক্ষা
- **ডুপ্লিকেশন ও TTL সুরক্ষা**: `mesh_messages.packetId`-এ ইউনিক ইনডেক্স (`OnConflictStrategy.IGNORE`), রিট্রাই কাউন্টার, মেয়াদোত্তীর্ণ ও পুরোনো সিঙ্কড লগ অটো-প্রুনিং
- **অ্যাটমিক ব্যাচ সিঙ্ক**: ইন্টারনেট ফিরে এলে `HybridSyncEngine` (`OkHttp`) পেন্ডিং টাওয়ার লগ ও মেসেজ একসাথে সার্ভারে পাঠিয়ে ট্রানজ্যাকশনালভাবে স্ট্যাটাস আপডেট করে

---

## ইমারজেন্সি সার্ভিস ও বাস্তব সীমাবদ্ধতা (Honest Platform Notes)

- **সিস্টেম ইমারজেন্সি কল (`999`/`911`) ও IMEI নীতি**: Android 10+ এবং Google Play নীতি অনুযায়ী সাধারণ অ্যাপ আসল হার্ডওয়্যার `IMEI` পড়তে, সিম/ক্যারিয়ার সিগন্যাল স্পুফ করতে, অথবা OS-এর সিস্টেম ইমারজেন্সি কল চ্যানেলে কাস্টম অ্যাপ-টু-অ্যাপ ডেটা পাঠাতে পারে না।
- **CellMesh যা বাস্তবে করে**:
  - `TelephonyManager.serviceState` (read-only) পড়ে `IN_SERVICE`, `EMERGENCY_ONLY`, `OUT_OF_SERVICE`, ও `POWER_OFF` অবস্থা দেখায়।
  - সফটওয়্যারভিত্তিক ১৫-ডিজিট **Virtual Node ID (`99-XXXX-XXXXXX-XXX`)** ও কাস্টম **Virtual Caller ID** দিয়ে একাধিক ডিভাইসের অফলাইন কানেক্টিভিটি তৈরি করে।
  - নিরাপদ **Dial 999** বাটন (`Intent.ACTION_DIAL`) দেয়—যা কখনোই অটো-ডায়াল করে না।
  - প্লেন মোডে (Airplane Mode) Bluetooth বা Wi-Fi/Hotspot পুনরায় চালু করলেই অ্যাপ-টু-অ্যাপ রিং, পিং, মেসেজ ও SOS সরাসরি কাজ করে।

---

## প্রজেক্ট স্ট্রাকচার (Project Structure)

```text
app/src/main/java/com/example/
├── MainActivity.kt                     # Adaptive 5-tab NavigationBar / NavigationRail
├── core/
│   ├── BleProximityManager.kt          # BLE peer & alert beacon codec, throttled scanner
│   ├── CellTowerScanner.kt             # TelephonyManager scan(), scanFresh() & ServiceState
│   ├── DeviceRadioStatus.kt            # Airplane Mode, BT, LAN, Battery & Power Saver monitor
│   ├── HybridSyncEngine.kt             # OkHttp Store-and-Forward JSON batch sync
│   ├── LocalLanSignalTransport.kt      # Hotspot/LAN UDP TX/RX, multi-hop relay & PEER_HELLO
│   ├── NetworkMonitor.kt               # ConnectivityManager live callback
│   └── SignalAlertManager.kt           # Ringtone, vibration, notification & dedup alerts
├── data/
│   ├── CellMeshDatabase.kt             # Room DB v2 (WAL, MIGRATION_1_2)
│   ├── CellMeshRepository.kt           # Transactional queries & offline queue operations
│   ├── Entities.kt & *Dao.kt           # Telemetry, MeshMessage, NearbyPeer & SyncAudit
│   └── RadarPreferences.kt             # Caller ID, Virtual Node ID, Auto-Relay, Net-Off state
├── service/
│   ├── RadarForegroundService.kt       # Background cell tower logging (dataSync|location)
│   └── BleMeshForegroundService.kt     # Background BLE P2P discovery (connectedDevice|dataSync)
├── ui/
│   ├── Strings.kt                      # Bilingual BN / EN copy
│   ├── theme/                          # Material 3 colors, Space Grotesk, JetBrains Mono, Noto Sans Bengali
│   ├── components/                     # RadarCanvas, SignalControlCard, IncomingSignalDialog
│   └── screens/                        # RadarScreen, PeersScreen, NetOffScreen, LogsScreen, SyncScreen
└── viewmodel/
    └── CellMeshViewModel.kt            # Unified state, relays, heartbeats & service controls
```

---

## অনুমতিসমূহ (Android Permissions)

- **ইনস্টল-টাইম**: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `VIBRATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`
- **রানটাইম (প্রয়োজন অনুযায়ী)**: `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (Cell ID ও লিগ্যাসি BLE স্ক্যানিং), `READ_PHONE_STATE` (সিম/সার্ভিস স্ট্যাটাস), `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` / `BLUETOOTH_ADVERTISE` (Android 12+), `POST_NOTIFICATIONS` (Android 13+)
- কোনো **প্রিভিলেজড বা সীমাবদ্ধ অনুমতি** (`CALL_PHONE`, `READ_PRIVILEGED_PHONE_STATE`, `MODIFY_PHONE_STATE`) ব্যবহার করা হয়নি।

---

## বিল্ড ও টেস্ট (Build & Verification)

দুইটি ফোনে একসাথে পরীক্ষা করতে একই **Mobile Hotspot / Wi-Fi**-এ যুক্ত করুন অথবা দুটি ফোনেই **Bluetooth** চালু করে **Net-Off** ট্যাবের **Always-Active Net-Off Transceiver** সুইচ অন করুন।

```bash
# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest \
  --tests com.example.NetOffNodeTest \
  --tests com.example.BleMeshForegroundServiceTest \
  --tests com.example.SignalTransportTest \
  --tests com.example.RoomStoreForwardTest \
  --tests com.example.RadarForegroundServiceTest
```

### ইউনিট টেস্ট কভারেজ (Test Suites)
- `NetOffNodeTest` — Virtual Node ID ফরম্যাট, ব্যাটারি/রেডিও প্রস্তুতি, `ServiceState` ম্যাপিং ও মাল্টি-ডিভাইস `PEER_HELLO` ডিসকভারি
- `BleMeshForegroundServiceTest` — BLE পিয়ার বিকন কোডেক ও ফোরগ্রাউন্ড সার্ভিস লাইফসাইকেল
- `SignalTransportTest` — টার্গেটেড BLE বিকন, Hotspot/LAN প্যাকেট, মাল্টি-হপ রিলে ও `MAX_HOPS` সীমা
- `RoomStoreForwardTest` — Room DB v2 মাইগ্রেশন, ইউনিক `packetId` ডি-ডুপ্লিকেশন ও ট্রানজ্যাকশনাল সিঙ্ক
- `RadarForegroundServiceTest` — সেল টাওয়ার ফোরগ্রাউন্ড সার্ভিস স্টার্ট/স্টপ লাইফসাইকেল

---

## GitHub থেকে APK রিলিজ (GitHub Actions CI/CD)

প্রজেক্টে **`.github/workflows/android-release.yml`** ওয়ার্কফ্লো যুক্ত করা আছে, যা স্বয়ংক্রিয়ভাবে ইউনিট টেস্ট চালিয়ে APK বিল্ড এবং **GitHub Release**-এ অ্যাটাচ করে।

1. **GitHub-এ পুশ করুন**, তারপর একটি ভার্সন ট্যাগ তৈরি করে পুশ করলেই রিলিজ তৈরি হবে:
   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```
   অথবা GitHub-এর **Actions → Android APK Release → Run workflow** থেকে `release_tag` দিয়ে এক ক্লিকেই রিলিজ করতে পারবেন।

2. **Signed Release APK-এর জন্য ঐচ্ছিক Secrets** (*Settings → Secrets and variables → Actions*):
   - `RELEASE_KEYSTORE_BASE64` — আপনার আপলোড কিস্টোর (`.jks`, alias: `upload`) এর Base64 স্ট্রিং
   - `STORE_PASSWORD` — কিস্টোর পাসওয়ার্ড
   - `KEY_PASSWORD` — কী পাসওয়ার্ড

   *(এই ৩টি সিক্রেট সেট না থাকলেও ওয়ার্কফ্লো স্বয়ংক্রিয়ভাবে ইনস্টলযোগ্য Debug APK বিল্ড ও রিলিজ করবে।)*

---

<div align="center">
  <sub>Built with Kotlin, Jetpack Compose, Material 3 & Room • Designed for resilient offline-first communication.</sub>
</div>
