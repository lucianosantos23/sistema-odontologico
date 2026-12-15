/**
 * Datas como texto ISO local (sem fuso): "yyyy-MM-dd" para dias e "yyyy-MM" para meses.
 * Texto evita os deslocamentos de fuso do Date/UTC e ordena corretamente.
 */

const pad = (n: number) => String(n).padStart(2, '0');

export function toIso(d: Date): string {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function fromIso(iso: string): Date {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d);
}

export function hojeIso(): string {
  return toIso(new Date());
}

export function mesDe(iso: string): string {
  return iso.slice(0, 7);
}

export function mesAtual(): string {
  return mesDe(hojeIso());
}

export function somarDias(iso: string, dias: number): string {
  const d = fromIso(iso);
  d.setDate(d.getDate() + dias);
  return toIso(d);
}

export function somarMeses(mes: string, meses: number): string {
  const [y, m] = mes.split('-').map(Number);
  return toIso(new Date(y, m - 1 + meses, 1)).slice(0, 7);
}

/** Mesmo dia do mês no mês alvo, limitado ao último dia (31/01 + 1 mês => 28/02). */
export function somarMesesNoDia(iso: string, meses: number): string {
  const alvo = somarMeses(mesDe(iso), meses);
  const ultimo = diasDoMes(alvo).length;
  return `${alvo}-${pad(Math.min(Number(iso.slice(8, 10)), ultimo))}`;
}

/** Todos os dias (yyyy-MM-dd) do mês. */
export function diasDoMes(mes: string): string[] {
  const [y, m] = mes.split('-').map(Number);
  const total = new Date(y, m, 0).getDate();
  return Array.from({ length: total }, (_, i) => `${mes}-${pad(i + 1)}`);
}

function capitalizar(texto: string): string {
  return texto.charAt(0).toUpperCase() + texto.slice(1);
}

/** "novembro de 2026" -> "Novembro de 2026". */
export function tituloDoMes(mes: string): string {
  return capitalizar(fromIso(`${mes}-01`).toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' }));
}

/** "Terça-feira, 27 de outubro". */
export function dataPorExtenso(iso: string): string {
  return capitalizar(
    fromIso(iso).toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric', month: 'long' }),
  );
}

/** "27 de outubro de 2026" (para aria-label). */
export function dataLonga(iso: string): string {
  return fromIso(iso).toLocaleDateString('pt-BR', { day: 'numeric', month: 'long', year: 'numeric' });
}

/** "segunda-feira, 26 de outubro de 2026" (para aria-label). */
export function dataLongaComSemana(iso: string): string {
  return fromIso(iso).toLocaleDateString('pt-BR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
}

const DIAS_CURTOS = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb'];

/** "Seg 26": dia da semana abreviado e dia do mês (cabeçalho de coluna). */
export function rotuloColuna(iso: string): string {
  const d = fromIso(iso);
  return `${DIAS_CURTOS[d.getDay()]} ${d.getDate()}`;
}

/**
 * Segunda-feira da semana útil (seg–sex) que contém a data. Sábado e domingo pertencem à semana útil
 * **seguinte**: a visão só mostra de segunda a sexta, então "hoje" no fim de semana mostra a próxima semana.
 */
export function segundaDaSemana(iso: string): string {
  const dia = fromIso(iso).getDay(); // 0 = domingo ... 6 = sábado
  if (dia === 0) return somarDias(iso, 1);
  if (dia === 6) return somarDias(iso, 2);
  return somarDias(iso, 1 - dia);
}

/** Segunda a sexta (yyyy-MM-dd) a partir da segunda-feira informada. */
export function diasUteisDaSemana(segundaIso: string): string[] {
  return Array.from({ length: 5 }, (_, i) => somarDias(segundaIso, i));
}

/** "26 a 30 de outubro de 2026"; "30 de outubro a 3 de novembro de 2026"; com ano nos dois lados se cruzar o ano. */
export function rotuloSemana(segundaIso: string): string {
  const sexta = somarDias(segundaIso, 4);
  const ini = fromIso(segundaIso);
  const fim = fromIso(sexta);
  const mes = (d: Date) => d.toLocaleDateString('pt-BR', { month: 'long' });
  if (ini.getFullYear() !== fim.getFullYear()) return `${dataLonga(segundaIso)} a ${dataLonga(sexta)}`;
  if (ini.getMonth() !== fim.getMonth()) {
    return `${ini.getDate()} de ${mes(ini)} a ${fim.getDate()} de ${mes(fim)} de ${fim.getFullYear()}`;
  }
  return `${ini.getDate()} a ${fim.getDate()} de ${mes(fim)} de ${fim.getFullYear()}`;
}

/** Soma minutos a uma hora "HH:mm" (sem passar da meia-noite): "09:00" + 40 => "09:40". */
export function somarMinutos(hora: string, minutos: number): string {
  const total = Math.min(Number(hora.slice(0, 2)) * 60 + Number(hora.slice(3, 5)) + minutos, 24 * 60 - 1);
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}`;
}
