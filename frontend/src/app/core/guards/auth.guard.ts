import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { APP_ROUTES } from '../config/app-settings';
import { AuthService } from '../services/auth.service';

/** Só deixa passar quem tem token válido; os demais vão para o login. */
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.isAuthenticated() || inject(Router).createUrlTree([`/${APP_ROUTES.login}`]);
};

/**
 * Área do dentista. O signal `user` se perde ao recarregar a página, então busca o usuário
 * antes de decidir. Isto só orienta a interface; o backend nega a agenda a quem não é DENTISTA.
 */
export const dentistaGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const aoInicio = router.createUrlTree([`/${APP_ROUTES.afterLogin}`]);

  const user = auth.user();
  if (user) return user.role === 'DENTISTA' || aoInicio;

  return auth.loadUser().pipe(
    map((carregado) => carregado.role === 'DENTISTA' || aoInicio),
    // 401 já é tratado pelo authInterceptor; qualquer outra falha leva ao início
    catchError(() => of(aoInicio)),
  );
};

/** Login/cadastro não fazem sentido para quem já está autenticado. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return !auth.isAuthenticated() || inject(Router).createUrlTree([`/${APP_ROUTES.afterLogin}`]);
};
