import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Dashboard as Dash, Suggestion } from '../core/models';
import { FORMAT_PIPES, TONE } from '../core/format';
import { toItem } from './reappro';

const ICONS = [
  { d: 'M3 7l9-4 9 4-9 4-9-4zm0 5l9 4 9-4M3 17l9 4 9-4', ink: '#4338CA', tint: '#EEF2FF' },
  { d: 'M12 2v20M17 6H9.5a3.5 3.5 0 000 7h5a3.5 3.5 0 010 7H6', ink: '#0F766E', tint: '#CCFBF1' },
  { d: 'M12 9v4m0 4h.01M10.3 3.9L2.4 18a2 2 0 001.7 3h15.8a2 2 0 001.7-3L13.7 3.9a2 2 0 00-3.4 0z', ink: '#B45309', tint: '#FEF3C7' },
  { d: 'M9 11l3 3L22 4M21 12v7a2 2 0 01-2 2H5a2 2 0 01-2-2V5a2 2 0 012-2h11', ink: '#075985', tint: '#E0F2FE' }
];
const W = 640, H = 260, PAD = 36;

@Component({
  selector: 'app-dashboard',
  imports: [...FORMAT_PIPES],
  template: `
<div class="head" style="gap:12px">
  <input class="inp" style="flex:1 1 260px;max-width:420px;width:auto" placeholder="Rechercher un produit, une référence…" (keyup.enter)="search($event)">
  <div style="display:flex;align-items:center;gap:12px"><span class="av">{{ auth.initials() }}</span><div style="display:flex;flex-direction:column;line-height:1.2"><b style="font-size:14px">Bonjour {{ auth.user()?.fullName?.split(' ')?.[0] }}</b><span class="muted">{{ auth.isAdmin() ? 'Administrateur' : 'Magasinier' }}</span></div></div>
</div>
<div class="head"><h1 class="t">Tableau de bord</h1><span class="muted">Données de démonstration</span></div>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (d) {
<section class="kpis">@for (k of d.kpis; track k.label; let i = $index) {
<div class="kpi" style="flex-direction:row;align-items:center;gap:14px"><span class="ic" [style.background]="ic(i).tint"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" [attr.stroke]="ic(i).ink" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path [attr.d]="ic(i).d"/></svg></span>
<div style="display:flex;flex-direction:column;gap:2px"><span>{{ k.label }}</span><b style="font-size:26px">{{ k.value }}</b><span class="muted">{{ k.note }}</span></div></div> }</section>
<section class="card" style="gap:16px">
<div style="display:flex;flex-wrap:wrap;gap:10px;justify-content:space-between;align-items:center"><h2 class="s">Évolution et prévision</h2>
<div style="display:flex;gap:6px">@for (t of tabs; track t.k) { <button type="button" class="tab" [class.on]="tab === t.k" (click)="tab = t.k">{{ t.l }}</button> }</div></div>
<svg [attr.viewBox]="'0 0 ' + W + ' ' + H" style="width:100%;height:auto" role="img" aria-label="Graphique">
@for (g of grid(); track g.y) { <line [attr.x1]="PAD" [attr.x2]="W - 10" [attr.y1]="g.y" [attr.y2]="g.y" stroke="#E6E8F2"/><text x="4" [attr.y]="g.y + 4" font-size="10" fill="#94A3B8">{{ g.t }}</text> }
@for (l of xLabels(); track l.x) { <text [attr.x]="l.x" [attr.y]="H - 8" font-size="10" fill="#94A3B8" text-anchor="middle">{{ l.t }}</text> }
<path [attr.d]="path(real())" fill="none" stroke="#4F46E5" stroke-width="3" stroke-linejoin="round"/>
<path [attr.d]="path(fore())" fill="none" stroke="#14B8A6" stroke-width="3" stroke-dasharray="6 5" stroke-linejoin="round"/></svg>
<div style="display:flex;gap:18px;font-size:12px;color:#475569"><span><i class="lg" style="background:#4F46E5"></i>{{ tab === 'sales' ? 'Ventes réelles' : tab === 'buy' ? 'Achats' : 'Stock réel' }}</span>@if (tab !== 'buy') { <span><i class="lg" style="background:#14B8A6"></i>Prévision de l’IA</span> }</div>
<div class="row" style="gap:12px"><div class="stat"><span>Entrées du mois</span><b style="color:#0F766E">+{{ d.inMonth | num }}</b></div><div class="stat"><span>Sorties du mois</span><b style="color:#991B1B">−{{ d.outMonth | num }}</b></div><div class="stat"><span>Rotation du stock</span><b>{{ d.rotation | num }} ×</b></div></div>
</section>
<div class="row">
<section class="card" style="flex:1 1 380px;min-width:0"><div style="display:flex;justify-content:space-between;align-items:center"><h2 class="s">Recommandations de l’IA</h2><span class="ai">IA</span></div>
@if (ok) { <div class="msg s">{{ ok }}</div> }
@for (r of d.recommendations; track $index) {
<div style="border:1px solid #E6E8F2;border-radius:14px;padding:14px;display:flex;flex-direction:column;gap:8px">
<b style="font-size:14px">{{ r.kind === 'TRANSFERT' ? 'Transférer ' : 'Commander ' }}{{ r.quantity | num }} × {{ r.name }}</b><span style="font-size:13px;line-height:1.5;color:#475569">{{ r.reason }}</span>
<div style="display:flex;gap:8px"><button type="button" class="btn sm" (click)="validate(r)">Valider</button><button type="button" class="btn o sm" (click)="ignore(r)">Ignorer</button></div></div>
} @empty { <span class="muted">Aucune recommandation pour le moment.</span> }</section>
<section class="card" style="flex:1.4 1 460px;min-width:0"><h2 class="s">Produits à surveiller</h2><div class="scroll"><table class="tb" style="min-width:420px;font-size:13px">
<thead><tr><th>PRODUIT</th><th>SITE</th><th>STOCK</th><th>MIN</th><th>STATUT</th></tr></thead>
<tbody>@for (w of d.lowRows; track $index) { <tr><td><strong>{{ w.name }}</strong></td><td style="color:#475569">{{ w.site }}</td><td>{{ w.qty | num }}</td><td>{{ w.min | num }}</td><td><span class="pill" [style.background]="tone(w.status).bg" [style.color]="tone(w.status).fg">{{ w.status }}</span></td></tr> }</tbody></table></div></section>
</div>}`,
  styles: `.av{width:40px;height:40px;border-radius:50%;background:#4F46E5;color:#fff;display:flex;align-items:center;justify-content:center;font-size:14px;font-weight:700}
.ic{width:46px;height:46px;border-radius:14px;display:flex;align-items:center;justify-content:center;flex:none}
.tab{border:0;background:#F4F6FB;color:#475569;border-radius:999px;padding:7px 14px;font-size:13px;font-weight:700;cursor:pointer}.tab.on{background:#EEF2FF;color:#4338CA}
.lg{display:inline-block;width:18px;height:4px;border-radius:2px;margin-right:6px;vertical-align:middle}
.stat{flex:1 1 150px;background:#F4F6FB;border-radius:14px;padding:14px;display:flex;flex-direction:column;gap:4px}.stat span{font-size:12px;color:#64748B}.stat b{font-size:20px}`
})
export class Dashboard {
  private api = inject(ApiService);
  private router = inject(Router);
  auth = inject(AuthService);
  W = W; H = H; PAD = PAD;
  d: Dash | null = null; error = ''; ok = ''; tab: 'stock' | 'buy' | 'sales' = 'stock';
  tabs = [{ k: 'stock', l: 'Stock' }, { k: 'buy', l: 'Achats' }, { k: 'sales', l: 'Ventes' }] as const;
  constructor() { this.load(); }
  async load() { try { this.d = await this.api.dashboard(); } catch (e) { this.error = errorMessage(e); } }
  ic(i: number) { return ICONS[i % ICONS.length]; }
  tone(s: string) { return /rupture/i.test(s) ? TONE.bad : /bas/i.test(s) ? TONE.warn : TONE.sky; }
  search(e: Event) { const q = (e.target as HTMLInputElement).value; this.router.navigate(['/produits'], { queryParams: { q } }); }
  real() { const c = this.d!.chart; return this.tab === 'stock' ? c.stock : this.tab === 'buy' ? c.purchases : c.sales; }
  fore() { const c = this.d!.chart; return this.tab === 'stock' ? c.stockForecast : this.tab === 'buy' ? [] : c.salesForecast; }
  private max() { return Math.max(1, ...[...this.real(), ...this.fore()].map((v) => v ?? 0)) * 1.1; }
  private x(i: number) { const n = Math.max(1, this.d!.chart.labels.length - 1); return PAD + (i * (W - PAD - 10)) / n; }
  private y(v: number) { return H - 28 - (v / this.max()) * (H - 48); }
  path(vals: (number | null)[]) {
    let s = '', pen = false;
    vals.forEach((v, i) => { if (v === null || v === undefined) { pen = false; return; } s += (pen ? 'L' : 'M') + this.x(i).toFixed(1) + ' ' + this.y(v).toFixed(1) + ' '; pen = true; });
    return s;
  }
  grid() { const m = this.max(); return [0, 1, 2, 3].map((i) => ({ y: this.y((m * i) / 3), t: Math.round((m * i) / 3).toLocaleString('fr-FR') })); }
  xLabels() { return this.d!.chart.labels.map((t, i) => ({ t, x: this.x(i) })).filter((_, i) => i % 2 === 0); }
  async validate(r: Suggestion) { try { this.ok = (await this.api.validateActions([toItem(r)])).message; await this.load(); } catch (e) { this.error = errorMessage(e); } }
  async ignore(r: Suggestion) { try { await this.api.ignoreActions([toItem(r)]); await this.load(); } catch (e) { this.error = errorMessage(e); } }
}
