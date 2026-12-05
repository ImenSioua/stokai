import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { ApiService } from './api.service';
import { User } from './models';

const TOKEN_KEY = 'stokai.token';
const USER_KEY = 'stokai.user';

/** Garde le jeton JWT et l'utilisateur connecté (dans le navigateur). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private api = inject(ApiService);
  private router = inject(Router);

  readonly user = signal<User | null>(this.readUser());
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');
  readonly initials = computed(() =>
    (this.user()?.fullName ?? '?').split(' ').filter(Boolean).slice(0, 2).map((p) => p[0]).join('').toUpperCase());

  get token(): string | null {
    try { return localStorage.getItem(TOKEN_KEY); } catch { return null; }
  }

  async login(email: string, password: string, remember: boolean): Promise<void> {
    const res = await this.api.login(email, password);
    try {
      localStorage.setItem(TOKEN_KEY, res.token);
      if (remember) localStorage.setItem(USER_KEY, JSON.stringify(res.user));
    } catch { /* stockage indisponible : on continue sans */ }
    this.user.set(res.user);
  }

  setUser(u: User) {
    this.user.set(u);
    try { localStorage.setItem(USER_KEY, JSON.stringify(u)); } catch { /* ignoré */ }
  }

  logout(redirect = true) {
    try { localStorage.removeItem(TOKEN_KEY); localStorage.removeItem(USER_KEY); } catch { /* ignoré */ }
    this.user.set(null);
    if (redirect) this.router.navigateByUrl('/connexion');
  }

  private readUser(): User | null {
    try {
      const raw = localStorage.getItem(USER_KEY);
      return raw && localStorage.getItem(TOKEN_KEY) ? (JSON.parse(raw) as User) : null;
    } catch { return null; }
  }
}
