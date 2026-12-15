import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Observable } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { authGuard, dentistaGuard, guestGuard } from './auth.guard';

describe('guards', () => {
  const run = (guard: typeof authGuard) =>
    TestBed.runInInjectionContext(() => guard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot));

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
  });

  function logIn(expiresAt = Date.now() + 60_000) {
    sessionStorage.setItem('odonto.token', 'jwt-abc');
    sessionStorage.setItem('odonto.token.expiresAt', String(expiresAt));
  }

  it('authGuard redireciona anônimos e libera autenticados', () => {
    const router = TestBed.inject(Router);
    expect((run(authGuard) as UrlTree).toString()).toBe(router.createUrlTree(['/login']).toString());
    logIn();
    expect(run(authGuard)).toBe(true);
  });

  it('authGuard rejeita token expirado', () => {
    logIn(Date.now() - 1);
    expect(run(authGuard)).toBeInstanceOf(UrlTree);
  });

  it('guestGuard manda autenticados para o início', () => {
    expect(run(guestGuard)).toBe(true);
    logIn();
    expect((run(guestGuard) as UrlTree).toString()).toBe('/inicio');
  });

  describe('dentistaGuard', () => {
    const usuario = (role: string) => ({ id: 1, name: 'X', email: 'x@e.com', role });

    function decidir(): Promise<boolean | UrlTree> {
      const resultado = run(dentistaGuard as typeof authGuard);
      return resultado instanceof Observable ? new Promise((resolve) => resultado.subscribe(resolve as never)) : Promise.resolve(resultado as never);
    }

    it('libera o dentista já carregado sem nova requisição', async () => {
      TestBed.inject(AuthService).user.set(usuario('DENTISTA') as never);
      expect(await decidir()).toBe(true);
      TestBed.inject(HttpTestingController).expectNone('/api/auth/me');
    });

    it('manda o paciente carregado para o início', async () => {
      TestBed.inject(AuthService).user.set(usuario('PACIENTE') as never);
      expect((await decidir()).toString()).toBe('/inicio');
    });

    it('sem usuário carregado (página recarregada), busca /me antes de decidir', async () => {
      const http = TestBed.inject(HttpTestingController);
      const decisao = decidir();
      http.expectOne('/api/auth/me').flush(usuario('DENTISTA'));
      expect(await decisao).toBe(true);
    });

    it('redireciona para o início se a role carregada não for DENTISTA', async () => {
      const http = TestBed.inject(HttpTestingController);
      const decisao = decidir();
      http.expectOne('/api/auth/me').flush(usuario('PACIENTE'));
      expect((await decisao).toString()).toBe('/inicio');
    });

    it('redireciona para o início se /me falhar', async () => {
      const http = TestBed.inject(HttpTestingController);
      const decisao = decidir();
      http.expectOne('/api/auth/me').flush(null, { status: 500, statusText: 'Erro' });
      expect((await decisao).toString()).toBe('/inicio');
    });
  });
});
