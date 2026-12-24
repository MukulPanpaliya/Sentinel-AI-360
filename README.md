# Sentinel AI 360 — local microservices reliability lab

**Detect. Diagnose. Recover. Verify.** A Java portfolio project for a developer with 3+ years of experience. Build and run three sample commerce services and a separate reliability platform that monitors them, tracks errors, assists investigation, and performs controlled, operator-approved recovery.

This is a **local educational lab**, not a production observability or payment system. All orders and payments are simulated; never connect it to real customer systems. No paid AI API, paid database, or paid hosting is required. Local hardware, internet for initial downloads, and electricity are your own resources.

## What to see first

1. Run the application and open http://localhost:8090.
2. Sign in as `operator` with `sentinel-demo` (default local password).
3. Go to **Chaos lab**, place a healthy order, and check **Orders & breakers**.
4. Introduce a **Payment / ERROR** fault. This changes the behavior of the actual Java payment service, not just the UI.
5. Place another demo order. It calls inventory then payment over HTTP. The payment rejects with HTTP 503. The order records the impact and safely releases a known reservation for this controlled rejection.
6. Open **Incidents**, select Payment, inspect its persisted health and Kafka evidence. Click **Investigate evidence**.
7. With AI disabled, the result is labeled RULE_BASED. With local Ollama enabled, the result is labeled LOCAL_OLLAMA or RULE_BASED_FALLBACK if unavailable.
8. Click **Approve recovery**. Sentinel resets the supported lab fault toggle, verifies service health, and records the signed-in operator and outcome. It cannot restart disconnected infrastructure by itself.
9. Inspect the order incident too. Wait at least 10 seconds for the payment circuit breaker to become eligible for half-open calls, then place new orders and see recovery.

## Windows 11 setup (16 GB RAM)

Install these free tools as needed:

- Docker Engine within WSL2 (open-source community engine); enable virtualization/WSL2. Docker Desktop may also be free for eligible personal use; check your license eligibility. Do not purchase anything to run the lab.
- IntelliJ IDEA Community Edition (for code study; optional for running containers).
- Internet for the initial Docker image, Maven, and npm downloads. Optional Ollama model download needs additional disk space. A local computer must remain on while you access the lab.

Start Docker/WSL, extract this ZIP to an ordinary writable location (for example `C:\Projects\Sentinel-AI-360`). Double-click **START_SENTINEL.bat** for the simplest setup (Docker CLI must be available from Windows). For local AI use **START_SENTINEL_AI.bat**. **STOP_SENTINEL.bat** stops the stack without deleting data. Alternatively, open **PowerShell in that folder**.

```powershell
# One-command setup: copies .env.example, builds images, starts containers, waits for Sentinel.
powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1
```

ExecutionPolicy Bypass here applies to the individual script invocation, not a machine-wide change. You can inspect the script first. If your policy disallows it, use the manual command below instead.

If Docker CLI is only available inside WSL, open the extracted folder in WSL and run:

```bash
bash scripts/start.sh
```

Manual setup from the project root:

```powershell
Copy-Item .env.example .env
docker compose up -d --build
docker compose ps
```

Visit **http://localhost:8090**. First build can take time; the command builds the Java services and Angular frontend. Default login: operator / sentinel-demo; read-only viewer / viewer-demo. Change passwords and LAB_KEY in .env if someone else can access your computer. Only the frontend is exposed to loopback; internal Docker APIs are not public. The simulated order API is available through the local reverse proxy and is not authenticated.

### Enable real AI (optional and still free)

With Docker running, use:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1 -AI
```

This starts the Ollama container, downloads the chosen model (default `qwen2.5:3b`), enables Spring AI and starts the application. Local model responses can take time on a CPU. If the model download fails, run default mode; core incident detection still works. To choose a different compatible model, edit `OLLAMA_MODEL` in the .env file before starting. No Groq, Gemini, OpenAI, or paid model API is called.

### Optional metrics

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1 -Monitoring
# or include both flags: -AI -Monitoring
```

Prometheus at http://localhost:9090, Grafana at http://localhost:3000 (admin / grafana-local by default). Grafana has a provisioned Prometheus datasource; build your own dashboard using metrics such as `http_server_requests_seconds_count` and `jvm_memory_used_bytes`. Start the monitoring and AI profiles separately if your computer is under memory pressure.

### Stop or troubleshoot

```powershell
docker compose ps
docker compose logs --tail 100 sentinel
docker compose logs --tail 100 order payment inventory
docker compose --profile ai --profile monitoring down
```

Volumes persist across ordinary shutdown. To intentionally erase all local orders, incidents, and downloaded model, first back up anything needed, then run `docker compose --profile ai --profile monitoring down -v`. This is destructive.

If port 8090 is busy, change the first port in frontend.ports in compose.yml. If PostgreSQL password changes after first startup, existing volumes retain the previous credentials; reset only if you accept data loss or change the database password manually. If a service is not ready, inspect logs rather than repeatedly restarting. The first monitor cycle is intentionally delayed 15 seconds.

## Architecture

