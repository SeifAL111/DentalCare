# odontogramme-actes

Microservice **Odontogramme & Actes cliniques** of DentalCare v2.

- **Responsibility:** immutable history of each tooth (FDI numbering 11-48), clinical acts, prescriptions
- **Owner:** Ahmed Guesmi
- **Port:** 8084 · **Database:** MySQL `odontogramme_actes` (MariaDB from XAMPP works too)
- **Stack:** Spring Boot 4.1.2 · Spring Cloud 2025.1.4 · Java 17 · springdoc 3.2.0

## Run

1. Start MySQL, then create the database and its user (once):
   ```sql
   CREATE DATABASE IF NOT EXISTS odontogramme_actes CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   CREATE USER IF NOT EXISTS 'dentalcare'@'localhost' IDENTIFIED BY 'change-me-mysql';
   GRANT ALL PRIVILEGES ON odontogramme_actes.* TO 'dentalcare'@'localhost';
   ```
   Other credentials: set `ODONTOGRAMME_DB_URL`, `ODONTOGRAMME_DB_USER`, `ODONTOGRAMME_DB_PASSWORD`.
2. Start Eureka (port 8761), then this service:
   ```bash
   cd Backend/odontogramme-actes
   ./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
   ```
3. Check `ODONTOGRAMME-ACTES` is **UP** at http://localhost:8761
4. Swagger: http://localhost:8084/swagger-ui/index.html
   Through the Gateway: http://localhost:8080/api/odontogrammes/patient-ahmed

Tests (H2 in memory, no MySQL or Eureka needed): `./mvnw test`

## Main idea: the state of a tooth is rebuilt, never overwritten

Every act writes an **event** (`EvenementDentaire`) in the history of the tooth. Events are never
updated or deleted. The state of a tooth (SAINE, CARIEE, OBTUREE, ABSENTE, IMPLANT, COURONNE) is
the result of **replaying its events** in order (date, then id). A tooth with no event is SAINE.
The state **at a past date** is the replay of the events up to that date.

### Why there is no update or delete

The tooth history is a medical record, so it is **append-only** (event sourcing style). A mistake is
corrected by a **new event** (`CORRECTION`), so the full history stays traceable: the wrong event and
its correction are both visible. This is why the service exposes no PUT or DELETE on acts and events
(they return 405). It is enforced at three levels:

- API: no PUT/PATCH/DELETE endpoint on acts or events.
- Repositories: `EvenementDentaireRepository` and `ActeRepository` extend the bare `Repository`
  interface, so they have no `delete` method.
- Entities: `@Immutable` (Hibernate never issues an UPDATE), no setters, columns `updatable = false`.

## API

| Method | Path | Purpose | Codes |
|---|---|---|---|
| POST | `/api/actes` | Record an act on a tooth (also creates its event) | 201, 400, 409 |
| GET | `/api/actes/{id}` | One act, with its event | 200, 404 |
| GET | `/api/actes?patientId=` | Acts of a patient, newest first | 200, 400 |
| GET | `/api/odontogrammes/{patientId}?date=` | State of the 32 teeth, now or at the end of a past day | 200, 400 |
| GET | `/api/odontogrammes/{patientId}/dents/{n}/historique` | History of one tooth | 200, 400 |
| POST | `/api/odontogrammes/{patientId}/dents/{n}/corrections` | Correct a mistake with a new event | 201, 400, 409 |
| POST | `/api/ordonnances` | Create a prescription | 201, 400, 409 (contraindicated or no medical record), 503 (Dossier Médical is down) |
| GET | `/api/ordonnances/{id}` | One prescription | 200, 404 |
| GET | `/api/ordonnances?patientId=` | Prescriptions of a patient, newest first | 200, 400 |

`patientId` and `dentisteId` are Keycloak ids (text), like in the other services. `etapePlanId` is the
id of a step in Plan de Traitement (stored as an id only).

### Example bodies

```json
POST /api/actes
{"patientId":"patient-ahmed","dentisteId":"praticien-moreau","dent":36,"typeActe":"DEVITALISATION","etapePlanId":3,"notes":"Pulpite irréversible"}
```
`date` is optional (default: now). It cannot be in the future, nor before the last event of the tooth.

```json
POST /api/odontogrammes/patient-ahmed/dents/47/corrections
{"etatCorrige":"SAINE","dentisteId":"praticien-moreau","motif":"Carie saisie sur la mauvaise dent"}
```

```json
POST /api/ordonnances
{"patientId":"patient-ahmed","dentisteId":"praticien-moreau",
 "lignes":[{"medicament":"Ibuprofène 400 mg","posologie":"1 comprimé 3 fois par jour","duree":"5 jours"}]}
```

