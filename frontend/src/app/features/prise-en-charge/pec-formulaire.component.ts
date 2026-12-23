import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { merge } from 'rxjs';
import { TranslatePipe } from '@ngx-translate/core';
import { PatientRef } from '../../core/api/agenda.models';
import { cleErreur, problemeDe } from '../../core/api/erreur.util';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { nomPatient } from '../../shared/nom-patient';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { Pec, PecCreation, PecEcriture, PecModification, QUALITES_PEC, QualitePec, dtVersMillimes, millimesVersDt } from '../../core/api/pec.models';
import { PraticiensService, nomPraticien } from '../../core/api/praticiens.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { aujourdhuiCabinet } from '../../core/i18n/dates-cabinet';
import { BureauCnamSelectComponent } from '../../shared/bureau-cnam/bureau-cnam-select.component';
import { appliquerErreursServeur, cleChamp, entier } from '../agenda/erreurs-agenda';
import { CODES_ERREUR_PEC, champsDe } from './erreurs-pec';
import { PecService } from './pec.service';

/** Nom de champ du contrat -> contrôle du formulaire (erreurs du serveur). */
const CONTROLE_DE: Record<string, string> = { tarifCnamMillimes: 'tarif', frequenceParSemaine: 'frequence', referenceOrdonnance: 'reference' };
/** Contrôles figés après la confirmation (bureau, année, n° d'ordre, assuré, qualité, tarif, prescrites) ; responsable aussi (non envoyé). */
const FIGES = ['bureauCnam', 'annee', 'numeroOrdre', 'qualite', 'affiliationRacine', 'affiliationCle', 'nomAssure', 'nbPrescrites', 'tarif', 'responsableId'] as const;

type ValeursFormulaire = {
  bureauCnam: string; annee: number | null; numeroOrdre: number | null; qualite: string; affiliationRacine: string; affiliationCle: string;
  nomAssure: string; nbPrescrites: number | null; tarif: number | null; frequence: number | null; reference: string; responsableId: string;
};

/**
 * Création (route /patients/:id/pec/nouveau, `id` = patient) et modification (route /pec/:id/modifier, mode « modification ») d'une PEC.
 * Pré-saisie depuis la fiche (racine, clé, qualité suggérée pour un assuré principal seulement), tous les champs restent modifiables.
 * Bandeau « consentement non recueilli » non bloquant. Bureau choisi dans la liste de référence (un code inconnu avertit sans bloquer).
 * Tarif saisi en DT, envoyé en millimes. Responsable : sélecteur SEULEMENT s'il y a plusieurs praticiens, jamais imposé en silence.
 * PEC confirmée : seuls fréquence et référence d'ordonnance sont modifiables (le corps envoyé reste complet : PUT = remplacement).
 */
