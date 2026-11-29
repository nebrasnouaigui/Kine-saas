import { Component, effect, inject, signal, untracked } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { DUREE_MAX, DUREE_MIN, ModifierParametresCabinet } from '../../core/api/agenda.models';
import { cleErreur } from '../../core/api/erreur.util';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { TARIF_MAX_MILLIMES, formaterBp, formaterMillimes, parserDt, parserPourcent } from '../../shared/montant/montant';
import { nombreSaisi, tarifSaisi } from '../../shared/montant/nombre-saisi';
import { CODES_ERREUR_AGENDA } from '../agenda/agenda.service';
import { appliquerErreursServeur, cleChamp, entier } from '../agenda/erreurs-agenda';
import { JoursFeriesComponent } from './jours-feries.component';

const CHAMPS_SERVEUR: Record<string, string> = {
  dureeSeanceDefautMinutes: 'duree', tauxTvaBp: 'tva', tarifSeanceDefautMillimes: 'tarif', identifiantFiscal: 'identifiantFiscal', adresse: 'adresse',
  seuilAlerteDeclarationJours: 'seuilDeclaration',
};

/**
 * Paramètres du cabinet (route /parametres, permission CABINET_PARAMETRER) : durée de séance par défaut, paramètres de facturation (S6a :
 * TVA en %, tarif par défaut en DT, identifiant fiscal, adresse, bandeau mode essai) et jours fériés (S3b).
 * La durée ne s'applique qu'aux NOUVELLES séries (S3-12) : l'aide l'indique. Le fuseau est en lecture seule.
 * Le PATCH n'envoie que les champs modifiés ; TVA et tarif sont convertis en points de base et millimes ENTIERS depuis le texte saisi.
 */
