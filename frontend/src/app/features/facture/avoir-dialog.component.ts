import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur, cleErreurChamp, problemeDe } from '../../core/api/erreur.util';
import { Facture, MOTIFS_AVOIR, MotifAvoir } from '../../core/api/facture.models';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { CODES_ERREUR_ENCAISSEMENT } from '../encaissement/encaissement.service';
import { FactureService } from './facture.service';

export interface AvoirDialogData {
  facture: Facture;
}

/**
 * Annuler une facture par un avoir (S6b-4, permission ENCAISSEMENT_ANNULER). Le motif se choisit dans une liste FERMÉE (aucun texte libre :
 * aucune donnée personnelle dans le motif). Rien n'est supprimé : le numéro de la facture reste utilisé, un avoir de montants opposés est émis.
 * Résultat : l'avoir créé ; fermeture sans valeur = abandon.
 */
@Component({
  selector: 'app-avoir-dialog',
  imports: [MatButtonModule, MatDialogModule, NumeroDocumentComponent, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="avoir-titre">{{ 'avoir.titre' | translate }}</h2>
    <mat-dialog-content>
      <p>
        {{ 'avoir.facture' | translate }}
        <strong data-testid="avoir-numero"><app-numero-document [numero]="data.facture.numeroAffiche" /></strong>
      </p>
      <p class="aide" data-testid="avoir-aide">{{ 'avoir.aide' | translate }}</p>
      <fieldset class="motifs">
        <legend>{{ 'avoir.motif.label' | translate }}</legend>
        @for (m of motifs; track m) {
          <label class="motif">
            <input type="radio" name="motif" [value]="m" [checked]="motif() === m" (change)="choisir(m)" [attr.data-testid]="'avoir-motif-' + m" />
            <span>{{ 'avoir.motif.' + m | translate }}</span>
          </label>
        }
      </fieldset>
      @if (erreurMotif(); as k) {
        <p class="erreur" role="alert" data-testid="avoir-motif-erreur">{{ k | translate }}</p>
      }
      <div aria-live="polite">
        @if (erreur(); as k) {
          <p class="erreur" role="alert" data-testid="avoir-erreur">{{ k | translate }}</p>
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" (click)="ref.close()" data-testid="avoir-annuler">{{ 'avoir.abandonner' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="enCours()" (click)="confirmer()" data-testid="avoir-confirmer">{{ 'avoir.confirmer' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .aide { opacity: 0.85; }
    .motifs { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 0.5rem 0.75rem; display: grid; gap: 0.25rem; }
    .motif { display: flex; align-items: center; gap: 0.75rem; min-block-size: 2.75rem; cursor: pointer; }
    .motif input { inline-size: 1.4rem; block-size: 1.4rem; }
    .erreur { color: var(--mat-sys-error); }
    mat-dialog-actions button { min-block-size: 2.75rem; }
  `,
})
export class AvoirDialogComponent {
  protected readonly data = inject<AvoirDialogData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<AvoirDialogComponent, Facture>>(MatDialogRef);
  private readonly service = inject(FactureService);
  protected readonly motifs = MOTIFS_AVOIR;
  /** Motif choisi dans la liste fermée. Radios natifs sans ReactiveForms : le module de formulaires n'alourdit pas le bundle initial. */
  protected readonly motif = signal<MotifAvoir | null>(null);
  protected readonly erreurMotif = signal<string | null>(null);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);

  protected choisir(m: MotifAvoir): void {
    this.motif.set(m);
    this.erreurMotif.set(null);
  }

  protected confirmer(): void {
    if (this.enCours()) return;
    const motif = this.motif();
    if (!motif) {
      this.erreurMotif.set('validation.REQUIRED');
      return;
    }
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.annulerParAvoir(this.data.facture.id, motif).subscribe({
      next: (avoir) => this.ref.close(avoir),
      error: (e: unknown) => {
        this.enCours.set(false);
        const surMotif = problemeDe(e)?.errors?.some((x) => x.field === 'motif');
        if (surMotif) this.erreurMotif.set(cleErreurChamp(e) ?? 'validation.INVALID');
        else this.erreur.set(cleErreur(e, CODES_ERREUR_ENCAISSEMENT));
      },
    });
  }
}
