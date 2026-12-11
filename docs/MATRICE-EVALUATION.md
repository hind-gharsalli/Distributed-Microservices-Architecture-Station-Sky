# Matrice d’évaluation — Station Ski

Les preuves dépendent des essais exécutés dans la pile locale. Le barème chiffré officiel reste à rapprocher de ces critères.

| Critère | État démontré | Preuve ou limite |
| --- | --- | --- |
| Socle Maven, Config Server, Eureka et Gateway | Réalisé | Réacteur Java 21, Spring Boot 4.1.3, Spring Cloud 2025.1.5 et Swagger agrégé. |
| Catalogue Pistes | Réalisé | Création, lecture, archivage et tests sur MySQL. |
| Skieurs, abonnements et lien avec Pistes | Réalisé | Affectation par OpenFeign et Eureka. Panne réelle et reprise, avec contrôle des lignes MySQL. |
| École | Réalisé | Cours, moniteurs, filtres, affectation locale et annulation transactionnelle. |
| Inscriptions et planning | Réalisé | Semaine ISO, âge, doublon, clé rejouable, dernière place concurrente et planning par support. |
| CQRS/Axon | Réalisé | Commande d’agrégat, événement Axon Server, outbox, EventHandler, QueryHandlers et projection MySQL. |
| Isolation et conservation des données | Réalisé pour les quatre domaines | Bases, comptes et volumes distincts. Import historique et bascule hors de la recette locale. |
| Compatibilité historique | Référence vérifiée | 30 routes du monolithe. Façade de bascule sur les services v1 et reprise historique à valider. |
| Résilience | Réalisé sur le parcours Skieurs vers Pistes | Retry trois tentatives à 500 ms, circuit breaker, fallback et quota Gateway sur le catalogue. Panne du service, réponse invalide, latence, réseau et MySQL. |
| Répartition | Réalisé | Réponses Gateway observées depuis les deux instances de Pistes découvertes dans Eureka. |
| Observabilité | Réalisé | Cinq cibles Prometheus, dashboard Grafana et trace commune Gateway, Skieurs et Pistes dans Zipkin. |
| React et Demo Lab | Réalisé en local | Quatre écrans métier, scénarios prédéfinis et verdicts vérifiés. Le runner écoute en boucle locale. |
| Tests et qualité | Réalisé en local | JUnit, Mockito, scénarios HTTP et MySQL, Postman, JaCoCo et workflow CI. Voir l’état Sonar dans la recette. |
| Sécurité et exploitation hors démonstration | Partiel | Réseaux et actions de laboratoire isolés. Authentification de production et politique de bascule restent à valider. |
| Publication GitHub et Jira | Suivi local | Branches et commits locaux. Diffusion publique conditionnée aux droits. Backlog local. |

[Recette et commandes](FINALISATION.md) · [Audit de publication](PUBLICATION.md)