@Component({
  selector: 'app-pec-formulaire',
  imports: [BureauCnamSelectComponent, ErreurMetierComponent, MatButtonModule, MatFormFieldModule, MatInputModule, MatProgressBarModule, ReactiveFormsModule, RouterLink, TranslatePipe],
  template: `
    <h1 data-testid="pec-form-titre">{{ (modification() ? 'pec.formulaire.titreModification' : 'pec.formulaire.titreCreation') | translate }}</h1>
    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="pec-form-chargement" />
    }
    @if (introuvable()) {
      <p role="alert" data-testid="pec-introuvable">{{ 'error.RESSOURCE_INTROUVABLE' | translate }}</p>
    } @else if (erreurChargement(); as cle) {
      <p class="erreur" role="alert" data-testid="pec-form-erreur-chargement">{{ cle | translate }}</p>
    } @else if (pret()) {
      @if (patient(); as p) {
        <p data-testid="pec-form-patient"><strong>{{ nom(p) }}</strong></p>
        @if (!p.consentementRecueilli) {
          <section class="bandeau alerte" data-testid="pec-bandeau-consentement">
            <span>{{ 'pec.consentementNonRecueilli' | translate }}</span>
            <a mat-button [routerLink]="['/patients', p.id]" data-testid="pec-bandeau-consentement-lien">{{ 'pec.ouvrirFiche' | translate }}</a>
          </section>
        }
      }
      @if (figee()) {
        <p class="bandeau attention" role="status" data-testid="pec-figee">{{ 'pec.formulaire.figee' | translate }}</p>
      }
      <form [formGroup]="form" (ngSubmit)="enregistrer()" novalidate>
        <div class="ligne">
          <div class="bureau">
            <app-bureau-cnam-select formControlName="bureauCnam" />
            @if (erreurDe('bureauCnam'); as cle) {
              <p class="erreur" role="alert" data-testid="pec-bureauCnam-erreur">{{ cle | translate }}</p>
            }
          </div>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'pec.formulaire.annee' | translate }}</mat-label>
            <input matInput type="number" inputmode="numeric" min="2000" max="2100" formControlName="annee" data-testid="pec-annee" />
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'pec.formulaire.numeroOrdre' | translate }}</mat-label>
            <input matInput type="number" inputmode="numeric" min="1" formControlName="numeroOrdre" data-testid="pec-numeroOrdre" />
          </mat-form-field>
        </div>
        @for (c of ['annee', 'numeroOrdre']; track c) {
          @if (erreurDe(c); as cle) {
            <p class="erreur" role="alert" [attr.data-testid]="'pec-' + c + '-erreur'">{{ cle | translate }}</p>
          }
        }
        @if (codeEnDouble()) {
          <p class="erreur erreur-code" role="alert" data-testid="pec-code-erreur">{{ 'error.CODE_PEC_DEJA_UTILISE' | translate }}</p>
        }

        <mat-form-field appearance="outline" class="large" subscriptSizing="dynamic">
          <mat-label>{{ 'qualite.libelle' | translate }}</mat-label>
          <select matNativeControl formControlName="qualite" data-testid="pec-qualite">
            <option value="">{{ 'qualite.aucune' | translate }}</option>
            @for (qu of qualites; track qu) {
              <option [value]="qu">{{ 'qualite.' + qu | translate }}</option>
            }
          </select>
        </mat-form-field>

        <div class="ligne">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'pec.formulaire.affiliationRacine' | translate }}</mat-label>
            <input matInput type="text" maxlength="20" dir="ltr" formControlName="affiliationRacine" data-testid="pec-affiliationRacine" />
            <mat-hint>{{ 'pec.formulaire.affiliationAide' | translate }}</mat-hint>
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'pec.formulaire.affiliationCle' | translate }}</mat-label>
            <input matInput type="text" maxlength="10" dir="ltr" formControlName="affiliationCle" data-testid="pec-affiliationCle" />
          </mat-form-field>
        </div>
        <mat-form-field appearance="outline" class="large" subscriptSizing="dynamic">
          <mat-label>{{ 'pec.formulaire.nomAssure' | translate }}</mat-label>
          <input matInput type="text" maxlength="200" formControlName="nomAssure" data-testid="pec-nomAssure" />
        </mat-form-field>

        <div class="ligne">
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'pec.formulaire.nbPrescrites' | translate }}</mat-label>
            <input matInput type="number" inputmode="numeric" min="0" max="200" formControlName="nbPrescrites" data-testid="pec-nbPrescrites" />
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'pec.formulaire.tarif' | translate }}</mat-label>
            <input matInput type="number" inputmode="decimal" min="0" step="0.001" formControlName="tarif" data-testid="pec-tarif" />
          </mat-form-field>
          <mat-form-field appearance="outline" subscriptSizing="dynamic">
            <mat-label>{{ 'pec.formulaire.frequence' | translate }}</mat-label>
            <input matInput type="number" inputmode="numeric" min="1" max="7" formControlName="frequence" data-testid="pec-frequence" />
          </mat-form-field>
        </div>
        @for (c of ['nbPrescrites', 'tarif', 'frequence']; track c) {
          @if (erreurDe(c); as cle) {
            <p class="erreur" role="alert" [attr.data-testid]="'pec-' + c + '-erreur'">{{ cle | translate }}</p>
          }
        }
        <mat-form-field appearance="outline" class="large" subscriptSizing="dynamic">
          <mat-label>{{ 'pec.formulaire.reference' | translate }}</mat-label>
          <input matInput type="text" maxlength="60" formControlName="reference" data-testid="pec-reference" />
        </mat-form-field>

        @if (praticiens.plusieurs()) {
          <mat-form-field appearance="outline" class="large" subscriptSizing="dynamic">
            <mat-label>{{ 'pec.responsable' | translate }}</mat-label>
            <select matNativeControl required formControlName="responsableId" data-testid="pec-responsableId">
              <option value="">{{ 'praticien.choisir' | translate }}</option>
              @for (pr of praticiens.liste(); track pr.id) {
                <option [value]="pr.id">{{ nom(pr) }}</option>
              }
            </select>
          </mat-form-field>
          @if (erreurDe('responsableId'); as cle) {
            <p class="erreur" role="alert" data-testid="pec-responsableId-erreur">{{ cle | translate }}</p>
          }
        }

        @if (erreurForm(); as e) {
          <app-erreur-metier [erreur]="e.erreur" testid="pec-form-erreur" />
          @if (e.champs.length) {
            <section class="bandeau erreur-bandeau" data-testid="pec-form-champs">
              <span>{{ 'pec.figee' | translate }}</span>
              <ul>
                @for (c of e.champs; track c) {
                  <li [attr.data-testid]="'pec-form-champ-' + c">{{ 'pec.champ.' + c | translate }}</li>
                }
              </ul>
            </section>
          }
        }
        <div class="actions">
          <a mat-button [routerLink]="retour()" data-testid="pec-annuler">{{ 'common.annuler' | translate }}</a>
          <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="pec-enregistrer">{{ 'pec.formulaire.enregistrer' | translate }}</button>
        </div>
      </form>
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 50rem; }
    .ligne { display: flex; flex-wrap: wrap; align-items: flex-start; gap: 0.75rem; margin-block-end: 0.75rem; }
    .ligne > * { flex: 1 1 11rem; }
    .large { inline-size: 100%; margin-block-end: 0.75rem; }
    .actions { display: flex; justify-content: flex-end; gap: 0.5rem; }
    .actions button, .actions a { min-block-size: 2.75rem; }
    .erreur { color: var(--mat-sys-error); margin-block: 0 0.5rem; }
    .erreur-code { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-error); font-weight: 600; }
    .bandeau { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; padding: 0.75rem 1rem; margin-block-end: 0.75rem; border-radius: 0.5rem; border-inline-start: 6px solid; }
    .alerte, .erreur-bandeau { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    .attention { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); }
  `,
})
export class PecFormulaireComponent {
  /** Création : identifiant du PATIENT ; modification : identifiant de la PEC (paramètre de route `:id`). */
  readonly id = input.required<string>();
  readonly mode = input<'creation' | 'modification'>('creation');

