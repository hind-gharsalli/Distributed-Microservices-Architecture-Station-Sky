# Station Ski — recette de soutenance

[Matrice d’évaluation](MATRICE-EVALUATION.md) · [Backlog SKIM](phase-0/backlog-skim.md) · [Audit de publication](PUBLICATION.md)

## Architecture et API

Le monolithe Java 8 conserve ses 30 routes historiques. Le réacteur SKIM reste sous Java 21, Spring Boot 4.1.3 et Spring Cloud 2025.1.5. Config Server distribue les paramètres locaux et Eureka fournit à la Gateway les instances de Pistes, Skieurs–Abonnements, École et Inscriptions. Chaque domaine possède une base MySQL distincte. Les API v1 sont regroupées dans Swagger UI.

- **Pistes** possède `Piste` et décide de la disponibilité du catalogue et de l’archivage.
- **Skieurs–Abonnements** possède `Skier`, `Subscription` et les liens skieur–piste. Il calcule les échéances et valide les affectations auprès de Pistes.
- **École** possède `Course`, `Instructor` et l’affectation cours–moniteur, qui relève de la même transaction locale.
- **Inscriptions** possède `Registration`, les brouillons, la capacité par session, les clés de rejeu et la projection de lecture. Il consulte l’éligibilité chez Skieurs et la politique du cours chez École.

Une requête React traverse la Gateway. La Gateway consulte Eureka pour choisir l’instance. Le service applique les règles métier, écrit dans sa base et renvoie le code HTTP au client. Config Server fournit la configuration au démarrage. Les classes `Piste`, `Skier`, `Subscription`, `Course` et `Instructor`, leurs énumérations et les services de domaine correspondants reprennent le modèle Java d’origine dans des modules distincts. Les règles de `RegistrationServicesImpl` sont reprises dans `RegistrationRules`, `RegistrationService` et `RegistrationStore`.

| Domaine | Routes de démonstration sous `/api/v1` |
| --- | --- |
| Pistes | `GET/POST /pistes`, `GET/DELETE /pistes/{id}` |
| Skieurs et abonnements | `GET/POST /skiers`, `GET/DELETE /skiers/{id}`, `PUT /skiers/{id}/subscription`, `PUT /skiers/{id}/pistes/{pisteId}`, `GET/POST /subscriptions`, `GET/PUT /subscriptions/{id}` |
| École | `GET/POST /courses`, `GET/PUT /courses/{id}`, `PUT /courses/{id}/instructor`, `GET/POST /instructors`, `GET/PUT /instructors/{id}` |
| Inscriptions | `GET/POST /registrations`, `GET /registrations/{id}`, `POST /registration-drafts`, `PUT /registration-drafts/{id}/confirmation`, `GET /instructors/{id}/registration-weeks?support=SKI` |

Inscriptions demande via OpenFeign l’âge admissible du skieur et la catégorie du cours à École, par les identifiants logiques Eureka. Pour les cours collectifs, la limite est de six et le seuil est de seize ans. Les cours individuels conservent l’absence de plafond et le contrôle de doublon. L’année et le numéro de semaine forment une vraie semaine ISO. La colonne d’année accepte une valeur nulle pour une reprise historique ultérieure. Les données et volumes historiques n’ont fait l’objet d’aucun import ni de changement de schéma.

Une transaction MySQL verrouille la clé de commande puis la ligne du cours et de la semaine. Elle attribue la dernière place à un seul des demandeurs concurrents. Le rejeu d’une commande réussie retrouve le même identifiant. Une nouvelle clé pour une inscription existante donne `409 REGISTRATION_DUPLICATE`, et une clé associée à un corps différent donne `409 IDEMPOTENCY_KEY_REUSED`. La clé est isolée par type d’opération dans l’atelier local. L’isolation par utilisateur authentifié fera partie de la sécurisation de production.

## CQRS, incidents et observation

La réservation, la réponse rejouable et l’entrée d’outbox sont écrites dans la même transaction. Le relais transmet `RecordRegistration` à un agrégat Axon identifié par l’inscription. L’agrégat émet une seule fois `RegistrationConfirmed`, y compris si l’outbox doit rejouer la transmission. L’EventHandler alimente `registration_view` de façon idempotente. Les lectures HTTP emploient le QueryGateway et les QueryHandlers. Une réponse `201` confirme l’écriture. La vue peut prendre un court délai pour la refléter. L’événement est conservé par Axon Server dans ses volumes Docker.

