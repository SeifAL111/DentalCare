# Notes par membre : ce qui a été ajouté pour la version finale

Chaque partie a sa branche, faite à partir de `feature/plan-tracing`. Toutes sont réunies dans `feature/v2-candidate`. Chacun doit relire sa branche avant la soutenance : `git log feature/plan-tracing..feature/<branche>`, puis `git show <commit>`.

## Partie de chaque membre

### Ahmed Bejaoui : Plan de Traitement et traçage Zipkin (`feature/plan-tracing`)

- **Changé :** chaque requête a un numéro de trace, gardé dans les appels OpenFeign et dans les messages RabbitMQ.
- **Pourquoi :** voir où passe le temps et quel service a échoué, sans lire huit journaux.
- **À montrer :** accepter un plan, puis ouvrir Zipkin : une seule trace, de la Gateway au Plan, puis Agenda et Laboratoire.
- **Question possible :** « Et si Zipkin est arrêté ? » L'application répond pareil ; les traces de ce moment sont perdues.
- **Question possible :** « Quelle différence avec Grafana ? » Grafana montre des nombres (combien, combien de temps). Zipkin montre le chemin d'une requête.

### Arij : Dossier Médical (`feature/dossier-docs`)

- **Changé :** Swagger donne maintenant tous les codes possibles (37 ajoutés) et 123 exemples de réponse. Aucune règle n'a changé.
- **Pourquoi :** une autre équipe doit pouvoir utiliser l'API sans lire le code.
- **Preuve :** `DocumentationSwaggerTest` relit les 33 opérations et échoue si un code manque.
- **À montrer :** Swagger du Dossier, une opération avec 403 (consentement absent) et son exemple.
- **Question possible :** « Quelle différence entre 401 et 403 ? » 401 : pas de token valide. 403 : token valide, mais pas le droit.
- **Question possible :** « Qui peut ouvrir un lien de partage ? » Le lien contient un code secret et expire. Limite connue : le `praticienId` vient de la requête, il n'est pas comparé au compte Keycloak.

### Nour : Agenda (`feature/agenda-finition`)

- **Changé :** modifier ou supprimer un fauteuil, lire ou modifier une disponibilité. Toutes les erreurs ont le même format (Problem Details).
- **Pourquoi :** avant, une erreur de saisie dans un fauteuil ne pouvait pas être corrigée.
- **Règles :** un fauteuil qui a des rendez-vous ne se supprime pas (409). Deux disponibilités du même praticien ne se chevauchent pas (409).
- **Preuve :** `AgendaApiTest`, 29 opérations documentées.
- **Question possible :** « Et si quelqu'un réserve pendant la suppression ? » La ligne du fauteuil est verrouillée dans la base : l'une des deux actions attend l'autre.
- **Question possible :** « Pourquoi 409 et pas 400 ? » La demande est bien écrite, mais elle est en conflit avec l'état actuel.

### Seifeddine : Laboratoire (`feature/labo-finition`)

- **Changé :** l'API échange des DTO, plus les entités. Modifier ou supprimer un laboratoire, lire les retouches d'une commande.
- **Pourquoi :** avec une entité dans l'API, changer une table casse le front-end, et un champ interne peut sortir.
- **Règle corrigée :** une retouche est possible seulement depuis CONTROLE, LIVREE ou POSEE. Avant, cinq autres statuts l'acceptaient.
- **Deuxième correction :** avec deux exemplaires du service, un retard était annoncé deux fois. Maintenant la commande est verrouillée (`SELECT … FOR UPDATE`) : un seul l'annonce.
- **Preuve :** `ReglesLaboratoireTest`. Ces deux tests échouaient avant la correction.
- **Question possible :** « Pourquoi ne pas supprimer un laboratoire qui a des commandes ? » L'historique serait perdu : on répond 409 et on propose de le suspendre.

### Ahmed Guesmi : Odontogramme (`feature/odontogramme-finition`)

- **Changé :** un dentiste signe ses actes et ses ordonnances avec le nom de son token. Le `dentisteId` envoyé dans la requête est ignoré pour lui.
- **Pourquoi :** avant, un dentiste pouvait écrire un acte au nom d'un autre.
- **Aussi :** erreurs au format Problem Details ; un mauvais type de contenu donne 415, et plus 500.
- **Preuve :** `ErreursEtSignatureTest`. Le test de signature échouait avant la correction.
- **Question possible :** « Pourquoi pas de PUT ni de DELETE sur un acte ? » Un acte médical ne s'efface pas : on ajoute une correction, et l'historique reste.
- **Limite connue :** si le dentiste saisit l'acte suivant avant la cicatrisation, l'Odontogramme l'enregistre, car c'est un fait clinique. Le plan refuse l'étape et ne la facture pas, mais le dentiste n'est pas averti.
- **Question possible :** « Si le Dossier est arrêté ? » L'acte est enregistré avec un avertissement : le consentement n'a pas pu être vérifié.

