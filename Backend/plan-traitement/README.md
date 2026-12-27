# plan-traitement

- **Owner:** Ahmed Bejaoui
- **Port:** 8082
- **Database:** H2
- **Stack:** Spring Boot 4.1.2 · Spring Cloud 2025.1.4 · Java 17

## Run

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
mvn spring-boot:run
```

## Swagger

http://localhost:8082/swagger-ui/index.html

## OpenFeign: plan-traitement → odontogramme-actes

When steps are added or changed, and when the plan is proposed, the service reads the present state of the teeth (`GET /api/odontogrammes/{patientId}`). An act on an absent tooth is refused with a 409. The rule is in `PlanTraitementService.verifierDents`.

If Odontogramme is down or slow (2 seconds), the circuit breaker answers with an empty list: the plan continues, and the log says that the teeth were not checked.

## Main APIs

| Method | Path | Description |
|---|---|---|
| GET/POST/PUT/DELETE | `/api/actes-catalogue` | Procedure catalogue CRUD |
| POST | `/api/plans` | Create draft plan |
| GET | `/api/plans` | List plans (`?patientId=`) |
| GET | `/api/plans/{id}` | Get plan |
| PUT | `/api/plans/{id}` | Update draft plan |
| DELETE | `/api/plans/{id}` | Delete draft plan |
| GET/POST | `/api/plans/{id}/etapes` | List / add steps |
| GET/PUT/DELETE | `/api/plans/{id}/etapes/{etapeId}` | Step CRUD |
| PATCH | `/api/plans/{id}/proposer` | BROUILLON → PROPOSE |
| PATCH | `/api/plans/{id}/accepter` | PROPOSE → ACCEPTE |
| PATCH | `/api/plans/{id}/demarrer` | ACCEPTE → EN_COURS |
| POST | `/api/plans/{id}/etapes/{etapeId}/realiser` | Complete step + invoice |
| GET | `/api/plans/{id}/devis` | Quotation |
| GET | `/api/plans/{id}/echeancier` | Payment schedule |
| GET | `/api/plans/{id}/factures` | Invoices |
