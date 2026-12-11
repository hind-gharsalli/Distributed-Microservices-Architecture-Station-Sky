# Station Ski — Sprint 2

[Bilan du Sprint 1](SPRINT-1.md) · [Backlog SKIM](phase-0/backlog-skim.md) · [Matrice d’évaluation](MATRICE-EVALUATION.md)

## Fonctionnalités extraites

**Skieurs–Abonnements** reprend la création d’un skieur et de son abonnement, la lecture, la liste filtrée par type et la suppression. Il reprend la création, la lecture, la modification et le filtrage des abonnements par type et dates. La création calcule les durées de un mois, six mois et un an. La modification conserve l’échéance fournie, comme dans le monolithe. Le lien skieur–abonnement reste unique. La réaffectation laisse l’ancien abonnement disponible et la suppression d’un skieur supprime l’abonnement qui lui est alors associé. Les pistes affectées sont représentées par leurs seuls identifiants.

**École** reprend la création, la lecture, la liste et la modification des cours et des moniteurs. Un cours garde au plus un moniteur dans `course.instructor_id`. `POST /instructors` peut créer et affecter le moniteur dans une transaction unique. La mise à jour avec `courseIds` remplace les cours associés, et l’omission de ce champ les conserve. `PUT /courses/{id}/instructor` affecte ou réaffecte un cours existant.

| Domaine | Adapté depuis le backend original |
| --- | --- |
| Skieurs et abonnements | `Skier`, `Subscription`, `TypeSubscription`, `SkierDTO`, `SubscriptionDTO`, `ISkierRepository`, `ISubscriptionRepository`, `SkierServicesImpl`, `SubscriptionServicesImpl`, `SkierRestController`, `SubscriptionRestController` |
| École | `Course`, `Instructor`, `TypeCourse`, `Support`, `CourseDTO`, `InstructorDTO`, `ICourseRepository`, `IInstructorRepository`, `CourseServicesImpl`, `InstructorServicesImpl`, `CourseRestController`, `InstructorRestController` |

Les modèles utilisent Jakarta Persistence et les réponses REST sont des DTO. Les prix exposés dans les deux nouveaux domaines sont stockés avec deux décimales. Les graphes d’inscription et les traitements d’abonnement programmés restent dans le périmètre des tickets ultérieurs. La commande historique qui crée un skieur et son inscription à un cours reste disponible dans le monolithe, avec les autres routes `/stationSki`.

## Bases et migrations

| Base | Migration Flyway | Relations et isolation |
| --- | --- | --- |
| `skim_skiers` | `V1__create_skiers_and_subscriptions.sql` | `subscription`, `skier`, `skier_piste`. Clé locale sur l’abonnement et clé primaire `(skier_id, piste_id)`. Aucune clé étrangère vers le catalogue Pistes. |
| `skim_school` | `V1__create_courses_and_instructors.sql` | `course` et `instructor`. Clé étrangère locale `course.instructor_id`. |

Chaque base possède son conteneur, son compte, son réseau de données et son volume. Pistes conserve `skim_pistes`. La Gateway seule publie un port sur la boucle locale. Hibernate vérifie les nouveaux schémas après Flyway. Aucune reprise de données du monolithe ni migration sur sa base n’a été lancée.

## API exposées par la Gateway

Les chemins métier suivants sont préfixés par `/api/v1`. Les listes sont paginées avec `page` et `size`.

| Ressource | Méthodes et chemins |
| --- | --- |
| Pistes | `GET/POST /pistes`, `GET/DELETE /pistes/{id}` |
| Skieurs | `GET/POST /skiers`, `GET/DELETE /skiers/{id}`, `PUT /skiers/{id}/subscription`, `PUT /skiers/{id}/pistes/{pisteId}`. Filtre `subscriptionType` sur la collection. |
| Abonnements | `GET/POST /subscriptions`, `GET/PUT /subscriptions/{id}`. Filtres `type`, `startFrom`, `startTo`. |
| Cours | `GET/POST /courses`, `GET/PUT /courses/{id}`, `PUT /courses/{id}/instructor`. Filtres `support`, `type`, `instructorId`. |
| Moniteurs | `GET/POST /instructors`, `GET/PUT /instructors/{id}`. Champ `courseIds` accepté à la création et à la modification. |

