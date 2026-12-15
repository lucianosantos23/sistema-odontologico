import { TestBed } from '@angular/core/testing';
import { DiaDisponibilidade } from '../../../core/models/consulta.models';
import { diasDoMes } from '../../../core/utils/datas';
import { Calendario } from './calendario';

describe('Calendario', () => {
  beforeEach(() => {
    // Hoje = segunda-feira, 26/10/2026
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 9, 26, 10, 0));
  });

  afterEach(() => vi.useRealTimers());

  /** Outubro/2026: só os dias informados têm horários livres. */
  function dias(livres: string[]): DiaDisponibilidade[] {
    return diasDoMes('2026-10').map((data) => ({ data, temHorarios: livres.includes(data) }));
  }

  function setup(livres = ['2026-10-26', '2026-10-27', '2026-10-30'], selecionada: string | null = null) {
    const fixture = TestBed.createComponent(Calendario);
    fixture.componentRef.setInput('mes', '2026-10');
    fixture.componentRef.setInput('dias', dias(livres));
    fixture.componentRef.setInput('selecionada', selecionada);
    fixture.detectChanges();
    const selecionar = vi.fn();
    fixture.componentInstance.selecionar.subscribe(selecionar);
    return { fixture, root: fixture.nativeElement as HTMLElement, selecionar };
  }

  const dia = (root: HTMLElement, iso: string) => root.querySelector<HTMLButtonElement>(`button.dia[data-dia="${iso}"]`)!;

  function tecla(root: HTMLElement, de: string, key: string) {
    dia(root, de).dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true }));
  }

  it('mostra o mês e destaca o dia atual', () => {
    const { root } = setup();
    expect(root.querySelector('.titulo')!.textContent).toContain('Outubro de 2026');
    expect(dia(root, '2026-10-26').classList).toContain('hoje');
    expect(dia(root, '2026-10-26').getAttribute('aria-current')).toBe('date');
  });

  it('dia sem horários fica desabilitado, com bolinha, tooltip e aria-label, e não é selecionável', () => {
    const { root, selecionar } = setup();
    const lotado = dia(root, '2026-10-28');

    expect(lotado.getAttribute('aria-disabled')).toBe('true');
    expect(lotado.getAttribute('title')).toBe('Sem horários disponíveis');
    expect(lotado.getAttribute('aria-label')).toContain('sem horários disponíveis');
    expect(lotado.querySelector('.bolinha')).not.toBeNull();

    lotado.click();
    expect(selecionar).not.toHaveBeenCalled();
  });

  it('dia com horários é selecionável', () => {
    const { root, selecionar } = setup();
    const livre = dia(root, '2026-10-27');

    expect(livre.getAttribute('aria-disabled')).toBe('false');
    expect(livre.querySelector('.bolinha')).toBeNull();

    livre.click();
    expect(selecionar).toHaveBeenCalledWith('2026-10-27');
  });

  it('marca o dia selecionado', () => {
    const { root } = setup(undefined, '2026-10-30');
    expect(dia(root, '2026-10-30').classList).toContain('selecionado');
    expect(dia(root, '2026-10-30').getAttribute('aria-pressed')).toBe('true');
  });

  it('não mostra bolinhas enquanto carrega', () => {
    const { fixture, root } = setup();
    fixture.componentRef.setInput('carregando', true);
    fixture.detectChanges();
    expect(root.querySelectorAll('.bolinha').length).toBe(1); // só a da legenda
  });

  it('não navega para meses anteriores ao atual, mas avança e volta', () => {
    const { fixture, root } = setup();
    const [voltar, avancar] = Array.from(root.querySelectorAll<HTMLButtonElement>('button.nav'));
    expect(voltar.disabled).toBe(true);

    avancar.click();
    fixture.detectChanges();
    expect(fixture.componentInstance.mes()).toBe('2026-11');
    expect(voltar.disabled).toBe(false);

    voltar.click();
    expect(fixture.componentInstance.mes()).toBe('2026-10');
  });

  it('o botão Hoje volta ao mês atual', () => {
    const { fixture, root } = setup();
    fixture.componentRef.setInput('mes', '2027-02');
    fixture.detectChanges();
    root.querySelector<HTMLButtonElement>('button.hoje-btn')!.click();
    expect(fixture.componentInstance.mes()).toBe('2026-10');
  });

  it('setas do teclado movem o foco entre os dias', () => {
    const { fixture, root } = setup();
    expect(dia(root, '2026-10-26').tabIndex).toBe(0);

    tecla(root, '2026-10-26', 'ArrowRight');
    fixture.detectChanges();
    expect(dia(root, '2026-10-27').tabIndex).toBe(0);
    expect(dia(root, '2026-10-26').tabIndex).toBe(-1);

    tecla(root, '2026-10-27', 'ArrowDown');
    fixture.detectChanges();
    expect(fixture.componentInstance.mes()).toBe('2026-11');
  });

  it('setas também focam dias desabilitados, mas Enter/clique só seleciona dias livres', () => {
    const { fixture, root, selecionar } = setup();
    tecla(root, '2026-10-26', 'ArrowUp');
    fixture.detectChanges();
    expect(dia(root, '2026-10-19').tabIndex).toBe(0);
    dia(root, '2026-10-19').click();
    expect(selecionar).not.toHaveBeenCalled();
  });

  it('PageDown/PageUp trocam de mês e o teclado não vai para meses passados', () => {
    const { fixture, root } = setup();
    tecla(root, '2026-10-26', 'PageDown');
    fixture.detectChanges();
    expect(fixture.componentInstance.mes()).toBe('2026-11');
    expect(dia(root, '2026-11-26').tabIndex).toBe(0);

    tecla(root, '2026-11-26', 'PageUp');
    fixture.detectChanges();
    expect(fixture.componentInstance.mes()).toBe('2026-10');

    // 26 -> 19 -> 12 -> 5 e então para (28/09 é mês passado)
    ['ArrowUp', 'ArrowUp', 'ArrowUp', 'ArrowUp'].forEach((k) => {
      const atual = root.querySelector<HTMLElement>('button.dia[tabindex="0"]')!.dataset['dia']!;
      tecla(root, atual, k);
      fixture.detectChanges();
    });
    expect(fixture.componentInstance.mes()).toBe('2026-10');
    expect(dia(root, '2026-10-05').tabIndex).toBe(0);
  });

  describe('sem restrições (agenda do dentista)', () => {
    function setupLivre() {
      const fixture = TestBed.createComponent(Calendario);
      fixture.componentRef.setInput('mes', '2026-10');
      fixture.componentRef.setInput('restringir', false);
      fixture.detectChanges();
      const selecionar = vi.fn();
      fixture.componentInstance.selecionar.subscribe(selecionar);
      return { fixture, root: fixture.nativeElement as HTMLElement, selecionar };
    }

    it('permite escolher dias passados e sem horários, sem bolinhas nem legenda', () => {
      const { root, selecionar } = setupLivre();
      expect(root.querySelector('.bolinha')).toBeNull();
      expect(root.querySelector('.legenda')).toBeNull();

      dia(root, '2026-10-05').click();
      expect(selecionar).toHaveBeenCalledWith('2026-10-05');
    });

    it('permite navegar para meses anteriores ao atual', () => {
      const { fixture, root } = setupLivre();
      const anterior = root.querySelector<HTMLButtonElement>('button[aria-label="Mês anterior"]')!;
      expect(anterior.disabled).toBe(false);
      anterior.click();
      fixture.detectChanges();
      expect(fixture.componentInstance.mes()).toBe('2026-09');
    });
  });
});
