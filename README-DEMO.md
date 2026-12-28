# Demo and endpoint tests

Everything below goes through the API Gateway: `http://localhost:8080`.

Since the Keycloak step, the gateway and the services need a token. For this script either add `-H "Authorization: Bearer $TOKEN"` to each `curl` (see README, Quick checks), or, with Maven runs, start the gateway and the services with `SECURITY_ENABLED=false`.
Eureka is only to show that the services are registered: `http://localhost:8761`.

A browser often shows a blank page for these URLs because the response is JSON.
Open them in Chrome, or print them in the terminal:

```bash
curl -s http://localhost:8080/api/fauteuils | python3 -m json.tool
```

Swagger for all services: `http://localhost:8080/swagger-ui.html`. With Docker, the services publish no port of their own.

Do not run the approval command until you are in front of the teacher.
Proposition **4** is the one still waiting (`EN_ATTENTE`). On a new Docker database it is proposition **1**: check the number with `GET /api/propositions`, and use it below.

## 1. Demo, in this order

1. Open `http://localhost:8761`.
   Show the eight applications marked UP: the seven services and `API-GATEWAY`.
   Say that the gateway finds each service by the name on this page.

2. Show these pages. One sentence is enough for each.

   | Page | What to say |
   |---|---|
   | `http://localhost:8080/api/dossiers/patient/patient-ahmed` | Ahmed’s medical file |
   | `http://localhost:8080/api/odontogrammes/patient-ahmed` | Tooth 36 is still healthy, 46 is filled, 48 is extracted |
   | `http://localhost:8080/api/actes-catalogue` | The act catalog |
   | `http://localhost:8080/api/fauteuils` | The clinic chairs |
   | `http://localhost:8080/api/laboratoires` | The lab |
   | `http://localhost:8080/api/protheses/en-retard` | The bridge that is already late |
   | `http://localhost:8080/api/protocoles` | The DEVITALISATION protocol |
   | `http://localhost:8080/api/suivis/patient/patient-ahmed` | Ahmed’s open follow-up |

3. Approve the waiting proposition once:

   ```bash
   curl -X PATCH http://localhost:8080/api/propositions/4/approuver
   ```

   The answer contains `"statut":"APPROUVEE"`.
   Say that a practitioner validates the appointment proposal, and the service records who decided.

4. Open `http://localhost:8080/api/audit` and show the new approval line at the top.

5. Run the same `curl` a second time.
   The answer is `La proposition 4 est déjà APPROUVEE`.
   Say that a decision is taken only once.

6. Show that one service calls another. This prescription is refused and nothing is saved:

   ```bash
   curl -s -X POST http://localhost:8080/api/ordonnances \
     -H 'Content-Type: application/json' \
     -d '{"patientId":"patient-ahmed","dentisteId":"praticien-moreau","lignes":[{"medicament":"Amoxicilline 1 g","posologie":"1 g matin et soir","duree":"6 jours"}]}'
   ```

   The answer is HTTP 409: Amoxicilline is contraindicated.
   Say that Odontogramme asked Dossier Médical, through Eureka, before saving the prescription.
   Ahmed is allergic to penicillin, and amoxicillin is in that family.

   A second proof, also refused, so tooth 36 stays healthy:

   ```bash
   curl -s -X POST http://localhost:8080/api/actes \
     -H 'Content-Type: application/json' \
     -d '{"patientId":"patient-julien-roux","dentisteId":"praticien-moreau","dent":16,"typeActe":"DEVITALISATION","notes":"Test de consentement"}'
   ```

   Julien has no signed consent for a root canal, so Dossier Médical refuses the act.

If a page fails just after a restart, wait a few seconds and reload it.
The gateway needs a moment to see the services in Eureka.

## 1b. The events, on the web page

Open `http://localhost:4200` and sign in. No command is needed. Everything is in the left menu. On a small window, open it with the button at the top left. An event takes about one second: open the page again if it was already open. "Déconnexion" is at the top right. Sign in as `dentiste` for these points: this role has every button used below, except "Accepter le devis" in point 2, which is for the patient (`patient-ahmed`). A private window keeps both accounts open.

Before the demo, "Plans & devis" → "Nouveau plan": patient `patient-ahmed`, step 1 "Dévitalisation", step 2 "Pose de couronne", the same tooth for both. Take a tooth that has no act yet in "Odontogramme & actes" (for example 26 on a new database). Use `patient-ahmed`: this patient signed the consent for the root canal. For another patient, the act can be refused with "Consentement signé obligatoire", which is also a rule worth showing.

