# MeshLink SOS — Offline-First Android BLE Mesh Communicator

**MeshLink SOS** is a single-channel, no-login, offline-first Android emergency communication application powered by a custom **Bluetooth Low Energy (BLE) flooding mesh**. It enables nearby smartphones to discover each other, exchange SOS beacons with GPS coordinates, and relay messages across multiple hops **with zero internet, cellular signal, or cloud servers**.

---

## Key Features

- **No-Login Emergency Entry:** Users join immediately with just a **Username / Callsign** and **Location Coordinates** (captured via GPS with active `getCurrentLocation()` fallback or manual input).
- **Single Unified SOS Channel:** Minimalist emergency-focused UI with a prominent **SEND SOS BEACON WITH LOCATION** button and live delivery badges (`Queued` → `Sending` → `Relayed`).
- **Multi-Hop BLE Flooding Mesh:** Phones act simultaneously as **BLE Peripherals** (advertising + GATT Server) and **BLE Centrals** (scanning + GATT Client), automatically relaying unseen packets across hops (`TTL = 5`).
- **True Offline-First Persistence:** Messages, deduplication history (`seen_packets`), and pending relay queues (`outbox_packets`) are stored in **Room SQLite**, while user identity & coordinates persist in **DataStore Preferences**.
- **Always-On Offline Push Notifications:** Dedicated Android Notification Channels for high-priority SOS alarm alerts and regular channel messages, backed by a **Foreground Service**, **hardware-offloaded `PendingIntent` BLE wake scans**, and **boot auto-start**.
- **Profile & Mesh Lab:** Real-time telemetry screen displaying radio state, active GATT links, packet counters (`Sent`, `Received`, `Relayed`, `Dupes Dropped`), battery optimization toggle, and a live scrolling BLE/router event log.

---

## Tech Stack

| Category | Technology / Version |
| :--- | :--- |
| **Language** | Kotlin `2.0.21` |
| **UI Framework** | Jetpack Compose (BOM `2024.10.01`), Material 3, Material Icons Extended |
| **Navigation** | Navigation Compose `2.8.4` |
| **Async / Reactive** | Kotlin Coroutines `1.9.0`, `StateFlow` / `Flow` |
| **Local Database** | Room `2.6.1` (`room-runtime`, `room-ktx`) with KSP `2.0.21-1.0.27` |
| **Key-Value Storage** | Jetpack DataStore Preferences `1.1.1` |
| **BLE & Background** | Android BLE (`BluetoothLeAdvertiser`, `BluetoothLeScanner`, `BluetoothGattServer`, `BluetoothGatt`), `ServiceCompat` Foreground Service (`connectedDevice`), `PendingIntent` BLE Scan Wake, `BroadcastReceiver` |
| **Android SDK** | `minSdk = 26` (Android 8.0), `compileSdk = 35`, `targetSdk = 35`, AGP `8.7.3` |
| **Testing** | JUnit `4.13.2` |

---

## System Architecture

MeshLink SOS follows a **4-layer offline-first architecture** with manual dependency injection (`AppContainer`) and a single reactive repository contract (`MeshRepository`) separating the UI from storage and radio hardware.

```text
┌────────────────────────────────────────────────────────────────────┐
│  1. UI Layer (Jetpack Compose + Material 3)                        │
│  EntryScreen  •  SosChatScreen  •  PeersScreen  •  Diagnostics     │
│  MeshViewModel observes StateFlow<UserProfile / SosMessage / Peer> │
└────────────────────────────────┬───────────────────────────────────┘
                                 │ MeshRepository (Contract)
┌────────────────────────────────▼───────────────────────────────────┐
│  2. Domain & Protocol Layer                                        │
│  UserProfile • SosMessage • PeerNode • MeshPacket • MeshConstants  │
└──────────────┬────────────────────────────────────┬────────────────┘
               │                                    │
┌──────────────▼──────────────────┐  ┌──────────────▼────────────────┐
│  3. Offline-First Storage       │  │  4. BLE Mesh Engine           │
│  • Room (MeshDatabase):         │  │  • BleMeshService (FGS)       │
│    - sos_messages               │  │  • BleMeshManager:            │
│    - seen_packets               │  │    - Advertiser & Scanner     │
│    - outbox_packets             │  │    - GATT Server & Client     │
│  • DataStore (UserProfileStore) │  │    - MTU Chunking & Queue     │
│    - nodeId, username, lat/lon  │  │  • MeshRouter (TTL & Dedupe)  │
│                                 │  │  • BleWakeReceiver & BootRx   │
│                                 │  │  • MeshNotificationManager    │
└─────────────────────────────────┘  └───────────────────────────────┘
```

