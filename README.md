# DentalCare

Dental care pathway platform — microservices (AWD module).

**Demo script:** [README-DEMO.md](README-DEMO.md)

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
git clone https://github.com/SeifAL111/DentalCare.git
cd DentalCare                     # all the commands below start from this folder
docker compose up -d --build      # works from Backend/ too: the services are in Backend/docker-compose.yml
docker compose ps          # every service must be "healthy"
docker compose logs -f plan-traitement   # follow one service
docker compose down        # stop (add -v to also delete the databases)
```

Each container has a health check, and Compose waits for it: databases, RabbitMQ, Eureka and the config-server first, then the 7 services, and the front-end after the gateway and Keycloak. When the command ends, http://localhost:4200 answers.

If MySQL or PostgreSQL already runs on your computer, ports 3306 and 5432 are taken. Create `docker-compose.override.yml` next to `docker-compose.yml` (and the same file in `Backend/` if you start from there). Do not commit it:

```yaml
services:
  mysql:
    ports: !override ["3307:3306"]
  postgres:
    ports: !override ["5433:5432"]
```

| What | URL | Login |
|---|---|---|
| Angular front-end | http://localhost:4200 | `ahmed` / `ahmed123` (admin). One account per role: see the table in "Keycloak" below |
| API Gateway | http://localhost:8080 | Bearer token from Keycloak |
| Eureka | http://localhost:8761 | - |
| Keycloak console | http://localhost:8180 | `admin` / `admin` |
| RabbitMQ console | http://localhost:15672 | `guest` / `guest` |
| Grafana (monitoring) | http://localhost:3000 | `admin` / `admin` |
| Prometheus | http://localhost:9090/targets | - |
| Zipkin (tracing) | http://localhost:9411 | - |
| Mailpit (e-mails to patients) | http://localhost:8025 | - |

In Docker, Odontogramme and Suivi use **MySQL**, and the five other services use **PostgreSQL**. Each service has its own database, and the data survives a restart.

The 7 services publish no port: they are only reachable through the gateway, with a token. Swagger for all of them: http://localhost:8080/swagger-ui.html (in the app, click your name at the bottom of the left menu, choose "Copier le token", then paste it in "Authorize").

`docker/postgres/init.sql` only runs on an empty volume. If your `postgres` volume is older, create the missing databases once:

```bash
for db in dossier_medical plan_traitement agenda_clinique; do docker compose exec postgres createdb -U dentalcare "$db"; done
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
- Plan → Odontogramme (absent teeth: an act on an absent tooth is refused with 409; if Odontogramme is down, the plan continues without this check)
- Agenda → Plan (act duration; local fallback if Plan is down)
- Coordination → Agenda (find the appointment and a free slot, move the appointment)
- Coordination → Plan (read the act catalogue, create the draft plan when a proposition of the agent Clinique is approved)

Circuit breaker (Resilience4j) around these calls: after at least 3 calls, if half of them fail, the circuit opens for 15 s and the fallback answers immediately. A 4xx answer (for example 404, no medical record) is a business answer and does not open the circuit.

A prescription has no fallback: if dossier-medical is down, the allergies cannot be checked, so it is refused with a 503 and nothing is saved.

Shared configuration (`config-server`, port 8888): the 7 services import `Backend/config-server/src/main/resources/config/application.properties` at startup. The import is `optional`, so they also start without it. Check: `/actuator/info` of a service shows `"configuration":"config-server"`.

RabbitMQ (asynchronous). One topic exchange per producer, one queue per consumer and per producer:

