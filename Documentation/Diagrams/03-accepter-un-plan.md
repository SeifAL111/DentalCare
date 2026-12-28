# Accepter un plan de traitement (Saga)

```mermaid
sequenceDiagram
    actor U as Patient (ou équipe)
    participant G as API Gateway
    participant P as plan-traitement
    participant R as RabbitMQ
    participant A as agenda-clinique
    participant L as laboratoire-protheses

    U->>G: PATCH /api/plans/12/accepter
    G->>P: PATCH /api/plans/12/accepter
    P->>P: le plan est celui du patient connecté (sinon 403)
    P->>P: plan PROPOSE vers ACCEPTE, avec la date et le nom du token
    P-)R: plan.accepte (après le commit)
    P-->>U: 202 Accepted, sans attendre les autres services

    par agenda-clinique
        R-)A: queue agenda.plans
        A->>A: enregistre les actes à planifier
        opt équipe : accepter?reserver=true, ou reserver-seances plus tard
            A->>A: réserve toutes les séances (ordre, délais, fauteuil, durée)
        end
    and laboratoire-protheses
        R-)L: queue labo.plans
        L->>L: crée une commande par couronne
    end

    Note over U,A: Sinon, plus tard, la prise de rendez-vous à la main
    U->>G: POST /api/rdv
    G->>A: POST /api/rdv
    A->>P: OpenFeign : GET /api/actes-catalogue/{code}
    P-->>A: durée de l'acte
    A-->>U: 201, rendez-vous confirmé

    opt Aucun laboratoire n'accepte la commande, ou une séance est impossible
        alt Laboratoire
            L-)R: prothese.commande.refusee
            R-)P: queue plan.labo
        else Agenda (aucune séance n'est gardée)
            A-)R: agenda.reservation.refusee
            R-)P: queue plan.agenda
        end
        P->>P: plan ACCEPTE vers PROPOSE, accord effacé, avec le motif du refus
        P-)R: plan.acceptation.annulee
        R-)A: annule les rendez-vous et les actes à planifier
        R-)L: annule les commandes du plan
    end
```

- **RabbitMQ** pour l'acceptation : personne n'attend, et un service arrêté reçoit le message à son retour.
- **OpenFeign** pour le rendez-vous : l'agenda a besoin de la durée tout de suite pour trouver un créneau.
- L'annulation n'a lieu que si aucun soin n'a commencé. Si le plan est EN_COURS, ou si les séances ont été demandées après l'accord (`reserver-seances`), un refus de l'agenda garde le plan et montre seulement le motif.
- Code : `PlanTraitementService.accepter`, `accepterParLePatient`, `reserverSeances`, `refuserParLaboratoire` et `refuserParAgenda`, `PlanificationService.reserverSeances` (agenda), `PlanEventPublisher`, `PlanEventListener` (agenda et laboratoire),
  `CommandeProtheseService.commanderPourPlan`, `CatalogueActesDistant`.
