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

Import `postman/MindSpark.postman_collection.json` and `postman/MindSpark.local.postman_environment.json` into Postman, select the local environment, and run requests in folder order. The Newman runner is:

```powershell
.\postman\run-tests.ps1
```

Node.js/npm and Docker Desktop must be available. The Newman run currently reports the Polar checkout request as failed; see [Known limitations](#known-limitations).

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

| Criterion | Code/configuration | Postman proof | What to show |
|---|---|---|---|
| 1. Spring REST + JSON | [RoomController.java](backend/src/main/java/com/sme/maintenance/api/RoomController.java) | `01.1` create room, then `01.2` get room | JSON response, generated `roomId` and `inviteCode`, then the same room returned by GET. |
| 2. Non-Spring REST + JSON | [notificationRoutes.js](notification-service/src/routes/notificationRoutes.js) | `02.1` Express health and `02.2` authenticated notifications | Health JSON reports `framework: "express"`; authenticated list returns JSON. |
| 3. Eureka | [DiscoveryServerApplication.java](discovery-server/src/main/java/com/sme/discovery/DiscoveryServerApplication.java) | `03.1` list registered applications | Eureka applications response includes the running services. |
| 4. Config Server | [ConfigServerApplication.java](config-server/src/main/java/com/mindspark/config/ConfigServerApplication.java) and [application.yml](config-repo/application.yml) | `04.1` fetch backend config | Config response contains non-empty `propertySources`. |
| 5. API Gateway | [application.yml](api-gateway/src/main/resources/application.yml) | `05.1`–`05.6`, one request per route family | Each Gateway request reaches the corresponding backend service and returns its expected health response. |
| 6. Circuit breaker | [GatewayResilienceConfig.java](api-gateway/src/main/java/com/sme/gateway/config/GatewayResilienceConfig.java), [application.yml](api-gateway/src/main/resources/application.yml), [GatewayFallbackController.java](api-gateway/src/main/java/com/sme/gateway/controller/GatewayFallbackController.java) | `06.1`–`06.7` | Stop AI with the demo script, run the six AI samples, and show the 503 fallback and breaker state; restart AI afterwards. |
| 7. Synchronous service communication | [BackendRoomClient.java](session-service/src/main/java/com/mindspark/session/client/BackendRoomClient.java), [SessionController.java](session-service/src/main/java/com/mindspark/session/api/SessionController.java) | `07.1` export live room | Session service returns an export after retrieving live-room data from backend. |
| 8. Kafka asynchronous communication | [DefaultKafkaEventProducer.java](backend/src/main/java/com/sme/maintenance/kafka/DefaultKafkaEventProducer.java), [kafkaConsumer.js](notification-service/src/kafka/kafkaConsumer.js), [RoomController.java](backend/src/main/java/com/sme/maintenance/api/RoomController.java) | `08.1` create, `08.2` join, `08.3` close, `08.4` poll notification | User B eventually receives the room-closed notification. Allow a short asynchronous delay; the collection retries polling. |
| 9. External REST service | [PolarCheckoutClient.java](subscription-service/src/main/java/com/mindspark/subscription/polar/client/PolarCheckoutClient.java), [application.properties](subscription-service/src/main/resources/application.properties) | `09.1` Polar sandbox checkout | Show the outbound checkout attempt and response. The current sandbox call is rejected; it is not a successful checkout proof. |
| 10. Grafana metrics and traces | [prometheus.yml](infra/observability/prometheus/prometheus.yml), [tempo.yaml](infra/observability/tempo/tempo.yaml), [datasources.yml](infra/observability/grafana/provisioning/datasources/datasources.yml), [mindspark-overview.json](infra/observability/grafana/dashboards/mindspark-overview.json), [mindspark-traces.json](infra/observability/grafana/dashboards/mindspark-traces.json) | `10.1` Prometheus `up`, `10.2` Tempo search; open both Grafana dashboards | Prometheus target/metric panels and Tempo search results. The traces dashboard is provisioned, but the trace viewer panel is currently not verified to render a trace in the UI. |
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
11. **6:30–7:00 — External service.** Run `09.1`; show the actual Polar sandbox response and explain the current 422 limitation honestly.
12. **7:00–7:50 — Observability.** Run `10.1` and `10.2`; open the metrics dashboard, then show Tempo search. The provisioned trace viewer issue is described below; do not claim a multi-service trace is proven.
13. **7:50–8:35 — Keycloak and OAuth2.** Run `11.1`, then `12.1`–`12.4`; show the 401/403/200 authorization results.
14. **8:35–9:15 — Secured end-to-end.** Run `13.1`; show the token-authenticated call through Gateway.
15. **9:15–10:00 — Wrap-up.** Show the service list and summarize the Polar and trace-viewer limitations rather than presenting them as passing proof.

## Local test users and roles

These are demo-only realm users: `superadmin` has `super-admin`, `admin` has `admin`, and `user` has `user`. Password values are held in the imported local Postman environment and Keycloak realm import for the local demo; do not copy them into documentation, recordings, or production configuration.

## Known limitations

- **Polar checkout:** `09.1` reaches the Polar sandbox but currently fails with HTTP 400 from the application wrapping a Polar HTTP 422. The live validation reported a rejected demo email domain and missing `product_id`/`product_price_id`. Existing configuration key names are `POLAR_API_BASE_URL`, `POLAR_ACCESS_TOKEN`, `POLAR_PRODUCT_ID_PREMIUM`, and `POLAR_PRODUCT_ID_TEAM`. Valid sandbox configuration alone does not address the missing request fields; changing that payload would require an application change outside the permitted scope.
- **Trace visualization:** Prometheus reported all configured scrape targets UP, and the Tempo search API returned traces. The provisioned Grafana trace viewer panel remained in a loading state during UI verification; Grafana also logged gRPC attempts against the Tempo HTTP endpoint. No multi-service trace with spans from at least two services was verified. Do not claim that part of the rubric is complete.

## Troubleshooting

1. **Docker or port conflict:** Confirm Docker Desktop is running, then inspect `docker compose ps`. Check that ports listed above are not already occupied before retrying `.\scripts\start.ps1`.
2. **Gateway route or token issuer failure:** Start with `.\scripts\start.ps1` so the Eureka override is applied. Keep the local `HOST_IP`/Keycloak issuer configuration consistent; do not paste `.env` values into tickets, recordings, or this guide.
3. **Kafka notification not visible immediately:** Allow the async consumer time to process the event and run `08.4` polling again. Confirm the notification service and Kafka containers are running before repeating the create/join/close sequence.
4. **Polar checkout returns 422:** Confirm the existing Polar key names above are configured for the sandbox, then inspect the sanitized validation response. The application request currently lacks fields the sandbox requires; do not treat a failed checkout as success.
5. **Grafana trace panel stays loading:** Metrics and Tempo HTTP search can be checked independently with `10.1` and `10.2`. The trace panel and multi-service propagation remain unverified; use the Tempo search API as the available proof and report the UI limitation.

## Stop and restart

Stop containers without deleting persistent volumes:

```powershell
docker compose down
```

Start again using the readiness script:

```powershell
.\scripts\start.ps1
```
