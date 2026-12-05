import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { OrderDetail } from '../core/models';
import { FORMAT_PIPES } from '../core/format';
import { ORDER_LABEL, ORDER_TONE } from './commandes';

@Component({
  selector: 'app-detail-commande',
  imports: [FormsModule, RouterLink, ...FORMAT_PIPES],
  template: `
@if (o) {
<div class="head"><div><a routerLink="/commandes" class="noprint" style="font-size:13px;color:#4338CA;font-weight:600;text-decoration:none">← Commandes</a>
<div style="display:flex;align-items:center;gap:12px;flex-wrap:wrap"><h1 class="t">Commande {{ o.number }}</h1><span [class]="'pill ' + tone">{{ label }}</span>@if (o.origin === 'IA') { <span class="ai">IA</span> }</div></div>
<div class="noprint" style="display:flex;gap:10px;flex-wrap:wrap"><button type="button" class="btn o" (click)="print()">Exporter en PDF</button>
@if (o.status === 'A_VALIDER' && auth.isAdmin()) { <button type="button" class="btn o" (click)="refuse()">Refuser</button><button type="button" class="btn" (click)="validate()">Valider la commande</button> }
@if (canReceive()) { <button type="button" class="btn g" (click)="receive()">Enregistrer la réception</button> }</div></div>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (ok) { <div class="msg s">{{ ok }}</div> }
<section class="card" style="flex-direction:row;flex-wrap:wrap;gap:12px">
@for (s of steps(); track s.t) {<div style="flex:1 1 160px;display:flex;align-items:center;gap:10px"><span class="num" [style.background]="s.done ? '#4F46E5' : '#E6E8F2'" [style.color]="s.done ? '#fff' : '#64748B'">{{ s.done ? '✓' : s.n }}</span><div style="display:flex;flex-direction:column"><b style="font-size:13px">{{ s.t }}</b><span class="muted">{{ s.d }}</span></div></div>}
</section>
<div class="row">
<section class="card" style="flex:2 1 520px;min-width:0"><h2 class="s">Lignes de commande</h2>
<div class="scroll"><table class="tb" style="min-width:560px">
<thead><tr><th>PRODUIT</th><th>COMMANDÉ</th><th>REÇU</th><th>PRIX UNIT.</th><th>TOTAL</th>@if (canReceive()) { <th>RÉCEPTION</th> }</tr></thead>
<tbody>@for (l of o.lines; track l.id) {
<tr><td><strong>{{ l.name }}</strong><br><span class="muted">{{ l.ref }}</span></td><td>{{ l.ordered | num }}</td><td>{{ l.received | num }}</td><td>{{ l.unitPrice | dt:true }}</td><td>{{ l.total | dt }}</td>
@if (canReceive()) { <td><input class="inp" style="min-height:38px;width:90px" type="number" min="0" [max]="l.ordered - l.received" [(ngModel)]="recv[l.id]" [name]="'r' + l.id"></td> }</tr>
}</tbody></table></div>
<div style="text-align:right;font-size:16px">Total : <strong>{{ o.total | dt }}</strong></div></section>
<aside class="card" style="flex:1 1 280px;min-width:0"><h2 class="s">Informations</h2>
<div class="kv"><span>Fournisseur</span><b>{{ o.supplierName }}</b></div>
<div class="kv"><span>Site de livraison</span><b>{{ o.siteName || '—' }}</b></div>
<div class="kv"><span>Créée le</span><b>{{ o.createdAt | day }}</b></div>
<div class="kv"><span>Livraison prévue</span><b>{{ o.expectedAt | day }}</b></div>
<div class="kv"><span>Validée par</span><b>{{ o.validatedBy || '—' }}</b></div></aside></div>
}`,
  styles: `.num{width:28px;height:28px;border-radius:50%;display:flex;align-items:center;justify-content:center;font-size:13px;font-weight:700;flex:none}
.kv{display:flex;justify-content:space-between;gap:10px;font-size:14px;padding:6px 0;border-bottom:1px solid #F0F2F8}.kv span{color:#64748B}`
})
export class DetailCommande {
  private api = inject(ApiService);
  private route = inject(ActivatedRoute);
  auth = inject(AuthService);
  o: OrderDetail | null = null; recv: Record<number, number> = {}; error = ''; ok = '';
  constructor() { this.load(); }
  get label() { return ORDER_LABEL[this.o!.status]; }
  get tone() { return ORDER_TONE[this.o!.status]; }
  async load() {
    try { this.set(await this.api.order(+this.route.snapshot.paramMap.get('id')!)); } catch (e) { this.error = errorMessage(e); }
  }
  private set(o: OrderDetail) { this.o = o; this.recv = {}; for (const l of o.lines) this.recv[l.id] = l.ordered - l.received; }
  canReceive() { return !!this.o && (this.o.status === 'A_RECEPTIONNER' || this.o.status === 'RECEPTION_PARTIELLE'); }
  steps() {
    const s = this.o!.status; const rank = { A_VALIDER: 1, A_RECEPTIONNER: 2, RECEPTION_PARTIELLE: 3, TERMINEE: 4, REFUSEE: 1 }[s];
    return [{ n: 1, t: 'Créée', d: 'Commande enregistrée', done: true }, { n: 2, t: 'Validée', d: this.o!.validatedBy ?? 'Par l’administrateur', done: rank >= 2 && s !== 'REFUSEE' },
      { n: 3, t: 'Réception', d: 'Partielle ou totale', done: rank >= 3 }, { n: 4, t: 'Terminée', d: 'Stock mis à jour', done: rank >= 4 }];
  }
  async validate() { await this.run(() => this.api.validateOrder(this.o!.id), 'Commande validée.'); }
  async refuse() { await this.run(() => this.api.refuseOrder(this.o!.id), 'Commande refusée.'); }
  async receive() {
    const lines = this.o!.lines.map((l) => ({ lineId: l.id, quantity: Math.max(0, Number(this.recv[l.id]) || 0) })).filter((l) => l.quantity > 0);
    if (!lines.length) { this.error = 'Saisissez au moins une quantité reçue.'; return; }
    await this.run(() => this.api.receiveOrder(this.o!.id, lines), 'Réception enregistrée : le stock a été mis à jour.');
  }
  private async run(f: () => Promise<OrderDetail>, msg: string) {
    this.error = ''; this.ok = '';
    try { this.set(await f()); this.ok = msg; } catch (e) { this.error = errorMessage(e); }
  }
  print() { window.print(); }
}
