import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { Encaissement } from '../../core/api/encaissement.models';
import { problemeDe } from '../../core/api/erreur.util';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { TARIF_MAX_MILLIMES, parserDt } from '../../shared/montant/montant';
import { tarifSaisi } from '../../shared/montant/nombre-saisi';
import { appliquerErreursServeur, cleChamp } from '../agenda/erreurs-agenda';
import { CODES_ECRAN_PERIME, EncaissementService, RechargementDemande } from './encaissement.service';

export interface CorrigerDialogData {
  encaissement: Encaissement;
}

/**
 * Corriger un encaissement (S6a-12, D-36, permission ENCAISSEMENT_ANNULER) : re-fige la part CNAM d'après l'état courant de la séance et,
 * au choix, change le tarif total (faute de frappe). Le serveur refuse tant qu'un paiement non annulé ou une facture active existe
 * (ENCAISSEMENT_NON_CORRIGEABLE). Tarif vide = inchangé. Résultat : l'encaissement à jour ; fermeture sans valeur = abandon.
 */
@Component({
  selector: 'app-corriger-dialog',
  imports: [ErreurMetierComponent, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="correction-titre">{{ 'correction.titre' | translate }}</h2>
    <mat-dialog-content>
      <p class="aide" data-testid="correction-aide">{{ 'correction.aide' | translate }}</p>
      <mat-form-field appearance="outline" class="champ">
        <mat-label>{{ 'correction.tarif.label' | translate }}</mat-label>
        <input matInput type="text" inputmode="decimal" autocomplete="off" dir="ltr" [formControl]="tarif" data-testid="correction-tarif" />
      </mat-form-field>
      @if (tarif.touched && cle(tarif); as k) {
        <p class="erreur" role="alert" data-testid="correction-tarif-erreur">{{ k | translate }}</p>
      }
      <div aria-live="polite" data-testid="correction-erreur-region">
        @if (erreur(); as e) {
          <app-erreur-metier [erreur]="e" testid="correction-erreur" />
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" (click)="ref.close()" data-testid="correction-abandonner">{{ 'correction.abandonner' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="enCours()" (click)="confirmer()" data-testid="correction-confirmer">{{ 'correction.confirmer' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .aide { opacity: 0.85; }
    .champ { inline-size: 100%; }
    .erreur { color: var(--mat-sys-error); }
    mat-dialog-actions button { min-block-size: 2.75rem; }
  `,
})
export class CorrigerDialogComponent {
  protected readonly data = inject<CorrigerDialogData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<CorrigerDialogComponent, Encaissement | RechargementDemande>>(MatDialogRef);
  private readonly service = inject(EncaissementService);
  protected readonly cle = cleChamp;
  /** Facultatif : vide = tarif inchangé ; saisi en DT, converti en millimes entiers (jamais de flottant). */
  protected readonly tarif = new FormControl('', { nonNullable: true, validators: [tarifSaisi(parserDt, TARIF_MAX_MILLIMES, false)] });
  private readonly form = new FormGroup({ tarif: this.tarif });
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  protected confirmer(): void {
    if (this.enCours()) return;
    this.tarif.markAsTouched();
    if (this.tarif.invalid) return;
    const texte = this.tarif.value.trim();
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.corriger(this.data.encaissement.id, this.data.encaissement.version, texte ? parserDt(texte) : null).subscribe({
      next: (e) => this.ref.close(e),
      error: (err: unknown) => {
        if (CODES_ECRAN_PERIME.includes(problemeDe(err)?.code ?? '')) {
          this.ref.close({ recharger: true, erreur: erreurMetierDe(err, { raisons: { VERSION_CONFLICT: 'ENCAISSEMENT' } }) });
          return;
        }
        this.enCours.set(false);
        if (appliquerErreursServeur(err, this.form, { tarifTotalMillimes: 'tarif' })) return;
        this.erreur.set(erreurMetierDe(err, { raisons: { VERSION_CONFLICT: 'ENCAISSEMENT' } }));
      },
    });
  }
}
