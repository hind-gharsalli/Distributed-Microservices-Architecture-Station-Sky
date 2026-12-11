# Audit et publication GitHub

Le dépôt de destination est public. Son remote local pointe vers `hind-gharsalli/GL5-station-ski-microservices`. Le 11 décembre 2026, la consultation GitHub retournait une taille déclarée de zéro. Le projet DevOps source et ses branches restent indépendants. [Dépôt de destination](https://github.com/hind-gharsalli/GL5-station-ski-microservices)

L’ascendance de la copie initiale contient 38 commits et six adresses d’auteur distinctes. La copie source contient aussi une adresse de contact et un lien de profil dans la configuration OpenAPI, ainsi que des références d’infrastructure dans les anciens scripts CI, les manifestes Kubernetes, Terraform et la documentation DevOps. Aucun fichier de licence ou avis de droits n’a été repéré dans les fichiers suivis du dépôt source. Le scan local par motifs a couvert les objets Git et les fichiers visibles à l’index. Il n’a détecté aucun motif de jeton fournisseur, de clé privée ou d’identifiants incorporés dans une URL. Ce contrôle ne remplace pas la validation des droits ni une revue de diffusion.

L’export local doit démarrer sur un commit racine indépendant. La sélection conserve les sources, tests et configurations nécessaires à la référence Java 8 et à SKIM, ainsi que le workflow GitHub, les scripts et la documentation pertinente. Elle exclut les anciennes configurations DevOps, les secrets et données locales, les caches, les journaux et le contact personnel du Swagger hérité. Les travaux sont commis dans les branches de fonctionnalité locales avec leur identité Git configurée. Aucun tag privé ni commit privé ne doit accompagner la publication.

Le candidat de diffusion se trouve dans un dépôt Git imbriqué, sous `target/skim-public-clean-20261211`. La commande `git -C` sélectionne son historique. Le commit `1fc6bf5` est la version précédente de ce candidat. Aucun remote n’y est configuré. Les commits techniques sont rejoués avec leurs auteurs et leurs dates d’auteur. Le PDF et l’image de la grille fournis pour l’audit restent dans le workspace local. L’export public exclut aussi le jeton du worker, ses rapports, les installations Node, les caches et les produits de build.

Avant le premier push, faire confirmer par les ayants droit l’autorisation de diffuser le code réutilisé et les mentions d’attribution ou de licence. Une fois les mentions validées et ajoutées si nécessaire, exécuter ces commandes depuis la racine du projet. Vérifier le résultat de chaque contrôle avant de lancer la phase suivante. La dernière commande avance `main` sur les commits de validation.

```powershell
$candidat = 'target/skim-public-clean-20261211'
git -C $candidat remote add origin https://github.com/hind-gharsalli/GL5-station-ski-microservices.git
git -C $candidat ls-remote --heads origin

git -C $candidat push origin 1fc6bf5:refs/heads/main
git -C $candidat ls-remote --heads origin refs/heads/main

git -C $candidat push origin feature/frontend-docker
git -C $candidat ls-remote --heads origin refs/heads/feature/frontend-docker

git -C $candidat push origin feature/defense-validation
git -C $candidat ls-remote --heads origin refs/heads/feature/defense-validation

git -C $candidat push origin main
git -C $candidat ls-remote --heads origin refs/heads/main
```
