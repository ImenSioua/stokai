import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { ActionItem, ReplenishmentView, Suggestion } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

export function toItem(s: Suggestion, quantity = s.quantity): ActionItem {
  return { kind: s.kind, productId: s.productId, siteId: s.siteId, fromSiteId: s.fromSiteId, supplierId: s.supplierId, quantity };
}

@Component({
  selector: 'app-reappro',
  imports: [FormsModule, ...FORMAT_PIPES],
  template: `
<div class="head"><div style="display:flex;align-items:center;gap:10px"><h1 class="t">Réapprovisionnement IA</h1><span class="ai">IA</span></div>
@if (v && v.suggestions.length) { <button type="button" class="btn g" (click)="validateAll()" [disabled]="busy">Valider les {{ v.suggestions.length }} propositions</button> }</div>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (ok) { <div class="msg s">{{ ok }}</div> }
@if (v) {
<section class="kpis">
<div class="kpi"><span>Propositions</span><b style="color:#4338CA">{{ v.kpis.count }}</b></div>
<div class="kpi"><span>Ruptures évitées</span><b style="color:#0F766E">{{ v.kpis.avoidedRuptures }}</b></div>
<div class="kpi"><span>Montant des commandes</span><b style="color:#4338CA">{{ v.kpis.totalAmount | dt }}</b></div>
<div class="kpi"><span>Temps gagné</span><b style="color:#0F766E">{{ v.kpis.minutesSaved }} min</b></div></section>
<section style="display:flex;flex-direction:column;gap:14px">
@for (s of v.suggestions; track $index; let i = $index) {
<div class="card" style="gap:12px">
<div style="display:flex;flex-wrap:wrap;gap:10px;align-items:center;justify-content:space-between">
<div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap"><strong style="font-size:16px">{{ s.name }}</strong><span class="muted">{{ s.ref }}</span>
<span [class]="s.urgency === 'URGENT' ? 'pill bad' : 'pill warn'">{{ s.urgencyLabel }}</span><span class="pill" [class]="s.kind === 'TRANSFERT' ? 'pill sky' : 'pill info'">{{ s.kind === 'TRANSFERT' ? 'Transfert' : 'Commande' }}</span></div>
<span class="muted">{{ s.siteName }} · stock {{ s.stock | num }} (min {{ s.minQty | num }})</span></div>
<span style="font-size:14px;line-height:1.6;color:#334155">{{ s.reason }}</span>
<div style="display:flex;flex-wrap:wrap;gap:10px;align-items:center;justify-content:space-between">
<div style="font-size:14px">
@if (s.kind === 'TRANSFERT') { Transférer <b>{{ s.quantity | num }}</b> unités depuis <b>{{ s.fromSiteName }}</b> }
@else { Commander <b>{{ s.quantity | num }}</b> unités chez <b>{{ s.supplierName }}</b> · {{ s.amount | dt }} }
@if (editing === i) { <input class="inp" style="width:100px;min-height:38px;margin-left:8px;display:inline-block" type="number" min="1" [(ngModel)]="qty" [name]="'q' + i"> }</div>
<div style="display:flex;gap:8px">
@if (editing === i) { <button type="button" class="btn sm" (click)="validateOne(s, qty)">Valider</button> }
@else { <button type="button" class="btn sm" (click)="validateOne(s)" [disabled]="busy">Valider</button>
<button type="button" class="btn o sm" (click)="editing = i; qty = s.quantity">Modifier</button>
<button type="button" class="btn o sm" (click)="ignore(s)" [disabled]="busy">Ignorer</button> }</div></div></div>
} @empty { <div class="card" style="text-align:center;color:#64748B">Aucune proposition : tous vos stocks sont suffisants pour les prochaines semaines 🎉</div> }
</section>}`
})
export class Reappro {
  private api = inject(ApiService);
  v: ReplenishmentView | null = null; error = ''; ok = ''; busy = false; editing = -1; qty = 0;
  constructor() { this.load(); }
  async load() { try { this.v = await this.api.replenishment(); } catch (e) { this.error = errorMessage(e); } }
  private async run(f: () => Promise<{ message: string }>) {
    this.error = ''; this.ok = ''; this.busy = true;
    try { this.ok = (await f()).message; this.editing = -1; await this.load(); } catch (e) { this.error = errorMessage(e); } finally { this.busy = false; }
  }
  validateOne(s: Suggestion, q?: number) { return this.run(() => this.api.validateActions([toItem(s, q ?? s.quantity)])); }
  ignore(s: Suggestion) { return this.run(() => this.api.ignoreActions([toItem(s)])); }
  validateAll() { return this.run(() => this.api.validateActions(this.v!.suggestions.map((s) => toItem(s)))); }
}
