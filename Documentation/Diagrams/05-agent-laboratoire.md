# L'agent Laboratoire : une prothèse est en retard

```mermaid
sequenceDiagram
    participant L as laboratoire-protheses
    participant R as RabbitMQ
    participant C as coordination-intelligente
    participant A as agenda-clinique
    participant O as Ollama (modèle local)
    actor P as Praticien

    L-)R: prothese.en.retard
    R-)C: queue coordination.labo
    C->>A: OpenFeign : rendez-vous de pose, créneaux libres
    A-->>C: rendez-vous et créneaux
    C->>O: Spring AI : créneaux numérotés, sans nom de patient
    alt Réponse valide avant le délai
        O-->>C: numéro du créneau et critère
        C->>C: Java vérifie le créneau et le critère, puis écrit la raison
        C->>C: proposition EN_ATTENTE, origine IA
    else Réponse fausse, trop lente, ou Ollama arrêté
        O--xC: échec compté par le circuit breaker
        C->>C: premier créneau libre, origine REGLE
    end
    C-->>R: ack, une seule proposition par message
    P->>C: PATCH /api/propositions/{id}/approuver (par la Gateway)
    C->>A: OpenFeign : déplacer le rendez-vous, avec le token du praticien
    A-->>C: rendez-vous déplacé
```

- **L'agent lit et conseille, il n'écrit jamais.** Le rendez-vous est déplacé seulement après l'approbation d'une personne.
- **Java vérifie la réponse.** Le modèle donne un numéro et un critère (`MEME_MOMENT` ou `ATTENTE_COURTE`). Un créneau inventé ou un critère faux est refusé.
- **Vie privée.** Le modèle tourne dans Docker. Il reçoit les dates et les créneaux, pas le nom du patient ni son dossier.
- **Pas de transaction pendant l'attente.** Le créneau est cherché avant (`ReportPoseService`), puis la proposition est enregistrée (`EvenementService`).
- **Pas de doublon.** RabbitMQ attend l'ack ; si le message revient quand même, sa clé est déjà en base et il est ignoré.

| Rôle | Code (`Backend/coordination-intelligente/.../coordination/`) |
|---|---|
| Reçoit le message | `messaging/LaboEventListener.java` |
| Agent d'abord, règle ensuite | `service/ReportPoseService.java` |
| Question au modèle et vérification | `ia/AgentLaboratoire.java` |
| Délai et circuit breaker | `ia/IaConfig.java` |
| Enregistre la proposition | `service/EvenementService.java` |
| Test avec un faux Ollama | `src/test/.../ia/AgentLaboratoireTest.java` |
