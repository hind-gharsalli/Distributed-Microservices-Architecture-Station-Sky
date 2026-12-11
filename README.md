# Station Ski Microservices

Application de gestion de Skieurs, Abonnements, Pistes, École et Inscriptions. Les services Java 21 et le frontend React se trouvent sous `microservices/`. Le monolithe Maven à la racine reste la référence de compatibilité sous Java 8 avec ses 30 routes historiques.

## Démonstration sous Windows

Démarrer Docker Desktop avec les conteneurs Linux. Le frontend React est compilé et servi par l’image Node du projet. En mode `-LocalBuild`, Maven utilise le JDK 21 configuré dans `JAVA_HOME`.

```powershell
.\microservices\scripts\Start-SkimDemo.ps1 -LocalBuild
```

Pour vérifier l’interface, le proxy Gateway et les six scénarios du Demo Lab, puis arrêter la pile

```powershell
.\microservices\scripts\Test-SkimDemo.ps1
.\microservices\scripts\Stop-SkimDemo.ps1
```

Le premier lancement peut télécharger les dépendances et les images. Le bouton **Exécuter** confie un scénario prédéfini au worker PowerShell local. Docker publie le frontend sur `127.0.0.1`. Le frontend n’a aucun montage du socket Docker. Le démarrage réutilise les conteneurs MySQL présents et l’arrêt conserve les volumes. Pour démarrer seulement le backend, utiliser `Start-Skim.ps1`. Le profil d’observabilité est activé par `-Observability` et le mode de fautes locales par `-DemoFaults`. Le profil `quality` est indépendant.

| Outil | Adresse locale |
| --- | --- |
| React et Demo Lab | http://127.0.0.1:13000 |
| Gateway et Swagger | http://127.0.0.1:18080/swagger-ui.html |
| Eureka | http://127.0.0.1:18761 |
| Axon Server | http://127.0.0.1:18024 |
| Grafana | http://127.0.0.1:13001/d/station-ski |
| Prometheus | http://127.0.0.1:19090 |
| Zipkin | http://127.0.0.1:19411/zipkin/ |
| SonarQube, profil qualité | http://127.0.0.1:19000 |

## Architecture

```mermaid
flowchart LR
    UI[React] --> G[Gateway]
    G --> K[Skieurs et abonnements]
    G --> P[Pistes]
    G --> E[École]
    G --> R[Inscriptions]
    K -->|OpenFeign| P
    R -->|OpenFeign| K
    R -->|OpenFeign| E
    R -->|Transaction MySQL et outbox| A[Axon Server]
    A -->|Événements| V[Projection MySQL]
    C[Config Server] -. configuration .-> G
    D[Eureka] -. découverte .-> G
```

[Compte rendu et preuves](docs/FINALISATION.md) · [Matrice d’évaluation](docs/MATRICE-EVALUATION.md) · [Backlog local](docs/phase-0/backlog-skim.md)