| # | Event (routing key) | Exchange | Producer | Consumers (queue) and effect |
|---:|---|---|---|---|
| 1 | `plan.accepte` | `dentalcare.plan.events` | Plan de Traitement | Agenda (`agenda.plans`): acts to book. Laboratoire (`labo.plans`): one order per crown |
| 2 | `acte.realise` | `dentalcare.actes.events` | Odontogramme | Plan (`plan.actes`): the step is done and invoiced. Suivi (`suivi.actes`): opens the follow-up if it does not exist |
| 3 | `prothese.prete` | `dentalcare.labo.events` | Laboratoire | Agenda (`agenda.labo`): "Prothèse prête" badge. Coordination (`coordination.labo`): audit line and message in the patient's conversation |
| 4 | `prothese.en.retard` | `dentalcare.labo.events` | Laboratoire (checked every 20 seconds) | Coordination (`coordination.labo`): asks Agenda with OpenFeign, then proposes "Reporter la pose" or "Relancer le laboratoire" |
| 5 | `creneau.libere` | `dentalcare.agenda.events` | Agenda (appointment cancelled or moved) | Coordination (`coordination.agenda`): proposes "Prévenir le patient" if someone on the waiting list got the 15-minute offer, else only an audit line |
| 6 | `suivi.complication.suspectee` | `dentalcare.suivi.events` | Suivi (answer above the threshold) | Agenda (`agenda.suivi`): books one urgent slot. Coordination (`coordination.suivi`): warns the dentist |
| 7 | `suivi.patient.sans.reponse` | `dentalcare.suivi.events` | Suivi (checked every hour) | Coordination (`coordination.suivi`): proposes "Relancer le patient" |
| 8 | `suivi.controle.prevu` | `dentalcare.suivi.events` | Suivi (checked every hour) | Coordination (`coordination.suivi`): sends the J+1 or J+3 reminder e-mail |
| 9 | `suivi.cicatrisation.confirmee` | `dentalcare.suivi.events` | Suivi (follow-up closed) | Plan (`plan.suivi`): unlocks the next step on the same tooth |

**Who accepts the quotation.** The patient, with their own account: "Plans & devis" → "Voir le plan" → "Accepter le devis". Without an account, a patient says yes at the clinic or by phone, and a member of the team records it: "Accord donné à la clinique". The quotation keeps the date, the account (read from the token, never from the request) and which of the two it was (`accepteLe`, `acceptePar`, `accord`). A patient gets 403 on the plan of another patient, and has no other write on plans.

**Booking the sessions.** Once the plan is accepted, a person books each session ("Agenda clinique", panel "Actes à planifier"), or the team clicks "Réserver toutes les séances" (`PATCH /api/plans/{id}/reserver-seances`): Agenda books all the sessions itself, in order, one per day, with the same dentist. If it cannot, the plan stays accepted and shows the reason. `PATCH /api/plans/{id}/accepter?reserver=true` still does both at once, for the team, with the undo below. After an act, the same tooth waits for the delay of the catalogue; a crown also waits 14 days for the laboratory.

Other messages: `plan.etape.realisee` (Agenda removes the act, Suivi opens the follow-up), `plan.abandonne` (Agenda removes the acts, Laboratoire cancels the orders not yet in production) and the three messages of the Saga below.

**Messages to the patient** ("Centre de coordination", tab "Messages aux patients"): a ready prosthesis writes one directly. For the rest, the proposition contains the exact text, and the patient's message is created only when a person approves it. The J+1 and J+3 reminders also go out by themselves, once per check, and say nothing about the act or the patient's health.

In Docker, each message is also sent as an e-mail to **Mailpit**, a local test mailbox: open http://localhost:8025 to read it. The address is a demonstration one (`<patientId>@example.com`) and Mailpit never forwards anything, so no e-mail reaches the Internet. If Mailpit is stopped, the message is kept with "Échec de l'e-mail" and nothing else fails. `NOTIFICATIONS_EMAIL=false docker compose up -d` turns it off; with Maven it is off by default and the page says "E-mail non envoyé". To see a J+1 reminder without waiting a day: `POST /api/suivis/envoyer-rappels?suiviId=<id>&date=<tomorrow>`.

**Agent Secrétaire** ("Centre de coordination", agent "Secrétaire", button "Message d’un patient"): the staff enters a message received from a patient, and a proposition arrives a few seconds later. Urgent words (pain, bleeding, fever) never go to the model. See [the diagram](Documentation/Diagrams/06-agent-secretaire.md).

**Agent Clinique** ("Plans & devis", button "À partir d’une note"): the dentist types a note, the model lists the acts and the teeth, and Java refuses the answer if an act or a tooth was added or forgotten. The result is a proposition; a dentist approves it, and only then is the plan created, as a draft. There is no fixed rule behind it: without a safe answer, the plan is written by hand. See [the diagram and the measure](Documentation/Diagrams/07-agent-clinique.md).

