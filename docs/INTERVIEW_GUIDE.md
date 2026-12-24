# Sentinel AI 360: learn the code, then defend it

## Your 5-minute live demo

- **0:00–0:45:** Present the problem: production engineers must investigate failures across multiple dependent services. Show the healthy service cards.
- **0:45–1:30:** Create a healthy simulated order. Explain REST calls, stock reservation, payment and separate databases.
- **1:30–2:30:** Inject payment ERROR. Create an order, open the incident, and show evidence linked by correlation IDs. Retry a small number of orders to observe the breaker.
- **2:30–3:30:** Investigate. Explain that Spring AI receives stored evidence; it does not have permission to execute actions. If AI is off, label rule-based mode honestly.
- **3:30–4:30:** Approve recovery, verify checks, and show the recovery audit. Explain that a timeout does not prove a payment failed, and uncertain orders require reconciliation.
- **4:30–5:00:** Explain outbox at-least-once semantics, duplicate handling and limitations. Show tests and commit history.

## Read the code in this order

| Day | Study | Exercise |
|---|---|---|
| 1 | OrderController | Trace one request from validation to PostgreSQL, inventory and payment. |
| 2 | InventoryController & PaymentController | Explain unique keys, atomic stock update and idempotent retries. |
| 3 | FaultSwitch & LabController | Predict what ERROR and LATENCY do, then reproduce each. |
| 4 | Outbox & FailureEvent | Stop Kafka locally, generate a failure, inspect logs and restore Kafka. |
| 5 | IncidentStore & EventListener | Explain dedupe transaction and partial unique index. |
| 6 | ServiceMonitor & KafkaConfig | Explain health check independence and DLT versus broker outage. |
| 7 | Investigator & SentinelController | Compare AI and deterministic fallback, operator permissions and verification. |
| 8 | Angular main.ts & app.html | Follow API call and dashboard refresh, examine HTTP errors. |
| 9 | Tests & Docker Compose | Run tests; change fault conditions and record observations. |
| 10 | Architecture | Draw the system from memory. Explain three trade-offs without Copilot. |

## Java/Spring interview questions and example answers

Answers describe code in this repository. Use them only after you have run the corresponding features and can explain them.

1. **Why microservices?** The order, inventory, payment and reliability responsibilities are independent processes. I can simulate failure in one without modifying the others. Tradeoff: remote calls, latency and consistency.
2. **What happens during a payment timeout?** The order service has a bounded read timeout. A late payment could have succeeded, so I mark it REVIEW_REQUIRED rather than retrying it blindly or releasing stock.
3. **What is a circuit breaker?** A short-term protection against repeated failing dependency calls. Resilience4j watches a count window, opens, waits, then permits trial calls. The breaker is local to the order-service instance.
4. **Why use Kafka?** Incident events are decoupled from the live customer request. The reliability consumer can process events asynchronously and the broker retains events.
5. **Why use an outbox?** Store the event in PostgreSQL first so a temporary broker outage doesn't discard it. A scheduled publisher waits for acknowledgement before deleting the row. Current error paths are not atomically coupled to every business status transition.
6. **Can Kafka events be duplicated?** Yes, if the publisher crashes between broker ACK and deleting the outbox row. IncidentStore inserts the unique event ID and aggregates the incident in the same database transaction.
7. **Is your system exactly once?** No. Delivery is at-least-once, and the event aggregation is idempotent. Exactly-once across independent service databases and Kafka is not claimed.
8. **How are concurrent stock updates protected?** PostgreSQL performs an atomic guarded UPDATE; the reservation ID has a unique constraint. The stock operation and reservation state use one transaction.
9. **Why not use synchronized for distributed idempotency?** The JVM lock affects one process. The database unique constraint protects multiple processes using the same database. The current fault toggle is intentionally instance-local.
10. **How do you handle a malformed Kafka message?** Retry handler, then the dead-letter topic after exhausted retries. If the broker is unavailable, messages cannot be sent to a DLT; publisher retains the DB outbox.
11. **How do you avoid duplicate incidents during concurrent evidence arrival?** A partial unique index allows at most one active incident per service. An upsert increments its event count after the unique event is inserted.
12. **Why health checks as well as Kafka events?** A crashed service may emit nothing. External polling can detect a service or broker being unreachable even without an emitted event.
13. **How is AI integrated?** Spring AI ChatClient calls local Ollama. It receives limited recent structured events and current health; its output is advisory and clearly labeled. If disabled or unreachable, deterministic rules still work.
14. **What if model hallucination occurs?** Evidence is shown separately, the model is asked to express uncertainty, and no model output is passed to a recovery executor. Only one supported lab action is approved by an operator.
15. **What security exists?** Stateless Basic auth with BCrypt-stored password hashes for the Sentinel API, viewer/operator route roles, explicit header for mutating requests, internal lab key, and loopback-only reverse proxy. No JWT or TLS, so not production.
16. **How do you avoid concurrent recovery?** A DB compare-and-set updates an OPEN incident to RECOVERING. One caller wins. The service verifies the reset and records audit status; interrupted recovery is reopened on Sentinel restart.
17. **How do you handle Kafka broker failure?** Health check goes DOWN and the incident is recorded directly in DB. Persistent outbox rows retry. On restoration check broker reachability, outbox delivery and consumer results.
18. **How do you test?** Plain unit tests for rules and validation, mocked security tests, PostgreSQL Testcontainers for duplicate handling, a local end-to-end smoke script.
19. **What would improve this?** A durable Saga state machine for unknowable payments, integration test coverage of concurrent reservations, a multi-publisher outbox lease, rate limiting, OpenTelemetry, actual failure injection with Toxiproxy, service identity and alert routing.
20. **How do you prove the result?** Reproduce faults, measure latency and time to detection/recovery, use screenshots and saved logs. Report your own results, not made-up throughput numbers.

## Practical experiments (sandbox only)

| Experiment | Expected behavior | Evidence to collect |
|---|---|---|
| Healthy checkout | COMPLETED | order ID and response |
| Payment ERROR | 503; failed order and release | incident event, order status |
| Repeated payment rejection | breaker opens | breaker state from Orders & breakers |
| Payment LATENCY | timeout and REVIEW_REQUIRED | correlation ID, later potential payment |
| Stop Kafka using docker compose stop kafka | broker DOWN; business outbox retains events | health, outbox count, logs |
| Restart Kafka using docker compose start kafka | outbox publisher retries | event arrives, unique event ID |
| Disable Ollama | RULE_BASED or RULE_BASED_FALLBACK | investigation source |
| Viewer attempts mutation | 403 | HTTP response |
| Approved reset | verified if service and health healthy | recovery audit |

Do not run load tests against other people's systems. Measure within this isolated lab.

### Resume description (only use after implementation and your own demonstration)

Sentinel AI 360 — Local Microservices Reliability Lab

- Implemented isolated Java 21/Spring Boot microservices with Apache Kafka, PostgreSQL and a persistent failure-event outbox.
- Designed durable event deduplication, incident aggregation, circuit breakers and controlled recovery with an audited operator approval flow.
- Integrated Spring AI with local Ollama for evidence-based investigation, with an explicit rule-based fallback.
- Built an Angular dashboard to monitor service health, inspect events and simulate business-service faults.

Replace generic claims with real measured results when you have them.
