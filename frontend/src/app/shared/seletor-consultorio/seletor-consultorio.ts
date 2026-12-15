import { Component, DestroyRef, effect, inject, input, model, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, catchError, debounceTime, distinctUntilChanged, map, of, switchMap } from 'rxjs';
import { ConsultoriosPagina, ConsultorioResumo } from '../../core/models/auth.models';
import { parseConsultaError } from '../../core/services/api-error';
import { AuthApi } from '../../core/services/auth-api';

/** Tempo sem digitar antes de buscar. */
export const ATRASO_BUSCA_MS = 300;
export const TAMANHO_PAGINA = 20;
/** Distância (px) do fim da lista a partir da qual a próxima página é pedida. */
const MARGEM_ROLAGEM = 24;

interface Carga {
  cidade: string;
  busca: string;
  pagina: number;
}

interface Resultado {
  carga: Carga;
  dados: ConsultoriosPagina | null;
  erro: string | null;
}

let proximoId = 0;

/**
 * Busca de consultório do cadastro de paciente: campo de texto + lista rolável das clínicas da cidade.
 * Padrão combobox/listbox (setas, Enter, aria-activedescendant); a lista cresce por rolagem infinita.
 * `switchMap` cancela a requisição anterior, então respostas atrasadas nunca chegam a ser aplicadas.
 */
@Component({
  selector: 'app-seletor-consultorio',
  templateUrl: './seletor-consultorio.html',
  styleUrl: './seletor-consultorio.css',
})
export class SeletorConsultorio {
  private readonly api = inject(AuthApi);

  /** Cidade escolhida; vazia desabilita a busca. */
  readonly cidade = input('');
  readonly selecionado = model<ConsultorioResumo | null>(null);
  readonly invalido = input(false);

  protected readonly uid = `seletor-consultorio-${proximoId++}`;
  protected readonly busca = signal('');
  protected readonly itens = signal<ConsultorioResumo[]>([]);
  protected readonly temMais = signal(false);
  protected readonly carregando = signal(false);
  protected readonly carregandoMais = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly ativo = signal(-1);

  private pagina = 0;
  /** Página que falhou por último (0 = a primeira), para "Tentar novamente" repetir a certa. */
  private paginaComErro = 0;
  private readonly cargas = new Subject<Carga>();
  private readonly textos = new Subject<string>();

  constructor() {
    const destroyRef = inject(DestroyRef);

    this.cargas
      .pipe(
        switchMap((carga) => this.buscar(carga)),
        takeUntilDestroyed(destroyRef),
      )
      .subscribe((resultado) => this.aplicar(resultado));

    this.textos
      .pipe(debounceTime(ATRASO_BUSCA_MS), distinctUntilChanged(), takeUntilDestroyed(destroyRef))
      .subscribe(() => this.reiniciar());

    // Trocar a cidade reinicia a lista e descarta um consultório que seja de outra cidade
    effect(() => {
      const cidade = this.cidade();
      untracked(() => {
        const escolhido = this.selecionado();
        if (escolhido && escolhido.cidade !== cidade) this.selecionado.set(null);
        this.reiniciar();
      });
    });
  }

  protected aoDigitar(texto: string): void {
    this.busca.set(texto);
    this.textos.next(texto.trim());
  }

  protected selecionar(item: ConsultorioResumo): void {
    this.selecionado.set(item);
  }

  protected limpar(): void {
    this.selecionado.set(null);
  }

  protected tentarNovamente(): void {
    if (this.paginaComErro === 0) this.reiniciar();
    else this.carregarMais(true);
  }

  protected aoRolar(evento: Event): void {
    const lista = evento.target as HTMLElement;
    if (lista.scrollHeight - lista.scrollTop - lista.clientHeight <= MARGEM_ROLAGEM) this.carregarMais();
  }

  protected aoTeclar(evento: KeyboardEvent): void {
    const total = this.itens().length;
    if (!total) return;
    const atual = this.ativo();

    switch (evento.key) {
      case 'ArrowDown':
        this.moverPara(Math.min(atual + 1, total - 1));
        break;
      case 'ArrowUp':
        this.moverPara(Math.max(atual - 1, 0));
        break;
      case 'Home':
        this.moverPara(0);
        break;
      case 'End':
        this.moverPara(total - 1);
        break;
      case 'Enter':
        if (atual >= 0) this.selecionar(this.itens()[atual]);
        break;
      default:
        return;
    }
    // Setas e Enter pertencem à lista, não ao formulário (que enviaria o cadastro)
    evento.preventDefault();
  }

  protected idOpcao(indice: number): string {
    return `${this.uid}-opcao-${indice}`;
  }

  private moverPara(indice: number): void {
    this.ativo.set(indice);
    if (indice >= this.itens().length - 3) this.carregarMais();
    queueMicrotask(() => document.getElementById(this.idOpcao(indice))?.scrollIntoView?.({ block: 'nearest' }));
  }

  private reiniciar(): void {
    this.pagina = 0;
    this.ativo.set(-1);
    this.itens.set([]);
    this.temMais.set(false);
    this.carregandoMais.set(false);
    this.erro.set(null);
    this.carregando.set(!!this.cidade());
    this.cargas.next({ cidade: this.cidade(), busca: this.busca().trim(), pagina: 0 });
  }

  private carregarMais(forcar = false): void {
    if (!this.temMais() || this.carregando() || (this.carregandoMais() && !forcar)) return;
    if (this.erro() && !forcar) return;
    this.erro.set(null);
    this.carregandoMais.set(true);
    this.cargas.next({ cidade: this.cidade(), busca: this.busca().trim(), pagina: this.pagina + 1 });
  }

  private buscar(carga: Carga) {
    if (!carga.cidade) return of<Resultado>({ carga, dados: { itens: [], temMais: false }, erro: null });
    return this.api.consultorios({ ...carga, tamanho: TAMANHO_PAGINA }).pipe(
      map((dados): Resultado => ({ carga, dados, erro: null })),
      catchError((err) => of<Resultado>({ carga, dados: null, erro: parseConsultaError(err).message })),
    );
  }

  private aplicar({ carga, dados, erro }: Resultado): void {
    this.carregando.set(false);
    this.carregandoMais.set(false);
    if (!dados) {
      this.paginaComErro = carga.pagina;
      this.erro.set(erro);
      return;
    }
    this.pagina = carga.pagina;
    this.itens.update((atuais) => (carga.pagina === 0 ? dados.itens : [...atuais, ...dados.itens]));
    this.temMais.set(dados.temMais);
  }
}
