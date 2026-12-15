import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ConsultorioResumo } from '../../core/models/auth.models';
import { SeletorConsultorio } from './seletor-consultorio';

const CIDADE = 'Pouso Alegre';
const consultorio = (id: number, nome = `Clínica ${id}`): ConsultorioResumo => ({ id, nome, cidade: CIDADE });
const pagina = (ids: number[], temMais = false) => ({ itens: ids.map((id) => consultorio(id)), temMais });

describe('SeletorConsultorio', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<SeletorConsultorio>;
  let root: HTMLElement;

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout', 'setInterval', 'clearInterval', 'Date'] });
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    vi.useRealTimers();
  });

  function abre(cidade = CIDADE) {
    fixture = TestBed.createComponent(SeletorConsultorio);
    root = fixture.nativeElement as HTMLElement;
    fixture.componentRef.setInput('cidade', cidade);
    fixture.detectChanges();
  }

  const pedidos = () => http.match((r) => r.url === '/api/consultorios');
  const unico = () => http.expectOne((r) => r.url === '/api/consultorios');
  const opcoes = () => Array.from(root.querySelectorAll<HTMLElement>('li[role=option]'));
  const campo = () => root.querySelector<HTMLInputElement>('input[role=combobox]')!;
  const lista = () => root.querySelector<HTMLElement>('ul[role=listbox]')!;

  function digita(texto: string) {
    campo().value = texto;
    campo().dispatchEvent(new Event('input'));
  }

  function tecla(key: string) {
    campo().dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true }));
    fixture.detectChanges();
  }

  /** Simula a rolagem até perto do fim da lista. */
  function rolaAteOFim() {
    const ul = lista();
    Object.defineProperty(ul, 'scrollHeight', { configurable: true, value: 500 });
    Object.defineProperty(ul, 'clientHeight', { configurable: true, value: 200 });
    Object.defineProperty(ul, 'scrollTop', { configurable: true, value: 290 });
    ul.dispatchEvent(new Event('scroll'));
    fixture.detectChanges();
  }

  function respondePrimeira(ids = [1, 2, 3], temMais = false): TestRequest {
    const req = unico();
    req.flush(pagina(ids, temMais));
    fixture.detectChanges();
    return req;
  }

  it('sem cidade fica desabilitado, orienta o usuário e não faz requisição', () => {
    abre('');
    expect(pedidos().length).toBe(0);
    expect(campo().disabled).toBe(true);
    expect(root.textContent).toContain('Escolha a cidade para buscar consultórios.');
  });

  it('com a cidade carrega a primeira página (tamanho 20) e mostra a lista com ARIA de listbox', () => {
    abre();
    const req = unico();
    expect(req.request.params.get('cidade')).toBe(CIDADE);
    expect(req.request.params.get('pagina')).toBe('0');
    expect(req.request.params.get('tamanho')).toBe('20');
    expect(req.request.params.has('busca')).toBe(false);
    expect(root.querySelector('[aria-busy=true]')).not.toBeNull(); // esqueleto enquanto carrega

    req.flush(pagina([1, 2]));
    fixture.detectChanges();

    expect(campo().getAttribute('aria-controls')).toBe(lista().id);
    expect(lista().getAttribute('role')).toBe('listbox');
    expect(opcoes().map((o) => o.textContent!.trim())).toEqual(['Clínica 1', 'Clínica 2']);
    expect(opcoes().every((o) => o.getAttribute('aria-selected') === 'false')).toBe(true);
  });

  it('busca enquanto digita, com debounce de 300 ms', () => {
    abre();
    respondePrimeira();

    digita('sor');
    vi.advanceTimersByTime(299);
    expect(pedidos().length).toBe(0);

    vi.advanceTimersByTime(1);
    const req = unico();
    expect(req.request.params.get('busca')).toBe('sor');
    expect(req.request.params.get('pagina')).toBe('0');
    req.flush(pagina([9]));
    fixture.detectChanges();
    expect(opcoes().map((o) => o.textContent!.trim())).toEqual(['Clínica 9']);
  });

  it('digitar de novo antes do debounce faz uma única busca, com o último texto', () => {
    abre();
    respondePrimeira();

    digita('s');
    vi.advanceTimersByTime(200);
    digita('sor');
    vi.advanceTimersByTime(200);
    expect(pedidos().length).toBe(0);
    vi.advanceTimersByTime(100);

    const reqs = pedidos();
    expect(reqs.length).toBe(1);
    expect(reqs[0].request.params.get('busca')).toBe('sor');
    reqs[0].flush(pagina([]));
  });

  it('cancela a requisição anterior e ignora respostas atrasadas', () => {
    abre();
    respondePrimeira();

    digita('so');
    vi.advanceTimersByTime(300);
    const antiga = unico();

    digita('sor');
    vi.advanceTimersByTime(300);
    const nova = unico();
    expect(antiga.cancelled).toBe(true);

    nova.flush(pagina([7]));
    fixture.detectChanges();
    expect(opcoes().map((o) => o.textContent!.trim())).toEqual(['Clínica 7']);
  });

  it('carrega a próxima página ao rolar até o fim enquanto houver mais', () => {
    abre();
    respondePrimeira([1, 2], true);

    rolaAteOFim();
    const req = unico();
    expect(req.request.params.get('pagina')).toBe('1');
    expect(root.textContent).toContain('Carregando mais...');
    rolaAteOFim(); // enquanto carrega, não repete o pedido
    expect(pedidos().length).toBe(0);

    req.flush(pagina([3, 4], false));
    fixture.detectChanges();
    expect(opcoes().length).toBe(4);

    rolaAteOFim(); // não há mais páginas
    expect(pedidos().length).toBe(0);
  });

  it('não pede nova página ao rolar longe do fim', () => {
    abre();
    respondePrimeira([1, 2], true);
    const ul = lista();
    Object.defineProperty(ul, 'scrollHeight', { configurable: true, value: 1000 });
    Object.defineProperty(ul, 'clientHeight', { configurable: true, value: 200 });
    Object.defineProperty(ul, 'scrollTop', { configurable: true, value: 100 });
    ul.dispatchEvent(new Event('scroll'));
    expect(pedidos().length).toBe(0);
  });

  it('trocar o texto reinicia a lista na página 0', () => {
    abre();
    respondePrimeira([1, 2], true);
    rolaAteOFim();
    unico().flush(pagina([3], false));
    fixture.detectChanges();
    expect(opcoes().length).toBe(3);

    digita('x');
    vi.advanceTimersByTime(300);
    const req = unico();
    expect(req.request.params.get('pagina')).toBe('0');
    fixture.detectChanges();
    expect(opcoes().length).toBe(0);
    req.flush(pagina([8]));
  });

  it('trocar a cidade reinicia a lista e descarta o consultório escolhido de outra cidade', () => {
    abre();
    respondePrimeira();
    opcoes()[0].click();
    fixture.detectChanges();
    expect(fixture.componentInstance.selecionado()?.id).toBe(1);

    fixture.componentRef.setInput('cidade', 'Outra Cidade');
    fixture.detectChanges();

    const req = unico();
    expect(req.request.params.get('cidade')).toBe('Outra Cidade');
    expect(req.request.params.get('pagina')).toBe('0');
    expect(fixture.componentInstance.selecionado()).toBeNull();
    req.flush(pagina([5]));
  });

  it('mostra "Nenhum consultório encontrado." quando a busca volta vazia', () => {
    abre();
    respondePrimeira([]);
    expect(root.textContent).toContain('Nenhum consultório encontrado.');
    expect(opcoes().length).toBe(0);
  });

  it('erro mostra a mensagem com "Tentar novamente" que refaz a busca', () => {
    abre();
    unico().flush(null, { status: 500, statusText: 'Erro' });
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')!.textContent).toContain('erro inesperado');
    expect(root.textContent).not.toContain('Nenhum consultório encontrado.');

    root.querySelector<HTMLButtonElement>('[role=alert] button')!.click();
    respondePrimeira([1]);
    expect(root.querySelector('[role=alert]')).toBeNull();
    expect(opcoes().length).toBe(1);
  });

  it('erro ao carregar mais mantém a lista e permite tentar novamente a mesma página', () => {
    abre();
    respondePrimeira([1, 2], true);
    rolaAteOFim();
    unico().flush(null, { status: 500, statusText: 'Erro' });
    fixture.detectChanges();
    expect(opcoes().length).toBe(2);
    expect(root.querySelector('[role=alert]')).not.toBeNull();

    root.querySelector<HTMLButtonElement>('[role=alert] button')!.click();
    const req = unico();
    expect(req.request.params.get('pagina')).toBe('1');
    req.flush(pagina([3]));
    fixture.detectChanges();
    expect(opcoes().length).toBe(3);
  });

  it('clicar escolhe o consultório, destaca a opção e mostra o selecionado', () => {
    abre();
    respondePrimeira();
    opcoes()[1].click();
    fixture.detectChanges();

    expect(fixture.componentInstance.selecionado()).toEqual(consultorio(2));
    expect(opcoes()[1].getAttribute('aria-selected')).toBe('true');
    expect(opcoes()[1].classList).toContain('escolhido');
    expect(root.querySelector('.selecionado')!.textContent).toContain('Clínica 2');

    root.querySelector<HTMLButtonElement>('.trocar')!.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.selecionado()).toBeNull();
    expect(root.querySelector('.selecionado')).toBeNull();
  });

  it('teclado: setas movem a opção ativa (aria-activedescendant) e Enter escolhe', () => {
    abre();
    respondePrimeira();

    tecla('ArrowDown');
    expect(campo().getAttribute('aria-activedescendant')).toBe(opcoes()[0].id);
    tecla('ArrowDown');
    tecla('ArrowDown');
    tecla('ArrowDown'); // no fim, permanece na última
    expect(campo().getAttribute('aria-activedescendant')).toBe(opcoes()[2].id);
    tecla('ArrowUp');
    expect(opcoes()[1].classList).toContain('ativo');

    tecla('Home');
    expect(opcoes()[0].classList).toContain('ativo');
    tecla('End');
    expect(opcoes()[2].classList).toContain('ativo');

    tecla('Enter');
    expect(fixture.componentInstance.selecionado()?.id).toBe(3);
  });

  it('Enter e setas não enviam o formulário (preventDefault)', () => {
    abre();
    respondePrimeira();
    const enter = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true });
    campo().dispatchEvent(enter);
    expect(enter.defaultPrevented).toBe(true);
  });

  it('seta para baixo perto do fim da lista antecipa a próxima página', () => {
    abre();
    respondePrimeira([1, 2, 3], true);
    tecla('End');
    const req = unico();
    expect(req.request.params.get('pagina')).toBe('1');
    req.flush(pagina([4]));
  });
});