Skieurs utilise Resilience4j sur la lecture Feign de Pistes. Une panne du référentiel déclenche jusqu’à trois tentatives espacées de 500 ms, suivies de `503 PISTE_UNAVAILABLE` si le référentiel reste indisponible ou le circuit est ouvert. Une piste inconnue et une piste archivée gardent respectivement `404` et `409`. Le catalogue public `GET /api/v1/pistes` est limité à cinq requêtes par seconde par Gateway. Le scénario de répartition ajoute une deuxième instance de Pistes et vérifie les deux identifiants dans les réponses.

Le navigateur communique avec Node dans le conteneur `frontend`, publié sur la boucle locale. L’image construit React et embarque le manifeste au chemin relatif attendu. Sur Windows, un worker PowerShell récupère un identifiant de scénario via une requête sortante authentifiée et exécute le script correspondant dans sa propre liste blanche. Le conteneur ne reçoit ni socket Docker ni accès aux fichiers du worker. Le jeton transite par un secret Compose et le fichier local est ignoré par Git. Le verdict `PASS` exige un code de sortie nul, un rapport JSON du scénario attendu et des assertions réussies. L’arrêt attend le rapport du scénario actif pour laisser ses blocs de restauration s’exécuter.

Le profil de fautes ne devient actif qu’avec `-DemoFaults`. Les modes de réponse invalide et de latence de six secondes expirent automatiquement. Les scripts restaurent les réseaux et services utilisés pour les pannes. La démonstration enregistre les codes HTTP et des assertions SQL, avec des liens vers Grafana et les traces Zipkin. La Gateway limite les hôtes et origines au périmètre local. Ses routes publiques excluent les endpoints interservices.

## Procédure de soutenance

```powershell
.\microservices\scripts\Start-SkimDemo.ps1 -LocalBuild
```

Le démarrage utilise Docker Desktop et Windows PowerShell. `-LocalBuild` utilise Maven et Java 21. L’image frontend fournit Node.js. Après la démonstration, exécuter `.\microservices\scripts\Stop-SkimDemo.ps1` pour arrêter SKIM et conserver les volumes.

```powershell
.\microservices\scripts\Test-SkimDemo.ps1
.\microservices\scripts\Test-SkimFinal.ps1 -LocalBuild
```

Depuis React sur `http://127.0.0.1:13000`, ouvrir **Demo Lab**, lancer **Inscriptions** et montrer la dernière place, le doublon, le rejeu et la projection. Enchaîner avec **Résilience**, puis **Répartition** et **Trace distribuée**. Montrer dans Zipkin le même identifiant entre Gateway, Skieurs et Pistes. Le test `Test-Skim.ps1` montre aussi une création de piste réussie et une longueur négative rejetée. Les adresses Swagger, Eureka, Axon, métriques et qualité figurent dans le [README](../README.md).

### Préparation de l’oral

| Question | Élément à montrer |
| --- | --- |
| D’où viennent les paramètres et les instances ? | Les profils de Config Server et les enregistrements Eureka. Le client utilise `lb://piste-service` et la Gateway sélectionne une instance. |
| Pourquoi Retry et Circuit Breaker coexistent-ils ? | Retry absorbe un échec transitoire. Le disjoncteur s’ouvre quand les échecs persistent. Le fallback renvoie `503` et préserve l’affectation. La Gateway applique indépendamment le quota du catalogue. |
| Comment éviter une surréservation ? | La transaction MySQL verrouille la session cours et semaine. Une contrainte unique protège le doublon métier. La clé de commande stocke la réponse à rejouer. |
| Où voit-on la séparation CQRS ? | La réservation est confirmée dans le modèle d’écriture. L’outbox transmet une commande Axon. L’événement déclenche la projection, consultée par une requête distincte via `QueryGateway`. |
| Quelle est la différence entre métriques et traces ? | Prometheus collecte des mesures agrégées, tandis que Zipkin suit les étapes d’une requête individuelle. |

Pour tester la qualité Java séparément, utiliser `Test-SkimQuality.ps1` avec `JAVA_HOME` sur le JDK 21. `-Analyze` active le profil SonarQube et utilise le jeton local `SONAR_TOKEN` fourni à la session. Le workflow GitHub est versionné sous `.github/workflows/skim.yml`. Son étape Sonar utilise l’hôte et le jeton configurés dans GitHub.

## Diagnostic et validation