Errors always have the same body (same fields as Agenda and Plan de Traitement):
```json
{"timestamp":"2026-12-04T10:30:00.123","status":409,"error":"Conflict",
 "message":"Acte IMPLANT impossible sur la dent 36 : son état actuel est SAINE. Un implant se pose seulement sur une dent absente.",
 "path":"/api/actes","erreurs":[]}
```
For a 400, `erreurs` lists each invalid field: `[{"champ":"dent","message":"19 n'est pas un numéro FDI valide ..."}]`.

## Business rules

1. **FDI numbering**: tooth 11-18, 21-28, 31-38 or 41-48, otherwise **400**.
2. **Compatibility**: an act incompatible with the current state of the tooth is refused with **409**.

   | Act (`TypeActe`) | Refused when the tooth is | State after | Event |
   |---|---|---|---|
   | DIAGNOSTIC_CARIE | ABSENTE, IMPLANT | CARIEE | CARIE_DIAGNOSTIQUEE |
   | DETARTRAGE | ABSENTE | unchanged | DETARTRAGE |
   | SOIN_CARIE | ABSENTE, IMPLANT, COURONNE | OBTUREE | OBTURATION |
   | DEVITALISATION | ABSENTE, IMPLANT | OBTUREE | DEVITALISATION |
   | EXTRACTION | ABSENTE, IMPLANT | ABSENTE | EXTRACTION |
   | EMPREINTE | ABSENTE | unchanged | EMPREINTE |
   | IMPLANT | anything but ABSENTE | IMPLANT | POSE_IMPLANT |
   | POSE_COURONNE | ABSENTE | COURONNE | POSE_COURONNE |

3. **State rebuild**: replay of the events in order (date, then id). No event = SAINE.
4. **State at a date**: same replay, keeping only the events up to that date.
5. **Link to the plan**: an act stores `etapePlanId` (id only, no call to Plan de Traitement yet).
6. **History is not rewritten**: an act dated before the last event of the tooth is refused (409).
   An act and its event are saved in one transaction: a refused act leaves no trace.

The `TypeActe` codes are shared with Dossier Médical (`TypeActe`) and Plan de Traitement (`ActeCatalogue`).
The clinical rules are demo examples, to be validated by a dentist.

## Demo data

Loaded at startup when the database has no act (`odontogramme.seed.enabled=false` to disable).
Patient and dentist ids are the ones of the Dossier Médical demo data.

| Patient | History | Try |
|---|---|---|
| `patient-ahmed` | 46: caries 10 Sept, filling 24 Sept · 48: extraction 5 Oct · 36: SAINE | `?date=2026-09-15` → 46 CARIEE; now → 46 OBTUREE |
| `patient-elodie-mercier` | 21: extraction 2 June, implant 15 Sept, crown 20 Nov | `?date=2026-07-01` → ABSENTE, `2026-10-01` → IMPLANT, now → COURONNE |

### Demo scenario (crown on tooth 36, the conception's main story)

1. `GET /api/odontogrammes/patient-ahmed` → 36 SAINE, 46 OBTUREE, 48 ABSENTE.
2. `GET /api/odontogrammes/patient-ahmed?date=2026-09-15` → 46 was CARIEE then (state at a past date).
3. `POST /api/actes` DEVITALISATION on 36 → 201, event DEVITALISATION, 36 OBTUREE.
4. `POST /api/actes` EMPREINTE on 36, then POSE_COURONNE on 36 → 36 COURONNE.
5. `GET /api/odontogrammes/patient-ahmed/dents/36/historique` → 3 events, in order.
6. Error cases: SOIN_CARIE on 48 (ABSENTE) → **409**; IMPLANT on 36 → **409**; dent 19 → **400**.
7. `PUT /api/actes/1` → **405**: explain why there is no update (see above), then show a correction.
8. `POST /api/ordonnances` → 201, then `GET /api/ordonnances?patientId=patient-ahmed`.

## Later séances

| Séance | Work |
|---|---|
| S6 | Done: before a prescription, Dossier Médical is asked about contraindications. Before an invasive act, it is asked about consent. A matching Suivi protocol is opened afterwards. |
| S7 | Publish `ActeRealise` on RabbitMQ (consumed by Plan de Traitement and Suivi Post-opératoire) |
| S8 | Keycloak: prescriptions reserved to the DENTISTE role, `dentisteId` taken from the token |
| S9 | Dockerfile and docker-compose entry with MySQL |
