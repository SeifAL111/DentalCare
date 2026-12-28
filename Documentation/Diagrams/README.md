# Diagrammes de la version finale

| Fichier | Contenu |
|---|---|
| [01-architecture-finale.md](01-architecture-finale.md) | Les conteneurs, les bases, les appels OpenFeign et les événements RabbitMQ |
| [02-connexion-et-appel.md](02-connexion-et-appel.md) | Se connecter avec Keycloak, puis appeler un service par la Gateway (200, 401, 403) |
| [03-accepter-un-plan.md](03-accepter-un-plan.md) | Accepter un plan : RabbitMQ, puis OpenFeign, et l'annulation si le laboratoire refuse |
| [04-service-en-panne.md](04-service-en-panne.md) | Un service est arrêté : circuit breaker et messages gardés dans la queue |
| [05-agent-laboratoire.md](05-agent-laboratoire.md) | L'agent IA : une prothèse est en retard, il propose un nouveau rendez-vous |
| [06-agent-secretaire.md](06-agent-secretaire.md) | L'agent IA : un patient écrit, il comprend la demande et une proposition arrive |
| [07-agent-clinique.md](07-agent-clinique.md) | L'agent IA : le dentiste écrit une note, un plan est proposé |

Les diagrammes sont en Mermaid : GitHub les affiche directement.

`Diagramme_Architecture_Globale.png` est le diagramme de la **validation 1**. Il est gardé pour comparer ;
les différences sont expliquées dans le [README](../../README.md), partie « Écarts par rapport à la conception de la validation 1 ».
