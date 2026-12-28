# Ce qui a changé dans chaque service, et pourquoi

Une note courte par service, pour que chacun puisse expliquer le sien.

## agenda-clinique (Nour El Houda) : réservation automatique des séances

- **Pourquoi** : la conception demande que la Saga réserve les séances quand le patient accepte le plan.
- **Comment** : `plan.accepte` contient maintenant `reserverSeances`. S'il vaut `true`, `PlanEventListener` appelle `PlanificationService.reserverSeances`.
- **Règles** : ordre des étapes, une séance par jour, même praticien, fauteuil libre, durée de l'acte. Une dent attend le délai du catalogue. Une couronne attend 14 jours, le temps du laboratoire.
- **Tout ou rien** : la méthode est `@Transactional`. Si une séance est impossible, l'exception annule toutes les réservations du plan. L'agenda publie alors `agenda.reservation.refusee`.
- **Pas changé** : la réservation à la main, les tables, les verrous de `ReservationEngine`.
- **Test à montrer** : `PlanificationTest`.
- **Rôles** : dans `SecurityConfig`, un patient lit seulement `GET /api/rdv?patientId=lui`, un prothésiste n'a pas accès.

## plan-traitement (Ahmed) : demander la réservation, et l'annuler si elle échoue

- **Pourquoi** : la Saga doit aussi revenir en arrière quand l'agenda refuse, pas seulement le laboratoire.
- **Comment** : `PATCH /api/plans/{id}/accepter?reserver=true` (équipe seulement). Sans le paramètre, rien ne change. Après l'accord du patient, `PATCH /api/plans/{id}/reserver-seances` envoie le même événement avec `reserverSeances` : si l'agenda refuse, le plan reste accepté et garde le motif (`seancesApresAccord`).
- **Qui accepte** : le patient avec son compte (403 si le plan est celui d'un autre), ou l'équipe pour un accord donné à la clinique. `Devis` garde `accepteLe`, `acceptePar` (nom lu dans le token) et `accord` (`PATIENT` ou `CLINIQUE`). La Saga efface les trois.
- **Le refus** : queue `plan.agenda`, `EvenementsListener.onAgendaEvent`, puis `refuserParAgenda`. Le plan revient à `PROPOSE`, avec le motif (`motifRefusAgenda`, une colonne ajoutée). Le laboratoire annule sa commande grâce à `plan.acceptation.annulee`.
- **Tests à montrer** : `EvenementsRecusTest.refusDeLAgenda_lAcceptationEstAnnulee_etLeLaboratoireEstPrevenu`, `AccepterPlanTest`.
- **Rôles** : dans `SecurityConfig`, réaliser ou débloquer une étape demande `dentiste`, `user` ou `admin`. Un patient lit `GET /api/plans?patientId=lui` et accepte son plan ; il ne peut rien écrire d'autre.

## Les 5 rôles : ce qui est commun à tous les services

- **Pourquoi** : la conception prévoit PATIENT, DENTISTE, ASSISTANT, PROTHESISTE et ADMIN. Il y avait seulement `admin` et `user`.
- **Comment** : Keycloak met les rôles dans le token. La Gateway les vérifie, puis chaque service les vérifie encore dans son `SecurityConfig`, car un appel peut ne pas passer par la Gateway.
- **`sauf("patient", "prothesiste")`** veut dire : connecté, et sans ces rôles. Le compte de service des microservices n'a pas de rôle, donc il passe toujours.
- **401** : pas de token, ou token faux. **403** : token correct, mais le rôle n'a pas ce droit.
- **Pas changé** : supprimer demande toujours `admin`. `ahmed` et `amine` gardent leurs droits.
- **Test à montrer** : `SecurityConfigTest.chaqueRoleASesDroits`, dans chaque service.

| Service | Règle ajoutée |
|---|---|
| dossier-medical (Arij Yousfi) | Fermé au patient et au prothésiste |
| odontogramme-actes (Ahmed Guesmi) | Un acte, une ordonnance ou une correction demande `dentiste`, `user` ou `admin` ; fermé au patient et au prothésiste |
| suivi-postoperatoire (Youssef Ayachi) | Clôturer un suivi demande `dentiste`, `user` ou `admin` ; fermé au patient et au prothésiste |
| laboratoire-protheses (Seifeddine Alaimi) | Ouvert au prothésiste, fermé au patient |
| coordination-intelligente (toute l'équipe) | Un patient lit seulement `GET /api/notifications?patientId=lui` ; fermé au prothésiste |
| api-gateway (toute l'équipe) | Les mêmes limites pour le patient et le prothésiste, avant les services. Aucune route n'a changé |

## Traçage avec Zipkin (Ahmed Bejaoui)

- **Pourquoi** : accepter un plan passe par la Gateway, le plan, l'agenda et le laboratoire. Les journaux sont séparés : sans traçage, on ne voit pas le chemin complet, ni quelle étape est lente.
- **Comment** : `spring-boot-starter-zipkin` dans la Gateway et quatre services. La Gateway crée un numéro de trace. Il voyage dans l'en-tête `traceparent` des appels HTTP et OpenFeign, et dans les en-têtes des messages RabbitMQ (`observation-enabled=true`).
- **Le point difficile** : le circuit breaker lance l'appel OpenFeign dans un autre thread, donc la trace était perdue. Dans `ClientsFeignConfig` de plan-traitement, `ContextExecutorService` copie la trace dans ce thread, comme le token de l'utilisateur.
- **Si Zipkin est arrêté** : les services répondent pareil, car les traces partent en arrière-plan. Celles de ce moment sont perdues.
- **Agenda, Odontogramme et Laboratoire** : une dépendance et cinq lignes dans `application.properties`. Aucune classe n'a changé.
- **Ce qu'on cache** : les vérifications de santé (en-tête `b3: 0`), les étapes internes de Spring Security et les tâches planifiées, pour que Zipkin montre seulement les vraies requêtes.
- **Test à montrer** : `OdontogrammeFeignTest.lAppelGardeLaTraceDeLaRequete`.
