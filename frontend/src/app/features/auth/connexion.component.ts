import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { IconeComponent } from '../../shared/ui/icone.component';

/** Cas d'erreur de connexion (inventaire du plan S-UI) : chacun a un message en trois parties « ce qui se passe, quoi faire, qui peut le faire ». */
type CasConnexion = 'IDENTIFIANTS_INVALIDES' | 'TROP_DE_TENTATIVES' | 'NETWORK' | 'UNKNOWN';

@Component({
  selector: 'app-connexion',
  imports: [ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, TranslatePipe, IconeComponent],
  template: `
    <main class="page">
      <form class="carte" [formGroup]="form" (ngSubmit)="valider()" data-testid="connexion-form" novalidate>
        <h1>{{ 'auth.connexion.titre' | translate }}</h1>
        @if (sessionExpiree() && !erreur()) {
          <div class="message info" role="status" data-testid="connexion-session-expiree" data-code="SESSION_EXPIREE">
            <app-icone nom="info" />
            <div class="trois">
              <p class="quoi" data-partie="quoi">{{ 'error.SESSION_EXPIREE' | translate }}</p>
              <p data-partie="comment">{{ 'auth.connexion.erreur.SESSION_EXPIREE.comment' | translate }}</p>
              <p class="qui" data-partie="qui">{{ 'auth.connexion.erreur.SESSION_EXPIREE.qui' | translate }}</p>
            </div>
          </div>
        }
        <mat-form-field appearance="outline">
          <mat-label>{{ 'auth.email.label' | translate }}</mat-label>
          <input matInput type="email" inputmode="email" autocapitalize="none" autocorrect="off" spellcheck="false" formControlName="email" autocomplete="username" data-testid="connexion-email" />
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
            <app-icone [nom]="motDePasseVisible() ? 'oeilBarre' : 'oeil'" />
          </button>
          @if (form.controls.motDePasse.touched && form.controls.motDePasse.errors) {
            <mat-error>{{ 'validation.REQUIRED' | translate }}</mat-error>
          }
        </mat-form-field>
        <button mat-flat-button class="valider" type="submit" [disabled]="enCours()" data-testid="connexion-submit">
          {{ 'auth.connexion.bouton' | translate }}
        </button>
        @if (erreur(); as cas) {
          <div class="message erreur" role="alert" data-testid="connexion-erreur" [attr.data-code]="cas">
            <app-icone nom="erreur" />
            <div class="trois">
              <p class="quoi" data-partie="quoi">{{ 'error.' + cas | translate }}</p>
              <p data-partie="comment">{{ 'auth.connexion.erreur.' + cas + '.comment' | translate }}</p>
              <p class="qui" data-partie="qui">{{ 'auth.connexion.erreur.' + cas + '.qui' | translate }}</p>
            </div>
          </div>
        }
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
    .page { display: grid; justify-items: center; align-content: start; min-block-size: 100dvh; padding: var(--kine-espace-4); padding-block-start: var(--kine-espace-6); }
    .carte { display: flex; flex-direction: column; gap: var(--kine-espace-3); inline-size: min(26rem, 100%); }
    h1 { margin: 0; font-size: var(--kine-titre-page); }
    .afficher { margin-inline-end: var(--kine-espace-1); }
    .valider { inline-size: 100%; min-block-size: var(--kine-cible); }
    .message { display: flex; gap: var(--kine-espace-2); align-items: flex-start; padding: var(--kine-espace-3); border: 1px solid; border-inline-start-width: 4px; border-radius: var(--kine-rayon); }
    .message.erreur { background: var(--kine-erreur-fond); color: var(--kine-erreur-texte); border-color: var(--kine-erreur-bord); }
    .message.info { background: var(--kine-cours-fond); color: var(--kine-cours-texte); border-color: var(--kine-cours-bord); }
    .trois { display: flex; flex-direction: column; gap: var(--kine-espace-1); }
    .trois p { margin: 0; }
    .quoi { font-weight: 700; }
    .qui { font-size: var(--kine-texte-petit); font-weight: 600; }
    .langues { display: flex; justify-content: center; gap: var(--kine-espace-2); }
  `,
})
export class ConnexionComponent {
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly i18n = inject(I18nService);

  /** `?motif=session` (route avec liaison des paramètres) : retour à la connexion après une session expirée. */
  readonly motif = input<string>();
  protected readonly sessionExpiree = computed(() => this.motif() === 'session' || this.auth.sessionExpiree());
  /** Masqué à chaque création de l'écran ; état purement visuel, jamais persisté ni journalisé. */
  protected readonly motDePasseVisible = signal(false);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<CasConnexion | null>(null);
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
        // Réponse volontairement identique (ADR-004) : tout 401 = identifiants invalides OU compte bloqué, le serveur ne distingue pas et l'écran non plus.
        this.erreur.set(
          err instanceof HttpErrorResponse && err.status === 401
            ? 'IDENTIFIANTS_INVALIDES'
            : err instanceof HttpErrorResponse && err.status === 429
              ? 'TROP_DE_TENTATIVES' // limitation de débit du reverse proxy : corps non problem+json
              : err instanceof HttpErrorResponse && err.status === 0
                ? 'NETWORK'
                : 'UNKNOWN',
        );
      },
    });
  }
}
