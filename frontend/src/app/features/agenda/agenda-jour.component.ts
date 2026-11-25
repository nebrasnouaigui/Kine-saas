import { Component, computed, inject, input, output } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { I18nService } from '../../core/i18n/i18n.service';
import { formaterJourLong } from '../../core/i18n/dates-cabinet';
import { JourAgenda } from './agenda.store';
import { ErreurAgenda } from './erreurs-agenda';
import { ActionRdv, RdvCarteComponent } from './rdv-carte.component';

/**
 * Un jour : titre en toutes lettres (Intl selon la langue active), bandeau « Férié : libellé » en texte si le cabinet l'a saisi
 * (S3b-3, avec le nombre de séances actives ce jour-là), puis les rendez-vous dans l'ordre des heures. Rien n'est bloqué.
 */
@Component({
  selector: 'app-agenda-jour',
  imports: [RdvCarteComponent, TranslatePipe],
  template: `
    <section class="jour" [class.aujourdhui]="aujourdhui()" [attr.aria-label]="titre()" [attr.data-testid]="'jour-' + jour().jour">
      <h2 class="titre" [attr.data-testid]="'jour-titre-' + jour().jour">{{ titre() }}</h2>
      @if (jour().ferie; as libelle) {
        <p class="ferie" role="note" [attr.data-testid]="'jour-ferie-' + jour().jour">
          <strong>{{ 'agenda.ferie' | translate: { libelle: libelle } }}</strong>
          @if (jour().nbSeancesFerie; as n) {
            <span class="seances" [attr.data-testid]="'jour-ferie-seances-' + jour().jour">
              {{ (n === 1 ? 'agenda.ferieAvecSeances.une' : 'agenda.ferieAvecSeances.autres') | translate: { n: n } }}
            </span>
          }
        </p>
      }
      @for (r of jour().rdvs; track r.id) {
        <app-rdv-carte [rdv]="r" [erreur]="erreur()?.rdvId === r.id ? erreur()!.erreur : null" [compact]="compact()" (action)="action.emit($event)" />
      } @empty {
        <p class="vide" [attr.data-testid]="'jour-vide-' + jour().jour">{{ 'agenda.jourVide' | translate }}</p>
      }
    </section>
  `,
  styles: `
    .jour { display: flex; flex-direction: column; gap: 0.5rem; min-inline-size: 0; }
    .titre { margin: 0; font-size: 1rem; font-weight: 600; text-transform: capitalize; }
    .ferie { display: flex; flex-direction: column; gap: 0.15rem; margin: 0; padding: 0.4rem 0.6rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); overflow-wrap: anywhere; }
    .ferie .seances { font-size: 0.85rem; }
    .aujourdhui .titre { color: var(--mat-sys-primary); }
    .vide { margin: 0; opacity: 0.6; font-size: 0.9rem; }
  `,
})
export class AgendaJourComponent {
  readonly jour = input.required<JourAgenda>();
  readonly aujourdhui = input(false);
  /** Erreur de la dernière action : affichée dans la carte de la séance concernée. */
  readonly erreur = input<ErreurAgenda | null>(null);
  /** Vue Semaine d'un grand écran : cartes compactes (U2.4). */
  readonly compact = input(false);
  readonly action = output<ActionRdv>();
  private readonly i18n = inject(I18nService);
  protected readonly titre = computed(() => formaterJourLong(this.jour().jour, this.i18n.langue()));
}