**Saga: undo when the laboratory or the agenda refuses**

```text
Plan  --plan.accepte-->             Laboratoire (all laboratories are suspended)
Plan  <--prothese.commande.refusee-- Laboratoire
Plan: ACCEPTE -> PROPOSE, date and name of the acceptance erased, reason shown on the plan

Plan  --plan.accepte-->             Agenda (accepter?reserver=true, but one session has no free slot: none is kept)
Plan  <--agenda.reservation.refusee-- Agenda
Plan: ACCEPTE -> PROPOSE, same undo

Plan  --plan.acceptation.annulee--> Agenda (removes the acts, cancels their appointments) and Laboratoire (cancels the orders)
```

There is no central coordinator: each service reacts to a message (choreography). When the problem is solved, the plan can be accepted again. If the treatment has already started (`EN_COURS`), the plan is kept and only the reason is shown.

Rules shared by all services:

- Events are sent **after the database commit**. If RabbitMQ is down, the action still succeeds and the failure is logged. That message is then lost, except `prothese.en.retard`, which is sent again at the next check.
- Consumers are **idempotent**: the same message received twice acts once. One act opens one follow-up, even though Odontogramme calls Suivi with OpenFeign and two events also announce it.
- If a consumer is stopped, its messages wait in its queue.
- A message that fails is tried again 3 times, then stored in the queue `dentalcare.erreurs`.
- Agenda uses one queue for the four plan events, because a queue keeps the order: after an outage, "act done" is never handled before "plan accepted".
- Propositions come from an AI agent or from a fixed rule; the page shows which one (IA or REGLE). A person always approves them. Approving "Reporter la pose" really moves the appointment; if Agenda refuses (409) or is down (503), the proposition stays waiting.

Healing: after `DEVIT` or `EXTRACTION`, the next step on the **same tooth** is locked. It opens again when the follow-up is closed, when the healing delay is over, or with the button "Débloquer".

Keycloak (security, realm `dentalcare`, see [keycloak/README.md](keycloak/README.md)):

- The gateway **and each of the 7 services** are OAuth2 resource servers: no token or a bad token gives **401**, even when a service is called directly. See `config/SecurityConfig.java` in each service.
- `DELETE /api/**` needs the `admin` role, otherwise **403**. The gateway checks the URL; the service checks the method with `@PreAuthorize("hasRole('admin')")`.
- **5 roles** (Keycloak client `dentalcare-gateway`), checked by the gateway and again in the `SecurityConfig` of each service:

  | Role | Demo account | Rights |
  |---|---|---|
  | `admin` | `ahmed` / `ahmed123` | Everything, including delete |
  | `dentiste` | `dentiste` / `dentiste123` | Everything, except delete |
  | `assistant` | `assistant` / `assistant123` | Like the dentist, but no care: no act, prescription, tooth correction, step done or unlocked, follow-up closed |
  | `prothesiste` | `prothesiste` / `prothesiste123` | Only `/api/laboratoires` and `/api/protheses` |
  | `patient` | `patient-paul-henry` / `paul123`, `patient-ahmed` / `patient123` | Reads their own plans, appointments and messages (`?patientId=` must be their user name) and accepts their own quotation. Nothing else |

  The first role `user` (`amine` / `amine123`) stays, with the same rights as before: everything except delete.
- OpenFeign calls carry a token (`JetonFeignInterceptor`): the token of the connected user, or the token of the service account `dentalcare-services` (Client Credentials, no role) when the call starts from a RabbitMQ message or a scheduled task.
- The person who approves or refuses a proposition is read from the token (`preferred_username`), never from the request.
- RabbitMQ messages carry no token: the broker has its own login.
- Swagger, `GET /docs/*/api-docs`, `/eureka/**` and `/actuator/health` stay public. The rest of `/docs/**` is denied, because those routes lead to every URL of a service.
- In a service, `/actuator/health`, `/actuator/info` and Swagger are public, and `/h2-console` only when the database is H2.
- For a demo without Keycloak (Maven runs): start the gateway **and the services** with `SECURITY_ENABLED=false`.

