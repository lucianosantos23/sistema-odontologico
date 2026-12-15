import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Consulta } from '../../../core/models/consulta.models';
import { ConsultasLista } from './consultas-lista';

const c = (id: number, dataHora: string): Consulta => ({
  id,
  dataHora,
  tipo: 'LIMPEZA',
  duracaoMinutos: 30,
  observacoes: null,
});

describe('ConsultasLista', () => {
  let http: HttpTestingController;
  let router: Router;

  function setup(resposta: Consulta[] | { status: number; body: null }) {
    TestBed.configureTestingModule({
      imports: [ConsultasLista],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    const fixture = TestBed.createComponent(ConsultasLista);
    fixture.detectChanges();
    http.expectOne('/api/procedimentos').flush([
      { codigo: 'AVALIACAO', nome: 'Avaliação', minutos: 20 },
      { codigo: 'LIMPEZA', nome: 'Limpeza', minutos: 30 },
    ]);
    const req = http.expectOne('/api/consultas');
    expect(req.request.method).toBe('GET');
    if (Array.isArray(resposta)) req.flush(resposta);
    else req.flush(resposta.body, { status: resposta.status, statusText: 'Erro' });
    fixture.detectChanges();
    return fixture;
  }

  const textos = (root: HTMLElement, sel: string) =>
    Array.from(root.querySelectorAll(sel)).map((e) => e.textContent!.trim());

  it('mostra com qual dentista cada consulta foi marcada', () => {
    const fixture = setup([{ ...c(1, '2026-11-03T14:30:00'), dentistaNome: 'Dra. Ana' }]);
    expect(fixture.nativeElement.querySelector('.item')!.textContent).toContain('com Dra. Ana');
  });

  it('mostra o estado vazio com atalho para adicionar', () => {
    const fixture = setup([]);
    const nav = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    expect(fixture.nativeElement.textContent).toContain('Você ainda não tem consultas agendadas');
    fixture.nativeElement.querySelector('.actions button').click();
    expect(nav).toHaveBeenCalledWith('/consultas/nova');
  });

  it('lista ordenada por data com tipo', () => {
    const fixture = setup([c(2, '2099-02-01T10:00:00'), c(1, '2099-01-01T09:00:00')]);
    const datas = textos(fixture.nativeElement, '.item strong');
    expect(datas[0]).toContain('01/01/2099');
    expect(datas[1]).toContain('01/02/2099');
    expect(fixture.nativeElement.textContent).toContain('Limpeza');
  });

  it('oferece cancelar em cada consulta', () => {
    const fixture = setup([c(1, '2099-01-01T09:00:00'), c(2, '2099-02-01T10:00:00')]);
    expect(fixture.nativeElement.querySelectorAll('.item-acoes').length).toBe(2);
  });

  it('pede confirmação e cancela via DELETE', () => {
    const fixture = setup([c(5, '2099-01-01T09:00:00')]);
    const root: HTMLElement = fixture.nativeElement;

    root.querySelector<HTMLButtonElement>('.item-acoes button')!.click();
    fixture.detectChanges();
    http.expectNone('/api/consultas/5');
    expect(root.textContent).toContain('Cancelar esta consulta?');

    root.querySelector<HTMLButtonElement>('.item-acoes button.danger')!.click();
    const req = http.expectOne('/api/consultas/5');
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(root.textContent).toContain('Consulta cancelada.');
    expect(root.querySelector('.item')).toBeNull();
    expect(root.textContent).toContain('Você ainda não tem consultas agendadas');
  });

  it('"Não" desiste do cancelamento sem chamar a API', () => {
    const fixture = setup([c(5, '2099-01-01T09:00:00')]);
    const root: HTMLElement = fixture.nativeElement;
    root.querySelector<HTMLButtonElement>('.item-acoes button')!.click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('.item-acoes button.secondary')!.click();
    fixture.detectChanges();
    http.expectNone('/api/consultas/5');
    expect(root.textContent).not.toContain('Cancelar esta consulta?');
  });

  it('mostra o detail do erro ao falhar o cancelamento', () => {
    const fixture = setup([c(5, '2099-01-01T09:00:00')]);
    const root: HTMLElement = fixture.nativeElement;
    root.querySelector<HTMLButtonElement>('.item-acoes button')!.click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('.item-acoes button.danger')!.click();
    http
      .expectOne('/api/consultas/5')
      .flush({ detail: 'Você não tem permissão para alterar esta consulta.' }, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')!.textContent).toContain('não tem permissão');
  });

  it('mostra erro quando a listagem falha', () => {
    const fixture = setup({ status: 0, body: null });
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('Não foi possível conectar');
  });

  it('Voltar retorna ao painel', () => {
    const fixture = setup([]);
    const nav = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    fixture.nativeElement.querySelector('main > button.secondary').click();
    expect(nav).toHaveBeenCalledWith('/inicio');
  });
});
