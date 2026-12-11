# Architecture et plan des API

[Retour au compte rendu de Phase 0](README.md)

## Responsabilité des services

| Composant | Données et décisions détenues | Appels sortants |
| --- | --- | --- |
| Passerelle API | Routage `/api/v1`, protection des routes, propagation de l’identifiant de requête et compatibilité temporaire `/stationSki`. Aucune persistance métier. | Quatre services et façade de compatibilité pendant la transition. |
| Skieurs et abonnements | `Skier`, `Subscription`, lien skieur-abonnement, liens skieur-piste et échéances d’abonnement. | Pistes pour valider une nouvelle affectation. |
| Pistes | `Piste`, couleur, longueur, pente et état actif/archivé. | Aucun pour les lectures. |
| École | `Course`, `Instructor`, affectation moniteur-cours, support et type de cours. | Aucun pour les lectures. |
| Inscriptions | `Registration`, état de brouillon ou de confirmation, semaine, capacité, contrôle de doublon, idempotence et planning obtenu à partir des inscriptions. | Skieurs pour l’éligibilité et École pour les caractéristiques du cours ou les cours d’un moniteur. |

Chaque service métier a sa base logique MySQL et son compte limité à cette base. Un serveur MySQL local peut héberger les quatre bases pour la démo. Les relations entre services passent par des identifiants stables et des contrats HTTP. La formulation des requêtes SQL et des transactions reste interne à chaque service. Le lien historique Skieur–Abonnement et la paire Cours–Moniteur restent chacun dans leur propre domaine transactionnel.

```mermaid
flowchart LR
    UI[Swagger UI / client] --> GW[Passerelle API]
    GW --> SK[Skieurs et abonnements]
    GW --> PI[Pistes]
    GW --> EC[École]
    GW --> IN[Inscriptions]
    SK -->|piste active| PI
    IN -->|éligibilité du skieur| SK
    IN -->|cours et planning| EC
    SK --> D1[(Base Skieurs)]
    PI --> D2[(Base Pistes)]
    EC --> D3[(Base École)]
    IN --> D4[(Base Inscriptions)]
```

## Choix technologiques

| Sujet | Proposition et raison |
| --- | --- |
| Services | Java 21 LTS, Spring Boot 4.1.x, Spring MVC, Spring Data JPA, Bean Validation. Continuité Java et Spring avec une trajectoire `javax` → `jakarta`. |
| Structure et passerelle | Un seul dépôt Maven multi-module, quatre applications métier et une passerelle déployables séparément. Spring Cloud Gateway avec BOM `2025.1.x` à partir de `2025.1.2`, compatible Boot 4.1. |
| Données | MySQL pour réduire le risque de conversion. Flyway applique des migrations versionnées. Testcontainers MySQL pour les cas de schéma, verrouillage et concurrence, JUnit pour les règles métier. |
| API et identité | Contrats OpenAPI 3, springdoc 3.2.x et Swagger UI pour les opérations de démonstration. Spring Security avec jetons OAuth2/OIDC, droits lecture catalogue et gestion station, identité de service pour les routes internes. Le fournisseur d’identité reste à choisir. |
| Exécution | Docker Compose pour la démonstration et résolution par nom de service. Synchronisation HTTP pour le périmètre initial. Secrets injectés à l’exécution. |
| Exploitation | Actuator, Micrometer/Prometheus, logs structurés avec identifiant de requête, contrôles de santé et temps d’attente bornés sur les appels. Accès aux métriques sur réseau d’administration. |

Les versions correctives seront épinglées lors du démarrage après un test de compatibilité du BOM et des plugins. Kubernetes, découverte dynamique et messagerie restent des extensions si une contrainte de déploiement ou de découplage les justifie.

