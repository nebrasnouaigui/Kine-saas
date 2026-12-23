import { ChangeDetectionStrategy, Component, booleanAttribute, computed, inject, input, output } from '@angular/core';
import { Router } from '@angular/router';
import { ActionUi } from './action-ui';
import { EtatVideComponent } from './etat-vide.component';
import { CodeEtatVide, ETATS_VIDES } from './etats-vides';

/**
 * État vide d'une liste, piloté par la table `ETATS_VIDES` (U4a.5). Le conteneur garde le `data-testid` historique de la liste (e2e) et porte `data-code`.
 * Le bouton (garde de permission dans `ProchaineAction`) ouvre le `chemin` de la table, ou émet `declencher` quand l'écran doit agir lui-même.
 */
@Component({
  selector: 'app-etat-vide-liste',
  imports: [EtatVideComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div [attr.data-testid]="def().testid" [attr.data-code]="code()">
      <app-etat-vide [titreCle]="def().titreCle" [texteCle]="def().texteCle" [action]="action()" [positif]="def().positif === true" />
    </div>
  `,
  styles: `:host { display: block; }`,
})
export class EtatVideListeComponent {
  private readonly router = inject(Router);
  readonly code = input.required<CodeEtatVide>();
  /** Sans bouton ni « À faire par » : l'écran hôte porte déjà SON action principale (un seul bouton principal par écran, U2). */
  readonly sansAction = input(false, { transform: booleanAttribute });
  /** Émis quand l'action n'a pas de `chemin` dans la table. */
  readonly declencher = output<void>();

  protected readonly def = computed(() => ETATS_VIDES[this.code()]);
  protected readonly action = computed<ActionUi | null>(() => {
    const a = this.def().action;
    if (!a || this.sansAction()) return null;
    return {
      id: `vide-${this.code()}`, libelleCle: a.libelleCle, roleLibelleCle: a.libelleCle, testid: a.testid, permission: a.permission,
      declencher: () => (a.chemin ? void this.router.navigate([a.chemin]) : this.declencher.emit()),
    };
  });
}