Or let the agent write the plan, with the three steps of the design document: "Plans & devis" → "À partir d’une note", patient Ahmed, "Dévitalisation, empreinte et couronne sur la 36." Then "Centre de coordination", agent "Clinique" → "Approuver": the plan is a draft. In this case step 2 is the "Empreinte" (this is the step locked in points 3 and 7), and the crown is step 3.

1. **Undo (Saga).** "Laboratoire & prothèses", panel "Laboratoires partenaires" → "Suspendre". On the plan: "Proposer au patient" (the page says "En attente de la réponse du patient"), then "Accord donné à la clinique" → "Enregistrer l'accord". After about one second the plan is back to "Proposé", with the message "Refus du laboratoire". Then "Reprendre" on the same panel.
2. **The patient accepts: `plan.accepte`.** As `patient-ahmed`: "Plans & devis" → "Voir le plan" → "Accepter le devis" → "Oui, j’accepte". As `dentiste`: the plan shows "Accepté par le patient le …". "Laboratoire & prothèses": the crown is ordered. "Agenda clinique", panel "Actes à planifier": the acts are listed. On the plan, "Réserver toutes les séances" books them all at once; for points 4 and 8, do not click it, the crown must not have an appointment yet.
3. **`acte.realise`.** "Odontogramme & actes": patient Ahmed, then choose the "Étape du plan" (it fills the act and the tooth) → "Enregistrer l’acte". Plan page: step 1 is "Réalisée" and invoiced, one follow-up is open, step 2 is locked ("Cicatrisation").
4. **`prothese.prete`.** "Laboratoire & prothèses": on the card of the crown, click "Passer à « … »" until it is "Prête". "Agenda clinique", panel "Actes à planifier" shows "Prothèse prête" (if the crown has no appointment yet).
5. **`suivi.patient.sans.reponse`.** "Suivi post-opératoire", card of the patient → "Examiner" → "Vérifier les réponses": simulated date three days after the opening → "Vérifier". The status is "Sans réponse". "Centre de coordination", agent "Clinique": "Relancer le patient".
6. **`suivi.complication.suspectee`.** Same card → "Examiner" → "Ajouter une réponse": day 3, value 9 → "Envoyer". The follow-up goes to "En alerte". "Agenda clinique": a new urgent appointment. "Centre de coordination" → "Journal des décisions": "Complication suspectée".
7. **`suivi.cicatrisation.confirmee`.** Same card → "Examiner" → "Clôturer". Plan page: step 2 is no longer locked. (Without closing the follow-up: "Débloquer" on the plan page.)
8. **`prothese.en.retard`.** "Agenda clinique", panel "Actes à planifier" → "Prendre rendez-vous" for the crown, in the next days. Then "Laboratoire & prothèses" → "Nouvelle commande": patient Ahmed, the crown step of the plan, a promised date in the past → "Commander". In less than 30 seconds, "Centre de coordination", agent "Laboratoire", shows "Reporter la pose", with the badge "Choisi par l’IA" (the agent, up to 30 seconds more) or "Règle fixe" (Ollama stopped: `docker compose stop ollama`). "Approuver": the appointment is really moved ("Agenda clinique"). Without an appointment for the crown, the proposition is "Relancer le laboratoire".
9. **`creneau.libere`.** Sent by the move of point 8, or directly: "Agenda clinique", click the appointment → "Annuler le rendez-vous". "Journal des décisions": "Créneau libéré". If a patient of the waiting list can take the slot, "Centre de coordination" also shows "Prévenir le patient". (To add a patient to the waiting list: "Agenda clinique" → "Nouveau rendez-vous", on a day without a free slot → "Inscrire en liste d’attente"; or `POST /api/liste-attente` in Swagger.)

10. **One request through four services (Zipkin).** Just after point 2, open `http://localhost:9411/zipkin/?serviceName=plan-traitement&spanName=http%20patch%20%2Fapi%2Fplans%2F%7Bid%7D%2Faccepter&lookback=15m`, then "Run query" and "Show". One trace: the gateway, Plan de Traitement, the message `plan.accepte`, then Agenda and Laboratoire. The creation of a plan with a tooth shows the OpenFeign call to Odontogramme. "Dependencies" (top menu) draws the services that talk to each other.

