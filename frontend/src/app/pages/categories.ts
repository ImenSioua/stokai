import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { Category, CategoryForm } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-categories',
  imports: [FormsModule, ...FORMAT_PIPES],
  template: `
<div class="head"><h1 class="t">Catégories</h1><button type="button" class="btn" (click)="open(null)">+ Nouvelle catégorie</button></div>
@if (error) { <div class="msg e">{{ error }}</div> }
<section class="card"><div class="scroll"><table class="tb" style="min-width:520px">
<thead><tr><th>NOM</th><th>DESCRIPTION</th><th>SEUIL PAR DÉFAUT</th><th>PRODUITS</th><th></th></tr></thead>
<tbody>@for (c of rows; track c.id) {
<tr><td><strong>{{ c.name }}</strong></td><td style="color:#475569">{{ c.description }}</td><td>{{ c.defaultMin | num }}</td><td>{{ c.productCount | num }}</td>
<td><button type="button" class="btn o sm" (click)="open(c)">Modifier</button></td></tr>
}</tbody></table></div></section>
@if (form) {
<div class="modal"><form (ngSubmit)="save()">
<h2 class="s">{{ editId ? 'Modifier la catégorie' : 'Nouvelle catégorie' }}</h2>
<label class="lbl">Nom<input class="inp" name="name" [(ngModel)]="form.name" required></label>
<label class="lbl">Description<input class="inp" name="d" [(ngModel)]="form.description"></label>
<label class="lbl">Seuil minimum par défaut<input class="inp" type="number" min="0" name="m" [(ngModel)]="form.defaultMin"></label>
@if (modalError) { <div class="msg e">{{ modalError }}</div> }
<div style="display:flex;gap:10px"><button type="submit" class="btn">Enregistrer</button><button type="button" class="btn o" (click)="form = null">Annuler</button></div>
</form></div>}`
})
export class Categories {
  private api = inject(ApiService);
  rows: Category[] = []; form: CategoryForm | null = null; editId: number | null = null; error = ''; modalError = '';
  constructor() { this.load(); }
  async load() { try { this.rows = await this.api.categories(); } catch (e) { this.error = errorMessage(e); } }
  open(c: Category | null) {
    this.editId = c?.id ?? null; this.modalError = '';
    this.form = c ? { name: c.name, description: c.description, defaultMin: c.defaultMin } : { name: '', description: '', defaultMin: 10 };
  }
  async save() {
    try { await this.api.saveCategory(this.editId, this.form!); this.form = null; await this.load(); } catch (e) { this.modalError = errorMessage(e); }
  }
}
