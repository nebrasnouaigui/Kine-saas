import { Pipe, PipeTransform, inject } from '@angular/core';
import { CabinetStore } from '../cabinet/cabinet.store';
import { formaterDate } from './dates-cabinet';

export { formaterDate } from './dates-cabinet';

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

/**
 * dd/MM/yyyy HH:mm[:ss] dans le FUSEAU DU CABINET (E-7). Impur volontairement : le fuseau est un signal chargé après la connexion
 * et l'affichage doit suivre sans que la valeur d'entrée change.
 */
@Pipe({ name: 'formatDate', pure: false })
export class FormatDatePipe implements PipeTransform {
  private readonly cabinet = inject(CabinetStore);
  transform(valeur: string | Date | null | undefined, avecSecondes = false): string {
    return formaterDate(valeur, avecSecondes, this.cabinet.fuseau());
  }
}
