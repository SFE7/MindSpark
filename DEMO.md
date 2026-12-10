# MindSpark microservices demo

This guide is for a local development/demo environment only. The imported Keycloak users and the passwords held in the local Postman environment are not production credentials. Do not reuse them outside this local stack.

## Start the stack

From the repository root in PowerShell:

```powershell
.\scripts\start.ps1
docker compose ps
```

The start script builds and starts the Compose stack, then waits for public readiness endpoints. It supplies a temporary Compose override that advertises Eureka instances as `host.docker.internal` so containers can reach registered services through the host-published ports. It does not change `HOST_IP`, the Keycloak issuer, `.env`, or the base Compose file.

Open these local services as needed:

| Service | URL |
|---|---|
| API Gateway | `http://localhost:8080` |
| Frontend | `http://localhost:4200` |
| Eureka | `http://localhost:8761` |
| Config Server | `http://localhost:8888` |
| Keycloak | `http://localhost:8180` |
| Prometheus | `http://localhost:9090` |
| Grafana | `http://localhost:3000` |
| Grafana metrics dashboard | `http://localhost:3000/d/mindspark-overview/mindspark-microservices-overview` |
| Grafana traces/metrics dashboard | `http://localhost:3000/d/mindspark-traces/mindspark-traces-and-metrics` |

## Run the API requests

The collection and local environment can be used in any of these three ways:

| Method | Steps |
|---|---|
| Newman (no GUI) | Run `.\postman\run-tests.ps1`, or run `npx --yes newman run .\postman\MindSpark.postman_collection.json -e .\postman\MindSpark.local.postman_environment.json`. |
| PowerShell | Use `Invoke-RestMethod` / `Invoke-WebRequest` as below. The password is prompted for and the access token is kept in a variable. |
| Optional GUI | Import `postman\MindSpark.postman_collection.json` and `postman\MindSpark.local.postman_environment.json` into Postman, Bruno, or Thunder Client, then run requests in folder order. |

This PowerShell example creates a room and exports it through the Gateway, which exercises Gateway → session-service → backend:

```powershell
$credential = Get-Credential -UserName admin
$token = Invoke-RestMethod -Method Post `
  -Uri 'http://localhost:8180/realms/mindspark/protocol/openid-connect/token' `
  -ContentType 'application/x-www-form-urlencoded' `
  -Body @{
    grant_type = 'password'
    client_id = 'postman'
    username = $credential.UserName
    password = $credential.GetNetworkCredential().Password
  }
$headers = @{ Authorization = "Bearer $($token.access_token)" }
$room = Invoke-RestMethod -Method Post `
  -Uri 'http://localhost:8080/api/rooms' `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{ name = 'MindSpark PowerShell demo room' } | ConvertTo-Json)
$export = Invoke-WebRequest -Method Get `
  -Uri "http://localhost:8080/api/sessions/rooms/$($room.id)/export?format=md" `
  -Headers $headers -UseBasicParsing
