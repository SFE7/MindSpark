# MindSpark

MindSpark is a collaborative brainstorming and whiteboarding platform. Teams can create or join rooms, organize and discuss ideas, and use AI-assisted tools through a web client or an Android app.

## Features

- Create brainstorming rooms or join with an invite code.
- Add, categorize, comment on, and vote for ideas; use room drawings and presence features.
- Generate room-level ideas and improve a selected idea with AI; both actions returned real results during local verification.
- Save session snapshots and export room or session data. Snapshot saving and live Markdown export were verified.
- View plans, subscriptions, and billing information; a Polar sandbox checkout integration is included.
- Receive notifications from asynchronous Kafka events.
- Authenticate with Keycloak using OAuth2/OIDC. The Gateway also forwards room WebSocket traffic.

## Screenshots

These screenshots were captured from the running local web client using synthetic room content. No passwords, API keys, or local network addresses are shown, and all AI output is from real local test requests.

### 1. Rooms and invite codes

![Room list and invite code](docs/screenshots/01-room-list-invite.png)

**1** highlights the room-creation form; **2** points to the six-character join-code input. The room card below shows a previously created local demo room.

### 2. Live collaboration and drawing

![Collaborative room with numbered annotations](docs/screenshots/02-room-collaboration.png)

**1** marks the room invite code, **2** points to two connected participants, and **3** identifies a coral drawing on the shared canvas. The board also shows three categorized ideas and their vote counts.

### 3. Idea discussion

![Idea comments](docs/screenshots/03-idea-comments.png)

**1** points to two comments attached to the bike-hub idea; **2** marks the reply, edit, and delete controls; **3** identifies the comment composer.

### 4. Room-level AI tools

![Generated room ideas](docs/screenshots/04-ai-generation-results.png)

**1** marks the real brainstorming prompt and **2** points to the generated suggestions. The first suggestion has already been added to the canvas; Generate returned five real ideas from the configured Gemini provider.

### 5. Single-idea AI tools

![Real AI improvement result](docs/screenshots/05-ai-idea-tools.png)

**1** marks the improved result heading and **2** points to the revised description. The change summary and provider attribution are visible below; this is a real response to the selected demo idea.

### 6. Saved-session archive

![Saved session snapshot](docs/screenshots/06-session-snapshot-report.png)

**1** identifies the saved snapshot and its room summary; **2** points to the export menu. The card also offers an Open Report action, and the archive entry was created successfully from the local demo room.

### 7. Plans and billing

![Plans, entitlements, and billing history](docs/screenshots/07-plans-billing.png)

**1** points to the plan comparison. The page also shows the Free-plan entitlements and billing history; no invoices are present.

### 8. Admin plan management

![Admin plans and pricing](docs/screenshots/08-admin-plan-management.png)

**1** points to the plan-management table and **2** identifies the available admin actions. The table also shows prices, limits, and aggregate subscriber counts; it contains no individual subscriber details.

### 9. Notifications

![Vote-pool notification](docs/screenshots/09-notification-vote-pool-closed.png)

**1** marks the unread vote-pool notification, which names the synthetic leading idea and its vote count.

## Technology stack

| Area | Technologies and declared versions |
|---|---|
| Web | Angular 22.2.x, Angular CLI 22.2.2, TypeScript 6.0.2, Keycloak JS 26.2.x |
| Android | Kotlin 2.2.10, Android Gradle Plugin 9.4.1, Jetpack Compose BOM 2026.02.01, Android SDK 37 (minimum SDK 26) |
| Services | Java 21, Spring Boot 4.1.1, Spring Cloud Config/Discovery/Gateway |
| Notifications | Node.js 24, Express 4.21.x |
| Data and messaging | PostgreSQL 16, Kafka 3.9.0; notification-service uses a persistent SQLite database |
| Identity | Keycloak 26.4.0 |
| Observability | Prometheus 2.55.1, Grafana 11.3.0, Tempo 2.6.1 |
| Local orchestration | Docker Compose |

The web package declares npm 11.19.0. Spring Cloud versions vary by module: 2024.0.0 in the Gateway, Config Server, and Discovery Server, and 2025.1.4 in the application services.

## Architecture

