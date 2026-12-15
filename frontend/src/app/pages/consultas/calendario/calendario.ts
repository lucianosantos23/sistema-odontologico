import { Component, ElementRef, Injector, afterNextRender, computed, inject, input, model, output, signal } from '@angular/core';
import { DiaDisponibilidade } from '../../../core/models/consulta.models';
import {
  dataLonga,
  diasDoMes,
  fromIso,
  hojeIso,
  mesAtual,
  mesDe,
  somarDias,
  somarMeses,
  somarMesesNoDia,
  tituloDoMes,
} from '../../../core/utils/datas';

type EstadoDia = 'livre' | 'indisponivel' | 'carregando';

interface Celula {
  data: string;
  numero: number;
  estado: EstadoDia;
}

const DIAS_DA_SEMANA = [
  { abrev: 'D', nome: 'domingo' },
  { abrev: 'S', nome: 'segunda-feira' },
  { abrev: 'T', nome: 'terça-feira' },
  { abrev: 'Q', nome: 'quarta-feira' },
  { abrev: 'Q', nome: 'quinta-feira' },
  { abrev: 'S', nome: 'sexta-feira' },
  { abrev: 'S', nome: 'sábado' },
];

/** Passo, em dias, de cada tecla de seta. */
const PASSO_DAS_SETAS: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 };

/**
 * Calendário mensal. Dias sem horários (lotados, passados, fechados) ficam desabilitados com uma
 * bolinha vermelha; a navegação por teclado segue o padrão "grid" (roving tabindex).
 */
@Component({
  selector: 'app-calendario',
  templateUrl: './calendario.html',
  styleUrl: './calendario.css',
})
export class Calendario {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  /** Mês exibido (aaaa-MM); o pai reage a mudanças por `(mesChange)`. */
  readonly mes = model.required<string>();
  readonly dias = input<DiaDisponibilidade[]>([]);
  readonly carregando = input(false);
  /** Dia selecionado (aaaa-MM-dd). */
  readonly selecionada = input<string | null>(null);
  readonly selecionar = output<string>();
  /**
   * Fluxo do paciente (padrão): mês mínimo = atual e dias sem horário desabilitados. Desligado, qualquer
   * dia é selecionável (agenda do dentista) e `dias`/`carregando` são ignorados.
   */
  readonly restringir = input(true);

  protected readonly hoje = hojeIso();
  protected readonly mesMinimo = mesAtual();
  protected readonly diasDaSemana = DIAS_DA_SEMANA;
  protected readonly titulo = computed(() => tituloDoMes(this.mes()));
  protected readonly podeVoltar = computed(() => !this.restringir() || this.mes() > this.mesMinimo);

  /** Dia escolhido pelo usuário com o teclado/mouse; o efetivo é `focavel`. */
  private readonly focado = signal<string | null>(null);

  protected readonly focavel = computed(() => {
    const mes = this.mes();
    const candidatos = [this.focado(), this.selecionada(), this.hoje];
    return candidatos.find((d): d is string => !!d && mesDe(d) === mes) ?? `${mes}-01`;
  });

  private readonly disponiveis = computed(() => new Map(this.dias().map((d) => [d.data, d.temHorarios])));

  protected readonly semanas = computed<(Celula | null)[][]>(() => {
    const mes = this.mes();
    const restringir = this.restringir();
    const carregando = restringir && this.carregando();
    const mapa = this.disponiveis();
    const dias = diasDoMes(mes);

    const celulas: (Celula | null)[] = Array<null>(fromIso(dias[0]).getDay()).fill(null);
    for (const data of dias) {
      const estado: EstadoDia = carregando ? 'carregando' : !restringir || mapa.get(data) ? 'livre' : 'indisponivel';
      celulas.push({ data, numero: Number(data.slice(8)), estado });
    }
    while (celulas.length % 7 !== 0) celulas.push(null);

    return Array.from({ length: celulas.length / 7 }, (_, i) => celulas.slice(i * 7, i * 7 + 7));
  });

  protected rotulo(c: Celula): string {
    if (!this.restringir()) return `${dataLonga(c.data)}${c.data === this.hoje ? ', hoje' : ''}`;
    const situacao =
      c.estado === 'livre' ? 'horários disponíveis' : c.estado === 'carregando' ? 'carregando' : 'sem horários disponíveis';
    return `${dataLonga(c.data)}${c.data === this.hoje ? ', hoje' : ''}, ${situacao}`;
  }

  protected clicar(c: Celula): void {
    this.focado.set(c.data);
    if (c.estado === 'livre') this.selecionar.emit(c.data);
  }

  protected mudarMes(delta: number): void {
    const novo = somarMeses(this.mes(), delta);
    if (this.restringir() && novo < this.mesMinimo) return;
    this.mes.set(novo);
  }

  protected irParaHoje(): void {
    this.focado.set(this.hoje);
    this.mes.set(this.mesMinimo);
    this.focarDia();
  }

  protected teclado(event: KeyboardEvent): void {
    if (event.ctrlKey || event.altKey || event.metaKey) return;

    let destino: string | null = null;
    const atual = this.focavel();
    if (event.key in PASSO_DAS_SETAS) destino = somarDias(atual, PASSO_DAS_SETAS[event.key]);
    else if (event.key === 'PageUp') destino = somarMesesNoDia(atual, -1);
    else if (event.key === 'PageDown') destino = somarMesesNoDia(atual, 1);
    if (destino === null) return;

    event.preventDefault();
    if (this.restringir() && mesDe(destino) < this.mesMinimo) return; // não navega para meses passados
    this.focado.set(destino);
    if (mesDe(destino) !== this.mes()) this.mes.set(mesDe(destino));
    this.focarDia();
  }

  /** Move o foco do navegador para o dia focável depois que o calendário for redesenhado. */
  private focarDia(): void {
    afterNextRender(
      () => this.host.nativeElement.querySelector<HTMLElement>('button.dia[tabindex="0"]')?.focus(),
      { injector: this.injector },
    );
  }
}
