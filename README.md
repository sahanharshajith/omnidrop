# OmniDrop 🚀
### Mobile-Responsive Offline Peer-to-Peer File Sharing and One-to-Many Distribution Web Application Using Java TCP, UDP, and WebSockets

[![OmniDrop CI](https://github.com/omnidrop/omnidrop/actions/workflows/ci.yml/badge.svg)](https://github.com/omnidrop/omnidrop/actions)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-21%2B%20%2F%2024%20LTS-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.x-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Next.js](https://img.shields.io/badge/Next.js-15%2B%20App%20Router-black.svg)](https://nextjs.org/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind-CSS-38bdf8.svg)](https://tailwindcss.com/)

---

## 1. Project Overview & Problem Statement

Transferring files between devices is difficult or impossible when internet connectivity is unavailable. Mainstream cloud-based file-sharing platforms (Google Drive, Dropbox, WeTransfer) strictly rely on active WAN access. Furthermore, transferring files to multiple devices individually through ad-hoc point-to-point transfers is time-consuming and inefficient.

**OmniDrop** provides a resilient, high-performance offline file-sharing system enabling devices on the same local network (Wi-Fi or mobile hotspot) to:
1. **Discover each other automatically** using UDP broadcast sockets (`:8888`) and share LAN access via a **scannable QR code**.
2. **Transfer single or multi-file queues reliably** using structured, framed TCP streams (`:9090`) with optional **interactive Accept / Decline consent**.
3. **Distribute files simultaneously to multiple receivers** using concurrent TCP connection pools.
4. **Resume interrupted transfers** using byte-level checkpoints (`FileChannel`) and verify file integrity via SHA-256.
5. **Monitor, configure, and audit operations in real time** through a responsive Next.js UI (`/history`, `/settings`) driven by Java WebSockets (`/ws/transfers`).

---

## 2. Key Architecture & Network Design

``` 
+-----------------------------------------------------------------------------------------+
|                                    Next.js Web Frontend                                 |
|                       (Desktop, Laptop, Tablet, Mobile Web Browser)                     |
+--------------------------------------------+--------------------------------------------+
                                              | HTTP REST (:8080) & WebSocket (/ws/transfers)
+--------------------------------------------v--------------------------------------------+
|                                  Java Spring Boot Backend                               |
|                                                                                         |
|   +-----------------------+   +-----------------------+   +-------------------------+   |
|   | UDP Discovery Module  |   | TCP File Sender Mod.  |   | TCP File Receiver Mod.  |   |
|   | (DatagramSocket:8888) |   | (Socket Client)       |   | (ServerSocket:9090)     |   |
|   +-----------------------+   +-----------------------+   +-------------------------+   |
|                                                                                         |
|   +-----------------------+   +-----------------------+   +-------------------------+   |
|   | One-to-Many Manager   |   | Transfer Recovery     |   | WebSocket Notifier      |   |
|   | (ExecutorService)     |   | (FileChannel / SHA256)|   | (Real-time events)      |   |
|   +-----------------------+   +-----------------------+   +-------------------------+   |
+-----------------------------------------------------------------------------------------+
```

### Why a Local Java Agent?
Web browsers running on mobile phones and laptops cannot directly open arbitrary TCP `ServerSocket` listeners or broadcast UDP datagrams due to browser sandbox security policies. 

OmniDrop solves this practically and cleanly: **each participating node runs a lightweight Java backend agent**, which handles genuine Java network socket programming. The responsive Next.js web application acts as its user interface, communicating via local WebSockets and REST endpoints.

---

## 3. Mandatory Functional Features & Java Implementation

| # | Mandatory Feature | Java Networking APIs & Concepts | Primary Classes |
| :- | :--- | :--- | :--- |
| **1** | **Offline LAN Operation** | Direct IPv4 subnet addressing, zero internet or cloud dependency | `NetworkInterface`, `InetAddress` |
| **2** | **UDP Device Discovery** | `DatagramSocket`, `DatagramPacket`, UDP broadcast, timeout handling | `UdpDiscoveryService`, `UdpBeaconBroadcaster` |
| **3** | **TCP File Transfer** | `Socket`, `InputStream`, `OutputStream`, 20-byte binary framing | `TcpFileSenderService`, `FrameEncoder` |
| **4** | **One-to-Many Distribution** | `ExecutorService`, concurrent TCP sockets, thread pooling, synchronization | `OneToManyDistributionManager`, `ConcurrentTransferWorker` |
| **5** | **Transfer Recovery & Integrity** | `FileChannel`, `RandomAccessFile`, byte checkpoints, SHA-256 verification | `TransferRecoveryManager`, `CheckpointStore` |
| **6** | **Real-Time Synchronization** | Spring WebSocket handler (`/ws/transfers`), JSON event dispatching | `WebSocketNotificationService`, `TransferWebSocketHandler` |

---

## 4. Five-Member Group Allocation Matrix

| Member | Focus Area | Network Concepts | Assigned Java Classes |
| :--- | :--- | :--- | :--- |
| **Member 1** | **UDP Discovery** | `DatagramSocket`, `DatagramPacket`, Broadcast | `UdpDiscoveryService`, `UdpPacketListener` |
| **Member 2** | **TCP File Sender** | `Socket`, Binary Framing, Chunk streaming | `TcpFileSenderService`, `FrameEncoder` |
| **Member 3** | **TCP File Receiver**| `ServerSocket`, `Socket`, Path validation | `TcpFileReceiverService`, `FrameDecoder` |
| **Member 4** | **One-to-Many** | `ExecutorService`, Concurrent TCP Sockets | `OneToManyDistributionManager` |
| **Member 5** | **Recovery** | `FileChannel`, Checkpoints, SHA-256 | `TransferRecoveryManager`, `CheckpointStore` |

---

## 5. Technology Stack

- **Frontend**: Next.js 15+ (App Router), React 19, TypeScript, Tailwind CSS, Lucide Icons.
- **Backend**: Java 21+ / Java 24 LTS, Spring Boot 3.4.x, Maven, Spring WebSocket, JUnit 5.
- **Protocols**: UDP Broadcast (8888), Framed TCP Streaming (9090), HTTP REST (8080), WebSockets (/ws/transfers).
- **Tooling**: Docker & Docker Compose, Git, GitHub Actions.

---

## 6. Getting Started

### Prerequisites
- Java JDK 21 or 24 LTS installed (`java -version`)
- Apache Maven 3.8+ installed (`mvn -version`)
- Node.js 20+ installed (`node -v`)

### Quick Start — Recommended Full App & Sharing with End Users

OmniDrop works across **Windows PCs, Mac/Linux laptops, mobile phones, and tablets** without requiring internet access:

| End User's Device | What You Share | What the End User Does | Needs Java / Node? |
| :--- | :--- | :--- | :---: |
| **Windows PC / Laptop** *(Recommended Full P2P App)* | `OmniDrop-Windows-x64.zip` | Unzip → double-click `OmniDrop.exe` | **No** (bundled) |
| **Mobile Phone / Tablet** *(Android, iOS, iPad)* | **LAN QR Code** on the PC's Dashboard | Scan QR code on same Wi-Fi → opens in Chrome/Safari | **No** |
| **Any Laptop (Windows / Mac / Linux)** *(Quick Browser Access)* | **LAN URL** (`http://<HOST-IP>:8080`) | Open URL in any browser on same Wi-Fi | **No** |
| **Mac / Linux Laptop** *(Full P2P Peer)* | `omnidrop-backend-1.0.0-SNAPSHOT.jar` | Run `java -jar omnidrop-backend-1.0.0-SNAPSHOT.jar` | Java 21+ only |

#### 1. Windows PCs & Laptops (Recommended Full App — No Java or Node.js Required)
End users can run OmniDrop directly from the packaged Windows release (`dist/OmniDrop-Windows-x64.zip`), which bundles a Java runtime, Spring Boot backend, and static Next.js UI into a single executable:

1. Download and extract **`OmniDrop-Windows-x64.zip`** to any folder.
2. Open the extracted **`OmniDrop`** folder and double-click **`OmniDrop.exe`**.
   - *Windows SmartScreen*: Click **More info** → **Run anyway** if prompted.
   - *Windows Firewall*: Click **Allow access** so UDP discovery (`8888`), TCP transfers (`9090`), and LAN Web UI (`8080`) work across your local network.
3. Your browser opens **`http://localhost:8080`** automatically. Keep the console window open while using OmniDrop; close it to stop the node.

#### 2. Mobile Phones & Tablets (Android, iPhone, iPad — Zero Installation)
1. Connect your PC (running `OmniDrop.exe`) and mobile phone/tablet to the **same Wi-Fi router or mobile hotspot** (no internet required).
2. On the PC, ensure Windows Firewall allows inbound TCP port **`8080`** (run once in **PowerShell as Administrator** if your Wi-Fi is set to Public):
   ```powershell
   New-NetFirewallRule -DisplayName "OmniDrop Web UI" -Direction Inbound -Protocol TCP -LocalPort 8080 -Action Allow
   ```
3. On the PC Dashboard (`http://localhost:8080`), locate the **Mobile & Tablet LAN Access** QR code card. OmniDrop automatically prioritizes your real physical Wi-Fi IP over virtual adapters (WSL/Hyper-V/VirtualBox), and also provides an adapter dropdown if needed.
4. Scan the QR code with your phone/tablet camera to open `http://<PC-WIFI-IP>:8080` in Chrome or Safari.
   - *Optional:* Tap **Add to Home Screen** in Chrome (Android) or Safari (iOS) for one-tap app-like access.

#### 3. Mac & Linux Laptops
- **Quick browser access (zero install):** Open `http://<HOST-PC-WIFI-IP>:8080` in any browser on the same Wi-Fi.
- **Full peer-to-peer node:** Share the Spring Boot fat JAR (`backend/target/omnidrop-backend-1.0.0-SNAPSHOT.jar`, which embeds the web UI) and run:
  ```bash
  java -jar omnidrop-backend-1.0.0-SNAPSHOT.jar --omnidrop.ui.auto-open-browser=true
  ```

#### 4. Rebuilding & Publishing the Standalone Windows Package
From the repository root in PowerShell (requires JDK 21+/24 with `jpackage`, Maven, and Node.js 20+; close any running `OmniDrop.exe` first):

```powershell
.\scripts\package-windows.ps1
```

This script exports the Next.js UI (`output: "export"`), embeds it into the Spring Boot JAR, and generates:
- `dist\OmniDrop\OmniDrop.exe` — standalone portable application
- `dist\OmniDrop-Windows-x64.zip` — ready-to-share archive (upload to **GitHub Releases**, **Google Drive**, or a **USB drive** for end users)
- `dist\OmniDrop-1.0.0.msi` — native Windows installer wizard *(automatically built if [WiX Toolset](https://wixtoolset.org/releases/) is installed and on `PATH`)*

---

### Quick Start (Development Mode)

#### 1. Start the Java Backend Agent
```bash
cd backend
mvn clean compile
mvn spring-boot:run
```
*Backend runs at `http://localhost:8080` (TCP socket listening on port `9090`, UDP discovery on port `8888`).*

#### 2. Start the Responsive Web UI
```bash
cd frontend
npm install
npm run dev
```
*Frontend runs at `http://localhost:3000`.*

#### 3. Run the Test Suites
```bash
# Backend — 115 JUnit 5 + Mockito tests across 24 classes
cd backend
mvn test
# Frontend — 14 Vitest + Testing Library suites (63 tests)
cd frontend
npm test
# Optional: frontend coverage report (generated in frontend/coverage/)
npm run test:coverage
```
*See [docs/TESTING.md](docs/TESTING.md) for the full strategy, per-suite breakdown, and manual multi-device checklist.*

---

## 7. Running with Docker

You can easily run both services in containers:
```bash
docker compose up --build
```

> **Note on device discovery in Docker:** the compose file uses a bridge network, and UDP broadcasts from inside a bridge network do not reach the real LAN. For multi-device demos run the backend natively (`mvn spring-boot:run`). On Linux you can instead set `network_mode: host` on the backend service; Docker Desktop on Windows/macOS does not support this the same way.

---

## 8. Offline Multi-Device Testing

To share files between two physical laptops on an offline local network:
1. Connect both devices to the same local Wi-Fi or mobile hotspot.
2. Ensure firewall ports `8888` (UDP) and `9090`, `8080`, `3000` (TCP) are allowed.
3. Launch OmniDrop on both devices.
4. Device discovery will automatically populate active nodes on the dashboard within 3 seconds.
5. Select a file, choose target peers, and initiate transfer or one-to-many distribution!

---

## 9. Detailed Documentation Links

- 📖 [Project Requirements & Scope](docs/PROJECT_REQUIREMENTS.md)
- 🏛️ [System Architecture & Mermaid Diagrams](docs/ARCHITECTURE.md)
- 📡 [Network Protocol Specification (TCP Framing & UDP)](docs/NETWORK_PROTOCOL.md)
- ⚡ [WebSocket Real-Time Protocol Specification](docs/WEBSOCKET_PROTOCOL.md)
- 🔗 [WebSocket Integration Guide (Backend ↔ Frontend)](docs/WEB_SOCKET_INTEGRATION.md)
- 👥 [Team Contribution & Group Allocation](docs/TEAM_CONTRIBUTIONS.md)
- 🛠️ [Development Setup Guide](docs/DEVELOPMENT_SETUP.md)
- 🧪 [Testing & Verification Guide](docs/TESTING.md)
- 🗺️ [Project Plan & Milestones](docs/PROJECT_PLAN.md)
- 🔀 [Git Contribution & Branching Workflow](docs/GIT_WORKFLOW.md)
