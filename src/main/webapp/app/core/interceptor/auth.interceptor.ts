import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';

import { serverApiUrl } from 'app/config';
import { StateStorageService } from 'app/core/auth';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const stateStorageService = inject(StateStorageService);

  if (!req.url || (req.url.startsWith('http') && !(serverApiUrl && req.url.startsWith(serverApiUrl)))) {
    return next(req);
  }

  // Se connecter ne demande aucun droit, et le serveur refuse tout appel qui porte un jeton périmé
  // ou celui d'un compte fermé : l'y joindre empêcherait de se reconnecter.
  if (req.method === 'POST' && req.url.endsWith('api/authenticate')) {
    return next(req);
  }

  const token = stateStorageService.getAuthenticationToken();
  if (token) {
    req = req.clone({
      setHeaders: {
        Authorization: `Bearer ${token}`,
      },
    });
  }
  return next(req);
};
