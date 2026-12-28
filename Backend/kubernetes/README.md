# Laboratoire dans Kubernetes

Un seul service pour montrer Kubernetes : `laboratoire-protheses`, en deux exemplaires, avec sa base PostgreSQL. Le reste de l'application continue de tourner avec Docker Compose.

| Fichier | Ce qu'il crée |
|---|---|
| `namespace.yaml` | L'espace `dentalcare` : tout supprimer d'un coup est facile |
| `configuration.yaml` | Un ConfigMap (réglages) et un Secret (mot de passe de la base) |
| `postgres.yaml` | La base : un StatefulSet, un disque de 1 Gi et un Service interne |
| `laboratoire.yaml` | Un Deployment de deux pods, trois sondes, et le Service qui partage les requêtes |

## Avant de commencer

1. Docker Desktop → Settings → Kubernetes → Enable Kubernetes. Il faut environ 2 Go de mémoire libre : arrêter les services inutiles de Docker Compose, mais garder `keycloak` pour les tokens.
2. L'image doit exister : `docker compose build laboratoire-protheses`. Si Docker Desktop crée le cluster avec « kind », les pods peuvent ne pas voir cette image (état `ErrImagePull`) : choisir « Kubeadm ».

## Lancer

```bash
kubectl config use-context docker-desktop
```

```bash
kubectl apply -k Backend/kubernetes/laboratoire-protheses
```

```bash
kubectl -n dentalcare get pods -w
```

Attendre `1/1 Running` pour `postgres-labo-0` et pour les deux pods du laboratoire. Au tout premier démarrage, un pod peut redémarrer une fois, le temps que la base soit prête.

## Montrer

Ouvrir le service sur le Mac, puis `http://localhost:8095/swagger-ui.html` :

```bash
kubectl -n dentalcare port-forward service/laboratoire-protheses 8095:8085
```

Supprimer un pod, avec un nom copié depuis `get pods` : Kubernetes en crée un autre, et le deuxième continue de répondre.

```bash
kubectl -n dentalcare delete pod <nom-du-pod>
```

`port-forward` reste attaché à un seul pod : le relancer si c'est celui-là.

Passer à trois exemplaires, puis revenir à deux :

```bash
kubectl -n dentalcare scale deployment/laboratoire-protheses --replicas=3
```

## Tout enlever

Cette commande supprime aussi la base du cluster. Les bases de Docker Compose ne sont pas touchées.

```bash
kubectl delete -k Backend/kubernetes/laboratoire-protheses
```

## À savoir

- **Les trois sondes.** `startup` laisse le temps de démarrer. `readiness` vérifie aussi la base : si elle est en panne, le pod ne reçoit plus de requêtes. `liveness` ne la vérifie pas : redémarrer le service ne répare pas une base.
- **Pas d'Eureka ici.** Le Service Kubernetes trouve les pods et partage les requêtes. La Gateway de Docker Compose ne connaît donc pas ces pods.
- **Pas de RabbitMQ ici.** Le service répond quand même, mais il ne reçoit pas les plans acceptés et n'annonce pas les retards. Il ne faut pas le brancher sur le RabbitMQ de Docker Compose : les deux laboratoires se partageraient les messages, avec deux bases différentes.
- **Le mot de passe** est celui de la démonstration. Un Secret est encodé, pas chiffré.
