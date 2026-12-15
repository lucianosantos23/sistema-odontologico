import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { Cadastro } from './cadastro';

const CIDADE = 'Pouso Alegre';
const SORRISO = { id: 3, nome: 'Sorriso', cidade: CIDADE };

describe('Cadastro', () => {
  let http: HttpTestingController;
  let router: Router;

  function setup(cidades: string[] = [CIDADE]) {
    TestBed.configureTestingModule({
      imports: [Cadastro],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    const fixture = TestBed.createComponent(Cadastro);
    fixture.detectChanges();
    http.expectOne('/api/cidades').flush(cidades);
    fixture.detectChanges();
    return fixture;
  }

  const raiz = (f: ComponentFixture<Cadastro>) => f.nativeElement as HTMLElement;

  function fill(root: HTMLElement, name: string, email: string, password: string) {
    for (const [id, value] of [['name', name], ['email', email], ['password', password]]) {
      const el = root.querySelector<HTMLInputElement>(`#${id}`)!;
      el.value = value;
      el.dispatchEvent(new Event('input'));
    }
  }

  function escreve(root: HTMLElement, id: string, value: string) {
    const el = root.querySelector<HTMLInputElement>(`#${id}`)!;
    el.value = value;
    el.dispatchEvent(new Event('input'));
  }

  function escolheCidade(f: ComponentFixture<Cadastro>, cidade: string) {
    const select = raiz(f).querySelector<HTMLSelectElement>('#cidade')!;
    select.value = cidade;
    select.dispatchEvent(new Event('change'));
    f.detectChanges();
  }

  function escolheTipo(f: ComponentFixture<Cadastro>, tipo: 'PACIENTE' | 'DENTISTA') {
    raiz(f).querySelector<HTMLInputElement>(`input[type=radio][value=${tipo}]`)!.click();
    f.detectChanges();
  }

  /** Responde à busca de consultórios que o seletor dispara ao conhecer a cidade. */
  function respondeBusca(f: ComponentFixture<Cadastro>, itens = [SORRISO]): TestRequest {
    const req = http.expectOne((r) => r.url === '/api/consultorios');
    req.flush({ itens, temMais: false });
    f.detectChanges();
    return req;
  }

  const submit = (f: ComponentFixture<Cadastro>) => raiz(f).querySelector('form')!.dispatchEvent(new Event('submit'));

  function preencheValidoComoPaciente(f: ComponentFixture<Cadastro>) {
    fill(raiz(f), 'Maria', 'm@e.com', 'senhaSegura1');
    respondeBusca(f);
    raiz(f).querySelector<HTMLElement>('li[role=option]')!.click();
    f.detectChanges();
  }

  afterEach(() => http.verify());

  it('bloqueia senha curta', () => {
    const fixture = setup();
    respondeBusca(fixture);
    fill(raiz(fixture), 'Maria', 'm@e.com', '123');
    submit(fixture);
    http.expectNone('/api/cadastro');
  });

  it('oferece "Sou paciente" (padrão) e "Sou dentista" como radio group com rótulos', () => {
    const fixture = setup();
    respondeBusca(fixture);
    const radios = Array.from(raiz(fixture).querySelectorAll<HTMLInputElement>('input[type=radio]'));
    expect(radios.map((r) => r.value)).toEqual(['PACIENTE', 'DENTISTA']);
    expect(radios.map((r) => r.checked)).toEqual([true, false]);
    expect(raiz(fixture).querySelector('fieldset legend')!.textContent).toContain('Tipo de cadastro');
    expect(raiz(fixture).querySelector('.opcao')!.textContent).toContain('Sou paciente');
  });

  it('carrega as cidades e pré-seleciona quando só há uma', () => {
    const fixture = setup();
    respondeBusca(fixture);
    const select = raiz(fixture).querySelector<HTMLSelectElement>('#cidade')!;
    expect(Array.from(select.options).map((o) => o.value)).toEqual(['', CIDADE]);
    expect(select.value).toBe(CIDADE);
  });

  it('com várias cidades não pré-seleciona e exige a escolha', () => {
    const fixture = setup([CIDADE, 'Outra Cidade']);
    expect(raiz(fixture).querySelector<HTMLSelectElement>('#cidade')!.value).toBe('');
    fill(raiz(fixture), 'Maria', 'm@e.com', 'senhaSegura1');
    submit(fixture);
    fixture.detectChanges();
    http.expectNone('/api/cadastro');
    expect(raiz(fixture).textContent).toContain('Selecione a cidade.');
  });

  it('paciente: envia o consultório escolhido (sem cidade) e vai para o login', () => {
    const fixture = setup();
    const nav = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    preencheValidoComoPaciente(fixture);
    submit(fixture);

    const req = http.expectOne('/api/cadastro');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      name: 'Maria',
      email: 'm@e.com',
      password: 'senhaSegura1',
      tipoUsuario: 'PACIENTE',
      consultorioId: 3,
    });
    expect(nav).not.toHaveBeenCalled();
    req.flush({ id: 1, name: 'Maria', email: 'm@e.com' }, { status: 201, statusText: 'Created' });
    expect(nav).toHaveBeenCalledWith('/login');
  });

  it('paciente sem consultório escolhido não envia e mostra o erro no campo', () => {
    const fixture = setup();
    respondeBusca(fixture);
    fill(raiz(fixture), 'Maria', 'm@e.com', 'senhaSegura1');
    submit(fixture);
    fixture.detectChanges();

    http.expectNone('/api/cadastro');
    expect(raiz(fixture).textContent).toContain('Selecione o consultório.');
  });

  it('dentista: mostra o nome do consultório no lugar da busca e envia cidade + nomeConsultorio', () => {
    const fixture = setup();
    respondeBusca(fixture);
    escolheTipo(fixture, 'DENTISTA');

    expect(raiz(fixture).querySelector('app-seletor-consultorio')).toBeNull();
    expect(raiz(fixture).querySelector('#nomeConsultorio')).not.toBeNull();
    expect(raiz(fixture).querySelector<HTMLSelectElement>('#cidade')!.value).toBe(CIDADE); // única, volta pré-selecionada

    fill(raiz(fixture), 'Dra. Ana', 'ana@e.com', 'senhaSegura1');
    escreve(raiz(fixture), 'nomeConsultorio', '  Clínica Sorriso ');
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    submit(fixture);

    const req = http.expectOne('/api/cadastro');
    expect(req.request.body).toEqual({
      name: 'Dra. Ana',
      email: 'ana@e.com',
      password: 'senhaSegura1',
      tipoUsuario: 'DENTISTA',
      cidade: CIDADE,
      nomeConsultorio: 'Clínica Sorriso',
    });
    req.flush({ id: 2, name: 'Dra. Ana', email: 'ana@e.com' }, { status: 201, statusText: 'Created' });
  });

  it('dentista sem nome do consultório (ou só com espaços) não envia', () => {
    const fixture = setup();
    respondeBusca(fixture);
    escolheTipo(fixture, 'DENTISTA');
    fill(raiz(fixture), 'Dra. Ana', 'ana@e.com', 'senhaSegura1');
    escreve(raiz(fixture), 'nomeConsultorio', '   ');
    submit(fixture);
    fixture.detectChanges();

    http.expectNone('/api/cadastro');
    expect(raiz(fixture).textContent).toContain('Informe o nome do consultório.');
  });

  it('alternar o tipo limpa valores, consultório escolhido e erros', () => {
    const fixture = setup([CIDADE, 'Outra Cidade']);
    escolheTipo(fixture, 'DENTISTA');
    escolheCidade(fixture, CIDADE);
    escreve(raiz(fixture), 'nomeConsultorio', 'Clínica X');
    fill(raiz(fixture), 'Dra. Ana', 'ana@e.com', 'senhaSegura1');
    submit(fixture);
    http.expectOne('/api/cadastro').flush(
      { errors: { nomeConsultorio: 'Já existe um consultório com este nome nesta cidade.' } },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();
    expect(raiz(fixture).textContent).toContain('Já existe um consultório com este nome nesta cidade.');

    escolheTipo(fixture, 'PACIENTE');

    expect(raiz(fixture).querySelector('#nomeConsultorio')).toBeNull();
    expect(raiz(fixture).querySelector<HTMLSelectElement>('#cidade')!.value).toBe('');
    expect(raiz(fixture).querySelector('[role=alert]')).toBeNull();
    expect(raiz(fixture).textContent).not.toContain('Já existe um consultório');

    escolheTipo(fixture, 'DENTISTA');
    expect(raiz(fixture).querySelector<HTMLInputElement>('#nomeConsultorio')!.value).toBe('');
  });

  it('409 de consultório repetido aparece no campo do nome do consultório', () => {
    const fixture = setup();
    respondeBusca(fixture);
    escolheTipo(fixture, 'DENTISTA');
    fill(raiz(fixture), 'Dra. Ana', 'ana@e.com', 'senhaSegura1');
    escreve(raiz(fixture), 'nomeConsultorio', 'Clínica X');
    submit(fixture);
    http.expectOne('/api/cadastro').flush(
      { errors: { nomeConsultorio: 'Já existe um consultório com este nome nesta cidade.' } },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    const campo = raiz(fixture).querySelector('#nomeConsultorio')!.closest('.field')!;
    expect(campo.textContent).toContain('Já existe um consultório com este nome nesta cidade.');
    expect(raiz(fixture).querySelector('#nomeConsultorio')!.classList).toContain('invalid');
  });

  it('409 de e-mail repetido permanece na tela e marca o e-mail', () => {
    const fixture = setup();
    const nav = vi.spyOn(router, 'navigateByUrl');
    preencheValidoComoPaciente(fixture);
    submit(fixture);
    http.expectOne('/api/cadastro').flush({ title: 'E-mail já cadastrado' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(raiz(fixture).textContent).toContain('Já existe um cadastro com este e-mail.');
    expect(raiz(fixture).querySelector('#email')!.classList).toContain('invalid');
    expect(nav).not.toHaveBeenCalled();
  });

  it('400 do servidor no consultório aparece sob a busca', () => {
    const fixture = setup();
    preencheValidoComoPaciente(fixture);
    submit(fixture);
    http.expectOne('/api/cadastro').flush(
      { errors: { consultorioId: 'Consultório não encontrado.' } },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(raiz(fixture).querySelector('app-seletor-consultorio')!.closest('.field')!.textContent)
      .toContain('Consultório não encontrado.');
  });

  it('falha ao carregar as cidades oferece "Tentar novamente"', () => {
    TestBed.configureTestingModule({
      imports: [Cadastro],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Cadastro);
    fixture.detectChanges();
    http.expectOne('/api/cidades').flush(null, { status: 500, statusText: 'Erro' });
    fixture.detectChanges();
    expect(raiz(fixture).textContent).toContain('Não foi possível carregar as cidades.');

    raiz(fixture).querySelector<HTMLButtonElement>('.link-erro')!.click();
    http.expectOne('/api/cidades').flush([CIDADE]);
    fixture.detectChanges();
    expect(raiz(fixture).textContent).not.toContain('Não foi possível carregar as cidades.');
    respondeBusca(fixture);
  });
});

describe('Cadastro por convite', () => {
  let http: HttpTestingController;
  let router: Router;

  function setup() {
    TestBed.configureTestingModule({
      imports: [Cadastro],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ token: 'tok-abc' }) } } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    const fixture = TestBed.createComponent(Cadastro);
    fixture.detectChanges();
    return fixture;
  }

  const raiz = (f: ComponentFixture<Cadastro>) => f.nativeElement as HTMLElement;
  const CONVITE = '/api/convites/publico/tok-abc';

  function preenche(f: ComponentFixture<Cadastro>) {
    for (const [id, value] of [['name', 'Dr. Bruno'], ['email', 'b@e.com'], ['password', 'senhaSegura1']]) {
      const el = raiz(f).querySelector<HTMLInputElement>(`#${id}`)!;
      el.value = value;
      el.dispatchEvent(new Event('input'));
    }
  }

  afterEach(() => http.verify());

  it('mostra o consultório do convite, sem tipo de cadastro, cidade nem nome do consultório', () => {
    const fixture = setup();
    http.expectNone('/api/cidades');
    http.expectOne(CONVITE).flush({ nomeConsultorio: 'Sorriso', cidade: 'Pouso Alegre' });
    fixture.detectChanges();

    const texto = raiz(fixture).textContent!;
    expect(texto).toContain('Sorriso');
    expect(texto).toContain('Pouso Alegre');
    expect(raiz(fixture).querySelector('fieldset.tipo-usuario')).toBeNull();
    expect(raiz(fixture).querySelector('#cidade')).toBeNull();
    expect(raiz(fixture).querySelector('#nomeConsultorio')).toBeNull();
    expect(raiz(fixture).querySelector('app-seletor-consultorio')).toBeNull();
  });

  it('envia como DENTISTA apenas com o conviteToken (sem cidade nem nome de consultório)', () => {
    const fixture = setup();
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    http.expectOne(CONVITE).flush({ nomeConsultorio: 'Sorriso', cidade: 'Pouso Alegre' });
    fixture.detectChanges();
    preenche(fixture);
    raiz(fixture).querySelector('form')!.dispatchEvent(new Event('submit'));

    const req = http.expectOne('/api/cadastro');
    expect(req.request.body).toEqual({
      name: 'Dr. Bruno',
      email: 'b@e.com',
      password: 'senhaSegura1',
      tipoUsuario: 'DENTISTA',
      conviteToken: 'tok-abc',
    });
    req.flush({ id: 3, name: 'Dr. Bruno', email: 'b@e.com' }, { status: 201, statusText: 'Created' });
  });

  it('convite inválido (404) mostra o aviso, desabilita o envio e oferece o cadastro comum', () => {
    const fixture = setup();
    http.expectOne(CONVITE).flush({ detail: 'Convite inválido ou expirado.' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(raiz(fixture).querySelector('[role=alert]')!.textContent).toContain('inválido ou expirou');
    expect(raiz(fixture).querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(true);
    expect(raiz(fixture).querySelector<HTMLAnchorElement>('[role=alert] a')!.getAttribute('href')).toBe('/cadastro');
    preenche(fixture);
    raiz(fixture).querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectNone('/api/cadastro');
  });

  it('falha de rede ao verificar o convite permite tentar de novo', () => {
    const fixture = setup();
    http.expectOne(CONVITE).flush(null, { status: 500, statusText: 'Erro' });
    fixture.detectChanges();
    expect(raiz(fixture).textContent).toContain('Não foi possível verificar o convite.');

    raiz(fixture).querySelector<HTMLButtonElement>('.link-erro')!.click();
    http.expectOne(CONVITE).flush({ nomeConsultorio: 'Sorriso', cidade: 'Pouso Alegre' });
    fixture.detectChanges();
    expect(raiz(fixture).textContent).toContain('Sorriso');
  });

  it('convite usado por outra pessoa entre abrir e enviar: mostra o erro e trava o envio', () => {
    const fixture = setup();
    http.expectOne(CONVITE).flush({ nomeConsultorio: 'Sorriso', cidade: 'Pouso Alegre' });
    fixture.detectChanges();
    preenche(fixture);
    raiz(fixture).querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/cadastro').flush(
      { errors: { conviteToken: 'Convite inválido ou expirado.' } },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(raiz(fixture).textContent).toContain('Convite inválido ou expirado.');
    expect(raiz(fixture).querySelector<HTMLButtonElement>('button[type=submit]')!.disabled).toBe(true);
  });
});
