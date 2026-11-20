import { Pipe, PipeTransform } from '@angular/core';

/**
 * Formatage unique des dates/heures affichées : dd/MM/yyyy HH:mm[:ss].
 * Fuseau : celui du navigateur (le contrat ne fournit pas de fuseau de cabinet ; ADR-009 à venir).
 */
export function formaterDate(valeur: string | Date | null | undefined, avecSecondes = false): string {
  if (!valeur) return '-';
  const d = valeur instanceof Date ? valeur : new Date(valeur);
  if (Number.isNaN(d.getTime())) return '-';
  const p = (n: number) => String(n).padStart(2, '0');
  const base = `${p(d.getDate())}/${p(d.getMonth() + 1)}/${d.getFullYear()} ${p(d.getHours())}:${p(d.getMinutes())}`;
  return avecSecondes ? `${base}:${p(d.getSeconds())}` : base;
}

/** Date seule (yyyy-MM-dd, ex. date de naissance) affichée dd/MM/yyyy, sans conversion de fuseau. */
export function formaterJour(valeur: string | null | undefined): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(valeur ?? '');
  return m ? `${m[3]}/${m[2]}/${m[1]}` : '-';
}

@Pipe({ name: 'formatJour' })
export class FormatJourPipe implements PipeTransform {
  transform(valeur: string | null | undefined): string {
    return formaterJour(valeur);
  }
}

@Pipe({ name: 'formatDate' })
export class FormatDatePipe implements PipeTransform {
  transform(valeur: string | Date | null | undefined, avecSecondes = false): string {
    return formaterDate(valeur, avecSecondes);
  }
}
