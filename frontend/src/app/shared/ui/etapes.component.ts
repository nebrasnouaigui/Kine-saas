import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { IconeComponent } from './icone.component';
import { NomIcone } from './icones';

export type EtatEtape = 'fait' | 'en_cours' | 'attente' | 'bloque' | 'a_venir';

export interface EtapeUi {
  /** Code stable (`data-code`, `data-testid` = `etape-<code>`). */
  code: string;
  libelleCle: string;
  etat: EtatEtape;
  /** Texte d'appoint sous l'étape (ex. « Réponse de la CNAM attendue »). */
  detailCle?: string;
  /** Paramètres d'interpolation du libellé et du détail (comptages, montants déjà formatés). */
  parametres?: Record<string, unknown>;
}

const ICONE_PAR_ETAT: Record<EtatEtape, NomIcone> = { fait: 'coche', en_cours: 'encours', attente: 'horloge', bloque: 'erreur', a_venir: 'cercle' };
/** États qui désignent l'étape courante (la première trouvée). */
const ETATS_COURANTS: readonly EtatEtape[] = ['en_cours', 'attente', 'bloque'];

/**
 * Stepper (U1b.4). Longueur libre : une étape de plus (« Déclaration » après S7a) s'ajoute par les données, sans toucher au composant.
 * L'état n'est jamais porté par la couleur seule : mot, icône et forme du repère (pointillé pour « à venir »).
 * Horizontal à partir de 768 px, vertical compact en dessous. L'étape courante porte `aria-current="step"`.
 */
@Component({
  selector: 'app-etapes',
  imports: [TranslatePipe, IconeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ol class="etapes" [class.horizontal]="!mobile()" [attr.aria-label]="'ui.etapes.groupe' | translate" data-testid="etapes">
      @for (e of vue().etapes; track e.code; let i = $index) {
        <li class="etape" [attr.data-code]="e.code" [attr.data-etat]="e.etat" [attr.data-testid]="'etape-' + e.code"
          [attr.aria-current]="i === vue().courante ? 'step' : null">
          <span class="lecteur">{{ 'ui.etapes.lecteur' | translate: { n: i + 1, total: vue().etapes.length, libelle: (e.libelleCle | translate: e.parametres), etat: ('ui.etapes.etat.' + e.etat | translate) } }}</span>
          <span class="repere" aria-hidden="true"><app-icone [nom]="icone(e.etat)" /></span>
          <span class="texte" aria-hidden="true">
            <span class="libelle">{{ e.libelleCle | translate: e.parametres }}</span>
            <span class="etat-mot">{{ 'ui.etapes.etat.' + e.etat | translate }}</span>
          </span>
          @if (e.detailCle) {
            <span class="detail">{{ e.detailCle | translate: e.parametres }}</span>
          }
        </li>
      }
    </ol>
  `,
  styles: `
    :host { display: block; }
    .etapes { list-style: none; margin: 0; padding: 0; display: grid; gap: 0; }
    .etape { display: grid; grid-template-columns: 2rem 1fr; column-gap: var(--kine-espace-3); position: relative; padding-block-end: var(--kine-espace-3); }
    .etape::before { content: ''; position: absolute; inset-inline-start: calc(1rem - 1px); inset-block: 2rem 0; border-inline-start: 2px solid var(--kine-separateur); }
    .etape:last-child::before { display: none; }
    .lecteur { position: absolute; inline-size: 1px; block-size: 1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
    .repere { grid-row: 1; grid-column: 1; inline-size: 2rem; block-size: 2rem; border-radius: 50%; display: flex; align-items: center; justify-content: center; border: 2px solid; }
    .texte { grid-column: 2; min-block-size: 2rem; display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-1) var(--kine-espace-2); }
    .libelle { font-weight: 700; }
    .etat-mot { font-size: var(--kine-texte-petit); font-weight: 600; }
    .detail { grid-column: 2; font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire); }
    .etape[data-etat='fait'] .repere { background: var(--kine-succes-fond); color: var(--kine-succes-texte); border-color: var(--kine-succes-bord); }
    .etape[data-etat='en_cours'] .repere { background: var(--kine-primaire); color: var(--kine-sur-primaire); border-color: var(--kine-primaire); }
    .etape[data-etat='attente'] .repere { background: var(--kine-attention-fond); color: var(--kine-attention-texte); border-color: var(--kine-attention-bord); }
    .etape[data-etat='bloque'] .repere { background: var(--kine-erreur-fond); color: var(--kine-erreur-texte); border-color: var(--kine-erreur-bord); }
    .etape[data-etat='a_venir'] .repere { background: var(--kine-surface); color: var(--kine-neutre-texte); border-style: dashed; border-color: var(--kine-neutre-bord); }
    .etape[data-etat='a_venir'] .libelle { font-weight: 600; color: var(--kine-texte-secondaire); }
    .horizontal { grid-auto-flow: column; grid-auto-columns: 1fr; gap: var(--kine-espace-3); }
    .horizontal .etape { grid-template-columns: 1fr; row-gap: var(--kine-espace-2); padding-block-end: 0; justify-items: start; }
    .horizontal .repere, .horizontal .texte, .horizontal .detail { grid-column: 1; }
    .horizontal .texte { grid-row: 2; }
    .horizontal .detail { grid-row: 3; }
    .horizontal .etape::before { inset-inline-start: 2.25rem; inset-block: 1rem auto; inline-size: calc(100% - 1.5rem); border-inline-start: 0; border-block-start: 2px solid var(--kine-separateur); block-size: 0; }
  `,
})
export class EtapesComponent {
  protected readonly mobile = inject(ECRAN_MOBILE);
  readonly etapes = input.required<readonly EtapeUi[]>();

  protected readonly vue = computed(() => {
    const etapes = this.etapes();
    for (const e of etapes) if (!(e.etat in ICONE_PAR_ETAT)) throw new Error(`Etapes : état inconnu « ${String(e.etat)} » pour l'étape « ${e.code} ».`);
    return { etapes, courante: etapes.findIndex((e) => ETATS_COURANTS.includes(e.etat)) };
  });

  protected icone(etat: EtatEtape): NomIcone {
    return ICONE_PAR_ETAT[etat];
  }
}
