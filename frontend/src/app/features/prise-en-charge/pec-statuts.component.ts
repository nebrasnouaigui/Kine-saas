import { Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { statutAccordPec, statutCyclePec } from '../../core/statuts/statut-pec';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';

/**
 * Deux statuts DISTINCTS d'une PEC, en mots (U3b.2, tableaux 2.1 et 2.2 de workflows-metier.md) : le cycle (« Brouillon », « Confirmée (validée par le cabinet) »)
 * et l'accord de la CNAM (« Réponse de la CNAM attendue », « Accord réduit : X séances sur Y »...). Confirmer n'est PAS un accord CNAM.
 * Les libellés, nuances et codes viennent du module `core/statuts/statut-pec` (une seule source) ; le mot et l'icône sont toujours rendus (jamais la couleur seule).
 */
@Component({
  selector: 'app-pec-statuts',
  imports: [StatutBadgeComponent, TranslatePipe],
  template: `
    @let c = ligneCycle();
    @let a = ligneAccord();
    <span class="badge" [attr.data-testid]="prefixe() + '-cycle'" [attr.data-code]="c.code">
      <app-statut-badge [libelleCle]="c.libelleCle" [nuance]="c.nuance" [code]="c.code" [icone]="c.icone" />
    </span>
    <span class="pastille" [attr.data-testid]="prefixe() + '-accord'" [attr.data-code]="a.code">
      <app-statut-badge [libelleCle]="a.libelleCle" [nuance]="a.nuance" [code]="a.code" [icone]="a.icone" [parametres]="a.parametres" />
    </span>
    @if (a.detailCle) {
      <span class="detail" [attr.data-testid]="prefixe() + '-accord-detail'">{{ a.detailCle | translate: a.parametres }}</span>
    }
  `,
  styles: `
    :host { display: inline-flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2); }
    .detail { font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire); }
  `,
})
export class PecStatutsComponent {
  readonly cycle = input.required<string>();
  readonly accord = input.required<string>();
  /** Séances autorisées et prescrites : « Accord réduit : X séances sur Y », « X séances accordées ». */
  readonly autorisees = input<number | null | undefined>(undefined);
  readonly prescrites = input<number | null | undefined>(undefined);
  readonly prefixe = input('pec');
  /** Un statut inconnu (futur serveur) reste affiché sans casser l'écran. */
  protected readonly ligneCycle = computed(() => statutCyclePec(this.cycle()));
  protected readonly ligneAccord = computed(() => statutAccordPec({ statutAccord: this.accord(), autorisees: this.autorisees(), prescrites: this.prescrites() }));
}
