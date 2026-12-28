# L'agent Clinique : une note du dentiste devient un plan

```mermaid
sequenceDiagram
    actor D as Dentiste
    participant C as coordination-intelligente
    participant O as Ollama (modèle local)
    participant P as plan-traitement

    D->>C: POST /api/assistant/plans (par la Gateway)
    C->>P: OpenFeign : codes du catalogue
    Note over C: « pas », « sans », « déjà » : refus, sans appeler le modèle
    C->>O: Spring AI : la note, sans l'identifiant du patient
    O-->>C: liste d'actes et de dents (JSON)
    C->>C: Java compare la réponse et la note
    alt Un acte ou une dent en trop, oublié ou inconnu, ou pas de réponse
        C-->>D: 422, écrivez le plan à la main
    else Réponse sûre
        C-->>D: 201, proposition EN_ATTENTE, origine IA
        D->>C: PATCH /api/propositions/{id}/approuver
        C->>P: OpenFeign : créer le plan, avec le token du dentiste
        alt Plan accepté
            P-->>C: plan BROUILLON
        else Dent absente (409) ou service arrêté (503)
            P--xC: la proposition reste EN_ATTENTE
        end
    end
```

- **L'agent lit, Java vérifie.** Les dents de la réponse doivent être exactement celles de la note, et chaque acte doit avoir son mot dans la note (« couronne », « extraction »...).
- **Java corrige une seule chose** : l'empreinte passe avant la couronne de la même dent.
- **Pas de règle de secours.** Un plan deviné par quelques mots serait dangereux : sans réponse sûre, le dentiste l'écrit.
- **Le dentiste approuve, pas l'assistant.** Le plan créé est un brouillon, il se modifie encore.
- **Mesure du 27/12/2026**, sur 24 notes nouvelles, écrites après la consigne : 19 plans justes, 4 notes refusées, 1 plan avec les bons actes et les bonnes dents mais dans un autre ordre. Aucun acte faux, aucune dent fausse. La liste des mots refusés a été ajoutée après une première mesure (20 justes, 3 refusées).
- **Une négation est refusée avant le modèle.** Dans « pas de couronne sur la 36 », le mot « couronne » est bien là : Java ne pourrait plus vérifier. Les notes avec « pas », « sans », « déjà », « garder »... sont donc refusées.
- **Limites.** Java vérifie les actes et les dents, pas quel acte va sur quelle dent quand la note en cite plusieurs, ni l'ordre des étapes. Le dentiste relit chaque ligne avant d'approuver.
- **Vie privée.** Le modèle tourne dans Docker. Il reçoit la note telle qu'elle est écrite.

| Rôle | Code (`Backend/coordination-intelligente/.../coordination/`) |
|---|---|
| Reçoit la note, écrit la proposition | `web/AssistantController.java`, `service/NoteCliniqueService.java` |
| Question au modèle, vérification | `ia/AgentClinique.java` (`lire`, `verifier`) |
| Création du plan après l'approbation | `service/PropositionService.java` (`creerLePlan`), `client/PlanFeign.java` |
| Test avec un faux Ollama | `src/test/.../ia/AgentCliniqueTest.java` |
| Mesure avec le vrai modèle, lancée à la main | `src/test/.../ia/MesureDesAgentsTest.java` |
