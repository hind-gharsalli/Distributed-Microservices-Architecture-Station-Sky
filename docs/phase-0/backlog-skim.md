# Backlog proposé — SKIMICRO (`SKIM`)

[Retour au compte rendu de Phase 0](README.md)

Cadrage à valider avant saisie dans Jira. `E01` à `E05` et `T01` à `T15` sont des identifiants de travail. Jira attribuera les clés `SKIM-…` à la création. Les dépendances indiquent les tickets bloquants.

## Épopées

| ID | Objectif | Dépendances | Critères de clôture |
| --- | --- | --- | --- |
| E01 | Établir la référence et le périmètre de diffusion | Validation de Phase 0 | L’inventaire des routes est vérifié, les tests de référence sont reproductibles et la décision de diffusion avec ses conditions est documentée. |
| E02 | Fournir le socle et les contrats | E01 pour les contrats de compatibilité | La passerelle et le module pilote démarrent avec Compose, les contrats v1 sont validés et les accès sont testés. |
| E03 | Extraire le catalogue et les domaines de référence | E02 | Pistes, École et Skieurs–Abonnements sont déployables séparément, propriétaires de leurs données, et les lectures de référence sont comparées. |
| E04 | Extraire les inscriptions et préserver les clients | E02, E03 | Les invariants résistent aux appels concurrents et aux rejets, et les routes historiques sont caractérisées et servies sur la cible. |
| E05 | Répéter la migration et présenter le parcours | E01, E03, E04 | Import réconcilié, bascule et retour arrière répétés, démonstration réalisée et résultats consignés. |

## SKIM Sprint 1 proposé

Objectif du sprint · obtenir une référence reproductible et un socle de développement local. Le lot de base est `T01` à `T04` sous réserve de la capacité de l’équipe. `T05` démarre si cette capacité le permet. `T01` ne bloque pas un développement local validé. Il conditionne la diffusion du code.

| ID · parent | Ticket et objectif | Dépendances | Critères d’acceptation |
| --- | --- | --- | --- |
| T01 · E01 | **Décider du périmètre de diffusion.** Clarifier si et comment les fichiers peuvent être repris publiquement. | Validation de Phase 0 | Les droits et attributions à recueillir, les fichiers à exclure ou neutraliser et les responsabilités sont documentés. Le résultat d’un scan de l’export isolé est examiné et chaque signal est traité ou motivé. Toute publication attend son autorisation dédiée. |
| T02 · E01 | **Figer le comportement du monolithe.** Rendre le point de départ testable. | Validation de Phase 0 | `mvn test` est reproductible sous Java 8/H2. Une suite contre MySQL isolé couvre les conditions clés de migration. Les 30 routes, statuts, formes JSON et effets des associations sont inventoriés, y compris les réponses vides et le planning. |
| T03 · E02 | **Mettre en place Maven et Compose.** Vérifier la pile sur un module pilote. | Validation de Phase 0 | Java 21 et les versions compatibles sont épinglés. Le build Maven et Compose lancent la passerelle, un service pilote et sa base privée. Santé vérifiée. Les secrets de démarrage viennent de paramètres externes. |
| T04 · E02 | **Définir les contrats API v1.** Valider les DTO et les cas limites. | T02 pour clôture | Les contrats OpenAPI couvrent les 30 opérations héritées ou leur équivalent documenté, les routes internes nécessaires, les filtres et les erreurs. L’année ISO, l’âge de référence, les transitions de brouillon, l’archivage et les changements de comportement sont arbitrés ou marqués bloquants pour leurs tickets aval. |
| T05 · E02 | **Sécuriser la passerelle et l’accès aux services.** Appliquer les droits et l’observabilité de base. | T03, T04 | Les appels autorisés passent et les droits insuffisants rendent `401` ou `403` selon le cas. Les routes internes et métriques sont absentes du routage public. Un identifiant de requête permet de suivre une requête sur deux composants. |

### Suivi local du Sprint 1

Faute d’accès Jira autorisé dans cette session, l’état est consigné ici avec les identifiants de travail. [Compte rendu et preuves du Sprint 1](../SPRINT-1.md)

| Ticket | État local |
| --- | --- |
| T01 | Audit et périmètre documentés. Validation des droits et revue d’un export propre en attente. |
| T02 | Suite du monolithe conservée et contrat des 30 verbes et chemins automatisé. 85 tests réussis dans chacun des environnements H2 et MySQL. La matrice exhaustive des cas limites reste à compléter lors des extractions. |
| T03 | Implémenté et vérifié. Réacteur Java 21, Config Server, Eureka, Gateway et pilote Pistes déployés via Compose. Trois nouveaux tests MySQL réussis et parcours de bout en bout validé. |
| T04 | Plan des 30 routes et contrats interservices documentés. OpenAPI exécutable sur Pistes. La formalisation OpenAPI des autres domaines et certains arbitrages de compatibilité restent à traiter au fil des extractions. |

## Après SKIM Sprint 1

