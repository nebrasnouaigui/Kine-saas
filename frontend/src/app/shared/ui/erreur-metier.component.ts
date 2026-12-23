import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ErreurMetier } from '../../core/erreurs/erreur-metier';
import { MessageDeblocageComponent } from './message-deblocage.component';

/**
 * Emplacement d'une erreur d'API dans un écran (S-UI-3a, U3a.10) : affiche un `MessageDeblocage` à la place du texte brut.
 * Le `data-testid` du conteneur d'erreur de l'écran est passé par `testid` (conservé tel quel) ; `data-code` (et `data-raison`) sont stables et
 * n'affichent rien. À poser DANS la zone `aria-live` de l'écran, au plus près de la cause (U2.7).
 */
@Component({
  selector: 'app-erreur-metier',
  imports: [MessageDeblocageComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-message-deblocage [code]="erreur().code" [raison]="erreur().raison" [contexte]="erreur().contexte ?? {}" [codeSupport]="erreur().codeBrut" [testid]="testid()" [focus]="focus()" />`,
  styles: `:host { display: block; }`,
})
export class ErreurMetierComponent {
  readonly erreur = input.required<ErreurMetier>();
  /** `data-testid` du conteneur d'erreur de l'écran (celui qu'il portait avant S-UI-3a). */
  readonly testid = input.required<string>();
  readonly focus = input(true);
}
