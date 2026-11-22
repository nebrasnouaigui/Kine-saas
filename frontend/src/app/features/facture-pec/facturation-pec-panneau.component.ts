import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur } from '../../core/api/erreur.util';
import { FacturationPec, RAISONS_NON_FACTURABLES, REFUS_FACTURATION, SIGNAUX_FACTURATION } from '../../core/api/facture-pec.models';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { formaterBp } from '../../shared/montant/montant';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { CODES_ERREUR_FACTURE_PEC, FacturePecService } from './facture-pec.service';

/**
 * La génération de la facture n'est pas livrée au lot 1 (T3) : le bouton existe mais reste désactivé, avec son explication.
 * Passer à `true` à la livraison de T3 (le panneau enverra alors nbSeances et totalTtcMillimes lus de l'aperçu).
 */
export const GENERATION_FACTURE_PEC_DISPONIBLE = false;

/**
 * Panneau « Facturation CNAM » du détail d'une PEC (S6b-5, permission FACTURE_PEC_GERER, KINE seulement ; le serveur reste l'autorité).
 * Aperçu en LECTURE : séances facturables (date, montant), séances non facturables avec leur raison, totaux HT, TVA et TTC au taux courant du
 * cabinet (indicatif : le taux est figé à la génération), compteurs, séances prévues restantes, signaux et raison du refus. Rien n'est écrit,
 * aucun numéro n'est consommé. Relu quand la PEC change (`version`). Les montants sont des millimes entiers (pipe dt).
 */
@Component({
  selector: 'app-facturation-pec-panneau',
  imports: [DtPipe, FormatJourPipe, MatButtonModule, MatProgressBarModule, NumeroDocumentComponent, TranslatePipe],
  host: { class: 'no-print' },
  template: `
    <section class="carte" [attr.aria-label]="'facturePec.titre' | translate">
      <h2 data-testid="facturation-titre">{{ 'facturePec.titre' | translate }}</h2>
      @if (chargement()) {
        <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="facturation-chargement" />
      }
      @if (erreur(); as k) {
        <p class="erreur" role="alert" data-testid="facturation-erreur">
          {{ k | translate }}
          <button mat-button type="button" (click)="charger()" data-testid="facturation-reessayer">{{ 'common.reessayer' | translate }}</button>
        </p>
      }

      @if (apercu(); as a) {
        <dl class="compteurs">
          <div><dt>{{ 'facturePec.base.libelle' | translate }}</dt><dd data-testid="facturation-base">{{ cleBase(a) | translate }}</dd></div>
          <div>
            <dt>{{ 'pec.tarif' | translate }}</dt>
            <dd data-testid="facturation-tarif">
              @if (a.tarifCnamMillimes !== null && a.tarifCnamMillimes !== undefined) {
                <bdi dir="ltr">{{ a.tarifCnamMillimes | dt }}</bdi>
              } @else {
                {{ 'facturePec.tarifAbsent' | translate }}
              }
            </dd>
          </div>
          <div><dt>{{ 'pec.compteur.faites' | translate }}</dt><dd data-testid="facturation-faites"><bdi dir="ltr">{{ a.faites }}</bdi></dd></div>
          <div><dt>{{ 'pec.compteur.planifiees' | translate }}</dt><dd data-testid="facturation-planifiees"><bdi dir="ltr">{{ a.planifiees }}</bdi></dd></div>
          <div><dt>{{ 'pec.compteur.restantes' | translate }}</dt><dd data-testid="facturation-restantes"><bdi dir="ltr">{{ a.restantes ?? '-' }}</bdi></dd></div>
        </dl>

        @if (a.factureActive; as f) {
          <p class="bandeau info" data-testid="facturation-facture-active">
            {{ 'facturePec.factureActive' | translate }} <app-numero-document [numero]="f.numeroAffiche" />
            @if (f.essai) {
              {{ ' ' }}({{ 'facturePec.essai' | translate }})
            }
          </p>
        }

        <h3>{{ 'facturePec.facturables' | translate: { n: a.seancesFacturables.length } }}</h3>
        @if (a.seancesFacturables.length) {
          <table class="lignes">
            <thead>
              <tr>
                <th scope="col">{{ 'facturePec.date' | translate }}</th>
                <th scope="col" class="montant">{{ 'facturePec.montant' | translate }}</th>
              </tr>
            </thead>
            <tbody>
              @for (l of a.seancesFacturables; track l.rendezVousId) {
                <tr data-testid="facturation-facturable">
                  <td><bdi dir="ltr">{{ l.dateSeance | formatJour }}</bdi></td>
                  <td class="montant"><bdi dir="ltr">{{ l.montantTtcMillimes | dt }}</bdi></td>
                </tr>
              }
            </tbody>
          </table>
        } @else {
          <p data-testid="facturation-aucune-facturable">{{ 'facturePec.aucuneFacturable' | translate }}</p>
        }

        @if (a.seancesNonFacturables.length) {
          <h3>{{ 'facturePec.nonFacturables' | translate: { n: a.seancesNonFacturables.length } }}</h3>
          <ul class="non-facturables">
            @for (s of a.seancesNonFacturables; track s.rendezVousId) {
              <li data-testid="facturation-non-facturable">
                <bdi dir="ltr">{{ s.dateSeance | formatJour }}</bdi> : {{ cleRaison(s.raison) | translate }}
              </li>
            }
          </ul>
        }

        <div aria-live="polite" data-testid="facturation-resume">
          <dl class="totaux">
            <div><dt>{{ 'facture.totalHt' | translate }}</dt><dd data-testid="facturation-ht"><bdi dir="ltr">{{ a.totalHtMillimes | dt }}</bdi></dd></div>
            <div>
              <dt>{{ 'facture.tva' | translate }} (<span data-testid="facturation-taux">{{ taux() }} %</span>)</dt>
              <dd data-testid="facturation-tva"><bdi dir="ltr">{{ a.totalTvaMillimes | dt }}</bdi></dd>
            </div>
            <div class="ttc"><dt>{{ 'facture.totalTtc' | translate }}</dt><dd data-testid="facturation-ttc"><bdi dir="ltr">{{ a.totalTtcMillimes | dt }}</bdi></dd></div>
          </dl>
          <p class="aide">{{ 'facturePec.tauxIndicatif' | translate }}</p>

          @if (a.planifiees > 0) {
            <p class="bandeau attention" role="status" data-testid="facturation-avertissement-restantes">{{ 'facturePec.restantesAvertissement' | translate: { n: a.planifiees } }}</p>
          }
          @for (s of signaux(); track s) {
            <p class="bandeau attention" role="status" [attr.data-testid]="'facturation-signal-' + s">{{ 'facturePec.signal.' + s | translate }}</p>
          }
          @if (cleRefus(a); as k) {
            <p class="bandeau info" role="status" data-testid="facturation-refus">{{ k | translate }}</p>
          }
        </div>

        <div class="actions">
          <button mat-flat-button type="button" [disabled]="!generationDisponible" aria-describedby="facturation-generer-aide" data-testid="facturation-generer">{{ 'facturePec.generer' | translate }}</button>
          @if (!generationDisponible) {
            <p class="aide" id="facturation-generer-aide" data-testid="facturation-generer-aide">{{ 'facturePec.genererBientot' | translate }}</p>
          }
        </div>
      }
    </section>
  `,
  styles: `
    :host { display: block; }
    .carte { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 1rem; margin-block-end: 1rem; }
    h2, h3 { margin-block: 0.25rem 0.5rem; }
    h3 { font-size: 1rem; }
    .erreur { color: var(--mat-sys-error); }
    .aide { margin-block: 0.25rem; font-size: 0.85rem; color: var(--mat-sys-on-surface-variant); }
    .compteurs { display: grid; grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr)); gap: 0.5rem 1rem; margin: 0 0 1rem; }
    .compteurs dt, .totaux dt { font-weight: 600; }
    .compteurs dd, .totaux dd { margin: 0; }
    .lignes { inline-size: 100%; border-collapse: collapse; font-variant-numeric: tabular-nums; }
    .lignes th, .lignes td { padding: 0.3rem 0.5rem; border-block-end: 1px solid var(--mat-sys-outline-variant); text-align: start; }
    .lignes .montant { text-align: end; }
    .non-facturables { margin-block: 0 1rem; padding-inline-start: 1.2rem; }
    .totaux { max-inline-size: 22rem; margin: 1rem 0 0; margin-inline-start: auto; }
    .totaux div { display: flex; justify-content: space-between; gap: 1rem; padding-block: 0.15rem; }
    .totaux .ttc { font-weight: 700; border-block-start: 2px solid currentColor; margin-block-start: 0.25rem; padding-block-start: 0.4rem; }
    .bandeau { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; padding: 0.6rem 0.9rem; margin-block: 0.5rem; border-radius: 0.5rem; border-inline-start: 6px solid; }
    .attention { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .info { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); }
    .actions { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; margin-block-start: 0.75rem; }
    .actions button { min-block-size: 2.75rem; }
  `,
})
export class FacturationPecPanneauComponent {
  /** Identifiant de la PEC dont on affiche l'aperçu. */
  readonly pecId = input.required<string>();
  /** Version de la PEC : un changement (confirmation, accord, réouverture) relit l'aperçu. */
  readonly version = input<number | undefined>(undefined);

