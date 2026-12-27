# Keycloak — realm `dentalcare` (chapitre 8)

`dentalcare-realm.json` est importé automatiquement au démarrage de Keycloak
(`docker compose up`, option `--import-realm`). `Documentation/dentalcare-realm.json` en est une copie, à refaire après chaque changement. Console : http://localhost:8180 (admin / admin).

| Élément | Valeur |
|---|---|
| Realm | `dentalcare` |
| Client de la Gateway | `dentalcare-gateway` (confidentiel, secret `dentalcare-gateway-secret`, rôles `admin` et `user`) |
| Client du front-end | `dentalcare-frontend` (public, Authorization Code + PKCE, http://localhost:4200) |
| Page de connexion | thème `dentalcare` (`keycloak/themes/dentalcare`), en français |
| Compte de service | `dentalcare-services` (confidentiel, Client Credentials, secret `dentalcare-services-secret`, aucun rôle) : appels OpenFeign sans utilisateur |
| Utilisateur admin | `ahmed` / `ahmed123` (rôles admin + user) |
| Utilisateur simple | `amine` / `amine123` (rôle user) |

Comptes et secret de démonstration uniquement : à changer hors du cadre du projet.

## Règles appliquées par la Gateway, puis par chaque microservice

| Requête | Résultat |
|---|---|
| Sans token, ou token invalide / expiré | **401 Unauthorized** |
| `DELETE /api/**` avec le rôle `user` seulement | **403 Forbidden** |
| `DELETE /api/**` avec le rôle `admin` | autorisé |
| Toute autre requête `/api/**` avec un token valide | autorisée |
| `/eureka/**`, `/actuator/health`, Swagger (`/swagger-ui.html`, `GET /docs/*/api-docs`) | publiques |

## Tester avec curl (ou Postman, onglet Authorization → OAuth 2.0 / Password)

```bash
TOKEN=$(curl -s -d client_id=dentalcare-gateway -d client_secret=dentalcare-gateway-secret \
  -d grant_type=password -d username=amine -d password=amine123 \
  http://localhost:8180/realms/dentalcare/protocol/openid-connect/token | python3 -c 'import sys,json;print(json.load(sys.stdin)["access_token"])')

curl -i http://localhost:8080/api/actes-catalogue                                   # 401
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/actes-catalogue # 200
curl -i -X DELETE -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/actes-catalogue/DETARTRAGE  # 403 (amine n'est pas admin)
```

Pour une démo sans Keycloak (lancement Maven) : lancer la Gateway et les services avec `SECURITY_ENABLED=false`.

## Keycloak déjà lancé avant l'ajout de `dentalcare-services`

Le fichier JSON est lu seulement quand le conteneur est créé. Pour le relire :
`docker compose up -d --force-recreate keycloak` (les utilisateurs ajoutés à la main dans la console sont perdus,
les bases des services ne changent pas ; il faut se reconnecter).
