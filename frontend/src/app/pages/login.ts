import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { errorMessage } from '../core/api.service';

@Component({
  selector: 'app-login',
  imports: [FormsModule],
  template: `
<div class="root">
  <section class="left">
    <div style="display:flex;align-items:center;gap:12px">
      <svg width="48" height="48" viewBox="0 0 132 132" aria-hidden="true"><path d="M66 82 L116 107 L66 132 L16 107 Z" fill="#fff" opacity="0.45"/><path d="M66 58 L116 83 L66 108 L16 83 Z" fill="#fff" opacity="0.75"/><path d="M66 34 L116 59 L66 84 L16 59 Z" fill="#fff"/><circle cx="66" cy="59" r="7" fill="#4F46E5"/><circle cx="112" cy="22" r="9" fill="#F59E0B"/></svg>
      <span style="font-size:30px;font-weight:800;letter-spacing:-.5px">Stokaï</span>
    </div>
    <div style="display:flex;flex-direction:column;gap:20px;max-width:520px">
      <h2 style="margin:0;font-size:44px;line-height:1.12;font-weight:800;letter-spacing:-1px">Votre stock sous contrôle, avant la rupture.</h2>
      <p style="margin:0;font-size:16px;line-height:1.65;opacity:.92">Suivez vos produits sur tous vos sites et laissez l’assistant vous dire quoi commander, quand et en quelle quantité.</p>
    </div>
    <div style="display:flex;flex-wrap:wrap;gap:10px">
      <span class="chip">Multi-sites</span><span class="chip">Prévision de la demande</span><span class="chip">Assistant en français</span>
    </div>
  </section>
  <section class="right">
    <form (ngSubmit)="submit()">
      <div style="display:flex;flex-direction:column;gap:6px"><h1 style="margin:0;font-size:26px;font-weight:800;letter-spacing:-.5px">Connexion</h1><span style="font-size:14px;color:#475569">Entrez vos identifiants pour continuer.</span></div>
      @if (error) { <div class="msg e">{{ error }}</div> }
      <label class="lbl">Adresse e-mail<input class="inp" style="min-height:48px" type="email" name="email" [(ngModel)]="email" placeholder="nom@entreprise.tn" required autocomplete="username"></label>
      <label class="lbl">Mot de passe<input class="inp" style="min-height:48px" type="password" name="password" [(ngModel)]="password" placeholder="••••••••" required autocomplete="current-password"></label>
      <div style="display:flex;align-items:center;justify-content:space-between;font-size:13px">
        <label style="display:flex;align-items:center;gap:8px;color:#475569"><input type="checkbox" name="remember" [(ngModel)]="remember" style="width:18px;height:18px"> Se souvenir de moi</label>
        <a href="mailto:admin@entreprise.tn" style="color:#4338CA;font-weight:600;text-decoration:none">Mot de passe oublié ?</a>
      </div>
      <button type="submit" class="btn g" style="min-height:50px;border-radius:14px;font-size:15px" [disabled]="busy">{{ busy ? 'Connexion…' : 'Se connecter' }}</button>
      <span style="font-size:12px;color:#64748B;text-align:center">Deux rôles : administrateur et magasinier</span>
    </form>
  </section>
</div>`,
  styles: `
.root{min-height:100vh;display:flex;flex-wrap:wrap;background:#fff}
.left{flex:1 1 480px;min-width:0;background:linear-gradient(145deg,#14B8A6 0%,#4F46E5 70%,#1E1B4B 100%);color:#fff;padding:64px;display:flex;flex-direction:column;justify-content:space-between;gap:48px}
.chip{font-size:13px;font-weight:600;padding:9px 14px;border-radius:999px;background:rgba(255,255,255,.18)}
.right{flex:1 1 480px;min-width:0;display:flex;align-items:center;justify-content:center;padding:48px 32px;background:#F4F6FB}
form{width:100%;max-width:420px;background:#fff;border:1px solid #E6E8F2;border-radius:24px;padding:40px;display:flex;flex-direction:column;gap:20px}
`
})
export class Login {
  private auth = inject(AuthService);
  private router = inject(Router);
  email = ''; password = ''; remember = true; error = ''; busy = false;

  async submit() {
    this.error = ''; this.busy = true;
    try {
      await this.auth.login(this.email.trim(), this.password, this.remember);
      await this.router.navigateByUrl('/tableau-de-bord');
    } catch (e) { this.error = errorMessage(e); }
    finally { this.busy = false; }
  }
}
