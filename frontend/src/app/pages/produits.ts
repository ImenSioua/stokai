import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Category, ProductRow } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

const PAGE = 6;

@Component({
  selector: 'app-produits',
  imports: [FormsModule, ...FORMAT_PIPES],
  template: `
<div class="head"><h1 class="t">Produits</h1>
<div style="display:flex;gap:10px;flex-wrap:wrap"><button type="button" class="btn o" (click)="exportCsv()">Exporter CSV</button>
@if (auth.isAdmin()) { <button type="button" class="btn" (click)="router.navigateByUrl('/produits/nouveau')">+ Nouveau produit</button> }</div></div>
<div class="card" style="gap:16px">
<div style="display:flex;flex-wrap:wrap;gap:12px">
  <input class="inp" style="flex:2 1 240px;width:auto" placeholder="Rechercher par nom ou référence" [(ngModel)]="q" (ngModelChange)="reload()">
  <select class="inp" style="flex:1 1 180px;width:auto" [(ngModel)]="cat" (ngModelChange)="reload()"><option [ngValue]="null">Toutes les catégories</option>@for (c of cats; track c.id) { <option [ngValue]="c.id">{{ c.name }}</option> }</select>
  <select class="inp" style="flex:1 1 160px;width:auto" [(ngModel)]="status" (ngModelChange)="reload()"><option value="">Tous les statuts</option><option value="NORMAL">Normal</option><option value="BAS">Stock bas</option><option value="PROCHE">Proche du seuil</option><option value="RUPTURE">Rupture</option></select>
</div>
@if (error) { <div class="msg e">{{ error }}</div> }
<div class="scroll"><table class="tb" style="min-width:720px">
<thead><tr><th>RÉFÉRENCE</th><th>PRODUIT</th><th>CATÉGORIE</th><th>STOCK</th><th>PRIX DE VENTE</th><th>STATUT</th><th>AVIS DE L’IA</th></tr></thead>
<tbody>@for (p of pageRows(); track p.id) {
<tr style="cursor:pointer" (click)="router.navigateByUrl('/produits/' + p.id)">
<td style="color:#475569">{{ p.ref }}</td><td><strong>{{ p.name }}</strong></td><td style="color:#475569">{{ p.category }}</td><td>{{ p.totalQty | num }}</td><td>{{ p.salePrice | dt:true }}</td>
<td><span [class]="'pill ' + tone(p.status)">{{ label(p.status) }}</span></td>
<td style="font-size:13px;color:#475569">{{ p.aiHint }}</td></tr>
} @empty { <tr><td colspan="7" style="text-align:center;color:#64748B">Aucun produit trouvé.</td></tr> }</tbody></table></div>
<div class="pager"><span>{{ from() }}–{{ to() }} sur {{ rows.length }}</span>
<div style="display:flex;gap:8px"><button type="button" class="btn o sm" [disabled]="page === 0" (click)="page = page - 1">Précédent</button><button type="button" class="btn o sm" [disabled]="to() >= rows.length" (click)="page = page + 1">Suivant</button></div></div>
</div>`
})
export class Produits {
  private api = inject(ApiService);
  router = inject(Router);
  auth = inject(AuthService);
  private route = inject(ActivatedRoute);
  rows: ProductRow[] = []; cats: Category[] = []; q = ''; cat: number | null = null; status = ''; page = 0; error = '';
  constructor() { this.q = this.route.snapshot.queryParamMap.get('q') ?? ''; this.api.categories().then((c) => (this.cats = c)).catch(() => undefined); this.reload(); }
  async reload() {
    this.page = 0;
    try { this.rows = await this.api.products(this.q, this.cat, this.status); this.error = ''; } catch (e) { this.error = errorMessage(e); }
  }
  pageRows() { return this.rows.slice(this.page * PAGE, this.page * PAGE + PAGE); }
  from() { return this.rows.length ? this.page * PAGE + 1 : 0; }
  to() { return Math.min(this.rows.length, this.page * PAGE + PAGE); }
  label(s: string) { return ({ NORMAL: 'Normal', BAS: 'Stock bas', PROCHE: 'Proche du seuil', RUPTURE: 'Rupture' } as Record<string, string>)[s] ?? s; }
  tone(s: string) { return ({ NORMAL: 'ok', BAS: 'warn', PROCHE: 'sky', RUPTURE: 'bad' } as Record<string, string>)[s] ?? 'info'; }
  exportCsv() {
    const lines = [['Référence', 'Produit', 'Catégorie', 'Stock', 'Prix de vente', 'Statut'].join(';'),
      ...this.rows.map((p) => [p.ref, p.name, p.category, p.totalQty, p.salePrice, this.label(p.status)].join(';'))];
    const blob = new Blob(['﻿' + lines.join('\n')], { type: 'text/csv;charset=utf-8' });
    const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = 'produits.csv'; a.click(); URL.revokeObjectURL(a.href);
  }
}
