import { Component, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { TranslatePipe } from '@ngx-translate/core';
import { Observable } from 'rxjs';
import { Declaration } from '../../core/api/declaration.models';
import { problemeDe } from '../../core/api/erreur.util';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { BureauCnamSelectComponent } from '../../shared/bureau-cnam/bureau-cnam-select.component';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { appliquerErreursServeur, cleChamp } from '../agenda/erreurs-agenda';
import { DeclarationService } from './declaration.service';

export type BureauDeclarationDialogData = { mode: 'creer' } | { mode: 'changer'; declaration: Declaration };

/**
 * Choisir le bureau CNAM d'une déclaration : création d'un brouillon VIDE (L1.1) ou changement du bureau d'un brouillon vide (L1.4). Le bureau se choisit dans la liste de
 * référence (sélecteur S4-18) ; un code hors liste est ACCEPTÉ avec l'avertissement non bloquant du sélecteur. Un bureau absent : message par champ, aucun appel.
 * Résultat : la déclaration renvoyée par le serveur ; fermeture sans valeur = abandon.
 */
@Component({
  selector: 'app-bureau-declaration-dialog',
  imports: [BureauCnamSelectComponent, ErreurMetierComponent, MatButtonModule, MatDialogModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="bureau-dialog-titre">{{ (creation ? 'declaration.bureauDialog.titreCreer' : 'declaration.bureauDialog.titreChanger') | translate }}</h2>
    <form [formGroup]="form" (submit)="$event.preventDefault(); confirmer()" data-testid="bureau-dialog-form">
      <mat-dialog-content>
        <p class="aide" data-testid="bureau-dialog-aide">{{ 'declaration.bureauDialog.aide' | translate }}</p>
        <app-bureau-cnam-select formControlName="bureauCnam" />
        @if (bureau.touched && cle(bureau); as k) {
          <p class="erreur" role="alert" data-testid="bureau-dialog-erreur">{{ k | translate }}</p>
        }
        <div aria-live="polite">
          @if (erreur(); as e) {
            <app-erreur-metier [erreur]="e" testid="bureau-dialog-erreur-metier" />
          }
        </div>
      </mat-dialog-content>
      <mat-dialog-actions>
        <button mat-button type="button" (click)="ref.close()" data-testid="bureau-dialog-abandonner">{{ 'declaration.bureauDialog.abandonner' | translate }}</button>
        <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="bureau-dialog-confirmer">{{ (creation ? 'declaration.bureauDialog.creer' : 'declaration.bureauDialog.changer') | translate }}</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    .aide { margin-block-start: 0; color: var(--kine-texte-secondaire); }
    .erreur { color: var(--mat-sys-error); }
    mat-dialog-actions button { min-block-size: var(--kine-cible); }
  `,
})
export class BureauDeclarationDialogComponent {
  protected readonly data = inject<BureauDeclarationDialogData>(MAT_DIALOG_DATA);
  protected readonly ref = inject<MatDialogRef<BureauDeclarationDialogComponent, Declaration>>(MatDialogRef);
  private readonly service = inject(DeclarationService);
  protected readonly creation = this.data.mode === 'creer';
  protected readonly cle = cleChamp;
  protected readonly bureau = new FormControl(this.data.mode === 'changer' ? this.data.declaration.bureauCnam : '', { nonNullable: true, validators: [Validators.required, Validators.maxLength(10)] });
  protected readonly form = new FormGroup({ bureauCnam: this.bureau });
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  protected confirmer(): void {
    if (this.enCours()) return;
    this.form.markAllAsTouched();
    this.bureau.setValue(this.bureau.value.trim(), { emitEvent: false });
    if (this.bureau.invalid) return;
    this.enCours.set(true);
    this.erreur.set(null);
    const appel$: Observable<Declaration> =
      this.data.mode === 'changer' ? this.service.changerBureau(this.data.declaration.id, this.bureau.value) : this.service.creer(this.bureau.value);
    appel$.subscribe({
      next: (d) => this.ref.close(d),
      error: (e: unknown) => {
        this.enCours.set(false);
        // 400 par champ : le message va à côté du champ ; tout autre refus (409 DECLARATION_NON_VIDE, DECLARATION_FIGEE...) est un message de déblocage.
        if (problemeDe(e)?.code === 'VALIDATION_ERROR' && appliquerErreursServeur(e, this.form)) return;
        this.erreur.set(erreurMetierDe(e));
      },
    });
  }
}