  private readonly service = inject(FacturePecService);

  protected readonly generationDisponible = GENERATION_FACTURE_PEC_DISPONIBLE;
  protected readonly apercu = signal<FacturationPec | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly taux = computed(() => formaterBp(this.apercu()?.tauxTvaBp ?? 0));
  /** Seuls les signaux connus sont affichés (catalogue extensible côté serveur : un signal inconnu est toléré, ignoré). */
  protected readonly signaux = computed(() => (this.apercu()?.signaux ?? []).filter((s) => (SIGNAUX_FACTURATION as readonly string[]).includes(s)));

  constructor() {
    effect(() => {
      this.pecId();
      this.version();
      untracked(() => this.charger());
    });
  }

  protected charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.apercu(this.pecId()).subscribe({
      next: (a) => {
        this.chargement.set(false);
        this.apercu.set(a);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.apercu.set(null);
        this.erreur.set(cleErreur(e, CODES_ERREUR_FACTURE_PEC));
      },
    });
  }

  protected cleBase(a: FacturationPec): string {
    return `facturePec.base.${a.base === 'TOTAL' ? 'TOTAL' : 'PART_CNAM'}`;
  }

  protected cleRaison(raison: string): string {
    return `raisonNonFacturable.${(RAISONS_NON_FACTURABLES as readonly string[]).includes(raison) ? raison : 'AUTRE'}`;
  }

  /** Le serveur décide (`generable`, `refus`) : le client ne recalcule jamais. Un refus inconnu est affiché par le message générique. */
  protected cleRefus(a: FacturationPec): string | null {
    if (a.generable || !a.refus) return null;
    return (REFUS_FACTURATION as readonly string[]).includes(a.refus) ? `error.${a.refus}` : 'error.UNKNOWN';
  }
}
