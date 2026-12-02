# MindSpark Mobile (Android)

MindSpark is a real-time collaborative whiteboard and brainstorming mobile application built for Android using Jetpack Compose and Modern Android Architecture. It connects teams with instant canvas synchronization, AI-powered ideation tools, snapshot reporting, and room management.

---

## 🏛️ Architecture Overview

The app follows **Modern Android Architecture** guidelines with **MVVM (Model-View-ViewModel)** and **Clean Architecture** principles (ui, data, logic, model segregation per feature).

```
com.mindspark.compose/
├── AppContainer.kt             # Manual Dependency Injection container
├── MindSparkApp.kt             # Main Navigation Host & Scaffold
├── MindSparkApplication.kt     # Application class initializing AppContainer
├── core/                       # Shared infrastructure & cross-cutting utilities
│   ├── auth/                   # OAuth2 / AppAuth integration, Keystore token cipher & DataStore
│   ├── config/                 # Environment configuration (EnvConfig & Host IP handling)
│   ├── network/                # Retrofit HTTP client, Auth interceptors, Throttling & WebSockets
│   ├── session/                # Session reset & logout coordination
│   └── share/                  # File export sharing & browser intent launcher
├── features/                   # Feature modules (UI, ViewModels, Repositories, Models & Logic)
│   ├── ai/                     # AI assistant tools (summarize, generate, group, risks, action plan)
│   ├── auth/                   # Login screen & OAuth web flow integration
│   ├── billing/                # Subscription plans, feature limits & checkout handling
│   ├── media/                  # Image upload, canvas image positioning & Lightbox
│   ├── notifications/          # Room activity notifications & bell sheet
│   ├── rooms/                  # Room creation, joining via join code, & room dashboard
│   ├── sessions/               # Snapshot creation, export, and detailed session reports
│   ├── votepool/               # Democratic idea voting pools & tallies
│   └── whiteboard/             # Interactive canvas, real-time drawing, ideas, shapes & comments
└── ui/                         # Global UI components, design tokens & Theme
    ├── components/             # Reusable UI widgets (MsButton, MsTextField, GlassPanel, Starfield)
    ├── shell/                  # Navigation bars, Account menu, Main Scaffold
    └── theme/                  # Material 3 typography, custom color palette (MsColors) & shapes
```

---

## ⚡ Tech Stack & Libraries

- **UI Framework:** [Jetpack Compose](https://developer.android.com/jetpack/compose) with Material 3 design system.
- **Language & Async:** Kotlin 2.2+, Kotlin Coroutines & `StateFlow` / `SharedFlow`.
- **Networking:** 
  - [Retrofit 2](https://square.github.io/retrofit/) with `kotlinx.serialization` for REST APIs.
  - [OkHttp 4](https://square.github.io/okhttp/) for WebSocket connection management (`WsService`).
- **Security & Storage:** 
  - [Jetpack DataStore (Preferences)](https://developer.android.com/topic/libraries/architecture/datastore) for persistent storage.
  - **AndroidKeyStore** AES/GCM encryption via `KeystoreTokenCipher`.
  - [AppAuth](https://github.com/openid/AppAuth-Android) for OAuth2 / OpenID Connect authorization.
- **Build System:** Gradle 9.x with Android Gradle Plugin 9.4+ and Version Catalogs (`libs.versions.toml`).

---

## 🚀 Setup & Configuration

### Prerequisites
- **Android Studio:** Ladybug (2024.2.1+) or newer (recommended Android Studio 2026.2+).
- **JDK:** Version 21 (configured in `compileOptions`).
- **Android SDK:** `minSdk = 26` (Android 8.0), `compileSdk = 37`, `targetSdk = 37`.

### Backend Configuration (`hostIp`)

MindSpark Mobile relies on a backend running REST (port 8080), Keycloak auth (port 8180), and Web services. To connect the Android app (or emulator) to your backend host:

1. Open `gradle.properties` in the root directory.
2. Set your host machine's LAN IP address:
   ```properties
   hostIp=192.168.1.50
   ```
   *(Note: The build configuration will fail if `hostIp` is omitted during assemble/install tasks).*

Alternatively, you can pass `hostIp` dynamically when building via CLI:
```bash
./gradlew assembleDebug -PhostIp=192.168.1.50
```

---

## 🛠️ Building & Testing

### Build Debug APK
```bash
./gradlew assembleDebug
```

### Install Debug APK to Connected Device/Emulator
```bash
./gradlew installDebug
```

### Run Unit Tests
```bash
./gradlew test
```

### Run Instrumented UI Tests
```bash
./gradlew connectedCheck
```

---

## 🎨 Key Features

- **Real-Time Whiteboard (`features/whiteboard`):** Synchronized drawing paths, sticky notes (ideas), category grouping, shape insertion, object locking, and live user cursors.
- **AI Brainstorming (`features/ai`):** Smart idea generation, risk analysis, action plan creation, content summarization, and automated grouping using local or remote AI payloads.
- **Snapshot & Session Reports (`features/sessions`):** Capture canvas snapshots, generate top-voted idea reports, and export sessions to local storage or shareable files.
- **Voting Pools (`features/votepool`):** Conduct real-time room voting sessions with custom vote budgets and live tally dialogs.
- **Secure Authentication & Billing (`core/auth`, `features/billing`):** Keycloak SSO authentication with encrypted token rotation and subscription tier enforcement.
