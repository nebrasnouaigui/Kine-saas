import { Component, computed, inject, input, output } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { I18nService } from '../../core/i18n/i18n.service';
import { formaterJourLong } from '../../core/i18n/dates-cabinet';
import { JourAgenda } from './agenda.store';
import { ActionRdv, RdvCarteComponent } from './rdv-carte.component';

/** Un jour : titre en toutes lettres (Intl selon la langue active), puis les rendez-vous dans l'ordre des heures. */
@Component({
  selector: 'app-agenda-jour',
  imports: [RdvCarteComponent, TranslatePipe],
  template: `
    <section class="jour" [class.aujourdhui]="aujourdhui()" [attr.aria-label]="titre()" [attr.data-testid]="'jour-' + jour().jour">
      <h2 class="titre" [attr.data-testid]="'jour-titre-' + jour().jour">{{ titre() }}</h2>
      @for (r of jour().rdvs; track r.id) {
        <app-rdv-carte [rdv]="r" (action)="action.emit($event)" />
      } @empty {
        <p class="vide" [attr.data-testid]="'jour-vide-' + jour().jour">{{ 'agenda.jourVide' | translate }}</p>
      }
    </section>
  `,
  styles: `
    .jour { display: flex; flex-direction: column; gap: 0.5rem; min-inline-size: 0; }
    .titre { margin: 0; font-size: 1rem; font-weight: 600; text-transform: capitalize; }
    .aujourdhui .titre { color: var(--mat-sys-primary); }
    .vide { margin: 0; opacity: 0.6; font-size: 0.9rem; }
  `,
})
export class AgendaJourComponent {
  readonly jour = input.required<JourAgenda>();
  readonly aujourdhui = input(false);
  readonly action = output<ActionRdv>();
  private readonly i18n = inject(I18nService);
  protected readonly titre = computed(() => formaterJourLong(this.jour().jour, this.i18n.langue()));
}
