import { diasUteisDaSemana, rotuloColuna, rotuloSemana, segundaDaSemana } from './datas';

describe('datas: semana útil', () => {
  it('segundaDaSemana devolve a segunda de dias úteis', () => {
    expect(segundaDaSemana('2026-10-26')).toBe('2026-10-26'); // segunda
    expect(segundaDaSemana('2026-10-28')).toBe('2026-10-26'); // quarta
    expect(segundaDaSemana('2026-10-30')).toBe('2026-10-26'); // sexta
  });

  it('sábado e domingo pertencem à semana útil seguinte', () => {
    expect(segundaDaSemana('2026-10-31')).toBe('2026-11-02');
    expect(segundaDaSemana('2026-11-01')).toBe('2026-11-02');
  });

  it('atravessa a virada de mês e de ano', () => {
    expect(segundaDaSemana('2026-11-04')).toBe('2026-11-02');
    expect(segundaDaSemana('2027-01-01')).toBe('2026-12-28'); // sexta
    expect(segundaDaSemana('2026-12-27')).toBe('2026-12-28'); // domingo
  });

  it('diasUteisDaSemana lista segunda a sexta', () => {
    expect(diasUteisDaSemana('2026-10-26')).toEqual([
      '2026-10-26',
      '2026-10-27',
      '2026-10-28',
      '2026-10-29',
      '2026-10-30',
    ]);
    expect(diasUteisDaSemana('2026-12-28')).toEqual([
      '2026-12-28',
      '2026-12-29',
      '2026-12-30',
      '2026-12-31',
      '2027-01-01',
    ]);
  });

  it('rotuloSemana cobre mesmo mês, virada de mês e de ano', () => {
    expect(rotuloSemana('2026-10-26')).toBe('26 a 30 de outubro de 2026');
    expect(rotuloSemana('2026-11-30')).toBe('30 de novembro a 4 de dezembro de 2026');
    expect(rotuloSemana('2026-12-28')).toBe('28 de dezembro de 2026 a 1 de janeiro de 2027');
  });

  it('rotuloColuna mostra dia da semana abreviado e dia do mês', () => {
    expect(rotuloColuna('2026-10-26')).toBe('Seg 26');
    expect(rotuloColuna('2026-10-30')).toBe('Sex 30');
  });
});
