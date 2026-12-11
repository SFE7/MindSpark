# MindSpark Oral Defense

## 1. One-Minute Project Introduction

MindSpark is a collaboration platform for rooms, ideas, comments, votes, drawings and sessions. It uses an Angular frontend and a Spring Boot microservice system. A separate Express.js notification service receives asynchronous events.

The project uses Eureka for service discovery. It uses Spring Cloud Config for shared configuration. An API Gateway sends HTTP requests to the right service. Keycloak signs users in and issues OAuth2/OIDC access tokens.

Kafka carries room and subscription events. PostgreSQL stores the main data. Docker Compose runs the services and databases. Prometheus collects metrics. Tempo collects traces. Grafana shows the two kinds of telemetry.

```text
[Angular frontend]
       |
       | HTTP + Bearer JWT
       v
[API Gateway :8080] ---> Eureka [service discovery :8761]
       |                       |
       | lb:// service names    |
       v                       v
[Backend :8082] [Subscription :8083] [Session :8084] [Media :8085]
[AI :8081]      [Notification :8086 / Express]
       |
       | Kafka room/subscription events
       v
[Kafka :9092] ---> [Notification consumer] ---> [SQLite notifications]

[Keycloak :8180] ---- validates JWT ----> all protected services
[Config server :8888] ---- sends config ----> Spring services
[PostgreSQL] [Prometheus :9090] [Tempo :3200] [Grafana :3000]
```

## Full Journey of One Request

Example: a user closes a room and waits for a notification.

1. The Angular app checks Keycloak SSO and gets a token. KeycloakAuth initializes the `frontend` client and refreshes the token. [Source: `frontend/src/app/core/auth/keycloak-auth.ts:6-30`, `frontend/src/app/core/auth/keycloak-auth.ts:32-64`]
2. Angular sends the close-room request to port 8080. The gateway receives the public `/api/**` URL.
3. The gateway matches `/api/rooms/**` to a static route. The route uses `lb://mindspark-backend`, so Eureka chooses a backend instance. [Source: `api-gateway/src/main/resources/application.yml:43-69`, `api-gateway/src/main/resources/application.yml:210-220`]
4. A circuit breaker protects the backend call. A timeout or open circuit can call the backend fallback endpoint. [Source: `api-gateway/src/main/resources/application.yml:47-57`, `api-gateway/src/main/java/com/sme/gateway/config/GatewayResilienceConfig.java:17-38`, `api-gateway/src/main/java/com/sme/gateway/controller/GatewayFallbackController.java:9-23`]
5. Backend Spring Security validates the bearer JWT with Keycloak. [Source: `backend/src/main/resources/application.properties:31-32`, `backend/src/main/java/com/sme/maintenance/security/SecurityConfig.java:39-72`]
6. The room service closes the room. It asks the subscription service for entitlement data using RestClient and an internal service key. [Source: `backend/src/main/java/com/sme/maintenance/subscription/EntitlementClient.java:28-78`]
7. After a successful database transaction, the backend sends a `mindspark.room.closed` event. It sends it only after commit. [Source: `backend/src/main/java/com/sme/maintenance/kafka/DefaultKafkaEventProducer.java:20-93`]
8. Kafka stores the event. The Express notification consumer subscribes to room, vote and subscription topics. [Source: `notification-service/src/kafka/kafkaConsumer.js:7-50`]
9. The consumer validates the event. It creates one SQLite notification for each recipient. [Source: `notification-service/src/kafka/kafkaConsumer.js:68-93`, `notification-service/src/db/notificationRepository.js:18-80`]
10. The frontend calls `/api/notifications/**`. The gateway routes it to the notification service. The Express middleware verifies a bearer JWT. [Source: `api-gateway/src/main/resources/application.yml:182-195`, `notification-service/src/middleware/authMiddleware.js:5-61`]

## Spring Boot REST

### 1. What it is

Spring Boot REST is a Java framework for HTTP APIs. It turns Java methods into web endpoints.  
Real-life analogy: a restaurant counter receives an order and sends it to the kitchen.

### 2. Why this project uses it

MindSpark uses Spring Boot for backend, gateway, discovery, config, AI, subscription, session and media services. It is used because these services share security, REST, Actuator and Resilience4j patterns. [Source: `backend/src/main/java/com/sme/maintenance/BackendApplication.java:1-20`, `ai-service/src/main/java/com/mindspark/ai/AiServiceApplication.java:1-20`, `subscription-service/src/main/java/com/mindspark/subscription/SubscriptionServiceApplication.java:1-20`]

### 3. How it works here, step by step

1. A `@SpringBootApplication` class starts the service. [Source: `backend/src/main/java/com/sme/maintenance/BackendApplication.java:1-12`]
2. A controller receives a URL and HTTP method.
3. Security checks the JWT.
4. The service layer performs business work.
5. JPA repositories read or write PostgreSQL.
6. Spring serializes the result as JSON.

Backend controllers include rooms, users, votes and comments. [Source: `backend/src/main/java/com/sme/maintenance/api/RoomController.java:1-180`, `backend/src/main/java/com/sme/maintenance/api/UserController.java:1-140`]

### 4. Files to open