Actuator (each service): `health` with details, `info` and `metrics` (`metrics` needs a token). Eureka receives the real health: a service whose database is down becomes `DOWN` (up to about one minute later). RabbitMQ, the config server and Keycloak do not count, because the service still answers without them.

Docker: one Dockerfile per service, and `Backend/docker-compose.yml`. The `docker-compose.yml` at the root only includes it, so the same command works from both folders.

Errors: Plan de Traitement, Coordination and Dossier Médical answer with Problem Details (RFC 9457, `application/problem+json`): `type`, `title`, `status`, `detail`, `instance`.

Ollama (container `ollama`) runs the small language model of the three agents, Laboratoire, Secrétaire and Clinique (`qwen2.5:1.5b`). The first start downloads it once (about 1 GB, after an image of 6 GB). It uses about 1.5 GB of memory during an answer, limited to 2 GB. It is optional: `docker compose stop ollama` and a fixed rule makes the propositions of the first two; the agent Clinique answers 422 and the plan is written by hand. Details: [coordination-intelligente](Backend/coordination-intelligente/README.md).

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
| Config server | 8888 |
| Keycloak | 8180 |
| RabbitMQ (messages / console) | 5672 / 15672 |
| MySQL | 3306 |
| PostgreSQL | 5432 |
| Prometheus | 9090 |
| Grafana | 3000 |
| Zipkin | 9411 |
| Mailpit | 8025 |

In Docker, the 7 services and the config server publish no port on the computer.

## How to launch without Docker (Maven)

With Docker, nothing here is needed. With Maven, always: **Eureka → services → Gateway**.

### With one command

Starts Eureka, the 7 services, then the gateway, in the background:

```bash
./scripts/start-s5.sh
```

On Windows: `powershell -ExecutionPolicy Bypass -File scripts\start-all.ps1` (stop with `scripts\stop-all.ps1`).

### Manual (any Terminal)

In each window, choose Java 17 first (macOS; on another system, set `JAVA_HOME` to a JDK 17). With a newer Java, Laboratoire and Coordination do not compile:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
```

```bash
# 1. Discovery
cd Backend/eureka-server && mvn spring-boot:run

# 2. Business services (separate terminals, each from the project folder)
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

### Frontend

Needs Keycloak running (`docker compose up -d keycloak`) and the gateway.

```bash
cd Frontend/dentalcare-frontend
npm install
npm start
# http://localhost:4200  (use localhost, not 127.0.0.1)
```

You are sent to the Keycloak login page first. The app then calls only the gateway, with your token.
Screens (left menu): dashboard, patient files, treatment plans, agenda, odontogram and acts, laboratory, post-operative follow-up, coordination centre with the three agents, notifications and settings. The menu depends on the role in the Keycloak token.

The dental arch (`features/odontogram/arcade-dentaire.ts`) is an SVG of the 32 teeth with their FDI numbers. It reads `GET /api/odontogrammes/{patientId}` and adds the steps of the plans. It is used on the home page, on a plan, in "Nouveau plan" and in "Enregistrer un acte". Click a tooth, or use Tab, the arrow keys and Enter. The font and the drawings are in the project, so the page works without Internet.

The login page is a Keycloak theme: `keycloak/themes/dentalcare` (our CSS on top of the built-in theme).

## Second instance (load balancing demo)

With Docker, from the project folder:

```bash
docker compose up -d --no-recreate --scale plan-traitement=2
```

Eureka shows `PLAN-TRAITEMENT` with 2 instances, and the gateway chooses one at random for each request. Both use the same PostgreSQL database, so they give the same answers. One more instance takes about 650 MB of memory. Back to one instance:

```bash
docker compose up -d --no-recreate --scale plan-traitement=1
```

With Maven, start the service a second time on another port:

```bash
cd Backend/plan-traitement
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=9082
```

**Important:** with Maven, each instance has its own H2 database in memory. A plan created on one instance can give **404** on the other: stop the second one before a CRUD demo.

## Monitoring: Prometheus and Grafana