```mermaid
flowchart TB
    Web[Angular web client] -->|REST and WebSocket| Gateway[Spring Cloud API Gateway]
    Android[Android Compose client] -->|REST| Gateway
    Web -->|OIDC| Keycloak[Keycloak]
    Android -->|OAuth2 / PKCE| Keycloak
    Gateway --> Backend[Collaboration backend]
    Gateway --> AI[AI service]
    Gateway --> Sessions[Session service]
    Gateway --> Subscriptions[Subscription service]
    Gateway --> Media[Media service]
    Gateway --> Notifications[Express notification service]
    Backend --> AppDB[(PostgreSQL)]
    AI --> AIDB[(PostgreSQL)]
    Sessions --> SessionDB[(PostgreSQL)]
    Subscriptions --> SubscriptionDB[(PostgreSQL)]
    Media --> MediaVolume[(Media volume)]
    Backend --> Kafka[(Kafka)]
    Subscriptions --> Kafka
    Kafka --> Notifications
    Notifications --> NotificationDB[(SQLite volume)]
    Gateway -. service discovery .-> Eureka[Eureka]
    Backend -. service discovery .-> Eureka
    AI -. configuration .-> Config[Config Server]
    Backend -. configuration .-> Config
    Services[Spring services] -->|OTLP traces| Tempo[Tempo]
    Prometheus[Prometheus] -->|scrapes metrics| Services
    Grafana[Grafana] --> Prometheus
    Grafana --> Tempo
```

The Gateway routes REST and WebSocket traffic to the registered services. Eureka handles service discovery, and the Spring services load configuration from Config Server. The backend and subscription service publish domain events to Kafka; the notification service consumes them and stores user notifications. Prometheus and Tempo provide metrics and traces for Grafana.

## Repository layout

```text
.
├── frontend/                 Angular web client
├── mobile-compose/           Kotlin / Jetpack Compose Android app
├── api-gateway/              Spring Cloud Gateway and route configuration
├── backend/                  Rooms, ideas, collaboration, and WebSocket APIs
├── ai-service/               AI endpoints and usage data
├── session-service/          Session snapshots and exports
├── subscription-service/     Plans, subscriptions, and billing
├── media-service/            Room media and attachments
├── notification-service/     Express API and Kafka consumer
├── discovery-server/         Eureka registry
├── config-server/            Spring Cloud Config Server
├── config-repo/              Externalized Spring configuration
├── infra/                    Keycloak and observability configuration
├── keycloak/                 Realm import configuration
├── postman/                  API collection and local test environment
├── scripts/                  Local stack and demo helpers
├── docs/screenshots/         Local application screenshots
├── docker-compose.yml        Local multi-service stack
├── .env.example              Environment variable template
└── DEMO.md                   Detailed local demo and API walkthrough
```

## Prerequisites

- Windows with PowerShell and Docker Desktop running Docker Compose v2.
- A local `.env` file based on `.env.example`, with local-only values filled in.
- For running the web client outside Docker: Node.js 24 and npm 11.19.0.
- For running Maven services outside Docker: JDK 21 (each service has its own Maven wrapper).
- For building/installing the Android app: JDK 21, Android Studio/SDK Platform 37, and an emulator or device. A reachable host IP is required for Android build/install tasks.

Optional integrations need their own credentials: Gemini or Groq for AI provider calls, and Polar sandbox credentials plus product IDs for checkout. They are not required to view the public landing or plan screens.

## Configuration

Copy the template and replace its placeholders with private local values:

```powershell
Copy-Item .env.example .env
```

The template documents these variable names; keep values in `.env` and never commit them:

- Host and browser/mobile access: `HOST_IP`, `PUBLIC_ORIGIN`, `CORS_ALLOWED_ORIGINS`, `KEYCLOAK_HOSTNAME`, `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_JWK_SET_URI`.
- Databases and ports: `APP_DB_USER`, `APP_DB_PASSWORD`, `APP_DB_PORT`, `AI_DB_USER`, `AI_DB_PASSWORD`, `AI_DB_PORT`, `AI_DB_NAME`, `SUBSCRIPTION_DB_USER`, `SUBSCRIPTION_DB_PASSWORD`, `SUBSCRIPTION_DB_PORT`, `SUBSCRIPTION_DB_NAME`, `SESSION_DB_USER`, `SESSION_DB_PASSWORD`, `SESSION_DB_PORT`, `SESSION_DB_NAME`, `KEYCLOAK_DB_USER`, `KEYCLOAK_DB_PASSWORD`.
- Local administration and internal calls: `KEYCLOAK_ADMIN`, `KEYCLOAK_ADMIN_PASSWORD`, `KEYCLOAK_ADMIN_CLIENT_ID`, `KEYCLOAK_ADMIN_CLIENT_SECRET`, `INTERNAL_SERVICE_SECRET`, `PGADMIN_DEFAULT_EMAIL`, `PGADMIN_DEFAULT_PASSWORD`, `GRAFANA_ADMIN_USER`, `GRAFANA_ADMIN_PASSWORD`.
- Optional integrations and image selection: `GEMINI_API_KEY`, `GROQ_API_KEY`, `POLAR_API_BASE_URL`, `POLAR_ACCESS_TOKEN`, `POLAR_PRODUCT_ID_PREMIUM`, `POLAR_PRODUCT_ID_TEAM`, `GHCR_IMAGE_PREFIX`, `IMAGE_TAG`.

