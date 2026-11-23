import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur, problemeDe } from '../../core/api/erreur.util';
import { Utilisateur } from '../../core/api/models';
import { MDP_MIN, motDePasseDifferentDeEmail } from '../auth/changer-mot-de-passe.component';
import { UtilisateursService } from './utilisateurs.service';

@Component({
  selector: 'app-utilisateur-creation-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title>{{ 'utilisateurs.creation.titre' | translate }}</h2>
    <form [formGroup]="form" (ngSubmit)="valider()" data-testid="creation-form" novalidate>
      <mat-dialog-content class="contenu">
        <p>{{ 'utilisateurs.creation.roleInfo' | translate }}</p>
        <mat-form-field appearance="outline">
          <mat-label>{{ 'utilisateurs.nom' | translate }}</mat-label>
          <input matInput formControlName="nom" maxlength="100" data-testid="creation-nom" />
          @if (form.controls.nom.touched && form.controls.nom.invalid) {
            <mat-error>{{ 'validation.REQUIRED' | translate }}</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>{{ 'utilisateurs.prenom' | translate }}</mat-label>
          <input matInput formControlName="prenom" maxlength="100" data-testid="creation-prenom" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>{{ 'auth.email.label' | translate }}</mat-label>
          <input matInput type="email" formControlName="email" data-testid="creation-email" />
          @if (form.controls.email.touched && form.controls.email.errors; as e) {
            @if (e['emailPris']) {
              <mat-error data-testid="creation-email-pris">{{ 'error.EMAIL_DEJA_UTILISE' | translate }}</mat-error>
            } @else {
              <mat-error>{{ (e['required'] ? 'validation.REQUIRED' : 'validation.EMAIL') | translate }}</mat-error>
            }
          }
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic" appearance="outline">
          <mat-label>{{ 'utilisateurs.mdpTemporaire' | translate }}</mat-label>
          <input matInput type="password" formControlName="motDePasseTemporaire" autocomplete="new-password" data-testid="creation-mdp" />
          <mat-hint>{{ 'utilisateurs.mdpTemporaireAide' | translate: { min: min } }}</mat-hint>
          @if (form.controls.motDePasseTemporaire.touched && form.controls.motDePasseTemporaire.errors; as e) {
            <mat-error>
              @if (e['required']) {
                {{ 'validation.REQUIRED' | translate }}
              } @else if (e['minlength']) {
                {{ 'validation.MIN_LENGTH' | translate: { min: min } }}
              } @else if (e['memeQueEmail']) {
                {{ 'validation.MDP_EGAL_EMAIL' | translate }}
              }
            </mat-error>
          }
        </mat-form-field>
        @if (erreur(); as cle) {
          <p class="erreur" role="alert" data-testid="creation-erreur">{{ cle | translate }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions>
        <button mat-button type="button" mat-dialog-close data-testid="creation-annuler">{{ 'common.annuler' | translate }}</button>
        <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="creation-submit">{{ 'common.creer' | translate }}</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .contenu { display: flex; flex-direction: column; gap: 0.5rem; padding-block-start: 0.5rem; }
    .erreur { color: var(--mat-sys-error); margin: 0; }
  `,
})
export class UtilisateurCreationDialogComponent {
  private readonly ref = inject<MatDialogRef<UtilisateurCreationDialogComponent, Utilisateur>>(MatDialogRef);
  private readonly service = inject(UtilisateursService);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly min = MDP_MIN;
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly form = this.fb.group({
    nom: ['', [Validators.required, Validators.maxLength(100)]],
    prenom: ['', Validators.maxLength(100)],
    email: ['', [Validators.required, Validators.email]],
    motDePasseTemporaire: [
      '',
      [Validators.required, Validators.minLength(MDP_MIN), motDePasseDifferentDeEmail((c) => c.parent?.get('email')?.value as string | undefined)],
    ],
  });

  protected valider(): void {
    if (this.enCours()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enCours.set(true);
    this.erreur.set(null);
    const v = this.form.getRawValue();
    this.service
      .creer({ email: v.email, nom: v.nom, prenom: v.prenom || undefined, role: 'SECRETAIRE', motDePasseTemporaire: v.motDePasseTemporaire })
      .subscribe({
        next: (u) => this.ref.close(u),
        error: (err: unknown) => {
          this.enCours.set(false);
          if (problemeDe(err)?.code === 'EMAIL_DEJA_UTILISE') {
            this.form.controls.email.setErrors({ emailPris: true });
            this.form.controls.email.markAsTouched();
          }
          else this.erreur.set(cleErreur(err, ['VALIDATION_ERROR']));
        },
      });
  }
}
