import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';

@Component({
  selector: 'app-connexion',
  imports: [ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, TranslatePipe],
  template: `
    <main class="page">
      <form class="carte" [formGroup]="form" (ngSubmit)="valider()" data-testid="connexion-form" novalidate>
        <h1>{{ 'auth.connexion.titre' | translate }}</h1>
        <mat-form-field appearance="outline">
          <mat-label>{{ 'auth.email.label' | translate }}</mat-label>
          <input matInput type="email" formControlName="email" autocomplete="username" data-testid="connexion-email" />
          @if (form.controls.email.touched && form.controls.email.errors; as e) {
            <mat-error>{{ (e['required'] ? 'validation.REQUIRED' : 'validation.EMAIL') | translate }}</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>{{ 'auth.motDePasse.label' | translate }}</mat-label>
          <input matInput type="password" formControlName="motDePasse" autocomplete="current-password" data-testid="connexion-mot-de-passe" />
          @if (form.controls.motDePasse.touched && form.controls.motDePasse.errors) {
            <mat-error>{{ 'validation.REQUIRED' | translate }}</mat-error>
          }
        </mat-form-field>
        @if (erreur(); as cle) {
          <p class="erreur" role="alert" data-testid="connexion-erreur">{{ cle | translate }}</p>
        }
        <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="connexion-submit">
          {{ 'auth.connexion.bouton' | translate }}
        </button>
        <div class="langues" role="group" [attr.aria-label]="'common.langue.groupe' | translate">
          @if (i18n.arabeActif) {
            <button mat-button type="button" (click)="i18n.utiliser('fr')" data-testid="langue-fr" lang="fr"
              [attr.aria-label]="'common.langue.fr' | translate">FR</button>
            <button mat-button type="button" (click)="i18n.utiliser('ar')" data-testid="langue-ar" lang="ar"
              [attr.aria-label]="'common.langue.ar' | translate">AR</button>
          }
        </div>
      </form>
    </main>
  `,
  styles: `
    .page { display: grid; place-items: center; min-block-size: 100dvh; padding: 1rem; }
    .carte { display: flex; flex-direction: column; gap: 0.75rem; inline-size: min(26rem, 100%); }
    .erreur { color: var(--mat-sys-error); margin: 0; }
    .langues { display: flex; justify-content: center; gap: 0.5rem; }
  `,
})
export class ConnexionComponent {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly i18n = inject(I18nService);

  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly form = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    motDePasse: ['', Validators.required],
  });

  protected valider(): void {
    if (this.enCours()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enCours.set(true);
    this.erreur.set(null);
    const { email, motDePasse } = this.form.getRawValue();
    this.auth.login(email, motDePasse).subscribe({
      next: (moi) => {
        this.enCours.set(false);
        void this.router.navigate([moi.doitChangerMotDePasse ? '/changer-mot-de-passe' : '/']);
      },
      error: (err: unknown) => {
        this.enCours.set(false);
        // Réponse volontairement identique (ADR-004) : tout 401 = identifiants invalides.
        this.erreur.set(
          err instanceof HttpErrorResponse && err.status === 401
            ? 'error.IDENTIFIANTS_INVALIDES'
            : err instanceof HttpErrorResponse && err.status === 429
              ? 'error.TROP_DE_TENTATIVES' // limitation de débit du reverse proxy : corps non problem+json
              : err instanceof HttpErrorResponse && err.status === 0
                ? 'error.NETWORK'
                : 'error.UNKNOWN',
        );
      },
    });
  }
}
