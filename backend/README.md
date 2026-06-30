# FokusFlow – Full Microservices Starter

Java 21 • Spring Boot 3.4.3 • Spring Cloud Gateway • PostgreSQL • Kafka • JWT • Docker Compose

## Services
- gateway-service (8080)
- auth-service (8081)
- planner-service (8082)
- notification-service (8083)
- focus-service (8084)
- reflection-service (8085)
- preferences-service (8086)
- analytics-service (8087)
- common-security (shared)

## Quickstart
```bash
mvn -q -DskipTests package
docker compose up --build
```

## Security Tests

| SEC-Test | Angriff / Fehlerszenario | Erwartung | Aktueller Status |
|----------|--------------------------|-----------|-----------------|
| ST-01 | JWT mit veraenderter Signatur | HTTP 401; keine Weiterleitung zu Fachlogik. | Offen |
| ST-02 | Abgelaufenes JWT | HTTP 401; Client loescht Token und zeigt Login. | Teilweise: 401-UI getestet, Token selbst nicht. |
| ST-03 | JWT ohne role oder subject | HTTP 401 oder kontrollierte Minimalberechtigung. | Offen |
| ST-04 | Fremde FocusBlock-ID lesen | HTTP 403 oder 404. | Offen; aktueller Endpunkt prueft Ownership nicht. |
| ST-05 | Fremde FocusBlock-ID starten/abschliessen | HTTP 403 oder 404; keine Events. | Offen; aktueller Endpunkt prueft Ownership nicht. |
| ST-06 | Unerlaubte Origin | CORS blockiert Browserrequest. | Offen |
| ST-07 | 100+ Login-Versuche | Rate Limit / progressive Sperre. | Nicht implementiert. |
| ST-08 | Sehr lange oder ungueltige Payload | HTTP 400, keine Exception-Details. | Offen |
| ST-09 | SQL-/JSON-Injection in Textfeldern | Daten werden parametrisiert und sicher ausgegeben. | JPA reduziert SQL-Risiko; kein expliziter Test. |
| ST-10 | Secrets fehlen in Produktion | Service startet nicht mit Defaultsecret. | Nicht erfuellt; Fallback vorhanden. |
| ST-11 | Cookie aus Cross-Site-Kontext | SameSite/Secure verhindert Missbrauch. | Offen |
| ST-12 | Manipulierter X-User-Id Header | Service vertraut nur validiertem JWT. | Offen |

## Smoke test
```bash
# Login
curl -s http://localhost:8080/auth/login -H "Content-Type: application/json"   -d '{"email":"admin@example.com","password":"password"}'

# Create Focus Block
TOKEN=... # paste from login
curl -s http://localhost:8080/api/v1/focus-blocks   -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json"   -d '{"goal":"Deep work","startAt":"2025-11-04T10:00:00Z","endAt":"2025-11-04T11:00:00Z"}'

# Finish it (emits event -> analytics/notification consume)
curl -s -X PATCH http://localhost:8080/api/v1/focus-blocks/{ID}/finish   -H "Authorization: Bearer $TOKEN"

# See analytics
curl -s "http://localhost:8080/api/v1/analytics/overview?from=2025-11-01&to=2025-11-30"   -H "Authorization: Bearer $TOKEN"
```