```mermaid
flowchart TB
  A[Angular dashboard] --> P[Nginx local reverse proxy]
  P --> S[Sentinel Spring Boot API]
  P --> O[Order Spring Boot API]
  O --> I[Inventory service]
  O --> Y[Payment service]
  O --> OD[(Order DB + outbox)]
  I --> ID[(Inventory DB + outbox)]
  Y --> PD[(Payment DB + outbox)]
  OD --> K[Kafka failure topic]
  ID --> K
  PD --> K
  K --> S
  K --> DLT[Dead-letter topic]
  S --> SD[(Incident DB + audit)]
  S -->|health / controlled lab mode| O
  S -->|health / controlled lab mode| I
  S -->|health / controlled lab mode| Y
  S -->|optional Spring AI| M[Local Ollama]
  G[Prometheus / Grafana optional] --> S
  G --> O
  G --> I
  G --> Y
```

All databases use one local PostgreSQL server with separate databases. The lab uses Nginx rather than a separate Spring Cloud Gateway to reduce memory and startup complexity. PostgreSQL uniqueness constraints provide durable idempotency; Redis/Valkey isn't necessary for this implementation. The lab uses structured failure events and correlation IDs, not full OpenTelemetry tracing or log indexing.

| Module | Function |
|---|---|
| common | failure event schema, transactional outbox publisher, protected fault toggle, health endpoint |
| order-service | orders, request idempotency, synchronous downstream calls, circuit breakers, compensation |
| inventory-service | atomic reserve/release of simulated stock, duplicate reservation handling |
| payment-service | idempotent simulated payment |
| sentinel-service | Kafka consumer, durable deduplication, health polls, incident and recovery audit, Spring AI integration, role-based API |
| frontend | responsive Angular dashboard and experimental controls |
| infra | database bootstrap, optional Prometheus + Grafana |
| scripts | one-command local start and PowerShell smoke test |

## Important failure behavior

* Kafka unavailable: business services can persist failure events in PostgreSQL. The publisher retries after broker acknowledgement failures. Sentinel polls broker reachability independently. DLT handles messages that repeatedly fail consumer processing, not broker outages.
* At-least-once delivery: a publisher may crash after Kafka ACK and before deleting the row. The consumer uses `event_id` PK and wraps aggregation in the same DB transaction; duplicates don't inflate event counts.
* Latency: a payment may complete after the caller times out. The order is marked REVIEW_REQUIRED rather than charging again or blindly releasing inventory. Reconcile against the actual payment/reservation first.
* Circuit breakers: two or more calls are needed in a four-call count window; 50% observed failure opens the circuit. A 10-second wait permits two half-open trial calls. This is not one breaker per customer.
* Recovery: the AI only recommends manual checks. Only an authenticated operator can claim and reset a lab-controlled service. Health is rechecked before the incident is resolved. Recovery does not replay previous orders or guarantee production correctness.
* The outbox is persisted independently of the order status update in the current error path; this is not an end-to-end atomic order/payment Saga. A process crash can leave PROCESSING orders. Document reconciliation as a future improvement.
* The monitor checks the application-specific endpoint and database connectivity. Its measured latency is health-check latency, not end-user request latency.

## Test and explore

Java (requires a JDK 21 and Maven 3.9+, Docker for the Postgres integration test):

```bash
mvn clean verify
cd frontend
npm ci
npm run build
```

The Testcontainers integration test is skipped when no Docker daemon is available. The supplied GitHub Actions workflow builds both applications and runs Java tests; GitHub free usage is subject to plan limits. No external account is needed to run locally.

After the local stack is up, run the end-to-end smoke test:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\smoke-test.ps1
```

The smoke test writes local demo orders, creates a payment fault, waits for the incident, requests investigation and approves recovery, then verifies a new order. Start with a healthy system and sufficient stock. If your local operator password differs, pass `-Password "yourpassword"`.

Swagger: http://localhost:8090/swagger-ui/index.html (Sentinel API). The Java services also expose Springdoc inside the Docker network. Sentinel mutating endpoints require operator Basic auth and `X-Lab-Request: sentinel-ui`.

## Learn and present

- [Interview & learning guide](docs/INTERVIEW_GUIDE.md)
- [API examples](docs/API_GUIDE.md)
- [Verification status](docs/VERIFICATION.md)

The project is an educational MVP. It deliberately excludes multi-instance fault administration, TLS and production IAM, JWT/service discovery, external notifications, full distributed tracing, production payment reconciliation, Toxiproxy infrastructure-level faults, multi-broker Kafka high availability and public deployment. Add these incrementally after understanding the core system. Do not claim they are implemented.

### Automated GitHub build

The **Build and test** GitHub Actions workflow runs Maven verification and builds the Angular frontend on pushes to `main`, pull requests and manual dispatch. The successful jobs publish short-retention executable JARs and static frontend build artifacts in the workflow run. This is continuous integration, not public hosting of the Java/Kafka/PostgreSQL lab. To deploy the full working application locally use Docker Compose as described above. Do not bind demo fault controls to a public interface.