- `backend/src/main/java/com/sme/maintenance/BackendApplication.java:1-12` starts the backend.
- `backend/src/main/java/com/sme/maintenance/api/RoomController.java:1-180` exposes room REST endpoints.
- `backend/src/main/java/com/sme/maintenance/security/SecurityConfig.java:39-72` defines public and protected routes.
- `backend/src/main/resources/application.properties:1-32` sets config server, Eureka and OAuth2 properties.

### 5. How to show it live

PowerShell:

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/health"
```

Expected result: JSON with `status` or similar health data. [Live state: NOT VERIFIED. Docker was not running when checked.]

### 6. Likely teacher questions

1. **What is Spring Boot REST?** Java code that receives HTTP requests and returns JSON.
2. **What is a controller?** It maps URLs to Java methods.
3. **What is a service?** It contains business logic.
4. **What is JPA?** Java tools for database entities and repositories.
5. **Why are endpoints protected?** The resource server validates Keycloak JWT tokens.
6. **How does the app become a JSON API?** Spring MVC serializes controller results to JSON.

### 7. Weak points

- The backend is still large. It is a split architecture, but it is not a pure microservice for every feature.
- Live endpoints could not be checked because Docker Desktop was not running. Marked NOT VERIFIED.
- An honest answer: "It is Spring Boot REST for the Java services. It has controllers and services. I did not verify it live today."

## Non-Spring REST

### 1. What it is

Non-Spring REST is an HTTP API made without Spring Boot. It is still REST because it uses URLs, HTTP methods and JSON.  
Real-life analogy: the Spring services are different kitchens, but Express is another kitchen using another recipe.

### 2. Why this project uses it

The notification service uses Node.js and Express. This proves that REST and event messaging can work with a non-Spring service. [Source: `notification-service/package.json:1-25`, `notification-service/src/app.js:1-54`]

### 3. How it works here, step by step

1. `createApp()` creates an Express app. [Source: `notification-service/src/app.js:11-54`]
2. Helmet and CORS middleware are added.
3. A metrics middleware records HTTP data.
4. `/api/notifications` routes require JWT verification.
5. The repository reads and writes SQLite.
6. The service returns JSON or HTTP 204.

### 4. Files to open

- `notification-service/src/app.js:1-54` creates middleware and mounts routes.
- `notification-service/src/routes/notificationRoutes.js:1-70` contains notification endpoints.
- `notification-service/src/middleware/authMiddleware.js:5-61` verifies bearer JWTs.
- `notification-service/package.json:1-25` shows Express and test dependencies.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8086/api/notifications/health"
```

Expected result: status `UP`, framework `express`, and Kafka/Eureka connection flags. Live state: NOT VERIFIED.

### 6. Likely teacher questions

1. **What is Express?** A Node.js web framework.
2. **Is it REST?** Yes, it uses HTTP URLs, methods and JSON.
3. **How is it different from Spring?** It uses JavaScript and Node middleware instead of Spring MVC.
4. **How does it store data?** It uses SQLite.
5. **How is it protected?** It verifies the Keycloak bearer JWT.
6. **Why use it?** It demonstrates a second technology and asynchronous notifications.

### 7. Weak points

- CORS code calls back with `true` in a deny branch, so it reflects origins rather than enforcing the configured list in `app.js:14-20`. This should be described as weak if asked.
- `/api/notifications/health` is public and exposes connection flags.
- Live service was not running.

## Eureka

### 1. What it is

Eureka is a service registry. Services register by name. Clients find instances through the registry.  
Real-life analogy: a phone directory lists every available office.

### 2. Why this project uses it

The gateway and Spring services use names instead of fixed IP addresses. Eureka helps client load balancing and dynamic instance discovery. [Source: `discovery-server/src/main/resources/application.yml:1-20`, `docker-compose.yml:29-63`]

### 3. How it works here, step by step

1. Discovery server starts on port 8761.
2. Spring services read the Eureka default zone.
3. They register and fetch the registry.
4. Gateway route URIs use `lb://SERVICE-NAME`.
5. Eureka plus Spring Cloud load balancing selects an instance.
6. The notification service also has a custom JavaScript Eureka registration and heartbeat. [Source: `notification-service/src/eureka/eurekaClient.js:1-99`]

### 4. Files to open

- `discovery-server/src/main/resources/application.yml:1-20` configures Eureka server mode.
- `docker-compose.yml:29-63` starts discovery and configures networking.
- `api-gateway/src/main/resources/application.yml:210-220` configures Eureka on the gateway.
- `backend/src/main/resources/application.properties:3-11` proves the backend Eureka and config imports.
- `notification-service/src/eureka/eurekaClient.js:1-99` registers the Express service.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8761/eureka/apps" -Headers @{Accept="application/json"}
```

Expected result: registered application names and instance data. Live state: NOT VERIFIED; connection refused.

### 6. Likely teacher questions

1. **What is Eureka?** A service registry.
2. **What is self-registration?** A service tells Eureka that it is available.
3. **What is fetch-registry?** A service downloads known instances.
4. **What is `lb://`?** It means load-balanced discovery by service name.
5. **Does Eureka provide health checks?** Eureka tracks status and expiry; Spring health and Eureka registration are separate concerns.
6. **What is the weak point?** The discovery server disables self-preservation, at `discovery-server/src/main/resources/application.yml:14-16`. [Source file]

