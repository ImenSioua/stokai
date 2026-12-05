import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { Site, User, UserForm } from '../core/models';

@Component({
  selector: 'app-utilisateurs',
  imports: [FormsModule],
  template: `
<div class="head"><h1 class="t">Utilisateurs et rôles</h1><button type="button" class="btn" (click)="open(null)">+ Nouvel utilisateur</button></div>
@if (error) { <div class="msg e">{{ error }}</div> }
<div class="row">
<section class="card" style="flex:2 1 520px;min-width:0"><div class="scroll"><table class="tb" style="min-width:560px">
<thead><tr><th>UTILISATEUR</th><th>E-MAIL</th><th>RÔLE</th><th>SITE</th><th>STATUT</th><th></th></tr></thead>
<tbody>@for (u of rows; track u.id) {
<tr><td><div style="display:flex;align-items:center;gap:10px"><span class="av" [style.background]="u.role === 'ADMIN' ? '#4F46E5' : '#14B8A6'">{{ ini(u.fullName) }}</span><strong>{{ u.fullName }}</strong></div></td>
<td style="color:#475569">{{ u.email }}</td>
<td><span class="pill" [class]="u.role === 'ADMIN' ? 'pill info' : 'pill ok'">{{ u.role === 'ADMIN' ? 'Administrateur' : 'Magasinier' }}</span></td>
<td style="color:#475569">{{ u.siteName || 'Tous les sites' }}</td>
<td style="font-size:13px;font-weight:700" [style.color]="u.active ? '#0F766E' : '#991B1B'">{{ u.active ? 'Actif' : 'Désactivé' }}</td>
<td><button type="button" class="btn o sm" (click)="open(u)">Modifier</button></td></tr>
}</tbody></table></div></section>
<aside class="card" style="flex:1 1 320px;min-width:0">
<h2 class="s">Droits par rôle</h2>
<div style="display:flex;flex-direction:column;gap:6px;border:1px solid #C7D2FE;background:#EEF2FF;border-radius:14px;padding:14px"><span style="font-size:14px;font-weight:800;color:#4338CA">Administrateur</span><span style="font-size:13px;line-height:1.55;color:#334155">Tout gérer : produits, sites, fournisseurs, utilisateurs. Valide les commandes. Voit la supervision de l’IA.</span></div>
<div style="display:flex;flex-direction:column;gap:6px;border:1px solid #99F6E4;background:#F0FDFA;border-radius:14px;padding:14px"><span style="font-size:14px;font-weight:800;color:#0F766E">Magasinier</span><span style="font-size:13px;line-height:1.55;color:#334155">Consulte les produits. Enregistre entrées, sorties, transferts et inventaires. Prépare et réceptionne les commandes.</span></div>
</aside></div>
@if (form) {
<div class="modal"><form (ngSubmit)="save()">
<h2 class="s">{{ editId ? "Modifier l'utilisateur" : 'Nouvel utilisateur' }}</h2>
<label class="lbl">Nom complet<input class="inp" name="n" [(ngModel)]="form.fullName" required></label>
<label class="lbl">Adresse e-mail<input class="inp" type="email" name="e" [(ngModel)]="form.email" required></label>
<label class="lbl">{{ editId ? 'Nouveau mot de passe (facultatif)' : 'Mot de passe' }}<input class="inp" type="password" name="p" [(ngModel)]="form.password" [required]="!editId"></label>
<label class="lbl">Rôle<select class="inp" name="r" [(ngModel)]="form.role"><option value="ADMIN">Administrateur</option><option value="MAGASINIER">Magasinier</option></select></label>
<label class="lbl">Site<select class="inp" name="s" [(ngModel)]="form.siteId"><option [ngValue]="null">Tous les sites</option>@for (s of sites; track s.id) { <option [ngValue]="s.id">{{ s.name }}</option> }</select></label>
@if (editId) { <label style="display:flex;align-items:center;gap:10px;font-size:14px"><input type="checkbox" name="a" [(ngModel)]="form.active" style="width:18px;height:18px"> Compte actif</label> }
@if (modalError) { <div class="msg e">{{ modalError }}</div> }
<div style="display:flex;gap:10px"><button type="submit" class="btn">Enregistrer</button><button type="button" class="btn o" (click)="form = null">Annuler</button></div>
</form></div>}`,
  styles: `.av{width:36px;height:36px;border-radius:50%;color:#fff;display:flex;align-items:center;justify-content:center;font-size:13px;font-weight:700}`
})
export class Utilisateurs {
  private api = inject(ApiService);
  rows: User[] = []; sites: Site[] = []; form: UserForm | null = null; editId: number | null = null; error = ''; modalError = '';
  constructor() { this.load(); }
  ini(n: string) { return n.split(' ').filter(Boolean).slice(0, 2).map((p) => p[0]).join('').toUpperCase(); }
  async load() { try { [this.rows, this.sites] = await Promise.all([this.api.users(), this.api.sites()]); } catch (e) { this.error = errorMessage(e); } }
  open(u: User | null) {
    this.editId = u?.id ?? null; this.modalError = '';
    this.form = u ? { fullName: u.fullName, email: u.email, password: '', role: u.role, siteId: u.siteId, active: u.active } : { fullName: '', email: '', password: '', role: 'MAGASINIER', siteId: null, active: true };
  }
  async save() {
    try { await this.api.saveUser(this.editId, this.form!); this.form = null; await this.load(); } catch (e) { this.modalError = errorMessage(e); }
  }
}
