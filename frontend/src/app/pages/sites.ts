import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { Site, SiteForm } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-sites',
  imports: [FormsModule, ...FORMAT_PIPES],
  template: `
<div class="head"><h1 class="t">Sites de stockage</h1><button type="button" class="btn" (click)="open(null)">+ Nouveau site</button></div>
@if (error) { <div class="msg e">{{ error }}</div> }
<section class="card"><div class="scroll"><table class="tb" style="min-width:640px">
<thead><tr><th>CODE</th><th>NOM</th><th>TYPE</th><th>VILLE</th><th>EMPLACEMENTS</th><th>RÉFÉRENCES</th><th>VALEUR</th><th></th></tr></thead>
<tbody>@for (s of rows; track s.id) {
<tr><td style="color:#475569">{{ s.code }}</td><td><strong>{{ s.name }}</strong></td><td><span class="pill info">{{ s.type }}</span></td><td style="color:#475569">{{ s.city }}</td><td>{{ s.locations | num }}</td><td>{{ s.references | num }}</td><td>{{ s.stockValue | dt }}</td>
<td><button type="button" class="btn o sm" (click)="open(s)">Modifier</button></td></tr>
}</tbody></table></div></section>
@if (form) {
<div class="modal"><form (ngSubmit)="save()">
<h2 class="s">{{ editId ? 'Modifier le site' : 'Nouveau site' }}</h2>
<label class="lbl">Code<input class="inp" name="code" [(ngModel)]="form.code" required></label>
<label class="lbl">Nom<input class="inp" name="name" [(ngModel)]="form.name" required></label>
<label class="lbl">Type<select class="inp" name="type" [(ngModel)]="form.type"><option>Entrepôt</option><option>Dépôt</option><option>Magasin</option></select></label>
<label class="lbl">Ville<input class="inp" name="city" [(ngModel)]="form.city"></label>
<label class="lbl">Emplacements<input class="inp" type="number" min="0" name="loc" [(ngModel)]="form.locations"></label>
@if (modalError) { <div class="msg e">{{ modalError }}</div> }
<div style="display:flex;gap:10px"><button type="submit" class="btn">Enregistrer</button><button type="button" class="btn o" (click)="form = null">Annuler</button></div>
</form></div>}`
})
export class Sites {
  private api = inject(ApiService);
  rows: Site[] = []; form: SiteForm | null = null; editId: number | null = null; error = ''; modalError = '';
  constructor() { this.load(); }
  async load() { try { this.rows = await this.api.sites(); } catch (e) { this.error = errorMessage(e); } }
  open(s: Site | null) {
    this.editId = s?.id ?? null; this.modalError = '';
    this.form = s ? { code: s.code, name: s.name, type: s.type, city: s.city, locations: s.locations } : { code: '', name: '', type: 'Entrepôt', city: '', locations: 0 };
  }
  async save() {
    try { await this.api.saveSite(this.editId, this.form!); this.form = null; await this.load(); } catch (e) { this.modalError = errorMessage(e); }
  }
}
