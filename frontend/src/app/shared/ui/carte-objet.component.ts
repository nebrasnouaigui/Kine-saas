import { ChangeDetectionStrategy, Component, booleanAttribute, computed, input } from '@angular/core';
import { Nuance } from '../../core/statuts/nuances';
import { ActionUi } from './action-ui';
import { NomIcone } from './icones';
import { ProchaineActionComponent } from './prochaine-action.component';
import { StatutBadgeComponent } from './statut-badge.component';

/**
 * Carte d'un objet métier (séance, PEC, patient) : en-tête (titre + `StatutBadge`), corps projeté, zone `[message]` pour l'erreur à côté de sa
 * cause (U2.7), pied avec UNE `ProchaineAction`. Mise en page seulement : rien de métier. Le filet latéral reprend la nuance du statut,
 * le mot et l'icône du badge portent le sens.
 */
@Component({
  selector: 'app-carte-objet',
  imports: [StatutBadgeComponent, ProchaineActionComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article class="carte" data-testid="carte-objet" [attr.data-nuance]="statutNuance() ?? 'neutre'" [attr.data-attenuee]="attenuee() ? 'true' : null">
      <header class="tete">
        <h3 class="titre" data-testid="carte-objet-titre">{{ titre() }}</h3>
        @if (statutLibelleCle() && statutNuance() && statutCode()) {
          <app-statut-badge [libelleCle]="statutLibelleCle()!" [nuance]="statutNuance()!" [code]="statutCode()!" [icone]="statutIcone()" [parametres]="statutParametres()" />
        }
      </header>
      <div class="corps"><ng-content /></div>
      <div class="message" data-testid="carte-objet-message"><ng-content select="[message]" /></div>
      @if (aPied()) {
        <footer class="pied" data-testid="carte-objet-pied"><app-prochaine-action [principale]="principale()" [secondaires]="secondaires()" /></footer>
      }
    </article>
  `,
  styles: `
    :host { display: block; }
    .carte {
      display: flex; flex-direction: column; gap: var(--kine-espace-2); padding: var(--kine-espace-3); background: var(--kine-surface);
      border: 1px solid var(--kine-separateur); border-inline-start: 4px solid var(--kine-neutre-bord); border-radius: var(--kine-rayon);
    }
    .carte[data-nuance='cours'] { border-inline-start-color: var(--kine-cours-bord); }
    .carte[data-nuance='succes'] { border-inline-start-color: var(--kine-succes-bord); }
    .carte[data-nuance='attention'] { border-inline-start-color: var(--kine-attention-bord); }
    .carte[data-nuance='erreur'] { border-inline-start-color: var(--kine-erreur-bord); }
    .carte[data-attenuee='true'] { background: var(--kine-neutre-fond); }
    .carte[data-attenuee='true'] .titre { text-decoration: line-through; }
    .tete { display: flex; align-items: center; justify-content: space-between; gap: var(--kine-espace-2); flex-wrap: wrap; }
    .titre { margin: 0; font-size: 1.125rem; font-weight: 700; overflow-wrap: anywhere; }
    .corps:not(:has(*)), .message:not(:has(*)) { display: none; }
  `,
})
export class CarteObjetComponent {
  /** Donnée brute (nom du patient, date de séance), pas une clé i18n. */
  readonly titre = input.required<string>();
  readonly statutLibelleCle = input<string | undefined>(undefined);
  readonly statutNuance = input<Nuance | undefined>(undefined);
  readonly statutCode = input<string | undefined>(undefined);
  readonly statutIcone = input<NomIcone | undefined>(undefined);
  readonly statutParametres = input<Record<string, unknown> | undefined>(undefined);
  readonly principale = input<ActionUi | null>(null);
  readonly secondaires = input<readonly ActionUi[]>([]);
  /** Carte atténuée (séance annulée) : fond neutre, titre barré. */
  readonly attenuee = input(false, { transform: booleanAttribute });

  protected readonly aPied = computed(() => this.principale() !== null || this.secondaires().length > 0);
}
