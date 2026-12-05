import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Category, ProductAnalysis, ProductForm, SiteStock, Supplier } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-fiche-produit',
  imports: [FormsModule, RouterLink, ...FORMAT_PIPES],
  template: `
<div class="head"><div><a routerLink="/produits" style="font-size:13px;color:#4338CA;font-weight:600;text-decoration:none">← Produits</a>
<h1 class="t">{{ id ? f.name || 'Fiche produit' : 'Nouveau produit' }}</h1></div></div>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (ok) { <div class="msg s">{{ ok }}</div> }
<div class="row">
<form class="card" style="flex:2 1 480px;min-width:0;gap:16px" (ngSubmit)="save()">
<h2 class="s">Informations</h2>
<div class="row" style="gap:14px">
  <label class="lbl" style="flex:1 1 160px">Référence<input class="inp" name="ref" [(ngModel)]="f.ref" required [disabled]="!auth.isAdmin()"></label>
  <label class="lbl" style="flex:2 1 240px">Nom du produit<input class="inp" name="name" [(ngModel)]="f.name" required [disabled]="!auth.isAdmin()"></label>
</div>
<div class="row" style="gap:14px">
  <label class="lbl" style="flex:1 1 200px">Catégorie<select class="inp" name="cat" [(ngModel)]="f.categoryId" required [disabled]="!auth.isAdmin()">@for (c of cats; track c.id) { <option [ngValue]="c.id">{{ c.name }}</option> }</select></label>
  <label class="lbl" style="flex:1 1 200px">Code-barres<input class="inp" name="bc" [(ngModel)]="f.barcode" [disabled]="!auth.isAdmin()"></label>
</div>
<div class="row" style="gap:14px">
  <label class="lbl" style="flex:1 1 140px">Prix d’achat (DT)<input class="inp" type="number" step="0.01" min="0" name="pa" [(ngModel)]="f.purchasePrice" [disabled]="!auth.isAdmin()"></label>
  <label class="lbl" style="flex:1 1 140px">Prix de vente (DT)<input class="inp" type="number" step="0.01" min="0" name="pv" [(ngModel)]="f.salePrice" [disabled]="!auth.isAdmin()"></label>
  <label class="lbl" style="flex:1 1 140px">Seuil minimum<input class="inp" type="number" min="0" name="min" [(ngModel)]="f.minStock" [disabled]="!auth.isAdmin()"></label>
</div>
<label class="lbl">Fournisseur<select class="inp" name="sup" [(ngModel)]="f.supplierId" [disabled]="!auth.isAdmin()"><option [ngValue]="null">—</option>@for (s of sups; track s.id) { <option [ngValue]="s.id">{{ s.name }}</option> }</select></label>
<label class="lbl">Description<textarea class="inp" name="desc" [(ngModel)]="f.description" [disabled]="!auth.isAdmin()"></textarea></label>
@if (auth.isAdmin()) { <button type="submit" class="btn" style="align-self:flex-start">Enregistrer</button> }
</form>
<div style="flex:1 1 340px;min-width:0;display:flex;flex-direction:column;gap:16px">
@if (id) {
<div class="card"><h2 class="s">Stock par site</h2>
@for (s of sites; track s.siteId) {
<div style="display:flex;justify-content:space-between;align-items:center;padding:8px 0;border-bottom:1px solid #F0F2F8"><span>{{ s.siteName }}</span><span><strong>{{ s.quantity | num }}</strong> <span class="muted">/ min {{ s.minQty | num }}</span> @if (s.low) { <span class="pill bad">Bas</span> }</span></div>
}</div>
@if (an) {
<div class="aiBox"><div style="display:flex;justify-content:space-between;align-items:center"><h2 class="s">Analyse de l’IA</h2><span class="ai">IA</span></div>
<div style="font-size:14px;line-height:1.6;color:#334155;white-space:pre-line">{{ an.text }}</div>
<div class="row" style="gap:10px"><span class="pill info">Ventes ≈ {{ an.avgDaily | num }} / jour</span>@if (an.daysLeft !== null) { <span class="pill warn">≈ {{ an.daysLeft | num }} jours restants</span> }<span class="pill ok">À commander : {{ an.suggestedQty | num }}</span></div>
@if (an.suggestedQty > 0) { <a class="btn g" routerLink="/commandes/nouvelle" [queryParams]="{ produit: id }">Créer la commande</a> }
</div>}
}
</div></div>`
})
export class FicheProduit {
  private api = inject(ApiService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  auth = inject(AuthService);
  id: number | null = null; cats: Category[] = []; sups: Supplier[] = []; sites: SiteStock[] = []; an: ProductAnalysis | null = null;
  f: ProductForm = { ref: '', name: '', description: '', barcode: '', categoryId: null, supplierId: null, purchasePrice: null, salePrice: null, minStock: 10 };
  error = ''; ok = '';
  constructor() { this.init(); }
  async init() {
    try {
      [this.cats, this.sups] = await Promise.all([this.api.categories(), this.api.suppliers()]);
      const p = this.route.snapshot.paramMap.get('id');
      if (p) {
        this.id = +p;
        const d = await this.api.product(this.id);
        this.f = { ref: d.ref, name: d.name, description: d.description, barcode: d.barcode, categoryId: d.categoryId, supplierId: d.supplierId, purchasePrice: d.purchasePrice, salePrice: d.salePrice, minStock: d.minStock };
        this.sites = d.sites; this.an = d.analysis;
      } else if (this.cats.length) this.f.categoryId = this.cats[0].id;
    } catch (e) { this.error = errorMessage(e); }
  }
  async save() {
    this.error = ''; this.ok = '';
    try {
      const d = await this.api.saveProduct(this.id, this.f);
      this.ok = 'Produit enregistré.';
      if (!this.id) await this.router.navigateByUrl('/produits/' + d.id);
      else { this.sites = d.sites; this.an = d.analysis; }
    } catch (e) { this.error = errorMessage(e); }
  }
}
