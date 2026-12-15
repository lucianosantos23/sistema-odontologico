import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { APP_ROUTES } from '../config/app-settings';
import { CurrentUser, LoginRequest, LoginResponse } from '../models/auth.models';
import { AuthApi } from './auth-api';

const TOKEN_KEY = 'odonto.token';
const EXPIRES_KEY = 'odonto.token.expiresAt';
const EXPIRED_FLAG_KEY = 'odonto.sessionExpired';

/**
 * Guarda o token Bearer apenas em sessionStorage (some ao fechar a aba e não é compartilhado
 * entre abas). O JWT é curto e o backend é a fonte da verdade: expirado/inválido => 401.
 * Nunca armazene a senha.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(AuthApi);
  private readonly router = inject(Router);

  readonly user = signal<CurrentUser | null>(null);
  /** Só para a interface: a autorização de verdade é sempre do backend. */
  readonly role = computed(() => this.user()?.role ?? null);
  readonly isDentista = computed(() => this.role() === 'DENTISTA');

  login(dados: LoginRequest): Observable<LoginResponse> {
    return this.api.login(dados).pipe(tap((res) => this.saveToken(res)));
  }

  /** Carrega os dados do usuário logado (falha com 401 se o token não vale mais). */
  loadUser(): Observable<CurrentUser> {
    return this.api.me().pipe(tap((user) => this.user.set(user)));
  }

  /** Token válido (não expirado) ou null. */
  token(): string | null {
    try {
      const token = sessionStorage.getItem(TOKEN_KEY);
      const expiresAt = Number(sessionStorage.getItem(EXPIRES_KEY));
      if (!token || !expiresAt || Date.now() >= expiresAt) {
        this.clear();
        return null;
      }
      return token;
    } catch {
      return null;
    }
  }

  isAuthenticated(): boolean {
    return this.token() !== null;
  }

  /** Logout stateless: basta descartar o token. */
  logout(): void {
    this.clear();
    this.router.navigateByUrl(`/${APP_ROUTES.login}`);
  }

  /** Sessão rejeitada pelo servidor (401) ou expirada: limpa e volta ao login avisando. */
  expireSession(): void {
    this.clear();
    try {
      sessionStorage.setItem(EXPIRED_FLAG_KEY, '1');
    } catch {
      // sem storage disponível: apenas segue para o login sem aviso
    }
    this.router.navigateByUrl(`/${APP_ROUTES.login}`);
  }

  /** Lê e apaga o aviso de sessão expirada (exibido uma única vez no login). */
  consumeSessionExpired(): boolean {
    try {
      const flagged = sessionStorage.getItem(EXPIRED_FLAG_KEY) === '1';
      sessionStorage.removeItem(EXPIRED_FLAG_KEY);
      return flagged;
    } catch {
      return false;
    }
  }

  private saveToken(res: LoginResponse): void {
    try {
      sessionStorage.setItem(TOKEN_KEY, res.accessToken);
      sessionStorage.setItem(EXPIRES_KEY, String(Date.now() + res.expiresIn * 1000));
    } catch {
      // sem storage: o usuário precisará entrar novamente a cada recarga
    }
  }

  private clear(): void {
    this.user.set(null);
    try {
      sessionStorage.removeItem(TOKEN_KEY);
      sessionStorage.removeItem(EXPIRES_KEY);
    } catch {
      // storage indisponível: nada a limpar
    }
  }
}
