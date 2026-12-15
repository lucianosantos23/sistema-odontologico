import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { DiaDisponibilidade, Procedimento } from '../../../core/models/consulta.models';
import { diasDoMes } from '../../../core/utils/datas';
import { AuthService } from '../../../core/services/auth.service';
import { ConsultaNova } from './consulta-nova';

const DENTISTAS = '/api/consultas/dentistas';
const AVALIACAO: Procedimento = { codigo: 'AVALIACAO', nome: 'Avaliação', minutos: 20 };
const CATALOGO: Procedimento[] = [
  AVALIACAO,
  { codigo: 'CANAL', nome: 'Canal', minutos: 40 },
  { codigo: 'LIMPEZA', nome: 'Limpeza', minutos: 30 },
  { codigo: 'EXTRACAO', nome: 'Extração', minutos: 30 },
  { codigo: 'OUTROS', nome: 'Outros', minutos: 30 },
];
const DRA_ANA = { id: 90, nome: 'Dra. Ana' };
const DR_BRUNO = { id: 91, nome: 'Dr. Bruno' };

/** O paciente consulta a agenda de um dentista escolhido (?dentistaId=); o dentista, a própria, sempre com o tipo (?tipo=). */
let sufixo = '';
const MES = () => `/api/consultas/disponibilidade?mes=2026-10${sufixo}`;
const HORARIOS = (d: string) => `/api/consultas/horarios?data=${d}${sufixo}`;

