import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { OrdersView } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

export const ORDER_LABEL: Record<string, string> = { A_VALIDER: 'À valider', A_RECEPTIONNER: 'À réceptionner', RECEPTION_PARTIELLE: 'Réception partielle', TERMINEE: 'Terminée', REFUSEE: 'Refusée' };
export const ORDER_TONE: Record<string, string> = { A_VALIDER: 'warn', A_RECEPTIONNER: 'sky', RECEPTION_PARTIELLE: 'info', TERMINEE: 'ok', REFUSEE: 'bad' };

@Component({
  selector: 'app-commandes',
  imports: [...FORMAT_PIPES],
  template: `
<div class="head"><h1 class="t">Commandes fournisseurs</h1><button type="button" class="btn" (click)="router.navigateByUrl('/commandes/nouvelle')">+ Nouvelle commande</button></div>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (v) {
<section class="kpis">
<div class="kpi"><span>À valider</span><b style="color:#B45309">{{ v.kpis.toValidate }}</b></div>
<div class="kpi"><span>À réceptionner</span><b style="color:#075985">{{ v.kpis.toReceive }}</b></div>
<div class="kpi"><span>Réceptions partielles</span><b style="color:#4338CA">{{ v.kpis.partial }}</b></div>
<div class="kpi"><span>Terminées ce mois</span><b style="color:#0F766E">{{ v.kpis.doneThisMonth }}</b></div></section>
<section class="card"><div class="scroll"><table class="tb" style="min-width:720px">
<thead><tr><th>N°</th><th>FOURNISSEUR</th><th>DATE</th><th>LIVRAISON PRÉVUE</th><th>MONTANT</th><th>ORIGINE</th><th>STATUT</th></tr></thead>
<tbody>@for (o of v.rows; track o.id) {
<tr style="cursor:pointer" (click)="router.navigateByUrl('/commandes/' + o.id)"><td><strong>{{ o.number }}</strong></td><td>{{ o.supplierName }}</td><td style="color:#475569">{{ o.createdAt | day }}</td><td style="color:#475569">{{ o.expectedAt | day }}</td><td>{{ o.total | dt }}</td>
<td>@if (o.origin === 'IA') { <span class="ai">IA</span> } @else { <span class="muted">Manuelle</span> }</td>
<td><span [class]="'pill ' + tone(o.status)">{{ label(o.status) }}</span></td></tr>
}</tbody></table></div></section>}`
})
export class Commandes {
  private api = inject(ApiService);
  router = inject(Router);
  v: OrdersView | null = null; error = '';
  constructor() { this.api.orders().then((v) => (this.v = v)).catch((e) => (this.error = errorMessage(e))); }
  label(s: string) { return ORDER_LABEL[s] ?? s; }
  tone(s: string) { return ORDER_TONE[s] ?? 'info'; }
}
