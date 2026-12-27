# MindSpark — Real-Time Collaborative Brainstorming & Whiteboard Platform

> A full-stack, microservices-based collaborative brainstorming and whiteboarding platform powered by **Angular 22**, **Spring Boot / Spring Cloud**, **Kotlin Jetpack Compose (Android)**, **Keycloak**, **Apache Kafka**, and **PostgreSQL**, with AI-powered ideation tools (Gemini & Groq), Polar Sandbox billing, and real-time WebSocket synchronization.

---

## Screenshots

### Home Page — Rooms Dashboard
<img width="1024" height="722" alt="image_6ae8003a79a28d8c" src="https://github.com/user-attachments/assets/4cfca3f6-d077-4128-8fbc-26062952145d" />

*Cosmic dark-themed landing workspace with a floating liquid-glass navigation island, "Turn bright sparks into momentum." hero section, Create a Room card, 6-character OTP invitation code join card featuring the MindSpark mascot, and a grid of active/closed rooms with owner badges, member counts, invitation codes, and quick Delete actions.*

---

### Real-Time Whiteboard Canvas
<img width="1024" height="499" alt="image_1752ec0358643c39" src="https://github.com/user-attachments/assets/9c0de302-2e11-44e1-af6b-d79ea8f61dc7" />

*Fullscreen dotted-grid collaborative canvas supporting freehand pen and highlighter strokes, shapes (triangle, circle, rectangle), draggable idea sticky notes, standalone canvas images with resize handles, live remote cursors with user labels, and soft object-locking badges ("Held by..."). Includes a floating top bar with room name editing, invitation code, connection status pill, AI toggle, Save/Export menu, Participants panel, Undo/Redo, and a bottom drawing toolbar with color swatches.*

---

### AI Brainstorming Assistant Drawer
<img width="380" height="798" alt="image_e420202b6e146294" src="https://github.com/user-attachments/assets/75aae2c1-d43b-437c-9dfc-f7381ac7b689" />

*Right-docked glassmorphic AI drawer displaying the user's tier badge (`FREE` / `PREMIUM`) and remaining daily UTC quota. Organized into Room mode (**Generate**, **Group**, **Summarize**, **Compare**) and Single Idea mode (**Improve**, **Action Plan**, **Risks**), with one-click "+ Add to canvas", "Update idea on canvas", and Copy actions.*

---

### Saved Sessions Archive
<img width="1212" height="649" alt="image_e84600a873e44dd0" src="https://github.com/user-attachments/assets/75f3aee3-208d-4a40-af31-0499637b4b4d" />

*Archive of immutable session snapshots with keyword and room filtering. Each card displays the room name, invitation code, AI summary badge, snapshot notes, metrics strip (ideas, votes, categories, participants), and quick actions to open the report, export (`.md`, `.json`, `.csv`), or delete the snapshot.*

---

### Session Detail & Printable Report
<img width="816" height="928" alt="image_44d2da67608871ed" src="https://github.com/user-attachments/assets/df5c0d6d-fcd2-4401-9894-57c39a640221" />

*Structured post-session report featuring KPI summary cards, an attached AI Summary & Action Plan callout, a Top Voted Ideas leaderboard, categorized ideas with preserved nested comments, a contributors list, multi-format export buttons, and a print-ready PDF stylesheet.*

---

### Plans & Billing
<img width="711" height="933" alt="image_1d7bee77bc95514a" src="https://github.com/user-attachments/assets/d7e5b7f5-a77f-4727-9c8f-4d3b5d111704" />

*Subscription management page showing the user's active plan entitlements, room usage progress bar, participant and AI daily quota limits, a 3-tier comparison grid (**Free**, **Premium**, **Team**), Polar Sandbox / Simulated checkout indicator badge, and a complete invoice/billing history table.*

---

### Admin Console — Platform Overview
<img width="1890" height="951" alt="image_bee2e75083c9ac9a" src="https://github.com/user-attachments/assets/b5029ade-3a4e-4ac8-a9c6-f872101d0bfd" />


*Protected management console displaying resilient, independently loaded KPI cards across Collaboration Activity (total users, active/closed rooms, ideas, votes), Revenue & Subscriptions (active paid subscribers, estimated MRR, total revenue, 30-day events), and AI Utilization (calls today UTC, active AI users, all-time calls), alongside plan distribution bars and recent billing records.*

---

### Admin Console — Plans & Subscriptions Management
<img width="1920" height="500" alt="image_cca13d3ad435c486" src="https://github.com/user-attachments/assets/a99895ad-756e-44c2-b893-4762ed890405" />
<img width="1920" height="754" alt="image_c9d1e4fcdc0c23a4" src="https://github.com/user-attachments/assets/caf3ef79-e268-4b7a-88eb-7bf648093c22" />

