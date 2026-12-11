# Station Ski — Sprint 1

## Responsabilités métier

| Service | Entités et règles détenues | Frontière retenue |
| --- | --- | --- |
| Skieurs et abonnements | `Skier`, `Subscription`, association entre eux et affectations skieur–piste | Le calcul d’échéance et les effets de création ou de suppression d’un abonnement lié peuvent rester dans une transaction locale. |
| Pistes | `Piste`, `Color`, dimensions et état d’archivage | Le catalogue évolue indépendamment. Skieurs reste propriétaire de l’affectation et référence une piste par ID. |
| École | `Course`, `Instructor`, affectation des cours aux moniteurs, type et support | Une affectation et les modifications des cours restent cohérentes dans la même base. |
| Inscriptions | `Registration`, brouillons, confirmations, capacité par session et clés d’idempotence | La capacité et l’unicité sont des invariants d’écriture. Le service consulte École et Skieurs pour leurs données et peut reconstituer le planning par moniteur. |

Le socle extrait **Pistes**. Les autres opérations continuent à être disponibles dans le monolithe. Le tableau d’architecture inventorie les 30 routes existantes et leur destination. [Architecture et API](phase-0/architecture-api.md)

## Composants réalisés

- **Réacteur Maven**. `microservices/pom.xml` rassemble quatre modules exécutables. Il fixe Java 21, Spring Boot 4.1.3, le BOM Spring Cloud 2025.1.2 et springdoc 3.2.1. Pour la démo, une image locale contient les quatre JAR et Compose lance un processus Java par conteneur. Le POM racine Java 8 sert toujours à construire et tester le monolithe.
- **Config Server**. Le profil `native` sert les YAML de `skim-config/` inclus dans le JAR. Les clients importent cette configuration au démarrage. Le mode local ne requiert aucun serveur Git, et les identifiants MySQL sont injectés par l’environnement de Pistes.
- **Eureka**. Pistes annonce son nom logique et son adresse réseau. La Gateway récupère le registre et résout `lb://piste-service` via Spring Cloud LoadBalancer. Cette résolution évite de fixer l’adresse de l’instance dans la route API.
- **Gateway**. Elle route `/api/v1/pistes` et `/api/v1/pistes/**` et présente Swagger UI. `/openapi/pistes` est traduit en `/v3/api-docs` chez Pistes. Seul le port de la Gateway est publié sur la boucle locale dans Compose.
- **Pistes et MySQL**. `Piste`, `Color`, `IPisteRepository`, `PisteServicesImpl` et `PisteRestController` reprennent les champs, l’énumération, les opérations CRUD partielles et l’organisation des classes correspondantes du monolithe. `PisteRequest` et `PisteResponse` remplacent le DTO d’entrée et la réponse JPA en adaptant le contrat à v1. L’association inverse `Set<Skier>` a été retirée de l’entité portée. La suppression v1 archive la piste, qui reste lisible par son ID historique. L’ancien comportement reste disponible sur le monolithe.

Flyway crée `piste` dans `skim_pistes`. Hibernate valide ce schéma. MySQL est desservi par un réseau réservé au service Pistes, avec un compte limité à sa base et un volume nommé `skim-s1-piste-mysql`. Les tests utilisent un autre conteneur, son propre compte et un schéma jetable.

```mermaid
sequenceDiagram
    participant C as Client
    participant G as Gateway
    participant E as Eureka
    participant P as Pistes
    participant M as MySQL Pistes
    G->>E: Rafraîchit le registre
    C->>G: POST /api/v1/pistes
    G->>P: Relaye vers une instance de piste-service
    P->>M: Valide la commande et insère la piste
    M-->>P: Identifiant généré
    P-->>G: 201 et Location
    G-->>C: Réponse au client
```

