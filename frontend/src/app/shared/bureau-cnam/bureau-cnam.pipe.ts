import { Pipe, PipeTransform, inject } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';

/**
 * Bureau CNAM affiché partout sous la forme « 13 (Ben Arous) » ; « 99 (bureau inconnu) » quand l'API ne connaît pas le code (nom nul).
 * Le nom vient de l'API (`bureauCnamNom`) et n'est jamais traduit. Impur volontairement : « bureau inconnu » suit la langue courante.
 * Dans un gabarit, entourer la sortie d'un `<bdi>` pour que le RTL ne retourne pas les parenthèses.
 */
@Pipe({ name: 'bureauCnam', pure: false })
export class BureauCnamPipe implements PipeTransform {
  private readonly translate = inject(TranslateService);

  transform(code: string | null | undefined, nom: string | null | undefined): string {
    if (!code) return '-';
    return `${code} (${nom ? nom : this.translate.instant('bureauCnam.inconnu')})`;
  }
}
