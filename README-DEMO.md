# Friday demo and endpoint tests

Everything below goes through the API Gateway: `http://localhost:8080`.

Since the Keycloak step, the gateway needs a token. For this script either add `-H "Authorization: Bearer $TOKEN"` to each `curl` (see README, Quick checks), or start the gateway with `SECURITY_ENABLED=false`.
Eureka is only to show that the services are registered: `http://localhost:8761`.

A browser often shows a blank page for these URLs because the response is JSON.
Open them in Chrome, or print them in the terminal:

```bash
curl -s http://localhost:8080/api/fauteuils | python3 -m json.tool
```

Swagger for all services: `http://localhost:8080/swagger-ui.html`. With Docker, the services publish no port of their own.

Do not run the approval command until you are in front of the teacher.
Proposition **4** is the one still waiting (`EN_ATTENTE`). On a new Docker database it is proposition **1**: check the number on the "Propositions" page, and use it below.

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

Open `http://localhost:4200` and sign in. The pages are in the menu "Services". Events take about one second: use "Actualiser".

1. **Undo (Saga).** "Laboratoires" → "Suspendre". Create a plan for `patient-ahmed` with two acts on tooth 46: root canal, then crown. "Proposer au patient", "Accepter le plan": the plan goes back to "Proposé" with the message "Refus du laboratoire". Then "Laboratoires" → "Reprendre", and "Accepter le plan" again.
2. **`plan.accepte`.** "Commandes de prothèses": the crown is ordered. "Actes à planifier": the two acts are listed.
3. **`acte.realise`.** Record the act (replace 24 by the number of the first step, given by `GET /api/plans/{id}`):

   ```bash
   curl -s -X POST http://localhost:8080/api/actes -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"patientId":"patient-ahmed","dentisteId":"praticien-moreau","dent":46,"typeActe":"DEVITALISATION","etapePlanId":24}'
   ```

   Plan page: step 1 is "Réalisée" and invoiced, one follow-up is open, step 2 is locked ("Cicatrisation").
4. **`prothese.prete`.** "Commandes de prothèses": "Accepter", "Lancer la fabrication", "Contrôler", "Déclarer prête". "Actes à planifier" shows "Prothèse prête".
5. **`suivi.patient.sans.reponse`.** Pretend some days have passed (replace 7 by the number of the follow-up, and use a date 3 days after today):

   ```bash
   curl -s -X POST "http://localhost:8080/api/suivis/verifier-reponses?suiviId=7&date=2026-12-30" -H "Authorization: Bearer $TOKEN"
   ```

   "Propositions": "Relancer le patient".
6. **`suivi.complication.suspectee`.** The patient answers 9 out of 10:

   ```bash
   curl -s -X POST http://localhost:8080/api/suivis/7/reponses -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"jour":3,"questionId":1,"valeur":9}'
   ```

   "Rendez-vous": a new line with the badge "Urgent". "Journal d'audit": "Complication suspectée".
7. **`suivi.cicatrisation.confirmee`.** Plan page, "Suivis ouverts" → "Clôturer": step 2 is no longer locked. (Without closing: "Débloquer".)
8. **`prothese.en.retard`.** Already visible on a new database, one minute after the start: "Propositions" → "Relancer le laboratoire", for the late bridge. For "Reporter la pose", book the crown of step 25 in "Actes à planifier" in the next days, then create a late order for the same step:

   ```bash
   curl -s -X POST "http://localhost:8080/api/protheses?laboratoireId=1" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"patientId":"patient-ahmed","planId":16,"etapePlanId":25,"dent":46,"typeProthese":"Couronne dent 46","datePromesse":"2026-12-25"}'
   ```

   One minute later, "Propositions" → "Approuver": the appointment is really moved.
9. **`creneau.libere`.** Sent by the move of point 8: "Journal d'audit" → "Créneau libéré". If a patient is on the waiting list (`POST /api/liste-attente`), "Propositions" also shows "Prévenir le patient".

