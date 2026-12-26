# DentalCare

Dental care pathway platform — microservices (AWD module).

**Friday demo script:** [README-DEMO.md](README-DEMO.md)

## Team

| Member | Service |
|---|---|
| Nour El Houda Trabelsi | Agenda Clinique |
| Arij Yousfi | Dossier Médical |
| Seifeddine Alaimi | Laboratoire & Prothèses |
| Ahmed Bejaoui | Plan de Traitement & Devis |
| Ahmed Guesmi | Odontogramme & Actes |
| Youssef Ayachi | Suivi Post-opératoire |

## Run everything with Docker (recommended)

Needs Docker Desktop only. The first build takes several minutes (Maven and npm download everything once).

```bash
cd "/Users/ahmedbejaoui/Desktop/projet awd/DentalCare"
docker compose up -d --build
docker compose ps          # wait until the services are running
docker compose logs -f plan-traitement   # follow one service
docker compose down        # stop (add -v to also delete the databases)
```

| What | URL | Login |
|---|---|---|
| Angular front-end | http://localhost:4200 | `ahmed` / `ahmed123` (admin) or `amine` / `amine123` (user) |
| API Gateway | http://localhost:8080 | Bearer token from Keycloak |
| Eureka | http://localhost:8761 | - |
| Keycloak console | http://localhost:8180 | `admin` / `admin` |
| RabbitMQ console | http://localhost:15672 | `guest` / `guest` |

In Docker, Odontogramme and Suivi use **MySQL**, and the five other services use **PostgreSQL**. Each service has its own database, and the data survives a restart.

The 7 services publish no port: they are only reachable through the gateway, with a token. Swagger for all of them: http://localhost:8080/swagger-ui.html (in the app, open the user menu, choose "Copier le token", then paste it in "Authorize").

`docker/postgres/init.sql` only runs on an empty volume. If your `postgres` volume is older, create the missing databases once:

```bash
for db in dossier_medical plan_traitement agenda_clinique; do docker exec postgres createdb -U dentalcare "$db"; done
```

To run the services with Maven instead, start only the infrastructure in Docker:

```bash
docker compose up -d keycloak rabbitmq mysql postgres
```

## What you need

- **Java 17**
- **Maven 3.9+**
- **PostgreSQL** for Laboratoire and Coordination only  
  DB user/password: `dentalcare` / `change-me-postgres`  
  Databases: `laboratoire_protheses`, `coordination_intelligente`
- Optional: Node.js for the Angular frontend

Dossier, Plan, Agenda, Odontogramme and Suivi use **H2 in-memory** by default (seeded at startup).

## Architecture

```text
Browser / curl
      │
      ▼
API Gateway :8080  ──lb://──►  microservices
      │                              ▲
      └──────── Eureka :8761 ────────┘
```

Gateway follows **AWD Atelier 6**: `@EnableDiscoveryClient`, Java `RouteLocator` with `lb://…`, DEBUG logs, Random LB on `plan-traitement`, unified Swagger at http://localhost:8080/swagger-ui.html (see `Backend/api-gateway`).

OpenFeign (service-to-service):

- Odontogramme → Dossier (consent, contraindications)
- Odontogramme → Suivi (open follow-up when a protocol exists)
- Suivi → Dossier (risk factors)
- Agenda → Plan (act duration; local fallback if Plan is down)

Circuit breaker (Resilience4j) around these calls: after at least 3 calls, if half of them fail, the circuit opens for 15 s and the fallback answers immediately. A 4xx answer (for example 404, no medical record) is a business answer and does not open the circuit.

A prescription has no fallback: if dossier-medical is down, the allergies cannot be checked, so it is refused with a 503 and nothing is saved.

Shared configuration (`config-server`, port 8888): the 7 services import `Backend/config-server/src/main/resources/config/application.properties` at startup. The import is `optional`, so they also start without it. Check: `/actuator/info` of a service shows `"configuration":"config-server"`.

RabbitMQ (asynchronous, topic exchange `dentalcare.plan.events`):

| Event (routing key) | Producer | Consumer | Effect |
|---|---|---|---|
| `plan.accepte` | Plan de Traitement (`PATCH /api/plans/{id}/accepter`) | Agenda Clinique (queue `agenda.plans`) | The acts to book are saved and listed by `GET /api/rdv/a-planifier`, until an appointment is booked |
| `plan.etape.realisee` | Plan de Traitement (`POST /api/plans/{id}/etapes/{etapeId}/realiser`) | Suivi Post-opératoire (queue `suivi.etapes-realisees`) | A follow-up is opened automatically when a protocol exists for the act (e.g. `DEVIT` → `DEVITALISATION`) |
| `plan.etape.realisee` | same | Agenda Clinique (queue `agenda.plans`) | The act leaves the list of acts to book |
| `plan.abandonne` | Plan de Traitement (`PATCH /api/plans/{id}/abandonner`) | Agenda Clinique (queue `agenda.plans`) | The remaining acts leave the list of acts to book. Booked appointments are kept: the plan page reminds you to cancel them |

Agenda Clinique uses one queue for its three events, because a queue keeps the order: after an outage, "act done" is never handled before "plan accepted".

Events are sent after the database commit. If RabbitMQ is down, the plan action still succeeds and the failure is logged. Consumers ignore duplicates (idempotent).

Keycloak (security, realm `dentalcare`, see [keycloak/README.md](keycloak/README.md)):

