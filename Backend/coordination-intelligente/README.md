# coordination-intelligente

- **Responsibility:** propositions approved by a person, conversations, and audit log
- **Owner:** Groupe
- **Port:** 8087
- **Database:** PostgreSQL (`coordination_intelligente`)
- **Stack:** Spring Boot 4.1.2 · Spring Cloud 2025.1.4 · Spring AI 2.0.4 · Java 17

## What it does

The service listens to three queues and turns each event into an audit line, then a message or a proposition.

| Event | Result | Chosen by |
|---|---|---|
| `prothese.en.retard` | Move the fitting appointment (`REPORTER_POSE`) | the agent (`IA`), or the first free slot (`REGLE`) |
| `prothese.en.retard`, no appointment or no agenda | Call the laboratory (`RELANCER_LABORATOIRE`) | rule |
| `prothese.prete` | Message in the conversation of the patient | rule |
| `creneau.libere` | Tell the patient (`PREVENIR_PATIENT`) | rule |
| `suivi.patient.sans.reponse` | Call the patient (`RELANCER_PATIENT`) | rule |
| `suivi.complication.suspectee` | Message for the dentist | rule |

A proposition never acts alone. A person approves or rejects it. Only `REPORTER_POSE` calls another service when approved: it moves the appointment in the agenda with OpenFeign and the token of that person.

## The Laboratoire agent

`ia/AgentLaboratoire.java` asks a small local model (Ollama, with Spring AI) to choose the new appointment.

1. Java reads the appointment and the free slots in the agenda (OpenFeign). The model gets a numbered list and dates, no patient name.
2. The model answers in JSON: the number of a slot, and a criterion from a closed list (`MEME_MOMENT` or `ATTENTE_COURTE`).
3. Java checks that the slot is in the list and that the criterion is true, then writes the reason in French.
4. If the answer is wrong, too slow, or Ollama is stopped, the rule takes the first free slot. After 2 failures in a row, the circuit breaker stops calling the model for 30 seconds.

`origine` (`IA` or `REGLE`) and `raison` are saved in the proposition and in the audit log. They are empty for a proposition written by hand or created before the agent.

| Variable | Default | |
|---|---|---|
| `IA_ENABLED` | `true` | `false`: always the rule |
| `IA_DELAI` | `30s` | time allowed for the model |
| `OLLAMA_URL` | `http://localhost:11434` | |
| `OLLAMA_MODEL` | `qwen2.5:1.5b` | |

Choices made after tests with small models (`qwen2.5:1.5b` and `qwen3:1.7b`, 1.4 to 1.8 GB of memory, no GPU):

- **No tools (`@Tool`).** In 6 tests, the model never called a tool and invented its answer. Java reads the data first and puts it in the question.
- **No free sentence.** The slot was right, but the sentence was sometimes false. A criterion from a closed list can be checked.
- **`qwen2.5:1.5b` kept.** It chose the right slot more often (12 of 12, against 8 to 10 of 12) and uses less memory. When no slot is at the same time of day, it often gives a false criterion: Java refuses it and the rule answers.

To show the rule in a demo: `docker compose stop ollama`, then `docker compose start ollama`.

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
| PATCH | `/api/propositions/{id}/approuver` | Approve. 409 if already decided or refused by the agenda, 503 if the agenda is down |
| PATCH | `/api/propositions/{id}/rejeter` | Reject |
| POST | `/api/assistant/conversations` | Open a conversation |
| GET | `/api/assistant/conversations` | List conversations |
| GET | `/api/assistant/conversations/{id}` | Conversation with messages |
| POST | `/api/assistant/conversations/{id}/messages` | Add a message |
| GET | `/api/audit` | Decisions and messages, newest first |

The same paths work through the gateway on port 8080. Errors use Problem Details (`application/problem+json`).

## Swagger

Through the gateway: http://localhost:8080/swagger-ui.html (choose coordination-intelligente).