For Android, set `HOST_IP` and `KEYCLOAK_HOSTNAME` to addresses reachable from the emulator, and build with the same host address using `-PhostIp=<HOST_LAN_IP>`. Keep the Keycloak issuer and the host configured in the app consistent. The emulator must use a host address it can reach rather than the default loopback host.

## Run locally

From the repository root, start the full stack:

```powershell
.\scripts\start.ps1
docker compose ps
```

The script builds and starts the Compose services, applies a temporary Eureka host override, and waits for public readiness endpoints. The services listen on these ports on the host or origin configured in `.env`:

| Component | Port |
|---|---|
| Web client | 4200 |
| API Gateway | 8080 |
| Keycloak realm | 8180 (`/realms/mindspark`) |
| Eureka | 8761 |
| Config Server | 8888 |
| Prometheus | 9090 |
| Grafana | 3000 |

To run the web client separately after starting the services it depends on:

```powershell
Set-Location frontend
npm install
npm start
```

To build and install the Android app from `mobile-compose`:

```powershell
Set-Location mobile-compose
.\gradlew.bat installDebug -PhostIp=<HOST_LAN_IP>
```

Stop the containers without deleting persistent data:

```powershell
docker compose down
```

## Tests

Run the Angular tests and production build from `frontend`:

```powershell
npm test -- --watch=false
npm run build
```

Run notification-service tests from `notification-service`:

```powershell
npm install
npm test
```

Each Spring service has its own Maven wrapper. For example, from `backend`:

```powershell
.\mvnw.cmd test
```

Run the Android unit tests from `mobile-compose`:

```powershell
.\gradlew.bat testDebugUnitTest
```

The Postman collection and its run script provide local API/integration checks; see [DEMO.md](DEMO.md) for the request sequence and known limitations:

```powershell
.\postman\run-tests.ps1
```

## API overview

Send application requests through the API Gateway on port `8080`, using the host or origin configured locally. Most application endpoints require a Keycloak bearer token.

| Route family | Purpose |
|---|---|
| `GET /api/health` | Backend health check |
| `/api/rooms/**` | Room lifecycle, membership, ideas, categories, comments, votes, drawings, attachments, and presence |
| `/api/ai/**` | AI health, usage, session summaries, and idea-assistance actions |
| `/api/sessions/**` | Saved snapshots and Markdown/session exports |
| `/api/plans/**`, `/api/subscriptions/**`, `/api/billing/**` | Plans, subscription actions, and billing history |
| `/api/media/**` | Room media upload, retrieval, and deletion |
| `/api/notifications/**` | Notification health and authenticated notification access |
| `/ws/**` | Collaboration WebSocket traffic |

The Gateway also routes administrative paths under `/api/admin/**`. See the controllers, `api-gateway` route configuration, and [DEMO.md](DEMO.md) for request details.

## Known limitations and security notes

- During local verification, Keycloak’s container health check reported `curl: command not found` even though the public realm discovery endpoint returned HTTP 200. Check the realm endpoint as well as the container health status.
- During screenshot capture, the room WebSocket showed **Connected** with two participants after the development proxy path was aligned with the Gateway’s `/ws/rooms` route. The local proxy change is in [frontend/proxy.conf.json](frontend/proxy.conf.json).
- The earlier AI and snapshot HTTP 403s were CORS preflight rejections (`Invalid CORS request`): the AI and session allowlists omitted the active browser host. Compose now appends the configured host origin even when `CORS_ALLOWED_ORIGINS` is overridden. AI Generate, AI Improve, and snapshot creation then succeeded; authentication and authorization remain enabled. A stale host/origin configuration can still cause CORS failures.
- Group, Summarize, Compare, Action Plan, Risks, and JSON/CSV/PDF exports were not exercised during this verification.
- The Polar sandbox checkout depends on valid local sandbox credentials and active product configuration; checkout was not tested.
- The repository’s tracked Keycloak realm-import fixtures include local demo credential fields. Treat those fixtures as development-only; replace/rotate demo credentials before any shared or production deployment. No credential values are reproduced here.
- External-provider availability and checkout behavior depend on locally supplied environment values.

## Authors and license

**Authors:** SFE7, yahiachokri928-hash, Elyes-B, asmaloudhaief719-creator, RimMnasser, ghaida299.

**License:** No license file is included in the repository; reuse terms are not specified.
