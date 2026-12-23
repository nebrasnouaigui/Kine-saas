import { DOCUMENT } from '@angular/common';
import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { FacturesImprimablesDeclaration } from '../../core/api/declaration.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { FacturePecDocumentComponent } from '../facture-pec/facture-pec-document.component';
import { DeclarationService } from './declaration.service';

/**
 * Les factures d'une déclaration, à imprimer d'un coup (route /declarations/:id/factures-imprimables, permissions DECLARATION_GERER ET FACTURE_PEC_GERER, vérifiées par le serveur).
 * Une facture par PAGE (saut de page entre deux factures, pas après la dernière), chacune rendue par le MÊME document que la facture seule (`FacturePecDocumentComponent`) : même
 * contenu, même `dir="ltr"` sur numéros et montants. Le total affiché est celui de la déclaration (identique à l'écran). Impression par le navigateur (ADR-023).
 */
@Component({
  selector: 'app-factures-lot-imprimables',
  imports: [ComptagePipe, DtPipe, ErreurMetierComponent, FacturePecDocumentComponent, MatButtonModule, MatProgressBarModule, RouterLink, TranslatePipe],
  template: `
    <div class="actions no-print" data-testid="lot-factures-actions" role="group" [attr.aria-label]="'declaration.doc.actions' | translate">
      <a mat-stroked-button [routerLink]="['/declarations', id()]" data-testid="lot-factures-retour">{{ 'declaration.doc.retour' | translate }}</a>
      @if (lot()?.factures?.length) {
        <button mat-flat-button type="button" (click)="imprimer()" data-testid="lot-factures-imprimer">{{ 'declaration.lot.imprimer' | translate }}</button>
      }
    </div>

    @if (chargement()) {
      <mat-progress-bar class="no-print" mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="lot-factures-chargement" />
    }
    @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="lot-factures-erreur" class="no-print" />
      <button mat-button type="button" class="no-print" (click)="charger()" data-testid="lot-factures-reessayer">{{ 'common.reessayer' | translate }}</button>
    }

    @if (lot(); as l) {
      @if (l.factures.length === 0) {
        <p class="no-print" data-testid="lot-factures-vide">{{ 'declaration.lot.facturesVide' | translate }}</p>
      } @else {
        <div class="resume no-print" aria-live="polite">
          <p data-testid="lot-factures-resume">{{ ('declaration.lot.facturesPretes' | comptage: l.factures.length) | translate: { n: l.factures.length } }}</p>
          <p data-testid="lot-factures-total">{{ 'declaration.lot.totalTtc' | translate }} : <bdi dir="ltr" class="montant">{{ l.declaration.resume.totalTtcMillimes | dt }}</bdi></p>
        </div>
        <div data-testid="lot-factures">
          @for (f of l.factures; track f.id) {
            <div class="page" [attr.data-testid]="'lot-facture-' + f.id">
              <app-facture-pec-document [facture]="f" />
            </div>
          }
        </div>
      }
    }
  `,
  styles: `
    :host { display: block; padding: var(--kine-espace-4); }
    .actions { display: flex; flex-wrap: wrap; gap: var(--kine-espace-2); margin-block-end: var(--kine-espace-3); }
    .actions a, .actions button { min-block-size: var(--kine-cible); }
    .resume p { margin-block: var(--kine-espace-1); }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; direction: ltr; font-weight: 700; }
    .page { margin-block-end: var(--kine-espace-4); }
    @media print {
      :host { padding: 0; }
      .no-print { display: none !important; }
      .page { margin: 0; break-after: page; }
      .page:last-child { break-after: auto; }
    }
  `,
})
export class FacturesLotImprimablesComponent {
  /** Paramètre de route (`/declarations/:id/factures-imprimables`), lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  private readonly service = inject(DeclarationService);
  private readonly document = inject(DOCUMENT);

  protected readonly lot = signal<FacturesImprimablesDeclaration | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
  }

  protected charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.facturesImprimables(this.id()).subscribe({
      next: (l) => {
        this.chargement.set(false);
        this.lot.set(l);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.lot.set(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }

  protected imprimer(): void {
    this.document.defaultView?.print();
  }
}
