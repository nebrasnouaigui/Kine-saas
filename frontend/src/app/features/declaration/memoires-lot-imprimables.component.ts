import { DOCUMENT } from '@angular/common';
import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { MemoiresImprimablesDeclaration } from '../../core/api/declaration.models';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { MemoireSeancesDocumentComponent } from '../memoire/memoire-seances-document.component';
import { DeclarationService } from './declaration.service';

/**
 * Les mémoires de séances d'une déclaration, à imprimer d'un coup (route /declarations/:id/memoires-imprimables, permissions DECLARATION_GERER ET MEMOIRE_SEANCES_LIRE, vérifiées par
 * le serveur) : UNE mémoire par PEC, une par PAGE (saut de page entre deux mémoires, pas après la dernière), chacune rendue par le MÊME document que la mémoire seule
 * (`MemoireSeancesDocumentComponent`). Les mémoires sont recalculées par le serveur à chaque ouverture ; aucune valeur de facture. Impression par le navigateur (ADR-023).
 */
@Component({
  selector: 'app-memoires-lot-imprimables',
  imports: [ComptagePipe, ErreurMetierComponent, MatButtonModule, MatProgressBarModule, MemoireSeancesDocumentComponent, RouterLink, TranslatePipe],
  template: `
    <div class="actions no-print" data-testid="lot-memoires-actions" role="group" [attr.aria-label]="'declaration.doc.actions' | translate">
      <a mat-stroked-button [routerLink]="['/declarations', id()]" data-testid="lot-memoires-retour">{{ 'declaration.doc.retour' | translate }}</a>
      @if (lot()?.memoires?.length) {
        <button mat-flat-button type="button" (click)="imprimer()" data-testid="lot-memoires-imprimer">{{ 'declaration.lot.imprimer' | translate }}</button>
      }
    </div>

    @if (chargement()) {
      <mat-progress-bar class="no-print" mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="lot-memoires-chargement" />
    }
    @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="lot-memoires-erreur" class="no-print" />
      <button mat-button type="button" class="no-print" (click)="charger()" data-testid="lot-memoires-reessayer">{{ 'common.reessayer' | translate }}</button>
    }

    @if (lot(); as l) {
      @if (l.memoires.length === 0) {
        <p class="no-print" data-testid="lot-memoires-vide">{{ 'declaration.lot.memoiresVide' | translate }}</p>
      } @else {
        <div class="resume no-print" aria-live="polite">
          <p data-testid="lot-memoires-resume">{{ ('declaration.lot.memoiresPretes' | comptage: l.memoires.length) | translate: { n: l.memoires.length } }}</p>
        </div>
        <div data-testid="lot-memoires">
          @for (m of l.memoires; track $index) {
            <div class="page" [attr.data-testid]="'lot-memoire-' + $index">
              <app-memoire-seances-document [memoire]="m" />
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
    .page { margin-block-end: var(--kine-espace-4); }
    @media print {
      :host { padding: 0; }
      .no-print { display: none !important; }
      .page { margin: 0; break-after: page; }
      .page:last-child { break-after: auto; }
    }
  `,
})
export class MemoiresLotImprimablesComponent {
  /** Paramètre de route (`/declarations/:id/memoires-imprimables`), lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  private readonly service = inject(DeclarationService);
  private readonly document = inject(DOCUMENT);

  protected readonly lot = signal<MemoiresImprimablesDeclaration | null>(null);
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
    this.service.memoires(this.id()).subscribe({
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
