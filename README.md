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

Not in this sprint: RabbitMQ (S7), Keycloak (S8), full Docker (S9).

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

### Frontend (optional)

```bash
cd Frontend/dentalcare-frontend
npm install
npm start
# http://localhost:4200  (use localhost, not 127.0.0.1)
```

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
| Swagger (direct, skips Gateway) | http://localhost:8081/swagger-ui/index.html |

Prefer **Chrome** or `curl` for JSON. Safari / some IDE previews show a blank page.

```bash
curl -s http://localhost:8080/api/actes-catalogue | python3 -m json.tool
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
├── Documentation/
├── README.md
└── README-DEMO.md
```

## Stack

- Java 17 · Spring Boot 4.1.2 · Spring Cloud 2025.1.4
- Eureka · Spring Cloud Gateway · OpenFeign
- H2 (demo) · PostgreSQL (Labo, Coordination)
- Angular frontend
