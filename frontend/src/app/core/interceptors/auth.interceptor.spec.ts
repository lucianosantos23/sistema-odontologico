import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let ctrl: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    ctrl = TestBed.inject(HttpTestingController);
  });

  function logIn() {
    sessionStorage.setItem('odonto.token', 'jwt-abc');
    sessionStorage.setItem('odonto.token.expiresAt', String(Date.now() + 60_000));
  }

  it('anexa o Bearer nas chamadas protegidas da API', () => {
    logIn();
    http.get('/api/auth/me').subscribe();
    expect(ctrl.expectOne('/api/auth/me').request.headers.get('Authorization')).toBe('Bearer jwt-abc');
  });

  it('não anexa o token no login/cadastro nem em hosts externos', () => {
    logIn();
    http.post('/api/auth/login', {}).subscribe();
    http.post('/api/cadastro', {}).subscribe();
    http.get('https://terceiro.com/api/x').subscribe();
    expect(ctrl.expectOne('/api/auth/login').request.headers.has('Authorization')).toBe(false);
    expect(ctrl.expectOne('/api/cadastro').request.headers.has('Authorization')).toBe(false);
    expect(ctrl.expectOne('https://terceiro.com/api/x').request.headers.has('Authorization')).toBe(false);
  });

  it('não anexa o token nas consultas públicas de cidades e consultórios (com query string)', () => {
    logIn();
    http.get('/api/cidades').subscribe();
    http.get('/api/consultorios', { params: { cidade: 'Pouso Alegre', pagina: 0 } }).subscribe();
    expect(ctrl.expectOne('/api/cidades').request.headers.has('Authorization')).toBe(false);
    expect(ctrl.expectOne((r) => r.url === '/api/consultorios').request.headers.has('Authorization')).toBe(false);
  });

  it('não anexa o token na consulta pública do convite (token no caminho)', () => {
    logIn();
    http.get('/api/convites/publico/abc123').subscribe();
    expect(ctrl.expectOne('/api/convites/publico/abc123').request.headers.has('Authorization')).toBe(false);
  });

  it('anexa o token nos endpoints de gerenciar convites', () => {
    logIn();
    http.post('/api/convites', {}).subscribe();
    http.get('/api/convites').subscribe();
    expect(ctrl.expectOne({ method: 'POST', url: '/api/convites' }).request.headers.get('Authorization')).toBe('Bearer jwt-abc');
    expect(ctrl.expectOne({ method: 'GET', url: '/api/convites' }).request.headers.get('Authorization')).toBe('Bearer jwt-abc');
  });

  it('um 401 em endpoint público não encerra a sessão', () => {
    logIn();
    const nav = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    http.get('/api/consultorios').subscribe({ error: () => undefined });
    ctrl.expectOne('/api/consultorios').flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(sessionStorage.getItem('odonto.token')).not.toBeNull();
    expect(nav).not.toHaveBeenCalled();
  });

  it('encerra a sessão e volta ao login em 401', () => {
    logIn();
    const nav = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    http.get('/api/auth/me').subscribe({ error: () => undefined });
    ctrl.expectOne('/api/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(sessionStorage.getItem('odonto.token')).toBeNull();
    expect(nav).toHaveBeenCalledWith('/login');
    expect(TestBed.inject(AuthService).consumeSessionExpired()).toBe(true);
  });
});
