import { Pipe, PipeTransform } from '@angular/core';

/** Met la première lettre en minuscule : « Valider la séance » devient « valider la séance » (phrase « À faire par le kiné : ... »). */
@Pipe({ name: 'minusculePremiere' })
export class MinusculePremierePipe implements PipeTransform {
  transform(texte: string | null | undefined): string {
    return texte ? texte.charAt(0).toLocaleLowerCase() + texte.slice(1) : '';
  }
}
