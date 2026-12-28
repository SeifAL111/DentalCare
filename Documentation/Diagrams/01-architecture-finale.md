# Architecture finale

```mermaid
flowchart TB
    front["Front-end Angular<br/>:4200"]
    keycloak["Keycloak<br/>:8180<br/>5 rôles + user"]
    gateway["API Gateway<br/>:8080<br/>vérifie le token"]
    eureka["Eureka<br/>:8761"]
    config["config-server<br/>configuration partagée"]

    front -- "connexion" --> keycloak
    front -- "HTTP + token" --> gateway
    gateway -. "adresse des services" .-> eureka

    subgraph services["7 microservices, sans port publié : chacun vérifie aussi le token"]
        dossier["dossier-medical<br/>Arij Yousfi"]
        plan["plan-traitement<br/>Ahmed Bejaoui"]
        agenda["agenda-clinique<br/>Nour El Houda Trabelsi"]
        odonto["odontogramme-actes<br/>Ahmed Guesmi"]
        labo["laboratoire-protheses<br/>Seifeddine Alaimi"]
        suivi["suivi-postoperatoire<br/>Youssef Ayachi"]
        coord["coordination-intelligente<br/>Groupe"]
    end

    gateway --> services
    services -. "s'inscrivent" .-> eureka
    services -. "lisent" .-> config

    plan -- "OpenFeign : dents absentes" --> odonto
    agenda -- "OpenFeign : durée de l'acte" --> plan
    odonto -- "OpenFeign : consentement, contre-indication" --> dossier
    odonto -- "OpenFeign : ouvrir un suivi" --> suivi
    suivi -- "OpenFeign : facteurs de risque" --> dossier
    coord -- "OpenFeign : rendez-vous, créneaux, déplacer" --> agenda
    coord -- "OpenFeign : catalogue, créer un plan" --> plan

    coord -- "Spring AI : choisir un créneau" --> ollama["Ollama<br/>modèle local, facultatif"]

    prometheus["Prometheus<br/>:9090"] -. "lit les mesures, avec un token" .-> gateway
    prometheus -. "lit les mesures" .-> services
    grafana["Grafana<br/>:3000"] --> prometheus
    gateway -. "traces" .-> zipkin["Zipkin<br/>:9411"]
    services -. "traces : plan, agenda, odontogramme, laboratoire" .-> zipkin

    services <== "événements" ==> rabbit["RabbitMQ<br/>:15672"]

    dossier --- postgres[("PostgreSQL<br/>une base par service")]
    plan --- postgres
    agenda --- postgres
    labo --- postgres
    coord --- postgres
    odonto --- mysql[("MySQL<br/>une base par service")]
    suivi --- mysql
```

- **OpenFeign** : la réponse est nécessaire tout de suite. Chaque appel est protégé par un circuit breaker Resilience4j.
- **RabbitMQ** : l'autre service peut réagir plus tard.
- **Prometheus et Grafana** : mesures de la Gateway et des 7 services, lues toutes les 5 secondes. Un service arrêté devient rouge.
- **Zipkin** : le chemin d'une requête dans la Gateway, Plan, Agenda, Odontogramme et Laboratoire, par HTTP, OpenFeign et RabbitMQ.
- **Ollama** : le modèle de langage des agents Laboratoire, Secrétaire et Clinique. S'il est arrêté, une règle fixe remplace les deux premiers ; pour l'agent Clinique, le plan s'écrit à la main.

## Événements RabbitMQ

| Exchange (émetteur) | Routing key | Queue qui reçoit |
|---|---|---|
| `dentalcare.plan.events` (plan) | `plan.accepte` | `agenda.plans`, `labo.plans` |
| | `plan.etape.realisee` | `agenda.plans`, `suivi.etapes-realisees` |
| | `plan.abandonne`, `plan.acceptation.annulee` | `agenda.plans`, `labo.plans` |
| `dentalcare.actes.events` (odontogramme) | `acte.realise` | `plan.actes`, `suivi.actes` |
| `dentalcare.labo.events` (laboratoire) | `prothese.prete` | `agenda.labo`, `coordination.labo` |
| | `prothese.en.retard` | `coordination.labo` |
| | `prothese.commande.refusee` | `plan.labo` |
| `dentalcare.agenda.events` (agenda) | `creneau.libere` | `coordination.agenda` |
| | `agenda.reservation.refusee` | `plan.agenda` |
| `dentalcare.suivi.events` (suivi) | `suivi.complication.suspectee` | `agenda.suivi`, `coordination.suivi` |
| | `suivi.controle.prevu` | `coordination.suivi` |
| | `suivi.patient.sans.reponse` | `coordination.suivi` |
| | `suivi.cicatrisation.confirmee` | `plan.suivi` |

Un message qui échoue est retenté 3 fois, puis rangé dans la queue `dentalcare.erreurs`.
