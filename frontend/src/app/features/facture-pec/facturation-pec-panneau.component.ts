import { Component, ElementRef, Injector, afterNextRender, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { ErreurMetier, erreurMetierDe, erreurMetierDeCode } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { FactureRef } from '../../core/api/encaissement.models';
import { FacturationPec, SIGNAUX_FACTURATION } from '../../core/api/facture-pec.models';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { formaterBp } from '../../shared/montant/montant';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { FacturePecService } from './facture-pec.service';
import { SeancesExcluesComponent } from './seances-exclues.component';
import { GenererFacturePecDialogComponent, GenererFacturePecDialogData, GenererFacturePecDialogResultat } from './generer-facture-pec-dialog.component';

/**
 * Génération de la facture CNAM livrée (S6b T3) : le dialogue envoie nbSeances et totalTtcMillimes lus de l'aperçu. Le drapeau reste le point d'arrêt
 * unique si la génération doit être coupée côté écran (le serveur reste l'autorité).
 */
export const GENERATION_FACTURE_PEC_DISPONIBLE = true;

/**
 * Panneau « Facturation CNAM » du détail d'une PEC (S6b-5, permission FACTURE_PEC_GERER, KINE seulement ; le serveur reste l'autorité).
 * Aperçu en LECTURE : séances facturables (date, montant), séances non facturables avec leur raison, totaux HT, TVA et TTC au taux courant du
 * cabinet (indicatif : le taux est figé à la génération), compteurs, séances prévues restantes, signaux et raison du refus. Rien n'est écrit,
 * aucun numéro n'est consommé. Relu à l'ouverture, quand la PEC change (`version`) et par « Actualiser » (D-79 : une séance changée dans l'agenda).
 * Génération (T3) : le bouton n'est actif que si le serveur dit `generable` ; un refus 409 relit l'aperçu et l'explique ; une facture active
 * remplace le bouton par un lien vers elle. Les montants sont des millimes entiers (pipe dt).
 */
@Component({
  selector: 'app-facturation-pec-panneau',
  imports: [ComptagePipe, DtPipe, ErreurMetierComponent, FormatJourPipe, MatButtonModule, MatProgressBarModule, NumeroDocumentComponent, RouterLink, SeancesExcluesComponent, TranslatePipe],
  host: { class: 'no-print' },
  template: `
    <section class="carte" [attr.aria-label]="'facturePec.titre' | translate">
      <div class="entete">
        <h2 data-testid="facturation-titre">{{ 'facturePec.titre' | translate }}</h2>
        <button mat-stroked-button type="button" [disabled]="chargement()" (click)="charger('facturation-resume')" data-testid="facturation-actualiser">{{ 'facturePec.actualiser' | translate }}</button>
      </div>
      @if (chargement()) {
        <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="facturation-chargement" />
      }
      @if (erreur(); as e) {
        <app-erreur-metier [erreur]="e" testid="facturation-erreur" />
        <button mat-button type="button" (click)="charger()" data-testid="facturation-reessayer">{{ 'common.reessayer' | translate }}</button>
      }

      @if (explication(); as e) {
        <!-- Refus 409 du serveur : message de déblocage (le « data-code » dit lequel). La raison de l'accord reste affichée à côté (S6b-5). -->
        <app-erreur-metier [erreur]="e" testid="facturation-explication" />
        @if (raison(); as r) {
          <p class="raison" data-testid="facturation-explication-raison">{{ r | translate }}</p>
        }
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

        <!-- U3b.4 (D-C2) : une facture déjà générée se lit au présent (« Séances facturées »), pas au futur. -->
        <h3 data-testid="facturation-titre-seances">{{ (a.factureActive ? 'facturePec.facturees' : 'facturePec.facturables') | translate: { n: a.seancesFacturables.length } }}</h3>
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
          <!-- U3b.5 : la raison en mots simples ET ce que cela change pour le patient (tableau 2.7). -->
          <app-seances-exclues [seances]="a.seancesNonFacturables" testid="facturation-non-facturable" />
        }

        @if (a.factureActive ? a.factureActive.essai : a.essai) {
          <p class="bandeau info" role="status" data-testid="facturation-mode-essai">{{ (a.factureActive ? 'facturePec.modeEssaiActif' : 'facturePec.modeEssai') | translate }}</p>
        }
        <div aria-live="polite" tabindex="-1" data-testid="facturation-resume">
          <dl class="totaux">
            <div><dt>{{ 'facture.totalHt' | translate }}</dt><dd data-testid="facturation-ht"><bdi dir="ltr">{{ a.totalHtMillimes | dt }}</bdi></dd></div>
            <div>
              <dt>{{ 'facture.tva' | translate }} (<span data-testid="facturation-taux">{{ taux() }} %</span>)</dt>
              <dd data-testid="facturation-tva"><bdi dir="ltr">{{ a.totalTvaMillimes | dt }}</bdi></dd>
            </div>
            <div class="ttc"><dt>{{ 'facture.totalTtc' | translate }}</dt><dd data-testid="facturation-ttc"><bdi dir="ltr">{{ a.totalTtcMillimes | dt }}</bdi></dd></div>
          </dl>
          <p class="aide">{{ (a.factureActive ? 'facturePec.tauxIndicatifFacture' : 'facturePec.tauxIndicatif') | translate }}</p>

          @if (a.planifiees > 0) {
            <p class="bandeau attention" role="status" data-testid="facturation-avertissement-restantes">{{ ('facturePec.restantesAvertissement' | comptage: a.planifiees) | translate: { n: a.planifiees } }}</p>
          }
          @for (s of signaux(); track s) {
            <p class="bandeau attention" role="status" [attr.data-testid]="'facturation-signal-' + s">{{ 'facturePec.signal.' + s | translate }}</p>
          }
          @if (erreurRefus(a); as r) {
            <!-- U3b.4 : le motif de blocage est un message de déblocage (quoi, comment, qui) avec sa première action ; le conteneur garde son id et son data-testid. -->
            <div id="facturation-refus" data-testid="facturation-refus">
              <app-erreur-metier [erreur]="r" testid="facturation-refus-message" [focus]="false" />
            </div>
          }
        </div>

        <div class="actions">
          @if (a.factureActive; as f) {
            <a mat-flat-button [routerLink]="['/factures-pec', f.id]" data-testid="facturation-ouvrir-facture">{{ 'facturePec.ouvrirFacture' | translate }}</a>
          } @else {
            <button mat-flat-button type="button" [disabled]="!generationDisponible || !a.generable" [attr.aria-describedby]="a.generable ? null : 'facturation-refus'" (click)="generer(a)" data-testid="facturation-generer">{{ 'facturePec.generer' | translate }}</button>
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
    app-seances-exclues { margin-block-end: 1rem; }
    .totaux { max-inline-size: 22rem; margin: 1rem 0 0; margin-inline-start: auto; }
    .totaux div { display: flex; justify-content: space-between; gap: 1rem; padding-block: 0.15rem; }
    .totaux .ttc { font-weight: 700; border-block-start: 2px solid currentColor; margin-block-start: 0.25rem; padding-block-start: 0.4rem; }
    .bandeau { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; padding: 0.6rem 0.9rem; margin-block: 0.5rem; border-radius: 0.5rem; border-inline-start: 6px solid; }
    .attention { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    .info { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem; }
    .entete button { min-block-size: 2.75rem; }
    .actions { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; margin-block-start: 0.75rem; }
    .actions button, .actions a { min-block-size: 2.75rem; }
  `,
})
export class FacturationPecPanneauComponent {
  /** Identifiant de la PEC dont on affiche l'aperçu. */
  readonly pecId = input.required<string>();
  /** Version de la PEC : un changement (confirmation, accord, réouverture) relit l'aperçu. */
  readonly version = input<number | undefined>(undefined);
  /** Facture CNAM active (ou nulle) de la dernière lecture : la fiche PEC s'en sert pour désactiver « Rouvrir » AVANT le clic (U3a.2, D-C2). */
  readonly factureActive = output<FactureRef | null>();
  /** Accord de la PEC (EN_ATTENTE, REFUSEE...) : précise le message `ACCORD_REQUIS` (le serveur ne renvoie pas la raison dans l'aperçu). */
  readonly accord = input<string | undefined>(undefined);
  /** Première action de déblocage fournie par la fiche PEC : confirmer la PEC (PEC_NON_CONFIRMEE) et saisir ou corriger l'accord (ACCORD_REQUIS). */
  readonly actionConfirmer = input<(() => void) | undefined>(undefined);
  readonly actionAccord = input<(() => void) | undefined>(undefined);

  private readonly service = inject(FacturePecService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  /** Explication (clé i18n) affichée après un refus du serveur qui a rendu l'aperçu périmé (LISTE_SEANCES_CHANGEE, accord, tarif...). */
  protected readonly explication = signal<ErreurMetier | null>(null);
  /** Raison de ACCORD_REQUIS (EN_ATTENTE ou REFUSEE) : clé i18n, nulle sinon. */
  protected readonly raison = signal<string | null>(null);
  protected readonly generationDisponible = GENERATION_FACTURE_PEC_DISPONIBLE;
  protected readonly apercu = signal<FacturationPec | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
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

  /** Relit l'aperçu ; `cible` = data-testid de l'élément à focaliser une fois l'aperçu rendu (annonce pour les lecteurs d'écran). */
  protected charger(cible: string | null = null, explication: ErreurMetier | null = null, raison: string | null = null): void {
    this.raison.set(raison === 'EN_ATTENTE' || raison === 'REFUSEE' ? `facturePec.raisonAccord.${raison}` : null);
    this.chargement.set(true);
    this.erreur.set(null);
    this.explication.set(explication);
    this.service.apercu(this.pecId()).subscribe({
      next: (a) => {
        this.chargement.set(false);
        this.apercu.set(a);
        this.factureActive.emit(a.factureActive ?? null);
        if (cible) afterNextRender(() => this.hote.nativeElement.querySelector<HTMLElement>(`[data-testid="${cible}"]`)?.focus(), { injector: this.injector });
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.apercu.set(null);
        this.factureActive.emit(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }

  /**
   * « Voir l'aperçu et générer la facture » (principal de la fiche PEC, U3b.1) : si le serveur dit `generable`, ouvre la confirmation (qui montre l'aperçu) ;
   * sinon amène le regard sur l'aperçu et sur la raison du blocage (le client ne recalcule jamais `generable`).
   */
  ouvrirGeneration(): void {
    const a = this.apercu();
    if (a && a.generable && this.generationDisponible && !a.factureActive) {
      this.generer(a);
      return;
    }
    const hote = this.hote.nativeElement;
    hote.scrollIntoView?.({ block: 'start' });
    hote.querySelector<HTMLElement>('[data-testid="facturation-resume"]')?.focus();
  }

  protected generer(a: FacturationPec): void {
    this.dialog
      .open<GenererFacturePecDialogComponent, GenererFacturePecDialogData, GenererFacturePecDialogResultat>(GenererFacturePecDialogComponent, {
        width: '36rem', maxWidth: '96vw', data: { pecId: this.pecId(), apercu: a },
      })
      .afterClosed()
      .subscribe((r) => {
        if (!r) return;
        if ('relire' in r) {
          // Refus du serveur (liste de séances changée, accord, tarif...) : rien n'a été écrit ; on relit l'aperçu et on explique.
          // U3a.4 / U3a.9 : le refus devient un message de déblocage ; « Relire l'aperçu » relit CET aperçu sans quitter la page.
          const erreur = erreurMetierDeCode(r.relire, r.raison, { recharger: () => this.charger('facturation-resume') });
          this.charger('facturation-explication', erreur, r.relire === 'ACCORD_REQUIS' ? (r.raison ?? null) : null);
          return;
        }
        void this.router.navigate(['/factures-pec', r.facture.id]); // générée (201) ou déjà existante (200) : la même facture s'ouvre
      });
  }

  protected cleBase(a: FacturationPec): string {
    return `facturePec.base.${a.base === 'TOTAL' ? 'TOTAL' : 'PART_CNAM'}`;
  }

  /**
   * Le serveur décide (`generable`, `refus`) : le client ne recalcule jamais. Le refus devient un message de déblocage (U3b.4) ; un refus inconnu
   * (futur serveur) donne le message générique. La raison d'ACCORD_REQUIS est celle de l'accord de la PEC, connue de la fiche.
   */
  protected erreurRefus(a: FacturationPec): ErreurMetier | null {
    if (a.generable || !a.refus) return null;
    const accord = this.accord();
    const raison = a.refus === 'ACCORD_REQUIS' && (accord === 'EN_ATTENTE' || accord === 'REFUSEE') ? accord : undefined;
    const confirmer = this.actionConfirmer();
    const corriger = this.actionAccord();
    const action = a.refus === 'PEC_NON_CONFIRMEE' ? confirmer : a.refus === 'ACCORD_REQUIS' ? corriger : undefined;
    return erreurMetierDeCode(a.refus, raison, action ? { actionLien: action } : undefined);
  }
}
