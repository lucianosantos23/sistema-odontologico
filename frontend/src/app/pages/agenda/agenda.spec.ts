import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AgendaDia, AgendaSemana, PeriodoAgenda, Procedimento } from '../../core/models/consulta.models';
import { Agenda, montarEntradas } from './agenda';

const URL = (d: string) => `/api/consultas/agenda/semana?data=${d}`;
const URL_CRIAR = '/api/consultas';

const CATALOGO: Procedimento[] = [
  { codigo: 'AVALIACAO', nome: 'Avaliação', minutos: 20 },
  { codigo: 'CANAL', nome: 'Canal', minutos: 40 },
  { codigo: 'LIMPEZA', nome: 'Limpeza', minutos: 30 },
  { codigo: 'EXTRACAO', nome: 'Extração', minutos: 30 },
  { codigo: 'OUTROS', nome: 'Outros', minutos: 30 },
];

const MANHA_E_TARDE: PeriodoAgenda[] = [
  { inicio: '08:00', fim: '12:00' },
  { inicio: '13:00', fim: '18:00' },
];
const MANHA: PeriodoAgenda[] = [{ inicio: '09:00', fim: '12:00' }];

const dia = (
  data: string,
  itens: AgendaDia['itens'] = [],
  periodos: PeriodoAgenda[] = MANHA,
  fechado = false,
): AgendaDia => ({ data, fechado, periodos, itens });

/** Semana de segunda 26/10/2026 a sexta 30/10/2026; grade de 10 em 10 min das 08:00 às 18:00 (60 linhas). */
const SEMANA: AgendaSemana = {
  inicio: '2026-10-26',
  fim: '2026-10-30',
  passoMinutos: 10,
  dias: [
    dia(
      '2026-10-26',
      [
        { hora: '09:00', consultaId: 1, nomePaciente: 'Maria Silva', tipo: 'LIMPEZA', duracaoMinutos: 30, observacoes: 'dor ao mastigar' },
        { hora: '09:30', minutosLivres: 30, agendavel: true },
        { hora: '10:00', minutosLivres: 10, agendavel: false },
        { hora: '13:00', consultaId: 2, nomePaciente: 'João Souza', tipo: 'CANAL', duracaoMinutos: 40 },
        { hora: '13:40', minutosLivres: 20, agendavel: true },
      ],
      MANHA_E_TARDE,
    ),
    dia('2026-10-27', [{ hora: '09:00', minutosLivres: 20, agendavel: true }]),
    dia('2026-10-28', [], [], true),
    dia('2026-10-29', [{ hora: '09:00', minutosLivres: 20, agendavel: true }]),
    dia('2026-10-30', [{ hora: '09:00', minutosLivres: 20, agendavel: true }]),
  ],
};

function semana(inicio: string, dias = SEMANA.dias): AgendaSemana {
  return { inicio, fim: inicio, passoMinutos: 10, dias };
}

