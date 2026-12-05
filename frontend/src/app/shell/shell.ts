import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';

interface Nav { label: string; path: string; }

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
<div class="wrap">
  <aside>
    <div class="brand">
      <svg width="40" height="40" viewBox="0 0 132 132" aria-hidden="true"><defs><linearGradient id="lg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#14B8A6"/><stop offset="1" stop-color="#4F46E5"/></linearGradient></defs><path d="M66 82 L116 107 L66 132 L16 107 Z" fill="url(#lg)" opacity="0.45"/><path d="M66 58 L116 83 L66 108 L16 83 Z" fill="url(#lg)" opacity="0.75"/><path d="M66 34 L116 59 L66 84 L16 59 Z" fill="url(#lg)"/><circle cx="66" cy="59" r="7" fill="#fff"/><circle cx="112" cy="22" r="9" fill="#F59E0B"/></svg>
      <div class="bt"><span class="bn">Stok<span style="color:#4F46E5">aï</span></span><span class="bs">STOCK INTELLIGENT</span></div>
    </div>
    <nav aria-label="Navigation principale">
      @for (n of main; track n.path) {
        <a [routerLink]="n.path" routerLinkActive="act" class="nl">{{ n.label }}</a>
      }
      @if (auth.isAdmin()) {
        <div class="nh">ADMINISTRATION</div>
        @for (n of admin; track n.path) {
          <a [routerLink]="n.path" routerLinkActive="act" class="nl">{{ n.label }}</a>
        }
      }
      <a routerLink="/parametres" routerLinkActive="act" class="nl">Paramètres</a>
    </nav>
    <div class="user">
      <span class="av">{{ auth.initials() }}</span>
      <div class="ui"><strong>{{ auth.user()?.fullName }}</strong><span>{{ auth.isAdmin() ? 'Administrateur' : 'Magasinier' }}</span></div>
      <button type="button" (click)="auth.logout()" title="Se déconnecter" aria-label="Se déconnecter">⎋</button>
    </div>
  </aside>
  <main class="page"><router-outlet /></main>
</div>`,
  styles: `
.wrap{display:flex;flex-wrap:wrap;min-height:100vh}
aside{flex:0 0 248px;width:248px;background:#fff;border-right:1px solid #E6E8F2;padding:24px 16px;display:flex;flex-direction:column;gap:24px;position:sticky;top:0;height:100vh;overflow-y:auto}
.brand{display:flex;align-items:center;gap:10px;padding:0 8px}
.bt{display:flex;flex-direction:column;line-height:1.1}
.bn{font-size:24px;font-weight:800;letter-spacing:-.5px}
.bs{font-size:10px;letter-spacing:2px;color:#64748B;font-weight:600}
nav{display:flex;flex-direction:column;gap:4px;flex:1}
.nl{display:flex;align-items:center;padding:11px 12px;border-radius:12px;text-decoration:none;font-size:14px;font-weight:600;color:#475569}
.nl:hover{background:#F4F6FB}
.nl.act{background:#EEF2FF;color:#4338CA}
.nh{font-size:11px;font-weight:800;letter-spacing:1px;color:#94A3B8;padding:14px 12px 4px}
.user{display:flex;align-items:center;gap:10px;border-top:1px solid #E6E8F2;padding:14px 8px 0}
.av{width:36px;height:36px;border-radius:50%;background:#4F46E5;color:#fff;display:flex;align-items:center;justify-content:center;font-size:13px;font-weight:700;flex:none}
.ui{display:flex;flex-direction:column;min-width:0;flex:1;font-size:13px}
.ui strong{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.ui span{color:#64748B;font-size:12px}
.user button{border:0;background:none;font-size:18px;cursor:pointer;color:#64748B}
main{flex:999 1 560px;min-width:0;padding:24px 32px 40px}
main ::ng-deep > :not(router-outlet){display:flex;flex-direction:column;gap:20px}
@media (max-width:820px){aside{position:static;height:auto;width:100%;flex-basis:100%}}
`
})
export class Shell {
  auth = inject(AuthService);
  main: Nav[] = [
    { label: 'Tableau de bord', path: '/tableau-de-bord' },
    { label: 'Produits', path: '/produits' },
    { label: 'Stocks', path: '/stocks' },
    { label: 'Mouvements', path: '/mouvements' },
    { label: 'Commandes', path: '/commandes' },
    { label: 'Inventaires', path: '/inventaires' },
    { label: 'Réapprovisionnement IA', path: '/reappro' },
    { label: 'Assistant IA', path: '/assistant' },
    { label: 'Alertes', path: '/alertes' }
  ];
  admin: Nav[] = [
    { label: 'Sites', path: '/sites' },
    { label: 'Fournisseurs', path: '/fournisseurs' },
    { label: 'Catégories', path: '/categories' },
    { label: 'Utilisateurs', path: '/utilisateurs' },
    { label: 'Supervision IA', path: '/supervision' }
  ];
}