### Permission Architecture (Decoupled BLE vs. GPS)
- On Android 12+ (API 31+), `BLUETOOTH_SCAN` declares `android:usesPermissionFlags="neverForLocation"`.
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` are requested separately for the user's SOS coordinates.
- **Why:** Even if a user denies GPS permission or is indoors without a fix, their phone can still scan, receive, and relay emergency SOS packets for others.

---

## How the BLE Mesh Works in This Project

### Why Custom BLE Flooding Mesh Instead of Bluetooth SIG Mesh?
Standard Bluetooth SIG Mesh is designed for IoT sensors/lighting (tiny payloads, complex provisioning). For phone-to-phone emergency chat with arbitrary UTF-8 messages and GPS coordinates, MeshLink SOS uses a **custom BLE Advertising + GATT Flooding Mesh**.

---

### Step 1: Peer Discovery (Solving the 31-Byte BLE Limit)
Legacy BLE advertising packets are strictly limited to **31 bytes**. Putting a 128-bit Service UUID alongside 128-bit Service Data exceeds 31 bytes and fails with `ADVERTISE_FAILED_DATA_TOO_LARGE (errorCode=1)`.

MeshLink SOS splits discovery cleanly across two packets:
1. **Primary `AdvertiseData` (18 bytes):** Broadcasts only `MESH_SERVICE_UUID` (`6e400001-b5a3-f393-e0a9-e50e24dcca9e`).
2. **`ScanResponse` (≤ 29 bytes):** Uses `ManufacturerData` (`0xFFFF`, 4 bytes overhead) carrying UTF-8 `"$nodeId|$username"` (8-byte node ID + `|` + up to 16-byte username).

Nearby phones run `BluetoothLeScanner` filtered strictly by `MESH_SERVICE_UUID`, extract `nodeId`, `username`, and `rssi`, and deduplicate peers by **Bluetooth MAC address** so a phone never appears twice if an initial scan result arrives before its scan response.

---

### Step 2: Packet Wire Format & Framing (`MeshPacket`)
Every chat message and SOS beacon is serialized into a compact `MeshPacket`:

```text
[ 4B Frame Length (Big-Endian) ]
└── [ 4B Meta Length ]
    [ Meta UTF-8: version|type|ttl|hopCount|packetId|senderId|senderName|lat|lon|timestampMs ]
    [ Payload UTF-8: SOS message body ]
```

- **`PacketType`:** `SOS_CHAT (0x01)`, `SOS_ALERT (0x02)`, `PEER_ANNOUNCE (0x03)`
- **`packetId`:** UUID used globally across the mesh to prevent broadcast loops.
- **`ttl` & `hopCount`:** Starts at `ttl = 5`, `hopCount = 0`. Every relay decrements `ttl` by 1 and increments `hopCount` by 1.

---

### Step 3: Reliable GATT Transport (MTU Chunking & Sequential Queue)
BLE's default ATT payload is only **20 bytes** (MTU = 23), and Android's BLE stack only permits **one GATT write operation in flight at a time** per connection.

1. **GATT Client (Transmitter):**
   - Connects to discovered direct neighbors (`BluetoothDevice.TRANSPORT_LE`) and calls `gatt.requestMtu(512)` before service discovery.
   - Slices framed packets into `(negotiatedMtu - 3)` chunks wrapped in `QueuedChunk(packetId, bytes, isLastChunk)`.
   - Uses a per-peer `PeerGattState` (`ArrayDeque<QueuedChunk>` + `isWriting` lock) that only dispatches the next chunk after `onCharacteristicWrite()` succeeds.
   - When `isLastChunk == true` succeeds, fires `onPacketTransmitted(packetId)` so Room updates the message status to `RELAYED`.
   - Handles Android 13+ (`API 33`) `writeCharacteristic(char, data, writeType)` compatibility and cleans up links on `GATT_ERROR (133)`.
2. **GATT Server (Receiver):**
   - Hosts `MESH_SERVICE_UUID` with writable characteristic `MESH_RX_CHAR_UUID` (`6e400002-b5a3-f393-e0a9-e50e24dcca9e`).
   - Appends incoming chunks per sender MAC into a `ByteArrayOutputStream` and loops to extract all complete `[4B frameLen][packet]` frames, passing each decoded `MeshPacket` to `MeshRouter`.

---

### Step 4: Multi-Hop Flooding, Deduplication & Store-and-Forward (`MeshRouter`)

```text
Phone A (Offline) ──► Writes to Room (QUEUED) + Outbox
                         │
              (Phone B walks into BLE range)
                         │
Phone A ──[GATT TX]──► Phone B (Relay)
                         ├─ Checks memorySeenCache + Room seen_packets
                         ├─ New packet! Marks seen, saves to Room, fires Notification
                         ├─ TTL (5) > 1 → copies with TTL=4, hopCount=1
                         └─ Enqueues in Outbox & forwards via GATT TX ──► Phone C (2 hops!)
