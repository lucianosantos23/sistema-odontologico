import { TestBed } from '@angular/core/testing';
import { SeletorHorarios } from './seletor-horarios';

describe('SeletorHorarios', () => {
  function setup(inputs: Record<string, unknown> = {}) {
    const fixture = TestBed.createComponent(SeletorHorarios);
    Object.entries(inputs).forEach(([k, v]) => fixture.componentRef.setInput(k, v));
    fixture.detectChanges();
    const c = fixture.componentInstance;
    const spies = {
      selecionar: vi.fn(),
      anterior: vi.fn(),
      proximo: vi.fn(),
      tentar: vi.fn(),
    };
    c.selecionar.subscribe(spies.selecionar);
    c.anterior.subscribe(spies.anterior);
    c.proximo.subscribe(spies.proximo);
    c.tentarNovamente.subscribe(spies.tentar);
    return { fixture, root: fixture.nativeElement as HTMLElement, spies };
  }

  const navs = (root: HTMLElement) => Array.from(root.querySelectorAll<HTMLButtonElement>('.dias-nav button'));

  it('sem dia escolhido pede para selecionar um dia e desabilita as setas', () => {
    const { root } = setup();
    expect(root.textContent).toContain('Selecione um dia');
    expect(navs(root).every((b) => b.disabled)).toBe(true);
  });

  it('mostra a data por extenso e os horários como chips', () => {
    const { root, spies } = setup({ data: '2026-10-27', horarios: ['08:00', '08:30'], selecionado: '08:30' });
    expect(root.querySelector('.titulo')!.textContent).toContain('Terça-feira, 27 de outubro');

    const chips = Array.from(root.querySelectorAll<HTMLButtonElement>('.chip'));
    expect(chips.map((c) => c.textContent!.trim())).toEqual(['08:00', '08:30']);
    expect(chips[1].classList).toContain('selecionado');
    expect(chips[1].getAttribute('aria-pressed')).toBe('true');

    chips[0].click();
    expect(spies.selecionar).toHaveBeenCalledWith('08:00');
  });

  it('mostra esqueleto enquanto carrega', () => {
    const { root } = setup({ data: '2026-10-27', carregando: true });
    expect(root.querySelectorAll('.chip.esqueleto').length).toBeGreaterThan(0);
    expect(root.querySelector('[aria-busy="true"]')).not.toBeNull();
  });

  it('mostra erro com "Tentar novamente"', () => {
    const { root, spies } = setup({ data: '2026-10-27', erro: 'Falhou.' });
    expect(root.querySelector('[role=alert]')!.textContent).toContain('Falhou.');
    root.querySelector<HTMLButtonElement>('[role=alert] button')!.click();
    expect(spies.tentar).toHaveBeenCalled();
  });

  it('avisa quando o dia não tem horários', () => {
    const { root } = setup({ data: '2026-10-27', horarios: [] });
    expect(root.textContent).toContain('Não há horários disponíveis');
  });

  it('setas de dia respeitam temAnterior/temProximo', () => {
    const { root, spies } = setup({ data: '2026-10-27', temAnterior: false, temProximo: true });
    const [anterior, proximo] = navs(root);
    expect(anterior.disabled).toBe(true);
    expect(proximo.disabled).toBe(false);

    proximo.click();
    expect(spies.proximo).toHaveBeenCalled();
    anterior.click();
    expect(spies.anterior).not.toHaveBeenCalled();
  });
});