11. **`suivi.controle.prevu`: the J+1 reminder.** The service sends it by itself on the day of the check. To see it now, with the number of the follow-up opened in point 3 and tomorrow's date (`$TOKEN`: see README, Quick checks):

    ```bash
    curl -s -X POST -H "Authorization: Bearer $TOKEN" "http://localhost:8080/api/suivis/envoyer-rappels?suiviId=2&date=2026-12-29"
    ```

    The e-mail is in Mailpit (`http://localhost:8025`), and in "Centre de coordination" → "Messages aux patients" with "Envoyé par e-mail". A second call sends nothing: one reminder per check.
12. **A service stops (Prometheus and Grafana).** Open `http://localhost:3000`, then `docker compose stop laboratoire-protheses`. The service is red after about 5 seconds, and "Alertes en cours" shows `ServiceArrete` after about 35 seconds. Then `docker compose start laboratoire-protheses`: green again in about 15 seconds.

The two other agents, on the same page:

- **Secrétaire.** "Message d’un patient": a patient who has an appointment, and "Je ne suis pas libre demain matin, je peux venir plutôt l’après-midi ?". The agent proposes "Déplacer le rendez-vous"; "Approuver" moves it and writes to the patient. A message with an urgent word ("très mal", "gonflée") gives "Rappeler le patient en priorité" by a fixed rule, without the AI.
- **Clinique.** "Plan à partir d’une note" (`dentiste` or `ahmed` only): "Détartrage, puis dévitalisation et couronne sur la 16." The agent reads the acts and the teeth; "Approuver" creates the plan as a draft. The role `assistant` cannot approve a plan (403).

To show that messages wait: `docker compose stop coordination-intelligente`, do point 6, show the queue `coordination.suivi` in RabbitMQ (`http://localhost:15672`), then `docker compose start coordination-intelligente`.

To show that a bad message does not block the others: in RabbitMQ, "Queues" → `coordination.agenda` → "Publish message", property `content_type` = `application/json`, payload `{ bad message`. It is tried 4 times in about 8 seconds, then it waits in the queue `dentalcare.erreurs`. To remove it: `dentalcare.erreurs` → "Get messages" with "Automatic ack".

## 2. What is already loaded

| Data | Where it lives |
|---|---|
| Patients, including `patient-ahmed` | Dossier Médical, PostgreSQL |
| Act catalog | Plan de Traitement, PostgreSQL |
| Chairs F1, F2, F3 | Agenda, PostgreSQL |
| 6 acts and 1 prescription | Odontogramme, MySQL |
| Protocol DEVITALISATION and Ahmed’s follow-up | Suivi, MySQL |
| 1 lab, 1 crown order, 1 late bridge | Laboratoire, PostgreSQL |
| Conversation, propositions, audit | Coordination, PostgreSQL |

With Docker, all of this is loaded once, on an empty database, and stays after a restart.
With Maven, the first five services use H2 in memory: they are empty after a restart, then filled again.
Proposition numbers in PostgreSQL stay. If you approve 4 and need another waiting proposition:

```bash
curl -s -X POST http://localhost:8080/api/propositions \
  -H 'Content-Type: application/json' \
  -d '{"patientId":"patient-ahmed","serviceCible":"AGENDA","titre":"Créneau pour la couronne 36","description":"Proposer un rendez-vous de 60 minutes pour la pose de couronne."}'
```

Use the `id` from the answer in the PATCH command.

## 3. Safe reads you can repeat

```bash
curl -s http://localhost:8080/api/dossiers/patient/patient-ahmed | python3 -m json.tool
curl -s http://localhost:8080/api/odontogrammes/patient-ahmed | python3 -m json.tool
curl -s http://localhost:8080/api/actes-catalogue | python3 -m json.tool
curl -s http://localhost:8080/api/fauteuils | python3 -m json.tool
curl -s http://localhost:8080/api/laboratoires | python3 -m json.tool
curl -s http://localhost:8080/api/protheses/en-retard | python3 -m json.tool
curl -s http://localhost:8080/api/protocoles | python3 -m json.tool
curl -s http://localhost:8080/api/suivis/patient/patient-ahmed | python3 -m json.tool
curl -s 'http://localhost:8080/api/propositions?statut=EN_ATTENTE' | python3 -m json.tool
curl -s http://localhost:8080/api/assistant/conversations | python3 -m json.tool
curl -s http://localhost:8080/api/audit | python3 -m json.tool
```

## 4. All gateway endpoints

Base URL: `http://localhost:8080`. Replace `{id}` with a real id from a GET.

### Dossier Médical

