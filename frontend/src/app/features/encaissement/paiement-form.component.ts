import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { problemeDe } from '../../core/api/erreur.util';
import { etapesEncaissement } from '../../core/statuts/etapes-encaissement';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { Encaissement, MODES_PAIEMENT, ModePaiement, PaiementEmis } from '../../core/api/encaissement.models';
import { TARIF_MAX_MILLIMES, formaterMillimes, parserDt } from '../../shared/montant/montant';
import { tarifSaisi } from '../../shared/montant/nombre-saisi';
import { appliquerErreursServeur, cleChamp } from '../agenda/erreurs-agenda';
import { EncaissementService } from './encaissement.service';

/**
 * Enregistrer un paiement (S6a-2, S6a-3, S6a-11). Montant PROPOSÉ = solde restant, MAXIMUM = solde, mode fixe (espèces, chèque, virement).
 * La saisie est en DT et convertie en millimes ENTIERS sur les chiffres (aucun flottant). Le serveur reste l'autorité (OUT_OF_RANGE, VERSION_CONFLICT).
 * Le formulaire est réutilisé par la boîte d'encaissement de l'agenda et par la page de détail de l'encaissement.
 */
@Component({
  selector: 'app-paiement-form',
  imports: [ErreurMetierComponent, MatButtonModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <section class="paiement" [attr.aria-label]="'encaissement.paiement.titre' | translate">
      <mat-form-field subscriptSizing="dynamic" appearance="outline" class="champ">
        <mat-label>{{ 'encaissement.paiement.montant.label' | translate }}</mat-label>
        <input matInput type="text" inputmode="decimal" autocomplete="off" dir="ltr" [formControl]="montant" data-testid="paiement-montant" />
        <mat-hint>{{ 'encaissement.paiement.montant.aide' | translate }}</mat-hint>
      </mat-form-field>
      @if (montant.touched && cleMontant(); as k) {
        <p class="erreur" role="alert" data-testid="paiement-montant-erreur">{{ k | translate }}</p>
      }
      <fieldset class="modes">
        <legend>{{ 'mode.label' | translate }}</legend>
        @for (m of modes; track m) {
          <label class="mode">
            <input type="radio" name="mode-paiement" [value]="m" [checked]="mode() === m" (change)="mode.set(m)" [attr.data-testid]="'paiement-mode-' + m" />
            <span>{{ 'mode.' + m | translate }}</span>
          </label>
        }
      </fieldset>
      <div aria-live="polite" data-testid="paiement-erreur-region">
        @if (erreur(); as e) {
          <app-erreur-metier [erreur]="e" testid="paiement-erreur" />
        }
      </div>
      <button mat-flat-button type="button" [disabled]="enCours()" (click)="enregistrer()" data-testid="paiement-enregistrer">{{ libelleBouton() | translate }}</button>
    </section>
  `,
  styles: `
    :host { display: block; }
    .champ { inline-size: 100%; }
    .modes { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 0.25rem 0.75rem; display: flex; flex-wrap: wrap; gap: 0.5rem 1.5rem; margin-block-end: 0.75rem; }
    .mode { display: flex; align-items: center; gap: 0.6rem; min-block-size: 2.75rem; cursor: pointer; }
    .mode input { inline-size: 1.4rem; block-size: 1.4rem; }
    .erreur { color: var(--mat-sys-error); }
    button { min-block-size: 2.75rem; }
  `,
})
export class PaiementFormComponent {
  readonly encaissement = input.required<Encaissement>();
  /** Le bouton est le principal de l'encaissement (U3b.6) : « Encaisser », ou « Encaisser le reste » quand une partie est déjà payée. */
  protected readonly libelleBouton = computed(() => {
    const e = this.encaissement();
    const action = etapesEncaissement({
      statut: e.statut, resteAChargeMillimes: e.resteAChargeMillimes, soldeMillimes: e.soldeMillimes, totalPayeMillimes: e.totalPayeMillimes, typeDocument: e.typeDocument,
    }).action;
    return action === 'ENCAISSER_RESTE' ? 'encaissement.principal.ENCAISSER_RESTE' : 'encaissement.principal.ENCAISSER';
  });
  /** Émis avec la réponse du serveur : paiement, reçu OU facture, encaissement à jour. */
  readonly paye = output<PaiementEmis>();
  /** Émis quand l'écran est périmé (VERSION_CONFLICT) : le parent relit l'encaissement. */
  readonly recharger = output<void>();

  private readonly service = inject(EncaissementService);
  protected readonly modes = MODES_PAIEMENT;
  protected readonly mode = signal<ModePaiement>('ESPECES');
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<ErreurMetier | null>(null);

  /** De 1 millime au solde : maximum = solde (le plafond global reste TARIF_MAX_MILLIMES). */
  private readonly maxSolde = (c: AbstractControl): ValidationErrors | null => {
    const n = parserDt(String(c.value ?? '').trim());
    return n !== null && n > this.encaissement().soldeMillimes ? { maxSolde: true } : null;
  };
  protected readonly montant = new FormControl('', { nonNullable: true, validators: [tarifSaisi(parserDt, TARIF_MAX_MILLIMES, true), this.maxSolde] });
  private readonly form = new FormGroup({ montant: this.montant });

  constructor() {
    // Le montant proposé suit toujours le solde (premier affichage, puis après un paiement partiel ou une relecture).
    effect(() => {
      const solde = this.encaissement().soldeMillimes;
      untracked(() => {
        this.montant.setValue(formaterMillimes(solde));
        this.montant.markAsUntouched();
        this.erreur.set(null);
      });
    });
  }

  protected cleMontant(): string | null {
    if (this.montant.errors?.['maxSolde']) return 'encaissement.paiement.maxSolde';
    return cleChamp(this.montant);
  }

  protected enregistrer(): void {
    if (this.enCours()) return;
    this.montant.markAsTouched();
    if (this.montant.invalid) return;
    const millimes = parserDt(this.montant.value.trim());
    if (millimes === null) return;
    this.enCours.set(true);
    this.erreur.set(null);
    const enc = this.encaissement();
    this.service.payer(enc.id, millimes, this.mode(), enc.version).subscribe({
      next: (r) => {
        this.enCours.set(false);
        this.paye.emit(r);
      },
      error: (err: unknown) => {
        this.enCours.set(false);
        if (appliquerErreursServeur(err, this.form, { montantMillimes: 'montant' })) return;
        this.erreur.set(erreurMetierDe(err, { raisons: { VERSION_CONFLICT: 'ENCAISSEMENT' }, contexte: { recharger: () => this.recharger.emit() } }));
        if (problemeDe(err)?.code === 'VERSION_CONFLICT') this.recharger.emit();
      },
    });
  }
}
