import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { ProductRow, Site, Supplier } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

interface Line { productId: number | null; quantity: number | null; unitPrice: number | null; }

@Component({
  selector: 'app-nouvelle-commande',
  imports: [FormsModule, RouterLink, ...FORMAT_PIPES],
  template: `
<div class="head"><div><a routerLink="/commandes" style="font-size:13px;color:#4338CA;font-weight:600;text-decoration:none">← Commandes</a><h1 class="t">Nouvelle commande</h1></div>
<button type="button" class="btn g" (click)="prefill()" [disabled]="busy">✦ Préremplir avec l’IA</button></div>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (info) { <div class="msg s">{{ info }}</div> }
<form class="card" style="gap:18px" (ngSubmit)="save()">
<div class="row" style="gap:14px">
<label class="lbl" style="flex:1 1 220px">Fournisseur<select class="inp" name="sup" [(ngModel)]="supplierId" required><option [ngValue]="null">Choisir…</option>@for (s of suppliers; track s.id) { <option [ngValue]="s.id">{{ s.name }}</option> }</select></label>
<label class="lbl" style="flex:1 1 220px">Site de livraison<select class="inp" name="site" [(ngModel)]="siteId" required><option [ngValue]="null">Choisir…</option>@for (s of sites; track s.id) { <option [ngValue]="s.id">{{ s.name }}</option> }</select></label>
<label class="lbl" style="flex:1 1 180px">Livraison prévue<input class="inp" type="date" name="exp" [(ngModel)]="expected"></label></div>
<h2 class="s">Lignes</h2>
@for (l of lines; track $index; let i = $index) {
<div style="display:flex;flex-wrap:wrap;gap:10px;align-items:flex-end">
<label class="lbl" style="flex:3 1 240px">Produit<select class="inp" [name]="'p' + i" [(ngModel)]="l.productId" (ngModelChange)="onProduct(l)" required><option [ngValue]="null">Choisir…</option>@for (p of products; track p.id) { <option [ngValue]="p.id">{{ p.ref }} — {{ p.name }}</option> }</select></label>
<label class="lbl" style="flex:1 1 100px">Quantité<input class="inp" type="number" min="1" [name]="'q' + i" [(ngModel)]="l.quantity" required></label>
<label class="lbl" style="flex:1 1 120px">Prix unitaire (DT)<input class="inp" type="number" step="0.01" min="0" [name]="'u' + i" [(ngModel)]="l.unitPrice"></label>
<button type="button" class="btn o" (click)="lines.splice(i, 1)" aria-label="Retirer la ligne">✕</button></div>}
<button type="button" class="btn o" style="align-self:flex-start" (click)="lines.push({ productId: null, quantity: null, unitPrice: null })">+ Ajouter une ligne</button>
<div style="text-align:right;font-size:16px">Total estimé : <strong>{{ total() | dt }}</strong></div>
<div class="muted">{{ auth.isAdmin() ? 'En tant qu’administrateur, la commande est directement à réceptionner.' : 'La commande sera envoyée à l’administrateur pour validation.' }}</div>
<button type="submit" class="btn" style="align-self:flex-start" [disabled]="busy">Créer la commande</button>
</form>`
})
export class NouvelleCommande {
  private api = inject(ApiService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  auth = inject(AuthService);
  suppliers: Supplier[] = []; sites: Site[] = []; products: ProductRow[] = [];
  supplierId: number | null = null; siteId: number | null = null; expected = '';
  lines: Line[] = [{ productId: null, quantity: null, unitPrice: null }];
  error = ''; info = ''; busy = false;
  constructor() { this.init(); }
  async init() {
    try {
      [this.suppliers, this.sites, this.products] = await Promise.all([this.api.suppliers(), this.api.sites(), this.api.products()]);
      this.siteId = this.auth.user()?.siteId ?? null;
      const pid = this.route.snapshot.queryParamMap.get('produit');
      if (pid) {
        const d = await this.api.product(+pid);
        this.supplierId = d.supplierId;
        this.lines = [{ productId: d.id, quantity: d.analysis.suggestedQty || null, unitPrice: d.purchasePrice }];
      }
    } catch (e) { this.error = errorMessage(e); }
  }
  async onProduct(l: Line) {
    if (!l.productId || l.unitPrice) return;
    try { l.unitPrice = (await this.api.product(l.productId)).purchasePrice; } catch { /* prix saisi à la main */ }
  }
  total() { return this.lines.reduce((s, l) => s + (l.quantity ?? 0) * (l.unitPrice ?? 0), 0); }
  async prefill() {
    this.error = ''; this.info = ''; this.busy = true;
    try {
      const v = await this.api.replenishment();
      const sug = v.suggestions.filter((s) => s.kind === 'COMMANDE' && (!this.supplierId || s.supplierId === this.supplierId));
      if (!sug.length) { this.info = 'L’IA n’a aucune commande à proposer pour le moment.'; return; }
      const sup = this.supplierId ?? sug[0].supplierId;
      this.supplierId = sup;
      const mine = sug.filter((s) => s.supplierId === sup);
      this.siteId = this.siteId ?? mine[0].siteId;
      this.lines = mine.map((s) => ({ productId: s.productId, quantity: s.quantity, unitPrice: s.unitPrice }));
      this.info = `L’IA a prérempli ${mine.length} ligne(s) d’après les prévisions. Vérifiez puis créez la commande.`;
    } catch (e) { this.error = errorMessage(e); } finally { this.busy = false; }
  }
  async save() {
    this.error = '';
    const lines = this.lines.filter((l) => l.productId && l.quantity);
    if (!lines.length) { this.error = 'Ajoutez au moins une ligne complète.'; return; }
    this.busy = true;
    try {
      const o = await this.api.createOrder({ supplierId: this.supplierId, siteId: this.siteId, expectedAt: this.expected || null,
        lines: lines.map((l) => ({ productId: l.productId!, quantity: l.quantity!, unitPrice: l.unitPrice })) });
      await this.router.navigateByUrl('/commandes/' + o.id);
    } catch (e) { this.error = errorMessage(e); } finally { this.busy = false; }
  }
}