- The gateway is an OAuth2 resource server: no token or a bad token gives **401**.
- `DELETE /api/**` needs the `admin` role, otherwise **403**.
- Swagger, `GET /docs/*/api-docs`, `/eureka/**` and `/actuator/health` stay public. The rest of `/docs/**` is denied, because those routes lead to every URL of a service.
- For a demo without Keycloak: start the gateway with `SECURITY_ENABLED=false`.

Docker: one Dockerfile per service, `docker-compose.yml` at the root (see above).

## Ports

| Service | Port |
|---|---:|
| Eureka | 8761 |
| API Gateway | 8080 |
| Dossier Médical | 8081 |
| Plan de Traitement | 8082 |
| Agenda Clinique | 8083 |
| Odontogramme & Actes | 8084 |
| Laboratoire & Prothèses | 8085 |
| Suivi Post-opératoire | 8086 |
| Coordination Intelligente | 8087 |
| Angular frontend | 4200 |

## How to launch

Always: **Eureka → services → Gateway**.

### Recommended: external Terminal.app windows

Opens one macOS Terminal window per service (works outside Cursor):

```bash
cd "/Users/ahmedbejaoui/Desktop/projet awd/DentalCare"
chmod +x scripts/start-terminals.sh
./scripts/start-terminals.sh
```

Press Enter when Eureka shows the 7 services UP — the script then opens the Gateway.

### Manual (any Terminal)

In each window, load Java 17 first:

```bash
source scripts/env-java17.sh
```

```bash
# 1. Discovery
cd Backend/eureka-server && mvn spring-boot:run

# 2. Business services (separate terminals)
cd Backend/dossier-medical && mvn spring-boot:run
cd Backend/plan-traitement && mvn spring-boot:run
cd Backend/agenda-clinique && mvn spring-boot:run
cd Backend/odontogramme-actes && mvn spring-boot:run
cd Backend/laboratoire-protheses && mvn spring-boot:run
cd Backend/suivi-postoperatoire && mvn spring-boot:run
cd Backend/coordination-intelligente && mvn spring-boot:run

# 3. Gateway last
cd Backend/api-gateway && mvn spring-boot:run
```

Background (no windows): `./scripts/start-s5.sh`

### Frontend

Needs Keycloak running (`docker compose up -d keycloak`) and the gateway.

```bash
cd Frontend/dentalcare-frontend
npm install
npm start
# http://localhost:4200  (use localhost, not 127.0.0.1)
```

You are sent to the Keycloak login page first. The app then calls only the gateway, with your token.
Screens: treatment plans (create, propose, accept, realise steps, invoices), act catalog, and read-only pages for the other services.

## Second instance (load balancing demo)

After the main stack is UP, open 2nd instances in Terminal.app (`9081`–`9087`):

```bash
./scripts/start-second-instances.sh
```

Or one service manually:

```bash
source scripts/env-java17.sh
cd Backend/plan-traitement
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=9082
```

**Important:** H2 services do **not** share data across instances.  
Create via Gateway → GET may hit the other instance → **404**.  
For CRUD/Swagger demos, keep second H2 instances **closed**.  
Labo + Coordination share PostgreSQL → two instances are fine.  
Show Eureka `(2)` for the load-balancing story, then stop the extras before CRUD.

## Quick checks

| Check | URL |
|---|---|
| Eureka UI (all apps UP) | http://localhost:8761 |
| Gateway health | http://localhost:8080/actuator/health |
| Example via Gateway | http://localhost:8080/api/dossiers/patient/patient-ahmed |
| Swagger (all services, through the gateway) | http://localhost:8080/swagger-ui.html |
| Swagger (direct, Maven runs only) | http://localhost:8081/swagger-ui/index.html |

Prefer **Chrome** or `curl` for JSON. Safari / some IDE previews show a blank page.

The gateway now asks for a Keycloak token. Get one, then call the gateway:

```bash
TOKEN=$(curl -s -d client_id=dentalcare-gateway -d client_secret=dentalcare-gateway-secret \
  -d grant_type=password -d username=ahmed -d password=ahmed123 \
  http://localhost:8180/realms/dentalcare/protocol/openid-connect/token | python3 -c 'import sys,json;print(json.load(sys.stdin)["access_token"])')
curl -s -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/actes-catalogue | python3 -m json.tool
```

After a restart, wait ~5–10 s before calling the Gateway so it refreshes Eureka.

## Demo patient

Seeded demo patient: **`patient-ahmed`**.

Full teacher walkthrough (reads, Feign 409 proofs, proposition approval): see **[README-DEMO.md](README-DEMO.md)**.

Do **not** approve proposition **4** until you are in front of the teacher.

## Project layout

```text
DentalCare/
├── Backend/
│   ├── eureka-server/
│   ├── api-gateway/
│   ├── dossier-medical/
│   ├── plan-traitement/
│   ├── agenda-clinique/
│   ├── odontogramme-actes/
│   ├── laboratoire-protheses/
│   ├── suivi-postoperatoire/
│   ├── coordination-intelligente/
│   └── config-server/
├── Frontend/dentalcare-frontend/
├── keycloak/          (realm export, imported by Docker)
├── docker/            (database init scripts)
├── docker-compose.yml
├── Documentation/
├── README.md
└── README-DEMO.md
```

## Stack

- Java 17 · Spring Boot 4.1.2 · Spring Cloud 2025.1.4
- Eureka · Spring Cloud Gateway · OpenFeign · RabbitMQ · Keycloak
- MySQL (Odontogramme, Suivi) · PostgreSQL (the other services) · H2 (tests and Maven runs)
- Angular frontend (keycloak-js)
- Docker · Docker Compose
