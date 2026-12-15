import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { APP_ROUTES } from '../../../core/config/app-settings';
import { Consulta } from '../../../core/models/consulta.models';
import { parseConsultaError } from '../../../core/services/api-error';
import { ConsultasApi } from '../../../core/services/consultas-api';
import { ProcedimentosService } from '../../../core/services/procedimentos.service';

@Component({
  selector: 'app-consultas-lista',
  imports: [DatePipe],
  templateUrl: './consultas-lista.html',
  styleUrl: '../../../shared/page.css',
})
export class ConsultasLista {
  private readonly api = inject(ConsultasApi);
  private readonly router = inject(Router);
  private readonly procedimentos = inject(ProcedimentosService);

  protected readonly loading = signal(true);
  protected readonly consultas = signal<Consulta[]>([]);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly successMessage = signal<string | null>(
    (this.router.getCurrentNavigation()?.extras.state?.['mensagem'] as string | undefined) ?? null,
  );
  /** Id da consulta aguardando confirmação de cancelamento. */
  protected readonly confirmandoId = signal<number | null>(null);
  protected readonly cancelando = signal(false);

  /** Ordenadas por data/hora (o formato ISO local ordena corretamente como texto). */
  protected readonly ordenadas = computed(() =>
    [...this.consultas()].sort((a, b) => a.dataHora.localeCompare(b.dataHora)),
  );

  constructor() {
    this.procedimentos.carregar();
    this.api
      .listar()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (lista) => this.consultas.set(lista),
        error: (err) => this.errorMessage.set(parseConsultaError(err).message),
      });
  }

  protected tipoLabel(tipo: string): string {
    return this.procedimentos.nomeDe(tipo);
  }

  protected pedirCancelamento(id: number): void {
    this.confirmandoId.set(id);
  }

  protected desistir(): void {
    this.confirmandoId.set(null);
  }

  protected confirmarCancelamento(id: number): void {
    if (this.cancelando()) return;
    this.errorMessage.set(null);
    this.successMessage.set(null);
    this.cancelando.set(true);

    this.api
      .cancelar(id)
      .pipe(finalize(() => this.cancelando.set(false)))
      .subscribe({
        next: () => {
          this.consultas.update((lista) => lista.filter((c) => c.id !== id));
          this.confirmandoId.set(null);
          this.successMessage.set('Consulta cancelada.');
        },
        error: (err) => {
          this.confirmandoId.set(null);
          this.errorMessage.set(parseConsultaError(err).message);
        },
      });
  }

  protected adicionar(): void {
    this.router.navigateByUrl(`/${APP_ROUTES.novaConsulta}`);
  }

  protected voltar(): void {
    this.router.navigateByUrl(`/${APP_ROUTES.afterLogin}`);
  }
}
