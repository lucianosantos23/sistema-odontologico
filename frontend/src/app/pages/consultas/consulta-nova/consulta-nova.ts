import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { finalize } from 'rxjs';
import { APP_ROUTES } from '../../../core/config/app-settings';
import { Dentista, DiaDisponibilidade } from '../../../core/models/consulta.models';
import { parseConsultaError } from '../../../core/services/api-error';
import { AuthService } from '../../../core/services/auth.service';
import { ConsultasApi } from '../../../core/services/consultas-api';
import { ProcedimentosService } from '../../../core/services/procedimentos.service';
import { dataPorExtenso, mesAtual, mesDe, somarMeses, somarMinutos } from '../../../core/utils/datas';
import { Calendario } from '../calendario/calendario';
import { SeletorHorarios } from '../seletor-horarios/seletor-horarios';

export const CONSULTA_CRIADA_MSG = 'Consulta agendada com sucesso!';
export const HORARIO_RESERVADO_MSG = 'Esse horário acabou de ser reservado. Escolha outro horário.';

/** Até quantos meses à frente as setas "Próximo dia" procuram um dia com vaga. */
const MESES_DE_BUSCA = 12;

/** Agendamento em tela única: calendário + horários do dia + resumo para confirmar. */
@Component({
  selector: 'app-consulta-nova',
  imports: [ReactiveFormsModule, Calendario, SeletorHorarios],
  templateUrl: './consulta-nova.html',
  styleUrls: ['../../../shared/page.css', './consulta-nova.css'],
})
export class ConsultaNova {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(ConsultasApi);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);
  private readonly procedimentos = inject(ProcedimentosService);

  protected readonly user = this.auth.user;
  protected readonly erroUsuario = signal<string | null>(null);
  protected readonly tipos = this.procedimentos.lista;
  /** Procedimento escolhido; define a duração e, com ela, quais dias e horários ainda cabem. */
  protected readonly tipoSel = signal('AVALIACAO');

  /** Dentistas do consultório do paciente; ele escolhe com quem agendar (o dentista usa a própria agenda). */
  protected readonly dentistas = signal<Dentista[]>([]);
  protected readonly dentistaId = signal<number | null>(null);
  protected readonly carregandoDentistas = signal(false);
  protected readonly erroDentistas = signal<string | null>(null);

  protected readonly mes = signal(mesAtual());
  /** Disponibilidade já carregada, por mês (aaaa-MM). */
  private readonly meses = signal<ReadonlyMap<string, DiaDisponibilidade[]>>(new Map());
  protected readonly erroMes = signal<string | null>(null);

  protected readonly dia = signal<string | null>(null);
  protected readonly horarios = signal<string[]>([]);
  protected readonly carregandoHorarios = signal(false);
  protected readonly erroHorarios = signal<string | null>(null);
  protected readonly horario = signal<string | null>(null);

  protected readonly enviando = signal(false);
  protected readonly erroAgendamento = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    tipo: ['AVALIACAO', [Validators.required]],
    observacoes: ['', [Validators.maxLength(500)]],
    // Só o dentista informa o paciente (para o paciente com conta, o servidor usa o nome do perfil)
    nomePaciente: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(150)]],
  });
  protected readonly errosServidor = signal<Record<string, string>>({});
  protected readonly ehDentista = this.auth.isDentista;

  protected readonly diasDoMes = computed(() => this.meses().get(this.mes()) ?? []);
  protected readonly carregandoMes = computed(() => !this.meses().has(this.mes()) && !this.erroMes());
  protected readonly diaPorExtenso = computed(() => {
    const dia = this.dia();
    return dia ? dataPorExtenso(dia) : null;
  });
  /** O calendário só aparece quando já se sabe de qual agenda ele fala. */
  protected readonly agendaPronta = computed(() => this.auth.isDentista() || this.dentistaId() !== null);
  protected readonly podeConfirmar = computed(
    () => this.agendaPronta() && !!this.dia() && !!this.horario() && !this.enviando() && !this.carregandoHorarios(),
  );

  /** Só o dentista escolhe o procedimento; para o paciente o servidor usa sempre a avaliação. */
  private readonly tipoDaConsulta = computed(() => (this.auth.isDentista() ? this.tipoSel() : 'AVALIACAO'));
  protected readonly duracao = computed(() => this.procedimentos.minutosDe(this.tipoDaConsulta()));
  /** "09:00 – 09:40": o horário escolhido até o fim do procedimento. */
  protected readonly intervalo = computed(() => {
    const horario = this.horario();
    const minutos = this.duracao();
    return horario && minutos ? `${horario} – ${somarMinutos(horario, minutos)}` : horario;
  });

  /** Há dia com vaga naquela direção? Meses ainda não carregados contam como "talvez". */
  protected readonly temAnterior = computed(() => this.existeDiaLivre(-1));
  protected readonly temProximo = computed(() => this.existeDiaLivre(1));

  constructor() {
    this.procedimentos.carregar();
    this.carregarUsuario();

    // Só depois de saber a role: dentista carrega a própria agenda; paciente, a lista de dentistas
    let iniciado = false;
    effect(() => {
      const user = this.auth.user();
      if (!user || iniciado) return;
      iniciado = true;
      untracked(() => (user.role === 'DENTISTA' ? void this.carregarMes(this.mes()) : this.carregarDentistas()));
    });

    // Paciente só agenda avaliação (o servidor impõe a regra; aqui o campo fica travado)
    effect(() => {
      const { tipo, nomePaciente } = this.form.controls;
      if (this.auth.isDentista()) {
        tipo.enable({ emitEvent: false });
        nomePaciente.enable({ emitEvent: false });
      } else {
        tipo.setValue('AVALIACAO');
        this.tipoSel.set('AVALIACAO');
        tipo.disable({ emitEvent: false });
        nomePaciente.disable({ emitEvent: false });
      }
    });
  }

  /** A role precisa estar carregada antes de mostrar o formulário (o signal some ao recarregar a página). */
  protected carregarUsuario(): void {
    if (this.auth.user()) return;
    this.erroUsuario.set(null);
    this.auth.loadUser().subscribe({
      error: (err) => this.erroUsuario.set(parseConsultaError(err).message),
    });
  }

  protected carregarDentistas(): void {
    this.carregandoDentistas.set(true);
    this.erroDentistas.set(null);
    this.api.dentistas().subscribe({
      next: (lista) => {
        this.dentistas.set(lista);
        this.carregandoDentistas.set(false);
        if (lista.length === 1) this.escolherDentista(lista[0].id);
      },
      error: (err) => {
        this.erroDentistas.set(parseConsultaError(err).message);
        this.carregandoDentistas.set(false);
      },
    });
  }

  /** Trocar de dentista troca de agenda: dias, horários e o horário escolhido deixam de valer. */
  protected escolherDentista(id: number | null): void {
    if (id === this.dentistaId()) return;
    this.dentistaId.set(id);
    this.meses.set(new Map());
    this.dia.set(null);
    this.horarios.set([]);
    this.horario.set(null);
    this.erroMes.set(null);
    this.erroHorarios.set(null);
    this.erroAgendamento.set(null);
    this.errosServidor.set({});
    if (id !== null) void this.carregarMes(this.mes());
  }

  /** Outro procedimento tem outra duração: dias e horários são recalculados e o horário escolhido pode deixar de valer. */
  protected escolherTipo(tipo: string): void {
    if (tipo === this.tipoSel()) return;
    this.tipoSel.set(tipo);
    this.meses.set(new Map());
    this.erroMes.set(null);
    this.erroAgendamento.set(null);
    this.errosServidor.set({});
    if (this.agendaPronta()) void this.carregarMes(this.mes());
    const dia = this.dia();
    if (dia) this.carregarHorarios(dia);
  }

  protected aoMudarMes(mes: string): void {
    this.mes.set(mes);
    this.erroMes.set(null);
    void this.carregarMes(mes);
  }

  protected recarregarMes(): void {
    this.erroMes.set(null);
    void this.carregarMes(this.mes());
  }

  protected selecionarDia(data: string): void {
    this.dia.set(data);
    this.horario.set(null);
    this.erroAgendamento.set(null);
    if (mesDe(data) !== this.mes()) this.aoMudarMes(mesDe(data));
    this.carregarHorarios(data);
  }

  /** Erro do campo "Nome do paciente": validação local ou a devolvida pelo servidor. */
  protected erroNomePaciente(): string {
    const c = this.form.controls.nomePaciente;
    if (c.invalid && (c.touched || c.dirty)) {
      return c.hasError('maxlength') ? 'Máximo de 150 caracteres.' : 'Informe o nome do paciente.';
    }
    return this.errosServidor()['nomePaciente'] ?? '';
  }

  protected selecionarHorario(horario: string): void {
    this.horario.set(horario);
    this.erroAgendamento.set(null);
  }

  protected recarregarHorarios(): void {
    const dia = this.dia();
    if (dia) this.carregarHorarios(dia);
  }

  protected async irParaDiaLivre(direcao: -1 | 1): Promise<void> {
    const base = this.dia();
    if (!base) return;
    const alvo = await this.procurarDiaLivre(base, direcao);
    if (alvo && this.dia() === base) this.selecionarDia(alvo);
  }

  protected voltar(): void {
    this.router.navigateByUrl(`/${APP_ROUTES.afterLogin}`);
  }

  protected confirmar(): void {
    const dia = this.dia();
    const horario = this.horario();
    if (!dia || !horario || this.enviando()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const { observacoes, nomePaciente } = this.form.getRawValue();
    const dentista = this.auth.isDentista();
    if (!this.agendaPronta()) return;
    const tipo = this.tipoDaConsulta();
    const texto = observacoes.trim();

    this.erroAgendamento.set(null);
    this.errosServidor.set({});
    this.enviando.set(true);
    this.api
      .criar({
        dataHora: `${dia}T${horario}:00`,
        tipo,
        ...(texto ? { observacoes: texto } : {}),
        ...(dentista ? { nomePaciente: nomePaciente.trim() } : { dentistaId: this.dentistaId()! }),
      })
      .pipe(finalize(() => this.enviando.set(false)))
      .subscribe({
        next: () =>
          this.router.navigateByUrl(`/${APP_ROUTES.consultas}`, { state: { mensagem: CONSULTA_CRIADA_MSG } }),
        error: (err) => this.aoFalharConfirmacao(err, dia),
      });
  }

  private aoFalharConfirmacao(err: unknown, dia: string): void {
    const conflito = err instanceof HttpErrorResponse && err.status === 409;
    const info = parseConsultaError(err);
    this.errosServidor.set(info.fieldErrors);
    this.erroAgendamento.set(conflito ? HORARIO_RESERVADO_MSG : info.message);

    // O horário escolhido deixou de valer: mantém o dia e mostra o que ainda está livre
    if (conflito || (err instanceof HttpErrorResponse && err.status === 400)) {
      this.horario.set(null);
      this.carregarHorarios(dia);
      void this.carregarMes(mesDe(dia), true);
    }
  }

  private carregarHorarios(data: string): void {
    this.carregandoHorarios.set(true);
    this.erroHorarios.set(null);
    const dentista = this.dentistaId() ?? undefined;
    const tipo = this.tipoParaApi();
    const obsoleta = () =>
      this.dia() !== data || this.dentistaId() !== (dentista ?? null) || this.tipoParaApi() !== tipo;
    this.api.horarios(data, dentista, tipo).subscribe({
      next: (lista) => {
        if (obsoleta()) return; // já trocou de dia, de dentista ou de procedimento
        this.horarios.set(lista);
        const escolhido = this.horario();
        if (escolhido && !lista.includes(escolhido)) this.horario.set(null);
        this.carregandoHorarios.set(false);
      },
      error: (err) => {
        if (obsoleta()) return;
        this.horarios.set([]);
        this.horario.set(null);
        this.erroHorarios.set(parseConsultaError(err).message);
        this.carregandoHorarios.set(false);
      },
    });
  }

  /** Parâmetro `tipo` das consultas de disponibilidade: só o dentista o envia (para o paciente o servidor força a avaliação). */
  private tipoParaApi(): string | undefined {
    return this.auth.isDentista() ? this.tipoSel() : undefined;
  }

  /**
   * Carrega (ou reaproveita do cache) a disponibilidade de um mês; resolve null se a requisição falhar.
   * O estado é atualizado dentro do subscribe, de forma síncrona com a resposta.
   */
  private carregarMes(mes: string, forcar = false): Promise<DiaDisponibilidade[] | null> {
    const emCache = this.meses().get(mes);
    if (emCache && !forcar) return Promise.resolve(emCache);

    const dentista = this.dentistaId() ?? undefined;
    const tipo = this.tipoParaApi();
    const mudou = () => this.dentistaId() !== (dentista ?? null) || this.tipoParaApi() !== tipo;
    return new Promise((resolve) =>
      this.api.disponibilidade(mes, dentista, tipo).subscribe({
        next: (dias) => {
          if (mudou()) return resolve(null); // resposta da agenda de outro dentista: descarta
          this.meses.update((atual) => new Map(atual).set(mes, dias));
          if (mes === this.mes()) this.erroMes.set(null);
          resolve(dias);
        },
        error: (err) => {
          if (!mudou()) this.erroMes.set(parseConsultaError(err).message);
          resolve(null);
        },
      }),
    );
  }

  private async procurarDiaLivre(base: string, direcao: -1 | 1): Promise<string | null> {
    for (let mes = mesDe(base); this.dentroDoLimite(mes, direcao); mes = somarMeses(mes, direcao)) {
      const dias = await this.carregarMes(mes);
      if (!dias) return null;
      const livres = this.diasLivres(dias, base, direcao);
      if (livres.length) return direcao < 0 ? livres[livres.length - 1] : livres[0];
    }
    return null;
  }

  private existeDiaLivre(direcao: -1 | 1): boolean {
    const base = this.dia();
    if (!base) return false;
    const meses = this.meses();
    for (let mes = mesDe(base); this.dentroDoLimite(mes, direcao); mes = somarMeses(mes, direcao)) {
      const dias = meses.get(mes);
      if (!dias || this.diasLivres(dias, base, direcao).length) return true;
    }
    return false;
  }

  private diasLivres(dias: DiaDisponibilidade[], base: string, direcao: -1 | 1): string[] {
    return dias
      .filter((d) => d.temHorarios && (direcao < 0 ? d.data < base : d.data > base))
      .map((d) => d.data);
  }

  private dentroDoLimite(mes: string, direcao: -1 | 1): boolean {
    return direcao < 0 ? mes >= mesAtual() : mes <= somarMeses(mesAtual(), MESES_DE_BUSCA);
  }
}
