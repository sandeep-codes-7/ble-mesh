# MeshLink — Architecture & Implementation Guide

This project is split cleanly so **the Material 3 Jetpack Compose UI is already built and wired**, while **you build the offline-first storage and BLE mesh engine** step by step.

---

## 1. Project Map

| Layer | Files | Owner |
| :--- | :--- | :--- |
| **Domain Contract** | `domain/model/MeshModels.kt`, `domain/protocol/MeshPacket.kt`, `domain/repository/MeshRepository.kt` | Shared contract |
| **Jetpack Compose UI** | `ui/MeshLinkApp.kt`, `ui/MeshViewModel.kt`, `ui/screens/*`, `ui/theme/Theme.kt` | Built for you |
| **Offline-First Storage** | `data/MeshRepositoryImpl.kt` (+ Room DB you'll add in Phase 3) | **Your Phase 3** |
| **BLE Transport & Service** | `mesh/ble/BleMeshManager.kt`, `mesh/service/BleMeshService.kt` | **Your Phase 4** |
| **Multi-Hop Router** | `mesh/router/MeshRouter.kt` | **Your Phase 5** |

---

## 2. How to Run Right Now

1. Open `c:\Users\YOGA\Desktop\git_projects\ble-mesh` in **Android Studio** (Gradle will sync automatically).
2. Connect a physical Android phone (Android 8.0+ / API 26+) via USB and click **Run**.
3. Explore the 3 tabs:
   - **Chats:** Broadcast, `#channels`, and Direct 1-to-1 chats. Try creating a `#channel` and sending messages — they queue locally immediately.
   - **Peers:** Shows nearby BLE mesh nodes once Phase 4 scanning is implemented.
   - **Mesh Lab:** Toggle the BLE Mesh Foreground Service, edit your Node Display Name, and inspect live packet counters & logs.

---

## 3. Your Step-by-Step Build Guide

### Phase 3 — True Offline-First Persistence (Room + DataStore)
Currently `MeshRepositoryImpl` keeps messages and identity in memory. Make them survive app restarts:
1. Create a `data/local/` package with Room entities:
   - `MessageEntity` (`packetId` primary key, `conversationId`, `senderId`, `senderName`, `targetId`, `body`, `timestamp`, `ttl`, `hops`, `isOutgoing`, `status`)
   - `ConversationEntity` (`id` primary key, `title`, `type`, `peerNodeId`, `unreadCount`)
   - `SeenPacketEntity` (`packetId` primary key, `seenAtMs`) — prevents re-relaying old packets after a reboot
2. Create `MeshDatabase : RoomDatabase` and DAOs (`MessageDao`, `ConversationDao`, `SeenPacketDao`).
3. Persist `NodeIdentity` (`nodeId` + `displayName`) in **DataStore Preferences** so your phone keeps the same `nodeId` across launches.
4. Wire `MeshRepositoryImpl` to read/write Room `Flow`s instead of in-memory `MutableStateFlow` maps.

### Phase 4 — Real BLE Discovery & GATT Server (`BleMeshManager.kt`)
Implement the 3 BLE subsystems inside `BleMeshManager.start(...)`:
1. **GATT Server (`BluetoothManager.openGattServer`)**:
   - Add a `BluetoothGattService` with UUID `MeshConstants.MESH_SERVICE_UUID`.
   - Add characteristic `MeshConstants.MESH_RX_CHAR_UUID` with `PROPERTY_WRITE` / `PROPERTY_WRITE_NO_RESPONSE` and `PERMISSION_WRITE`.
   - In `onCharacteristicWriteRequest`, parse `MeshPacket.fromWireBytes(value)` and call `onPacketReceived(packet)`!
2. **BLE Advertiser (`bluetoothAdapter.bluetoothLeAdvertiser`)**:
   - Build `AdvertiseData` with `addServiceUuid(ParcelUuid(UUID.fromString(MeshConstants.MESH_SERVICE_UUID)))`.
   - Put your short 4-byte `localNodeId` in `serviceData` (remember: legacy BLE advertising packets are limited to **31 bytes**!).
3. **BLE Scanner (`bluetoothAdapter.bluetoothLeScanner`)**:
   - Filter by `MeshConstants.MESH_SERVICE_UUID`.
   - In `onScanResult`, extract `device.address`, `rssi`, and the advertised `nodeId` (or device name), then call `onPeerDiscovered(PeerNode(...))`.

**Test Milestone (2 phones):** Run on Phone A & Phone B, enable the Mesh switch on both, and verify each phone appears in the **Peers** tab with live RSSI!

### Phase 5 — GATT Client Transmission & Multi-Hop Relay
1. **MTU & Chunking (`BleMeshManager.broadcastPacket`)**:
   - When sending a `MeshPacket` to a discovered `BluetoothDevice`, connect via `device.connectGatt(...)`, call `gatt.requestMtu(512)` in `onConnectionStateChange`, and discover services in `onMtuChanged`.
   - Write `packet.toWireBytes()` to `MESH_RX_CHAR_UUID`.
   - *Android BLE Gotcha:* Android only allows **one GATT operation in flight at a time** per connection — use a simple `Channel` or sequential queue for writes.
2. **Multi-Hop Relay (`MeshRouter.kt`)**:
   - `MeshRouter.onIncomingPacket(...)` already handles deduplication + `ttl - 1` + `hopCount + 1`.
   - Hook `seenPacketIds` into `SeenPacketDao` and `outbox` into Room so undelivered messages persist and automatically flush when `onPeerDiscovered` fires.
3. **Direct Message ACKs**:
   - When `packet.type == PacketType.DIRECT && packet.targetId == localNodeId`, send back a `PacketType.ACK` packet with `payload = packet.packetId.toByteArray()` so the sender updates the bubble from `Relayed` → `Delivered`.

**Test Milestone (3 phones):** Place Phone A and Phone C out of direct BLE range, with Phone B in the middle. Send a message from A → C and watch **Mesh Lab** on Phone B show `Relayed: 1` and Phone C show `2 hops` on the chat bubble!
