import { Component, inject, input, output } from '@angular/core';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { AgendaJourComponent } from './agenda-jour.component';
import { JourAgenda } from './agenda.store';
import { ErreurAgenda } from './erreurs-agenda';
import { ActionRdv } from './rdv-carte.component';

/** Vue semaine : une colonne par jour (lundi à dimanche), qui passent à la ligne sur tablette en portrait. */
@Component({
  selector: 'app-agenda-semaine',
  imports: [AgendaJourComponent],
  template: `
    <div class="semaine" data-testid="agenda-semaine">
      @for (j of jours(); track j.jour) {
        <app-agenda-jour [jour]="j" [aujourdhui]="j.jour === aujourdhui()" [erreur]="erreur()" [compact]="!mobile()" (action)="action.emit($event)" />
      }
    </div>
  `,
  styles: `
    .semaine { display: grid; grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr)); gap: 0.75rem; align-items: start; }
  `,
})
export class AgendaSemaineComponent {
  readonly jours = input.required<JourAgenda[]>();
  readonly aujourdhui = input('');
  readonly erreur = input<ErreurAgenda | null>(null);
  /** Sur mobile, jamais de boutons compacts : cibles tactiles de 48 px. */
  protected readonly mobile = inject(ECRAN_MOBILE);
  readonly action = output<ActionRdv>();
}
