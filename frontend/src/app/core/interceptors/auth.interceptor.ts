import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { API_BASE_URL, API_ENDPOINTS } from '../config/app-settings';
import { AuthService } from '../services/auth.service';

const API_PREFIX = `${API_BASE_URL}/api/`;
// Sem token: o cadastro (cidades e busca de consultórios inclusive) acontece antes do login
const PUBLIC_URLS: string[] = [
  API_ENDPOINTS.login,
  API_ENDPOINTS.cadastro,
  API_ENDPOINTS.cidades,
  API_ENDPOINTS.consultorios,
].map((u) => `${API_BASE_URL}${u}`);

// O token do convite vai no caminho: `/api/convites/publico/<token>`
const CONVITE_PUBLICO_PREFIX = `${API_BASE_URL}${API_ENDPOINTS.convitePublico}/`;

/**
 * Anexa o token Bearer apenas às chamadas da nossa API (nunca a terceiros) e,
 * se o servidor rejeitar o token (401), encerra a sessão local.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const isApi = req.url.startsWith(API_PREFIX);
  const isPublic = PUBLIC_URLS.includes(req.url) || req.url.startsWith(CONVITE_PUBLICO_PREFIX);
  if (!isApi || isPublic) return next(req);

  const token = auth.token();
  const authorized = token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

  return next(authorized).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401) auth.expireSession();
      return throwError(() => err);
    }),
  );
};