- La requête SQL des scénarios Sprint 2 passe par l’entrée standard de MySQL sous Windows PowerShell 5.1. L’utilisateur, le schéma et le mot de passe sont récupérés à l’intérieur du conteneur.
- Le mode `-LocalBuild` monte des copies de JAR dans `microservices/target/runtime`. Les conteneurs Java sont arrêtés avant de remplacer ces copies. Une vérification Maven peut ainsi réécrire les produits de build sans interrompre les lectures des JVM actives. Axon Server utilise un nom de nœud stable et les chemins de stockage de son image.
- Les réglages Compose locaux du Demo Lab et de l’échantillonnage sont gardés dans le `.env` ignoré. Les nouvelles exécutions PowerShell retrouvent ainsi les mêmes réglages.
- Le démarrage à froid a dépassé le seuil initial de santé lorsque le profil qualité et le réacteur Java tournaient ensemble. Le délai de démarrage est augmenté, le profil qualité reste séparé et le build local remplace uniquement les conteneurs Java.
- Lors du premier enchaînement, une requête après l’arrêt de Pistes B a reçu `500`. Le scénario laisse l’instance se désinscrire d’Eureka puis exige six lectures successives sur Pistes A avant de continuer. La recette complète a ensuite réussi.

| Vérification exécutée | Résultat observé |
| --- | --- |
| Monolithe Java 8/H2 | 85 tests réussis, dont la présence des 30 routes. La même suite a réussi sur l’export nettoyé. |
| Réacteur Java 21 | 8 tests Inscriptions, 3 tests Gateway et 2 tests du client Pistes réussis. Les tests ciblés ajoutés après `verify` couvrent le quota, le retry, le circuit et le fallback. |
| Pistes sur MySQL | 3 tests d’intégration réussis. |
| Gateway et contrat OpenAPI | `POST 201`, `GET 200` et `POST 400` pour une longueur négative. Swagger UI et OpenAPI vérifiés. |
| Scénarios Sprint 2 sous Windows PowerShell 5.1 | 47 assertions Skieurs–Pistes et 27 École réussies. |
| Inscriptions, concurrence et CQRS | 43 assertions réussies, dont une seule attribution de la sixième place, un rejeu concurrent, deux années ISO distinctes et six projections pour la session testée. |
| Résilience | 20 assertions réussies. Réponse invalide, latence de six secondes, circuit ouvert, réseau et MySQL indisponibles, quota `429` et conservation de l’affectation en base. |
| Répartition | 3 assertions réussies. Deux identifiants d’instance observés sur la Gateway et retour stable à Pistes A après l’arrêt de Pistes B. |
| Observabilité | 8 assertions réussies. Une trace commune Gateway, Skieurs et Pistes dans Zipkin, cinq cibles Prometheus en ligne et dashboard Grafana chargé. |
| Collection Postman | 4 requêtes et 7 assertions réussies via Newman dans Docker. |
| React et Demo Runner | Build dans `node:22-alpine` et deux tests du protocole réussis. Le bouton École a rendu `PASS` dans le navigateur avec 27 assertions et 15 requêtes. |
| JaCoCo | Rapport Inscriptions généré, 67 lignes couvertes sur 193 (34,72 %) et 26 branches sur 64 (40,63 %). Les scripts de bout en bout ne sont pas comptés dans ce rapport unitaire. |
| SonarQube local | Deux analyses exécutées sur Community Build 26.12.0.136340. Les tests ciblés ont fait progresser la couverture du code nouveau de 16,9 % à 27,5 %. Le Quality Gate reste en échec pour le seuil de 80 %. La duplication est à 0 % et SonarQube ne signale aucune nouvelle violation. |
| Conservation des données | Identifiants des conteneurs MySQL et Axon vérifiés avant et après le rechargement des applications. La pile finale reste disponible pour la soutenance. |
| GitHub Actions | Workflow versionné. Exécution hébergée en attente de publication. |

La recette finale du Demo Lab a validé **148 assertions** sous Windows PowerShell 5.1 sur six scénarios. Skieurs–Pistes a été rejoué après l’allongement de l’attente au redémarrage. Les cinq autres scénarios sont passés après le rechargement des JVM sur des copies stables des JAR. React, Swagger, Eureka, Grafana, Zipkin et Axon ont chacun renvoyé `200`. Le réacteur Java 21 `verify` s’est terminé avec `BUILD SUCCESS`.

La publication dépend de la validation des droits de diffusion. Les branches de travail locales conservent leur ascendance privée. [Audit de publication](PUBLICATION.md)
