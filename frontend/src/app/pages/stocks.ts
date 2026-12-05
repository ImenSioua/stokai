import { Component, inject } from '@angular/core';
import { ApiService, errorMessage } from '../core/api.service';
import { StockOverview } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-stocks',
  imports: [...FORMAT_PIPES],
  template: `
<h1 class="t">Stocks par site</h1>
@if (error) { <div class="msg e">{{ error }}</div> }
@if (data) {
<section class="kpis">@for (s of data.sites; track s.id) {
<div class="kpi"><span>{{ s.name }}</span><b style="color:#4338CA">{{ s.value | dt }}</b><span class="muted">{{ s.references | num }} références</span></div>
}</section>
<section class="card"><h2 class="s">Quantités par produit et par site</h2>
<div class="scroll"><table class="tb" style="min-width:720px">
<thead><tr><th>PRODUIT</th>@for (s of data.sites; track s.id) { <th>{{ s.name.toUpperCase() }}</th> }<th>TOTAL</th><th>RÉSERVÉ</th><th>DISPONIBLE</th></tr></thead>
<tbody>@for (r of data.rows; track r.productId) {
<tr><td><strong>{{ r.name }}</strong><br><span class="muted">{{ r.ref }}</span></td>
@for (q of r.perSite; track q.siteId) { <td [style.color]="q.low ? '#991B1B' : ''" [style.font-weight]="q.low ? 700 : 400">{{ q.quantity | num }}</td> }
<td><strong>{{ r.total | num }}</strong></td><td style="color:#475569">{{ r.reserved | num }}</td><td>{{ r.available | num }}</td></tr>
}</tbody></table></div></section>}`
})
export class Stocks {
  private api = inject(ApiService);
  data: StockOverview | null = null; error = '';
  constructor() { this.api.stocks().then((d) => (this.data = d)).catch((e) => (this.error = errorMessage(e))); }
}