  private readonly service = inject(PecService);
  private readonly router = inject(Router);
  private readonly cabinet = inject(CabinetStore);
  protected readonly praticiens = inject(PraticiensService);
  protected readonly nom = nomPraticien;
  protected readonly qualites = QUALITES_PEC;

  protected readonly modification = computed(() => this.mode() === 'modification');
  protected readonly patient = signal<PatientRef | null>(null);
  protected readonly pecCourante = signal<Pec | null>(null);
  protected readonly pret = signal(false);
  protected readonly chargement = signal(false);
  protected readonly introuvable = signal(false);
  protected readonly erreurChargement = signal<string | null>(null);
  protected readonly enCours = signal(false);
  /** Le serveur a refusé le code (bureau/année/n° d'ordre) : UN seul message au niveau du code, jusqu'à la prochaine modification de l'un des trois. */
  protected readonly codeEnDouble = signal(false);
  protected readonly erreurForm = signal<{ erreur: ErreurMetier; champs: string[] } | null>(null);
  protected readonly figee = computed(() => this.pecCourante()?.statutCycle === 'CONFIRMEE');
  protected readonly retour = computed(() => (this.modification() ? ['/pec', this.id()] : ['/patients', this.id()]));

  protected readonly form = new FormGroup({
    bureauCnam: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(10)] }),
    annee: new FormControl<number | null>(Number(aujourdhuiCabinet(this.cabinet.fuseau()).slice(0, 4)), [Validators.required, Validators.min(2000), Validators.max(2100), entier]),
    numeroOrdre: new FormControl<number | null>(null, [Validators.required, Validators.min(1), entier]),
    qualite: new FormControl('', { nonNullable: true }),
    affiliationRacine: new FormControl('', { nonNullable: true, validators: Validators.maxLength(20) }),
    affiliationCle: new FormControl('', { nonNullable: true, validators: Validators.maxLength(10) }),
    nomAssure: new FormControl('', { nonNullable: true, validators: Validators.maxLength(200) }),
    nbPrescrites: new FormControl<number | null>(null, [Validators.required, Validators.min(0), Validators.max(200), entier]),
    tarif: new FormControl<number | null>(null, Validators.min(0.001)),
    frequence: new FormControl<number | null>(null, [Validators.min(1), Validators.max(7), entier]),
    reference: new FormControl('', { nonNullable: true, validators: Validators.maxLength(60) }),
    responsableId: new FormControl('', { nonNullable: true }),
  });

  constructor() {
    this.praticiens.charger();
    merge(this.form.controls.bureauCnam.valueChanges, this.form.controls.annee.valueChanges, this.form.controls.numeroOrdre.valueChanges)
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.codeEnDouble.set(false));
    effect(() => {
      this.id();
      this.mode();
      untracked(() => this.charger());
    });
    // Plusieurs praticiens : le responsable est OBLIGATOIRE ; un seul : aucun champ.
    effect(() => {
      const plusieurs = this.praticiens.plusieurs();
      untracked(() => {
        const c = this.form.controls.responsableId;
        if (plusieurs && !this.figee()) c.addValidators(Validators.required);
        else c.removeValidators(Validators.required);
        c.updateValueAndValidity();
      });
    });
  }

  protected erreurDe(nom: string): string | null {
    const c = this.form.get(nom);
    if (!c || !c.touched) return null;
    return cleChamp(c as AbstractControl);
  }

  private charger(): void {
    this.chargement.set(true);
    this.introuvable.set(false);
    this.erreurChargement.set(null);
    const surErreur = (e: unknown) => {
      this.chargement.set(false);
      if (problemeDe(e)?.code === 'RESSOURCE_INTROUVABLE') this.introuvable.set(true);
      else this.erreurChargement.set(cleErreur(e, CODES_ERREUR_PEC));
    };
    if (this.modification()) {
      this.service.lire(this.id()).subscribe({
        next: (p) => {
          this.pecCourante.set(p);
          this.patient.set(p.patient);
          this.form.patchValue({
            bureauCnam: p.bureauCnam, annee: p.annee, numeroOrdre: p.numeroOrdre, qualite: p.qualite ?? '', affiliationRacine: p.affiliationRacine ?? '',
            affiliationCle: p.affiliationCle ?? '', nomAssure: p.nomAssure ?? '', nbPrescrites: p.nbPrescrites, tarif: millimesVersDt(p.tarifCnamMillimes),
            frequence: p.frequenceParSemaine ?? null, reference: p.referenceOrdonnance ?? '', responsableId: p.responsable.id,
          });
          if (p.statutCycle === 'CONFIRMEE') for (const c of FIGES) this.form.controls[c].disable();
          this.chargement.set(false);
          this.pret.set(true);
        },
        error: surErreur,
      });
      return;
    }
    this.service.preSaisie(this.id()).subscribe({
      next: (s) => {
        this.patient.set(s.patient);
        this.form.patchValue({
          affiliationRacine: s.affiliationRacine ?? '', affiliationCle: s.affiliationCle ?? '', qualite: s.qualiteSuggeree ?? '',
          responsableId: s.responsableParDefaut?.id ?? '',
        });
        this.chargement.set(false);
        this.pret.set(true);
      },
      error: surErreur,
    });
  }

  protected enregistrer(): void {
    if (this.enCours()) return;
    this.erreurForm.set(null);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const v = this.form.getRawValue();
    const texte = (s: string): string | null => (s.trim() ? s.trim() : null);
    this.enCours.set(true);
    const surSucces = (p: Pec) => void this.router.navigate(['/pec', p.id]);
    const surErreur = (e: unknown) => this.surErreur(e);

    if (this.modification()) {
      // Remplacement complet (y compris CONFIRMEE : getRawValue inclut les contrôles désactivés) ; null = champ facultatif effacé.
      const body: PecModification = { ...this.corpsComplet(v, texte), version: this.pecCourante()!.version };
      this.service.modifier(this.id(), body).subscribe({ next: surSucces, error: surErreur });
      return;
    }
    const corps = this.corpsComplet(v, texte);
    const body: PecCreation = { ...corps, patientId: this.id(), bureauCnam: corps.bureauCnam!, annee: corps.annee!, numeroOrdre: corps.numeroOrdre!, nbPrescrites: corps.nbPrescrites! };
    this.service.creer(body).subscribe({ next: surSucces, error: surErreur });
  }

  private corpsComplet(v: ValeursFormulaire, texte: (s: string) => string | null): PecEcriture {
    const corps: PecEcriture = {
      bureauCnam: v.bureauCnam.trim(), annee: v.annee!, numeroOrdre: v.numeroOrdre!, qualite: (v.qualite || null) as QualitePec | null,
      affiliationRacine: texte(v.affiliationRacine), affiliationCle: texte(v.affiliationCle), nomAssure: texte(v.nomAssure), nbPrescrites: v.nbPrescrites!,
      tarifCnamMillimes: v.tarif === null ? null : dtVersMillimes(v.tarif), frequenceParSemaine: v.frequence, referenceOrdonnance: texte(v.reference),
    };
    if (this.praticiens.plusieurs() && v.responsableId) corps.responsableId = v.responsableId;
    return corps;
  }

  private surErreur(e: unknown): void {
    this.enCours.set(false);
    const code = problemeDe(e)?.code;
    if (code === 'CODE_PEC_DEJA_UTILISE') {
      this.codeEnDouble.set(true);
      for (const c of ['bureauCnam', 'annee', 'numeroOrdre'] as const) {
        this.form.controls[c].markAsTouched();
      }
      return;
    }
    if (appliquerErreursServeur(e, this.form, CONTROLE_DE)) return;
    this.erreurForm.set({ erreur: erreurMetierDe(e, { raisons: { VERSION_CONFLICT: 'PEC' } }), champs: champsDe(e) });
  }
}
