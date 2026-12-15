import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { ConviteResumo } from '../../core/models/convite.models';
import { Convites } from './convites';

const resumo = (id: number, status: ConviteResumo['status']): ConviteResumo => ({
  id,
  status,
  criadoEm: '2026-10-26T13:00:00Z',
  expiraEm: '2026-11-02T13:00:00Z',
  criadoPor: 'Dra. Ana',
});

describe('Convites', () => {
  let http: HttpTestingController;
  let router: Router;

  function setup(lista: ConviteResumo[] = []) {
    TestBed.configureTestingModule({
      imports: [Convites],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    const fixture = TestBed.createComponent(Convites);
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/convites' }).flush(lista);
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  const botao = (root: HTMLElement, texto: string) =>
    Array.from(root.querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent!.includes(texto))!;

  afterEach(() => http.verify());

  it('lista os convites com status e sem mostrar token', () => {
    const { root } = setup([resumo(1, 'ATIVO'), resumo(2, 'USADO'), resumo(3, 'EXPIRADO')]);
    const etiquetas = Array.from(root.querySelectorAll('.etiqueta')).map((e) => e.textContent!.trim());
    expect(etiquetas).toEqual(['Ativo', 'Usado', 'Expirado']);
    expect(root.querySelectorAll('li.item').length).toBe(3);
    // ativos e expirados podem ser excluídos; os usados ficam como registro
    expect(root.querySelectorAll('li.item button').length).toBe(2);
  });

  it('mostra o estado vazio', () => {
    const { root } = setup([]);
    expect(root.textContent).toContain('Nenhum convite gerado ainda.');
  });

  it('gera o link com o endereço do site + /convite/<token> e avisa que não será mostrado de novo', () => {
    const { fixture, root } = setup([]);
    botao(root, 'Gerar link de convite').click();
    http.expectOne({ method: 'POST', url: '/api/convites' }).flush({ id: 5, token: 'tok-abc', expiraEm: '2026-11-02T13:00:00Z' });
    http.expectOne({ method: 'GET', url: '/api/convites' }).flush([resumo(5, 'ATIVO')]);
    fixture.detectChanges();

    const campo = root.querySelector<HTMLInputElement>('#link-convite')!;
    expect(campo.value).toBe(`${location.origin}/convite/tok-abc`);
    expect(campo.readOnly).toBe(true);
    expect(root.textContent).toContain('ele não será mostrado de novo');
    expect(root.querySelectorAll('li.item').length).toBe(1);
  });

  it('copia o link para a área de transferência', async () => {
    const { fixture, root } = setup([]);
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText } });
    botao(root, 'Gerar link de convite').click();
    http.expectOne({ method: 'POST', url: '/api/convites' }).flush({ id: 5, token: 'tok-abc', expiraEm: '2026-11-02T13:00:00Z' });
    http.expectOne({ method: 'GET', url: '/api/convites' }).flush([]);
    fixture.detectChanges();

    botao(root, 'Copiar').click();
    await vi.waitFor(() => expect(writeText).toHaveBeenCalledWith(`${location.origin}/convite/tok-abc`));
    fixture.detectChanges();
    expect(root.querySelector('[role=status]')!.textContent).toContain('Link copiado!');
  });

  it('se não conseguir copiar, seleciona o texto e orienta o usuário', async () => {
    const { fixture, root } = setup([]);
    Object.defineProperty(navigator, 'clipboard', {
      configurable: true,
      value: { writeText: vi.fn().mockRejectedValue(new Error('negado')) },
    });
    botao(root, 'Gerar link de convite').click();
    http.expectOne({ method: 'POST', url: '/api/convites' }).flush({ id: 5, token: 'tok-abc', expiraEm: '2026-11-02T13:00:00Z' });
    http.expectOne({ method: 'GET', url: '/api/convites' }).flush([]);
    fixture.detectChanges();

    botao(root, 'Copiar').click();
    await vi.waitFor(() => {
      fixture.detectChanges();
      expect(root.querySelector('[role=status]')!.textContent).toContain('Ctrl+C');
    });
  });

  it('exclui o convite depois de confirmar e ele some da lista', () => {
    const { fixture, root } = setup([resumo(1, 'ATIVO'), resumo(2, 'EXPIRADO')]);
    botao(root, 'Excluir').click();
    fixture.detectChanges();
    expect(root.textContent).toContain('Excluir este convite?');

    botao(root, 'Sim, excluir').click();
    http.expectOne({ method: 'DELETE', url: '/api/convites/1' }).flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne({ method: 'GET', url: '/api/convites' }).flush([resumo(2, 'EXPIRADO')]);
    fixture.detectChanges();

    expect(root.querySelectorAll('li.item').length).toBe(1);
    expect(root.textContent).not.toContain('Revogado');
  });

  it('desistir da exclusão não chama a API', () => {
    const { fixture, root } = setup([resumo(1, 'ATIVO')]);
    botao(root, 'Excluir').click();
    fixture.detectChanges();
    botao(root, 'Não').click();
    fixture.detectChanges();
    expect(root.textContent).not.toContain('Excluir este convite?');
    expect(root.querySelectorAll('li.item').length).toBe(1);
  });

  it('erro ao excluir mostra a mensagem e mantém a lista', () => {
    const { fixture, root } = setup([resumo(1, 'ATIVO')]);
    botao(root, 'Excluir').click();
    fixture.detectChanges();
    botao(root, 'Sim, excluir').click();
    http.expectOne({ method: 'DELETE', url: '/api/convites/1' }).flush(null, { status: 500, statusText: 'Erro' });
    fixture.detectChanges();

    expect(root.querySelector('[role=alert]')!.textContent).toContain('erro inesperado');
    expect(root.querySelectorAll('li.item').length).toBe(1);
  });

  it('erro ao listar mostra a mensagem com "Tentar novamente"', () => {
    TestBed.configureTestingModule({
      imports: [Convites],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Convites);
    fixture.detectChanges();
    http.expectOne({ method: 'GET', url: '/api/convites' }).flush(null, { status: 500, statusText: 'Erro' });
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('[role=alert]')!.textContent).toContain('erro inesperado');

    botao(root, 'Tentar novamente').click();
    http.expectOne({ method: 'GET', url: '/api/convites' }).flush([]);
  });

  it('Voltar leva ao início', () => {
    const { root } = setup([]);
    const nav = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    botao(root, 'Voltar').click();
    expect(nav).toHaveBeenCalledWith('/inicio');
  });
});
