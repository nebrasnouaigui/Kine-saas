import { Component, ElementRef, effect, inject, input, signal, untracked } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur, problemeDe } from '../../core/api/erreur.util';
import {
  Patient, PatientEcriture, TYPES_ASSURE, TYPES_PIECE, TypeAssure, TypePiece,
} from '../../core/api/patient.models';
import { DoublonDialogComponent, DoublonDialogData, DoublonDialogResultat } from './doublon-dialog.component';
import { CODES_ERREUR_PATIENT, PatientsService, doublonDe } from './patients.service';

/** Codes de champ que le formulaire sait traduire (validation.<code>) ; tout autre code retombe sur INVALID. */
const CODES_CHAMP_TRADUITS = ['REQUIRED', 'INVALID_LENGTH', 'INVALID_FORMAT', 'OUT_OF_RANGE', 'INVALID', 'DATE_FUTURE'];

const aujourdhui = (): string => {
  const d = new Date();
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
};

/** Date de naissance non future (le serveur garde la règle ; ici seulement le confort de saisie). */
const dateNonFuture = (c: AbstractControl<string>): ValidationErrors | null =>
  c.value && c.value > aujourdhui() ? { dateFuture: true } : null;

/** Type de pièce et numéro vont ensemble : l'un sans l'autre est refusé (REQUIRED sur le champ manquant, S2-12). */
const numeroRequisSiType = (c: AbstractControl<string>): ValidationErrors | null =>
  c.parent?.get('typePiece')?.value && !c.value?.trim() ? { required: true } : null;
const typeRequisSiNumero = (c: AbstractControl<string>): ValidationErrors | null =>
  c.parent?.get('numeroPiece')?.value?.trim() && !c.value ? { required: true } : null;

type ChampFormulaire =
  | 'nom' | 'prenom' | 'dateNaissance' | 'telephone' | 'adresse' | 'typePiece' | 'numeroPiece'
  | 'medecinPrescripteur' | 'pathologie' | 'numeroAffiliation' | 'typeAssure';
const CHAMPS_CNAM: ChampFormulaire[] = ['numeroAffiliation', 'typeAssure'];

/**
 * Création (`/patients/nouveau`) et modification (`/patients/:id/modifier`). Seuls nom, prénom et téléphone sont obligatoires ;
 * pièce, prescripteur ou pathologie, affiliation et type d'assuré sont facultatifs. Le bloc CNAM est replié et ne produit
 * jamais d'avertissement quand il est vide (S2-11). La complétude de la fiche est signalée par le serveur (champsManquants).
 */
