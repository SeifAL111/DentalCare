# coordination-intelligente

- **Responsibility:** human validation of care proposals, assistant thread, and audit trail
- **Owner:** Groupe
- **Port:** 8087
- **Database:** PostgreSQL (`coordination_intelligente`). pgvector and the LLM come later.
- **Stack:** Spring Boot 4.1.2 · Spring Cloud 2025.1.4 · Java 17

Phase A is manual. A practitioner creates a proposition and approves or rejects it. Nothing calls a model.

## Run

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17 2>/dev/null || echo /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home)
mvn spring-boot:run
```

PostgreSQL must already contain the database `coordination_intelligente`
(user `dentalcare`, override with `COORDINATION_DB_USER` and `COORDINATION_DB_PASSWORD`).

## API

| Method | Path | Role |
|---|---|---|
| POST | `/api/propositions` | Create a proposition (`EN_ATTENTE`) |
| GET | `/api/propositions?statut=EN_ATTENTE` | List, optionally filtered by status |
| GET | `/api/propositions/{id}` | Read one |
| PATCH | `/api/propositions/{id}/approuver` | Approve. A second decision returns 409 |
| PATCH | `/api/propositions/{id}/rejeter` | Reject |
| POST | `/api/assistant/conversations` | Open a thread |
| GET | `/api/assistant/conversations` | List threads |
| GET | `/api/assistant/conversations/{id}` | Thread with messages |
| POST | `/api/assistant/conversations/{id}/messages` | Add a message |
| GET | `/api/audit` | Decisions and messages, newest first |

Through the gateway these paths are the same on port 8080.

## Swagger

http://localhost:8087/swagger-ui.html
