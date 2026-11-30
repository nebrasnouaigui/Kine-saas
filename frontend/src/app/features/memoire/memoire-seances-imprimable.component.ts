import { DOCUMENT } from '@angular/common';
import { Component, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { MemoireSeances } from '../../core/api/memoire.models';
import { MemoireSeancesDocumentComponent } from './memoire-seances-document.component';
import { MemoireSeancesService } from './memoire-seances.service';

/**
 * Mémoire de séances d'une PEC (route /pec/:id/memoire, permission MEMOIRE_SEANCES_LIRE, S6b-6 et S6b-7) : liste datée des séances EFFECTUE rattachées
 * dans l'accord, nombre, première et dernière séance, fréquence prescrite, patient. Document d'accompagnement d'un dépôt : recalculé à chaque
 * ouverture, SANS numéro ni valeur de facture. Rendu HTML imprimé par le navigateur (ADR-023 : aucun PDF serveur), `dir` hérité de la langue.
 * Le serveur reste l'autorité (403 si la permission manque, 404 uniforme).
 */
@Component({
  selector: 'app-memoire-seances-imprimable',
  imports: [ComptagePipe, ErreurMetierComponent, MatButtonModule, MatProgressBarModule, MemoireSeancesDocumentComponent, RouterLink, TranslatePipe],
  template: `
    <div class="actions no-print" data-testid="memoire-actions" role="group" [attr.aria-label]="'memoire.actions' | translate">
      <a mat-stroked-button [routerLink]="['/pec', id()]" data-testid="memoire-retour">{{ 'memoire.retour' | translate }}</a>
      @if (memoire()) {
        <button mat-flat-button type="button" (click)="imprimer()" data-testid="memoire-imprimer">{{ 'memoire.imprimer' | translate }}</button>
      }
    </div>

    @if (chargement()) {
      <mat-progress-bar class="no-print" mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="memoire-chargement" />
    }
    <div class="no-print" aria-live="polite" data-testid="memoire-annonce">
      @if (memoire(); as m) {
        <p class="resume">{{ ('memoire.pret' | comptage: m.nbSeances) | translate: { n: m.nbSeances } }}</p>
        @if (m.nbHorsAccordNonInclues > 0) {
          <p class="bandeau no-print" data-testid="memoire-hors-accord">{{ ('memoire.horsAccordNonIncluses' | comptage: m.nbHorsAccordNonInclues) | translate: { n: m.nbHorsAccordNonInclues } }}</p>
        }
      }
    </div>
    @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="memoire-erreur" class="no-print" />
      <button mat-button type="button" (click)="charger()" data-testid="memoire-reessayer">{{ 'common.reessayer' | translate }}</button>
    }

    @if (memoire(); as m) {
      <app-memoire-seances-document [memoire]="m" />
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-block-end: 1rem; }
    .actions a, .actions button { min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); }
    .resume { margin-block: 0.25rem; }
    .bandeau { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
    @media print {
      :host { padding: 0; }
      .no-print { display: none !important; }
    }
  `,
})
export class MemoireSeancesImprimableComponent {
  /** Paramètre de route (`/pec/:id/memoire`) : identifiant de la PEC, lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  private readonly service = inject(MemoireSeancesService);
  private readonly document = inject(DOCUMENT);
  private readonly document_ = viewChild(MemoireSeancesDocumentComponent);

  protected readonly memoire = signal<MemoireSeances | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
    // Le titre prend le focus quand le document apparaît (lecteur d'écran, tablette : on sait que c'est prêt).
    effect(() => this.document_()?.focaliser());
  }

  protected charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.service.lire(this.id()).subscribe({
      next: (m) => {
        this.chargement.set(false);
        this.memoire.set(m);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        this.memoire.set(null);
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }

  protected imprimer(): void {
    this.document.defaultView?.print();
  }
}