### Youssef : Suivi post-opératoire (`feature/suivi-finition`)

- **Changé :** modifier un protocole ; supprimer un protocole utilisé donne 409, et plus 500 ; un protocole d'exemple pour l'extraction.
- **Pourquoi :** une erreur 500 affichait un texte interne de Spring. Maintenant le message est clair, au format Problem Details.
- **Règle :** une question qui a déjà des réponses ne peut pas être retirée, sinon les réponses n'ont plus de sens.
- **Preuve :** `ProtocoleApiTest`.
- **À dire clairement :** les valeurs du protocole EXTRACTION sont copiées de la dévitalisation. Un dentiste doit les valider ; c'est écrit dans le protocole.
- **Question possible :** « Pourquoi 409 pour la suppression ? » Des suivis de patients utilisent encore ce protocole.

## Valeur ajoutée

CI/CD et les alertes sont pour Arij et Nour. Pour les trois autres, une proposition selon le service concerné : rappels pour Youssef, Kubernetes pour Seifeddine, démonstration en ligne pour Ahmed Guesmi.

### CI/CD (`feature/ci-cd`)

- **CI :** à chaque push, GitHub lance les tests de tous les services et du front-end. Un téléchargement refusé est réessayé, jamais un test.
- **CD :** depuis `main` ou un tag `v2.0`, les 11 images Docker sont construites et publiées sur `ghcr.io`, après les tests.
- **Pourquoi :** une image publiée vient toujours d'un code testé.
- **Sécurité :** GitHub crée un token pour ce travail et le supprime ensuite. Aucun mot de passe dans le dépôt.
- **À dire clairement :** la publication s'exécutera pour la première fois au premier push sur `main` ou au premier tag.
- **Question possible :** « Livraison ou déploiement continu ? » Livraison : l'image est prête, mais aucun serveur n'est mis à jour tout seul.

### Alertes et mesures (`feature/monitoring`)

- **Changé :** une alerte si un service est arrêté depuis 30 secondes, une autre si un circuit breaker est ouvert. Grafana montre l'agenda : rendez-vous par statut, urgences, liste d'attente, doubles réservations refusées.
- **Pourquoi 30 secondes :** un simple redémarrage ne doit pas déclencher l'alerte.
- **Preuve :** les règles ont leur test (`monitoring/tests/alertes-test.yml`, avec `promtool`).
- **À montrer :** `docker compose stop dossier-medical`, attendre 40 secondes, regarder « Alertes en cours », puis `docker compose start dossier-medical`.
- **Question possible :** « Qui reçoit l'alerte ? » Personne : elle s'affiche. Pour l'envoyer, il faudrait Alertmanager.

### Rappels par e-mail (`feature/rappels`)

- **Changé :** à J+1 et J+3, le patient qui n'a pas répondu reçoit un e-mail de rappel, une seule fois par contrôle.
- **Chemin :** Suivi publie `suivi.controle.prevu` dans RabbitMQ. Coordination le lit et envoie l'e-mail.
- **Mailpit :** une boîte aux lettres de test, sur la machine. Aucun e-mail ne part sur Internet.
- **Vie privée :** l'e-mail ne dit ni l'acte ni l'état de santé.
- **À montrer :** `POST /api/suivis/envoyer-rappels?suiviId=…&date=…` avec la date de demain, puis `http://localhost:8025`.
- **Question possible :** « Pourquoi RabbitMQ et pas un appel direct ? » Si Coordination est arrêtée, le message attend dans la queue et part plus tard.

### Kubernetes (`feature/kubernetes`)

- **Changé :** les fichiers pour lancer le Laboratoire en deux exemplaires, avec sa base PostgreSQL.
- **Pourquoi :** si un pod tombe, Kubernetes en recrée un, et l'autre continue de répondre.
- **Sondes :** `readiness` décide si le pod reçoit des requêtes. `liveness` décide s'il faut le redémarrer.
- **À dire clairement :** les fichiers sont vérifiés avec le schéma officiel, et les mêmes réglages ont tourné dans Docker en deux exemplaires. Ils n'ont pas encore tourné dans un vrai cluster.
- **Question possible :** « Où est Eureka ? » Pas ici : le Service Kubernetes trouve les pods et partage les requêtes.

### Démonstration en ligne (`feature/cloud`)

- **Changé :** un petit fichier Compose et un guide pour lancer l'Odontogramme avec MySQL sur une machine KillerCoda.
- **Pourquoi un seul service :** la machine gratuite est petite et s'efface après une heure.
- **Sécurité :** pas de Keycloak ici, donc seulement des données de démonstration.
- **À dire clairement :** essayé sur un Mac avec ce fichier, pas encore sur KillerCoda.
- **Question possible :** « Comment les données restent après un redémarrage ? » MySQL écrit dans un volume Docker, qui n'est pas supprimé avec le conteneur.