[Spring Boot 4.1 — prérequis](https://docs.spring.io/spring-boot/4.1/system-requirements.html) · [Compatibilité Spring Cloud](https://spring.io/projects/spring-cloud/) · [Compatibilité springdoc](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot)

## Conventions v1

- Toutes les routes du tableau v1 sont sous `/api/v1`. Les collections sont paginées avec ordre stable. Les opérations de création renvoient `201` et `Location` lorsqu’une ressource a été créée. Lecture ou mise à jour réussie `200`, affectation sans corps `204` si précisé par le contrat. Les DTO utilisent `id`, `skierId`, `courseId`, `subscriptionId` ou `instructorId` selon le contexte, sans graphe JPA.
- Les erreurs suivent `application/problem+json` avec `code` métier et identifiant de requête. `400` pour une entrée invalide, `401` si l’identification est requise, `403` si l’accès est refusé, `404` pour une référence introuvable, `409` pour un doublon, un cours complet ou une clé de rejeu réutilisée avec des données différentes, `422` pour une règle métier comme l’âge, `503` lorsqu’une dépendance requise est indisponible.
- Les dates utilisent `YYYY-MM-DD`. Une nouvelle inscription v1 reçoit `skierId`, `courseId` et `week` au format ISO `YYYY-Www`. L’année et le numéro de semaine sont obligatoires et cohérents avec le calendrier ISO. La clé d’unicité est `(skierId, courseId, isoYear, isoWeek)`. Une inscription historique sans année garde `isoYear = null` et son numéro original. L’âge est évalué à la date de la commande, comme dans le monolithe, avec une horloge injectable et le fuseau de la station configuré. Les prix utilisent un décimal. La devise historique et la règle d’arrondi sont à confirmer.
- `POST /registrations` et la confirmation d’un brouillon prennent une `Idempotency-Key`, limitée à l’identité du demandeur et à l’opération, avec empreinte du corps. Un rejeu de la même demande renvoie la réponse enregistrée et le même ID. Une nouvelle clé sur un triplet métier déjà confirmé renvoie `409 REGISTRATION_DUPLICATE`. Conservation de la clé et durée de rétention à fixer dans le contrat.

## Routes et compatibilité

Les 30 routes observées sous `/stationSki` sont inventoriées ci-dessous. Dans le nouveau contrat, les ressources métier portent les relations et les filtres. La façade temporaire conserve les chemins, verbes et formes de réponse caractérisés par les tests. Les changements intentionnels sont publiés sous `/api/v1`.

| Domaine | Opérations v1 proposées | Routes héritées sous `/stationSki` |
| --- | --- | --- |
| Skieurs | `POST /skiers`, `GET /skiers`, `GET /skiers/{id}`, `DELETE /skiers/{id}`. Filtres `subscriptionType` et pagination. | `POST /skier/add`, `GET /skier/all`, `GET /skier/get/{id-skier}`, `DELETE /skier/delete/{id-skier}`, `GET /skier/getSkiersBySubscription` |
| Affectations skieur | `PUT /skiers/{id}/subscription` avec `subscriptionId`. `PUT /skiers/{id}/pistes/{pisteId}` affecte une piste active. Le parcours skieur puis inscription passe par les opérations dédiées. | `PUT /skier/assignToSub/{numSkier}/{numSub}`, `PUT /skier/assignToPiste/{numSkier}/{numPiste}`, `POST /skier/addAndAssign/{numCourse}` |
| Abonnements | `POST /subscriptions`, `GET /subscriptions/{id}`, `PUT /subscriptions/{id}`, `GET /subscriptions` avec `type`, `startFrom` et `startTo`. | `POST /subscription/add`, `GET /subscription/get/{id-subscription}`, `PUT /subscription/update`, `GET /subscription/all/{typeSub}`, `GET /subscription/all/{date1}/{date2}` |
| Pistes | `POST /pistes`, `GET /pistes`, `GET /pistes/{id}`, `DELETE /pistes/{id}` archive la piste et conserve les relations historiques. | `POST /piste/add`, `GET /piste/all`, `GET /piste/get/{id-piste}`, `DELETE /piste/delete/{id-piste}` |
| Cours | `POST /courses`, `GET /courses` avec `support`, `type` ou `instructorId`, `GET /courses/{id}`, `PUT /courses/{id}`. | `POST /course/add`, `GET /course/all`, `GET /course/get/{id-course}`, `PUT /course/update` |
| Moniteurs | `POST /instructors`, `GET /instructors`, `GET /instructors/{id}`, `PUT /instructors/{id}`, `PUT /courses/{courseId}/instructor` avec `instructorId`. Création et affectation combinées assurées dans École pour la route héritée. | `POST /instructor/add`, `GET /instructor/all`, `GET /instructor/get/{id-instructor}`, `PUT /instructor/update`, `PUT /instructor/addAndAssignToCourse/{numCourse}` |
| Inscriptions | `POST /registrations`, `GET /registrations/{id}`, `GET /registrations?skierId=…&courseId=…&week=…`. `POST /registration-drafts` puis `PUT /registration-drafts/{id}/confirmation` pour l’inscription en deux étapes. La confirmation garde l’identifiant et applique les mêmes validations. | `PUT /registration/addAndAssignToSkier/{numSkieur}`, `PUT /registration/assignToCourse/{numRegis}/{numSkieur}` (le dernier paramètre transporte bien l’ID du cours), `PUT /registration/addAndAssignToSkierAndCourse/{numSkieur}/{numCourse}` |
| Planning | `GET /instructors/{id}/registration-weeks?support=SKI` renvoie des semaines ISO distinctes et ordonnées. Inscriptions lit chez École la liste des cours du moniteur et fait une recherche groupée dans sa base. | `GET /registration/numWeeks/{numInstructor}/{support}` |

La route héritée de création simultanée skieur–inscriptions reste servie par le module de compatibilité sur le monolithe jusqu’à validation d’une orchestration idempotente. L’orchestration devra pouvoir reprendre après échec avec les mêmes identifiants et distinguer les effets compensables de ceux déjà utilisés. Les écritures héritées qui contournent certaines règles aujourd’hui demandent un arbitrage explicite avant leur bascule vers la confirmation v1.

### Contrats entre services

| Producteur | Lecture prévue | Réponse utile |
| --- | --- | --- |
| Skieurs | `GET /internal/v1/skiers/{id}/course-eligibility?on=YYYY-MM-DD` | État actif et catégorie `CHILD` ou `ADULT` à la date donnée, sans nom ni date de naissance. |
| École | `GET /internal/v1/courses/{id}/registration-policy` | État actif, type de cours, support et version de la politique. |
| École | `GET /internal/v1/instructors/{id}/courses?support=SKI` | IDs des cours concernés par le planning, filtrés côté École. |
| Pistes | `GET /api/v1/pistes/{id}` | Informations de catalogue et `archived`. La règle d’autorisation d’une affectation appartient à Skieurs. |

Le Sprint 1 a implémenté le contrat Pistes, et le Sprint 2 ajoute Skieurs–Abonnements et École. Skieurs expose le calcul d’éligibilité sur le réseau applicatif. Les autres contrats `/internal/v1` accompagneront l’extraction d’Inscriptions. En v1, un brouillon peut conserver une inscription incomplète. La confirmation exige le skieur, le cours et la semaine ISO et valide les règles de réservation dans une seule transaction. [Bilan du Sprint 2](../SPRINT-2.md)

## Confirmation et données distribuées

1. Chercher la clé d’idempotence localement avant d’appeler les autres services. Renvoyer la réponse déjà enregistrée si l’empreinte correspond, ou `409` si la clé a servi avec un autre corps. Pour une nouvelle clé, vérifier aussi le doublon métier avant de contrôler la capacité.
2. Charger en parallèle la réponse d’éligibilité du skieur et les caractéristiques du cours via leurs routes internes authentifiées. Un appel de validation indisponible donne `503` et aucune écriture. Une donnée personnelle comme la date de naissance reste dans Skieurs, qui renvoie l’éligibilité pour une date donnée.
3. Dans Inscriptions, une transaction InnoDB verrouille d’abord la clé de commande, puis la ligne unique `(courseId, isoYear, isoWeek)` de la session. Elle vérifie dans cette transaction le doublon et applique la limite de six places pour un collectif. La contrainte unique SQL sur skieur, cours, année et semaine couvre aussi les cours individuels. Une réponse de succès est enregistrée avec la réservation dans la même transaction. Deux commandes en concurrence pour une dernière place sont sérialisées par le verrou de session. Deux rejeux de la même commande sont sérialisés par la clé unique de commande. Ce mécanisme est prévu pour l’extraction d’Inscriptions.
4. Préférer un archivage qui préserve les références historiques pour les pistes, les skieurs et les cours. Avant mise en service, tester le cas où un archivage et une nouvelle réservation ou affectation se croisent. Valider si une réservation ayant déjà reçu l’autorisation peut se terminer ou si une coordination supplémentaire est requise.
5. Les appels ont des délais bornés et un identifiant de requête propagé. Les écritures clientes sont rejouables uniquement selon le contrat d’idempotence. Les endpoints internes et Actuator restent hors du routage public.