- Each service and the gateway publish their measures on `/actuator/prometheus` (Micrometer). This page needs a token, like the rest: without one it answers 401.
- Prometheus reads them every 5 seconds inside the Docker network, with the token of the service account `dentalcare-services`. Its list of services is fixed (`Backend/monitoring/prometheus.yml`): a stopped service leaves Eureka, but it must stay visible here.
- Grafana loads its dashboard from `Backend/monitoring/grafana`: services running or stopped, circuit breakers, requests per second, response time, errors and Java memory.

To show it, open Grafana, then stop a service. It becomes red after about 5 to 10 seconds:

```bash
docker compose stop dossier-medical
```

```bash
docker compose start dossier-medical
```

After 30 seconds, the alert `ServiceArrete` also appears in the panel "Alertes en cours" and on `http://localhost:9090/alerts`. The rules are in `Backend/monitoring/alertes.yml` (stopped service, open circuit breaker). There is no Alertmanager: an alert is shown, it is not sent.

The last panels show the agenda: appointments by status, emergencies, waiting list, and double bookings refused (409). To test the rules without starting the application:

```bash
docker run --rm --entrypoint promtool -v "$PWD/Backend/monitoring:/m:ro" prom/prometheus:v3.17.0 test rules /m/tests/alertes-test.yml
```

If Keycloak is stopped, Prometheus cannot get a new token and shows every service as stopped after a few minutes.

## Tracing: Zipkin

One click in the application can cross several services. Zipkin shows the whole path, with the time spent in each one.

- Traced: the gateway, Plan de Traitement, Agenda, Odontogramme and Laboratoire (`spring-boot-starter-zipkin`: Micrometer Tracing with Brave). Dossier, Suivi and Coordination do not send traces.
- The gateway starts the trace. Its number travels in the HTTP header `traceparent`, through OpenFeign (`feign-micrometer`), and in the headers of the RabbitMQ messages.
- The circuit breaker makes its call in another thread: `ClientsFeignConfig` of Plan de Traitement copies the trace there, next to the user's token.
- In Docker, every request is traced. To keep 10 % only: `TRACING_SAMPLING=0.1 docker compose up -d`. With Maven and in the tests, nothing is sent (`ZIPKIN_ENABLED=true` turns it on).
- Zipkin is optional: if it is stopped, the services answer as before and the traces of that time are lost. It keeps them in memory, so a restart empties it.

To see one: open Zipkin, "+" → `serviceName` → `plan-traitement`, "Run query", then "Show" on a line.

## Online demonstration: Odontogramme on KillerCoda

`Backend/cloud/docker-compose.yml` runs one service, Odontogramme, with its MySQL database on a small Linux machine in the browser. The steps, in French, are in `Backend/cloud/README.md`. It runs alone, without Keycloak: demonstration data only.

## Kubernetes

`Backend/kubernetes/laboratoire-protheses` runs the laboratory service in Kubernetes: two pods, their own PostgreSQL, three probes and one Service. The steps, in French, are in `Backend/kubernetes/README.md`. The rest of the platform stays in Docker Compose.

## Continuous integration and delivery

`.github/workflows/ci.yml` runs on each push and pull request: the tests of the 8 back-end services, Eureka and the config-server (one job for each), then the tests and the build of the front-end. The tests use H2, so no database, RabbitMQ or Keycloak is needed.

Maven Central sometimes refuses a download (429): the workflow tries the downloads three times and runs at most five services at once. A failing test is never run again.

**Delivery:** after all the tests, a push on `main` or a version tag (`v2.0`) builds the 11 Docker images and publishes them on GitHub's registry, `ghcr.io/seifal111/dentalcare/<service>`. `main` gives the tags `main` and `sha-<commit>`; `v2.0` gives `v2.0` and `latest`. Another branch or a pull request publishes nothing. The job uses the token that GitHub creates for it, so there is no password to store. This part runs for the first time at the first push on `main` or the first tag.

## Test with Postman

Import `Documentation/DentalCare.postman_collection.json`, then run the folders in order. "1. Connexion" stores the tokens of `ahmed` and `amine` in variables.

