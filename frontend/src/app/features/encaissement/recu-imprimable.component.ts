import { DOCUMENT } from '@angular/common';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Recu } from '../../core/api/encaissement.models';
import { AuthService } from '../../core/auth/auth.service';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { PecService } from '../prise-en-charge/pec.service';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { FormatDatePipe, FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { EncaissementService } from './encaissement.service';

/** Seule mention connue (PROVISOIRE, QO-49) : toute autre clé envoyée par le serveur est ignorée plutôt qu'affichée brute. */
const MENTIONS_RECU: readonly string[] = ['recu.mention'];

/**
 * Reçu d'un paiement d'un patient AVEC PEC (route /recus/:id, permission ENCAISSER). Document NON fiscal : aucune TVA, mention « ne tient pas
 * lieu de facture » (PROVISOIRE). Rendu HTML imprimé par le navigateur (ADR-023). Un reçu ANNULE (paiement annulé) garde son numéro et porte le
 * filigrane « Annulé » à l'écran ET à l'impression.
 */
@Component({
  selector: 'app-recu-imprimable',
  imports: [ErreurMetierComponent, DtPipe, FormatDatePipe, FormatJourPipe, MatButtonModule, MatProgressBarModule, NumeroDocumentComponent, RouterLink, TranslatePipe],
  template: `
    <div class="actions no-print" data-testid="recu-actions" role="group" [attr.aria-label]="'recu.actions' | translate">
      <a mat-stroked-button routerLink="/agenda" data-testid="recu-retour">{{ 'recu.retour' | translate }}</a>
      @if (recu()) {
        <button mat-flat-button type="button" (click)="imprimer()" data-testid="recu-imprimer">{{ 'recu.imprimer' | translate }}</button>
      }
    </div>

    @if (chargement()) {
      <mat-progress-bar class="no-print" mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="recu-chargement" />
    }
    <div aria-live="polite">
      @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="recu-erreur" class="no-print" />
      <button mat-button type="button" (click)="charger()" data-testid="recu-reessayer">{{ 'common.reessayer' | translate }}</button>
    }
    </div>

    @if (recu(); as r) {
      <article class="document-imprimable" [class.annule]="r.statut === 'ANNULE'" data-testid="recu-document">
        @if (r.statut === 'ANNULE') {
          <div class="filigrane" data-testid="recu-filigrane-annule">{{ 'recu.annule' | translate }}</div>
        }
        <p class="cabinet" data-testid="recu-cabinet">{{ cabinetNom() }}</p>
        <h1 data-testid="recu-titre">{{ 'recu.titre' | translate }}</h1>
        <p class="numero" data-testid="recu-numero">{{ 'recu.numero' | translate }} <app-numero-document [numero]="r.numeroAffiche" /></p>
        <dl class="infos">
          <div>
            <dt>{{ 'recu.patient' | translate }}</dt>
            <dd data-testid="recu-patient">{{ r.patient.prenom }} {{ r.patient.nom }}</dd>
          </div>
          @if (pecCode(); as code) {
            <div data-testid="recu-pec">
              <dt>{{ 'recu.pec' | translate }}</dt>
              <dd><bdi dir="ltr">{{ code }}</bdi></dd>
            </div>
          }
          <div>
            <dt>{{ 'recu.seance' | translate }}</dt>
            <dd data-testid="recu-seance">{{ r.debutSeance | formatDate }}</dd>
          </div>
          <div>
            <dt>{{ 'recu.datePaiement' | translate }}</dt>
            <dd data-testid="recu-date-paiement">{{ r.datePaiement | formatJour }}</dd>
          </div>
          <div>
            <dt>{{ 'recu.mode' | translate }}</dt>
            <dd data-testid="recu-mode">{{ 'mode.' + r.mode | translate }}</dd>
          </div>
          <div class="total">
            <dt>{{ 'recu.montant' | translate }}</dt>
            <dd class="montant" data-testid="recu-montant">{{ r.montantMillimes | dt }}</dd>
          </div>
        </dl>
        <p class="mention" data-testid="recu-mention">{{ mentionCle() | translate }}</p>
      </article>
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-block-end: 1rem; }
    .actions a, .actions button { min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); }
    .document-imprimable { position: relative; overflow: hidden; max-inline-size: 36rem; margin-inline: auto; padding: 1.5rem; border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; background: var(--kine-imprime-fond); color: var(--kine-imprime-texte); }
    h1 { margin-block: 0 0.25rem; font-size: 1.6rem; }
    .infos { display: grid; gap: 0.4rem; margin-block: 1rem; }
    .infos div { display: flex; justify-content: space-between; gap: 1rem; }
    .infos dt, .infos dd { margin: 0; }
    .total { font-weight: 700; font-size: 1.2rem; border-block-start: 2px solid var(--kine-imprime-texte); padding-block-start: 0.4rem; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; }
    .mention { font-style: italic; font-size: 0.9rem; }
    /* U3b.8 (D-C5) : filigrane en bas, derrière le contenu, très pâle ; les dates restent au-dessus. */
    .filigrane { position: absolute; inset-inline: 0; inset-block-end: 3rem; z-index: 0; text-align: center; font-size: 3rem; font-weight: 800; text-transform: uppercase; color: var(--kine-erreur-texte); opacity: 0.12; transform: rotate(-8deg); pointer-events: none; user-select: none; }
    .document-imprimable > :not(.filigrane) { position: relative; z-index: 1; }
    .document-imprimable.annule { padding-block-end: 6rem; }
    .cabinet { margin: 0 0 var(--kine-espace-1); font-weight: 700; }
    @media print {
      :host { padding: 0; }
      .no-print { display: none !important; }
      .document-imprimable { border: 0; max-inline-size: none; padding: 0; }
      .filigrane { opacity: 0.15; }
      * { print-color-adjust: exact; -webkit-print-color-adjust: exact; }
    }
  `,
})
export class RecuImprimableComponent {
  /** Paramètre de route (`/recus/:id`), lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  private readonly service = inject(EncaissementService);
  private readonly document = inject(DOCUMENT);
  private readonly pecs = inject(PecService);
  private readonly auth = inject(AuthService);

  protected readonly recu = signal<Recu | null>(null);
  protected readonly chargement = signal(false);
  /** Nom du cabinet : celui de la session (D-C9). */
  protected readonly cabinetNom = computed(() => this.auth.moi()?.cabinetNom ?? '');
  /** Code de la PEC de la séance (D-C9) : lu APRÈS le reçu (encaissement, puis PEC) ; une lecture en échec laisse le document intact. */
  protected readonly pecCode = signal<string | null>(null);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly mentionCle = computed(() => {
    const k = this.recu()?.mentionCle ?? '';
    return MENTIONS_RECU.includes(k) ? k : 'recu.mention';
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
  }

  protected charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.lireRecu(this.id()).subscribe({
      next: (r) => {
        this.chargement.set(false);
        this.recu.set(r);
        this.lirePec(r);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.recu.set(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }

  private lirePec(r: Recu): void {
    this.pecCode.set(null);
    if (!r.encaissementId) return;
    this.service.lire(r.encaissementId).subscribe({
      next: (e) => {
        if (!e.pecId) return;
        this.pecs.lire(e.pecId).subscribe({ next: (p) => this.pecCode.set(p.code), error: () => undefined });
      },
      error: () => undefined,
    });
  }

  protected imprimer(): void {
    this.document.defaultView?.print();
  }
}