describe('ConsultaNova', () => {
  let http: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    // Hoje = segunda-feira, 26/10/2026
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 9, 26, 10, 0));
  });

  afterEach(() => vi.useRealTimers());

  function dias(livres: string[]): DiaDisponibilidade[] {
    return diasDoMes('2026-10').map((data) => ({ data, temHorarios: livres.includes(data) }));
  }

  /** Abre a página com 27 e 30 de outubro livres (28 e 29 lotados). */
  function setup(
    livres = ['2026-10-27', '2026-10-30'],
    role: 'PACIENTE' | 'DENTISTA' | null = 'PACIENTE',
    dentistas = [DRA_ANA],
  ) {
    sufixo = role === 'PACIENTE' ? (dentistas.length === 1 ? `&dentistaId=${dentistas[0].id}` : '') : '&tipo=AVALIACAO';
    TestBed.configureTestingModule({
      imports: [ConsultaNova],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    if (role) TestBed.inject(AuthService).user.set({ id: 1, name: 'Teste', email: 't@e.com', role });
    const fixture = TestBed.createComponent(ConsultaNova);
    fixture.detectChanges();
    http.expectOne('/api/procedimentos').flush(role === 'PACIENTE' ? [AVALIACAO] : CATALOGO);
    fixture.detectChanges();
    if (role === 'PACIENTE') {
      http.expectOne(DENTISTAS).flush(dentistas);
      fixture.detectChanges();
      if (dentistas.length !== 1) return { fixture, root: fixture.nativeElement as HTMLElement };
    } else {
      http.expectNone(DENTISTAS);
    }
    http.expectOne(MES()).flush(dias(livres));
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  const dia = (root: HTMLElement, iso: string) => root.querySelector<HTMLButtonElement>(`button.dia[data-dia="${iso}"]`)!;
  const chips = (root: HTMLElement) => Array.from(root.querySelectorAll<HTMLButtonElement>('.chip'));
  const confirmar = (root: HTMLElement) => root.querySelector<HTMLButtonElement>('button[type=submit]')!;
  const diaNav = (root: HTMLElement, texto: string) =>
    Array.from(root.querySelectorAll<HTMLButtonElement>('.dias-nav button')).find((b) => b.textContent!.includes(texto))!;

  function escreveNome(root: HTMLElement, valor: string) {
    const el = root.querySelector<HTMLInputElement>('#nomePaciente')!;
    el.value = valor;
    el.dispatchEvent(new Event('input'));
  }

  function escolher(fixture: ReturnType<typeof setup>['fixture'], iso: string, horarios: string[]) {
    dia(fixture.nativeElement, iso).click();
    http.expectOne(HORARIOS(iso)).flush(horarios);
    fixture.detectChanges();
  }

  it('carrega o mês ao abrir e pede para selecionar um dia', () => {
    const { root } = setup();
    expect(root.textContent).toContain('Selecione um dia');
    expect(dia(root, '2026-10-28').getAttribute('aria-disabled')).toBe('true');
    expect(confirmar(root).disabled).toBe(true);
  });

  it('o botão Confirmar só habilita depois de escolher dia e horário', () => {
    const { fixture, root } = setup();
    escolher(fixture, '2026-10-27', ['09:00', '09:30']);
    expect(root.querySelector('.resumo')!.textContent).toContain('Terça-feira, 27 de outubro');
    expect(confirmar(root).disabled).toBe(true);

    chips(root)[1].click();
    fixture.detectChanges();
    expect(root.querySelector('.resumo')!.textContent).toContain('09:30');
    expect(confirmar(root).disabled).toBe(false);
  });

  it('"Próximo dia" pula os dias sem horários e "Dia anterior" fica desabilitado sem dia livre antes', async () => {
    const { fixture, root } = setup();
    escolher(fixture, '2026-10-27', ['09:00']);
    expect(diaNav(root, 'Dia anterior').disabled).toBe(true);
    expect(diaNav(root, 'Próximo dia').disabled).toBe(false);

    diaNav(root, 'Próximo dia').click();
    await vi.waitFor(() => http.expectOne(HORARIOS('2026-10-30')).flush(['10:00']));
    fixture.detectChanges();

    expect(root.querySelector('app-seletor-horarios .titulo')!.textContent).toContain('30 de outubro');
    expect(dia(root, '2026-10-30').classList).toContain('selecionado');
    expect(diaNav(root, 'Dia anterior').disabled).toBe(false);
  });

  it('"Dia anterior" volta ao dia livre anterior', async () => {
    const { fixture, root } = setup();
    escolher(fixture, '2026-10-30', ['10:00']);

    diaNav(root, 'Dia anterior').click();
    await vi.waitFor(() => http.expectOne(HORARIOS('2026-10-27')).flush(['09:00']));
    fixture.detectChanges();
    expect(root.querySelector('app-seletor-horarios .titulo')!.textContent).toContain('27 de outubro');
  });

  it('envia o POST e vai para a lista com mensagem de sucesso', () => {
    const { fixture, root } = setup();
    const nav = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    escolher(fixture, '2026-10-27', ['09:00']);
    chips(root)[0].click();
    fixture.detectChanges();

    const obs = root.querySelector<HTMLTextAreaElement>('#observacoes')!;
    obs.value = '  dor no dente  ';
    obs.dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    const req = http.expectOne('/api/consultas');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      dataHora: '2026-10-27T09:00:00',
      tipo: 'AVALIACAO',
      observacoes: 'dor no dente',
      dentistaId: 90,
    });
    req.flush({ id: 1, ...req.request.body });
    expect(nav).toHaveBeenCalledWith('/consultas', { state: { mensagem: 'Consulta agendada com sucesso!' } });
  });

  it('em 409 avisa que o horário foi reservado, recarrega os horários e mantém o dia', () => {
    const { fixture, root } = setup();
    const nav = vi.spyOn(router, 'navigateByUrl');
    escolher(fixture, '2026-10-27', ['09:00', '09:30']);
    chips(root)[0].click();
    fixture.detectChanges();
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    http.expectOne('/api/consultas').flush(
      { title: 'Horário indisponível', detail: 'Já existe uma consulta neste horário.' },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(root.querySelector('.resumo [role=alert]')!.textContent).toContain('Esse horário acabou de ser reservado');
    http.expectOne(HORARIOS('2026-10-27')).flush(['09:30']);
    http.expectOne(MES()).flush(dias(['2026-10-27', '2026-10-30']));
    fixture.detectChanges();

    expect(nav).not.toHaveBeenCalled();
    expect(dia(root, '2026-10-27').classList).toContain('selecionado');
    expect(chips(root).map((c) => c.textContent!.trim())).toEqual(['09:30']);
    expect(confirmar(root).disabled).toBe(true); // o horário escolhido foi descartado
  });

  it('mostra erro com "Tentar novamente" quando os horários falham', () => {
    const { fixture, root } = setup();
    dia(root, '2026-10-27').click();
    http.expectOne(HORARIOS('2026-10-27')).flush(null, { status: 500, statusText: 'Erro' });
    fixture.detectChanges();
    expect(root.querySelector('app-seletor-horarios [role=alert]')).not.toBeNull();

    root.querySelector<HTMLButtonElement>('app-seletor-horarios [role=alert] button')!.click();
    http.expectOne(HORARIOS('2026-10-27')).flush(['09:00']);
    fixture.detectChanges();
    expect(chips(root).length).toBe(1);
  });

  it('paciente: o tipo fica fixo e desabilitado em "Avaliação" e o envio é sempre AVALIACAO', () => {
    const { fixture, root } = setup();
    const select = root.querySelector<HTMLSelectElement>('#tipo')!;
    expect(select.disabled).toBe(true);
    expect(select.selectedOptions[0].textContent!.trim()).toBe('Avaliação · 20 min');

    escolher(fixture, '2026-10-27', ['09:00']);
    chips(root)[0].click();
    fixture.detectChanges();
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    expect(http.expectOne('/api/consultas').request.body.tipo).toBe('AVALIACAO');
  });

  it('dentista: o select libera todos os tipos e envia o escolhido', () => {
    const { fixture, root } = setup(['2026-10-27', '2026-10-30'], 'DENTISTA');
    const select = root.querySelector<HTMLSelectElement>('#tipo')!;
    expect(select.disabled).toBe(false);
    expect(select.options.length).toBe(5);

    escolher(fixture, '2026-10-27', ['09:00']);
    chips(root)[0].click();
    escreveNome(root, '  João Souza ');
    sufixo = '&tipo=CANAL';
    select.value = 'CANAL';
    select.dispatchEvent(new Event('change'));
    http.expectOne(MES()).flush(dias(['2026-10-27']));
    http.expectOne(HORARIOS('2026-10-27')).flush(['09:00']);
    fixture.detectChanges();
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    const body = http.expectOne('/api/consultas').request.body;
    expect(body.tipo).toBe('CANAL');
    expect(body.nomePaciente).toBe('João Souza');
  });

  it('dentista: o tipo vem antes do horário e mostra a duração de cada procedimento', () => {
    const { root } = setup(['2026-10-27'], 'DENTISTA');
    const select = root.querySelector<HTMLSelectElement>('#tipo')!;
    expect(Array.from(select.options).map((o) => o.textContent!.trim())).toEqual([
      'Avaliação · 20 min',
      'Canal · 40 min',
      'Limpeza · 30 min',
      'Extração · 30 min',
      'Outros · 30 min',
    ]);
    const posicao = (a: Element, b: Element) => a.compareDocumentPosition(b) & Node.DOCUMENT_POSITION_FOLLOWING;
    expect(posicao(select, root.querySelector('app-calendario')!)).toBeTruthy();
  });

  it('dentista: trocar o tipo recarrega dias e horários e limpa o horário que deixou de valer', () => {
    const { fixture, root } = setup(['2026-10-27', '2026-10-30'], 'DENTISTA');
    escolher(fixture, '2026-10-27', ['09:00', '09:30']);
    chips(root)[1].click();
    fixture.detectChanges();
    expect(root.querySelector('.resumo')!.textContent).toContain('09:30 – 09:50');
    expect(root.querySelector('.resumo')!.textContent).toContain('20 min');

    sufixo = '&tipo=CANAL';
    const select = root.querySelector<HTMLSelectElement>('#tipo')!;
    select.value = 'CANAL';
    select.dispatchEvent(new Event('change'));
    http.expectOne(MES()).flush(dias(['2026-10-27']));
    http.expectOne(HORARIOS('2026-10-27')).flush(['09:00']); // 09:30 não comporta mais um canal
    fixture.detectChanges();

    expect(chips(root).map((c) => c.textContent!.trim())).toEqual(['09:00']);
    expect(root.querySelector('.resumo')!.textContent).not.toContain('09:30');
    expect(confirmar(root).disabled).toBe(true);
    expect(dia(root, '2026-10-30').getAttribute('aria-disabled')).toBe('true'); // dia sem vaga para canal

    chips(root)[0].click();
    fixture.detectChanges();
    expect(root.querySelector('.resumo')!.textContent).toContain('09:00 – 09:40');
    expect(root.querySelector('.resumo')!.textContent).toContain('40 min');
  });

  it('dentista: ignora a resposta de horários de um tipo que já foi trocado', () => {
    const { fixture, root } = setup(['2026-10-27'], 'DENTISTA');
    dia(root, '2026-10-27').click();
    const antiga = http.expectOne(HORARIOS('2026-10-27'));

    sufixo = '&tipo=CANAL';
    const select = root.querySelector<HTMLSelectElement>('#tipo')!;
    select.value = 'CANAL';
    select.dispatchEvent(new Event('change'));
    http.expectOne(MES()).flush(dias(['2026-10-27']));
    const atual = http.expectOne(HORARIOS('2026-10-27'));

    atual.flush(['10:00']);
    antiga.flush(['08:00', '08:20']);
    fixture.detectChanges();
    expect(chips(root).map((c) => c.textContent!.trim())).toEqual(['10:00']);
  });

  it('paciente: o resumo mostra a duração da avaliação e o intervalo', () => {
    const { fixture, root } = setup();
    escolher(fixture, '2026-10-27', ['09:00']);
    chips(root)[0].click();
    fixture.detectChanges();
    expect(root.querySelector('.resumo')!.textContent).toContain('09:00 – 09:20');
    expect(root.querySelector('.resumo')!.textContent).toContain('20 min');
  });

  it('dentista: o nome do paciente é obrigatório, mostra erro inline e não envia', () => {
    const { fixture, root } = setup(['2026-10-27', '2026-10-30'], 'DENTISTA');
    escolher(fixture, '2026-10-27', ['09:00']);
    chips(root)[0].click();
    fixture.detectChanges();

    escreveNome(root, '   ');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    http.expectNone('/api/consultas');
    expect(root.querySelector('.campo-nome .error')!.textContent).toContain('Informe o nome do paciente.');
  });

  it('dentista: mostra o erro de nomePaciente devolvido pelo servidor', () => {
    const { fixture, root } = setup(['2026-10-27', '2026-10-30'], 'DENTISTA');
    escolher(fixture, '2026-10-27', ['09:00']);
    chips(root)[0].click();
    escreveNome(root, 'Fulano');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/consultas').flush(
      { detail: 'Os dados informados são inválidos.', errors: { nomePaciente: 'Informe o nome do paciente.' } },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(root.querySelector('.campo-nome .error')!.textContent).toContain('Informe o nome do paciente.');
    http.expectOne(HORARIOS('2026-10-27')).flush(['09:00']);
    http.expectOne(MES()).flush(dias(['2026-10-27']));
  });

  it('paciente não vê o campo de nome do paciente nem o envia', () => {
    const { fixture, root } = setup();
    expect(root.querySelector('#nomePaciente')).toBeNull();

    escolher(fixture, '2026-10-27', ['09:00']);
    chips(root)[0].click();
    fixture.detectChanges();
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    expect('nomePaciente' in http.expectOne('/api/consultas').request.body).toBe(false);
  });

  it('sem a role carregada, busca /me e só então mostra o formulário e pede os dentistas', () => {
    sufixo = '&dentistaId=90';
    TestBed.configureTestingModule({
      imports: [ConsultaNova],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ConsultaNova);
    const root = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectNone(DENTISTAS);
    http.expectNone((r) => r.url === '/api/consultas/disponibilidade');
    expect(root.querySelector('#tipo')).toBeNull();

    http.expectOne('/api/auth/me').flush({ id: 1, name: 'T', email: 't@e.com', role: 'PACIENTE' });
    fixture.detectChanges();
    http.expectOne(DENTISTAS).flush([DRA_ANA]);
    http.expectOne(MES()).flush(dias([]));
    fixture.detectChanges();
    expect(root.querySelector<HTMLSelectElement>('#tipo')!.disabled).toBe(true);
  });

  describe('escolha do dentista (paciente)', () => {
    const select = (root: HTMLElement) => root.querySelector<HTMLSelectElement>('#dentista')!;

    function escolheDentista(fixture: ReturnType<typeof setup>['fixture'], id: number) {
      const el = select(fixture.nativeElement);
      el.value = String(id);
      el.dispatchEvent(new Event('change'));
      fixture.detectChanges();
    }

    it('com um só dentista ele já vem selecionado e a agenda carrega com o id dele', () => {
      const { root } = setup();
      expect(select(root).value).toBe('90');
      expect(Array.from(select(root).options).map((o) => o.textContent!.trim())).toEqual(['Dra. Ana']);
      expect(root.querySelector('app-calendario')).not.toBeNull();
    });

    it('com vários dentistas o calendário só aparece depois de escolher', () => {
      const { fixture, root } = setup(['2026-10-27'], 'PACIENTE', [DRA_ANA, DR_BRUNO]);
      expect(root.querySelector('app-calendario')).toBeNull();
      expect(root.textContent).toContain('Escolha o dentista para ver os dias e horários.');
      expect(confirmar(root).disabled).toBe(true);

      sufixo = '&dentistaId=91';
      escolheDentista(fixture, 91);
      http.expectOne(MES()).flush(dias(['2026-10-27']));
      fixture.detectChanges();
      expect(root.querySelector('app-calendario')).not.toBeNull();
    });

    it('envia o dentistaId escolhido no agendamento', () => {
      const { fixture, root } = setup(['2026-10-27'], 'PACIENTE', [DRA_ANA, DR_BRUNO]);
      vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
      sufixo = '&dentistaId=91';
      escolheDentista(fixture, 91);
      http.expectOne(MES()).flush(dias(['2026-10-27']));
      fixture.detectChanges();
      escolher(fixture, '2026-10-27', ['09:00']);
      chips(root)[0].click();
      fixture.detectChanges();
      root.querySelector('form')!.dispatchEvent(new Event('submit'));

      const body = http.expectOne('/api/consultas').request.body;
      expect(body.dentistaId).toBe(91);
      expect(body.tipo).toBe('AVALIACAO');
    });

    it('trocar de dentista limpa dia e horário e recarrega a agenda do novo', () => {
      const { fixture, root } = setup(['2026-10-27'], 'PACIENTE', [DRA_ANA, DR_BRUNO]);
      sufixo = '&dentistaId=90';
      escolheDentista(fixture, 90);
      http.expectOne(MES()).flush(dias(['2026-10-27']));
      fixture.detectChanges();
      escolher(fixture, '2026-10-27', ['09:00']);
      chips(root)[0].click();
      fixture.detectChanges();
      expect(confirmar(root).disabled).toBe(false);

      sufixo = '&dentistaId=91';
      escolheDentista(fixture, 91);
      expect(confirmar(root).disabled).toBe(true);
      expect(root.querySelector('.resumo')!.textContent).not.toContain('09:00');
      http.expectOne(MES()).flush(dias(['2026-10-30']));
      fixture.detectChanges();
      expect(dia(root, '2026-10-27').getAttribute('aria-disabled')).toBe('true');
      expect(dia(root, '2026-10-30').getAttribute('aria-disabled')).toBe('false');
    });

    it('descarta a disponibilidade que chega depois de trocar de dentista', () => {
      const { fixture, root } = setup(['2026-10-27'], 'PACIENTE', [DRA_ANA, DR_BRUNO]);
      sufixo = '&dentistaId=90';
      escolheDentista(fixture, 90);
      const antiga = http.expectOne(MES());

      sufixo = '&dentistaId=91';
      escolheDentista(fixture, 91);
      const nova = http.expectOne(MES());
      nova.flush(dias(['2026-10-30']));
      antiga.flush(dias(['2026-10-27'])); // chegou atrasada
      fixture.detectChanges();

      expect(dia(root, '2026-10-30').getAttribute('aria-disabled')).toBe('false');
      expect(dia(root, '2026-10-27').getAttribute('aria-disabled')).toBe('true');
    });

    it('sem dentistas no consultório avisa e não mostra o calendário', () => {
      const { root } = setup([], 'PACIENTE', []);
      expect(root.textContent).toContain('Seu consultório ainda não tem dentistas para agendar.');
      expect(root.querySelector('app-calendario')).toBeNull();
    });

    it('erro ao carregar os dentistas oferece "Tentar novamente"', () => {
      sufixo = '&dentistaId=90';
      TestBed.configureTestingModule({
        imports: [ConsultaNova],
        providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
      });
      http = TestBed.inject(HttpTestingController);
      TestBed.inject(AuthService).user.set({ id: 1, name: 'T', email: 't@e.com', role: 'PACIENTE' });
      const fixture = TestBed.createComponent(ConsultaNova);
      fixture.detectChanges();
      http.expectOne(DENTISTAS).flush({ detail: 'Selecione seu consultório para agendar consultas.' }, { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();
      const root = fixture.nativeElement as HTMLElement;
      expect(root.querySelector('.campo-dentista [role=alert]')!.textContent).toContain('Selecione seu consultório');

      root.querySelector<HTMLButtonElement>('.campo-dentista [role=alert] button')!.click();
      http.expectOne(DENTISTAS).flush([DRA_ANA]);
      http.expectOne(MES()).flush(dias([]));
    });
  });

  it('dentista não escolhe dentista e não envia dentistaId', () => {
    const { fixture, root } = setup(['2026-10-27', '2026-10-30'], 'DENTISTA');
    expect(root.querySelector('#dentista')).toBeNull();

    escolher(fixture, '2026-10-27', ['09:00']);
    chips(root)[0].click();
    const el = root.querySelector<HTMLInputElement>('#nomePaciente')!;
    el.value = 'Fulano';
    el.dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    expect('dentistaId' in http.expectOne('/api/consultas').request.body).toBe(false);
  });

  it('Cancelar volta ao painel', () => {
    const { root } = setup();
    const nav = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    root.querySelector<HTMLButtonElement>('.botoes button.secondary')!.click();
    expect(nav).toHaveBeenCalledWith('/inicio');
  });
});
