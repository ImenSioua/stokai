import { Routes } from '@angular/router';
import { adminGuard, authGuard } from './core/guards';

export const routes: Routes = [
  { path: 'connexion', loadComponent: () => import('./pages/login').then((m) => m.Login) },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./shell/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord' },
      { path: 'tableau-de-bord', loadComponent: () => import('./pages/dashboard').then((m) => m.Dashboard) },
      { path: 'produits', loadComponent: () => import('./pages/produits').then((m) => m.Produits) },
      { path: 'produits/nouveau', loadComponent: () => import('./pages/fiche-produit').then((m) => m.FicheProduit) },
      { path: 'produits/:id', loadComponent: () => import('./pages/fiche-produit').then((m) => m.FicheProduit) },
      { path: 'stocks', loadComponent: () => import('./pages/stocks').then((m) => m.Stocks) },
      { path: 'mouvements', loadComponent: () => import('./pages/mouvements').then((m) => m.Mouvements) },
      { path: 'commandes', loadComponent: () => import('./pages/commandes').then((m) => m.Commandes) },
      { path: 'commandes/nouvelle', loadComponent: () => import('./pages/nouvelle-commande').then((m) => m.NouvelleCommande) },
      { path: 'commandes/:id', loadComponent: () => import('./pages/detail-commande').then((m) => m.DetailCommande) },
      { path: 'inventaires', loadComponent: () => import('./pages/inventaires').then((m) => m.Inventaires) },
      { path: 'inventaires/:id', loadComponent: () => import('./pages/inventaires').then((m) => m.Inventaires) },
      { path: 'reappro', loadComponent: () => import('./pages/reappro').then((m) => m.Reappro) },
      { path: 'assistant', loadComponent: () => import('./pages/assistant').then((m) => m.Assistant) },
      { path: 'alertes', loadComponent: () => import('./pages/alertes').then((m) => m.Alertes) },
      { path: 'parametres', loadComponent: () => import('./pages/parametres').then((m) => m.Parametres) },
      { path: 'sites', canActivate: [adminGuard], loadComponent: () => import('./pages/sites').then((m) => m.Sites) },
      { path: 'fournisseurs', canActivate: [adminGuard], loadComponent: () => import('./pages/fournisseurs').then((m) => m.Fournisseurs) },
      { path: 'categories', canActivate: [adminGuard], loadComponent: () => import('./pages/categories').then((m) => m.Categories) },
      { path: 'utilisateurs', canActivate: [adminGuard], loadComponent: () => import('./pages/utilisateurs').then((m) => m.Utilisateurs) },
      { path: 'supervision', canActivate: [adminGuard], loadComponent: () => import('./pages/supervision').then((m) => m.Supervision) }
    ]
  },
  { path: '**', redirectTo: '' }
];