@Component({
  selector: 'app-patient-formulaire',
  imports: [
    ReactiveFormsModule, MatButtonModule, MatExpansionModule, MatFormFieldModule, MatInputModule, MatProgressBarModule,
    RouterLink, TranslatePipe,
  ],
  template: `
    <h1 data-testid="formulaire-titre">{{ (id() ? 'patient.formulaire.titreModification' : 'patient.formulaire.titreCreation') | translate }}</h1>

    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="formulaire-chargement" />
    }
    @if (introuvable()) {
      <p role="alert" data-testid="patient-introuvable">{{ 'error.RESSOURCE_INTROUVABLE' | translate }}</p>
      <a mat-button routerLink="/patients">{{ 'patient.retourListe' | translate }}</a>
    } @else if (erreurChargement(); as cle) {
      <p class="erreur" role="alert" data-testid="formulaire-erreur-chargement">{{ cle | translate }}</p>
      <a mat-button routerLink="/patients">{{ 'patient.retourListe' | translate }}</a>
    } @else {
      <form [formGroup]="form" (ngSubmit)="valider()" novalidate data-testid="patient-form" [attr.aria-busy]="enCours()">
        <fieldset>
          <legend>{{ 'patient.bloc.identite' | translate }}</legend>
          <div class="grille">
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.nom' | translate }}</mat-label>
              <input matInput formControlName="nom" maxlength="100" autocomplete="off" required data-testid="patient-nom" />
              @if (erreurDe('nom'); as cle) { <mat-error data-testid="erreur-nom">{{ cle | translate }}</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.prenom' | translate }}</mat-label>
              <input matInput formControlName="prenom" maxlength="100" autocomplete="off" required data-testid="patient-prenom" />
              @if (erreurDe('prenom'); as cle) { <mat-error data-testid="erreur-prenom">{{ cle | translate }}</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.dateNaissance' | translate }}</mat-label>
              <input matInput type="date" formControlName="dateNaissance" [max]="max" data-testid="patient-dateNaissance" />
              @if (erreurDe('dateNaissance'); as cle) { <mat-error data-testid="erreur-dateNaissance">{{ cle | translate }}</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.telephone' | translate }}</mat-label>
              <input matInput type="tel" dir="ltr" formControlName="telephone" maxlength="30" autocomplete="off" required data-testid="patient-telephone" />
              @if (erreurDe('telephone'); as cle) { <mat-error data-testid="erreur-telephone">{{ cle | translate }}</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline" class="large">
              <mat-label>{{ 'patient.adresse' | translate }}</mat-label>
              <input matInput formControlName="adresse" maxlength="300" autocomplete="off" data-testid="patient-adresse" />
              @if (erreurDe('adresse'); as cle) { <mat-error data-testid="erreur-adresse">{{ cle | translate }}</mat-error> }
            </mat-form-field>
          </div>
        </fieldset>

        <fieldset>
          <legend>{{ 'patient.bloc.piece' | translate }}</legend>
          <div class="grille">
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.typePiece.label' | translate }}</mat-label>
              <select matNativeControl formControlName="typePiece" data-testid="patient-typePiece">
                <option value="">{{ 'patient.typePiece.aucune' | translate }}</option>
                @for (t of typesPiece; track t) {
                  <option [value]="t">{{ 'patient.typePiece.' + t | translate }}</option>
                }
              </select>
              @if (erreurDe('typePiece'); as cle) { <mat-error data-testid="erreur-typePiece">{{ cle | translate }}</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.numeroPiece' | translate }}</mat-label>
              <input matInput formControlName="numeroPiece" maxlength="20" autocomplete="off" data-testid="patient-numeroPiece" />
              @if (erreurDe('numeroPiece'); as cle) { <mat-error data-testid="erreur-numeroPiece">{{ cle | translate }}</mat-error> }
            </mat-form-field>
          </div>
        </fieldset>

        <fieldset>
          <legend>{{ 'patient.bloc.clinique' | translate }}</legend>
          <div class="grille">
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.medecinPrescripteur' | translate }}</mat-label>
              <input matInput formControlName="medecinPrescripteur" maxlength="200" autocomplete="off" data-testid="patient-medecinPrescripteur" />
              @if (erreurDe('medecinPrescripteur'); as cle) { <mat-error data-testid="erreur-medecinPrescripteur">{{ cle | translate }}</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.pathologie' | translate }}</mat-label>
              <input matInput formControlName="pathologie" maxlength="500" autocomplete="off" data-testid="patient-pathologie" />
              @if (erreurDe('pathologie'); as cle) { <mat-error data-testid="erreur-pathologie">{{ cle | translate }}</mat-error> }
            </mat-form-field>
          </div>
        </fieldset>

        <mat-expansion-panel [(expanded)]="cnamOuvert" data-testid="bloc-cnam">
          <mat-expansion-panel-header data-testid="bloc-cnam-titre">
            <mat-panel-title>{{ 'patient.bloc.cnam' | translate }}</mat-panel-title>
          </mat-expansion-panel-header>
          <div class="grille">
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.affiliationParDefaut' | translate }}</mat-label>
              <input matInput formControlName="numeroAffiliation" maxlength="30" autocomplete="off" data-testid="patient-numeroAffiliation" />
              @if (erreurDe('numeroAffiliation'); as cle) { <mat-error data-testid="erreur-numeroAffiliation">{{ cle | translate }}</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'patient.typeAssure.label' | translate }}</mat-label>
              <select matNativeControl formControlName="typeAssure" data-testid="patient-typeAssure">
                <option value="">{{ 'patient.typeAssure.aucun' | translate }}</option>
                @for (t of typesAssure; track t) {
                  <option [value]="t">{{ 'patient.typeAssure.' + t | translate }}</option>
                }
              </select>
              @if (erreurDe('typeAssure'); as cle) { <mat-error data-testid="erreur-typeAssure">{{ cle | translate }}</mat-error> }
            </mat-form-field>
          </div>
        </mat-expansion-panel>

        <div aria-live="assertive">
          @if (erreur(); as cle) {
            <p class="erreur" role="alert" data-testid="formulaire-erreur">{{ cle | translate }}</p>
          }
          @if (conflitVersion()) {
            <p class="erreur" role="alert" data-testid="formulaire-conflit">
              {{ 'error.VERSION_CONFLICT' | translate }}
              <button mat-stroked-button type="button" (click)="recharger()" data-testid="formulaire-recharger">{{ 'patient.formulaire.recharger' | translate }}</button>
            </p>
          }
          @for (e of erreursHorsChamp(); track $index) {
            <p class="erreur" role="alert" data-testid="formulaire-erreur-champ">{{ e.field }} : {{ 'validation.' + e.code | translate }}</p>
          }
        </div>

        <div class="actions">
          <a mat-button [routerLink]="id() ? ['/patients', id()] : ['/patients']" data-testid="formulaire-annuler">{{ 'common.annuler' | translate }}</a>
          <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="formulaire-submit">{{ 'common.enregistrer' | translate }}</button>
        </div>
      </form>
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 60rem; }
    fieldset { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; margin-block-end: 1rem; padding-inline: 1rem; }
    legend { font-weight: 600; padding-inline: 0.5rem; }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(15rem, 1fr)); column-gap: 1rem; }
    .grille .large { grid-column: 1 / -1; }
    mat-expansion-panel { margin-block-end: 1rem; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.75rem; justify-content: flex-end; }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class PatientFormulaireComponent {
  /** Paramètre de route `:id` (withComponentInputBinding) ; absent en création. */
  readonly id = input<string>();

  private readonly service = inject(PatientsService);
  private readonly router = inject(Router);
  private readonly dialog = inject(MatDialog);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly fb = inject(FormBuilder).nonNullable;

  protected readonly typesPiece = TYPES_PIECE;
  protected readonly typesAssure = TYPES_ASSURE;
  protected readonly max = aujourdhui();
  protected readonly chargement = signal(false);
  protected readonly introuvable = signal(false);
  protected readonly erreurChargement = signal<string | null>(null);
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly conflitVersion = signal(false);
  protected readonly erreursHorsChamp = signal<{ field: string; code: string }[]>([]);
  protected readonly cnamOuvert = signal(false);
  private version = 0;

  protected readonly form = this.fb.group({
    nom: ['', [Validators.required, Validators.maxLength(100)]],
    prenom: ['', [Validators.required, Validators.maxLength(100)]],
    dateNaissance: ['', dateNonFuture],
    telephone: ['', [Validators.required, Validators.maxLength(30)]],
    adresse: ['', Validators.maxLength(300)],
    typePiece: ['' as TypePiece | '', typeRequisSiNumero],
    numeroPiece: ['', [numeroRequisSiType, Validators.minLength(5), Validators.maxLength(20)]],
    medecinPrescripteur: ['', Validators.maxLength(200)],
    pathologie: ['', Validators.maxLength(500)],
    numeroAffiliation: ['', Validators.maxLength(30)],
    typeAssure: ['' as TypeAssure | ''],
  });

  constructor() {
    const c = this.form.controls;
    // Revalide l'autre champ de la paire pièce/numéro, sans réémettre (évite une boucle).
    c.typePiece.valueChanges.subscribe(() => c.numeroPiece.updateValueAndValidity({ emitEvent: false }));
    c.numeroPiece.valueChanges.subscribe(() => c.typePiece.updateValueAndValidity({ emitEvent: false }));
    effect(() => {
      const id = this.id();
      untracked(() => (id ? this.charger(id) : undefined));
    });
  }

  /** Clé i18n de l'erreur affichée sous un champ, ou null. */
  protected erreurDe(nom: ChampFormulaire): string | null {
    const ctrl = this.form.controls[nom];
    if (!ctrl.touched || !ctrl.errors) return null;
    const e = ctrl.errors;
    if (e['serveur']) return `validation.${e['serveur'] as string}`;
    if (e['required']) return 'validation.REQUIRED';
    if (e['minlength'] || e['maxlength']) return 'validation.INVALID_LENGTH';
    if (e['dateFuture']) return 'validation.DATE_FUTURE';
    return 'validation.INVALID';
  }

  protected recharger(): void {
    const id = this.id();
    if (id) this.charger(id);
  }

  protected valider(confirmerDoublon = false): void {
    if (this.enCours()) return;
    this.erreur.set(null);
    this.conflitVersion.set(false);
    this.erreursHorsChamp.set([]);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.ouvrirCnamSiErreur();
      this.hote.nativeElement.querySelector<HTMLElement>('.ng-invalid[formControlName]')?.focus();
      return;
    }
    this.enCours.set(true);
    const body = this.versBody();
    const id = this.id();
    const appel = id
      ? this.service.modifier(id, { ...body, version: this.version }, confirmerDoublon)
      : this.service.creer(body, confirmerDoublon);
    appel.subscribe({
      next: (p) => void this.router.navigate(['/patients', p.id]),
      error: (err: unknown) => {
        this.enCours.set(false);
        this.surErreur(err);
      },
    });
  }

  private surErreur(err: unknown): void {
    const doublon = doublonDe(err);
    if (doublon) {
      const data: DoublonDialogData = { probleme: doublon, mode: this.id() ? 'modification' : 'creation' };
      this.dialog.open<DoublonDialogComponent, DoublonDialogData, DoublonDialogResultat>(DoublonDialogComponent, { data })
        .afterClosed().subscribe((r) => {
          if (r?.action === 'ouvrir') void this.router.navigate(['/patients', r.id]);
          else if (r?.action === 'confirmer') this.valider(true);
        });
      return;
    }
    const p = problemeDe(err);
    if (p?.code === 'VERSION_CONFLICT') {
      this.conflitVersion.set(true);
    } else if (p?.code === 'VALIDATION_ERROR' && p.errors?.length) {
      this.appliquerErreursServeur(p.errors);
    } else {
      this.erreur.set(cleErreur(err, CODES_ERREUR_PATIENT));
    }
  }

  /** Erreurs par champ renvoyées par le serveur : posées sur le contrôle (effacées dès que l'utilisateur modifie le champ). */
  private appliquerErreursServeur(erreurs: { field: string; code: string }[]): void {
    const hors: { field: string; code: string }[] = [];
    for (const e of erreurs) {
      const ctrl = (this.form.controls as Record<string, AbstractControl | undefined>)[e.field];
      const code = CODES_CHAMP_TRADUITS.includes(e.code) ? e.code : 'INVALID';
      if (ctrl) {
        ctrl.setErrors({ serveur: code });
        ctrl.markAsTouched();
      } else {
        hors.push({ field: e.field, code });
      }
    }
    this.erreursHorsChamp.set(hors);
    this.ouvrirCnamSiErreur();
    this.hote.nativeElement.querySelector<HTMLElement>('.ng-invalid[formControlName]')?.focus();
  }

  private ouvrirCnamSiErreur(): void {
    if (CHAMPS_CNAM.some((n) => this.form.controls[n].invalid)) this.cnamOuvert.set(true);
  }

  private charger(id: string): void {
    this.chargement.set(true);
    this.introuvable.set(false);
    this.erreurChargement.set(null);
    this.conflitVersion.set(false);
    this.service.lire(id).subscribe({
      next: (p) => {
        this.remplir(p);
        this.chargement.set(false);
      },
      error: (e: unknown) => {
        this.chargement.set(false);
        if (problemeDe(e)?.code === 'RESSOURCE_INTROUVABLE') this.introuvable.set(true);
        else this.erreurChargement.set(cleErreur(e, CODES_ERREUR_PATIENT));
      },
    });
  }

  private remplir(p: Patient): void {
    this.version = p.version;
    this.form.reset({
      nom: p.nom, prenom: p.prenom, dateNaissance: p.dateNaissance ?? '', telephone: p.telephone, adresse: p.adresse ?? '',
      typePiece: p.typePiece ?? '', numeroPiece: p.numeroPiece ?? '', medecinPrescripteur: p.medecinPrescripteur ?? '',
      pathologie: p.pathologie ?? '', numeroAffiliation: p.numeroAffiliation ?? '', typeAssure: p.typeAssure ?? '',
    });
    // Le bloc CNAM reste replié sauf s'il contient déjà une valeur.
    this.cnamOuvert.set(!!p.numeroAffiliation || !!p.typeAssure);
  }

  private versBody(): PatientEcriture {
    const v = this.form.getRawValue();
    const texte = (s: string): string | null => (s.trim() === '' ? null : s.trim());
    return {
      nom: v.nom.trim(),
      prenom: v.prenom.trim(),
      dateNaissance: texte(v.dateNaissance),
      telephone: v.telephone.trim(),
      adresse: texte(v.adresse),
      typePiece: v.typePiece || null,
      numeroPiece: texte(v.numeroPiece),
      numeroAffiliation: texte(v.numeroAffiliation),
      typeAssure: v.typeAssure || null,
      pathologie: texte(v.pathologie),
      medecinPrescripteur: texte(v.medecinPrescripteur),
    };
  }
}
