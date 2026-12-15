import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Login } from './login';

describe('Login', () => {
  let http: HttpTestingController;
  let router: Router;

  function setup() {
    TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    sessionStorage.clear();
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    return fixture;
  }

  function fill(root: HTMLElement, email: string, password: string) {
    const set = (id: string, value: string) => {
      const el = root.querySelector<HTMLInputElement>(`#${id}`)!;
      el.value = value;
      el.dispatchEvent(new Event('input'));
    };
    set('email', email);
    set('password', password);
  }

  it('não envia quando o formulário é inválido', () => {
    const fixture = setup();
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));
    http.expectNone('/api/auth/login');
  });

  it('envia POST /api/auth/login e redireciona no sucesso', () => {
    const fixture = setup();
    const nav = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    fill(fixture.nativeElement, 'a@b.com', 'senha1234');
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));

    const req = http.expectOne('/api/auth/login');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ email: 'a@b.com', password: 'senha1234' });
    req.flush({ accessToken: 'jwt-abc', tokenType: 'Bearer', expiresIn: 1800 });
    expect(sessionStorage.getItem('odonto.token')).toBe('jwt-abc');
    expect(nav).toHaveBeenCalledWith('/inicio');
  });

  it('mostra erro em 401 e não redireciona', async () => {
    const fixture = setup();
    const nav = vi.spyOn(router, 'navigateByUrl');
    fill(fixture.nativeElement, 'a@b.com', 'errada');
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));
    http.expectOne('/api/auth/login').flush({ detail: 'E-mail ou senha inválidos.' }, { status: 401, statusText: 'Unauthorized' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('E-mail ou senha inválidos.');
    expect(nav).not.toHaveBeenCalled();
    expect(sessionStorage.getItem('odonto.token')).toBeNull();
  });

  it('avisa quando o servidor limita as tentativas (429)', () => {
    const fixture = setup();
    fill(fixture.nativeElement, 'a@b.com', 'errada');
    fixture.nativeElement.querySelector('form').dispatchEvent(new Event('submit'));
    http.expectOne('/api/auth/login').flush(null, { status: 429, statusText: 'Too Many Requests' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('Muitas tentativas');
  });
});
