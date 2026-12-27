# Un service est arrêté

## Appel synchrone : OpenFeign et circuit breaker

```mermaid
sequenceDiagram
    actor U as Praticien
    participant O as odontogramme-actes
    participant C as Circuit breaker
    participant D as dossier-medical (arrêté)

    U->>O: POST /api/ordonnances (par la Gateway)
    O->>C: vérifier la contre-indication
    C-xD: appel OpenFeign, pas de réponse
    C-->>O: échec
    O-->>U: 503, prescription refusée : allergies non vérifiées

    Note over C: 3 appels au moins et la moitié en échec : circuit OUVERT pendant 15 s
    U->>O: POST /api/ordonnances
    O->>C: vérifier la contre-indication
    C-->>O: refus immédiat, sans appeler dossier-medical
    O-->>U: 503 tout de suite

    Note over C: Après 15 s : circuit SEMI-OUVERT, un essai. S'il réussit : circuit FERMÉ
```

Le repli dépend du risque :

| Appel | Si l'autre service est arrêté |
|---|---|
| odontogramme vers dossier-medical, **ordonnance** | refusée (503) : on ne prescrit pas sans connaître les allergies |
| odontogramme vers dossier-medical, **acte** | enregistré, avec un avertissement dans les logs |
| plan-traitement vers odontogramme, dents absentes | le plan continue sans ce contrôle ; l'odontogramme refusera l'acte le jour du soin |
| agenda vers plan-traitement, durée d'un acte | copie locale du catalogue |
| coordination vers agenda, retard d'une prothèse | on propose d'appeler le laboratoire |

## Événement : RabbitMQ garde le message

```mermaid
sequenceDiagram
    participant P as plan-traitement
    participant R as RabbitMQ
    participant A as agenda-clinique

    Note over A: agenda-clinique est arrêté
    P-)R: plan.accepte
    P->>P: répond 202 au praticien, rien n'est bloqué
    R->>R: le message attend dans agenda.plans (Ready 1)
    Note over A: agenda-clinique redémarre
    R-)A: plan.accepte
    A->>A: enregistre les actes à planifier
    A-->>R: ack, le message quitte la queue
```

Un message reçu deux fois n'est traité qu'une fois (consommateur idempotent).

## Gateway

Eureka retire un service arrêté. Avant cela, la Gateway peut répondre 500 ou 503 : le front-end affiche
« Ce service est indisponible pour le moment ».
