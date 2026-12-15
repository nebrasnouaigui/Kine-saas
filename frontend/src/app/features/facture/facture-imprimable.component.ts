import { Component, DestroyRef, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { DOCUMENT } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { AideContextuelleComponent } from '../../shared/ui/aide-contextuelle.component';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { Facture, MOTIFS_AVOIR } from '../../core/api/facture.models';
import { AuthService } from '../../core/auth/auth.service';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { formaterBp } from '../../shared/montant/montant';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { AvoirDialogComponent, AvoirDialogData } from './avoir-dialog.component';
import { CLE_MENTIONS_PROVISOIRES, MENTIONS_FACTURE_PROVISOIRES } from './facture-mentions';
import { FactureService } from './facture.service';

/**
 * Facture ou avoir à imprimer (route /factures/:id, permission ENCAISSER). Rendu HTML imprimé par le navigateur (ADR-023 : aucun PDF serveur) ;
 * les données sont l'instantané figé à l'émission. MODE ESSAI : tant que le serveur marque le document `essai`, le filigrane « Facture d'essai,
 * sans valeur fiscale » est visible à l'écran ET à l'impression et le numéro (E-0001/2026) est affiché tel quel. Une facture ANNULEE porte le
 * filigrane « Annulée ». L'avoir (KINE seulement, ENCAISSEMENT_ANNULER) n'est proposé que sur une facture EMISE ; le serveur reste l'autorité.
 */
@Component({
  selector: 'app-facture-imprimable',
  imports: [AideContextuelleComponent, ErreurMetierComponent, DtPipe, FormatJourPipe, MatButtonModule, MatProgressBarModule, NumeroDocumentComponent, RouterLink, TranslatePipe],
  template: `
    <div class="actions no-print" data-testid="facture-actions" role="group" [attr.aria-label]="'facture.actions' | translate">
      <a mat-stroked-button routerLink="/agenda" data-testid="facture-retour">{{ 'facture.retour' | translate }}</a>
      @if (facture(); as f) {
        <button mat-flat-button type="button" (click)="imprimer()" data-testid="facture-imprimer">{{ 'facture.imprimer' | translate }}</button>
        @if (peutAnnuler()) {
          <button mat-stroked-button type="button" (click)="annuler(f)" data-testid="facture-avoir">{{ 'facture.annulerParAvoir' | translate }}</button>
          <app-aide-contextuelle terme="avoir" />
        }
      }
    </div>

    @if (chargement()) {
      <mat-progress-bar class="no-print" mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="facture-chargement" />
    }
    @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="facture-erreur" class="no-print" />
      <button mat-button type="button" (click)="charger()" data-testid="facture-reessayer">{{ 'common.reessayer' | translate }}</button>
    }

    @if (facture(); as f) {
      <article class="document-imprimable" [class.essai]="f.essai" [class.annulee]="f.statut === 'ANNULEE'" [class.avoir]="f.type === 'AVOIR'" data-testid="facture-document">
        @if (f.essai) {
          <div class="filigrane essai" data-testid="facture-filigrane-essai">{{ 'facture.essai' | translate }}</div>
        }
        @if (f.statut === 'ANNULEE') {
          <div class="filigrane annulee" data-testid="facture-filigrane-annulee">{{ 'facture.annulee' | translate }}</div>
        }

        <header class="entete">
          <section class="emetteur">
            <p class="nom" data-testid="facture-emetteur-nom">{{ f.emetteurNom }}</p>
            @if (f.emetteurAdresse) {
              <p data-testid="facture-emetteur-adresse">{{ f.emetteurAdresse }}</p>
            }
            @if (f.emetteurIdentifiantFiscal) {
              <p data-testid="facture-emetteur-if">{{ 'facture.identifiantFiscal' | translate }} : <bdi dir="ltr">{{ f.emetteurIdentifiantFiscal }}</bdi></p>
            }
          </section>
          <section class="titre">
            <h1>
              <span data-testid="facture-type">{{ 'facture.type.' + f.type | translate }}</span>
              @if (f.essai) {
                {{ ' ' }}<span data-testid="facture-titre-essai">{{ 'facture.suffixeEssai' | translate }}</span>
              }
            </h1>
            <p class="numero" data-testid="facture-numero">
              {{ 'facture.numero' | translate }} <app-numero-document [numero]="f.numeroAffiche" />
            </p>
            <p data-testid="facture-date-emission">{{ 'facture.dateEmission' | translate }} : {{ f.dateEmission | formatJour }}</p>
          </section>
        </header>

        <section class="client">
          <p>{{ 'facture.client' | translate }} : <strong data-testid="facture-client">{{ f.clientNom }}</strong></p>
          <p data-testid="facture-date-prestation">{{ 'facture.datePrestation' | translate }} : {{ f.datePrestation | formatJour }}</p>
        </section>

        @if (f.type === 'AVOIR') {
          <section class="avoir-infos">
            <p data-testid="facture-motif-avoir">{{ 'facture.motifAvoir' | translate }} : {{ motifCle() | translate }}</p>
            @if (f.factureOrigineId) {
              <p><a [routerLink]="['/factures', f.factureOrigineId]" data-testid="facture-origine">{{ 'facture.origine' | translate }}</a></p>
            }
          </section>
        }

        <table class="lignes">
          <thead>
            <tr>
              <th scope="col">{{ 'facture.designation' | translate }}</th>
              <th scope="col" class="montant">{{ 'facture.ht' | translate }}</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>{{ 'facture.ligne' | translate: { date: (f.datePrestation | formatJour) } }}</td>
              <td class="montant">{{ f.totalHtMillimes | dt }}</td>
            </tr>
          </tbody>
        </table>

        <dl class="totaux">
          <div>
            <dt>{{ 'facture.totalHt' | translate }}</dt>
            <dd class="montant" data-testid="facture-ht">{{ f.totalHtMillimes | dt }}</dd>
          </div>
          <div>
            <dt>{{ 'facture.tva' | translate }} (<span data-testid="facture-taux">{{ taux() }} %</span>)</dt>
            <dd class="montant" data-testid="facture-tva">{{ f.totalTvaMillimes | dt }}</dd>
          </div>
          <div class="ttc">
            <dt>{{ 'facture.totalTtc' | translate }}</dt>
            <dd class="montant" data-testid="facture-ttc">{{ f.totalTtcMillimes | dt }}</dd>
          </div>
        </dl>

        <footer class="mentions">
          <ul data-testid="facture-mentions">
            @for (cle of mentions(); track cle) {
              <li>{{ cle | translate }}</li>
            }
          </ul>
          <p class="provisoires" data-testid="facture-mentions-provisoires">{{ cleProvisoires | translate }}</p>
        </footer>
      </article>
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-block-end: 1rem; }
    .actions a, .actions button { min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); }
    .document-imprimable { position: relative; overflow: hidden; max-inline-size: 48rem; margin-inline: auto; padding: 1.5rem; border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; background: var(--kine-imprime-fond); color: var(--kine-imprime-texte); }
    .entete { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 1rem; margin-block-end: 1rem; }
    .emetteur .nom { font-weight: 700; }
    .titre h1 { margin: 0; font-size: 1.6rem; }
    .entete p, .client p, .avoir-infos p { margin-block: 0.15rem; }
    .lignes { inline-size: 100%; border-collapse: collapse; margin-block: 1rem; }
    .lignes th, .lignes td { padding: 0.4rem 0.5rem; border-block-end: 1px solid var(--kine-neutre-bord); text-align: start; }
    .lignes .montant, .totaux .montant { text-align: end; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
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
      :host { padding: 0; }
      .no-print { display: none !important; }
      .document-imprimable { border: 0; max-inline-size: none; padding: 0; }
      .filigrane { opacity: 0.15; }
      * { print-color-adjust: exact; -webkit-print-color-adjust: exact; }
    }
  `,
})
export class FactureImprimableComponent {
  /** Paramètre de route (`/factures/:id`), lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  protected readonly auth = inject(AuthService);
  private readonly service = inject(FactureService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly document = inject(DOCUMENT);

  protected readonly facture = signal<Facture | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly cleProvisoires = CLE_MENTIONS_PROVISOIRES;

  protected readonly taux = computed(() => formaterBp(this.facture()?.tauxTvaBp ?? 0));
  protected readonly mentions = computed(() => (this.facture() ? MENTIONS_FACTURE_PROVISOIRES(this.facture()!) : []));
  protected readonly motifCle = computed(() => {
    const m = this.facture()?.motifAvoir;
    return `avoir.motif.${(MOTIFS_AVOIR as readonly string[]).includes(m ?? '') ? m : 'AUTRE'}`;
  });
  /** Avoir réservé au KINE (ENCAISSEMENT_ANNULER) et à une facture EMISE (jamais sur un avoir ni sur une facture déjà annulée). */
  protected readonly peutAnnuler = computed(() => {
    const f = this.facture();
    return !!f && f.type === 'FACTURE' && f.statut === 'EMISE' && this.auth.a('ENCAISSEMENT_ANNULER');
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
    inject(DestroyRef).onDestroy(() => this.dialog.closeAll());
  }

  protected charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.lire(this.id()).subscribe({
      next: (f) => {
        this.chargement.set(false);
        this.facture.set(f);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.facture.set(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }

  protected imprimer(): void {
    this.document.defaultView?.print();
  }

  protected annuler(f: Facture): void {
    this.dialog
      .open<AvoirDialogComponent, AvoirDialogData, Facture>(AvoirDialogComponent, { width: '36rem', maxWidth: '96vw', data: { facture: f } })
      .afterClosed()
      .subscribe((avoir) => {
        if (avoir) void this.router.navigate(['/factures', avoir.id]);
      });
  }
}
