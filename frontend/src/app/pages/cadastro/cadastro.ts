import { Component, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { APP_ROUTES } from '../../core/config/app-settings';
import { ConsultorioResumo, ConviteInfo, RegistrationRequest, TipoUsuario } from '../../core/models/auth.models';
import { parseRegistrationError } from '../../core/services/api-error';
import { AuthApi } from '../../core/services/auth-api';
import { SeletorConsultorio } from '../../shared/seletor-consultorio/seletor-consultorio';

type FieldName = 'name' | 'email' | 'password' | 'cidade' | 'nomeConsultorio';

const MENSAGENS_OBRIGATORIO: Record<FieldName, string> = {
  name: 'Informe o nome completo.',
  email: 'Informe o e-mail.',
  password: 'Informe a senha.',
  cidade: 'Selecione a cidade.',
  nomeConsultorio: 'Informe o nome do consultório.',
};

@Component({
  selector: 'app-cadastro',
  imports: [ReactiveFormsModule, RouterLink, SeletorConsultorio],
  templateUrl: './cadastro.html',
  styleUrl: '../../shared/auth.css',
})
export class Cadastro {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(AuthApi);
  private readonly router = inject(Router);

  /** Presente na rota `convite/:token`: o cadastro é de dentista, num consultório que já existe. */
  protected readonly tokenConvite = inject(ActivatedRoute).snapshot.paramMap.get('token');
  protected readonly cadastroRoute = `/${APP_ROUTES.cadastro}`;
  protected readonly convite = signal<ConviteInfo | null>(null);
  protected readonly conviteEstado = signal<'carregando' | 'ok' | 'invalido' | 'erro'>('carregando');

  protected readonly tiposUsuario: { value: TipoUsuario; label: string }[] = [
    { value: 'PACIENTE', label: 'Sou paciente' },
    { value: 'DENTISTA', label: 'Sou dentista' },
  ];
  protected readonly loginRoute = `/${APP_ROUTES.login}`;
  protected readonly loading = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly successMessage = signal<string | null>(null);
  protected readonly serverErrors = signal<Record<string, string>>({});

  protected readonly cidades = signal<string[]>([]);
  protected readonly erroCidades = signal<string | null>(null);
  /** Consultório escolhido na busca (só paciente). */
  protected readonly consultorio = signal<ConsultorioResumo | null>(null);
  protected readonly consultorioTocado = signal(false);

  // Limites e regras espelham RegistrationRequest do backend.
  protected readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(150)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    tipoUsuario: ['PACIENTE' as TipoUsuario],
    cidade: [''],
    nomeConsultorio: [''],
  });

  private readonly tipo = toSignal(this.form.controls.tipoUsuario.valueChanges, { initialValue: 'PACIENTE' as TipoUsuario });
  protected readonly cidadeAtual = toSignal(this.form.controls.cidade.valueChanges, { initialValue: '' });
  protected readonly ehDentista = () => this.tipo() === 'DENTISTA';

  constructor() {
    // Alternar paciente/dentista começa o bloco condicional do zero
    this.form.controls.tipoUsuario.valueChanges.subscribe(() => this.reiniciarCamposDoTipo());

    if (this.tokenConvite) {
      this.form.controls.tipoUsuario.setValue('DENTISTA');
      this.carregarConvite();
    } else {
      this.carregarCidades();
    }
    this.configurarValidadores();
  }

  protected carregarConvite(): void {
    this.conviteEstado.set('carregando');
    this.api.convite(this.tokenConvite!).subscribe({
      next: (info) => {
        this.convite.set(info);
        this.conviteEstado.set('ok');
      },
      // 404 é sempre "inválido": não distingue vencido, usado ou excluído
      error: (err) => this.conviteEstado.set(err?.status === 404 ? 'invalido' : 'erro'),
    });
  }

  protected carregarCidades(): void {
    this.erroCidades.set(null);
    this.api.cidades().subscribe({
      next: (lista) => {
        this.cidades.set(lista);
        this.preselecionarCidadeUnica();
      },
      error: () => this.erroCidades.set('Não foi possível carregar as cidades.'),
    });
  }

  protected invalid(name: FieldName): boolean {
    const c = this.form.controls[name];
    return (c.invalid && (c.touched || c.dirty)) || !!this.serverErrors()[name];
  }

  protected message(name: FieldName): string {
    const c = this.form.controls[name];
    if (c.hasError('required') || c.hasError('pattern')) return MENSAGENS_OBRIGATORIO[name];
    if (c.hasError('email')) return 'Informe um e-mail válido.';
    if (c.hasError('minlength')) return 'A senha deve ter no mínimo 8 caracteres.';
    if (c.hasError('maxlength')) return `Máximo de ${c.getError('maxlength').requiredLength} caracteres.`;
    return this.serverErrors()[name] ?? '';
  }

  protected consultorioErro(): string {
    const doServidor = this.serverErrors()['consultorioId'];
    if (doServidor) return doServidor;
    return this.consultorioTocado() && !this.consultorio() ? 'Selecione o consultório.' : '';
  }

  protected submit(): void {
    if (this.loading()) return;
    this.errorMessage.set(null);
    this.successMessage.set(null);
    this.serverErrors.set({});
    this.consultorioTocado.set(true);

    const dentista = this.ehDentista();
    if (this.tokenConvite && this.conviteEstado() !== 'ok') return;
    if (this.form.invalid || (!dentista && !this.consultorio())) {
      this.form.markAllAsTouched();
      return;
    }

    this.loading.set(true);
    this.api
      .cadastrar(this.montarPedido())
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.successMessage.set('Cadastro realizado com sucesso! Redirecionando para o login...');
          this.router.navigateByUrl(this.loginRoute);
        },
        error: (err) => {
          const info = parseRegistrationError(err);
          // Convite usado ou vencido entre abrir o link e enviar: mostra o motivo e trava o envio
          if (info.fieldErrors['conviteToken']) this.conviteEstado.set('invalido');
          this.errorMessage.set(info.fieldErrors['conviteToken'] ?? info.message);
          this.serverErrors.set(info.fieldErrors);
        },
      });
  }

  /** Só envia os campos do tipo escolhido (o servidor também ignora os demais). */
  private montarPedido(): RegistrationRequest {
    const { name, email, password, tipoUsuario, cidade, nomeConsultorio } = this.form.getRawValue();
    const base = { name, email, password, tipoUsuario };
    if (this.tokenConvite) return { ...base, tipoUsuario: 'DENTISTA', conviteToken: this.tokenConvite };
    if (tipoUsuario === 'DENTISTA') return { ...base, cidade, nomeConsultorio: nomeConsultorio.trim() };
    return { ...base, consultorioId: this.consultorio()!.id };
  }

  private reiniciarCamposDoTipo(): void {
    const { cidade, nomeConsultorio } = this.form.controls;
    cidade.reset('');
    nomeConsultorio.reset('');
    this.consultorio.set(null);
    this.consultorioTocado.set(false);
    this.serverErrors.set({});
    this.errorMessage.set(null);
    this.configurarValidadores();
    this.preselecionarCidadeUnica();
  }

  private preselecionarCidadeUnica(): void {
    const lista = this.cidades();
    if (lista.length === 1 && !this.form.controls.cidade.value) this.form.controls.cidade.setValue(lista[0]);
  }

  /** Cidade vale para os dois tipos (dentista: onde fica o consultório; paciente: filtro da busca). */
  private configurarValidadores(): void {
    const { cidade, nomeConsultorio } = this.form.controls;
    cidade.setValidators(this.tokenConvite ? [] : [Validators.required]);
    nomeConsultorio.setValidators(
      this.ehDentista() && !this.tokenConvite ? [Validators.required, Validators.pattern(/\S/), Validators.maxLength(150)] : [],
    );
    cidade.updateValueAndValidity({ emitEvent: false });
    nomeConsultorio.updateValueAndValidity({ emitEvent: false });
  }
}