describe('Agenda', () => {
  let http: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    // Hoje = segunda-feira, 26/10/2026
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 9, 26, 10, 0));
  });

  afterEach(() => vi.useRealTimers());

  function setup(resposta: AgendaSemana | null = SEMANA, hoje?: Date) {
    if (hoje) vi.setSystemTime(hoje);
    TestBed.configureTestingModule({
      imports: [Agenda],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    const fixture = TestBed.createComponent(Agenda);
    document.body.appendChild(fixture.nativeElement);
    fixture.detectChanges();
    http.expectOne('/api/procedimentos').flush(CATALOGO);
    if (resposta) {
      http.expectOne(URL(resposta === SEMANA ? '2026-10-26' : resposta.inicio)).flush(resposta);
    }
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  const botao = (root: HTMLElement, texto: string) =>
    Array.from(root.querySelectorAll<HTMLButtonElement>('button')).find(
      (b) => b.textContent!.includes(texto) || b.getAttribute('aria-label')?.startsWith(texto),
    )!;

  const mais = (root: HTMLElement, rotulo: string) =>
    root.querySelector<HTMLButtonElement>(`table.grade button.mais[aria-label="${rotulo}"]`)!;

  const celulaDe = (root: HTMLElement, texto: string) =>
    Array.from(root.querySelectorAll<HTMLTableCellElement>('table.grade td.celula')).find((c) =>
      c.textContent!.includes(texto),
    )!;

  it('abre na semana de hoje, com título do intervalo e uma coluna por dia útil', () => {
    const { root } = setup();
    expect(root.querySelector('.semana-titulo')!.textContent).toContain('26 a 30 de outubro de 2026');
    const colunas = Array.from(root.querySelectorAll('table.grade thead th.cabeca-dia'));
    expect(colunas.map((c) => c.textContent!.trim().replace(/\s+/g, ' '))).toEqual([
      'Seg 26',
      'Ter 27',
      'Qua 28 Fechado',
      'Qui 29',
      'Sex 30',
    ]);
    expect(root.querySelector('th.cabeca-dia.hoje')!.textContent).toContain('Seg 26');
  });

  it('no fim de semana, "hoje" abre a semana útil seguinte', () => {
    const { root } = setup(semana('2026-11-02'), new Date(2026, 10, 1, 9, 0)); // domingo 01/11
    expect(root.querySelector('.semana-titulo')!.textContent).toContain('2 a 6 de novembro de 2026');
  });

  it('a grade tem uma linha por passo de tempo, com rótulo de hora a cada 30 minutos', () => {
    const { root } = setup();
    const linhas = root.querySelectorAll('table.grade tbody tr');
    expect(linhas.length).toBe(60);
    const rotulos = Array.from(root.querySelectorAll('table.grade tbody th.hora'))
      .map((h) => h.textContent!.trim())
      .filter((t) => /^\d\d:\d\d$/.test(t));
    expect(rotulos.slice(0, 3)).toEqual(['08:00', '08:30', '09:00']);
    expect(rotulos.length).toBe(20);
  });

  it('a consulta vira um bloco que ocupa a sua duração em linhas', () => {
    const { root } = setup();
    const maria = celulaDe(root, 'Maria Silva');
    expect(maria.getAttribute('rowspan')).toBe('3'); // 30 min / passo de 10
    expect(maria.textContent).toContain('Limpeza');
    expect(maria.textContent).toContain('09:00–09:30');
    expect(maria.querySelector('.bloco')!.getAttribute('title')).toContain('dor ao mastigar');

    const joao = celulaDe(root, 'João Souza');
    expect(joao.getAttribute('rowspan')).toBe('4'); // canal: 40 min
    expect(joao.textContent).toContain('Canal');
    expect(joao.textContent).toContain('13:00–13:40');
  });

  it('o que está fora dos períodos fica hachurado: intervalo, fora do expediente e dia fechado', () => {
    const { root } = setup();
    const intervalo = root.querySelector('table.grade td.celula.intervalo')!;
    expect(intervalo.textContent).toContain('Intervalo');
    expect(intervalo.getAttribute('rowspan')).toBe('6'); // 12:00–13:00 na segunda

    const fechado = root.querySelector('table.grade td.celula.fechado')!;
    expect(fechado.textContent).toContain('Fechado');
    expect(fechado.getAttribute('rowspan')).toBe('60');

    const fora = Array.from(root.querySelectorAll('table.grade td.celula.fora')).map((c) => c.getAttribute('rowspan'));
    expect(fora).toContain('6'); // 08:00–09:00 na terça
    expect(fora).toContain('36'); // 12:00–18:00 na terça
  });

  it('o "+" só aparece nos livres agendáveis, com rótulo completo', () => {
    const { root } = setup();
    expect(mais(root, 'Adicionar paciente às 09:30, segunda-feira, 26 de outubro de 2026')).not.toBeNull();
    expect(mais(root, 'Adicionar paciente às 10:00, segunda-feira, 26 de outubro de 2026')).toBeNull(); // não agendável
    expect(mais(root, 'Adicionar paciente às 09:00, segunda-feira, 26 de outubro de 2026')).toBeNull(); // ocupado
    expect(root.querySelectorAll('table.grade button.mais').length).toBe(5);
  });

  it('a versão empilhada lista as consultas em ordem e os horários livres como chips', () => {
    const { root } = setup();
    const secoes = Array.from(root.querySelectorAll('.empilhado section.secao-dia'));
    expect(secoes.length).toBe(5);

    const segunda = secoes[0];
    const blocos = segunda.querySelectorAll('li.entrada-bloco');
    expect(blocos.length).toBe(2);
    expect(blocos[0].textContent).toContain('09:00–09:30');
    expect(blocos[0].textContent).toContain('Maria Silva');
    expect(blocos[0].textContent).toContain('Limpeza');
    expect(blocos[1].textContent).toContain('Canal');
    const chips = Array.from(segunda.querySelectorAll('button.chip-mais')).map((c) => c.textContent!.trim());
    expect(chips).toEqual(['＋ 09:30', '＋ 13:40']); // o 10:00 não é agendável
    expect(segunda.querySelector('li.intervalo')).not.toBeNull();

    expect(secoes[2].textContent).toContain('Fechado');
    expect(secoes[2].querySelector('li')).toBeNull();
  });

  it('montarEntradas junta livres seguidos num grupo e marca intervalos grandes', () => {
    const entradas = montarEntradas(
      dia('2026-10-26', [
        { hora: '08:00', minutosLivres: 20, agendavel: true },
        { hora: '08:10', minutosLivres: 10, agendavel: true },
        { hora: '08:20', consultaId: 1, nomePaciente: 'A', tipo: 'CANAL', duracaoMinutos: 40 },
        { hora: '13:00', minutosLivres: 20, agendavel: true },
      ]),
      10,
    );
    expect(entradas.map((e) => e.tipo)).toEqual(['livres', 'bloco', 'intervalo', 'livres']);
    expect(entradas[0].tipo === 'livres' && entradas[0].itens.length).toBe(2);
  });

  it('as setas mudam de semana e pedem /agenda/semana da semana nova', () => {
    const { fixture, root } = setup();
    botao(root, 'Próxima semana').click();
    http.expectOne(URL('2026-11-02')).flush(semana('2026-11-02', [dia('2026-11-02', [{ hora: '09:00', minutosLivres: 20 }])]));
    fixture.detectChanges();
    expect(root.querySelector('.semana-titulo')!.textContent).toContain('2 a 6 de novembro de 2026');

    botao(root, 'Semana anterior').click();
    botao(root, 'Semana anterior').click();
    http.expectOne(URL('2026-10-26')).flush(SEMANA);
    http.expectOne(URL('2026-10-19')).flush(semana('2026-10-19', []));
    fixture.detectChanges();
    expect(root.querySelector('.semana-titulo')!.textContent).toContain('19 a 23 de outubro de 2026');
  });

  it('ignora resposta atrasada de uma semana que já foi trocada', () => {
    const { fixture, root } = setup();
    botao(root, 'Próxima semana').click();
    const antiga = http.expectOne(URL('2026-11-02'));
    botao(root, 'Próxima semana').click();
    const atual = http.expectOne(URL('2026-11-09'));

    atual.flush(semana('2026-11-09', [dia('2026-11-09', [{ hora: '09:00', minutosLivres: 20 }])]));
    antiga.flush(semana('2026-11-02', [dia('2026-11-02', [{ hora: '15:00', minutosLivres: 20 }])]));
    fixture.detectChanges();

    expect(root.querySelector('.semana-titulo')!.textContent).toContain('9 a 13 de novembro');
    expect(root.textContent).not.toContain('15:00');
  });

  it('"Escolher data" leva à semana da data, destacando a coluna, e trocar de semana remove o destaque', () => {
    const { fixture, root } = setup();
    botao(root, 'Escolher data').click();
    fixture.detectChanges();
    expect(root.querySelector('[role=dialog] app-calendario')).not.toBeNull();

    root.querySelector<HTMLButtonElement>('button.dia[data-dia="2026-10-15"]')!.click();
    fixture.detectChanges();
    expect(root.querySelector('[role=dialog]')).toBeNull();

    http.expectOne(URL('2026-10-12')).flush(semana('2026-10-12', [dia('2026-10-14'), dia('2026-10-15', [{ hora: '09:00', minutosLivres: 20 }])]));
    fixture.detectChanges();
    expect(root.querySelector('.semana-titulo')!.textContent).toContain('12 a 16 de outubro de 2026');
    expect(root.querySelector('th.cabeca-dia.destacado')!.textContent).toContain('Qui 15');

    botao(root, 'Próxima semana').click();
    http.expectOne(URL('2026-10-19')).flush(semana('2026-10-19', [dia('2026-10-19', [{ hora: '09:00', minutosLivres: 20 }])]));
    fixture.detectChanges();
    expect(root.querySelector('.destacado')).toBeNull();
  });

  it('escolher no calendário um dia da semana atual só destaca a coluna, sem nova requisição', () => {
    const { fixture, root } = setup();
    botao(root, 'Escolher data').click();
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('button.dia[data-dia="2026-10-28"]')!.click();
    fixture.detectChanges();
    http.expectNone(URL('2026-10-26'));
    expect(root.querySelector('th.cabeca-dia.destacado')!.textContent).toContain('Qua 28');
  });

  it('"Hoje" volta à semana atual e fica desabilitado nela', () => {
    const { fixture, root } = setup();
    expect(botao(root, 'Hoje').disabled).toBe(true);
    botao(root, 'Próxima semana').click();
    http.expectOne(URL('2026-11-02')).flush(semana('2026-11-02', []));
    fixture.detectChanges();
    expect(botao(root, 'Hoje').disabled).toBe(false);

    botao(root, 'Hoje').click();
    http.expectOne(URL('2026-10-26')).flush(SEMANA);
    fixture.detectChanges();
    expect(root.querySelector('.semana-titulo')!.textContent).toContain('26 a 30 de outubro');
  });

  it('semana inteira fechada mostra uma mensagem clara', () => {
    const fechada = semana('2026-10-26', SEMANA.dias.map((d) => dia(d.data, [], [], true)));
    const { root } = setup(fechada);
    expect(root.textContent).toContain('A clínica não abre nesta semana');
    expect(root.querySelector('table.grade')).toBeNull();
  });

  it('semana sem consultas avisa, mas mantém os horários livres', () => {
    const { root } = setup(semana('2026-10-26', [dia('2026-10-26', [{ hora: '09:00', minutosLivres: 20, agendavel: true }])]));
    expect(root.textContent).toContain('Nenhuma consulta marcada nesta semana.');
    expect(root.querySelectorAll('table.grade button.mais').length).toBe(1);
  });

  it('mostra o esqueleto enquanto carrega', () => {
    const { root } = setup(null);
    expect(root.querySelector('[aria-busy=true]')).not.toBeNull();
    expect(root.querySelectorAll('li.esqueleto').length).toBeGreaterThan(0);
  });

  it('erro mostra a mensagem com "Tentar novamente"', () => {
    const { fixture, root } = setup(null);
    http.expectOne(URL('2026-10-26')).flush(null, { status: 500, statusText: 'Erro' });
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')!.textContent).toContain('erro inesperado');

    botao(root, 'Tentar novamente').click();
    http.expectOne(URL('2026-10-26')).flush(SEMANA);
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')).toBeNull();
    expect(root.querySelectorAll('table.grade tbody tr').length).toBe(60);
  });

  it('Voltar leva ao início', () => {
    const { root } = setup();
    const nav = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    botao(root, 'Voltar').click();
    expect(nav).toHaveBeenCalledWith('/inicio');
  });

  describe('adição rápida', () => {
    const ROTULO = 'Adicionar paciente às 09:30, segunda-feira, 26 de outubro de 2026';

    function abrir() {
      const ctx = setup();
      const gatilho = mais(ctx.root, ROTULO);
      gatilho.focus();
      gatilho.click();
      ctx.fixture.detectChanges();
      return { ...ctx, gatilho };
    }

    const campo = (root: HTMLElement) => root.querySelector<HTMLInputElement>('#nome-paciente')!;
    const tipoSelect = (root: HTMLElement) => root.querySelector<HTMLSelectElement>('#tipo-consulta')!;
    const digitar = (root: HTMLElement, valor: string) => {
      const c = campo(root);
      c.value = valor;
      c.dispatchEvent(new Event('input'));
    };
    const obs = (root: HTMLElement, valor: string) => {
      const c = root.querySelector<HTMLTextAreaElement>('#obs-consulta')!;
      c.value = valor;
      c.dispatchEvent(new Event('input'));
    };
    const trocarTipo = (root: HTMLElement, codigo: string) => {
      const s = tipoSelect(root);
      s.value = codigo;
      s.dispatchEvent(new Event('change'));
    };
    const enviar = (fixture: { detectChanges(): void }, root: HTMLElement) => {
      root.querySelector('form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    };

    it('abre o formulário com dia, horário e intervalo da avaliação, campo focado', async () => {
      const { fixture, root } = abrir();
      await fixture.whenStable();
      expect(root.querySelector('[role=dialog] .quando')!.textContent).toContain(
        '09:30 – 09:50, segunda-feira, 26 de outubro de 2026',
      );
      expect(document.activeElement).toBe(campo(root));
    });

    it('lista todos os procedimentos e desabilita os que não cabem no tempo livre', () => {
      const { root } = abrir(); // 09:30 tem 30 min livres
      const opcoes = Array.from(tipoSelect(root).options);
      expect(opcoes.map((o) => o.value)).toEqual(['AVALIACAO', 'CANAL', 'LIMPEZA', 'EXTRACAO', 'OUTROS']);
      expect(opcoes.find((o) => o.value === 'AVALIACAO')!.textContent).toContain('Avaliação · 20 min');
      expect(opcoes.map((o) => o.disabled)).toEqual([false, true, false, false, false]);
      expect(opcoes[1].textContent).toContain('cabe até 30 min');
      expect(tipoSelect(root).value).toBe('AVALIACAO');
    });

    it('trocar o tipo atualiza o intervalo mostrado', () => {
      const { fixture, root } = abrir();
      trocarTipo(root, 'LIMPEZA');
      fixture.detectChanges();
      expect(root.querySelector('.quando')!.textContent).toContain('09:30 – 10:00');
    });

    it('nome vazio ou só com espaços mostra erro e não envia', () => {
      const { fixture, root } = abrir();
      digitar(root, '   ');
      enviar(fixture, root);
      expect(root.querySelector('#erro-nome')!.textContent).toContain('Informe o nome');
      http.expectNone(URL_CRIAR);
    });

    it('nome com mais de 150 e observações com mais de 500 caracteres mostram erro e não enviam', () => {
      const { fixture, root } = abrir();
      digitar(root, 'a'.repeat(151));
      obs(root, 'b'.repeat(501));
      fixture.detectChanges();
      expect(root.querySelector('.contador')!.textContent).toContain('501/500');
      enviar(fixture, root);
      expect(root.querySelector('#erro-nome')!.textContent).toContain('150');
      expect(root.textContent).toContain('no máximo 500');
      http.expectNone(URL_CRIAR);
    });

    it('Esc cancela e devolve o foco ao "+"', () => {
      const { fixture, root, gatilho } = abrir();
      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      fixture.detectChanges();
      expect(root.querySelector('form')).toBeNull();
      expect(document.activeElement).toBe(gatilho);
    });

    it('Cancelar fecha o formulário', () => {
      const { fixture, root } = abrir();
      botao(root, 'Cancelar').click();
      fixture.detectChanges();
      expect(root.querySelector('form')).toBeNull();
    });

    it('envia nome, tipo e observações; mostra o aviso e recarrega a semana sem esqueleto', () => {
      const { fixture, root } = abrir();
      digitar(root, '  Ana Paula  ');
      trocarTipo(root, 'LIMPEZA');
      obs(root, '  dor  ');
      enviar(fixture, root);

      const req = http.expectOne(URL_CRIAR);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual({
        dataHora: '2026-10-26T09:30:00',
        tipo: 'LIMPEZA',
        nomePaciente: 'Ana Paula',
        observacoes: 'dor',
      });
      req.flush({ id: 9, dataHora: '2026-10-26T09:30:00', tipo: 'LIMPEZA', duracaoMinutos: 30, observacoes: 'dor' });
      fixture.detectChanges();

      expect(root.querySelector('form')).toBeNull();
      expect(root.querySelector('[role=status]')!.textContent).toContain('Paciente adicionado às 09:30');
      expect(root.querySelector('table.grade')).not.toBeNull(); // a grade segue na tela durante a recarga

      const dias = structuredClone(SEMANA.dias);
      dias[0].itens[1] = { hora: '09:30', consultaId: 9, nomePaciente: 'Ana Paula', tipo: 'LIMPEZA', duracaoMinutos: 30 };
      http.expectOne(URL('2026-10-26')).flush({ ...SEMANA, dias });
      fixture.detectChanges();
      expect(celulaDe(root, 'Ana Paula').getAttribute('rowspan')).toBe('3');
    });

    it('sem observações o corpo não leva o campo e o tipo padrão é avaliação', () => {
      const { fixture, root } = abrir();
      digitar(root, 'Ana');
      enviar(fixture, root);
      expect(http.expectOne(URL_CRIAR).request.body).toEqual({
        dataHora: '2026-10-26T09:30:00',
        tipo: 'AVALIACAO',
        nomePaciente: 'Ana',
      });
    });

    it('bloqueia o duplo envio enquanto a requisição está em andamento', () => {
      const { fixture, root } = abrir();
      digitar(root, 'Ana');
      enviar(fixture, root);
      enviar(fixture, root);
      expect(http.match(URL_CRIAR).length).toBe(1);
      expect(botao(root, 'Adicionando').disabled).toBe(true);
    });

    it('409 mostra mensagem no formulário e recarrega a semana', () => {
      const { fixture, root } = abrir();
      digitar(root, 'Ana');
      enviar(fixture, root);
      http.expectOne(URL_CRIAR).flush({ detail: 'Já existe uma consulta agendada neste horário.' }, { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();
      expect(root.querySelector('form [role=alert]')!.textContent).toContain('Já existe uma consulta');
      expect(campo(root).value).toBe('Ana');

      const dias = structuredClone(SEMANA.dias);
      dias[0].itens[1] = { hora: '09:30', consultaId: 8, nomePaciente: 'Outro', tipo: 'AVALIACAO', duracaoMinutos: 20 };
      http.expectOne(URL('2026-10-26')).flush({ ...SEMANA, dias });
      fixture.detectChanges();
      expect(botao(root, 'Adicionar').disabled).toBe(true); // horário já ocupado
    });

    it('400 mostra mensagem clara e recarrega a semana', () => {
      const { fixture, root } = abrir();
      digitar(root, 'Ana');
      enviar(fixture, root);
      http.expectOne(URL_CRIAR).flush({ detail: 'Horário inválido.' }, { status: 400, statusText: 'Bad Request' });
      fixture.detectChanges();
      expect(root.querySelector('form [role=alert]')!.textContent).toContain('não está mais disponível');
      http.expectOne(URL('2026-10-26')).flush(SEMANA);
    });

    it('erros de campo do servidor (nomePaciente, tipo, observacoes) aparecem nos campos', () => {
      const { fixture, root } = abrir();
      digitar(root, 'Ana');
      enviar(fixture, root);
      http.expectOne(URL_CRIAR).flush(
        { detail: 'Dados inválidos', errors: { nomePaciente: 'Nome inválido.', tipo: 'Procedimento inválido.', observacoes: 'Muito longo.' } },
        { status: 400, statusText: 'Bad Request' },
      );
      fixture.detectChanges();
      expect(root.querySelector('#erro-nome')!.textContent).toContain('Nome inválido.');
      expect(root.querySelector('#erro-tipo')!.textContent).toContain('Procedimento inválido.');
      expect(root.textContent).toContain('Muito longo.');
      http.expectNone(URL('2026-10-26'));
    });

    it('outros erros mostram a mensagem e mantêm o nome digitado', () => {
      const { fixture, root } = abrir();
      digitar(root, 'Ana');
      enviar(fixture, root);
      http.expectOne(URL_CRIAR).flush(null, { status: 500, statusText: 'Erro' });
      fixture.detectChanges();
      expect(root.querySelector('form [role=alert]')!.textContent).toContain('erro inesperado');
      expect(campo(root).value).toBe('Ana');
      expect(botao(root, 'Adicionar').disabled).toBe(false);
    });

    it('trocar de semana fecha o formulário', () => {
      const { fixture, root } = abrir();
      botao(root, 'Próxima semana').click();
      fixture.detectChanges();
      expect(root.querySelector('form')).toBeNull();
      http.expectOne(URL('2026-11-02')).flush(semana('2026-11-02', []));
    });

    it('pelo chip da versão empilhada abre o mesmo formulário', () => {
      const { fixture, root } = setup();
      root.querySelector<HTMLButtonElement>('.empilhado button.chip-mais')!.click();
      fixture.detectChanges();
      expect(root.querySelector('[role=dialog] .quando')!.textContent).toContain('09:30');
    });
  });
});
