# Architecture overview

See also the Séance 4 dossier technique and presentation PDFs.

```text
Browser (Angular :4200) → API Gateway (:8080) → microservices (:8081 to :8087)
                               │ checks the Keycloak token (:8180)
                               └ finds the services in Eureka (:8761)

Microservices ── OpenFeign ──→ an immediate answer is needed
Microservices ── RabbitMQ ───→ the other service can react later
```

## What is implemented

| Session | Subject | Where |
|---|---|---|
| S5 | Eureka and API Gateway, single entry point (`lb://service-name`) | `Backend/eureka-server`, `Backend/api-gateway` |
| S6 | OpenFeign between services, with a Resilience4j circuit breaker | `client` package of odontogramme, suivi, agenda, coordination |
| S7 | RabbitMQ: 8 business events, and a Saga with undo | `messaging` package of the services |
| S8 | Keycloak: token required, `admin` role to delete | `keycloak/`, `Backend/api-gateway` |
| S9 | Docker image per service, one `Backend/docker-compose.yml` | `Dockerfile` of each service |
| – | Shared configuration | `Backend/config-server` |

The table of events (who sends, who receives, which queue) and the Saga are in the [README](../../README.md), part "Architecture".

## Who exchanges events

| Service | Sends | Receives from |
|---|---|---|
| Plan de Traitement | `plan.*` | Odontogramme, Laboratoire, Suivi |
| Odontogramme & Actes | `acte.realise` | – |
| Laboratoire & Prothèses | `prothese.*` | Plan |
| Agenda Clinique | `creneau.libere` | Plan, Laboratoire, Suivi |
| Suivi Post-opératoire | `suivi.*` | Plan, Odontogramme |
| Coordination Intelligente | – | Laboratoire, Agenda, Suivi |
| Dossier Médical | – | – (called with OpenFeign) |

## Not implemented

- Two of the three AI agents (Secrétaire, Clinique) and pgvector. The Laboratoire agent exists, the other propositions come from fixed rules
- Five roles: Keycloak has two, `user` and `admin`
