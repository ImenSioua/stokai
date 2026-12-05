#!/usr/bin/env bash
# Initialise le dépôt Git avec les branches professionnelles (à lancer UNE fois, dans Git Bash).
set -e
git init -b main
git add .
git commit -m "chore: initial commit - Stokaï (Spring Boot + Angular)"
git checkout -b develop
echo "Branches: main (production) et develop (intégration) créées."
echo "Pour une nouvelle fonctionnalité : git checkout -b feat/nom-de-la-fonction develop"
echo "Pour un bug : git checkout -b bugfix/nom develop   |   Urgence en prod : git checkout -b hotfix/nom main"
echo "Puis : git remote add origin https://github.com/ImenSioua/stokai.git && git push -u origin main develop"
