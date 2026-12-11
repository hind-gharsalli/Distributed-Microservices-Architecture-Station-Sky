# Plan de migration et démonstration

[Retour au compte rendu de Phase 0](README.md) · [Architecture et contrats](architecture-api.md)

## Ordre d’exécution après validation

1. **Figer la référence.** Conserver une copie privée identifiée par commit. Exporter le contrat OpenAPI et les cas HTTP du monolithe, capturer notamment le JSON, les statuts des cas limites et les réponses vides. Faire tourner la référence sur MySQL isolé avec des données de synthèse. Recenser les clients de `/stationSki` avant toute décision de retrait.
2. **Monter le socle.** Créer le réacteur Maven, la passerelle et les profils Compose de SKIM. Tester JDK, BOM, JPA/Jakarta et les classes de sérialisation dans un module pilote. Si le monolithe doit aussi évoluer pour la façade, vérifier progressivement Java 17, Spring Boot 3.x jusqu’à 3.5, puis 4.x et Java 21, avec tests à chaque palier. Les nouveaux services peuvent partir du socle retenu.
3. **Extraire les domaines de référence.** Migrer Pistes, puis École et Skieurs–Abonnements derrière des routes v1. Comparer leurs lectures à celles du monolithe sur le même jeu de données. Jusqu’à la bascule, le monolithe reste la source d’écriture de référence pour ce jeu.
4. **Extraire Inscriptions.** Charger les brouillons historiques avec leurs identifiants, exiger l’année ISO pour les nouvelles commandes, vérifier l’âge, gérer la capacité et le rejeu sous MySQL. Implémenter le planning avec une liste groupée d’IDs de cours et une requête locale. Tester les différentes voies d’inscription et l’orchestration de la route composite historique.
5. **Répéter la bascule.** Utiliser un export autorisé et neutralisé, valider les données, répéter retour arrière et tests de charge courts. Basculer les écritures couplées dans le même créneau d’arrêt, avec un seul propriétaire en écriture pour chaque jeu de données. Tester la façade sur les mêmes services cibles avant de rouvrir les anciens clients.
6. **Valider l’exploitation.** Comparer les réponses et métriques après reprise. Conserver la façade tant que le recensement des consommateurs et leurs résultats de recette ne permettent pas son retrait.

[Guide de migration Spring Boot 4](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)

## Reprise des données

Travailler à partir d’un export fourni pour SKIM, ou d’un jeu synthétique local pour la démonstration. Relever le DDL de l’export MySQL et les contraintes effectives avant d’exécuter un transfert. Stocker les exports et journaux d’import dans un emplacement privé prévu pour cet usage.

| Source | Destination | Transformation et contrôle |
| --- | --- | --- |
| `piste` | Pistes | Conserver les IDs, mapper couleur et dimensions, initialiser l’état selon les règles validées. |
| `instructor`, `course`, `course.instructor_id` | École | Charger les moniteurs avant les cours. Vérifier l’affectation, les valeurs de support et les types, ainsi que les cours sans moniteur. |
| `subscription`, `skier`, jointure `excursion` | Skieurs | Charger les abonnements puis les skieurs et les liens vers Pistes après chargement du catalogue. Vérifier unicité du lien d’abonnement, extrémités des liaisons N:N et dates. `excursion` est le nom produit par le schéma de test, à confirmer dans le DDL MySQL. |
| `registration` | Inscriptions | Garder l’ID, les références, le numéro de semaine d’origine et une année nulle pour chaque inscription historique sans année. Charger les inscriptions sans cours valides comme brouillons. Conserver et signaler les références absentes ou non résolues lors du rapprochement. |

Une inscription sans année reste consultable dans l’historique. Elle ne compte dans aucune session annuelle sans date source vérifiable. Avant la bascule d’une session en cours, rapprocher explicitement ses réservations avec une source datée ou reporter la bascule de cette session. Les migrations Flyway de SKIM visent uniquement ses nouvelles bases.

Préserver les identifiants du legacy et recaler les compteurs d’auto-incrément à la fin. `TypeSubscription` est mappé par ordinal côté héritage, selon l’ordre `ANNUAL`, `MONTHLY`, `SEMESTRIEL`. Confirmer le type historique dans MySQL avant de convertir vers les valeurs textuelles. Convertir les tarifs flottants en décimaux selon une précision et un arrondi validés. Conserver les dates historiques et les comparer au calcul métier sans les réécrire automatiquement.