- Folders 2 to 5 show 401, 403, the main scenario and the Problem Details errors. The scenario creates one plan and abandons it at the end.
- Folders 6 to 12 cover every operation of the 7 services, one folder per service. They use a new test patient (`patient-postman-…`), so the demo patients do not change. Run folder 6 first: it creates this patient. Some test data stays, because an act, a prescription or a medical record cannot be deleted.

## Quick checks

| Check | URL |
|---|---|
| Eureka UI (all apps UP) | http://localhost:8761 |
| Gateway health | http://localhost:8080/actuator/health |
| Example via Gateway | http://localhost:8080/api/dossiers/patient/patient-ahmed |
| Swagger (all services, through the gateway) | http://localhost:8080/swagger-ui.html |
| Swagger (direct, Maven runs only) | http://localhost:8081/swagger-ui/index.html |

Prefer **Chrome** or `curl` for JSON. Safari / some IDE previews show a blank page.

The gateway and the services ask for a Keycloak token. Get one, then call the gateway:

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

The waiting proposition on a new Docker database is number **1**. Do **not** approve it until you are in front of the teacher.

## Écarts par rapport à la conception de la validation 1

Conception : `Documentation/DentalCare_Dossier_Technique_Conception.pdf`. Les 7 microservices et leur découpage n'ont pas changé.

