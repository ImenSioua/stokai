import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { Movement, MovementForm, ProductRow, Site } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-mouvements',
  imports: [FormsModule, ...FORMAT_PIPES],
  template: `
<h1 class="t">Mouvements de stock</h1>
<div class="row">
<form class="card" style="flex:1 1 340px;min-width:0;gap:16px" (ngSubmit)="save()">
<h2 class="s">Nouveau mouvement</h2>
<div style="display:flex;gap:8px">@for (t of types; track t.v) {
<button type="button" class="btn sm" [class.o]="f.type !== t.v" style="flex:1" (click)="f.type = t.v">{{ t.l }}</button> }</div>
<label class="lbl">Produit<select class="inp" name="p" [(ngModel)]="f.productId" required><option [ngValue]="null">Choisir…</option>@for (p of products; track p.id) { <option [ngValue]="p.id">{{ p.ref }} — {{ p.name }}</option> }</select></label>
@if (f.type !== 'ENTREE') { <label class="lbl">{{ f.type === 'TRANSFERT' ? 'Site source' : 'Site' }}<select class="inp" name="from" [(ngModel)]="f.fromSiteId" required><option [ngValue]="null">Choisir…</option>@for (s of sites; track s.id) { <option [ngValue]="s.id">{{ s.name }}</option> }</select></label> }
@if (f.type !== 'SORTIE') { <label class="lbl">{{ f.type === 'TRANSFERT' ? 'Site destination' : 'Site' }}<select class="inp" name="to" [(ngModel)]="f.toSiteId" required><option [ngValue]="null">Choisir…</option>@for (s of sites; track s.id) { <option [ngValue]="s.id">{{ s.name }}</option> }</select></label> }
<label class="lbl">Quantité<input class="inp" type="number" min="1" name="q" [(ngModel)]="f.quantity" required></label>
<label class="lbl">Note (facultatif)<input class="inp" name="n" [(ngModel)]="f.note"></label>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (ok) { <div class="msg s">{{ ok }}</div> }
<button type="submit" class="btn">Enregistrer le mouvement</button>
</form>
<section class="card" style="flex:2 1 480px;min-width:0"><h2 class="s">Historique</h2>
<div class="scroll"><table class="tb" style="min-width:560px">
<thead><tr><th>DATE</th><th>TYPE</th><th>PRODUIT</th><th>SITE</th><th>QTÉ</th><th>PAR</th></tr></thead>
<tbody>@for (m of history; track m.id) {
<tr><td style="color:#475569">{{ m.createdAt | daytime }}</td><td><span [class]="'pill ' + tone(m.type)">{{ lab(m.type) }}</span></td>
<td><strong>{{ m.productName }}</strong><br><span class="muted">{{ m.productRef }}</span></td><td style="color:#475569">{{ m.siteLabel }}</td>
<td [style.color]="m.quantity < 0 ? '#991B1B' : '#0F766E'" style="font-weight:700">{{ m.quantity > 0 ? '+' : '' }}{{ m.quantity | num }}</td><td style="color:#475569">{{ m.userName }}</td></tr>
}</tbody></table></div></section></div>`
})
export class Mouvements {
  private api = inject(ApiService);
  types = [{ v: 'ENTREE', l: 'Entrée' }, { v: 'SORTIE', l: 'Sortie' }, { v: 'TRANSFERT', l: 'Transfert' }];
  history: Movement[] = []; products: ProductRow[] = []; sites: Site[] = []; error = ''; ok = '';
  f: MovementForm = { type: 'ENTREE', productId: null, fromSiteId: null, toSiteId: null, quantity: null, note: '' };
  constructor() { this.init(); }
  async init() {
    try { [this.history, this.products, this.sites] = await Promise.all([this.api.movements(), this.api.products(), this.api.sites()]); }
    catch (e) { this.error = errorMessage(e); }
  }
  lab(t: string) { return ({ ENTREE: 'Entrée', SORTIE: 'Sortie', TRANSFERT: 'Transfert', AJUSTEMENT: 'Ajustement' } as Record<string, string>)[t] ?? t; }
  tone(t: string) { return ({ ENTREE: 'ok', SORTIE: 'bad', TRANSFERT: 'sky', AJUSTEMENT: 'warn' } as Record<string, string>)[t] ?? 'info'; }
  async save() {
    this.error = ''; this.ok = '';
    try {
      await this.api.recordMovement(this.f);
      this.ok = 'Mouvement enregistré.';
      this.f = { ...this.f, productId: null, quantity: null, note: '' };
      this.history = await this.api.movements();
    } catch (e) { this.error = errorMessage(e); }
  }
}
