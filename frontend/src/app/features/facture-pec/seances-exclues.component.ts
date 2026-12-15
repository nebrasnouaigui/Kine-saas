import { Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { RAISONS_NON_FACTURABLES, SeanceNonFacturable } from '../../core/api/facture-pec.models';
import { Nuance, ICONE_PAR_NUANCE } from '../../core/statuts/nuances';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { IconeComponent } from '../../shared/ui/icone.component';

/** Nuance par raison (tableau 2.7) : pour le patient, « hors accord » et « au-delà » ont un coût (Attention) ; « déjà encaissée » n'en a pas (Neutre). Jamais Erreur : ce n'est pas un échec. */
const NUANCE: Record<string, Nuance> = { HORS_ACCORD: 'attention', AU_DELA_ACCORD: 'attention', ENCAISSEE_HORS_CNAM: 'neutre', AUTRE: 'neutre' };

/**
 * Séances exclues de la facture CNAM (U3b.5, tableau 2.7 de workflows-metier.md) : chacune porte sa RAISON en mots simples et ce que cela change pour le patient.
 * Utilisé par le panneau d'aperçu et par la confirmation de génération. Une raison inconnue (futur serveur) est expliquée par le message neutre « Non facturable ».
 */
@Component({
  selector: 'app-seances-exclues',
  imports: [FormatJourPipe, IconeComponent, TranslatePipe],
  // Jamais imprimé : il vit dans le panneau d'aperçu et dans la confirmation de génération.
  host: { class: 'no-print' },
  template: `
    <ul class="exclues">
      @for (l of lignes(); track l.seance.rendezVousId) {
        <li class="exclue" [attr.data-testid]="testid()" [attr.data-raison]="l.raison" [attr.data-nuance]="l.nuance">
          <app-icone [nom]="l.icone" />
          <span class="corps">
            <bdi dir="ltr" class="date">{{ l.seance.dateSeance | formatJour }}</bdi>
            <span class="raison">{{ 'raisonNonFacturable.' + l.raison | translate }}</span>
            <span class="effet">{{ 'raisonNonFacturable.effet.' + l.raison | translate }}</span>
          </span>
        </li>
      }
    </ul>
  `,
  styles: `
    :host { display: block; }
    .exclues { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--kine-espace-2); }
    .exclue { display: flex; gap: var(--kine-espace-2); align-items: flex-start; padding: var(--kine-espace-2) var(--kine-espace-3); border: 1px solid var(--n-bord); border-inline-start-width: 4px; border-radius: var(--kine-rayon); background: var(--n-fond); color: var(--n-texte); }
    .exclue[data-nuance='attention'] { --n-fond: var(--kine-attention-fond); --n-texte: var(--kine-attention-texte); --n-bord: var(--kine-attention-bord); }
    .exclue[data-nuance='neutre'] { --n-fond: var(--kine-neutre-fond); --n-texte: var(--kine-neutre-texte); --n-bord: var(--kine-neutre-bord); }
    .corps { display: flex; flex-wrap: wrap; gap: 0 var(--kine-espace-2); min-inline-size: 0; overflow-wrap: anywhere; }
    .date { font-weight: 700; }
    .raison { font-weight: 600; }
    .effet { flex-basis: 100%; font-size: var(--kine-texte-petit); }
  `,
})
export class SeancesExcluesComponent {
  readonly seances = input.required<readonly SeanceNonFacturable[]>();
  /** `data-testid` de chaque ligne (celui que portait l'écran appelant). */
  readonly testid = input('seance-exclue');

  protected readonly lignes = computed(() =>
    this.seances().map((seance) => {
      const raison = (RAISONS_NON_FACTURABLES as readonly string[]).includes(seance.raison) ? seance.raison : 'AUTRE';
      const nuance = NUANCE[raison];
      return { seance, raison, nuance, icone: ICONE_PAR_NUANCE[nuance] };
    }),
  );
}