### 7. Weak points

- Eureka server self-preservation is disabled.
- The notification implementation is custom JavaScript, not a Spring Eureka client.
- Live registry could not be checked.

## Config Server

### 1. What it is

Spring Cloud Config Server gives configuration to services. It reads files instead of hard-coding the same values everywhere.  
Real-life analogy: one recipe book is used by several restaurant kitchens.

### 2. Why this project uses it

It centralizes shared Eureka, Kafka, tracing and circuit breaker defaults. Each Spring service imports it at startup. [Source: `config-server/src/main/resources/application.yml:1-25`, `config-repo/application.yml:1-64`]

### 3. How it works here, step by step

1. Config server starts on 8888.
2. It uses the native profile.
3. It reads `config-repo` files.
4. A client imports `optional:configserver:${CONFIG_SERVER_URL:...}`.
5. Service-specific files override or extend shared settings.
6. Docker mounts `config-repo` read-only. [Source: `docker-compose.yml:36-59`, `config-server/src/main/resources/application.yml:6-13`]

### 4. Files to open

- `config-server/src/main/resources/application.yml:1-25` defines native config and Eureka.
- `config-repo/application.yml:1-64` stores shared Eureka, Kafka and resilience settings.
- `config-repo/api-gateway.yml:1-7` stores gateway timeouts.
- `backend/src/main/resources/application.properties:3-11` proves backend config import.
- `subscription-service/src/main/resources/application.properties:5-44` proves subscription config import and local properties.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8888/subscription-service/default"
```

Expected result: JSON with subscription-service configuration. Live state: NOT VERIFIED.

### 6. Likely teacher questions

1. **What is a config server?** A central source of configuration.
2. **What is native mode?** It reads local files instead of Git.
3. **Why is `optional:` used?** Startup can continue if the config server is unavailable.
4. **What is shared configuration?** Settings in `config-repo/application.yml`.
5. **What is service-specific configuration?** Files such as `ai-service.yml`.
6. **What happens at runtime after a config change?** This project has no verified refresh webhook or live reloading setup.

### 7. Weak points

- Config server uses a local/native repository, not Git.
- `optional:` may hide config-server outage.
- Live config endpoint was not reachable.

## API Gateway: Static and Dynamic Routes

### 1. What it is

An API Gateway is the public entry point for microservices. Static routes are written in configuration. Dynamic service lookup uses Eureka names.  
Real-life analogy: a reception desk sends a visitor to a fixed department or finds the department in a directory.

### 2. Why this project uses it

The frontend uses port 8080. The gateway hides direct service ports and applies CORS, circuit breakers and route matching. [Source: `api-gateway/src/main/resources/application.yml:1-29`, `docker-compose.yml:65-85`]

### 3. How it works here, step by step

1. The gateway starts on 8080.
2. It imports config from 8888.
3. It finds services through Eureka.
4. It checks a static route path.
5. It rewrites nothing; it forwards the original path.
6. `lb://` resolves the service name.
7. The route filter may open a circuit breaker or call a fallback.

Static route groups include `/ws/**`, `/api/users/**`, `/api/rooms/**`, AI, subscription, session, media and notifications. [Source: `api-gateway/src/main/resources/application.yml:29-203`]

There is **no static-versus-dynamic route split by two storage systems** here. The route definitions are static in YAML. Their target resolution is dynamic through Eureka `lb://` URIs. No custom `RouteDefinitionRepository` or `RouteLocator` implementation was found in `api-gateway/src/main/java`. [Source: `api-gateway/src/main/resources/application.yml:29-203`; absence checked in source directory]

### 4. Files to open