Swagger UI est accessible sur `/swagger-ui.html`. La Gateway sert les contrats `/openapi/pistes`, `/openapi/skiers` et `/openapi/school`. La route d’éligibilité à une date donnée est disponible sur le réseau applicatif de Skieurs et ne figure pas parmi les routes de la Gateway. Elle renvoie la catégorie d’âge selon le calcul du monolithe, sans date de naissance dans la réponse.

## OpenFeign, Eureka et affectation d’une piste

1. Le client envoie un `PUT` à la Gateway. La route `lb://skier-service` utilise le registre Eureka pour atteindre une instance de Skieurs.
2. Pour valider la piste, Skieurs appelle son interface `PisteClient`. OpenFeign construit un `GET /api/v1/pistes/{id}` à partir des annotations. `@FeignClient(name = "piste-service")` fournit l’identifiant logique à Spring Cloud LoadBalancer, qui sélectionne une instance issue du registre Eureka. Aucune adresse de Pistes n’est codée dans le client Feign.
3. Pistes lit son propre MySQL. Une réponse valide et active permet à Skieurs de verrouiller le skieur puis d’ajouter l’identifiant dans sa base. La clé primaire du lien empêche les doublons. Le succès répond `204`.
4. Une piste inconnue donne `404 PISTE_NOT_FOUND`, une piste archivée `409 PISTE_ARCHIVED`, et un appel indisponible ou une réponse de catalogue incohérente `503 PISTE_UNAVAILABLE`. Ces étapes précèdent l’écriture. Le délai de connexion est borné à 1,5 seconde et celui de lecture à 2 secondes. La lecture du skieur et de ses liens ne dépend pas d’un appel à Pistes.

## Construction et démonstration

Docker Desktop en mode conteneurs Linux, Docker Compose et PowerShell sont requis. Le build par défaut se fait dans Docker. Pour `-LocalBuild`, configurer `JAVA_HOME` sur un JDK 21 et disposer de Maven. Cette variante monte les JAR du workspace dans les conteneurs et évite de dupliquer les artefacts dans une nouvelle image. En local, les ports de chaque base restent privés. `Start-Skim.ps1` complète le fichier `.env` ignoré avec les identifiants manquants, en conservant ceux du Sprint 1.

```powershell
.\microservices\scripts\Start-Skim.ps1
# Variante pour un build Maven sur Windows
# .\microservices\scripts\Start-Skim.ps1 -LocalBuild

.\microservices\scripts\Test-SkimSprint2.ps1
.\microservices\scripts\Invoke-SkimScenario.ps1 -Scenario skiers.piste-assignment
.\microservices\scripts\Invoke-SkimScenario.ps1 -Scenario school.course-instructor
.\microservices\scripts\Stop-Skim.ps1
```

Sur le poste de validation, le build local a réutilisé le runtime Linux Java 21 déjà présent via `$env:SKIM_RUNTIME_IMAGE = 'skim-sprint1-runtime:local'`. Cette variable est facultative. Sans elle, le mode `-LocalBuild` utilise `eclipse-temurin:21-jre-alpine`.

Les scénarios envoient tous leurs appels HTTP à la Gateway. Le scénario Skieurs arrête et redémarre uniquement le conteneur Pistes de SKIM. Il tente de le rétablir en cas d’échec. Les lectures SQL de contrôle vérifient les écritures et les absences d’écriture dans les bases propriétaires. Des données de démonstration synthétiques peuvent rester dans les volumes. `Stop-Skim.ps1` arrête l’environnement et conserve ces volumes.

## Préparation du Demo Lab et de l’équilibrage

