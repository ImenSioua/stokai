import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { tap } from 'rxjs';
import { AuthService } from './auth.service';

/** Ajoute le jeton JWT à chaque appel ; si le jeton est refusé (401), on retourne à la connexion. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.token;
  const authReq = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
  return next(authReq).pipe(
    tap({
      error: (e) => {
        if (e?.status === 401 && !req.url.includes('/auth/login')) auth.logout();
      },
    }),
  );
};
