# API exploration

Base address: http://localhost:8090. Open Swagger at /swagger-ui/index.html.

For Sentinel APIs the default username/password are operator:sentinel-demo. Change them in .env for your own use. Use PowerShell or curl. Mutating Sentinel calls require header X-Lab-Request: sentinel-ui.

```bash
curl -u operator:sentinel-demo http://localhost:8090/api/sentinel/overview
curl http://localhost:8090/api/orders
curl http://localhost:8090/api/orders/breakers
curl -X POST http://localhost:8090/api/orders -H "Content-Type: application/json" \
  -d '{"id":"61d407d3-b9a4-4bfb-9c4d-47cc910f4754","sku":"HEADPHONES","quantity":1}'
# Reuse same order UUID and payload to demonstrate idempotency.
curl -u operator:sentinel-demo -X POST http://localhost:8090/api/sentinel/faults \
  -H "Content-Type: application/json" -H "X-Lab-Request: sentinel-ui" \
  -d '{"service":"payment","mode":"ERROR"}'
```

Copy the open payment incident ID from overview into the following commands:

```bash
ID="<incident-uuid>"
curl -u operator:sentinel-demo "http://localhost:8090/api/sentinel/incidents/$ID"
curl -u operator:sentinel-demo -X POST -H "X-Lab-Request: sentinel-ui" \
  "http://localhost:8090/api/sentinel/incidents/$ID/investigate"
curl -u operator:sentinel-demo -X POST -H "X-Lab-Request: sentinel-ui" \
  "http://localhost:8090/api/sentinel/incidents/$ID/recover"
```

Only use the final recovery request after you have reviewed the incident.

### Data inspection

```bash
docker compose exec postgres psql -U sentinel -d sentinel -c "SELECT service,status,event_count FROM incidents;"
docker compose exec postgres psql -U sentinel -d payment -c "SELECT count(*) FROM outbox;"
docker compose exec postgres psql -U sentinel -d payment -c "SELECT order_id,status FROM payments;"
docker compose exec postgres psql -U sentinel -d inventory -c "SELECT sku,quantity FROM stock;"
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --list
docker compose logs --tail 100 payment order sentinel
```

For IntelliJ: open root pom.xml as a Maven project and set Project SDK to Java 21. The default Docker deployment runs services inside containers; use the container logs for debugging or add temporary loopback port mappings for individual services when you want to debug from IntelliJ. The default environment variables for non-container Spring applications are in each application.yml. If running from IntelliJ instead of containers, expose PostgreSQL/Kafka on localhost with suitable Kafka advertised-listener configuration and set URLs explicitly. Do not expose lab controls to the public internet.
