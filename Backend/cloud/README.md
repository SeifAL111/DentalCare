# Odontogramme sur une machine en ligne (KillerCoda)

KillerCoda prête une machine Linux dans le navigateur, gratuitement, pendant une heure. On y lance un seul service, `odontogramme-actes`, avec sa base MySQL. Tout s'efface à la fin de l'heure : c'est une démonstration, pas un hébergement.

## Étapes

1. Ouvrir https://killercoda.com/playgrounds, se connecter avec son propre compte, choisir **Ubuntu**.
2. Vérifier la machine. Il faut Docker, et environ 1,5 Go de mémoire disponible (colonne `available`) :

```bash
docker compose version && free -h
```

3. Copier le projet, avec la branche qui contient ce dossier :

```bash
git clone --depth 1 --branch main https://github.com/SeifAL111/DentalCare.git && cd DentalCare
```

4. Construire et lancer. La première fois, Maven télécharge ses dépendances : compter plusieurs minutes.

```bash
docker compose -f Backend/cloud/docker-compose.yml up -d --build --wait
```

5. Ouvrir le port : menu en haut à droite → **Traffic / Ports** → `8084` → Access. Ajouter `/swagger-ui.html` à l'adresse.

## Montrer

Dans Swagger : `POST /api/actes` avec l'exemple proposé, puis `GET /api/odontogrammes/patient-ahmed`. Redémarrer ensuite, et relire : l'acte est toujours là, car MySQL garde ses données dans un volume.

```bash
docker compose -f Backend/cloud/docker-compose.yml restart
```

## Tout arrêter

```bash
docker compose -f Backend/cloud/docker-compose.yml down -v
```

## À savoir

- **Pas de sécurité ici.** Le service est seul, sans Keycloak (`SECURITY_ENABLED=false`) : toute personne qui a l'adresse peut lire et écrire. Mettre seulement des données de démonstration, jamais un vrai patient.
- **Pas d'appel aux autres services.** Le consentement et les allergies viennent du Dossier Médical : ils ne sont pas vérifiés ici. L'événement `acte.realise` n'est pas publié, et les journaux l'indiquent.
- **MySQL n'a pas de port public** : seul l'odontogramme peut le joindre.
- **Essayé le 28 décembre 2026 sur un Mac**, avec ce fichier : prêt en 17 secondes (image déjà construite), environ 600 Mo de mémoire. Pas encore essayé sur KillerCoda.