Prévoir une zone de préparation répétable avec identifiant de lot et manifeste. Les écarts bloquants incluent les IDs orphelins, doublons confirmés, valeurs non mappées, dates incohérentes, affectations multiples incompatibles et collectifs historiques au-delà de la jauge. Traiter ces lignes avec un journal de résolution et un rapprochement des comptes source, chargés et écartés. Le même import rejoué doit donner les mêmes IDs et comptes, sans doublons.

## Bascule et retour arrière

| Moment | Action | Preuve attendue |
| --- | --- | --- |
| Avant bascule | Rétablir un snapshot en environnement isolé. Mesurer la fenêtre d’arrêt requise. Jouer la comparaison des lectures, les scénarios legacy/v1 et les tests de restauration. | Comptes et relations conformes, écarts documentés et approuvés, accès aux données et secrets vérifiés. |
| Fenêtre de bascule | Placer les écritures exposées par la passerelle en maintenance, drainer celles en cours, prendre l’export cohérent, appliquer Flyway et importer dans l’ordre prévu. Vérifier les comptes et invariants, puis tester les routes sur les bases cibles. | Un snapshot identifié, aucun écart bloquant sans décision et tests de fumée réussis sur `/stationSki` et `/api/v1`. |
| Avant réouverture des écritures | Si un contrôle bloque la bascule, remettre le routage sur le monolithe et rouvrir son écriture. Garder les bases cibles en lecture seule pour le diagnostic. | Retour au point de départ sans perte sous réserve que les écritures n’aient pas repris côté cible. |
| Après réouverture | Si un incident survient, refermer les écritures et préserver les deux états. Relever le delta des écritures cibles depuis la bascule et évaluer la reprise en avant ou le transfert inverse. | Retour vers le monolithe autorisé seulement après une procédure inverse testée et réconciliation des écritures et IDs acquis. En l’absence de cette preuve, poursuivre la correction sur la cible. |

## Démonstration interactive à préparer

**Public** · jury ou équipe projet. **Durée** · environ six minutes. **Point d’entrée** · Swagger UI derrière la passerelle, avec un jeton de démonstration. **Jeu synthétique** · le cours collectif adulte `101` en `SKI` a cinq réservations en `2027-W06`. Les skieurs `42` et `43` sont adultes et `44` a moins de 16 ans à la date de référence. En `2027-W07` le cours a des places disponibles. Remise à zéro à partir d’un seed reproductible.

| Étape | Action du public | Résultat visible |
| --- | --- | --- |
| 1. Choisir un cours | `GET /api/v1/courses?type=COLLECTIVE_ADULT&support=SKI`, puis ouvrir le cours `101`. | `200`. La passerelle lit École. Le cours a un moniteur et un support affichés. |
| 2. Prendre la dernière place | `POST /api/v1/registrations` avec `skierId=42`, `courseId=101`, `week=2027-W06` et la clé de démonstration `demo-42-w06`. | `201` et `Location`. Les vérifications consultent Skieurs et École. Inscriptions enregistre la sixième place dans sa base. |
| 3. Rejouer la demande | Renvoyer le même corps et la même clé. | `201` rejoué et même ID. La capacité utilisée reste à six. Une autre clé sur le même triplet renvoie `409 REGISTRATION_DUPLICATE`. |
| 4. Tester deux refus | Tenter la semaine 06 avec `43`, puis la semaine 07 avec `44` (autres clés). | `409 COURSE_FULL`, puis `422 AGE_INELIGIBLE`. Une lecture confirme l’absence de nouvelle réservation. |
| 5. Simuler une indisponibilité | Depuis l’environnement isolé, mettre École à l’arrêt, tenter `43` pour la semaine 07 avec une nouvelle clé, puis relancer École et rejouer. | `503` avec un identifiant de requête et aucune réservation pendant la panne. Le rejeu après reprise rend `201`. Montrer la requête dans les logs et la métrique d’erreur. |

Les étapes interactives de Phase 0 simulent ces réponses et la circulation entre services. La recette ultérieure doit reproduire les mêmes situations sur Docker Compose et vérifier l’état de la base après chaque refus.
