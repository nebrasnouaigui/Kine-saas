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
          <input matInput type="email" formControlName="email" autocomplete="username" autocapitalize="none" autocorrect="off" spellcheck="false" data-testid="connexion-email" />
          @if (form.controls.email.touched && form.controls.email.errors; as e) {
            <mat-error>{{ (e['required'] ? 'validation.REQUIRED' : 'validation.EMAIL') | translate }}</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>{{ 'auth.motDePasse.label' | translate }}</mat-label>
          <input matInput [type]="motDePasseVisible() ? 'text' : 'password'" formControlName="motDePasse" autocomplete="current-password"
            autocapitalize="none" autocorrect="off" spellcheck="false" data-testid="connexion-mot-de-passe" />
          <button mat-icon-button matSuffix type="button" class="afficher" (click)="basculerMotDePasse()"
            [attr.aria-label]="(motDePasseVisible() ? 'auth.motDePasse.masquer' : 'auth.motDePasse.afficher') | translate"
            [attr.aria-pressed]="motDePasseVisible()" data-testid="connexion-mot-de-passe-afficher">
            <svg viewBox="0 0 24 24" width="24" height="24" fill="currentColor" aria-hidden="true" focusable="false">
              @if (motDePasseVisible()) {
                <path d="M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46C3.08 8.3 1.78 10.02 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 .44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2zm4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z" />
              } @else {
                <path d="M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5zM12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3z" />
              }
            </svg>
          </button>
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
    .afficher { margin-inline-end: 0.25rem; }
    .erreur { color: var(--mat-sys-error); margin: 0; }
    .langues { display: flex; justify-content: center; gap: 0.5rem; }
  `,
})
export class ConnexionComponent {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly i18n = inject(I18nService);

  /** Masqué à chaque création de l'écran ; état purement visuel, jamais persisté ni journalisé. */
  protected readonly motDePasseVisible = signal(false);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly form = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    motDePasse: ['', Validators.required],
  });

  protected basculerMotDePasse(): void {
    this.motDePasseVisible.update((v) => !v);
  }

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