| Prévu | Réalisé | Raison |
|---|---|---|
| 3 agents IA : Secrétaire, Clinique, Laboratoire | Les 3, avec Spring AI et un modèle local (Ollama). L'agent Clinique lit une note écrite, sans dictée vocale. Les autres propositions viennent de règles fixes | Un petit modèle local se trompe parfois : Java vérifie chaque réponse, et une personne approuve |
| L'agent appelle les API lui-même, comme des outils | Java lit l'agenda, puis donne la liste au modèle | Le petit modèle n'appelait pas les outils et inventait sa réponse (6 essais). Donner les données d'abord est fiable |
| Base de connaissances avec pgvector | Absente | L'agent choisit dans une liste de créneaux : il n'a pas de documents à chercher |
| 5 rôles : PATIENT, DENTISTE, ASSISTANT, PROTHESISTE, ADMIN | Oui, en minuscules, avec en plus le premier rôle `user` | `user` garde les droits du début, pour ne pas changer la démonstration |
| Règles liées à un rôle (ordonnance et clôture d'un suivi par le dentiste, un prothésiste limité à son laboratoire) | Oui pour le dentiste. Le prothésiste voit les commandes de tous les laboratoires | Le compte Keycloak n'est pas lié à un laboratoire |
| H2 pour Dossier Médical, Plan et Agenda | PostgreSQL dans Docker, H2 pour les tests et le lancement avec Maven | H2 en mémoire perd les données au redémarrage |
| Saga : l'agenda planifie les séances tout seul | Oui, après l'accord du patient, avec le bouton « Réserver toutes les séances ». Sinon, une personne choisit les créneaux | Le patient doit être d'accord avec les heures : la clinique choisit |
| Le patient reçoit le devis et l'accepte | Oui, avec son compte. L'équipe peut aussi enregistrer un accord donné à la clinique, avec le nom de la personne | Un patient sans compte doit pouvoir accepter |
| Le patient est prévenu par e-mail et SMS | Le message est gardé dans l'application (page « Messages aux patients ») et envoyé par e-mail à Mailpit, une boîte de test locale. Pas de SMS | Le dossier médical n'a pas d'adresse e-mail : l'adresse est une adresse de démonstration |
| Prestataire de paiement externe | Absent. Le devis, l'échéancier et les factures existent | Service externe payant, hors du sujet du module |
| Agenda : un praticien compétent pour l'acte | La compétence est écrite dans le catalogue, mais aucun service ne la vérifie | L'agenda ne connaît pas les compétences des praticiens. La personne qui réserve choisit |
| Plan : un délai minimum entre toutes les étapes | Seulement après une dévitalisation ou une extraction, sur la même dent | Les autres délais du catalogue ne sont pas une cicatrisation (par exemple l'attente du laboratoire) |
| Une étape n'est planifiable qu'après la cicatrisation confirmée | On peut réserver avant, mais pas valider l'étape : si l'acte est quand même saisi dans l'Odontogramme, il y reste, et le plan ne le compte pas et ne le facture pas. L'étape s'ouvre aussi quand le délai est passé | Le rendez-vous se prend souvent à l'avance |
| Suivi : protocole renforcé si le patient a un facteur de risque | Le suivi est marqué « renforcé », mais les jours et les seuils ne changent pas | Les valeurs renforcées doivent être fixées par un dentiste |
| Suivi : le patient est relancé, puis signalé | Un e-mail de rappel part le jour du contrôle (J+1, J+3). Sans réponse, il est signalé à la coordination, qui propose de l'appeler | L'e-mail reste dans Mailpit, pas de SMS |
| Dossier Médical : traitements en cours | Absents. Les antécédents et les allergies existent | Le contrôle d'une ordonnance utilise seulement les allergies |
| Proposition : état EXECUTEE | La proposition s'arrête à APPROUVEE et garde le résultat de l'action | L'action est faite au moment de l'approbation : les deux états arrivent ensemble |
| Audit : outils appelés par l'agent | L'audit garde l'événement, la proposition, la raison et la décision | L'agent n'appelle pas d'outil |
| Prothèse prête : rendez-vous de pose, ou proposition de l'agent | L'acte est marqué « prothèse prête » dans l'agenda, et la coordination écrit un message | L'agent traite seulement le retard |
| Compte de service limité à la lecture | Il n'a aucun rôle et notre code lit seulement avec lui, mais Keycloak ne bloque pas une écriture | Il faudrait un rôle de plus sur chaque POST et PATCH |
| `POST /api/assistant/messages` | `POST /api/assistant/messages` pour le message d'un patient, `/conversations/{id}/messages` pour une conversation, `/plans` pour la note du dentiste | Trois usages différents |
| Un espace pour chaque rôle, dont le patient | Le menu suit le rôle. Le patient voit ses plans, ses rendez-vous et ses messages, et accepte son devis | La liste d'attente, les offres et la réponse à un suivi restent faites par la clinique ou dans Swagger |
| Bonus : traçage distribué des requêtes | Fait avec Zipkin, sur la Gateway et 4 services (Plan, Agenda, Odontogramme, Laboratoire) | Ces services suffisent pour suivre l'acceptation d'un plan |
| Bonus : dictée vocale | Non faite | Bonus |

Ajouts qui n'étaient pas prévus : un config-server, un circuit breaker sur tous les appels OpenFeign, l'appel OpenFeign de la Coordination vers l'Agenda pour déplacer un rendez-vous, des événements d'annulation (`plan.abandonne`, `plan.acceptation.annulee`, `prothese.commande.refusee`) et une queue pour les messages en erreur.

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
│   ├── config-server/
│   ├── monitoring/          (Prometheus and Grafana)
│   └── docker-compose.yml   (all the containers)
├── Frontend/dentalcare-frontend/
├── keycloak/          (realm export, imported by Docker)
├── docker/            (database init scripts)
├── scripts/           (start with Maven, macOS and Windows)
├── .github/workflows/ (continuous integration)
├── docker-compose.yml       (includes Backend/docker-compose.yml)
├── Documentation/
│   ├── Diagrams/            (final architecture and sequence diagrams)
│   ├── DentalCare.postman_collection.json
│   ├── dentalcare-realm.json (copy of the Keycloak realm)
│   ├── Technical/           (notes per member, changes per service)
│   └── Presentation/        (slides of the final validation, and those of validation 1)
├── README.md
└── README-DEMO.md
```

## Stack

- Java 17 · Spring Boot 4.1.2 · Spring Cloud 2025.1.4
- Eureka · Spring Cloud Gateway · OpenFeign · RabbitMQ · Keycloak
- MySQL (Odontogramme, Suivi) · PostgreSQL (the other services) · H2 (tests and Maven runs)
- Angular frontend (keycloak-js)
- Spring AI 2.0.4 · Ollama (local model, the three agents)
- Prometheus · Grafana · Zipkin (Micrometer Tracing, Brave)
- Docker · Docker Compose
