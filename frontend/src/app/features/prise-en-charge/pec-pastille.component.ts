import { Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { ResumePec } from '../../core/api/agenda.models';
import { alerteDe } from './erreurs-pec';

/**
 * Pastille de PEC de la carte d'un rendez-vous (agenda) : code, séances restantes, couleur d'alerte (restantes <= 2, décidé par le
 * serveur). Accord en attente : « sans accord » (S4-7). Absente quand `pec` est nul : un patient sans PEC n'a aucun compteur ni alerte (S4-16).
 */
@Component({
  selector: 'app-pec-pastille',
  imports: [ComptagePipe, TranslatePipe],
  template: `
    @if (pec(); as p) {
      <span class="pastille" [class.alerte]="alerte()" [attr.data-nuance]="alerte() ? 'attention' : null" [attr.aria-label]="('pec.pastilleLabel' | comptage: p.restantes) | translate: contexte()" role="status" data-testid="pec-pastille">
        <span class="code" dir="ltr" data-testid="pec-pastille-code">{{ p.code }}</span>
        @if (p.restantes === null || p.restantes === undefined) {
          <span data-testid="pec-pastille-restantes">{{ 'pec.sansAccordCourt' | translate }}</span>
        } @else {
          <span data-testid="pec-pastille-restantes">{{ 'pec.restantesCourt' | translate: { n: p.restantes } }}</span>
        }
      </span>
    }
  `,
  styles: `
    :host { display: inline-block; }
    .pastille { display: inline-flex; flex-wrap: wrap; gap: 0.4rem; padding: 0.1rem 0.6rem; border-radius: 1rem; font-size: 0.8rem; background: var(--mat-sys-surface-variant); color: var(--mat-sys-on-surface-variant); }
    /* D-C7 : l'alerte « N séances restantes » est une information (Attention), jamais une erreur. */
    .pastille.alerte { background: var(--kine-attention-fond); color: var(--kine-attention-texte); border: 1px solid var(--kine-attention-bord); font-weight: 700; }
    .code { font-weight: 600; }
  `,
})
export class PecPastilleComponent {
  readonly pec = input<ResumePec | null | undefined>(null);
  protected readonly alerte = computed(() => alerteDe(this.pec()) !== null);
  protected readonly contexte = computed(() => ({ code: this.pec()?.code ?? '', n: this.pec()?.restantes ?? '' }));
}
