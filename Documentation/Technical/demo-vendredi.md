# Validation de vendredi — scénario de démonstration

The current script, including proposition 4 and every gateway endpoint, is [README-DEMO.md](../../README-DEMO.md).

Tout passe par la gateway `http://localhost:8080`. Eureka sert à montrer que les services sont enregistrés, pas à appeler les API.

Patient du fil conducteur : **patient-ahmed**, couronne sur la dent 36. Les données ci-dessous sont déjà chargées au démarrage.

## Avant de parler

1. Lancer `./scripts/start-s5.sh` (Eureka, les 7 services, la gateway).
2. Ouvrir http://localhost:8761 et montrer les 7 services plus `API-GATEWAY` au statut UP.
3. Attendre quelques secondes après le démarrage de la gateway. Le premier appel peut répondre 500 tant que le registre Eureka n'est pas recopié.

## Scénario (environ 5 minutes)

1. **Dossier.** Le parcours du patient existe déjà.

   `GET http://localhost:8080/api/dossiers/patient/patient-ahmed`

2. **Odontogramme.** La dent 36 est encore saine : la dévitalisation, l'empreinte et la couronne sont le geste fait en direct. La 46 est déjà soignée, la 48 est extraite.

   `GET http://localhost:8080/api/odontogrammes/patient-ahmed`

3. **Plan de traitement.** Le catalogue d'actes est chargé.

   `GET http://localhost:8080/api/actes-catalogue`

4. **Agenda.** Les fauteuils de démo sont là. Créer un rendez-vous montre le POST.

   `GET http://localhost:8080/api/fauteuils`

5. **Laboratoire.** Une couronne est promise, un bridge est déjà en retard.

   `GET http://localhost:8080/api/protheses/en-retard`
   `GET http://localhost:8080/api/laboratoires`

6. **Suivi.** Le protocole DEVITALISATION et un suivi ouvert pour patient-ahmed (acte 101) sont chargés.

   `GET http://localhost:8080/api/protocoles`
   `GET http://localhost:8080/api/suivis/patient/patient-ahmed`

7. **Coordination.** Une proposition est en attente. L'approuver écrit l'audit. C'est le geste CRUD à faire en séance.

   `GET http://localhost:8080/api/propositions?statut=EN_ATTENTE`
   `PATCH http://localhost:8080/api/propositions/{id}/approuver`
   `GET http://localhost:8080/api/audit`

Swagger de chaque service : `http://localhost:8081` à `8087`, chemin `/swagger-ui.html` ou `/swagger-ui/index.html`.

## Ce qu'il faut pouvoir justifier

- Un client ne parle qu'à la gateway. La gateway trouve le service par son nom dans Eureka (`lb://dossier-medical`, etc.), pas par une adresse écrite en dur.
- Chaque service a sa base. Dossier, plan, agenda, odontogramme et suivi démarrent sur H2 pour que la machine de démo n'ait rien à installer. Odontogramme et suivi repassent sur MySQL si `ODONTOGRAMME_DB_URL` ou `SPRING_DATASOURCE_URL` est défini. Laboratoire et coordination utilisent PostgreSQL.
- Les services ne s'appellent pas encore entre eux. OpenFeign est la séance 6, RabbitMQ la séance 7, Keycloak la séance 8, Docker la séance 9. La coordination ne contient pas de modèle : une proposition est saisie et validée par un praticien.
- Un deuxième `PATCH .../approuver` sur la même proposition répond 409. La décision n'est prise qu'une fois, et elle reste dans l'audit.
