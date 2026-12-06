# Stokaï — Gestion de stock intelligente

Application web **monolithique** de gestion de stock multi-sites avec un **assistant IA** (prévision de la demande, propositions de réapprovisionnement, agent à outils). Projet de stage — démarche **DevOps complète**.

| Couche | Technologie |
|---|---|
| Frontend | Angular 21 (Node 22) |
| Backend | Spring Boot 4.1 · Java 17 · JPA · Spring Security + JWT |
| Base de données | MariaDB (XAMPP en local) |
| IA | Prévision explicable (Java) + agent LLM **Groq** (`llama-3.3-70b-versatile`) avec repli local sans clé |
| DevOps | Git (GitFlow) · GitHub Actions · SonarCloud · Docker · Trivy · Kubernetes (Minikube) · ArgoCD · Prometheus · Grafana |

## Rôles
- **Administrateur** : gère tout, valide les commandes, voit la *Supervision IA*.
- **Magasinier** : consulte les produits, enregistre entrées/sorties/transferts/inventaires, prépare et réceptionne les commandes.

Comptes de démonstration : `admin@entreprise.tn` / `Admin123!` · `sami@entreprise.tn` / `Magasin123!` (aussi `nour@`, `yassine@`).

> Les ventes et mouvements de démonstration sont **simulés** au premier démarrage (DataSeeder).

## Structure
```
stokai/
├── backend/     Spring Boot (API REST, IA, sécurité)
├── frontend/    Angular
├── docker/      docker-compose (appli + MariaDB + Prometheus + Grafana)
├── k8s/         manifestes Kubernetes + argocd/application.yaml
├── monitoring/  Prometheus, alertes, Grafana
├── scripts/     git-setup.sh
└── .github/workflows/ci.yml
```

## Lancer en local (développement)

1. **XAMPP** : démarrer **MySQL** (MariaDB). La base `stokai` est créée automatiquement.
2. **Backend** (dans STS) : *File → Import → Existing Maven Projects* → dossier `backend` → clic droit sur `StokaiApplication` → *Run As → Spring Boot App*. API : http://localhost:8080
   - Mot de passe MySQL vide par défaut (root). Sinon : variable `DB_PASSWORD`.
3. **Frontend** (VS Code, dossier `frontend`) :
   ```
   npm install
   npx ng serve
   ```
   Ouvrir http://localhost:4200

### Activer l'IA Groq (facultatif)
Sans clé, l'assistant fonctionne en **mode local** (règles). Pour le vrai LLM :
1. Copier `backend/secrets.properties.example` en `backend/secrets.properties`
2. Y mettre : `stokai.llm.api-key=VOTRE_CLE_GROQ`
3. Redémarrer le backend. `secrets.properties` est dans `.gitignore` : **la clé n'est jamais envoyée sur GitHub**.

## Comment fonctionne l'IA (simple)
1. **Prévision** : moyenne des ventes hebdomadaires sur 8 ou 12 semaines × tendance (bornée). → jours restants avant rupture.
2. **Quantité suggérée** = demande/jour × (délai fournisseur + 14 j) × (1 + marge) + seuil − disponible, arrondie à 10.
3. **Transfert** proposé si un autre site a un surplus, sinon **commande**.
4. **Agent** : le LLM appelle des *outils* (stock par site, prévision, fournisseur, alertes, vérif. transfert, proposition de commande) puis répond en français.
5. **Humain dans la boucle** : rien n'est exécuté sans clic de validation. Chaque décision est tracée dans **Supervision IA** (AgentOps).

## DevOps

### Branches Git
`main` (production) ← `develop` (intégration) ← `feat/…`, `bugfix/…` ; `hotfix/…` part de `main`. Commits : `feat:`, `fix:`, `chore:`, `docs:`, `ci:`. Fusion par *Pull Request*.
```
bash scripts/git-setup.sh        # (Git Bash) crée main + develop
```

### CI/CD (GitHub Actions — `.github/workflows/ci.yml`)
Backend (build + tests + SonarCloud) → Frontend (tests + build + `npm audit`) → Docker (build + **Trivy** + push Docker Hub sur `main`).

**Secrets GitHub** (*Settings → Secrets and variables → Actions*) : `SONAR_TOKEN`, `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`. Remplacer `ImenSioua` dans `sonar-project.properties` et `k8s/*` / `k8s/argocd/application.yaml`.

### Docker
```
docker compose -f docker/docker-compose.yml up --build
```
Appli http://localhost · API :8080 · Prometheus :9090 · Grafana :3000 (admin/admin).

### Kubernetes + ArgoCD (Minikube)
```
minikube start
kubectl apply -f k8s/namespace.yaml -f k8s/secret.yaml
kubectl create namespace argocd
kubectl apply -n argocd -f https://raw.githubusercontent.com/argoproj/argo-cd/stable/manifests/install.yaml
kubectl apply -f k8s/argocd/application.yaml
minikube service frontend -n stokai
```
ArgoCD relit le dossier `k8s/` du dépôt et synchronise le cluster à chaque `git push` (GitOps).

### Supervision
Le backend expose `/actuator/prometheus` ; Prometheus collecte, Grafana affiche (dashboard « Stokaï – Backend » pré-chargé) et `monitoring/alerts.yml` définit les alertes.

## Dépannage
- **Avertissement Hibernate/MariaDB 10.4** au démarrage : normal avec XAMPP, sans conséquence.
- **`npm install` échoue** : le fichier `frontend/.npmrc` (`legacy-peer-deps=true`) règle le problème ; vérifier Node 22.
- **« Le serveur ne répond pas »** dans l'appli : le backend n'est pas démarré.
- **Port 8080 occupé** : changer `server.port` dans `application.properties`.
