# Verification summary — 24 December 2026

## Verified in the build environment

| Check | Result |
|---|---|
| Angular dependency resolution and production build | PASS (`npm install`, `npm run build`) |
| Maven multi-module Java compilation | PASS for common and all four service modules |
| Spring Boot executable JAR packaging | PASS (four service JARs repackaged successfully) |
| Order validation/idempotency unit tests | 2 passed |
| Sentinel HTTP authorization tests | 3 passed |
| Sentinel deterministic investigator tests | 3 passed |
| PostgreSQL Testcontainers duplicate-event/aggregation test | Skipped: no Docker daemon on build environment |
| XML, YAML, JSON structure parse | PASS |
| Bash startup script syntax | PASS |

**Maven test summary: 8 passed, 1 skipped, 0 failed.** The test run used Java 21 in an environment with only the runtime and compiler module (no full JDK ct.sym); Maven used `-Dmaven.compiler.release= -Dmaven.compiler.source=21 -Dmaven.compiler.target=21` for this verification. A normal Java 21 JDK uses the project's standard `mvn clean verify` command. Temporary proxy/trust configuration used for dependency downloads is not part of the archive.

## Not verified at runtime here

Docker CLI and daemon were absent, so the Compose stack was not launched in this environment. The actual Kafka/PostgreSQL event flow, container startup, controlled failure/recovery workflow, Windows PowerShell scripts, live Ollama inference, Prometheus/Grafana and PostgreSQL Testcontainers integration need local verification. A successful TypeScript build does not prove end-to-end browser/API behavior.

Run `START_SENTINEL.bat` (with Docker set up) and the provided smoke test to verify the actual local stack. Use `START_SENTINEL_AI.bat` separately to test local inference. Do not describe any unmeasured throughput, recovery time or AI accuracy as achieved.

## Intentional MVP differences from the initial proposal

- Single local Kafka broker, PostgreSQL databases, durable SQL deduplication; no Redis or Valkey needed.
- Nginx reverse proxy, role-based Basic authentication and internal fault key; no Eureka, Spring Cloud Gateway, JWT, or production IAM.
- Structured failure evidence and correlation IDs; no full distributed tracing, log index or automatic source-code diagnosis.
- Controlled application-level faults (HTTP 503, latency) and external health checks; no Toxiproxy, automated container restarts, infrastructure-level fault actuator or autonomous AI remediation.
- Optional AI and monitoring keep the default stack lighter. Grafana's Prometheus datasource is provisioned, not a full custom Grafana dashboard.
- No public deployment, real customer data, or real payment processing.