"Room {0}; export HTTP {1}" -f $room.id, $export.StatusCode
```

Node.js/npm and Docker Desktop must be available for Newman. The Polar checkout request currently fails validation; see [Known limitations](#known-limitations).

## Architecture

Docker Compose runs the Spring Boot services, the Node.js notification service, Keycloak, Eureka, Config Server, Kafka, Prometheus, Tempo, Grafana, and supporting databases. The host-published service ports are:

| Component | Host port |
|---|---:|
| Gateway | 8080 |
| AI service | 8081 |
| Backend | 8082 |
| Subscription service | 8083 |
| Session service | 8084 |
| Media service | 8085 |
| Notification service (Express/Node.js) | 8086 |
| Eureka | 8761 |
| Config Server | 8888 |
| Kafka | 9092 |
| Keycloak | 8180 |
| Prometheus | 9090 |
| Grafana | 3000 |
| Tempo HTTP API | 3200 |

The Gateway routes requests to the backend, AI, subscription, session, media, and notification services. Eureka provides service registration/discovery; the Spring services import configuration from Config Server. The session service synchronously calls the backend using Spring `RestClient` when exporting a live room. The backend publishes room-close and vote-pool-close events to Kafka; the subscription service also publishes subscription changes. The notification service consumes `mindspark.room.closed`, `mindspark.vote-pool.closed`, and `mindspark.subscription.changed`, then stores notifications for authenticated users.

The only non-Spring application service is `notification-service`, implemented with Express. The subscription service uses a REST client to call the Polar sandbox. Spring services export traces to Tempo over OTLP HTTP on port 4318; Prometheus scrapes application metrics and Grafana provisions Prometheus and Tempo data sources.

Keycloak is the issuer for OAuth2/JWT authentication. Spring converters read `realm_access.roles` and normalize roles into `ROLE_*` authorities (for example, the realm role `super-admin` satisfies `ROLE_SUPER_ADMIN`). The realm import defines realm roles `super-admin`, `admin`, `user`, `premium`, and `free`, plus the `frontend` and local Postman clients.

## Evaluation proof map

| Criterion | Code/configuration | API proof | What to show |
|---|---|---|---|
| 1. Spring REST + JSON | [RoomController.java](backend/src/main/java/com/sme/maintenance/api/RoomController.java) | `01.1` create room, then `01.2` get room | JSON response, generated `roomId` and `inviteCode`, then the same room returned by GET. |
| 2. Non-Spring REST + JSON | [notificationRoutes.js](notification-service/src/routes/notificationRoutes.js) | `02.1` Express health and `02.2` authenticated notifications | Health JSON reports `framework: "express"`; authenticated list returns JSON. |
| 3. Eureka | [DiscoveryServerApplication.java](discovery-server/src/main/java/com/sme/discovery/DiscoveryServerApplication.java) | `03.1` list registered applications | Eureka applications response includes the running services. |
| 4. Config Server | [ConfigServerApplication.java](config-server/src/main/java/com/mindspark/config/ConfigServerApplication.java) and [application.yml](config-repo/application.yml) | `04.1` fetch backend config | Config response contains non-empty `propertySources`. |
| 5. API Gateway | [application.yml](api-gateway/src/main/resources/application.yml) | `05.1`–`05.6`, one request per route family | Each Gateway request reaches the corresponding backend service and returns its expected health response. |
| 6. Circuit breaker | [GatewayResilienceConfig.java](api-gateway/src/main/java/com/sme/gateway/config/GatewayResilienceConfig.java), [application.yml](api-gateway/src/main/resources/application.yml), [GatewayFallbackController.java](api-gateway/src/main/java/com/sme/gateway/controller/GatewayFallbackController.java) | `06.1`–`06.7` | Stop AI with the demo script, run the six AI samples, and show the 503 fallback and breaker state; restart AI afterwards. |
| 7. Synchronous service communication | [BackendRoomClient.java](session-service/src/main/java/com/mindspark/session/client/BackendRoomClient.java), [SessionController.java](session-service/src/main/java/com/mindspark/session/api/SessionController.java) | `07.1` export live room | Session service returns an export after retrieving live-room data from backend. |
| 8. Kafka asynchronous communication | [DefaultKafkaEventProducer.java](backend/src/main/java/com/sme/maintenance/kafka/DefaultKafkaEventProducer.java), [kafkaConsumer.js](notification-service/src/kafka/kafkaConsumer.js), [RoomController.java](backend/src/main/java/com/sme/maintenance/api/RoomController.java) | `08.1` create, `08.2` join, `08.3` close, `08.4` poll notification | User B eventually receives the room-closed notification. Allow a short asynchronous delay; the collection retries polling. |
| 9. External REST service | [PolarCheckoutClient.java](subscription-service/src/main/java/com/mindspark/subscription/polar/client/PolarCheckoutClient.java), [application.properties](subscription-service/src/main/resources/application.properties) | `09.1` Polar sandbox checkout; `POST /api/ai/ideas/generate` as the working external-provider REST proof | Polar currently rejects its checkout payload; the AI provider call returned HTTP 200 with model metadata. |
| 10. Grafana metrics and traces | [prometheus.yml](infra/observability/prometheus/prometheus.yml), [tempo.yaml](infra/observability/tempo/tempo.yaml), [datasources.yml](infra/observability/grafana/provisioning/datasources/datasources.yml), [mindspark-overview.json](infra/observability/grafana/dashboards/mindspark-overview.json), [mindspark-traces.json](infra/observability/grafana/dashboards/mindspark-traces.json) | `10.1` Prometheus `up`, `10.2` Tempo search; open both Grafana dashboards | Keep the request-rate, p95-latency, and JVM-heap panels. The traces dashboard shows a TraceQL table of recent Gateway traces; its trace-ID links open Explore. Verified export trace `517f1057a1e869d0b56f46c3331bee82` contains Gateway, session-service, and backend spans. |
| 11. Keycloak realm and users | [mindspark-realm.json](infra/auth/import/mindspark-realm.json) | `00.1`–`00.3` token requests; `11.1` realm discovery | Realm discovery succeeds and each local token contains its assigned realm role. Keep the local-only user/password values out of the recording. |
| 12. OAuth2 authorization | [SecurityConfig.java](backend/src/main/java/com/sme/maintenance/security/SecurityConfig.java), [JwtAuthConverter.java](backend/src/main/java/com/sme/maintenance/security/JwtAuthConverter.java) | `12.1` no token, `12.2` USER, `12.3` ADMIN, `12.4` SUPER_ADMIN | The same admin endpoint returns 401, 403, and 200 for the respective requests. |
| 13. Docker and secured end-to-end | [docker-compose.yml](docker-compose.yml), [start.ps1](scripts/start.ps1), [MindSpark.postman_collection.json](postman/MindSpark.postman_collection.json) | `13.1` secured Gateway room read | Show a valid token, a secured Gateway request, and the room response; also show `docker compose ps`. |

## Ten-minute recording order

1. **0:00–0:45 — Startup/deployment.** Run `.\scripts\start.ps1`; show `docker compose ps` and the Gateway URL. Explain that the readiness script waits for all public probes.
2. **0:45–1:20 — Authentication.** Run `00.1`–`00.3`; show the role claims, not the credential values.
3. **1:20–2:00 — Spring REST.** Run `01.1` and `01.2`; point out the JSON room ID and invite code.
4. **2:00–2:30 — Non-Spring REST.** Run `02.1` and `02.2`; point out the Express framework field and protected route.
5. **2:30–3:00 — Eureka.** Run `03.1`; show registered application names.
6. **3:00–3:25 — Config Server.** Run `04.1`; show the property source response.
7. **3:25–4:15 — Gateway.** Run `05.1`–`05.6`; show each route family returning its service response.
8. **4:15–5:00 — Circuit breaker.** Run `.\scripts\stop-ai-service-demo.ps1 -Action Stop`, run folder `06 Circuit Breaker`, show the configured fallback/breaker state, then run `.\scripts\stop-ai-service-demo.ps1 -Action Start`.
9. **5:00–5:35 — Synchronous call.** Run `07.1`; explain the session-to-backend `RestClient` call.
10. **5:35–6:30 — Kafka.** Run `08.1`–`08.4`; show the eventual room-closed notification received by user B.
11. **6:30–7:00 — External service.** Run `09.1`; show the Polar sandbox validation response honestly. If it is still blocked, run `POST /api/ai/ideas/generate` with a small test prompt and show its HTTP 200/model metadata as a separate outbound-provider proof.
12. **7:00–7:50 — Observability.** Run `10.1` and `10.2`, open the [metrics dashboard](http://localhost:3000/d/mindspark-overview/mindspark-microservices-overview), then open the [traces dashboard](http://localhost:3000/d/mindspark-traces/mindspark-traces-and-metrics). The first panel is a TraceQL table. Click a trace ID to open that trace in Explore and inspect the service spans.
13. **7:50–8:35 — Keycloak and OAuth2.** Run `11.1`, then `12.1`–`12.4`; show the 401/403/200 authorization results.
14. **8:35–9:15 — Secured end-to-end.** Run `13.1`; show the token-authenticated call through Gateway.
15. **9:15–10:00 — Wrap-up.** Show the service list and summarize the Polar validation mismatch and any Newman failures rather than presenting them as passing proof.

## Local test users and roles

These are demo-only realm users: `superadmin` has `super-admin`, `admin` has `admin`, and `user` has `user`. Their imported email addresses use `mind-spark-demo.com` so the sandbox does not reject the reserved `.test` domain. Password values are held in the local collection environment and Keycloak realm import; do not copy them into documentation, recordings, or production configuration.

## Known limitations

- **Polar checkout:** `09.1` previously returned application HTTP 400 wrapping Polar HTTP 422. The Keycloak email claim now uses a non-reserved demo domain. `POLAR_ACCESS_TOKEN` and `POLAR_PRODUCT_ID_PREMIUM` are present and non-empty; the product ID is UUID-shaped. [PolarCheckoutClient.java](subscription-service/src/main/java/com/mindspark/subscription/polar/client/PolarCheckoutClient.java) sends `products: [productId]`. This matches Polar's [2026-10 checkout-session create contract](https://polar.sh/docs/api-reference/2026-10/checkouts/create-checkout-session.md); the [API changelog](https://polar.sh/docs/changelog/api) says the legacy `product_id` and `product_price_id` create formats were removed. The client does not send `Polar-Version`; Polar says requests without it use the Current API version in its [versioning docs](https://polar.sh/docs/api-reference/versioning). Therefore the reported validation asking for legacy fields does not match the documented current contract. No Polar business code was changed. In the [Polar sandbox dashboard](https://sandbox.polar.sh/dashboard), open Products, select the configured premium product, and verify that it is active and has an active price in the token's organization. The current checkout-session request does not need a separate `product_price_id` setting. If the 422 still requests legacy fields, verify the effective API version/base URL before changing the request.
- **AI provider fallback proof:** `POST /api/ai/ideas/generate` through the Gateway returned HTTP 200 with model metadata during this run. Both `GEMINI_API_KEY` and `GROQ_API_KEY` are configured and non-empty; their values are not documented or printed.
- **Trace visualization:** The Grafana trace panel was replaced with a TraceQL table using the working Explore query model. Browser verification showed trace rows and working Explore links, plus rendered request-rate, p95-latency, and JVM-heap panels. The verified export trace contained `api-gateway` (2 spans), `session-service` (7 spans), and `mindspark-backend` (5 spans).

## Troubleshooting

1. **Docker or port conflict:** Confirm Docker Desktop is running, then inspect `docker compose ps`. Check that ports listed above are not already occupied before retrying `.\scripts\start.ps1`.
2. **Gateway route or token issuer failure:** Start with `.\scripts\start.ps1` so the Eureka override is applied. Keep the local `HOST_IP`/Keycloak issuer configuration consistent; do not paste `.env` values into tickets, recordings, or this guide.
3. **Kafka notification not visible immediately:** Allow the async consumer time to process the event and run `08.4` polling again. Confirm the notification service and Kafka containers are running before repeating the create/join/close sequence.
4. **Polar checkout returns 422:** Confirm the configured sandbox product belongs to the access token's organization, is active, and has an active price. The current `/v1/checkouts/` request uses a `products` array; if the response still requires `product_id` or `product_price_id`, first confirm the API version and base URL. Get approval before changing the request body or pinning a different API version. Do not treat a failed checkout as success.
5. **Grafana traces:** Open the [traces dashboard](http://localhost:3000/d/mindspark-traces/mindspark-traces-and-metrics); the TraceQL table rows link to Explore. To show the verified room-export trace directly, open [trace 517f1057a1e869d0b56f46c3331bee82 in Explore](http://localhost:3000/explore?left=%7B%22range%22%3A%7B%22from%22%3A%22now-1h%22%2C%22to%22%3A%22now%22%7D%2C%22datasource%22%3A%22tempo%22%2C%22queries%22%3A%5B%7B%22query%22%3A%22517f1057a1e869d0b56f46c3331bee82%22%2C%22queryType%22%3A%22traceql%22%7D%5D%7D). In Explore, inspect the trace's service/resource names and expand each service's spans. To search instead, open [Explore](http://localhost:3000/explore), select Tempo, choose TraceQL, run `{ resource.service.name = "api-gateway" }`, and open the room-export trace.

## Stop and restart

Stop containers without deleting persistent volumes:

```powershell
docker compose down
```

Start again using the readiness script:

```powershell
.\scripts\start.ps1
```