- `api-gateway/src/main/resources/application.yml:29-203` contains all static route definitions.
- `api-gateway/src/main/resources/application.yml:210-220` contains Eureka client settings.
- `api-gateway/src/main/java/com/sme/gateway/config/GatewayResilienceConfig.java:17-38` creates gateway breakers.
- `api-gateway/src/main/java/com/sme/gateway/controller/GatewayFallbackController.java:9-23` returns fallback JSON.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/health"
```

Expected result: backend health JSON through the gateway. Live state: NOT VERIFIED.

### 6. Likely teacher questions

1. **Which routes are static?** All path predicates in `application.yml`, such as `/api/rooms/**`.
2. **Which routes are dynamic?** Eureka resolves each `lb://service-name` target at runtime.
3. **Does Eureka create routes?** No. Eureka discovers instances; YAML creates routes.
4. **What is `lb:ws://`?** A load-balanced WebSocket URI for the backend.
5. **What does the fallback do?** It returns HTTP 503 with an unavailable JSON body.
6. **What is missing?** There is no verified runtime database or API for editing routes.

### 7. Weak points

- Dynamic means service discovery, not runtime route creation.
- There is a broad `/api/**` fallback route after specific routes.
- The gateway live endpoint was not reachable.

## Circuit Breaker

### 1. What it is

A circuit breaker stops repeated calls to a failing service. It has closed, open and half-open states.  
Real-life analogy: a fuse disconnects power after too many problems.

### 2. Why this project uses it

It protects AI, Polar, subscription, session, media and internal HTTP calls. It prevents long chains of failure. [Source: `config-repo/application.yml:51-64`, `api-gateway/src/main/java/com/sme/gateway/config/GatewayResilienceConfig.java:17-38`]

### 3. How it works here, step by step

1. A call uses `@CircuitBreaker` or a gateway circuit filter.
2. Resilience4j counts calls.
3. It opens after 50 percent failure in 10 counted calls.
4. It needs at least 5 calls.
5. It stays open for 15 seconds in the shared default.
6. It allows 3 calls in half-open state.
7. If calls work, it closes again. If they fail, it opens again.

Exact values:

- Shared sliding window: 10, count-based.
- Shared minimum calls: 5.
- Shared failure threshold: 50 percent.
- Shared open-state wait: 15 seconds.
- Shared half-open calls: 3.
- Automatic open-to-half-open: enabled.
- Gateway timeout: 15 seconds; AI gateway route: 60 seconds.
- Polar: 20 seconds open state.
- Subscription entitlement: 10 seconds open state, retry twice, 500 ms retry delay.
- AI read/concurrency settings: 500 ms acquire timeout and 60-second retry-after. [Source: `config-repo/application.yml:51-64`, `config-repo/api-gateway.yml:1-7`, `api-gateway/src/main/java/com/sme/gateway/config/GatewayResilienceConfig.java:17-38`, `config-repo/subscription-service.yml:5-15`, `config-repo/mindspark-backend.yml:1-15`, `config-repo/ai-service.yml:1-15`]

### 4. Files to open

- `config-repo/application.yml:51-64` shared circuit breaker default.
- `api-gateway/src/main/java/com/sme/gateway/config/GatewayResilienceConfig.java:17-38` gateway values and timeout.
- `config-repo/subscription-service.yml:5-15` Polar and Keycloak values.
- `config-repo/mindspark-backend.yml:1-15` entitlement breaker and retry.
- `config-repo/ai-service.yml:7-15` AI provider breaker.
- `backend/src/main/java/com/sme/maintenance/subscription/EntitlementClient.java:28-78` protected synchronous call.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/actuator/circuitbreakers"
Invoke-RestMethod -Uri "http://localhost:8080/fallback/backend"
```

Expected result: breaker state JSON, then HTTP 503 fallback JSON. Live state: NOT VERIFIED.

### 6. Likely teacher questions

1. **What is the sliding window?** It uses the last 10 calls.
2. **When does it open?** At 50 percent failure after at least 5 calls.
3. **What does open mean?** Calls stop and go to fallback.
4. **What is half-open?** A test state with 3 permitted calls.
5. **What is the gateway AI timeout?** 60 seconds.
6. **What is the normal gateway timeout?** 15 seconds.

### 7. Weak points

- The exact fallback behavior differs by service.
- Retry and circuit breaker values are partly split between Config Server and local properties.
- Live breaker state could not be checked.

## Synchronous Communication

### 1. What it is

Synchronous communication waits for an HTTP answer before continuing. The caller blocks at that request boundary.  
Real-life analogy: calling a colleague and waiting for their answer.

### 2. Why this project uses it

The backend asks subscription for entitlements. Session asks backend for room export. Media asks backend for room access. AI calls external model APIs. Polar uses synchronous REST. [Source: `backend/src/main/java/com/sme/maintenance/subscription/EntitlementClient.java:28-78`, `session-service/src/main/java/com/mindspark/session/client/BackendRoomClient.java:17-70`, `media-service/src/main/java/com/mindspark/media/client/BackendRoomFeignClient.java:8-19`]

### 3. How it works here, step by step

1. The caller creates a RestClient or Feign client.
2. It sends a request to a service URL or Eureka name.
3. It adds an internal service key when needed.
4. It waits for a response.
5. It maps success to a DTO.
6. A circuit breaker or exception handles failure.

**RestClient differs from RestTemplate and Feign:**

- RestClient is Spring 6's fluent synchronous HTTP API used in session, subscription and AI code.
- RestTemplate is older and is not the main client found in this project.
- Feign declares an interface and maps it to an HTTP endpoint. Media service uses `@FeignClient(name = "mindspark-backend")`.

[Source: `session-service/src/main/java/com/mindspark/session/config/RestClientConfig.java:12-27`, `subscription-service/src/main/java/com/mindspark/subscription/polar/client/PolarCheckoutClient.java:34-57`, `media-service/src/main/java/com/mindspark/media/client/BackendRoomFeignClient.java:8-19`]

### 4. Files to open

- `session-service/src/main/java/com/mindspark/session/config/RestClientConfig.java:12-27` builds RestClient.
- `backend/src/main/java/com/sme/maintenance/subscription/EntitlementClient.java:28-78` uses RestClient.
- `media-service/src/main/java/com/mindspark/media/client/BackendRoomFeignClient.java:8-19` declares Feign.
- `ai-service/src/main/java/com/mindspark/ai/provider/client/OpenAiCompatibleClient.java:108-175` uses RestClient for an external provider.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8083/internal/entitlements/NOT-A-REAL-KEYCLOAK-ID" -Headers @{"X-Internal-Service-Key"="NOT-A-SECRET"}
```

Do not use this for a real key. The exact live result is NOT VERIFIED. Prefer a health endpoint:

```powershell
Invoke-RestMethod -Uri "http://localhost:8083/api/plans/health"
```

### 6. Likely teacher questions

1. **What is synchronous communication?** Caller waits for the HTTP response.
2. **How is RestClient different from RestTemplate?** RestClient is newer and fluent; RestTemplate is older.
3. **How is RestClient different from Feign?** RestClient uses direct fluent calls; Feign uses an interface.
4. **Which client does media use?** Feign.
5. **Which client does session use?** RestClient.
6. **What protects synchronous calls?** Resilience4j, timeouts and fallback methods.

### 7. Weak points

- Synchronous calls add latency and failure dependency.
- Internal service keys are development configuration, not a replacement for full service identity.
- Live calls were not verified.

## Kafka

### 1. What it is

Kafka is an event streaming platform. Producers publish messages to topics. Consumers read those messages.  
Real-life analogy: a notice board receives messages and many readers can process them.

### 2. Why this project uses it

Kafka decouples room closure and subscription changes from notification delivery. The notification service stores notification records later. [Source: `backend/src/main/java/com/sme/maintenance/kafka/DefaultKafkaEventProducer.java:20-93`, `notification-service/src/kafka/kafkaConsumer.js:7-50`]

### 3. How it works here, step by step

1. Kafka is enabled with `mindspark.kafka.enabled=true`.
2. Producer code builds a JSON event.
3. It publishes after the database transaction commits.
4. Topics include `mindspark.room.closed`, `mindspark.vote-pool.closed` and `mindspark.subscription.changed`.
5. Notification KafkaJS subscribes to these topics.
6. It inserts one notification per recipient.
7. A unique database key prevents duplicate event/user combinations. [Source: `notification-service/src/db/notificationRepository.js:18-31`, `notification-service/src/db/notificationRepository.js:62-80`]

### 4. Files to open

- `backend/src/main/java/com/sme/maintenance/kafka/KafkaProducerConfig.java:10-38` creates KafkaTemplate.
- `backend/src/main/java/com/sme/maintenance/kafka/DefaultKafkaEventProducer.java:20-93` creates and sends events.
- `notification-service/src/kafka/kafkaConsumer.js:7-93` subscribes and stores events.
- `docker-compose.yml:376-410` configures Kafka broker.

### 5. How to show it live

```powershell
docker compose logs -f kafka notification-service
```

Expected result: broker startup and notification consumer connection logs. Live state: NOT VERIFIED; Docker daemon was not running.

### 6. Likely teacher questions

1. **What is a topic?** A category for events.
2. **What is a producer?** The code that publishes events.
3. **What is a consumer?** The code that reads events.
4. **How does it reduce coupling?** Backend does not call notification-service directly.
5. **When is an event sent?** After database transaction commit.
6. **How does it avoid duplicates?** The notification repository uses event/user uniqueness. [Source: `notification-service/src/db/notificationRepository.js:18-31`, `notification-service/src/db/notificationRepository.js:62-80`]

### 7. Weak points

- Kafka broker uses a single node and single-broker setup.
- The notification consumer retries initial connection but does not show a dead-letter topic.
- Live Kafka state could not be checked.

## Keycloak

### 1. What it is

Keycloak is an identity and access management server. It signs in users and issues JWT access tokens.  
Real-life analogy: a security desk gives visitors a signed badge.

### 2. Why this project uses it

It centralizes login for Angular and role checks for Spring and Express services. [Source: `infra/auth/compose.yaml:1-47`, `frontend/src/app/core/auth/keycloak-auth.ts:6-30`]

### 3. How it works here, step by step

1. Keycloak imports a `mindspark` realm.
2. Angular initializes the `frontend` client.
3. The app asks Keycloak for a login.
4. Keycloak returns a token.
5. Angular sends the token as `Authorization: Bearer ...`.
6. Each protected service downloads or uses the JWKS public keys.
7. Role claims become Spring authorities or frontend route checks.

### 4. Files to open

- `infra/auth/compose.yaml:1-47` starts Keycloak and Keycloak database.
- `infra/auth/import/mindspark-realm.json:1844-1856` contains realm role definitions.
- `frontend/src/app/core/auth/keycloak-auth.ts:6-64` creates the client and login methods.
- `backend/src/main/java/com/sme/maintenance/security/JwtAuthConverter.java:24-64` converts realm roles.
- `keycloak/import/mindspark-realm.json:1847-1856` contains the frontend client entry. [Source line checked]

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8180/realms/mindspark/.well-known/openid-configuration"
```

Expected result: JSON discovery document with issuer and token endpoints. Live state: NOT VERIFIED.

### 6. Likely teacher questions

1. **What is a realm?** An isolated user and role domain.
2. **What is a client?** An application registered in Keycloak.
3. **What does the frontend client do?** It signs in users and asks for tokens.
4. **What roles exist?** The project uses `admin` and `super-admin` style roles.
5. **How are roles used?** Spring maps realm roles to `ROLE_*` authorities.
6. **Can Express verify tokens?** Yes, it validates JWT issuer and JWKS signature.

### 7. Weak points

- Development config uses HTTP and disables PKCE in insecure browser contexts.
- Live admin login was not verified.
- Keycloak role setup can depend on imported realm data and environment setup.

## OAuth2

### 1. What it is

OAuth2 authorizes a client to use resources. OpenID Connect adds identity information. MindSpark uses Keycloak as the authorization server.  
Real-life analogy: OAuth2 is a signed access badge; OIDC also says who the person is.

### 2. Why this project uses it

Angular must call protected APIs. Spring and Express must verify the same token instead of creating separate passwords. [Source: `frontend/src/app/core/auth/keycloak-auth.ts:32-64`, `backend/src/main/resources/application.properties:31-32`, `notification-service/src/middleware/authMiddleware.js:5-61`]

### 3. How it works here, step by step

1. Angular redirects to Keycloak.
2. Keycloak authenticates the user.
3. Keycloak issues an access token.
4. Angular adds `Bearer` to the HTTP header.
5. Spring resource servers validate issuer and JWKS.
6. Spring converts realm roles to authorities.
7. Express also verifies issuer and signature.

### 4. Files to open

- `frontend/src/app/core/auth/keycloak-auth.ts:6-64` obtains and refreshes tokens.
- `backend/src/main/resources/application.properties:31-32` configures issuer and JWKS.
- `backend/src/main/java/com/sme/maintenance/security/JwtAuthConverter.java:24-64` extracts roles.
- `notification-service/src/middleware/authMiddleware.js:5-61` verifies tokens in Node.js.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8180/realms/mindspark/protocol/openid-connect/certs"
```

Expected result: JSON JWKS public keys. Live state: NOT VERIFIED.

### 6. Likely teacher questions

1. **What is OAuth2?** An authorization framework.
2. **What is OIDC?** Identity on top of OAuth2.
3. **What is a bearer token?** A signed token sent in the Authorization header.
4. **What is JWKS?** Public keys used to verify JWT signatures.
5. **What is a claim?** A value inside the token, such as `sub` or `realm_access.roles`.
6. **What is stateless security?** The server does not maintain a session for the JWT.

### 7. Weak points

- Live issuer discovery could not be checked.
- HTTP is used for local development.
- PKCE is disabled for insecure browser contexts.

## Docker and Secured Tests

### 1. What it is

Docker packages an app and its dependencies into containers. Docker Compose starts a group of containers. Secured tests verify authentication and authorization.  
Real-life analogy: Docker is a sealed lunch box; Compose is the menu that opens several boxes together.

### 2. Why this project uses it

Docker reproduces Eureka, Config, databases, Keycloak, Kafka and observability services. Tests check JWT roles and REST failure behavior. [Source: `docker-compose.yml:1-430`, `backend/src/test/java/com/sme/maintenance/subscription/EntitlementClientTest.java:12-58`]

### 3. How it works here, step by step

1. Compose includes auth services, application services, databases and observability.
2. Each Java service has a Dockerfile or dev Dockerfile.
3. Dependencies use health checks.
4. Services share backend, auth or frontend networks.
5. Spring tests disable Eureka in test profiles.
6. Security slice tests send mock JWT users.
7. Notification tests replace real verification with test JWT logic.

### 4. Files to open

- `docker-compose.yml:1-63` defines database and discovery/config infrastructure.
- `docker-compose.yml:65-136` defines backend and gateway.
- `docker-compose.yml:376-410` defines Kafka.
- `docker-compose.yml:412-430` defines observability.
- `backend/src/test/resources/application-test.properties:11-21` disables discovery and tracing in tests.
- `backend/src/test/java/com/sme/maintenance/subscription/EntitlementClientTest.java:12-58` tests fail-open/fail-closed behavior.
- `notification-service/test/notification.test.js:1-120` tests JWT and notification isolation.

### 5. How to show it live

```powershell
docker compose ps
```

Expected result: service names and running health states. Live state: NOT VERIFIED; Docker Desktop and daemon were unavailable.

PowerShell test commands:

```powershell
.\postman\run-tests.ps1
.\backend\mvnw.cmd -f .\backend\pom.xml test
.\notification-service\npm.cmd test
```

Postman/Newman/PowerShell relation:

- The collection is `postman/MindSpark.postman_collection.json`.
- The environment is `postman/MindSpark.local.postman_environment.json`.
- Newman executes collection requests and assertions.
- `postman/run-tests.ps1` calls `npx newman` and reports the exit code.
- Postman is the grading-friendly collection format. Newman is the command-line runner. PowerShell is the Windows wrapper. [Source: `postman/run-tests.ps1:1-32`, `postman/MindSpark.postman_collection.json:1689-1758`]

Current Newman run: 39 requests executed and 87 assertions failed; 39 requests failed. It failed because every checked host refused connection, including Keycloak, gateway and Eureka. [Checked output: run of `postman/run-tests.ps1` on 2026-12-10]

### 6. Likely teacher questions

1. **What does Docker add?** Process isolation and repeatable startup.
2. **What does Compose add?** One file starts many services.
3. **Why disable Eureka in unit tests?** Tests should not depend on the live discovery server.
4. **What is a secured test?** It supplies mock identities and checks HTTP 401/403/200 behavior.
5. **What is Postman?** A collection for HTTP requests and assertions.
6. **What is Newman?** Postman's command-line runner.

### 7. Weak points

- Docker daemon was not running during verification.
- The full Newman run cannot pass while services are stopped.
- The environment file contains local test usernames and secret values. The guide does not repeat them.
- Admin and Polar live flows could not be tested.

## External Service

### 1. What it is

An external service is a system outside the project. Polar is the external payment provider. An external AI provider is also used.  
Real-life analogy: the project is a shop; Polar is an external checkout desk.

### 2. Why this project uses it

Polar creates and confirms real sandbox checkouts. AI providers generate ideas and summaries. The project has fallback or simulated behavior when provider configuration is missing. [Source: `subscription-service/src/main/resources/application.properties:18-21`, `subscription-service/src/main/java/com/mindspark/subscription/service/SubscriptionService.java:419-481`, `ai-service/src/main/java/com/mindspark/ai/provider/client/OpenAiCompatibleClient.java:108-175`]

### 3. How it works here, step by step

1. Subscription reads Polar base URL and product settings.
2. It checks whether a token and product ID are configured.
3. If configured, it calls Polar with RestClient.
4. Polar returns checkout ID and URL.
5. If not configured, it returns simulated checkout mode.
6. AI RestClient calls OpenAI-compatible `/chat/completions`.
7. Circuit breakers and provider exceptions handle failures.

Current Polar checkout state:

- Code supports `POLAR_SANDBOX` and `SIMULATED`.
- `isPolarEnabled()` requires both an access token and at least one product ID.
- If live configuration is missing, checkout is simulated.
- The live Polar state is NOT VERIFIED because Docker and subscription-service were unavailable.
- The Newman collection expects `POLAR_SANDBOX`, but its Polar request could not run. [Source: `subscription-service/src/main/java/com/mindspark/subscription/polar/config/PolarProperties.java:12-40`, `subscription-service/src/main/java/com/mindspark/subscription/service/SubscriptionService.java:419-481`, `postman/MindSpark.postman_collection.json:1689-1758`]

### 4. Files to open

- `subscription-service/src/main/resources/application.properties:18-21` reads Polar environment settings.
- `subscription-service/src/main/java/com/mindspark/subscription/polar/config/PolarProperties.java:12-40` decides whether Polar is enabled.
- `subscription-service/src/main/java/com/mindspark/subscription/polar/client/PolarCheckoutClient.java:34-57` configures RestClient and Polar timeouts.
- `subscription-service/src/main/java/com/mindspark/subscription/service/SubscriptionService.java:419-481` chooses Polar or simulated mode.
- `postman/MindSpark.postman_collection.json:1689-1758` checks Polar checkout response.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/subscriptions/payment-config"
```

Expected result: `mode=POLAR_SANDBOX` if configured, or `SIMULATED` if not. Live state: NOT VERIFIED.

Do not print or add API credentials to PowerShell commands.

### 6. Likely teacher questions

1. **What external services are used?** Polar and OpenAI-compatible AI providers.
2. **How does RestClient call Polar?** It POSTs `/v1/checkouts/`.
3. **What is a sandbox?** A test environment for external payment behavior.
4. **What happens if Polar is missing?** The code returns simulated mode.
5. **What protects Polar calls?** RestClient timeouts and the `polarApi` circuit breaker.
6. **What is the current live state?** Polar checkout is NOT VERIFIED.

### 7. Weak points

- Live credentials and product IDs were not checked.
- The Polar access token is not stored in the Postman environment.
- The fallback can hide external misconfiguration unless the operator checks payment config.

## Prometheus, Grafana and Tempo

### 1. What it is

Prometheus stores metrics. Grafana shows metrics and traces. Tempo stores distributed traces.  
Real-life analogy: Prometheus is a counter, Tempo is a trip log, and Grafana is the dashboard.

### 2. Why this project uses it

The system needs to observe HTTP traffic, latency and service calls across microservices. The notification service also exports Node metrics and traces. [Source: `infra/observability/prometheus/prometheus.yml:1-40`, `infra/observability/grafana/provisioning/datasources/datasources.yml:1-33`, `infra/observability/tempo/tempo.yaml:1-16`]

### 3. How it works here, step by step

1. Spring services expose `/actuator/prometheus`.
2. Notification exposes `/metrics`.
3. Prometheus scrapes targets every 10 seconds.
4. Grafana uses Prometheus and Tempo as datasources.
5. Spring services export OTLP traces to Tempo.
6. Notification NodeSDK sends OTLP traces to Tempo.
7. Grafana dashboards display metrics and trace links.

### 4. Files to open

- `infra/observability/prometheus/prometheus.yml:1-40` lists scrape targets.
- `infra/observability/grafana/provisioning/datasources/datasources.yml:1-33` links Prometheus and Tempo.
- `infra/observability/tempo/tempo.yaml:1-16` enables OTLP HTTP and storage.
- `api-gateway/src/main/resources/application.yml:222-228` exposes metrics and configures health/tracing settings.
- `notification-service/src/metrics.js:1-45` creates Node metrics.
- `notification-service/src/tracing.js:1-30` creates OTLP tracing.
- `infra/observability/grafana/dashboards/mindspark-overview.json:1-300` contains Grafana overview panels.

### 5. How to show it live

```powershell
Invoke-RestMethod -Uri "http://localhost:9090/-/healthy"
Invoke-RestMethod -Uri "http://localhost:3200/ready"
Start-Process "http://localhost:3000"
```

Expected result: Prometheus healthy, Tempo ready, and Grafana opens. Live state: NOT VERIFIED.

### 6. Likely teacher questions

1. **What is a metric?** A number collected over time.
2. **What is a trace?** A record of one request across services.
3. **What is Prometheus scraping?** Prometheus calls `/metrics` endpoints.
4. **What is OTLP?** A protocol used to export traces.
5. **What is Grafana?** It visualizes metrics and traces.
6. **What data does the notification service expose?** HTTP counters, duration histogram and Node runtime metrics.

### 7. Weak points

- Prometheus retention is only 24 hours.
- Tempo retention is 24 hours.
- Docker-backed observability could not be checked.
- Grafana credential values are not included here.

## Keycloak Admin Login and Postman Status

### Current admin login state

The frontend has an `/admin/login` page. The admin guard first checks login. It then checks for `admin` or `super-admin`. [Source: `frontend/src/app/app.routes.ts:20-62`, `frontend/src/app/core/auth/admin.guard.ts:5-19`, `frontend/src/app/features/admin/pages/admin-login/admin-login.ts:177-186`]

- Live admin login: NOT VERIFIED because Keycloak port 8180 refused connection.
- Backend role endpoint logic: checked in code.
- No credential or email value is repeated here.

### Postman state

- Collection: 39 requests and 87 assertions.
- Current run: 39 failed requests and 87 failed assertions.
- Primary cause: local services were not running or Docker daemon unavailable.
- Postman itself can be shown in the collection editor.
- Newman is run through `postman/run-tests.ps1`.
- Grading sheet can accept the collection plus Newman output. The exact grading rubric was not checked. [NOT VERIFIED: rubric details beyond "Postman"]

# One-Page Cheat Sheet

## 60-second answer

"MindSpark is a microservice collaboration platform. Angular calls an API Gateway. Eureka discovers services. Config Server provides shared settings. Keycloak protects services with OAuth2 JWT. Spring Boot services use REST and Resilience4j. Kafka sends room and subscription events to a Node.js Express notification service. Docker runs all components. Prometheus and Tempo collect metrics and traces, and Grafana displays them."

## One request

`Angular -> Gateway :8080 -> Eureka -> Backend :8082 -> JWT check -> Subscription RestClient -> Kafka -> Express consumer -> SQLite -> Notification API`

## Static routes

All API Gateway YAML routes are static. Eureka makes the `lb://` targets dynamic by instance.

## Rest clients

`RestClient`: fluent Spring synchronous client.  
`RestTemplate`: older Spring synchronous client, not the main choice here.  
`Feign`: interface-based HTTP client, used by media.

## Eureka and Config proof

Spring services import Config Server. They set Eureka service URL and enabled Eureka clients. [Source: `backend/src/main/resources/application.properties:3-11`, `session-service/src/main/resources/application.properties:5-10`, `subscription-service/src/main/resources/application.properties:5-10`, `media-service/src/main/resources/application.properties:5-10`, `ai-service/src/main/resources/application.properties:5-10`]

## Circuit breaker exact values

- Count window: 10.
- Minimum calls: 5.
- Failure rate: 50%.
- Shared open wait: 15 seconds.
- Half-open calls: 3.
- Gateway normal timeout: 15 seconds.
- AI gateway timeout: 60 seconds.
- Polar open wait: 20 seconds.
- Subscription entitlement open wait: 10 seconds.
- Entitlement retry: 2 attempts, 500 ms delay.

## Live checks

```powershell
docker compose ps
Invoke-RestMethod "http://localhost:8761/eureka/apps"
Invoke-RestMethod "http://localhost:8888/subscription-service/default"
Invoke-RestMethod "http://localhost:8080/api/health"
Invoke-RestMethod "http://localhost:8180/realms/mindspark/.well-known/openid-configuration"
Invoke-RestMethod "http://localhost:8086/api/notifications/health"
Invoke-RestMethod "http://localhost:9090/-/healthy"
Invoke-RestMethod "http://localhost:3200/ready"
.\postman\run-tests.ps1
```

# Everything Marked NOT VERIFIED

The following items could not be proven from a live file or output:

1. Spring REST live response at port 8080.
2. Express notification live health response.
3. Eureka live registry on port 8761.
4. Config Server live response on port 8888.
5. API Gateway live health route.
6. Gateway live circuit-breaker state.
7. Docker Compose live service status.
8. Kafka live broker and consumer connection.
9. Keycloak live discovery document and JWKS.
10. OAuth2 live token verification.
11. Live admin login.
12. Live Polar checkout mode.
13. Live external AI provider state.
14. Prometheus live healthy state.
15. Tempo live ready state.
16. Grafana live page and dashboard.
17. Synchronous live internal-service calls.
18. Full Newman pass/fail after Docker recovery. The current run failed due refused connections.
19. Exact details of the teacher's grading sheet beyond Postman.