*Plan configuration table allowing admins to create, edit, and archive/activate subscription tiers while protecting the `FREE` plan invariants (locked at \$0 and always active). Includes a dedicated Subscriptions view for filtering, assigning/overriding plans, and canceling active subscriptions.*

---

### Admin Console — Administrator Accounts (Super-Admin)
<img width="1809" height="835" alt="image_c93cf1d71d715261" src="https://github.com/user-attachments/assets/762d0734-a769-471c-a129-50963f092081" />

*Super-admin provisioning console for creating new administrator accounts in Keycloak with temporary passwords and viewing the current realm administrator roster.*

---

### Mobile App (Android — Jetpack Compose)
<!-- TODO: Replace with GitHub-hosted screenshots of the Android app screens -->
<img width="333" height="548" alt="image_83266e7736a07398" src="https://github.com/user-attachments/assets/d23faf95-d3f4-4ae7-bedf-d36b24c80d30" />
<img width="524" height="975" alt="image_f695842932ab4e3d" src="https://github.com/user-attachments/assets/2d31966d-0e24-4a79-a245-697fc3eca741" />
<img width="317" height="677" alt="image_858ba4278fb3179f" src="https://github.com/user-attachments/assets/d706b6f1-45a1-44d9-966b-2a30a7dfdb4a" />

*Native Android client built with Jetpack Compose mirroring the web experience: Keycloak OAuth login via AppAuth with encrypted token storage, room creation/joining, pan-and-zoom collaborative whiteboard, AI assistant bottom sheet, voting pools, media attachments, session reports, billing, and notifications.*

---

## Features

### Authentication & Role Hierarchy
- Single Sign-On (SSO), registration, password updates, and account deletion powered by **Keycloak** (OIDC / OAuth2 JWT)
- Role-based access control supporting `free`, `premium`, `admin`, and `super-admin` realm roles
- Encrypted token persistence on Android via **AndroidKeyStore** AES/GCM and **DataStore**

### Real-Time Collaborative Whiteboard
- **Rooms & Governance** — Create, rename, close (read-only), reopen, delete rooms, join via 6-character invitation codes, and remove participants
- **Drawing Tools** — Select/move, freehand pen, highlighter, shapes (rectangle, circle, triangle), eraser, and Undo/Redo history
- **Ideas & Organization** — Create/edit/drag idea cards, organize into room categories, search by keyword, filter by category, and sort by newest or most voted
- **Comments & Replies** — Threaded one-level comments on ideas with live WebSocket updates
- **Presence & Live Sync** — Real-time WebSocket broadcasts for cursors, live stroke previews, card/drawing moves, soft object locking, and automatic heartbeat-based presence tracking
- **Vote Pools** — Owner-managed voting sessions with configurable per-participant vote budgets, optional multiple-votes-per-idea, live tallies, and final ranked results
- **Media & Attachments** — Upload validated PNG/JPEG/WebP images (magic-byte check, dimension cap, EXIF stripping, 5 MB limit) as idea attachments (up to 3/idea) or standalone resizable canvas images (up to 15/room)

### AI Brainstorming Assistant
- Dual-tier routing powered by **Gemini** (`FREE` tier) and **Groq** (`PREMIUM` tier) with automatic model fallback and circuit breakers
- Atomic PostgreSQL daily quota tracking (`FREE`: 10/day, `PREMIUM`: 20/day) with automatic refunds on upstream failure
- **7 AI Tools** — Generate Ideas, Improve/Expand Idea, Group Ideas thematically, Summarize Session, Action Plan, Find Risks & Mitigations, and Compare 2–4 Ideas
- Responds in the exact language of the user's input (English, French, Arabic, etc.)

### Saved Sessions & Export
- Save immutable snapshots of any room (ideas, categories, votes, comments, participants, and optional AI summary)
- Export snapshots or live rooms to **Markdown (`.md`)**, **JSON (`.json`)**, or **CSV (`.csv`)** with UTF-8 BOM and formula-injection protection
- Dedicated printable session detail report for PDF export

