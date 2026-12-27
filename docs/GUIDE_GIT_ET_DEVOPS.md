# Guide express — Git & DevOps (Stokaï)

## 1. Premier push
```
cd C:\stokai\stokai
bash scripts/git-setup.sh
git remote add origin https://github.com/ImenSioua/stokai.git
git push -u origin main develop
```
## 2. Travailler par fonctionnalité
```
git checkout develop
git checkout -b feat/alertes-ia
# ... modifications ...
git add . && git commit -m "feat: ajout des alertes IA"
git push -u origin feat/alertes-ia      # puis Pull Request vers develop
```
## 3. Hotfix urgent
```
git checkout main && git checkout -b hotfix/correction-login
# correction, commit, Pull Request vers main ET develop
```
## 4. Pipeline : ce qui se passe à chaque push
tests backend → Sonar → tests frontend → build → Docker → Trivy → push Docker Hub (sur main) → ArgoCD déploie sur Kubernetes (Docker Desktop).

## 5. User stories (GitHub Projects) — idées
- En tant que magasinier, je veux enregistrer une sortie de stock.
- En tant qu'administrateur, je veux valider une commande proposée par l'IA.
- En tant qu'administrateur, je veux voir les décisions de l'IA (supervision).
