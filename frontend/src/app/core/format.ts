import { Pipe, PipeTransform } from '@angular/core';

const nf = new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 0, maximumFractionDigits: 2 });
const nf2 = new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

export function fmtNum(v: number | null | undefined): string {
  return v === null || v === undefined ? '—' : nf.format(v);
}
export function fmtMoney(v: number | null | undefined, decimals = false): string {
  return v === null || v === undefined ? '—' : (decimals ? nf2 : nf).format(v) + ' DT';
}
export function fmtDay(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  return String(d.getDate()).padStart(2, '0') + '/' + String(d.getMonth() + 1).padStart(2, '0');
}
export function fmtDayTime(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  return fmtDay(iso) + ' ' + String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
}
export function fmtAgo(iso: string | null | undefined): string {
  if (!iso) return '';
  const min = Math.max(0, Math.round((Date.now() - new Date(iso).getTime()) / 60000));
  if (min < 1) return "À l'instant";
  if (min < 60) return `Il y a ${min} min`;
  const h = Math.round(min / 60);
  if (h < 24) return `Il y a ${h} h`;
  const d = Math.round(h / 24);
  return d === 1 ? 'Hier' : `Il y a ${d} jours`;
}

@Pipe({ name: 'num' }) export class NumPipe implements PipeTransform { transform(v: number | null | undefined) { return fmtNum(v); } }
@Pipe({ name: 'dt' }) export class DtPipe implements PipeTransform { transform(v: number | null | undefined, dec = false) { return fmtMoney(v, dec); } }
@Pipe({ name: 'day' }) export class DayPipe implements PipeTransform { transform(v: string | null | undefined) { return fmtDay(v); } }
@Pipe({ name: 'daytime' }) export class DayTimePipe implements PipeTransform { transform(v: string | null | undefined) { return fmtDayTime(v); } }
@Pipe({ name: 'ago' }) export class AgoPipe implements PipeTransform { transform(v: string | null | undefined) { return fmtAgo(v); } }

export const FORMAT_PIPES = [NumPipe, DtPipe, DayPipe, DayTimePipe, AgoPipe];

/** Couleurs des pastilles de statut (reprises des maquettes). */
export const TONE = {
  ok: { bg: '#CCFBF1', fg: '#0F766E' },
  warn: { bg: '#FEF3C7', fg: '#92400E' },
  bad: { bg: '#FEE2E2', fg: '#991B1B' },
  info: { bg: '#EEF2FF', fg: '#4338CA' },
  sky: { bg: '#E0F2FE', fg: '#075985' },
};