`microservices/scenarios/manifest.json` décrit les identifiants stables, préconditions et résultats attendus. `Invoke-SkimScenario.ps1` produit un objet JSON versionné avec `scenario`, `status`, `assertions`, `resources` et `error`. Il renvoie le code de sortie `1` si une assertion échoue. Une future interface pourra appeler un exécuteur de scénarios à partir de cette structure. Les opérations Docker restent réservées à un environnement de démo isolé.

Le test d’équilibrage à deux instances est préparé pour le prochain sprint. Utiliser deux instances de Pistes avec des adresses et identifiants Eureka distincts, le même nom logique `piste-service` et la même base propriétaire. Une fois les deux instances `UP`, envoyer des lectures répétées via la Gateway et vérifier dans les journaux des deux instances que les requêtes sont réparties. Arrêter une instance et vérifier la continuité après actualisation du registre. Le Compose courant fixe le nom et l’adresse de l’instance de Pistes, et le poste a déjà rencontré une limite de ressources au lancement. Le test à deux instances reste à exécuter dans une configuration dédiée.

## Mise à niveau et suite

Spring Boot reste en `4.1.3`. Spring Cloud est passé de `2025.1.2` à `2025.1.5`. La version a d’abord été appliquée par surcharge Maven au réacteur du Sprint 1, sans ses nouveaux modules. Spring Cloud Config Server est passé à la version `5.0.7` qui intègre le correctif annoncé par Spring. [Annonce de Spring Cloud 2025.1.5](https://spring.io/blog/2026/11/20/spring-cloud-2025-1-5-has-been-released/)

### Vérifications exécutées le 10 décembre 2026

| Vérification | Résultat |
| --- | --- |
| Référence Java 8/H2 | 85 tests réussis, dont la vérification des 30 routes historiques. |
| Réacteur Sprint 1 avec le BOM demandé | Compilation réussie avec la surcharge Maven isolée. |
| Réacteur Sprint 2 | Six applications Java 21 construites. Les JAR contiennent Config Server 5.0.7, Spring Boot 4.1.3 et OpenFeign 5.0.4. |
| Régression Pistes avec le BOM 2025.1.5 | **3 tests réussis** sous Java 21/MySQL 8.4.13. Le rapport Failsafe confirme Config Client 5.0.7, Spring Cloud Context 5.0.5 et Spring Boot 4.1.3 sur le chemin de classes. |
| Catalogue via la Gateway | Création `201`, lecture `200` et entrée invalide `400`. Swagger UI et OpenAPI vérifiés. |
| Skieurs–Pistes via la Gateway | **PASS, 47 assertions réussies**. Affectation `204` et lien unique en MySQL. Piste inconnue `404`, piste archivée `409`, panne `503` sans lien ajouté, puis `204` après redémarrage. Suppression en cascade de l’abonnement lié et des liens de pistes vérifiée. |
| École via la Gateway | **PASS, 27 assertions réussies**. Création simple et combinée, lecture, modification, filtrage et réaffectation vérifiés. Lien contrôlé en MySQL. Création combinée invalide annulée. |
| Arrêt Compose | Les conteneurs du projet sont arrêtés. Les volumes nommés de Pistes, Skieurs et École sont conservés. |

Le premier démarrage groupé des services métier s’est interrompu avec un code `137`. La reprise a utilisé le mode local, des JVM bornées à 256 Mio de tas et deux processeurs actifs, des paramètres MySQL de démonstration plus légers et un lancement à parallélisme réduit. Une apostrophe typographique dans une chaîne PowerShell a été corrigée avant l’exécution des scénarios. Le premier essai MySQL avec `MAVEN_OPTS` a conservé l’ancien BOM. La suite a été rejouée avec la version déclarée dans le POM, puis les versions ont été contrôlées dans le rapport Failsafe. L’environnement validé contient neuf conteneurs, dont les trois bases.

La suite couvre Inscriptions, la façade historique sur les nouveaux services, l’import et la bascule de données, l’authentification, le Demo Lab React, CQRS/Axon et les scénarios de résilience. Aucun barème détaillé n’a été fourni. La matrice associe les critères identifiables aux preuves de ce sprint.