[Compatibilité Spring Boot et Spring Cloud](https://spring.io/projects/spring-cloud/) · [Import de configuration Spring Cloud](https://docs.spring.io/spring-cloud-config/reference/client.html)

## Démarrer, démontrer et arrêter

Pour la pile Compose, il faut PowerShell, le moteur Docker en mode conteneurs Linux et le plugin Docker Compose. Le premier lancement télécharge les images et les dépendances Maven. Java et Maven sur Windows sont requis uniquement pour les commandes de build et de test Maven locales. Le réacteur demande un JDK 21, et la référence du monolithe utilise Java 8.

Exécuter ces commandes depuis la racine du workspace après avoir démarré Docker.

```powershell
.\microservices\scripts\Start-Skim.ps1
.\microservices\scripts\Test-Skim.ps1
.\microservices\scripts\Stop-Skim.ps1
```

`Start-Skim.ps1` crée un `.env` ignoré avec des mots de passe aléatoires au premier démarrage. `-GatewayPort` permet de modifier le port local et doit être passé aussi à `Test-Skim.ps1`. `Stop-Skim.ps1` arrête le projet dédié et conserve son volume.

Dans Swagger UI, ouvrir l’opération `POST /api/v1/pistes`. Envoyer `{"namePiste":"Piste bleue","color":"BLUE","length":600,"slope":12}`. Attendre `201 Created`, puis ouvrir l’URL `Location` pour retrouver la piste. Avec une longueur de `-1`, attendre `400 Bad Request`. Le script automatise les deux cas et archive la piste de test. [Swagger UI local, une fois la pile démarrée](http://127.0.0.1:18080/swagger-ui.html)

## Commandes de test

```powershell
# Après avoir configuré JAVA_HOME sur le JDK 21
mvn -f .\microservices\pom.xml verify
.\microservices\scripts\Test-SkimMysql.ps1

# Après avoir configuré JAVA_HOME sur le JDK 8
mvn test
.\microservices\scripts\Test-SkimMysql.ps1 -Legacy -DatabasePort 13317
```

Les tests d’intégration Java 21 vérifient le moteur MySQL, le schéma Flyway, la persistance d’une création, l’archivage avec consultation par ID, l’absence d’écriture en cas d’entrée invalide, la pagination, le traitement d’un ID absent et OpenAPI. Le test de contrat ajouté au monolithe compare les verbes et chemins des 30 routes. Le script de bout en bout vérifie la pile démarrée via la Gateway.

L’option `-Legacy` désactive le remplacement automatique de la datasource par H2 dans `@DataJpaTest`. Elle utilise un conteneur éphémère et un schéma `skim_legacy_test` distincts de la base de Pistes.

### Résultats vérifiés le 10 décembre 2026

| Vérification | Résultat observé |
| --- | --- |
| Build Maven Java 21 | Les quatre JAR exécutables ont été construits sur Windows et dans l’image Docker. |
| Monolithe Java 8 / H2 | **85 tests réussis**, soit la suite de 84 et le nouveau test de contrat des routes. |
| Monolithe Java 8 / MySQL 8.4.13 | **85 tests réussis** sur la même suite et une base jetable distincte. |
| Pistes Java 21 / MySQL 8.4.13 | **3 tests d’intégration réussis**, aucun échec, erreur ou test ignoré. |
| Config Server et Eureka | La Gateway a reçu deux sources de configuration. Eureka indiquait `PISTE-SERVICE / UP`. |
| Parcours Compose | Les cinq conteneurs étaient sains. La Gateway a renvoyé `201` à la création, `200` à la relecture et `400` pour la longueur négative. Swagger UI et `/openapi/pistes` ont répondu. |
| Arrêt | `Stop-Skim.ps1` a arrêté et retiré les cinq conteneurs du projet. Le volume `skim-s1-piste-mysql` a été conservé. |

## Suite après validation

- Extraire les domaines Skieurs–Abonnements, École et Inscriptions et construire la façade de compatibilité sur la cible. Définir l’identité et les droits d’accès avant toute exposition. La Gateway est locale pour la démonstration.
- Exiger l’année et la semaine ISO pour les nouvelles inscriptions v1. Conserver les lignes historiques sans année avec une valeur nulle et le numéro d’origine. Garder les règles historiques d’âge, de doublon et de capacité, avec des tests explicites pour le seuil de 16 ans et le groupe de six. Aucune migration d’inscriptions n’a été déclenchée au Sprint 1.
- Mettre en œuvre les verrous et contraintes décrits dans l’architecture. Tester deux demandeurs sur la dernière place et deux exécutions avec la même clé. Un rejeu réussi rend le même ID et la réponse enregistrée, alors qu’une commande avec une autre clé visant la même inscription rend `409 REGISTRATION_DUPLICATE`.
- Répéter ensuite l’import et le retour arrière sur un jeu synthétique ou expressément autorisé. L’autorisation de republier le code et l’examen d’un export propre restent à traiter.