### Subscriptions, Billing & Notifications
- 3 default plans (**Free**, **Premium**, **Team**) enforcing active room limits, max participants per room (based on the room host's plan), and AI quotas
- **Polar Sandbox** checkout integration with server-to-server confirmation and a **Simulated Billing** fallback mode
- Automatic Keycloak `premium` realm role synchronization on subscribe, upgrade, cancel, or admin override
- Asynchronous **Kafka** event notifications (room closed, vote pool closed, subscription changed) persisted in SQLite and polled via a bell dropdown

### Admin Console
- Platform-wide KPI dashboard aggregating metrics independently from `mindspark-backend`, `subscription-service`, and `ai-service`
- Full CRUD plan management, subscription filtering/overrides/cancellations, and super-admin Keycloak account provisioning

---

## Tech Stack

| Layer | Technology |
|---|---|
| Web Frontend | Angular 22 + SCSS + Keycloak JS + Vitest |
| Mobile Frontend | Kotlin + Jetpack Compose + Material 3 + Retrofit/OkHttp + AppAuth |
| API Gateway & Discovery | Spring Cloud Gateway + Eureka Discovery Server + Spring Cloud Config Server |
| Core & Domain Services | Spring Boot (Java 21) + Resilience4j Circuit Breakers |
| Notification Service | Node.js / Express.js + KafkaJS + SQLite |
| Databases | PostgreSQL (dedicated DBs per service) + SQLite (`notification-service`) |
| Auth & Identity | Keycloak (OpenID Connect / OAuth2 Resource Server) |
| Messaging | Apache Kafka |
| AI Providers | Google Gemini & Groq (OpenAI-compatible REST API) |
| Payments | Polar Sandbox API (with Simulated Billing fallback) |

---

## Microservices Architecture

| Service | Port | Responsibility |
|---|---|---|
| `discovery-server` | `8761` | Eureka service registry and discovery |
| `config-server` | `8888` | Centralized native Spring Cloud configuration (`config-repo/`) |
| `api-gateway` | `8080` | Routing, CORS, Resilience4j circuit breakers, and untouched `/ws/**` WebSocket upgrades |
| `mindspark-backend` | `8082` | Rooms, ideas, categories, comments, votes, vote pools, drawings, presence, WebSockets, and Kafka producer |
| `ai-service` | `8081` | 7 AI brainstorming endpoints, tier routing, model fallback, and PostgreSQL daily quotas |
| `subscription-service` | `8083` | Plans, subscriptions, billing history, Polar checkout, Keycloak role sync, and admin APIs |
| `session-service` | `8084` | Immutable session snapshots and multi-format export (`.md`, `.json`, `.csv`) |
| `media-service` | `8085` | Secure image binary validation, sanitization, local volume storage, and room-scoped access checks |
| `notification-service` | `8086` | Express.js Kafka consumer, idempotent SQLite persistence, REST API, and Prometheus metrics |

---

## Database Schema

Each stateful microservice owns its isolated database schema:

| Service / Table | Description |
|---|---|
| **`mindspark-backend` (PostgreSQL)** | |
| `users` | Synced Keycloak users (`keycloak_id`, `username`, `email`, `created_at`, soft-delete) |
| `rooms` | Brainstorming rooms with unique `invitation_code`, `owner_id`, `closed` flag, and `room_members` |
| `categories` | Room-scoped idea categories |
| `ideas` | Sticky-note ideas with coordinates (`pos_x`, `pos_y`), color, title, description, author, and category |
| `comments` | Threaded comments and one-level replies linked to ideas |
| `votes` | Per-user upvotes on ideas (unique per `idea_id`, `user_id`) |
| `vote_pools` & `vote_pool_votes` | Budgeted voting sessions and cast votes per participant |
| `drawings` | Persisted pen, highlighter, and shape elements with offsets and JSON payloads |
| `idea_attachments` & `canvas_images` | Metadata linking ideas and canvas positions to uploaded media IDs |
| **`ai-service` (PostgreSQL)** | |
| `ai_usage` | Atomic per-user daily UTC request counters (`user_id`, `usage_day`, `request_count`) |
| **`subscription-service` (PostgreSQL)** | |
| `plans` | Subscription tier definitions, pricing, limits, and active status |
| `subscriptions` | Active/canceled/expired user subscriptions (with optional `polar_subscription_id`) |
| `billing_records` | Immutable invoice snapshots with `external_checkout_id` idempotency |
| **`session-service` (PostgreSQL)** | |
| `session_snapshots` | Frozen room JSON payloads, metadata counts, notes, and optional AI summaries |
| **`notification-service` (SQLite)** | |
| `notifications` | Idempotent per-user notifications keyed by `UNIQUE(event_id, user_id)` |

---

## Authors

- **Ilyes Belkahia**
- **Ahmed Trabelsi**
- **Asma Loudhaief**
- **Yahia Chokri**
- **Rim Mnasser**
- **Ghaida Farhaoui**

---

## License

This project is for educational purposes.
