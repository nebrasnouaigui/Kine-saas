import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ICONE_PAR_NUANCE, Nuance, estNuance } from '../../core/statuts/nuances';
import { IconeComponent } from './icone.component';
import { NomIcone } from './icones';

/**
 * Pastille de statut en langage clair (U1b.3) : le MOT et l'ICÔNE sont toujours rendus ensemble, la nuance ne sert qu'à l'accentuer.
 * `libelleCle`, `nuance` et `code` sont obligatoires ; une valeur vide ou inconnue fait échouer le rendu (jamais de pastille muette).
 * `code` est posé en `data-code` : les e2e lisent le code stable, pas le mot affiché.
 */
@Component({
  selector: 'app-statut-badge',
  imports: [TranslatePipe, IconeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="badge" [attr.data-nuance]="vue().nuance" [attr.data-code]="vue().code">
      <app-icone [nom]="vue().icone" />
      <span class="mot">{{ vue().libelleCle | translate: parametres() }}</span>
    </span>
  `,
  styles: `
    :host { display: inline-flex; }
    .badge {
      display: inline-flex; align-items: center; gap: var(--kine-espace-1); min-block-size: 1.75rem; padding-inline: var(--kine-espace-2);
      border: 1px solid var(--n-bord); border-radius: var(--kine-rayon-pastille); background: var(--n-fond); color: var(--n-texte);
      font-size: var(--kine-texte-petit); font-weight: 600; white-space: nowrap;
    }
    .badge app-icone { inline-size: 1rem; block-size: 1rem; }
    .badge[data-nuance='neutre'] { --n-fond: var(--kine-neutre-fond); --n-texte: var(--kine-neutre-texte); --n-bord: var(--kine-neutre-bord); }
    .badge[data-nuance='cours'] { --n-fond: var(--kine-cours-fond); --n-texte: var(--kine-cours-texte); --n-bord: var(--kine-cours-bord); }
    .badge[data-nuance='succes'] { --n-fond: var(--kine-succes-fond); --n-texte: var(--kine-succes-texte); --n-bord: var(--kine-succes-bord); }
    .badge[data-nuance='attention'] { --n-fond: var(--kine-attention-fond); --n-texte: var(--kine-attention-texte); --n-bord: var(--kine-attention-bord); }
    .badge[data-nuance='erreur'] { --n-fond: var(--kine-erreur-fond); --n-texte: var(--kine-erreur-texte); --n-bord: var(--kine-erreur-bord); }
  `,
})
export class StatutBadgeComponent {
  /** Clé i18n du mot affiché (obligatoire, non vide). */
  readonly libelleCle = input.required<string>();
  readonly nuance = input.required<Nuance>();
  /** Code stable du statut (ex. `PLANIFIE`) : posé en `data-code`. */
  readonly code = input.required<string>();
  /** Icône ; par défaut celle de la nuance. Toujours rendue. */
  readonly icone = input<NomIcone | undefined>(undefined);
  /** Paramètres d'interpolation du libellé (comptages). */
  readonly parametres = input<Record<string, unknown> | undefined>(undefined);

  protected readonly vue = computed(() => {
    const libelleCle = this.libelleCle();
    const nuance = this.nuance();
    const code = this.code();
    if (!libelleCle?.trim()) throw new Error('StatutBadge : le libellé est obligatoire (une nuance sans mot est interdite).');
    if (!estNuance(nuance)) throw new Error(`StatutBadge : nuance inconnue « ${String(nuance)} » (neutre, cours, succes, attention, erreur).`);
    if (!code?.trim()) throw new Error('StatutBadge : le code est obligatoire (data-code lu par les e2e).');
    return { libelleCle, nuance, code, icone: this.icone() ?? ICONE_PAR_NUANCE[nuance] };
  });
}