@Component({
  selector: 'app-parametres',
  imports: [JoursFeriesComponent, MatButtonModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h1 data-testid="parametres-titre">{{ 'parametres.titre' | translate }}</h1>
    <form (submit)="$event.preventDefault(); enregistrer()" data-testid="parametres-form">
      <mat-form-field appearance="outline" class="champ" subscriptSizing="dynamic" floatLabel="always">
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

      <h2 data-testid="parametres-facturation-titre">{{ 'parametres.facturation.titre' | translate }}</h2>
      @if (!cabinet.facturationReelle()) {
        <p class="bandeau-essai" role="status" data-testid="parametres-bandeau-essai">{{ 'parametres.bandeauEssai' | translate }}</p>
      }
      <mat-form-field appearance="outline" class="champ" subscriptSizing="dynamic" floatLabel="always">
        <mat-label>{{ 'parametres.tva.label' | translate }}</mat-label>
        <input matInput type="text" inputmode="decimal" autocomplete="off" [formControl]="tva" data-testid="parametres-tva" />
        <mat-hint data-testid="parametres-tva-aide">{{ 'parametres.tva.aide' | translate }}</mat-hint>
      </mat-form-field>
      @if (tva.touched && cle(tva); as k) {
        <p class="erreur" role="alert" data-testid="parametres-tva-erreur">{{ k | translate }}</p>
      }
      <mat-form-field appearance="outline" class="champ" subscriptSizing="dynamic" floatLabel="always">
        <mat-label>{{ 'parametres.tarif.label' | translate }}</mat-label>
        <input matInput type="text" inputmode="decimal" autocomplete="off" [formControl]="tarif" data-testid="parametres-tarif" />
        <mat-hint data-testid="parametres-tarif-aide">{{ 'parametres.tarif.aide' | translate }}</mat-hint>
      </mat-form-field>
      @if (tarif.touched && cle(tarif); as k) {
        <p class="erreur" role="alert" data-testid="parametres-tarif-erreur">{{ k | translate }}</p>
      }
      <mat-form-field appearance="outline" class="champ" subscriptSizing="dynamic" floatLabel="always">
        <mat-label>{{ 'parametres.identifiantFiscal.label' | translate }}</mat-label>
        <input matInput type="text" autocomplete="off" maxlength="40" [formControl]="identifiantFiscal" data-testid="parametres-identifiant-fiscal" />
      </mat-form-field>
      @if (identifiantFiscal.touched && cle(identifiantFiscal); as k) {
        <p class="erreur" role="alert" data-testid="parametres-identifiant-fiscal-erreur">{{ k | translate }}</p>
      }
      <mat-form-field appearance="outline" class="champ" subscriptSizing="dynamic" floatLabel="always">
        <mat-label>{{ 'parametres.adresse.label' | translate }}</mat-label>
        <textarea matInput rows="2" autocomplete="off" maxlength="200" [formControl]="adresse" data-testid="parametres-adresse"></textarea>
      </mat-form-field>
      @if (adresse.touched && cle(adresse); as k) {
        <p class="erreur" role="alert" data-testid="parametres-adresse-erreur">{{ k | translate }}</p>
      }

      <mat-form-field appearance="outline" class="champ" subscriptSizing="dynamic" floatLabel="always">
        <mat-label>{{ 'parametres.seuilDeclaration.label' | translate }}</mat-label>
        <input matInput type="number" inputmode="numeric" [formControl]="seuilDeclaration" min="1" max="365" data-testid="parametres-seuil-declaration" />
        <mat-hint data-testid="parametres-seuil-declaration-aide">{{ 'parametres.seuilDeclaration.aide' | translate }}</mat-hint>
      </mat-form-field>
      @if (seuilDeclaration.touched && cle(seuilDeclaration); as k) {
        <p class="erreur" role="alert" data-testid="parametres-seuil-declaration-erreur">{{ k | translate }}</p>
      }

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
    .champ { inline-size: 100%; margin-block-end: 0.75rem; }
    .erreur { color: var(--mat-sys-error); }
    .ok { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-primary); background: var(--mat-sys-primary-container); }
    .bandeau-essai { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); font-weight: 600; }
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
  protected readonly tva = new FormControl('', { nonNullable: true, validators: [nombreSaisi(parserPourcent, (bp) => bp <= 10000, true)] });
  protected readonly tarif = new FormControl('', { nonNullable: true, validators: [tarifSaisi(parserDt, TARIF_MAX_MILLIMES, () => this.cabinet.tarifSeanceDefautMillimes() !== null)],
  });
  /** S7a : seuil d'alerte « à déclarer » en jours, entier de 1 à 365 (le serveur re-valide). */
  protected readonly seuilDeclaration = new FormControl<number | null>(this.cabinet.seuilAlerteDeclarationJours(), [Validators.required, Validators.min(1), Validators.max(365), entier]);
  protected readonly identifiantFiscal = new FormControl('', { nonNullable: true });
  protected readonly adresse = new FormControl('', { nonNullable: true });
  private readonly form = new FormGroup({
    duree: this.duree, tva: this.tva, tarif: this.tarif, identifiantFiscal: this.identifiantFiscal, adresse: this.adresse, seuilDeclaration: this.seuilDeclaration,
  });
  protected readonly enCours = signal(false);
  protected readonly message = signal(false);
  protected readonly erreur = signal<string | null>(null);

  constructor() {
    this.cabinet.charger();
    // Les valeurs chargées (ou enregistrées) alimentent les champs tant que l'utilisateur n'a pas commencé à les modifier.
    effect(() => {
      this.cabinet.dureeSeanceDefautMinutes();
      this.cabinet.tauxTvaBp();
      this.cabinet.tarifSeanceDefautMillimes();
      this.cabinet.identifiantFiscal();
      this.cabinet.adresse();
      this.cabinet.seuilAlerteDeclarationJours();
      untracked(() => this.synchroniser(false));
    });
  }

  /** Remet les champs aux valeurs du cabinet ; `forcer` écrase aussi les champs modifiés (après un enregistrement ou un champ vidé). */
  private synchroniser(forcer: boolean): void {
    const c = this.cabinet;
    const maj = <T>(ctrl: FormControl<T>, v: T) => {
      if (forcer || !ctrl.dirty) ctrl.setValue(v, { emitEvent: false });
    };
    maj(this.duree, c.dureeSeanceDefautMinutes());
    maj(this.tva, formaterBp(c.tauxTvaBp()));
    maj(this.tarif, c.tarifSeanceDefautMillimes() === null ? '' : formaterMillimes(c.tarifSeanceDefautMillimes()!));
    maj(this.identifiantFiscal, c.identifiantFiscal());
    maj(this.adresse, c.adresse());
    maj(this.seuilDeclaration, c.seuilAlerteDeclarationJours());
    if (forcer) this.form.markAsPristine();
  }

  /**
   * Seuls les champs modifiés partent (PATCH partiel). Contrat : absent ou nul = inchangé, chaîne blanche = EFFACE (identifiant fiscal, adresse) ;
   * le tarif par défaut n'est pas effaçable (vidé alors qu'une valeur existe : erreur de champ avant tout appel).
   */
  private champsModifies(): ModifierParametresCabinet {
    const c: ModifierParametresCabinet = {};
    if (this.duree.value !== this.cabinet.dureeSeanceDefautMinutes()) c.dureeSeanceDefautMinutes = this.duree.value!;
    const bp = parserPourcent(this.tva.value.trim());
    if (bp !== null && bp !== this.cabinet.tauxTvaBp()) c.tauxTvaBp = bp;
    const millimes = parserDt(this.tarif.value.trim());
    if (millimes !== null && millimes !== this.cabinet.tarifSeanceDefautMillimes()) c.tarifSeanceDefautMillimes = millimes;
    const fiscal = this.identifiantFiscal.value.trim();
    if (fiscal !== this.cabinet.identifiantFiscal()) c.identifiantFiscal = fiscal;
    const adr = this.adresse.value.trim();
    if (adr !== this.cabinet.adresse()) c.adresse = adr;
    if (this.seuilDeclaration.value !== this.cabinet.seuilAlerteDeclarationJours()) c.seuilAlerteDeclarationJours = this.seuilDeclaration.value!;
    return c;
  }

  protected enregistrer(): void {
    if (this.enCours()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.message.set(false);
    this.erreur.set(null);
    const champs = this.champsModifies();
    if (!Object.keys(champs).length) {
      this.synchroniser(true);
      this.message.set(true);
      return;
    }
    this.enCours.set(true);
    this.cabinet.modifier(champs).subscribe({
      next: () => {
        this.enCours.set(false);
        this.synchroniser(true);
        this.message.set(true);
      },
      error: (e: unknown) => {
        this.enCours.set(false);
        if (!appliquerErreursServeur(e, this.form, CHAMPS_SERVEUR)) this.erreur.set(cleErreur(e, CODES_ERREUR_AGENDA));
      },
    });
  }
}
