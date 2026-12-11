# Matrice d’évaluation — Station Ski

L’énoncé DS Architecture des composants compte trois pages. La grille officielle présente cinq rubriques totalisant 20 points. Les statuts ci-dessous décrivent les preuves de réalisation. La note et la maîtrise à l’oral relèvent du jury.

| Rubrique de la grille | Points | Statut | Support |
| --- | --- | --- | --- |
| Travail effectué | 9 | Voir les preuves techniques ci-dessous | Code, configuration, tests et pile Compose. |
| Scénario | 1 | PASS | Démonstration Inscriptions, résilience, répartition et trace. Le scénario École a été déclenché depuis l’interface React. |
| Excellence | 3 | Voir les preuves ci-dessous | React, Demo Lab, SonarQube et automatisation. |
| Maîtrise du code et des concepts | 5 | PARTIEL | Questions et supports préparés. Validation par l’étudiante et le jury pendant la soutenance. |
| Git/Jira | 2 | PARTIEL | Commits et branches locaux, historique public isolé, cinq épopées et quinze tickets préparés. Publication conditionnée aux droits et création Jira soumise à validation. |

## Travail effectué

| Exigence de l’énoncé | Statut | Code et preuve |
| --- | --- | --- |
| Config Server | PASS | `config-server` sert la configuration `skim-config`. Les propriétés de résilience sont livrées aux clients par le serveur. |
| Eureka | PASS | `discovery-server`, enregistrement de quatre services métier et découverte de deux instances Pistes pendant le test de répartition. |
| Services autonomes et REST | PASS | Modules Pistes, Skieurs–Abonnements, École, Inscriptions. Les clients OpenFeign `PisteClient`, `SchoolDirectory` et `SkierDirectory` utilisent les noms de service. |
| Gateway et sécurité de démonstration | PASS | Routes `lb://` et Swagger dans `api-gateway.yml`, `GatewayBoundary` pour les hôtes et origines, endpoints internes hors du routage public. La recette vérifie `403` et `404`. |
| MySQL par service | PASS | Quatre conteneurs, comptes, réseaux de données et volumes. Flyway et essais MySQL, dont les verrous et la projection d’Inscriptions. |
| Swagger et Postman | PASS | Quatre documents OpenAPI agrégés et collection versionnée. La recette vérifie `201`, `200`, `400` et le contrat Swagger. |
| Retry et Circuit Breaker | PASS | `PisteCatalogue` applique au plus trois tentatives à 500 ms et ouvre le circuit après des échecs persistants. `skier-service.yml` porte les réglages, au rôle du `product-service.yml` de l’énoncé. |
| Rate Limiter et Fallback | PASS | `CatalogueRateLimit` et `api-gateway.yml` fixent 5 requêtes par seconde pour le catalogue. Codes `429` et `503` démontrables avec `Test-SkimResilience.ps1`. |
| Service indisponible | PASS | Arrêt et reprise du vrai conteneur Pistes pendant `skiers.piste-assignment`. Réponse `503` et invariant MySQL vérifiés. |
| Latence supérieure à 5 s | PASS | `PisteLab` injecte six secondes sur le service réel. Resilience4j impose les délais et le scénario vérifie la réponse de repli. |
| Réponse incorrecte | PASS | Réponse invalide injectée sur Pistes. Le client rejette le contrat et les métriques confirment deux nouvelles tentatives. |
| Erreur réseau | PASS | Déconnexion puis reconnexion de Pistes au réseau applicatif SKIM. Affectation vérifiée après reprise. |
| Dépendance externe inaccessible | PASS | Arrêt puis redémarrage du conteneur MySQL de Pistes. Le test vérifie la réponse de repli et l’affectation préexistante. |
| Spring Cloud LoadBalancer | PASS | `Test-SkimScale.ps1` vérifie `piste-a` et `piste-b`, puis le retour stable à `piste-a`. |
| Micrometer, Prometheus et Grafana | PASS | Cinq cibles en ligne et dashboard versionné `station-ski`, vérifiés par `Test-SkimObservability.ps1`. |
| Zipkin | PASS | Même identifiant de trace sur Gateway, Skieurs et Pistes pour une requête d’affectation réelle. |
| CQRS et Axon Server Docker | PASS | REST écrit via `RegistrationService` et `RegistrationStore`. L’outbox relaie `RecordRegistration` à `RegistrationAggregate`, qui émet `RegistrationConfirmed`. Axon Server stocke l’événement. |
| Projecteur, QueryHandlers et validation | PASS | `RegistrationProjection` écoute l’événement et alimente `registration_view` dans MySQL. Les lectures REST utilisent `QueryGateway`. La recette démontre coexistence des années ISO, concurrence, rejeu et projection. |

## Excellence et limites de mise en service

| Élément | Statut | Preuve ou limite |
| --- | --- | --- |
| Frontend React | PASS | Build Docker Node 22, navigation, quatre écrans métier et proxy de la Gateway. Aucun runtime Node local requis. |
| Demo Lab | PASS | Scénarios attachés aux boutons, worker PowerShell à liste blanche, rapport HTTP et SQL, liens vers les métriques et la trace. |
| Tests et JaCoCo | PASS | Tests JUnit, Mockito, Axon, MySQL, frontend, Newman et scénarios. Mesures réelles dans le guide de soutenance. |
| SonarQube | PARTIEL | Analyse locale exécutée. Le Quality Gate a signalé une couverture insuffisante du code nouveau. Seuil et résultats dans le guide. |
| CI/CD | PARTIEL | Workflow GitHub de build, tests et archivage des livrables sur `main`. Exécution hébergée liée à la publication autorisée. |
| Reprise historique et authentification de production | PARTIEL | 30 routes historiques dans le monolithe. Reprise et bascule des données à valider séparément. La sécurité actuelle cible la démonstration locale. |

[Recette et préparation de l’oral](FINALISATION.md) · [Audit de publication](PUBLICATION.md)
