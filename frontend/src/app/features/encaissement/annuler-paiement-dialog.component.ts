import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { TranslatePipe } from '@ngx-translate/core';
import { Paiement, PaiementEmis } from '../../core/api/encaissement.models';
import { cleErreur, problemeDe } from '../../core/api/erreur.util';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { CODES_ECRAN_PERIME, CODES_ERREUR_ENCAISSEMENT, EncaissementService, RechargementDemande } from './encaissement.service';

export interface AnnulerPaiementDialogData {
  paiement: Paiement;
}

/**
 * Annuler un paiement (S6a-5, permission ENCAISSEMENT_ANNULER, KINE seulement). Confirmation obligatoire : rien n'est supprimé, une écriture
 * inverse est ajoutée et le reçu associé passe ANNULE (numéro conservé). Une facture n'est pas touchée. Résultat : la réponse du serveur
 * (écriture, reçu annulé, encaissement à jour) ; fermeture sans valeur = abandon.
 */
@Component({
  selector: 'app-annuler-paiement-dialog',
  imports: [DtPipe, MatButtonModule, MatDialogModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="annulation-titre">{{ 'annulation.titre' | translate }}</h2>
    <mat-dialog-content>
      <p>
        {{ 'annulation.paiement' | translate }}
        <strong class="montant" data-testid="annulation-montant">{{ data.paiement.montantMillimes | dt }}</strong>
        (<span data-testid="annulation-mode">{{ 'mode.' + data.paiement.mode | translate }}</span>)
      </p>
      <p class="aide" data-testid="annulation-aide">{{ 'annulation.aide' | translate }}</p>
      <div aria-live="polite" data-testid="annulation-erreur-region">
        @if (erreur(); as k) {
          <p class="erreur" role="alert" data-testid="annulation-erreur">{{ k | translate }}</p>
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" (click)="ref.close()" data-testid="annulation-abandonner">{{ 'annulation.abandonner' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="enCours()" (click)="confirmer()" data-testid="annulation-confirmer">{{ 'annulation.confirmer' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .aide { opacity: 0.85; }
    .montant { unicode-bidi: isolate; direction: ltr; font-variant-numeric: tabular-nums; }
    .erreur { color: var(--mat-sys-error); }
    mat-dialog-actions button { min-block-size: 2.75rem; }
  `,
})
export class AnnulerPaiementDialogComponent {
  protected readonly data = inject<AnnulerPaiementDialogData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<AnnulerPaiementDialogComponent, PaiementEmis | RechargementDemande>>(MatDialogRef);
  private readonly service = inject(EncaissementService);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);

  protected confirmer(): void {
    if (this.enCours()) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.annulerPaiement(this.data.paiement.id).subscribe({
      next: (r) => this.ref.close(r),
      error: (e: unknown) => {
        const cle = cleErreur(e, CODES_ERREUR_ENCAISSEMENT);
        // Écran périmé (déjà annulé, version, introuvable) : on ferme et le parent relit le détail puis affiche l'erreur.
        if (CODES_ECRAN_PERIME.includes(problemeDe(e)?.code ?? '')) {
          this.ref.close({ recharger: true, erreurCle: cle });
          return;
        }
        this.enCours.set(false);
        this.erreur.set(cle);
      },
    });
  }
}
