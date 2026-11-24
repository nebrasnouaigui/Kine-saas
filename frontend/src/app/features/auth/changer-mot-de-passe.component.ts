import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur, cleErreurChamp, problemeDe } from '../../core/api/erreur.util';
import { AuthService } from '../../core/auth/auth.service';

export const MDP_MIN = 12;

export function motDePasseDifferentDeEmail(getEmail: (c: AbstractControl) => string | undefined) {
  return (c: AbstractControl): ValidationErrors | null => {
    const email = getEmail(c);
    return email && c.value && String(c.value).toLowerCase() === email.toLowerCase() ? { memeQueEmail: true } : null;
  };
}

@Component({
  selector: 'app-changer-mot-de-passe',
  imports: [ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, TranslatePipe],
  template: `
    <form class="carte" [formGroup]="form" (ngSubmit)="valider()" data-testid="mdp-form" novalidate>
      <h1>{{ 'auth.mdp.titre' | translate }}</h1>
      @if (auth.moi()?.doitChangerMotDePasse) {
        <p data-testid="mdp-obligatoire">{{ 'auth.mdp.obligatoire' | translate }}</p>
      }
      <mat-form-field appearance="outline">
        <mat-label>{{ 'auth.mdp.ancien' | translate }}</mat-label>
        <input matInput type="password" formControlName="ancien" autocomplete="current-password" data-testid="mdp-ancien" />
        @if (form.controls.ancien.touched && form.controls.ancien.invalid) {
          <mat-error>{{ 'validation.REQUIRED' | translate }}</mat-error>
        }
      </mat-form-field>
      <mat-form-field appearance="outline">
        <mat-label>{{ 'auth.mdp.nouveau' | translate }}</mat-label>
        <input matInput type="password" formControlName="nouveau" autocomplete="new-password" data-testid="mdp-nouveau" />
        @if (form.controls.nouveau.touched && form.controls.nouveau.errors; as e) {
          <mat-error data-testid="mdp-nouveau-erreur">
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
        <p class="erreur" role="alert" data-testid="mdp-erreur">{{ cle | translate }}</p>
      }
      <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="mdp-submit">
        {{ 'auth.mdp.bouton' | translate }}
      </button>
    </form>
  `,
  styles: `
    .carte { display: flex; flex-direction: column; gap: var(--kine-espace-3); max-inline-size: 28rem; margin-inline: auto; padding: var(--kine-espace-4); }
    h1 { margin: 0; font-size: var(--kine-titre-page); }
    .erreur { color: var(--kine-erreur-texte); font-weight: 600; margin: 0; }
    button[type='submit'] { inline-size: 100%; min-block-size: var(--kine-cible); }
  `,
})
export class ChangerMotDePasseComponent {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder).nonNullable;
  protected readonly min = MDP_MIN;
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly form = this.fb.group({
    ancien: ['', Validators.required],
    nouveau: ['', [Validators.required, Validators.minLength(MDP_MIN), motDePasseDifferentDeEmail(() => this.auth.moi()?.email)]],
  });

  protected valider(): void {
    if (this.enCours()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enCours.set(true);
    this.erreur.set(null);
    this.auth.changerMotDePasse(this.form.getRawValue()).subscribe({
      next: () => {
        this.enCours.set(false);
        void this.router.navigate(['/']);
      },
      error: (err: unknown) => {
        this.enCours.set(false);
        // 400 : codes de champ (MOT_DE_PASSE_INCORRECT, IDENTIQUE_ANCIEN, TROP_COURT, EGAL_EMAIL) ; repli générique.
        const champ = cleErreurChamp(err);
        this.erreur.set(champ ?? (problemeDe(err)?.status === 400 ? 'error.MDP_REFUSE' : cleErreur(err)));
      },
    });
  }
}
