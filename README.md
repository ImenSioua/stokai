# Stokaï — Gestion de stock intelligente

[![CI/CD](https://github.com/ImenSioua/stokai/actions/workflows/ci.yml/badge.svg)](https://github.com/ImenSioua/stokai/actions/workflows/ci.yml)

Application web **monolithique** de gestion de stock multi-sites avec un **assistant IA** (prévision de la demande, propositions de réapprovisionnement, agent à outils). Projet de stage, réalisé selon une démarche **DevOps complète**.

| Couche | Technologie |
|---|---|
| Frontend | Angular 21 (Node 22) |
| Backend | Spring Boot 4.1 · Java 17 · JPA · Spring Security + JWT |
| Base de données | MariaDB (XAMPP en local, conteneur en Docker et Kubernetes) |
| IA | Prévision explicable (Java) + agent LLM **Groq** (`llama-3.3-70b-versatile`) avec repli local sans clé |
| DevOps | Git (GitFlow) · GitHub Actions · SonarCloud · Docker · Trivy · Kubernetes (Docker Desktop) · ArgoCD · Prometheus · Grafana |

## Rôles

- **Administrateur** : gère l'ensemble de l'application, valide les commandes et consulte la *Supervision IA*.
- **Magasinier** : consulte les produits, enregistre les entrées, sorties, transferts et inventaires, prépare et réceptionne les commandes.

Comptes de démonstration : `admin@entreprise.tn` / `Admin123!` · `sami@entreprise.tn` / `Magasin123!` (également `nour@` et `yassine@`).

> Les ventes et mouvements de démonstration sont **simulés** au premier démarrage (`DataSeeder`).

## Structure

```
stokai/
├── backend/      Spring Boot (API REST, IA, sécurité)
├── frontend/     Angular
├── docker/       docker-compose (appli + MariaDB + Prometheus + Grafana)
├── k8s/          manifestes Kubernetes + argocd/application.yaml
├── monitoring/   Prometheus, alertes, Grafana
├── scripts/      git-setup.sh
└── .github/workflows/ci.yml
```

## Lancer en local (développement)

1. **XAMPP** : démarrer **MySQL** (MariaDB). La base `stokai` est créée automatiquement.
2. **Backend** (STS) : *File → Import → Existing Maven Projects* → dossier `backend` → clic droit sur `StokaiApplication` → *Run As → Spring Boot App*. API : http://localhost:8080
   - Mot de passe MySQL vide par défaut (utilisateur `root`). Sinon, définir la variable `DB_PASSWORD`.
3. **Frontend** (VS Code, dossier `frontend`) :
   ```
   npm install
   npx ng serve
   ```
   Ouvrir http://localhost:4200

### Activer l'IA Groq (facultatif)

Sans clé, l'assistant fonctionne en **mode local** (règles). Pour utiliser le LLM :

1. Copier `backend/secrets.properties.example` en `backend/secrets.properties`.
2. Y renseigner : `stokai.llm.api-key=VOTRE_CLE_GROQ`
3. Redémarrer le backend.

`secrets.properties` est dans `.gitignore` : **la clé n'est jamais envoyée sur GitHub**.

## Fonctionnement de l'IA

1. **Prévision** : moyenne des ventes hebdomadaires sur 8 ou 12 semaines × tendance (bornée), d'où le nombre de jours restants avant rupture.
2. **Quantité suggérée** = demande/jour × (délai fournisseur + 14 j) × (1 + marge) + seuil − disponible, arrondie à 10.
3. **Transfert** proposé si un autre site a un surplus, sinon **commande**.
4. **Agent** : le LLM appelle des *outils* (stock par site, prévision, fournisseur, alertes, vérification de transfert, proposition de commande), puis répond en français.
5. **Humain dans la boucle** : aucune action n'est exécutée sans validation. Chaque décision est tracée dans **Supervision IA** (AgentOps).

## DevOps

### Branches Git

`main` (production) ← `develop` (intégration) ← `feat/…`, `bugfix/…` ; `hotfix/…` part de `main`.
Commits : `feat:`, `fix:`, `chore:`, `docs:`, `ci:`. Fusion par *Pull Request*.

```
bash scripts/git-setup.sh        # (Git Bash) crée main + develop
```

### CI/CD (GitHub Actions — `.github/workflows/ci.yml`)

Backend (build, tests, SonarCloud) → Frontend (tests, build, `npm audit`) → Docker (build des images, scan **Trivy**, publication sur Docker Hub **uniquement sur `main`**).

**Secrets GitHub** (*Settings → Secrets and variables → Actions*) : `SONAR_TOKEN`, `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`.
Si le projet est repris sous un autre compte, adapter le pseudo dans `sonar-project.properties`, `k8s/*` et `k8s/argocd/application.yaml`.

### Docker

```
docker compose -f docker/docker-compose.yml up --build -d
```

| Service | Adresse |
|---|---|
| Application | http://localhost |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 (identifiants par défaut `admin` / `admin`, à changer à la première connexion) |

L'API est servie derrière nginx (`/api`) : aucun port du backend n'est exposé sur la machine.

### Kubernetes + ArgoCD (Docker Desktop)

Activer Kubernetes dans Docker Desktop (*Settings → Kubernetes → Enable Kubernetes*), puis :

```
kubectl apply -f k8s/namespace.yaml -f k8s/secret.yaml
kubectl create namespace argocd
kubectl apply -n argocd --server-side -f https://raw.githubusercontent.com/argoproj/argo-cd/stable/manifests/install.yaml
kubectl apply -f k8s/argocd/application.yaml
kubectl port-forward svc/argocd-server -n argocd 8443:443
```

| Service | Adresse |
|---|---|
| Application | http://localhost:30080 (NodePort) |
| Interface ArgoCD | https://localhost:8443 |

ArgoCD surveille le dossier `k8s/` de la branche `main` et synchronise le cluster à chaque fusion (GitOps, synchronisation automatique avec `prune` et `selfHeal`). Toute modification manuelle du cluster est donc écrasée par l'état décrit dans Git.

> **Limites connues (démonstration)** : la base de données Kubernetes utilise un volume `emptyDir` (les données sont perdues si le pod `db` redémarre), et `k8s/secret.yaml` contient des valeurs d'exemple. En production, utiliser un volume persistant et un gestionnaire de secrets.

### Supervision

Le backend expose `/actuator/prometheus` ; Prometheus collecte les métriques, Grafana les affiche (tableau de bord « Stokaï – Backend » préchargé) et `monitoring/alerts.yml` définit les alertes.

## Dépannage

- **Avertissement Hibernate/MariaDB 10.4** au démarrage : normal avec XAMPP, sans conséquence.
- **`npm install` échoue** : le fichier `frontend/.npmrc` (`legacy-peer-deps=true`) règle le problème ; vérifier la version de Node (22).
- **« Le serveur ne répond pas »** dans l'application : le backend n'est pas démarré.
- **Port 80 ou 8080 occupé** (Oracle, XAMPP, ancien conteneur) : arrêter le service concerné, ou changer `server.port` en développement local.
- **Erreur 403 / « Vous n'avez pas le droit de faire cette action » sous Kubernetes** : ajouter l'adresse d'accès dans `STOKAI_CORS_ORIGINS` (`k8s/backend.yaml`).
- **`host not found in upstream backend` (nginx)** : relancer `docker compose down` puis `docker compose up -d`.
