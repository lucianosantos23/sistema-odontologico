import { Injectable, computed, inject, signal } from '@angular/core';
import { Procedimento } from '../models/consulta.models';
import { ConsultasApi } from './consultas-api';

/** Catálogo de procedimentos, carregado uma vez; códigos desconhecidos (consultas antigas) mostram o próprio código. */
@Injectable({ providedIn: 'root' })
export class ProcedimentosService {
  private readonly api = inject(ConsultasApi);

  private readonly itens = signal<Procedimento[]>([]);
  private estado: 'novo' | 'carregando' | 'pronto' = 'novo';

  readonly lista = this.itens.asReadonly();
  readonly carregado = computed(() => this.itens().length > 0);

  /** Idempotente: só a primeira chamada (ou a seguinte a uma falha) faz a requisição. */
  carregar(): void {
    if (this.estado !== 'novo') return;
    this.estado = 'carregando';
    this.api.procedimentos().subscribe({
      next: (lista) => {
        this.itens.set(lista);
        this.estado = 'pronto';
      },
      error: () => (this.estado = 'novo'), // tenta de novo no próximo uso
    });
  }

  nomeDe(codigo: string | undefined): string {
    return this.itens().find((p) => p.codigo === codigo)?.nome ?? codigo ?? '';
  }

  /** Duração do catálogo; undefined se o código não existe (ou o catálogo ainda não chegou). */
  minutosDe(codigo: string | undefined): number | undefined {
    return this.itens().find((p) => p.codigo === codigo)?.minutos;
  }
}
