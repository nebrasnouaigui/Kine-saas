import { Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { STATUTS_ACCORD, STATUTS_CYCLE } from '../../core/api/pec.models';

/**
 * Deux statuts DISTINCTS d'une PEC : le badge principal est le cycle (« Brouillon », « Confirmée (validation interne) »), la pastille
 * secondaire est l'accord de la CNAM. Confirmer n'est PAS un accord CNAM. Texte toujours affiché (jamais la couleur seule).
 */
@Component({
  selector: 'app-pec-statuts',
  imports: [TranslatePipe],
  template: `
    <span class="badge" [class]="'badge cycle-' + cycle()" [attr.data-testid]="prefixe() + '-cycle'">{{ cleCycle() | translate }}</span>
    <span class="pastille" [class]="'pastille accord-' + accord()" [attr.data-testid]="prefixe() + '-accord'">{{ cleAccord() | translate }}</span>
  `,
  styles: `
    :host { display: inline-flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; }
    .badge { padding: 0.2rem 0.8rem; border-radius: 0.4rem; font-weight: 700; background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); }
    .cycle-CONFIRMEE { background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); }
    .pastille { padding: 0.1rem 0.7rem; border-radius: 1rem; font-size: 0.85rem; border: 1px solid var(--mat-sys-outline); }
    .accord-REFUSEE { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    .accord-EN_ATTENTE { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
  `,
})
export class PecStatutsComponent {
  readonly cycle = input.required<string>();
  readonly accord = input.required<string>();
  readonly prefixe = input('pec');
  /** Un statut inconnu (futur serveur) reste affiché sans casser l'écran. */
  protected readonly cleCycle = computed(() => ((STATUTS_CYCLE as readonly string[]).includes(this.cycle()) ? `cycle.${this.cycle()}` : 'cycle.INCONNU'));
  protected readonly cleAccord = computed(() => ((STATUTS_ACCORD as readonly string[]).includes(this.accord()) ? `accord.${this.accord()}` : 'accord.INCONNU'));
}
