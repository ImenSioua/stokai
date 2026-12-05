import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { Supplier, SupplierForm } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-fournisseurs',
  imports: [FormsModule, ...FORMAT_PIPES],
  template: `
<div class="head"><h1 class="t">Fournisseurs</h1><button type="button" class="btn" (click)="open(null)">+ Nouveau fournisseur</button></div>
@if (error) { <div class="msg e">{{ error }}</div> }
<section class="card"><div class="scroll"><table class="tb" style="min-width:640px">
<thead><tr><th>NOM</th><th>CONTACT</th><th>TÉLÉPHONE</th><th>DÉLAI</th><th>PONCTUALITÉ</th><th>COMMANDES</th><th></th></tr></thead>
<tbody>@for (s of rows; track s.id) {
<tr><td><strong>{{ s.name }}</strong></td><td style="color:#475569">{{ s.email }}</td><td style="color:#475569">{{ s.phone }}</td><td>{{ s.leadTimeDays }} jours</td>
<td><span class="pill" [class]="s.punctuality >= 90 ? 'pill ok' : s.punctuality >= 80 ? 'pill warn' : 'pill bad'">{{ s.punctuality | num }} %</span></td><td>{{ s.orderCount | num }}</td>
<td><button type="button" class="btn o sm" (click)="open(s)">Modifier</button></td></tr>
}</tbody></table></div></section>
@if (form) {
<div class="modal"><form (ngSubmit)="save()">
<h2 class="s">{{ editId ? 'Modifier le fournisseur' : 'Nouveau fournisseur' }}</h2>
<label class="lbl">Nom<input class="inp" name="name" [(ngModel)]="form.name" required></label>
<label class="lbl">Contact (e-mail)<input class="inp" name="email" [(ngModel)]="form.email"></label>
<label class="lbl">Téléphone<input class="inp" name="phone" [(ngModel)]="form.phone"></label>
<label class="lbl">Délai de livraison (jours)<input class="inp" type="number" min="0" name="lead" [(ngModel)]="form.leadTimeDays" required></label>
@if (modalError) { <div class="msg e">{{ modalError }}</div> }
<div style="display:flex;gap:10px"><button type="submit" class="btn">Enregistrer</button><button type="button" class="btn o" (click)="form = null">Annuler</button></div>
</form></div>}`
})
export class Fournisseurs {
  private api = inject(ApiService);
  rows: Supplier[] = []; form: SupplierForm | null = null; editId: number | null = null; error = ''; modalError = '';
  constructor() { this.load(); }
  async load() { try { this.rows = await this.api.suppliers(); } catch (e) { this.error = errorMessage(e); } }
  open(s: Supplier | null) {
    this.editId = s?.id ?? null; this.modalError = '';
    this.form = s ? { name: s.name, email: s.email, phone: s.phone, leadTimeDays: s.leadTimeDays } : { name: '', email: '', phone: '', leadTimeDays: 7 };
  }
  async save() {
    try { await this.api.saveSupplier(this.editId, this.form!); this.form = null; await this.load(); } catch (e) { this.modalError = errorMessage(e); }
  }
}
