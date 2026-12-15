import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { MOTIFS_AVOIR } from '../../core/api/facture.models';
import { FacturePec } from '../../core/api/facture-pec.models';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { formaterBp } from '../../shared/montant/montant';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { CLE_MENTIONS_PROVISOIRES, MENTIONS_FACTURE_PEC_PROVISOIRES } from '../facture/facture-mentions';

/**
 * Le DOCUMENT d'une facture CNAM ou d'un avoir (instantané figé à l'émission), sans barre d'actions : extrait de `FacturePecImprimableComponent` (S7a lot 2) pour être rendu à
 * l'identique par la facture seule ET par l'impression en lot de la déclaration (une facture par page). Les `data-testid` sont ceux de la facture seule.
 * Les actions de la page (classe `no-print`) restent dans la coquille qui l'entoure.
 */
@Component({
  selector: 'app-facture-pec-document',
  imports: [DtPipe, FormatJourPipe, NumeroDocumentComponent, RouterLink, TranslatePipe],
  template: `
  @let f = facture();
  <article class="document-imprimable" [class.essai]="f.essai" [class.annulee]="f.statut === 'ANNULEE'" [class.avoir]="f.type === 'AVOIR'" data-testid="facture-pec-document">
      @if (f.essai) {
        <div class="filigrane essai" data-testid="facture-pec-filigrane-essai">{{ 'facture.essai' | translate }}</div>
      }
      @if (f.statut === 'ANNULEE') {
        <div class="filigrane annulee" data-testid="facture-pec-filigrane-annulee">{{ 'facture.annulee' | translate }}</div>
      }

      <header class="entete">
        <section class="emetteur">
          <p class="nom" data-testid="facture-pec-emetteur-nom">{{ f.emetteurNom }}</p>
          @if (f.emetteurAdresse) {
            <p data-testid="facture-pec-emetteur-adresse">{{ f.emetteurAdresse }}</p>
          }
          @if (f.emetteurIdentifiantFiscal) {
            <p data-testid="facture-pec-emetteur-if">{{ 'facture.identifiantFiscal' | translate }} : <bdi dir="ltr">{{ f.emetteurIdentifiantFiscal }}</bdi></p>
          }
        </section>
        <section class="titre">
          <h1>
            <span data-testid="facture-pec-type">{{ 'facturePec.facture.type.' + f.type | translate }}</span>
            @if (f.essai) {
              {{ ' ' }}<span data-testid="facture-pec-titre-essai">{{ 'facture.suffixeEssai' | translate }}</span>
            }
          </h1>
          <p class="numero" data-testid="facture-pec-numero">{{ 'facture.numero' | translate }} <app-numero-document [numero]="f.numeroAffiche" /></p>
          <p data-testid="facture-pec-date-emission">{{ 'facture.dateEmission' | translate }} : {{ f.dateEmission | formatJour }}</p>
        </section>
      </header>

      <section class="client">
        <p>{{ 'facture.client' | translate }} : <strong data-testid="facture-pec-client">{{ f.clientNom }}</strong></p>
        <p data-testid="facture-pec-pec">{{ 'facturePec.facture.pec' | translate }} : <bdi dir="ltr">{{ f.pecCode }}</bdi></p>
        <p data-testid="facture-pec-praticien">{{ 'facturePec.facture.praticien' | translate }} : {{ f.praticienNom }}</p>
        <p data-testid="facture-pec-periode">
          {{ 'facturePec.facture.periode' | translate }} :
          <bdi dir="ltr">{{ 'facturePec.facture.periodeValeur' | translate: { debut: (f.datePremiereSeance | formatJour), fin: (f.dateDerniereSeance | formatJour) } }}</bdi>
        </p>
        <p data-testid="facture-pec-nb-seances">{{ 'facturePec.facture.nbSeances' | translate }} : <bdi dir="ltr">{{ f.nbSeances }}</bdi></p>
        <p data-testid="facture-pec-base">{{ 'facturePec.base.libelle' | translate }} : {{ cleBase() | translate }}</p>
      </section>

      @if (f.type === 'AVOIR') {
        <section class="avoir-infos">
          @if (f.motifAvoir) {
            <p data-testid="facture-pec-motif-avoir">{{ 'facture.motifAvoir' | translate }} : {{ motifCle() | translate }}</p>
          }
          @if (f.factureOrigineId) {
            <p data-testid="facture-pec-origine">
              {{ 'facturePec.facture.origine' | translate }}
              <a [routerLink]="['/factures-pec', f.factureOrigineId]"><app-numero-document [numero]="f.factureOrigineNumeroAffiche ?? ''" /></a>
            </p>
          }
        </section>
        <p class="sans-ligne" data-testid="facture-pec-sans-ligne">{{ 'facturePec.facture.avoirSansLigne' | translate }}</p>
      } @else {
        <table class="lignes">
          <caption class="sr-only">{{ 'facturePec.facture.seances' | translate }}</caption>
          <thead>
            <tr>
              <th scope="col">{{ 'facturePec.date' | translate }}</th>
              <th scope="col" class="montant">{{ 'facturePec.montant' | translate }}</th>
            </tr>
          </thead>
          <tbody>
            @for (l of f.lignes; track l.rendezVousId) {
              <tr data-testid="facture-pec-ligne">
                <td><bdi dir="ltr">{{ l.dateSeance | formatJour }}</bdi></td>
                <td class="montant"><bdi dir="ltr">{{ l.montantTtcMillimes | dt }}</bdi></td>
              </tr>
            }
          </tbody>
        </table>
      }

      <dl class="totaux">
        <div>
          <dt>{{ 'facture.totalHt' | translate }}</dt>
          <dd class="montant" data-testid="facture-pec-ht"><bdi dir="ltr">{{ f.totalHtMillimes | dt }}</bdi></dd>
        </div>
        <div>
          <dt>{{ 'facture.tva' | translate }} (<span data-testid="facture-pec-taux" dir="ltr">{{ taux() }} %</span>)</dt>
          <dd class="montant" data-testid="facture-pec-tva"><bdi dir="ltr">{{ f.totalTvaMillimes | dt }}</bdi></dd>
        </div>
        <div class="ttc">
          <dt>{{ 'facture.totalTtc' | translate }}</dt>
          <dd class="montant" data-testid="facture-pec-ttc"><bdi dir="ltr">{{ f.totalTtcMillimes | dt }}</bdi></dd>
        </div>
      </dl>

      <footer class="mentions">
        <ul data-testid="facture-pec-mentions">
          @for (cle of mentions(); track cle) {
            <li>{{ cle | translate }}</li>
          }
        </ul>
        <p class="provisoires" data-testid="facture-pec-mentions-provisoires">{{ cleProvisoires | translate }}</p>
      </footer>
    </article>
  `,
  styles: `
    :host { display: block; }
    .sr-only { position: absolute; inline-size: 1px; block-size: 1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
    .document-imprimable { position: relative; overflow: hidden; max-inline-size: 48rem; margin-inline: auto; padding: 1.5rem; border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; background: var(--kine-imprime-fond); color: var(--kine-imprime-texte); }
    .entete { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 1rem; margin-block-end: 1rem; }
    .emetteur .nom { font-weight: 700; }
    .titre h1 { margin: 0; font-size: 1.6rem; }
    .entete p, .client p, .avoir-infos p { margin-block: 0.15rem; }
    .lignes { inline-size: 100%; border-collapse: collapse; margin-block: 1rem; font-variant-numeric: tabular-nums; }
    .lignes th, .lignes td { padding: 0.3rem 0.5rem; border-block-end: 1px solid var(--kine-neutre-bord); text-align: start; }
    .lignes .montant, .totaux .montant { text-align: end; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
    .sans-ligne { margin-block: 1rem; font-style: italic; }
    .totaux { max-inline-size: 22rem; margin-inline-start: auto; }
    .totaux div { display: flex; justify-content: space-between; gap: 1rem; padding-block: 0.15rem; }
    .totaux dd, .totaux dt { margin: 0; }
    .totaux .ttc { font-weight: 700; border-block-start: 2px solid var(--kine-imprime-texte); margin-block-start: 0.25rem; padding-block-start: 0.4rem; }
    .mentions { margin-block-start: 1.5rem; font-size: 0.85rem; }
    .mentions ul { margin: 0; padding-inline-start: 1.2rem; }
    .provisoires { font-style: italic; margin-block-start: 0.5rem; }
    /* U3b.8 (D-C5) : le filigrane est calé EN BAS du document, derrière le contenu (z-index), très pâle ; tout le reste passe au-dessus : il ne recouvre ni les dates ni le lien d'origine. */
    .filigrane { position: absolute; inset-inline: 0; inset-block-end: 3rem; z-index: 0; text-align: center; font-size: 2.4rem; font-weight: 800; text-transform: uppercase; opacity: 0.12; transform: rotate(-8deg); pointer-events: none; user-select: none; color: var(--kine-erreur-texte); }
    .filigrane.annulee { color: var(--kine-imprime-texte); inset-block-end: 8rem; }
    .document-imprimable > :not(.filigrane) { position: relative; z-index: 1; }
    .document-imprimable.essai, .document-imprimable.annulee { padding-block-end: 6rem; }
    .document-imprimable.essai.annulee { padding-block-end: 11rem; }
    @media print {
      .no-print { display: none !important; }
      .document-imprimable { border: 0; max-inline-size: none; padding: 0; }
      .filigrane { opacity: 0.15; }
      tr { break-inside: avoid; }
      * { print-color-adjust: exact; -webkit-print-color-adjust: exact; }
    }
  `,
})
export class FacturePecDocumentComponent {
  readonly facture = input.required<FacturePec>();

  protected readonly cleProvisoires = CLE_MENTIONS_PROVISOIRES;
  protected readonly taux = computed(() => formaterBp(this.facture().tauxTvaBp ?? 0));
  protected readonly mentions = computed(() => MENTIONS_FACTURE_PEC_PROVISOIRES(this.facture()));
  protected readonly cleBase = computed(() => `facturePec.base.${this.facture().base === 'TOTAL' ? 'TOTAL' : 'PART_CNAM'}`);
  protected readonly motifCle = computed(() => {
    const m = this.facture().motifAvoir;
    return `avoir.motif.${(MOTIFS_AVOIR as readonly string[]).includes(m ?? '') ? m : 'AUTRE'}`;
  });
}
