# Se connecter, puis appeler un service par la Gateway

```mermaid
sequenceDiagram
    actor U as Utilisateur
    participant F as Front-end Angular
    participant K as Keycloak
    participant G as API Gateway
    participant E as Eureka
    participant P as plan-traitement

    U->>F: ouvre http://localhost:4200
    F->>K: page de connexion (Authorization Code + PKCE)
    U->>K: nom d'utilisateur et mot de passe
    K-->>F: access token (JWT signé par Keycloak)

    F->>G: GET /api/plans + Authorization: Bearer token
    G->>K: lit les clés publiques (la première fois)
    G->>G: vérifie signature, émetteur, expiration
    G->>E: où est plan-traitement ? (registre gardé en cache)
    E-->>G: adresse du service
    G->>P: GET /api/plans + le même token
    P->>P: vérifie le token à son tour
    P-->>G: 200 + liste des plans
    G-->>F: 200

    Note over F,G: Sans token, ou token expiré : 401, la Gateway n'appelle pas le service
    Note over F,G: DELETE /api/... avec le rôle user seulement, ou un rôle sans ce droit : 403
```

- Gateway : `Backend/api-gateway/.../security/SecurityConfig.java` et `ApiGatewayApplication.java` (routes `lb://nom-du-service`).
- Service : `Backend/plan-traitement/.../config/SecurityConfig.java`, et `@PreAuthorize("hasRole('admin')")` sur les suppressions.
- Les rôles sont lus dans le token : `resource_access.dentalcare-gateway.roles`.
