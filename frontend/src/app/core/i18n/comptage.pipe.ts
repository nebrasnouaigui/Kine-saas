import { Pipe, PipeTransform } from '@angular/core';
import { cleComptage } from './pluriel';

/**
 * Clé de comptage selon le nombre (D-109) : `{{ 'pec.sansAccord' | comptage: n | translate: { n } }}` choisit `pec.sansAccord.une` (0 et 1) ou `pec.sansAccord.plusieurs`.
 * Avec deux nombres (« Série créée : 3 séances ; 1 date sautée »), la clé a deux formes : `base.<forme de n>.<forme de s>`.
 * Remplace les « séance(s) » : les écrans n'écrivent plus de pluriel entre parenthèses.
 */
@Pipe({ name: 'comptage' })
export class ComptagePipe implements PipeTransform {
  transform(base: string, n: number | null | undefined, second?: number | null): string {
    const cle = cleComptage(base, typeof n === 'number' && Number.isFinite(n) ? n : 2);
    return second === undefined ? cle : cleComptage(cle, typeof second === 'number' && Number.isFinite(second) ? second : 2);
  }
}
