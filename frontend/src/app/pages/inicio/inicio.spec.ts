import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Inicio } from './inicio';

describe('Inicio', () => {
  function setup(role = 'PACIENTE') {
    TestBed.configureTestingModule({
      imports: [Inicio],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const http = TestBed.inject(HttpTestingController);
    const nav = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(Inicio);
    fixture.detectChanges();
    http.expectOne('/api/auth/me').flush({ id: 1, name: 'Maria', email: 'm@e.com', role });
    fixture.detectChanges();
    return { fixture, nav };
  }

  function click(root: HTMLElement, text: string) {
    const btn = Array.from(root.querySelectorAll('button')).find((b) => b.textContent?.includes(text))!;
    btn.click();
  }

  it('saúda o usuário', () => {
    const { fixture } = setup();
    expect(fixture.nativeElement.textContent).toContain('Olá, Maria!');
  });

  it('abre o formulário e a lista de consultas', () => {
    const { fixture, nav } = setup();
    click(fixture.nativeElement, 'Adicionar consulta');
    expect(nav).toHaveBeenCalledWith('/consultas/nova');
    click(fixture.nativeElement, 'Ver consultas agendadas');
    expect(nav).toHaveBeenCalledWith('/consultas');
  });

  it('dentista: adicionar consulta continua na mesma tela e a lista vira a agenda', () => {
    const { fixture, nav } = setup('DENTISTA');
    click(fixture.nativeElement, 'Adicionar consulta');
    expect(nav).toHaveBeenCalledWith('/consultas/nova');
    click(fixture.nativeElement, 'Ver consultas agendadas');
    expect(nav).toHaveBeenCalledWith('/agenda');
  });

  it('só o dentista vê "Convidar dentista", que leva à tela de convites', () => {
    const paciente = setup('PACIENTE');
    expect(paciente.fixture.nativeElement.textContent).not.toContain('Convidar dentista');
    TestBed.resetTestingModule();

    const { fixture, nav } = setup('DENTISTA');
    click(fixture.nativeElement, 'Convidar dentista');
    expect(nav).toHaveBeenCalledWith('/convites');
  });
});
