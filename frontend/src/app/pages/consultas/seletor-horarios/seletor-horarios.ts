import { Component, computed, input, output } from '@angular/core';
import { dataPorExtenso } from '../../../core/utils/datas';

/** Horários livres do dia selecionado, com navegação para o dia anterior/próximo com vaga. */
@Component({
  selector: 'app-seletor-horarios',
  templateUrl: './seletor-horarios.html',
  styleUrl: './seletor-horarios.css',
})
export class SeletorHorarios {
  /** Dia exibido (aaaa-MM-dd) ou null quando nenhum dia foi escolhido. */
  readonly data = input<string | null>(null);
  readonly horarios = input<string[]>([]);
  readonly carregando = input(false);
  readonly erro = input<string | null>(null);
  readonly selecionado = input<string | null>(null);
  readonly temAnterior = input(false);
  readonly temProximo = input(false);

  readonly selecionar = output<string>();
  readonly anterior = output<void>();
  readonly proximo = output<void>();
  readonly tentarNovamente = output<void>();

  protected readonly titulo = computed(() => {
    const data = this.data();
    return data ? dataPorExtenso(data) : 'Horários';
  });

  protected readonly esqueleto = Array.from({ length: 8 }, (_, i) => i);
}
