import { HttpErrorResponse } from '@angular/common/http';
import {
  Component,
  ElementRef,
  HostListener,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { Router } from '@angular/router';
import { APP_ROUTES } from '../../core/config/app-settings';
import { AgendaDia, AgendaItem, AgendaSemana, PeriodoAgenda } from '../../core/models/consulta.models';
import { parseConsultaError } from '../../core/services/api-error';
import { ConsultasApi } from '../../core/services/consultas-api';
import { ProcedimentosService } from '../../core/services/procedimentos.service';
import {
  dataLongaComSemana,
  hojeIso,
  mesDe,
  rotuloColuna,
  rotuloSemana,
  segundaDaSemana,
  somarDias,
  somarMinutos,
} from '../../core/utils/datas';
import { Calendario } from '../consultas/calendario/calendario';

/** Parte de uma coluna da grade (um dia): consulta, horário livre ou trecho sem atendimento. */
export interface Segmento {
  /** Linha inicial (0 = primeira linha da grade) e quantas linhas ocupa. */
  linha: number;
  span: number;
  tipo: 'ocupado' | 'livre' | 'vazio' | 'fora' | 'intervalo' | 'fechado';
  item?: AgendaItem;
  dia: string;
}

/** Uma linha da grade (um passo de tempo): rótulo da hora e os segmentos que começam nela. */
export interface LinhaGrade {
  rotulo: string | null;
  celulas: Segmento[];
}

/** Item da lista de um dia na visão estreita: uma consulta, horários livres seguidos ou um intervalo. */
export type EntradaDia =
  | { tipo: 'bloco'; item: AgendaItem }
  | { tipo: 'livres'; itens: AgendaItem[] }
  | { tipo: 'intervalo'; de: string; ate: string };

export interface SecaoDia {
  dia: AgendaDia;
  entradas: EntradaDia[];
}

/** Horário escolhido para adicionar um paciente. */
interface Adicao {
  dia: string;
  hora: string;
}

/** Lacuna (em minutos) entre o fim de uma entrada e o início da seguinte a partir da qual vira "Intervalo". */
const LACUNA_DE_INTERVALO = 60;

/** Mesmo limite de Consulta.NOME_PACIENTE_MAX e OBSERVACOES_MAX no backend. */
export const NOME_PACIENTE_MAX = 150;
export const OBSERVACOES_MAX = 500;

const TIPO_INICIAL = 'AVALIACAO';

const minutos = (hora: string) => Number(hora.slice(0, 2)) * 60 + Number(hora.slice(3, 5));
const hhmm = (total: number) => `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;

/** Agenda semanal (segunda a sexta) do dentista: grade proporcional ao tempo e adição rápida de consulta. */
@Component({
  selector: 'app-agenda',
  imports: [Calendario],
  templateUrl: './agenda.html',
  styleUrls: ['../../shared/page.css', './agenda.css'],
})
export class Agenda {
  private readonly api = inject(ConsultasApi);
  private readonly router = inject(Router);
  private readonly injector = inject(Injector);
  protected readonly procedimentos = inject(ProcedimentosService);

  protected readonly NOME_PACIENTE_MAX = NOME_PACIENTE_MAX;
  protected readonly OBSERVACOES_MAX = OBSERVACOES_MAX;
  protected readonly rotuloColuna = rotuloColuna;
  protected readonly hoje = hojeIso();

  /** Segunda-feira da semana exibida. */
  protected readonly semanaRef = signal(segundaDaSemana(hojeIso()));
  /** Dia escolhido no calendário, destacado até o usuário trocar de semana. */
  protected readonly diaDestacado = signal<string | null>(null);
  protected readonly agenda = signal<AgendaSemana | null>(null);
  protected readonly carregando = signal(true);
  protected readonly erro = signal<string | null>(null);

  protected readonly calendarioAberto = signal(false);
  protected readonly mesCalendario = signal(mesDe(this.semanaRef()));

  protected readonly esqueleto = Array.from({ length: 8 }, (_, i) => i);
  protected readonly rotulo = computed(() => rotuloSemana(this.semanaRef()));
  protected readonly ehSemanaAtual = computed(() => this.semanaRef() === segundaDaSemana(hojeIso()));

  protected readonly dias = computed<AgendaDia[]>(() => this.agenda()?.dias ?? []);

  /** Grade por tempo: uma linha por passo, do primeiro ao último horário da semana. */
  protected readonly grade = computed<LinhaGrade[]>(() => montarGrade(this.agenda()));

  protected readonly secoes = computed<SecaoDia[]>(() => {
    const passo = this.agenda()?.passoMinutos ?? 10;
    return this.dias().map((dia) => ({ dia, entradas: montarEntradas(dia, passo) }));
  });

  protected readonly semConsultas = computed(
    () => !!this.agenda() && !this.dias().some((d) => d.itens.some((i) => i.consultaId != null)),
  );

  protected readonly semanaFechada = computed(() => {
    const dias = this.dias();
    return dias.length > 0 && dias.every((d) => d.fechado);
  });

  // ---- adição rápida ----
  protected readonly adicao = signal<Adicao | null>(null);
  protected readonly nome = signal('');
  protected readonly tipo = signal(TIPO_INICIAL);
  protected readonly observacoes = signal('');
  protected readonly errosCampo = signal<Record<string, string>>({});
  protected readonly erroForm = signal<string | null>(null);
  protected readonly enviando = signal(false);
  protected readonly sucesso = signal<string | null>(null);
  private gatilho: HTMLElement | null = null;
  private readonly campoNome = viewChild<ElementRef<HTMLInputElement>>('campoNome');

  /** Item livre do horário do formulário na agenda carregada (undefined se já foi ocupado ou sumiu). */
  private readonly itemDaAdicao = computed(() => {
    const a = this.adicao();
    if (!a) return undefined;
    const item = this.dias().find((d) => d.data === a.dia)?.itens.find((i) => i.hora === a.hora);
    return item && item.consultaId == null ? item : undefined;
  });

  /** Quanto tempo contínuo o horário clicado tem livre. */
  protected readonly minutosLivres = computed(() => this.itemDaAdicao()?.minutosLivres ?? 0);
  protected readonly horarioDisponivel = computed(() => this.itemDaAdicao()?.agendavel === true);

  /** Duração e fim do procedimento escolhido, para mostrar o intervalo que será ocupado. */
  protected readonly duracaoEscolhida = computed(() => this.procedimentos.minutosDe(this.tipo()));
  protected readonly rotuloAdicao = computed(() => {
    const a = this.adicao();
    if (!a) return '';
    const duracao = this.duracaoEscolhida();
    const intervalo = duracao ? `${a.hora} – ${somarMinutos(a.hora, duracao)}` : a.hora;
    return `${intervalo}, ${dataLongaComSemana(a.dia)}`;
  });

  protected readonly tipoCabe = computed(() => {
    const duracao = this.duracaoEscolhida();
    return !!duracao && duracao <= this.minutosLivres();
  });

  constructor() {
    this.procedimentos.carregar();
    this.carregar(this.semanaRef());
  }

  protected mudarSemana(delta: number): void {
    this.irPara(somarDias(this.semanaRef(), delta * 7), null);
  }

  protected irParaHoje(): void {
    this.irPara(segundaDaSemana(hojeIso()), null);
  }

  protected recarregar(): void {
    this.carregar(this.semanaRef());
  }

  private irPara(segunda: string, destacado: string | null): void {
    this.fecharAdicao(false);
    this.sucesso.set(null);
    this.diaDestacado.set(destacado);
    this.semanaRef.set(segunda);
    this.carregar(segunda);
  }

  @HostListener('document:keydown.escape')
  protected escape(): void {
    if (this.adicao()) this.fecharAdicao(true);
    else this.fecharCalendario();
  }

  protected abrirCalendario(): void {
    this.mesCalendario.set(mesDe(this.semanaRef()));
    this.calendarioAberto.set(true);
  }

  protected fecharCalendario(): void {
    this.calendarioAberto.set(false);
  }

  protected escolherData(data: string): void {
    this.fecharCalendario();
    const segunda = segundaDaSemana(data);
    if (segunda === this.semanaRef()) {
      this.diaDestacado.set(data);
    } else {
      this.irPara(segunda, data);
    }
  }

  protected rotuloAdicionar(dia: string, hora: string): string {
    return `Adicionar paciente às ${hora}, ${dataLongaComSemana(dia)}`;
  }

  protected intervaloDe(item: AgendaItem): string {
    return `${item.hora}–${somarMinutos(item.hora, item.duracaoMinutos ?? 0)}`;
  }

  protected tituloDoBloco(item: AgendaItem): string {
    const partes = [item.nomePaciente, this.procedimentos.nomeDe(item.tipo), this.intervaloDe(item)];
    if (item.observacoes) partes.push(item.observacoes);
    return partes.join(' — ');
  }

  protected voltar(): void {
    this.router.navigateByUrl(`/${APP_ROUTES.afterLogin}`);
  }

  protected abrirAdicao(dia: string, hora: string, evento: Event): void {
    const livres = this.dias().find((d) => d.data === dia)?.itens.find((i) => i.hora === hora)?.minutosLivres ?? 0;
    this.gatilho = evento.currentTarget as HTMLElement;
    this.nome.set('');
    this.observacoes.set('');
    this.errosCampo.set({});
    this.erroForm.set(null);
    this.sucesso.set(null);
    this.tipo.set(this.tipoInicial(livres));
    this.adicao.set({ dia, hora });
    afterNextRender(() => this.campoNome()?.nativeElement.focus(), { injector: this.injector });
  }

  /** Avaliação se couber; senão o primeiro procedimento que couber no tempo livre. */
  private tipoInicial(livres: number): string {
    const cabe = (codigo: string) => (this.procedimentos.minutosDe(codigo) ?? Infinity) <= livres;
    if (cabe(TIPO_INICIAL)) return TIPO_INICIAL;
    return this.procedimentos.lista().find((p) => p.minutos <= livres)?.codigo ?? TIPO_INICIAL;
  }

  protected fecharAdicao(devolverFoco: boolean): void {
    if (!this.adicao()) return;
    this.adicao.set(null);
    this.enviando.set(false);
    if (devolverFoco && this.gatilho?.isConnected) this.gatilho.focus();
    this.gatilho = null;
  }

  protected digitarNome(valor: string): void {
    this.nome.set(valor);
    this.limparErro('nomePaciente');
  }

  protected escolherTipo(valor: string): void {
    this.tipo.set(valor);
    this.limparErro('tipo');
  }

  protected digitarObservacoes(valor: string): void {
    this.observacoes.set(valor);
    this.limparErro('observacoes');
  }

  private limparErro(campo: string): void {
    this.errosCampo.update(({ [campo]: _, ...resto }) => resto);
    this.erroForm.set(null);
  }

  protected confirmarAdicao(): void {
    const a = this.adicao();
    if (!a || this.enviando()) return;

    const nome = this.nome().trim();
    const observacoes = this.observacoes().trim();
    const erros: Record<string, string> = {};
    if (!nome) erros['nomePaciente'] = 'Informe o nome do paciente.';
    else if (nome.length > NOME_PACIENTE_MAX) erros['nomePaciente'] = `O nome deve ter no máximo ${NOME_PACIENTE_MAX} caracteres.`;
    if (observacoes.length > OBSERVACOES_MAX) erros['observacoes'] = `As observações devem ter no máximo ${OBSERVACOES_MAX} caracteres.`;
    if (!this.tipoCabe()) erros['tipo'] = 'Este procedimento não cabe no tempo livre deste horário.';
    if (Object.keys(erros).length) {
      this.errosCampo.set(erros);
      return;
    }

    this.enviando.set(true);
    const semana = this.semanaRef();
    this.api
      .criar({
        dataHora: `${a.dia}T${a.hora}:00`,
        tipo: this.tipo(),
        nomePaciente: nome,
        ...(observacoes ? { observacoes } : {}),
      })
      .subscribe({
        next: () => {
          this.fecharAdicao(true);
          this.sucesso.set(`Paciente adicionado às ${a.hora}, ${dataLongaComSemana(a.dia)}.`);
          this.carregar(semana, true);
        },
        error: (err) => {
          this.enviando.set(false);
          const info = parseConsultaError(err);
          const campos = ['nomePaciente', 'tipo', 'observacoes'].filter((c) => info.fieldErrors[c]);
          if (campos.length) {
            this.errosCampo.set(Object.fromEntries(campos.map((c) => [c, info.fieldErrors[c]])));
            return;
          }
          const status = err instanceof HttpErrorResponse ? err.status : 0;
          if (status === 409) {
            this.erroForm.set(info.message || 'Este horário acabou de ser ocupado.');
            this.carregar(semana, true);
          } else if (status === 400) {
            this.erroForm.set('Este horário não está mais disponível para agendamento. A agenda foi atualizada.');
            this.carregar(semana, true);
          } else {
            this.erroForm.set(info.message);
          }
        },
      });
  }

  /** Em segundo plano (`silencioso`) a grade atual permanece na tela até a resposta chegar. */
  private carregar(segunda: string, silencioso = false): void {
    if (!silencioso) {
      this.agenda.set(null);
      this.carregando.set(true);
      this.erro.set(null);
    }
    this.api.agendaSemana(segunda).subscribe({
      next: (agenda) => {
        if (this.semanaRef() !== segunda) return; // o usuário já trocou de semana
        this.agenda.set(agenda);
        this.carregando.set(false);
      },
      error: (err) => {
        if (this.semanaRef() !== segunda || silencioso) return;
        this.agenda.set(null);
        this.erro.set(parseConsultaError(err).message);
        this.carregando.set(false);
      },
    });
  }
}

/**
 * Monta a grade proporcional ao tempo: uma linha por passo. Cada coluna (dia) é dividida em segmentos que
 * cobrem todas as linhas sem sobrepor (consulta, horário livre, intervalo ou fora do expediente).
 */
export function montarGrade(agenda: AgendaSemana | null): LinhaGrade[] {
  if (!agenda) return [];
  const passo = agenda.passoMinutos;
  let inicio = Infinity;
  let fim = -Infinity;
  for (const dia of agenda.dias) {
    for (const p of dia.periodos) {
      inicio = Math.min(inicio, minutos(p.inicio));
      fim = Math.max(fim, minutos(p.fim));
    }
    for (const item of dia.itens) {
      inicio = Math.min(inicio, minutos(item.hora));
      fim = Math.max(fim, minutos(item.hora) + (item.duracaoMinutos ?? passo));
    }
  }
  if (!Number.isFinite(inicio)) return [];
  inicio = Math.floor(inicio / passo) * passo;
  const total = Math.ceil((fim - inicio) / passo);

  const porDia = agenda.dias.map((dia) => segmentosDoDia(dia, inicio, passo, total));
  return Array.from({ length: total }, (_, linha) => {
    const hora = inicio + linha * passo;
    return {
      rotulo: hora % 30 === 0 ? hhmm(hora) : null,
      celulas: porDia.map((segs) => segs.get(linha)).filter((s): s is Segmento => !!s),
    };
  });
}

function segmentosDoDia(dia: AgendaDia, inicio: number, passo: number, total: number): Map<number, Segmento> {
  const cobertura: (Segmento | 'continua' | null)[] = Array(total).fill(null);
  const linhaDe = (hora: string) => Math.floor((minutos(hora) - inicio) / passo);

  // Consultas primeiro: ocupam ceil(duração / passo) linhas a partir do início (arredondado para baixo)
  for (const item of dia.itens.filter((i) => i.consultaId != null)) {
    const linha = linhaDe(item.hora);
    const span = Math.max(1, Math.ceil((item.duracaoMinutos ?? passo) / passo));
    if (cobertura[linha] !== null) continue;
    let ocupadas = 1;
    while (ocupadas < span && linha + ocupadas < total && cobertura[linha + ocupadas] === null) ocupadas++;
    cobertura[linha] = { linha, span: ocupadas, tipo: 'ocupado', item, dia: dia.data };
    for (let k = 1; k < ocupadas; k++) cobertura[linha + k] = 'continua';
  }
  for (const item of dia.itens.filter((i) => i.consultaId == null)) {
    const linha = linhaDe(item.hora);
    if (cobertura[linha] === null) cobertura[linha] = { linha, span: 1, tipo: 'livre', item, dia: dia.data };
  }

  const dentroDePeriodo = (linha: number) => {
    const hora = inicio + linha * passo;
    return dia.periodos.some((p: PeriodoAgenda) => hora >= minutos(p.inicio) && hora < minutos(p.fim));
  };
  const primeiroInicio = dia.periodos.length ? minutos(dia.periodos[0].inicio) : Infinity;
  const ultimoFim = dia.periodos.length ? minutos(dia.periodos[dia.periodos.length - 1].fim) : -Infinity;
  const tipoVazio = (linha: number): Segmento['tipo'] => {
    if (dia.fechado) return 'fechado';
    if (dentroDePeriodo(linha)) return 'vazio';
    const hora = inicio + linha * passo;
    return hora >= primeiroInicio && hora < ultimoFim ? 'intervalo' : 'fora';
  };

  const segmentos = new Map<number, Segmento>();
  for (let linha = 0; linha < total; ) {
    const atual = cobertura[linha];
    if (atual && atual !== 'continua') {
      segmentos.set(linha, atual);
      linha += atual.span;
      continue;
    }
    const tipo = tipoVazio(linha);
    let span = 1;
    // Trechos sem atendimento se juntam num bloco só; "vazio" (dentro do expediente) fica linha a linha
    while (
      tipo !== 'vazio' &&
      linha + span < total &&
      cobertura[linha + span] === null &&
      tipoVazio(linha + span) === tipo
    ) {
      span++;
    }
    segmentos.set(linha, { linha, span, tipo, dia: dia.data });
    linha += span;
  }
  return segmentos;
}

/** Entradas da visão estreita: consultas em ordem, horários livres agendáveis agrupados e intervalos. */
export function montarEntradas(dia: AgendaDia, passo: number): EntradaDia[] {
  const entradas: EntradaDia[] = [];
  let fimAnterior: number | null = null;
  for (const item of dia.itens) {
    const inicio = minutos(item.hora);
    if (fimAnterior !== null && inicio - fimAnterior >= LACUNA_DE_INTERVALO) {
      entradas.push({ tipo: 'intervalo', de: hhmm(fimAnterior), ate: item.hora });
    }
    fimAnterior = inicio + (item.consultaId != null ? (item.duracaoMinutos ?? passo) : passo);

    if (item.consultaId != null) {
      entradas.push({ tipo: 'bloco', item });
    } else if (item.agendavel === true) {
      const ultima = entradas[entradas.length - 1];
      if (ultima?.tipo === 'livres') ultima.itens.push(item);
      else entradas.push({ tipo: 'livres', itens: [item] });
    }
  }
  return entradas;
}
