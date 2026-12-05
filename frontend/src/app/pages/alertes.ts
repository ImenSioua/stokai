import { Component, inject } from '@angular/core';
import { Router } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { Alert, AlertsView } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-alertes',
  imports: [...FORMAT_PIPES],
  template: `
<h1 class="t">Alertes</h1>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (v) {
<div style="display:flex;flex-wrap:wrap;gap:8px">@for (t of tabs(); track t.k) {
<button type="button" class="btn sm" [class.o]="tab !== t.k" (click)="tab = t.k">{{ t.l }} ({{ t.n }})</button> }</div>
<section style="display:flex;flex-direction:column;gap:12px">
@for (a of shown(); track a.id) {
<div class="card" style="flex-direction:row;align-items:center;gap:16px;padding:18px 20px;flex-wrap:wrap">
<span class="dot" [style.background]="col(a)"></span>
<div style="flex:1 1 260px;display:flex;flex-direction:column;gap:4px"><div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap"><strong style="font-size:15px">{{ a.title }}</strong><span class="pill" [class]="'pill ' + tone(a)">{{ a.kindLabel }}</span></div>
<span style="font-size:13px;color:#475569;line-height:1.5">{{ a.description }}</span></div>
<span class="muted">{{ a.at | ago }}</span>
<button type="button" class="btn o sm" (click)="router.navigateByUrl(a.actionRoute)">{{ a.actionLabel }}</button></div>
} @empty { <div class="card" style="text-align:center;color:#64748B">Aucune alerte. Tout va bien 🎉</div> }
</section>}`,
  styles: `.dot{width:12px;height:12px;border-radius:50%;flex:none}`
})
export class Alertes {
  private api = inject(ApiService);
  router = inject(Router);
  v: AlertsView | null = null; tab = 'ALL'; error = '';
  constructor() { this.api.alerts().then((v) => (this.v = v)).catch((e) => (this.error = errorMessage(e))); }
  tabs() { const v = this.v!; return [{ k: 'ALL', l: 'Toutes', n: v.total }, { k: 'SEUIL', l: 'Seuil minimum', n: v.threshold }, { k: 'NEGATIF', l: 'Stock négatif', n: v.negative }, { k: 'IA', l: 'IA', n: v.ai }]; }
  shown(): Alert[] {
    const items = this.v!.items;
    return this.tab === 'ALL' ? items : this.tab === 'IA' ? items.filter((a) => a.kind.startsWith('IA')) : items.filter((a) => a.kind === this.tab);
  }
  col(a: Alert) { return a.severity === 'RED' ? '#EF4444' : a.severity === 'AMBER' ? '#F59E0B' : '#4F46E5'; }
  tone(a: Alert) { return a.severity === 'RED' ? 'bad' : a.severity === 'AMBER' ? 'warn' : 'info'; }
}
