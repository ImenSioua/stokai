import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { InventoryDetail, InventoryRow, Site } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-inventaires',
  imports: [FormsModule, RouterLink, ...FORMAT_PIPES],
  template: `
@if (error) { <div class="msg e">{{ error }}</div> }
@if (!d) {
<div class="head"><h1 class="t">Inventaires</h1>
<div style="display:flex;gap:10px;flex-wrap:wrap"><select class="inp" style="width:auto" [(ngModel)]="newSite" name="ns"><option [ngValue]="null">Site…</option>@for (s of sites; track s.id) { <option [ngValue]="s.id">{{ s.name }}</option> }</select>
<button type="button" class="btn" [disabled]="!newSite" (click)="create()">+ Nouvel inventaire</button></div></div>
<section class="card"><div class="scroll"><table class="tb" style="min-width:560px">
<thead><tr><th>CODE</th><th>SITE</th><th>DATE</th><th>AVANCEMENT</th><th>ÉCARTS</th><th>STATUT</th></tr></thead>
<tbody>@for (i of list; track i.id) {
<tr style="cursor:pointer" (click)="router.navigateByUrl('/inventaires/' + i.id)"><td><strong>{{ i.code }}</strong></td><td>{{ i.siteName }}</td><td style="color:#475569">{{ i.createdAt | day }}</td>
<td>{{ i.countedProducts }} / {{ i.totalProducts }} ({{ i.progress | num }} %)</td><td>{{ i.gaps }}</td>
<td><span [class]="i.status === 'EN_COURS' ? 'pill warn' : 'pill ok'">{{ i.status === 'EN_COURS' ? 'En cours' : 'Terminé' }}</span></td></tr>
} @empty { <tr><td colspan="6" style="text-align:center;color:#64748B">Aucun inventaire.</td></tr> }</tbody></table></div></section>
} @else {
<div class="head"><div><a routerLink="/inventaires" style="font-size:13px;color:#4338CA;font-weight:600;text-decoration:none">← Inventaires</a><h1 class="t">Inventaire {{ d.code }} — {{ d.siteName }}</h1></div>
@if (d.status === 'EN_COURS') { <div style="display:flex;gap:10px;flex-wrap:wrap"><button type="button" class="btn o" (click)="saveCounts()">Enregistrer la saisie</button>
<button type="button" class="btn g" (click)="close()" [disabled]="!auth.isAdmin() || d.countedProducts < d.totalProducts" [title]="auth.isAdmin() ? '' : 'Réservé à l’administrateur'">Clôturer et ajuster le stock</button></div> }</div>
@if (ok) { <div class="msg s">{{ ok }}</div> }
<section class="card"><div style="display:flex;justify-content:space-between;font-size:14px"><b>Avancement</b><span>{{ d.countedProducts }} / {{ d.totalProducts }} produits comptés</span></div>
<div style="height:10px;border-radius:99px;background:#E6E8F2"><div style="height:10px;border-radius:99px;background:linear-gradient(90deg,#14B8A6,#4F46E5)" [style.width.%]="d.progress"></div></div></section>
@if (d.aiHint) { <section class="aiBox"><div style="display:flex;justify-content:space-between"><b>Aide de l’IA</b><span class="ai">IA</span></div><span style="font-size:14px;line-height:1.6;color:#334155">{{ d.aiHint }}</span></section> }
<section class="card"><div class="scroll"><table class="tb" style="min-width:560px">
<thead><tr><th>PRODUIT</th><th>THÉORIQUE</th><th>COMPTÉ</th><th>ÉCART</th></tr></thead>
<tbody>@for (l of d.lines; track l.id) {
<tr><td><strong>{{ l.name }}</strong><br><span class="muted">{{ l.ref }}</span></td><td>{{ l.theoretical | num }}</td>
<td>@if (d.status === 'EN_COURS') { <input class="inp" style="min-height:38px;width:100px" type="number" min="0" [(ngModel)]="counts[l.id]" [name]="'c' + l.id"> } @else { {{ l.counted | num }} }</td>
<td [style.color]="gap(l.id, l.theoretical, l.counted) ? '#991B1B' : '#0F766E'" style="font-weight:700">{{ gapText(l.id, l.theoretical, l.counted) }}</td></tr>
}</tbody></table></div></section>
}`
})
export class Inventaires {
  private api = inject(ApiService);
  private route = inject(ActivatedRoute);
  router = inject(Router);
  auth = inject(AuthService);
  list: InventoryRow[] = []; sites: Site[] = []; d: InventoryDetail | null = null; newSite: number | null = null;
  counts: Record<number, number | null> = {}; error = ''; ok = '';
  constructor() {
    this.route.paramMap.subscribe((p) => { this.ok = ''; this.error = ''; const id = p.get('id'); id ? this.open(+id) : this.loadList(); });
    this.api.sites().then((s) => { this.sites = s; this.newSite = this.auth.user()?.siteId ?? null; }).catch(() => undefined);
  }
  async loadList() { this.d = null; try { this.list = await this.api.inventories(); } catch (e) { this.error = errorMessage(e); } }
  private set(d: InventoryDetail) { this.d = d; this.counts = {}; for (const l of d.lines) this.counts[l.id] = l.counted; }
  async open(id: number) { try { this.set(await this.api.inventory(id)); } catch (e) { this.error = errorMessage(e); } }
  async create() { try { const d = await this.api.createInventory(this.newSite!); await this.router.navigateByUrl('/inventaires/' + d.id); } catch (e) { this.error = errorMessage(e); } }
  private val(id: number) { const v = this.counts[id]; return v === null || v === undefined || (v as unknown) === '' ? null : Number(v); }
  gap(id: number, th: number, counted: number | null) { const c = this.d?.status === 'EN_COURS' ? this.val(id) : counted; return c !== null && c !== th; }
  gapText(id: number, th: number, counted: number | null) {
    const c = this.d?.status === 'EN_COURS' ? this.val(id) : counted;
    return c === null ? '—' : c - th === 0 ? '0' : (c - th > 0 ? '+' : '') + (c - th);
  }
  async saveCounts() {
    try { this.set(await this.api.saveCounts(this.d!.id, this.d!.lines.map((l) => ({ lineId: l.id, counted: this.val(l.id) })))); this.ok = 'Saisie enregistrée.'; this.error = ''; } catch (e) { this.error = errorMessage(e); }
  }
  async close() {
    try { await this.saveCounts(); this.set(await this.api.validateInventory(this.d!.id)); this.ok = 'Inventaire clôturé : le stock a été ajusté.'; } catch (e) { this.error = errorMessage(e); }
  }
}
