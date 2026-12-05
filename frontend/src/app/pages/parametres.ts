import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';

@Component({
  selector: 'app-parametres',
  imports: [FormsModule],
  template: `
<h1 class="t">Profil et paramètres</h1>
<div class="row">
<div style="flex:1 1 420px;min-width:0;display:flex;flex-direction:column;gap:16px">
  <form class="card" style="gap:16px" (ngSubmit)="saveProfile()">
    <div style="display:flex;align-items:center;gap:14px"><span class="big">{{ auth.initials() }}</span><div style="display:flex;flex-direction:column"><strong style="font-size:16px">{{ auth.user()?.fullName }}</strong><span style="font-size:13px;color:#64748B">Rôle : {{ auth.isAdmin() ? 'administrateur' : 'magasinier' }}</span></div></div>
    <label class="lbl">Nom complet<input class="inp" name="n" [(ngModel)]="name" required></label>
    <label class="lbl">Adresse e-mail<input class="inp" type="email" name="e" [(ngModel)]="email" required></label>
    @if (profMsg) { <div class="msg" [class]="profOk ? 'msg s' : 'msg e'">{{ profMsg }}</div> }
    <button type="submit" class="btn" style="align-self:flex-start">Enregistrer le profil</button>
  </form>
  <form class="card" style="gap:16px" (ngSubmit)="changePwd()">
    <h2 class="s">Mot de passe</h2>
    <label class="lbl">Mot de passe actuel<input class="inp" type="password" name="c" [(ngModel)]="cur" placeholder="••••••••" required></label>
    <label class="lbl">Nouveau mot de passe<input class="inp" type="password" name="x" [(ngModel)]="next" placeholder="••••••••" required minlength="6"></label>
    @if (pwdMsg) { <div class="msg" [class]="pwdOk ? 'msg s' : 'msg e'">{{ pwdMsg }}</div> }
    <button type="submit" class="btn o" style="align-self:flex-start">Changer le mot de passe</button>
  </form>
</div>
<div style="flex:1 1 420px;min-width:0;display:flex;flex-direction:column;gap:16px">
  <div class="card">
    <h2 class="s">Notifications</h2>
    <label class="ck"><input type="checkbox" [(ngModel)]="n1" name="n1">Alertes de seuil minimum</label>
    <label class="ck"><input type="checkbox" [(ngModel)]="n2" name="n2">Ruptures prévues par l’IA</label>
    <label class="ck"><input type="checkbox" [(ngModel)]="n3" name="n3">Résumé quotidien par e-mail</label>
  </div>
  <div class="aiBox">
    <div style="display:flex;align-items:center;justify-content:space-between"><h2 class="s">Réglages de l’IA</h2><span class="ai">IA</span></div>
    <label class="lbl">Période d’historique utilisée pour la prévision
      <select class="inp" [(ngModel)]="weeks" name="w" [disabled]="!auth.isAdmin()" (change)="saveAi()"><option [ngValue]="8">8 dernières semaines</option><option [ngValue]="12">12 dernières semaines</option></select></label>
    <label class="lbl">Marge de sécurité
      <select class="inp" [(ngModel)]="margin" name="m" [disabled]="!auth.isAdmin()" (change)="saveAi()"><option [ngValue]="10">10 %</option><option [ngValue]="20">20 %</option></select></label>
    <label class="ck"><input type="checkbox" checked disabled>Validation humaine obligatoire (toujours active)</label>
    <span class="muted">Assistant : {{ llm }}</span>
    @if (aiMsg) { <div class="msg" [class]="aiOk ? 'msg s' : 'msg e'">{{ aiMsg }}</div> }
    @if (!auth.isAdmin()) { <span class="muted">Seul l’administrateur peut modifier ces réglages.</span> }
  </div>
</div></div>`,
  styles: `.big{width:56px;height:56px;border-radius:50%;background:#4F46E5;color:#fff;display:flex;align-items:center;justify-content:center;font-size:18px;font-weight:700}
.ck{display:flex;align-items:center;gap:12px;font-size:14px;min-height:44px}.ck input{width:20px;height:20px}`
})
export class Parametres {
  private api = inject(ApiService);
  auth = inject(AuthService);
  name = this.auth.user()?.fullName ?? ''; email = this.auth.user()?.email ?? '';
  cur = ''; next = ''; profMsg = ''; profOk = false; pwdMsg = ''; pwdOk = false; aiMsg = ''; aiOk = false;
  n1 = true; n2 = true; n3 = false; weeks = 8; margin = 10; llm = '';
  constructor() {
    this.api.settings().then((s) => {
      this.weeks = s.historyWeeks; this.margin = s.safetyMarginPct;
      this.llm = s.llmConfigured ? 'Groq (' + s.llmModel + ')' : 'mode local (aucune clé configurée)';
    }).catch(() => undefined);
  }
  async saveProfile() {
    try { this.auth.setUser(await this.api.saveProfile(this.name, this.email)); this.profMsg = 'Profil enregistré.'; this.profOk = true; }
    catch (e) { this.profMsg = errorMessage(e); this.profOk = false; }
  }
  async changePwd() {
    try { await this.api.changePassword(this.cur, this.next); this.pwdMsg = 'Mot de passe modifié.'; this.pwdOk = true; this.cur = ''; this.next = ''; }
    catch (e) { this.pwdMsg = errorMessage(e); this.pwdOk = false; }
  }
  async saveAi() {
    try { await this.api.saveSettings(this.weeks, this.margin); this.aiMsg = 'Réglages enregistrés.'; this.aiOk = true; }
    catch (e) { this.aiMsg = errorMessage(e); this.aiOk = false; }
  }
}