| Method | Path |
|---|---|
| POST, GET | `/api/dossiers` |
| GET | `/api/dossiers/{id}` |
| GET | `/api/dossiers/patient/{patientId}` |
| PUT, DELETE | `/api/dossiers/{id}` |
| PATCH | `/api/dossiers/{id}/declarer-aucune-allergie` |
| POST, GET | `/api/dossiers/{id}/allergies` |
| GET, PUT, DELETE | `/api/dossiers/{id}/allergies/{allergieId}` |
| POST, GET | `/api/dossiers/{id}/antecedents` |
| GET, PUT, DELETE | `/api/dossiers/{id}/antecedents/{antecedentId}` |
| POST, GET | `/api/dossiers/{id}/consentements` |
| GET | `/api/dossiers/{id}/consentements/verifier` |
| GET | `/api/dossiers/{id}/consentements/{consentementId}` |
| PATCH | `/api/dossiers/{id}/consentements/{consentementId}/revoquer` |
| GET | `/api/dossiers/{id}/consentements/{consentementId}/integrite` |
| POST, GET | `/api/dossiers/{id}/partages` |
| DELETE | `/api/dossiers/{id}/partages/{partageId}` |
| GET | `/api/dossiers/partages/{token}` |
| GET | `/api/dossiers/{id}/journal-acces` |
| POST | `/api/dossiers/{id}/contre-indications/verifier` |
| POST | `/api/dossiers/patient/{patientId}/contre-indications/verifier` |
| GET | `/api/dossiers/{id}/facteurs-risque` |
| GET | `/api/dossiers/patient/{patientId}/facteurs-risque` |
| GET | `/api/dossiers/patient/{patientId}/consentements/verifier` |

### Plan de Traitement

| Method | Path |
|---|---|
| GET, POST | `/api/actes-catalogue` |
| GET, PUT, DELETE | `/api/actes-catalogue/{code}` |
| POST, GET | `/api/plans` |
| GET, PUT, DELETE | `/api/plans/{id}` |
| GET, POST | `/api/plans/{id}/etapes` |
| GET, PUT, DELETE | `/api/plans/{id}/etapes/{etapeId}` |
| PATCH | `/api/plans/{id}/proposer` |
| PATCH | `/api/plans/{id}/accepter` |
| PATCH | `/api/plans/{id}/reserver-seances` |
| PATCH | `/api/plans/{id}/demarrer` |
| PATCH | `/api/plans/{id}/etapes/{etapeId}/debloquer` |
| PATCH | `/api/plans/{id}/abandonner` |
| POST | `/api/plans/{id}/etapes/{etapeId}/realiser` |
| GET | `/api/plans/{id}/devis` |
| GET | `/api/plans/{id}/echeancier` |
| GET | `/api/plans/{id}/factures` |

### Agenda Clinique

| Method | Path |
|---|---|
| GET, POST | `/api/fauteuils` |
| GET, PUT, DELETE | `/api/fauteuils/{id}` |
| PATCH | `/api/fauteuils/{id}/hors-service` |
| PATCH | `/api/fauteuils/{id}/en-service` |
| GET, POST | `/api/disponibilites` |
| GET, PUT, DELETE | `/api/disponibilites/{id}` |
| GET | `/api/creneaux` |
| GET, POST | `/api/rdv` |
| GET | `/api/rdv/a-planifier` |
| GET | `/api/rdv/{id}` |
| PATCH | `/api/rdv/{id}/annuler` |
| PATCH | `/api/rdv/{id}/deplacer` |
| PATCH | `/api/rdv/{id}/terminer` |
| PATCH | `/api/rdv/{id}/absent` |
| POST | `/api/rdv/urgence` |
| GET, POST | `/api/liste-attente` |
| DELETE | `/api/liste-attente/{id}` |
| GET | `/api/offres` |
| POST | `/api/offres/{id}/accepter` |
| POST | `/api/offres/{id}/refuser` |
| POST | `/api/offres/verifier-expirations` |

### Odontogramme et Actes

| Method | Path |
|---|---|
| GET | `/api/odontogrammes/{patientId}` |
| GET | `/api/odontogrammes/{patientId}/dents/{n}/historique` |
| POST | `/api/odontogrammes/{patientId}/dents/{n}/corrections` |
| GET, POST | `/api/actes` |
| GET | `/api/actes/{id}` |
| GET | `/api/actes?patientId=patient-ahmed` |
| GET | `/api/actes/recents` |
| GET, POST | `/api/ordonnances` |
| GET | `/api/ordonnances/{id}` |
| GET | `/api/ordonnances?patientId=patient-ahmed` |

