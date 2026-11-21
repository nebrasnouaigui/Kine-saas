import { Component, effect, inject, signal, untracked } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { DUREE_MAX, DUREE_MIN } from '../../core/api/agenda.models';
import { cleErreur, problemeDe } from '../../core/api/erreur.util';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { CODES_ERREUR_AGENDA } from '../agenda/agenda.service';
import { cleChamp, entier } from '../agenda/erreurs-agenda';
import { JoursFeriesComponent } from './jours-feries.component';

/**
 * Paramètres du cabinet (route /parametres, permission CABINET_PARAMETRER) : durée de séance par défaut et jours fériés (S3b).
 * Elle ne s'applique qu'aux NOUVELLES séries (S3-12) : l'aide l'indique. Le fuseau est en lecture seule.
 */
@Component({
  selector: 'app-parametres',
  imports: [JoursFeriesComponent, MatButtonModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h1 data-testid="parametres-titre">{{ 'parametres.titre' | translate }}</h1>
    <form (submit)="$event.preventDefault(); enregistrer()" data-testid="parametres-form">
      <mat-form-field appearance="outline" class="champ">
        <mat-label>{{ 'parametres.duree.label' | translate }}</mat-label>
        <input matInput type="number" inputmode="numeric" [formControl]="duree" [attr.min]="min" [attr.max]="max" data-testid="parametres-duree" />
        <mat-hint data-testid="parametres-duree-aide">{{ 'parametres.duree.aide' | translate }}</mat-hint>
      </mat-form-field>
      @if (duree.touched && cle(duree); as k) {
        <p class="erreur" role="alert" data-testid="parametres-duree-erreur">{{ k | translate }}</p>
      }
      <p class="fuseau">
        {{ 'parametres.fuseau' | translate }} : <span data-testid="parametres-fuseau">{{ cabinet.fuseau() }}</span>
      </p>
      <div aria-live="polite">
        @if (message()) {
          <p class="ok" role="status" data-testid="parametres-message">{{ 'parametres.enregistre' | translate }}</p>
        }
        @if (erreur(); as k) {
          <p class="erreur" role="alert" data-testid="parametres-erreur">{{ k | translate }}</p>
        }
      </div>
      <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="parametres-enregistrer">{{ 'common.enregistrer' | translate }}</button>
    </form>
    <app-jours-feries />
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 44rem; }
    .champ { inline-size: 100%; }
    .erreur { color: var(--mat-sys-error); }
    .ok { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-primary); background: var(--mat-sys-primary-container); }
    button[type='submit'] { min-block-size: 2.75rem; }
  `,
})
export class ParametresComponent {
  protected readonly cabinet = inject(CabinetStore);
  protected readonly cle = cleChamp;
  protected readonly min = DUREE_MIN;
  protected readonly max = DUREE_MAX;
  protected readonly duree = new FormControl<number | null>(this.cabinet.dureeSeanceDefautMinutes(), [
    Validators.required, Validators.min(DUREE_MIN), Validators.max(DUREE_MAX), entier,
  ]);
  protected readonly enCours = signal(false);
  protected readonly message = signal(false);
  protected readonly erreur = signal<string | null>(null);

  constructor() {
    this.cabinet.charger();
    // La valeur chargée (ou enregistrée) alimente le champ tant que l'utilisateur n'a pas commencé à le modifier.
    effect(() => {
      const v = this.cabinet.dureeSeanceDefautMinutes();
      untracked(() => {
        if (!this.duree.dirty) this.duree.setValue(v, { emitEvent: false });
      });
    });
  }

  protected enregistrer(): void {
    if (this.enCours()) return;
    this.duree.markAsTouched();
    if (this.duree.invalid) return;
    this.enCours.set(true);
    this.message.set(false);
    this.erreur.set(null);
    this.cabinet.modifierDuree(this.duree.value!).subscribe({
      next: () => {
        this.enCours.set(false);
        this.duree.markAsPristine();
        this.message.set(true);
      },
      error: (e: unknown) => {
        this.enCours.set(false);
        const champ = problemeDe(e)?.errors?.find((x) => x.field === 'dureeSeanceDefautMinutes');
        if (champ) this.duree.setErrors({ serveur: champ.code });
        else this.erreur.set(cleErreur(e, CODES_ERREUR_AGENDA));
      },
    });
  }
}