```

- **Loop Prevention:** Every `packetId` is checked against both a synchronized in-memory `LinkedHashSet` and Room's `seen_packets` table. Duplicates are immediately dropped and counted in **Mesh Lab**.
- **Store-and-Forward:** Undelivered outgoing and relayed packets persist in Room's `outbox_packets` table. Whenever `onPeerDiscovered()` spots a new neighbor, `router.flushOutboxForNewPeer()` automatically syncs queued packets to them.
- **Bounded Storage:** `pruneExpired()` cleans up `seen_packets` and `outbox_packets` older than 24 hours on startup.

---

### Step 5: Always-On Offline Push Notifications
1. **`BleMeshService`:** Runs as a `connectedDevice` Foreground Service so BLE scanning, advertising, and GATT server stay active when the screen is off.
2. **`MeshNotificationManager`:** Fires a unique, lock-screen-visible (`VISIBILITY_PUBLIC`) notification for every newly received message:
   - `meshlink_sos_alerts`: `IMPORTANCE_HIGH`, alarm audio (`USAGE_ALARM`), urgent vibration, `PRIORITY_MAX`.
   - `meshlink_sos_messages`: `IMPORTANCE_HIGH` heads-up notification with sender name, coordinates, and hop count.
3. **`BleWakeReceiver` & `BootReceiver`:** When the service stops or the phone reboots, a low-power hardware-offloaded `PendingIntent` BLE scan stays armed for `MESH_SERVICE_UUID` and wakes `BleMeshService` automatically whenever an SOS node comes nearby.

---

## Project Structure

```text
ble-mesh/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   └── java/com/meshlink/app/
│       │       ├── MainActivity.kt
│       │       ├── MeshLinkApplication.kt          # AppContainer (manual DI)
│       │       ├── data/
│       │       │   ├── MeshRepositoryImpl.kt       # Bridges UI, Room, DataStore & BLE
│       │       │   └── local/
│       │       │       ├── MeshDatabase.kt         # Room database
│       │       │       ├── MeshDaos.kt             # MessageDao, SeenPacketDao, OutboxDao
│       │       │       ├── MeshEntities.kt         # Room tables
│       │       │       └── UserProfileStore.kt     # DataStore Preferences
│       │       ├── domain/
│       │       │   ├── model/MeshModels.kt         # UserProfile, SosMessage, PeerNode, Constants
│       │       │   ├── protocol/MeshPacket.kt      # Wire serialization/deserialization
│       │       │   └── repository/MeshRepository.kt
│       │       ├── mesh/
│       │       │   ├── ble/BleMeshManager.kt       # Advertiser, Scanner, GATT Server/Client
│       │       │   ├── notification/MeshNotificationManager.kt
│       │       │   ├── receiver/
│       │       │   │   ├── BleWakeReceiver.kt      # PendingIntent BLE wake
│       │       │   │   └── BootReceiver.kt         # Reboot auto-start
│       │       │   ├── router/MeshRouter.kt        # Deduplication, TTL relay, Store-and-Forward
│       │       │   └── service/BleMeshService.kt   # Foreground Service
│       │       └── ui/
│       │           ├── MeshLinkApp.kt              # Navigation + Runtime permissions
│       │           ├── MeshViewModel.kt
│       │           ├── screens/
│       │           │   ├── EntryScreen.kt          # No-login Username + GPS entry
│       │           │   ├── SosChatScreen.kt        # Single SOS channel + SOS Beacon
│       │           │   ├── PeersScreen.kt          # Nearby BLE nodes + RSSI + coords
│       │           │   └── DiagnosticsScreen.kt    # Profile, Battery keep-alive & Logs
│       │           └── theme/Theme.kt
│       └── test/java/com/meshlink/app/
│           └── MeshPacketAndRouterTest.kt          # Unit tests for protocol & router
├── gradle/libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

---

## Build, Run & Test

### 1. Build Debug APK & Run Unit Tests
Open the project in **Android Studio** (JDK 17+ / Android SDK 35), or run via Gradle:

```bash
gradle testDebugUnitTest assembleDebug
```

The debug APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

### 2. Testing on Physical Devices (Recommended)
> **Note:** Android emulators do not support real BLE peripheral advertising. Use **2 or 3 physical Android 8.0+ phones** to test live mesh communication.

1. **Install** `app-debug.apk` on each phone (`adb install -r app/build/outputs/apk/debug/app-debug.apk`).
2. **Enter Profile:** Type a username, tap **Use Current GPS Location** (or enter coordinates), and tap **Enter SOS Channel**.
3. **Enable Radio:** Grant BLE & Notification permissions, toggle **Mesh On** (or enable in **Profile & Lab**), and optionally tap **Allow Always-On Background Alerts**.
4. **2-Phone Test:** Tap **SEND SOS BEACON WITH LOCATION** on Phone A → Phone B receives a high-priority SOS notification and displays the alert with coordinates.
5. **3-Phone Multi-Hop Test:** Place Phone A and Phone C out of direct BLE range with Phone B in between → send an SOS from Phone A → verify Phone B increments `Relayed` in **Profile & Lab** and Phone C receives the message showing `2 hops`.
