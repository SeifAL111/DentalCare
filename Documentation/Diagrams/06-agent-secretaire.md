# L'agent Secrétaire : un patient écrit à la clinique

```mermaid
sequenceDiagram
    actor S as Secrétaire (personne)
    participant C as coordination-intelligente
    participant O as Ollama (modèle local)
    participant A as agenda-clinique

    S->>C: POST /api/assistant/messages (par la Gateway)
    C-->>S: 202, message enregistré
    alt Mot d'urgence (mal, saigne, fièvre...)
        C->>C: « Rappeler le patient en priorité », origine REGLE
    else Autre message
        C->>O: Spring AI : le texte, sans l'identifiant du patient
        alt Réponse valide avant le délai
            O-->>C: demande et moment (listes fermées), origine IA
        else Réponse fausse, trop lente, ou Ollama arrêté
            O--xC: la règle lit quelques mots, origine REGLE
        end
        opt Le patient veut changer de date
            C->>A: OpenFeign : prochain rendez-vous, créneaux libres
            A-->>C: Java choisit le premier créneau au moment demandé
        end
    end
    C->>C: proposition EN_ATTENTE
    S->>C: PATCH /api/propositions/{id}/approuver
    C->>A: OpenFeign : déplacer le rendez-vous
```

- **L'agent comprend, Java décide du créneau.** Le modèle répond seulement `CHANGER_DATE`, `NE_VIENT_PLUS` ou `QUESTION_OU_INFO`, avec `MATIN`, `APRES_MIDI` ou `INDIFFERENT`.
- **Une urgence ne passe jamais par le modèle.** Quelques mots suffisent, quitte à appeler pour rien.
- **Un moment que le patient n'a pas écrit est ignoré.**
- **Une annulation n'annule rien toute seule** : la proposition demande d'appeler le patient.
- **Mesure du 27/12/2026** : 18 messages bien classés sur 20 messages nouveaux, écrits après la consigne. Les 2 erreurs : une demande de date prise pour une question, une annulation prise pour un changement de date. La personne lit toujours le message d'origine avant d'approuver.
- **Vie privée.** Le modèle tourne dans Docker. Il reçoit le texte écrit par le patient, donc aussi un nom si le patient l'écrit.

| Rôle | Code (`Backend/coordination-intelligente/.../coordination/`) |
|---|---|
| Reçoit le message | `web/AssistantController.java`, `service/AssistantService.java` |
| Urgence, créneau, proposition | `service/SecretariatService.java` |
| Question au modèle, vérification, règle | `ia/AgentSecretaire.java` |
| Test avec un faux Ollama | `src/test/.../ia/AgentSecretaireTest.java` |