| ID · parent | Ticket et objectif | Dépendances | Critères d’acceptation |
| --- | --- | --- | --- |
| T06 · E03 | **Extraire Pistes.** Donner au catalogue sa base et son cycle de vie. | T03, T04 | OpenAPI et tests couvrent création, lecture et archivage. Les IDs historiques sont conservés. Une piste archivée reste résoluble pour les relations historiques et une nouvelle affectation est refusée selon le contrat. |
| T07 · E03 | **Extraire École.** Regrouper cours et moniteurs. | T03, T04 | Les tests couvrent CRUD observé, affectation et filtrage des cours d’un moniteur par support. L’affectation combinée hérite des règles validées. Aucun accès SQL à une base voisine. |
| T08 · E03 | **Extraire Skieurs–Abonnements.** Conserver leurs invariants locaux et affecter des pistes. | T03, T04, T06 | Les durées de 1 mois, 6 mois et 1 an sont couvertes. Les liens et effets de suppression sont testés. L’API interne calcule l’éligibilité à une date donnée sans exposer la date de naissance. |
| T09 · E04 | **Confirmer les inscriptions de façon transactionnelle.** Couvrir capacité, âge et idempotence. | T04, T07, T08 | Avec cinq inscrits et deux demandes concurrentes pour la dernière place, une seule confirmation aboutit et le total reste six sur MySQL. Tests du seuil de 16 ans, des cours individuels et des doublons. Pendant une panne d’École, une confirmation déjà enregistrée se rejoue avec le même ID et une nouvelle demande reçoit `503` sans écriture. |
| T10 · E04 | **Reconstituer le planning moniteur.** Remplacer la jointure inter-domaines par les contrats dédiés. | T07, T09 | Le support et le moniteur filtrent les résultats. La v1 renvoie des semaines ISO triées et uniques. Le contrat historique conserve sa multiplicité caractérisée. Aucun accès à la base École depuis Inscriptions. |
| T11 · E04 | **Basculer les adaptateurs `/stationSki`.** Permettre aux clients actuels d’utiliser la cible. | T02, T04, T05, T06, T07, T08, T09, T10 | Les tests rejouent les 30 routes avec comparaison à la référence ou écart validé. La création composite et la confirmation en deux temps ont des tests de reprise et de rejeu. Une demande relancée après échec partiel ne crée aucune entité en double. |
| T12 · E05 | **Construire l’import et le rapprochement.** Reprendre les données avec preuve. | T02, T06, T07, T08, T09 | Deux imports du même lot donnent les mêmes IDs et comptes. Liens, types ordinaux, prix et semaines sont rapprochés. Les écarts bloquants ont une résolution tracée. Les compteurs permettent les nouvelles écritures. |
| T13 · E05 | **Répéter bascule et restauration.** Prouver le maintien des données et le retour avant réouverture. | T05, T11, T12 | Une répétition documente durée, contrôles et seuils de décision. Le retour avant réouverture est exécuté avec succès. Une simulation après réouverture prouve la réconciliation des nouvelles écritures ou impose la correction sur la cible. |
| T14 · E05 | **Exécuter la démonstration de bout en bout.** Donner au jury un parcours reproductible. | T05, T09, T10, T12 | Compose, Swagger UI et seed permettent de refaire le parcours. Le jury peut déclencher la dernière place, un rejeu, un refus et une panne réversible. Les logs et l’état des inscriptions après refus corroborent les réponses. |
| T15 · E03 | **Arbitrer les traitements d’abonnement périodiques.** Définir les sorties attendues et la formule des revenus. | T02, T08 | Le besoin et la formule sont approuvés. Cas d’abonnement sans skieur, liste vide et échéances au jour courant traités. Si la tâche est activée, un seul traitement par échéance est prouvé et les logs excluent les noms. |

Lors de la saisie approuvée, créer les épopées, puis les tickets et leurs liens bloquants. Affecter au sprint seulement le lot validé, après vérification du sprint et de la capacité. Conserver les identifiants de travail dans la description pour faciliter la correspondance.

## Suivi local du Sprint 2

| Ticket local | Périmètre Sprint 2 |
| --- | --- |
| T03 | Mise à niveau isolée de Spring Cloud 2025.1.5. Spring Boot 4.1.3 conservé. |
| T06 | Le service Pistes participe au scénario réel d’affectation par OpenFeign, y compris piste archivée et indisponibilité. |
| T07 | Implémenté et vérifié. Extraction École, base dédiée et affectations cours–moniteur derrière la Gateway avec 27 assertions réussies. |
| T08 | Implémenté et vérifié. Extraction Skieurs–Abonnements et base dédiée. Affectation à une piste par identifiant, validation en HTTP et lecture historique locale avec 47 assertions réussies. |
| T14 | Deux scénarios exécutables documentés, avec résultats JSON et assertions. Interface React et démonstration Inscriptions reportées au périmètre aval. |

T01 reste en attente de validation des droits de diffusion. T09 à T13 et T15 gardent leur périmètre aval. Aucun ticket Jira n’a été créé. [Compte rendu du Sprint 2](../SPRINT-2.md)

## Suivi local de la finalisation

| Ticket local | État |
| --- | --- |
| T09 | Validé sur MySQL via la Gateway. Dernière place unique, refus d’âge, doublon et rejeu concurrent. |
| T10 | Planning v1 vérifié par moniteur et support au travers de la projection Inscriptions. |
| T14 | Recettes locales versionnées pour Axon/CQRS, pannes, répartition, traçabilité et Demo Lab React. |
| T05 | Contrôles locaux du Demo Runner et réseau Docker. Authentification et autorisations de production à compléter. |
| T11, T12, T13 | Le monolithe et ses données sont préservés. La façade de bascule et la reprise historique restent à valider séparément. |
| T15 | Traitements d’abonnement périodiques conservés dans la référence. Périmètre métier à réexaminer. |
| T01 | Candidat privé à historique neuf préparé. Droits et attribution en attente de confirmation. |

[Recette finale](../FINALISATION.md) · [Audit de publication](../PUBLICATION.md)
