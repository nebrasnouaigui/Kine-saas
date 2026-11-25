import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { DUREE_MAX, DUREE_MIN, ModifierRendezVous, RendezVous } from '../../core/api/agenda.models';
import { nomPatient } from '../../shared/nom-patient';
import { erreurMetierDe, ErreurMetier } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { PraticiensService, nomPraticien } from '../../core/api/praticiens.service';
import { formaterHeure, jourDe, versInstant } from '../../core/i18n/dates-cabinet';
import { AgendaService } from './agenda.service';
import { appliquerErreursServeur, cleChamp, entier } from './erreurs-agenda';

export interface DeplacerDialogData {
  rdv: RendezVous;
}

/**
 * Déplacer UN rendez-vous (S3-4) : nouvelle date, heure, durée et, s'il y a plusieurs praticiens, praticien.
 * Seuls les champs modifiés partent dans le PATCH ; aucun changement : fermeture sans appel. Un créneau occupé (409) est affiché.
 * Résultat : le rendez-vous mis à jour ; fermeture sans valeur = annulation.
 */
@Component({
  selector: 'app-deplacer-dialog',
  imports: [ErreurMetierComponent, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="deplacer-titre">{{ 'deplacer.titre' | translate }}</h2>
    <mat-dialog-content [formGroup]="form">
      <p data-testid="deplacer-patient">{{ nomAffiche }}</p>
      <div class="ligne">
        <mat-form-field appearance="outline">
          <mat-label>{{ 'deplacer.date' | translate }}</mat-label>
          <input matInput type="date" formControlName="date" data-testid="deplacer-date" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>{{ 'deplacer.heure' | translate }}</mat-label>
          <input matInput type="time" formControlName="heure" data-testid="deplacer-heure" />
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>{{ 'deplacer.duree' | translate }}</mat-label>
          <input matInput type="number" inputmode="numeric" formControlName="duree" [attr.min]="min" [attr.max]="max" data-testid="deplacer-duree" />
        </mat-form-field>
      </div>
      @for (c of champsErreur; track c) {
        @if (form.controls[c].touched && cleChamp(form.controls[c]); as cle) {
          <p class="erreur" role="alert" [attr.data-testid]="'deplacer-' + c + '-erreur'">{{ cle | translate }}</p>
        }
      }
      @if (praticiens.plusieurs()) {
        <mat-form-field appearance="outline">
          <mat-label>{{ 'praticien.label' | translate }}</mat-label>
          <select matNativeControl formControlName="praticienId" data-testid="deplacer-praticien">
            @for (p of praticiens.liste(); track p.id) {
              <option [value]="p.id">{{ nom(p) }}</option>
            }
          </select>
        </mat-form-field>
      }
      @if (erreur(); as e) {
        <app-erreur-metier [erreur]="e" testid="deplacer-erreur" />
        @for (c of conflits(); track c) {
          <p class="conflit" data-testid="deplacer-conflit">{{ c }}</p>
        }
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" mat-dialog-close data-testid="deplacer-annuler">{{ 'common.annuler' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="enCours()" (click)="valider()" data-testid="deplacer-valider">{{ 'deplacer.bouton' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .ligne { display: flex; flex-wrap: wrap; gap: 0.75rem; }
    .ligne mat-form-field { flex: 1 1 9rem; }
    .erreur { color: var(--mat-sys-error); }
    .conflit { margin-block: 0.25rem; padding-inline-start: 0.75rem; border-inline-start: 4px solid var(--mat-sys-error); }
  `,
})
export class DeplacerDialogComponent {
  protected readonly data = inject<DeplacerDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<DeplacerDialogComponent, RendezVous>>(MatDialogRef);
  private readonly service = inject(AgendaService);
  private readonly cabinet = inject(CabinetStore);
  protected readonly praticiens = inject(PraticiensService);
  protected readonly nom = nomPraticien;
  protected readonly cleChamp = cleChamp;
  protected readonly min = DUREE_MIN;
  protected readonly max = DUREE_MAX;
  protected readonly champsErreur = ['date', 'heure', 'duree', 'praticienId'] as const;
  private readonly fuseau = this.cabinet.fuseau();
  private readonly depart = {
    date: jourDe(this.data.rdv.debut, this.fuseau),
    heure: formaterHeure(this.data.rdv.debut, this.fuseau),
    duree: this.data.rdv.dureeMinutes,
    praticienId: this.data.rdv.praticien.id,
  };
  protected readonly form = new FormGroup({
    date: new FormControl(this.depart.date, { nonNullable: true, validators: Validators.required }),
    heure: new FormControl(this.depart.heure, { nonNullable: true, validators: Validators.required }),
    duree: new FormControl<number | null>(this.depart.duree, [Validators.required, Validators.min(DUREE_MIN), Validators.max(DUREE_MAX), entier]),
    praticienId: new FormControl(this.depart.praticienId, { nonNullable: true }),
  });
  protected readonly nomAffiche = nomPatient(this.data.rdv.patient);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly conflits = signal<string[]>([]);

  protected valider(): void {
    if (this.enCours()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    const corps: ModifierRendezVous = { version: this.data.rdv.version };
    if (v.date !== this.depart.date || v.heure !== this.depart.heure) corps.debut = versInstant(v.date, v.heure, this.fuseau);
    if (v.duree !== this.depart.duree) corps.dureeMinutes = v.duree!;
    if (this.praticiens.plusieurs() && v.praticienId !== this.depart.praticienId) corps.praticienId = v.praticienId;
    if (corps.debut === undefined && corps.dureeMinutes === undefined && corps.praticienId === undefined) {
      this.ref.close();
      return;
    }
    this.enCours.set(true);
    this.erreur.set(null);
    this.conflits.set([]);
    this.service.modifier(this.data.rdv.id, corps).subscribe({
      next: (r) => this.ref.close(r),
      error: (e: unknown) => {
        this.enCours.set(false);
        if (appliquerErreursServeur(e, this.form, { debut: 'heure' })) return;
        this.erreur.set(erreurMetierDe(e, { raisons: { VERSION_CONFLICT: 'RENDEZ_VOUS' } }));
        const c = (e as { error?: { conflits?: { debut: string; fin: string }[] } }).error?.conflits ?? [];
        this.conflits.set(c.map((x) => `${formaterHeure(x.debut, this.fuseau)} - ${formaterHeure(x.fin, this.fuseau)}`));
      },
    });
  }
}