To show that messages wait: `docker stop coordination-intelligente`, do point 6, show the queue `coordination.suivi` in RabbitMQ (`http://localhost:15672`), then `docker start coordination-intelligente`.

## 2. What is already loaded

| Data | Where it lives |
|---|---|
| Patients, including `patient-ahmed` | Dossier Médical, H2, recreated at startup |
| Act catalog | Plan de Traitement, H2, recreated at startup |
| Chairs F1, F2, F3 | Agenda, H2, recreated at startup |
| 6 acts and 1 prescription | Odontogramme, H2, recreated at startup |
| Protocol DEVITALISATION and Ahmed’s follow-up | Suivi, H2, recreated at startup |
| 1 lab, 1 crown order, 1 late bridge | Laboratoire, PostgreSQL, kept after restart |
| Conversation, propositions, audit | Coordination, PostgreSQL, kept after restart |

The five H2 databases are empty again after a restart, then the seed code fills them.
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
| POST, GET, DELETE | `/api/dossiers/{id}/partages` and `/api/dossiers/{id}/partages/{partageId}` |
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
| PATCH | `/api/plans/{id}/demarrer` |
| PATCH | `/api/plans/{id}/abandonner` |
| POST | `/api/plans/{id}/etapes/{etapeId}/realiser` |
| GET | `/api/plans/{id}/devis` |
| GET | `/api/plans/{id}/echeancier` |
| GET | `/api/plans/{id}/factures` |

### Agenda Clinique

| Method | Path |
|---|---|
| GET, POST | `/api/fauteuils` |
| GET | `/api/fauteuils/{id}` |
| PATCH | `/api/fauteuils/{id}/hors-service` |
| PATCH | `/api/fauteuils/{id}/en-service` |
| GET, POST | `/api/disponibilites` |
| DELETE | `/api/disponibilites/{id}` |
| GET | `/api/creneaux` |
| GET, POST | `/api/rdv` |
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
| GET | `/api/laboratoires/{id}` |
| GET | `/api/laboratoires/{id}/commandes` |
| POST | `/api/protheses?laboratoireId=1` |
| GET | `/api/protheses/{id}` |
| PATCH | `/api/protheses/{id}/statut?statut=ACCEPTEE` |
| POST | `/api/protheses/{id}/retouches?motif=occlusion` |
| GET | `/api/protheses/en-retard` |

A new order only accepts the next status. The first change from `EN_ATTENTE` is `ACCEPTEE`.

### Suivi Post-opératoire

| Method | Path |
|---|---|
| GET, POST | `/api/protocoles` |
| GET, DELETE | `/api/protocoles/{id}` |
| POST | `/api/suivis` |
| GET | `/api/suivis/alertes` |
| GET | `/api/suivis/patient/{patientId}` |
| GET, DELETE | `/api/suivis/{id}` |
| GET | `/api/suivis/{id}/consignes` |
| POST | `/api/suivis/{id}/reponses` |
| PATCH | `/api/suivis/{id}/prendre-en-charge` |
| PATCH | `/api/suivis/{id}/cloturer` |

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
| GET | `/api/audit` |

Save proposition 4 for the demo. To test reject, create another proposition and call `/rejeter` on that id.

## 5. Sentences for the questions

- The browser talks only to the gateway. The gateway asks Eureka for the service name. No service address is written in the client.
- Each service has its own database. Dossier, Plan, Agenda, Odontogramme, and Suivi use H2 so this laptop starts without MySQL. Laboratoire and Coordination use PostgreSQL.
- Odontogramme asks Dossier Médical before an invasive act and before a prescription. Suivi asks Dossier Médical whether the follow-up must be reinforced. Agenda reads the act duration from Plan de Traitement and keeps a local copy if the plan is down. The calls use OpenFeign and the service name in Eureka. RabbitMQ is séance 7, Keycloak séance 8, Docker séance 9.
- Suivi is reached through the gateway and uses the same patient id, `patient-ahmed`. Recording a dévitalisation also opens a follow-up when that protocol exists. Extraction and implant have no protocol yet, so those acts stay in the odontogram only.
