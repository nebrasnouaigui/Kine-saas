import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef, MAT_DIALOG_DATA } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { DUREE_MAX, DUREE_MIN, RendezVous } from '../../core/api/agenda.models';
import { problemeDe } from '../../core/api/erreur.util';
import { erreurMetierDe, ErreurMetier } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { AgendaService } from './agenda.service';
import { cleChamp, entier } from './erreurs-agenda';

export interface DureeDialogData {
  rdv: RendezVous;
}

/** Durées rapides proposées (un geste pour les cas courants) ; la saisie libre reste possible (5 à 480 minutes). */
export const DUREES_RAPIDES: readonly number[] = [20, 30, 45, 60];

/**
 * Modifier la durée d'UNE séance (S3-13) : PATCH {dureeMinutes, version} sans `debut`. La série n'est jamais modifiée.
 * Résultat : le rendez-vous mis à jour ; fermeture sans valeur = annulation.
 */
@Component({
  selector: 'app-duree-dialog',
  imports: [ErreurMetierComponent, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="duree-titre">{{ 'duree.titre' | translate }}</h2>
    <mat-dialog-content>
      <p class="aide" data-testid="duree-aide">{{ 'duree.aide' | translate }}</p>
      <div class="rapides" role="group" [attr.aria-label]="'duree.rapides' | translate">
        @for (d of rapides; track d) {
          <button mat-stroked-button type="button" (click)="valeur.setValue(d)" [attr.data-testid]="'duree-rapide-' + d">{{ 'agenda.dureeMin' | translate: { n: d } }}</button>
        }
      </div>
      <mat-form-field appearance="outline">
        <mat-label>{{ 'duree.label' | translate }}</mat-label>
        <input matInput type="number" inputmode="numeric" [formControl]="valeur" [attr.min]="min" [attr.max]="max" data-testid="duree-valeur" />
      </mat-form-field>
      @if (cleChamp(valeur); as cle) {
        @if (valeur.touched) {
          <p class="erreur" role="alert" data-testid="duree-valeur-erreur">{{ cle | translate }}</p>
        }
      }
      @if (erreur(); as e) {
        <app-erreur-metier [erreur]="e" testid="duree-erreur" />
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" mat-dialog-close data-testid="duree-annuler">{{ 'common.annuler' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="enCours()" (click)="valider()" data-testid="duree-valider">{{ 'duree.bouton' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .rapides { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-block-end: 1rem; }
    .rapides button { min-block-size: 2.75rem; }
    .aide { opacity: 0.85; }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class DureeDialogComponent {
  protected readonly data = inject<DureeDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<DureeDialogComponent, RendezVous>>(MatDialogRef);
  private readonly service = inject(AgendaService);
  protected readonly rapides = DUREES_RAPIDES;
  protected readonly min = DUREE_MIN;
  protected readonly max = DUREE_MAX;
  protected readonly cleChamp = cleChamp;
  protected readonly valeur = new FormControl<number | null>(this.data.rdv.dureeMinutes, [Validators.required, Validators.min(DUREE_MIN), Validators.max(DUREE_MAX), entier]);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  protected valider(): void {
    if (this.enCours()) return;
    this.valeur.markAsTouched();
    if (this.valeur.invalid) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.modifier(this.data.rdv.id, { dureeMinutes: this.valeur.value!, version: this.data.rdv.version }).subscribe({
      next: (r) => this.ref.close(r),
      error: (e: unknown) => {
        this.enCours.set(false);
        const champ = problemeDe(e)?.errors?.find((x) => x.field === 'dureeMinutes');
        if (champ) this.valeur.setErrors({ serveur: champ.code });
        else this.erreur.set(erreurMetierDe(e, { raisons: { VERSION_CONFLICT: 'RENDEZ_VOUS' } }));
      },
    });
  }
}
