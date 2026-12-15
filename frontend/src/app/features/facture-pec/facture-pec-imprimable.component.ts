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
import { FacturePec } from '../../core/api/facture-pec.models';
import { AuthService } from '../../core/auth/auth.service';
import { AvoirDialogComponent, AvoirDialogData, AvoirDialogResultat } from '../facture/avoir-dialog.component';
import { FacturePecDocumentComponent } from './facture-pec-document.component';
import { FacturePecService } from './facture-pec.service';

/**
 * Facture CNAM ou avoir à imprimer (route /factures-pec/:id, permission FACTURE_PEC_GERER). HTML imprimé par le navigateur (ADR-023 : aucun PDF serveur) ;
 * les données sont l'instantané figé à l'émission (patient, praticien, PEC, période, nombre de séances, base, taux, émetteur) : la réimpression est
 * identique. MODE ESSAI : filigrane « Facture d'essai, sans valeur fiscale » à l'écran ET à l'impression, numéro E-0001/2026 tel quel. Une facture
 * ANNULEE porte le filigrane « Annulée » et propose d'en générer une nouvelle depuis la PEC (nouveau numéro). L'avoir exige ENCAISSEMENT_ANNULER ET
 * FACTURE_PEC_GERER et n'est proposé que sur une facture EMISE ; le serveur reste l'autorité. Mentions PROVISOIRES (facture-mentions.ts, QO-42a).
 * Les séances non facturables ne figurent pas ici : elles sont listées à part dans l'aperçu de la PEC.
 */
@Component({
  selector: 'app-facture-pec-imprimable',
  imports: [AideContextuelleComponent, ErreurMetierComponent, FacturePecDocumentComponent, MatButtonModule, MatProgressBarModule, RouterLink, TranslatePipe],
  template: `
    <div class="actions no-print" data-testid="facture-pec-actions" role="group" [attr.aria-label]="'facturePec.facture.actions' | translate">
      <a mat-stroked-button [routerLink]="retour()" data-testid="facture-pec-retour">{{ 'facturePec.facture.retour' | translate }}</a>
      @if (facture(); as f) {
        <button mat-flat-button type="button" (click)="imprimer()" data-testid="facture-pec-imprimer">{{ 'facturePec.facture.imprimer' | translate }}</button>
        @if (peutAnnuler()) {
          <button mat-stroked-button type="button" (click)="annuler(f)" data-testid="facture-pec-avoir">{{ 'facturePec.facture.annulerParAvoir' | translate }}</button>
          <app-aide-contextuelle terme="avoir" />
        }
        @if (f.type === 'FACTURE' && f.statut === 'ANNULEE') {
          <a mat-stroked-button [routerLink]="['/pec', f.pecId]" data-testid="facture-pec-nouvelle">{{ 'facturePec.facture.nouvelle' | translate }}</a>
        }
      }
    </div>

    @if (chargement()) {
      <mat-progress-bar class="no-print" mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="facture-pec-chargement" />
    }
    @if (erreur(); as e) {
      <app-erreur-metier [erreur]="e" testid="facture-pec-erreur" class="no-print" />
      <button mat-button type="button" (click)="charger()" data-testid="facture-pec-reessayer">{{ 'common.reessayer' | translate }}</button>
    }

    @if (facture(); as f) {
      <app-facture-pec-document [facture]="f" />
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-block-end: 1rem; }
    .actions a, .actions button { min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); }
    @media print {
      :host { padding: 0; }
      .no-print { display: none !important; }
    }
  `,
})
export class FacturePecImprimableComponent {
  /** Paramètre de route (`/factures-pec/:id`), lié par withComponentInputBinding. */
  readonly id = input.required<string>();

  protected readonly auth = inject(AuthService);
  private readonly service = inject(FacturePecService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly document = inject(DOCUMENT);

  protected readonly facture = signal<FacturePec | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  protected readonly retour = computed(() => (this.facture() ? ['/pec', this.facture()!.pecId] : ['/agenda']));
  /** Avoir réservé au KINE : ENCAISSEMENT_ANNULER ET FACTURE_PEC_GERER, sur une facture EMISE (jamais sur un avoir ni sur une facture déjà annulée). */
  protected readonly peutAnnuler = computed(() => {
    const f = this.facture();
    return !!f && f.type === 'FACTURE' && f.statut === 'EMISE' && this.auth.a('ENCAISSEMENT_ANNULER') && this.auth.a('FACTURE_PEC_GERER');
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

  protected annuler(f: FacturePec): void {
    this.dialog
      .open<AvoirDialogComponent, AvoirDialogData, AvoirDialogResultat>(AvoirDialogComponent, {
        width: '36rem', maxWidth: '96vw', data: { facture: { id: f.id, numeroAffiche: f.numeroAffiche }, nature: 'PEC' },
      })
      .afterClosed()
      .subscribe((avoir) => {
        if (avoir) void this.router.navigate(['/factures-pec', avoir.id]);
      });
  }
}