This changes a tooth. Use 26 here, and leave 36 untouched until the demo.

```bash
curl -s -X POST http://localhost:8080/api/actes \
  -H 'Content-Type: application/json' \
  -d '{"patientId":"patient-ahmed","dentisteId":"praticien-moreau","dent":26,"typeActe":"DEVITALISATION","date":"2026-12-03T09:00:00","notes":"Test avant la démo"}'
```

### Laboratoire et Prothèses

| Method | Path |
|---|---|
| GET, POST | `/api/laboratoires` |
| GET, PUT, DELETE | `/api/laboratoires/{id}` |
| GET | `/api/laboratoires/{id}/commandes` |
| PATCH | `/api/laboratoires/{id}/suspendre` |
| PATCH | `/api/laboratoires/{id}/reprendre` |
| GET | `/api/protheses` |
| POST | `/api/protheses?laboratoireId=1` |
| GET | `/api/protheses/{id}` |
| PATCH | `/api/protheses/{id}/statut?statut=ACCEPTEE` |
| POST | `/api/protheses/{id}/retouches?motif=occlusion` |
| GET | `/api/protheses/{id}/retouches` |
| GET | `/api/protheses/en-retard` |

A new order only accepts the next status. The first change from `EN_ATTENTE` is `ACCEPTEE`.

### Suivi Post-opératoire

| Method | Path |
|---|---|
| GET, POST | `/api/protocoles` |
| GET, PUT, DELETE | `/api/protocoles/{id}` |
| POST | `/api/suivis` |
| GET | `/api/suivis/alertes` |
| GET | `/api/suivis` |
| GET | `/api/suivis/patient/{patientId}` |
| GET, DELETE | `/api/suivis/{id}` |
| GET | `/api/suivis/{id}/consignes` |
| GET, POST | `/api/suivis/{id}/reponses` |
| PATCH | `/api/suivis/{id}/prendre-en-charge` |
| PATCH | `/api/suivis/{id}/cloturer` |
| POST | `/api/suivis/envoyer-rappels` |
| POST | `/api/suivis/verifier-reponses` |

A calm answer (pain 3) stays `ACTIF`. A pain of 7 or more moves the follow-up to `EN_ALERTE`.
`prendre-en-charge` works only from `EN_ALERTE`.

```bash
curl -s -X POST http://localhost:8080/api/suivis/1/reponses \
  -H 'Content-Type: application/json' \
  -d '{"jour":1,"questionId":1,"valeur":3}'
```

### Coordination

| Method | Path |
|---|---|
| GET | `/api/propositions` |
| GET | `/api/propositions?statut=EN_ATTENTE` |
| GET | `/api/propositions/{id}` |
| POST | `/api/propositions` |
| PATCH | `/api/propositions/{id}/approuver` |
| PATCH | `/api/propositions/{id}/rejeter` |
| GET, POST | `/api/assistant/conversations` |
| GET | `/api/assistant/conversations/{id}` |
| POST | `/api/assistant/conversations/{id}/messages` |
| POST | `/api/assistant/messages` (agent Secrétaire) |
| POST | `/api/assistant/plans` (agent Clinique) |
| GET | `/api/notifications` |
| GET | `/api/audit` |

Save proposition 4 for the demo. To test reject, create another proposition and call `/rejeter` on that id.

## 5. Sentences for the questions

- The browser talks only to the gateway. The gateway asks Eureka for the service name. No service address is written in the client.
- Each service has its own database. In Docker, Odontogramme and Suivi use MySQL, and the five others use PostgreSQL. H2 is only for the tests and the Maven runs.
- Odontogramme asks Dossier Médical before an invasive act and before a prescription. Suivi asks Dossier Médical whether the follow-up must be reinforced. Agenda reads the act duration from Plan de Traitement and keeps a local copy if the plan is down. The calls use OpenFeign and the service name in Eureka. RabbitMQ is séance 7, Keycloak séance 8, Docker séance 9.
- The token is checked twice: by the gateway, then by the service itself (401 without a token, 403 for a delete without the `admin` role). An OpenFeign call sends the user's token; a call started by a RabbitMQ message uses the service account `dentalcare-services`.
- Suivi is reached through the gateway and uses the same patient id, `patient-ahmed`. Recording a dévitalisation or an extraction also opens a follow-up, because these two acts have a protocol. The other acts, for example an implant, stay in the odontogram only.
