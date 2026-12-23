import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import {
  DUREE_MAX, DUREE_MIN, JOURS_SEMAINE, JourSemaine, NOMBRE_MAX, NOMBRE_MIN, Occurrence, SerieCreee, SerieRequest, SimulationSerie, SurConflit,
} from '../../core/api/agenda.models';
import { problemeDe } from '../../core/api/erreur.util';
import { nomPatient } from '../../shared/nom-patient';
import { erreurMetierDe, ErreurMetier } from '../../core/erreurs/erreur-metier';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { PatientResume } from '../../core/api/patient.models';
import { PraticiensService, nomPraticien } from '../../core/api/praticiens.service';
import { AuthService } from '../../core/auth/auth.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { aujourdhuiCabinet, formaterHeure, formaterJourLong, jourDe, nomJourSemaine } from '../../core/i18n/dates-cabinet';
import { I18nService } from '../../core/i18n/i18n.service';
import { PatientsStore } from '../patients/patients.store';
import { PecService } from '../prise-en-charge/pec.service';
import { PecResume, pecVerrouillee } from '../../core/api/pec.models';
import { AgendaService, conflitsDe } from './agenda.service';
import { appliquerErreursServeur, cleChamp, entier } from './erreurs-agenda';

export interface SerieDialogData {
  /** Patient déjà choisi (ouverture depuis la fiche patient) : l'étape de recherche est sautée. */
  patient?: PatientResume;
}

/** Nombre de séances proposé par défaut (série type de rééducation : 10 séances). */
export const NOMBRE_DEFAUT = 10;

/**
 * Nouvelle série de séances (S3-1, S3-2, S3-11, S3-12, S3-16, S3b-2 jours fériés). Deux étapes : saisie, puis simulation (POST /series/simulation,
 * rien n'est écrit) avec les conflits en évidence. Rien n'est créé avant « Créer » (POST /series). Conflits : « Ajuster » ou
 * « Créer en sautant les conflits » (surConflit SAUTER). Résultat : la série créée ; fermeture sans valeur = annulation.
 * La durée est PRÉREMPLIE avec la durée par défaut du cabinet et reste modifiable (envoyée explicitement).
 */
@Component({
  selector: 'app-serie-dialog',
  providers: [PatientsStore],
  imports: [ComptagePipe, ErreurMetierComponent, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatProgressBarModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="serie-titre">{{ 'serie.titre' | translate }}</h2>
    <mat-dialog-content>
      @if (enCours()) {
        <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="serie-chargement" />
      }
      @if (phase() === 'saisie') {
        <section [formGroup]="form" data-testid="serie-saisie">
          <!-- Patient -->
          @if (patient(); as p) {
            <p class="patient" data-testid="serie-patient-choisi">
              <strong>{{ nomAffiche(p) }}</strong>
              <button mat-button type="button" (click)="changerPatient()" data-testid="serie-patient-changer">{{ 'serie.patient.changer' | translate }}</button>
            </p>
          } @else {
            <mat-form-field appearance="outline" class="large">
              <mat-label>{{ 'serie.patient.recherche' | translate }}</mat-label>
              <input matInput type="search" autocomplete="off" maxlength="100" [value]="patients.q()"
                (input)="patients.rechercher($any($event.target).value)" data-testid="serie-patient-recherche" />
            </mat-form-field>
            @if (patients.q().trim()) {
              <ul class="resultats" role="listbox" [attr.aria-label]="'serie.patient.label' | translate" data-testid="serie-patient-resultats">
                @for (r of patients.resultats(); track r.id) {
                  <li>
                    <button type="button" class="option" role="option" (click)="choisirPatient(r)" [attr.data-testid]="'serie-patient-option-' + r.id">
                      {{ nomAffiche(r) }}
                    </button>
                  </li>
                }
              </ul>
              @if (patients.charge() && !patients.chargement() && patients.resultats().length === 0) {
                <p data-testid="serie-patient-aucun">{{ 'patients.aucunResultat' | translate }}</p>
              }
            }
            @if (soumis() && !patient()) {
              <p class="erreur" role="alert" data-testid="serie-patient-erreur">{{ 'validation.REQUIRED' | translate }}</p>
            }
          }

          <div class="ligne">
            <mat-form-field subscriptSizing="dynamic" appearance="outline">
              <mat-label>{{ 'serie.nombre' | translate }}</mat-label>
              <input matInput type="number" inputmode="numeric" formControlName="nombre" [attr.min]="nombreMin" [attr.max]="nombreMax" data-testid="serie-nombre" />
              <mat-hint>{{ 'serie.nombreAide' | translate: { min: nombreMin, max: nombreMax } }}</mat-hint>
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'serie.heure' | translate }}</mat-label>
              <input matInput type="time" formControlName="heureDebut" data-testid="serie-heure" />
            </mat-form-field>
            <mat-form-field subscriptSizing="dynamic" appearance="outline">
              <mat-label>{{ 'serie.duree' | translate }}</mat-label>
              <input matInput type="number" inputmode="numeric" formControlName="dureeMinutes" [attr.min]="dureeMin" [attr.max]="dureeMax" data-testid="serie-duree" />
              <mat-hint data-testid="serie-duree-aide">{{ 'serie.dureeAide' | translate: { n: cabinet.dureeSeanceDefautMinutes() } }}</mat-hint>
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>{{ 'serie.date' | translate }}</mat-label>
              <input matInput type="date" formControlName="dateDebut" data-testid="serie-date" />
            </mat-form-field>
          </div>
          @for (c of champsErreur; track c) {
            @if (form.controls[c].touched && cleChamp(form.controls[c]); as cle) {
              <p class="erreur" role="alert" [attr.data-testid]="'serie-' + c + '-erreur'">{{ cle | translate }}</p>
            }
          }

          <fieldset class="jours">
            <legend>{{ 'serie.jours' | translate }}</legend>
            @for (j of joursSemaine; track j; let i = $index) {
              <label class="jour" [class.coche]="jours().has(j)">
                <input type="checkbox" [checked]="jours().has(j)" (change)="basculerJour(j)" [attr.data-testid]="'serie-jour-' + j" />
                {{ nomJour(i) }}
              </label>
            }
          </fieldset>
          @if (soumis() && jours().size === 0) {
            <p class="erreur" role="alert" data-testid="serie-jours-erreur">{{ 'validation.REQUIRED' | translate }}</p>
          }

          <label class="feries" data-testid="serie-sauter-feries-libelle">
            <input type="checkbox" [checked]="sauterFeries()" (change)="sauterFeries.set(!sauterFeries())" data-testid="serie-sauter-feries" />
            <span>
              {{ 'serie.sauterJoursFeries' | translate }}
              <small class="aide">{{ 'serie.sauterJoursFeriesAide' | translate }}</small>
            </span>
          </label>

          @if (pecsProposees().length > 0) {
            <mat-form-field appearance="outline" class="large">
              <mat-label>{{ 'serie.pec' | translate }}</mat-label>
              <select matNativeControl formControlName="pecId" data-testid="serie-pec">
                <option value="">{{ 'serie.pecAucune' | translate }}</option>
                @for (p of pecsProposees(); track p.id) {
                  <option [value]="p.id">{{ p.code }}</option>
                }
              </select>
            </mat-form-field>
          }

          @if (praticiens.plusieurs()) {
            <mat-form-field appearance="outline">
              <mat-label>{{ 'praticien.label' | translate }}</mat-label>
              <select matNativeControl required formControlName="praticienId" data-testid="serie-praticien">
                <option value="" data-testid="serie-praticien-vide">{{ 'praticien.choisir' | translate }}</option>
                @for (p of praticiens.liste(); track p.id) {
                  <option [value]="p.id">{{ nom(p) }}</option>
                }
              </select>
            </mat-form-field>
            @if (form.controls.praticienId.touched && cleChamp(form.controls.praticienId); as cle) {
              <p class="erreur" role="alert" data-testid="serie-praticienId-erreur">{{ cle | translate }}</p>
            }
          }
        </section>
      } @else {
        @if (simulation(); as s) {
          <section data-testid="serie-simulation">
            <p data-testid="serie-resume">{{ ('serie.resume' | comptage: s.occurrences.length) | translate: { nombre: s.occurrences.length, duree: s.dureeMinutes } }}</p>
            @if (patient(); as p) {
              <p>{{ nomAffiche(p) }}@if (s.praticien && praticiens.plusieurs()) { : {{ nom(s.praticien) }} }</p>
            }
            @if (nombreConflits() > 0) {
              <p class="alerte" role="alert" data-testid="serie-nombre-conflits">{{ ('serie.nombreConflits' | comptage: nombreConflits()) | translate: { n: nombreConflits() } }}</p>
            } @else {
              <p class="ok" data-testid="serie-aucun-conflit">{{ 'serie.aucunConflit' | translate }}</p>
            }
            @if (s.joursFeriesSautes.length > 0) {
              <div class="feries-sautes" data-testid="serie-feries-sautes">
                <p>{{ 'serie.joursFeriesSautes' | translate }}</p>
                <ul>
                  @for (f of s.joursFeriesSautes; track f.jour) {
                    <li [attr.data-testid]="'serie-ferie-saute-' + f.jour">{{ jourFerieLibelle(f.jour) }} : {{ f.libelle }}</li>
                  }
                </ul>
              </div>
            }
            <div class="defile">
              <table [attr.aria-label]="'serie.titre' | translate" data-testid="serie-occurrences">
                <thead>
                  <tr>
                    <th scope="col">{{ 'serie.col.date' | translate }}</th>
                    <th scope="col">{{ 'serie.col.heure' | translate }}</th>
                    <th scope="col">{{ 'serie.col.etat' | translate }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (o of s.occurrences; track o.debut; let i = $index) {
                    <tr [class.conflit]="o.conflit" [attr.data-testid]="'serie-occurrence-' + i">
                      <td>{{ jourLibelle(o) }}</td>
                      <td>{{ plage(o) }}</td>
                      <td>
                        @if (o.conflit) {
                          <span class="pastille conflit-pastille" [attr.data-testid]="'serie-conflit-' + i">{{ 'serie.conflit' | translate }}</span>
                        } @else {
                          <span class="pastille libre-pastille" [attr.data-testid]="'serie-libre-' + i">{{ 'serie.libre' | translate }}</span>
                        }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </section>
        }
      }
      @if (erreur(); as cle) {
        <p class="erreur" role="alert" data-testid="serie-erreur">{{ cle | translate }}</p>
      }
      @if (erreurMetier(); as e) {
        <app-erreur-metier [erreur]="e" testid="serie-erreur" />
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" mat-dialog-close data-testid="serie-annuler">{{ 'common.annuler' | translate }}</button>
      @if (phase() === 'saisie') {
        <button mat-flat-button type="button" [disabled]="enCours()" (click)="verifier()" data-testid="serie-verifier">{{ 'serie.verifier' | translate }}</button>
      } @else {
        <button mat-button type="button" [disabled]="enCours()" (click)="ajuster()" data-testid="serie-ajuster">{{ 'serie.ajuster' | translate }}</button>
        @if (nombreConflits() === 0) {
          <button mat-flat-button type="button" [disabled]="enCours()" (click)="creer('REFUSER')" data-testid="serie-creer">{{ 'serie.creer' | translate }}</button>
        } @else {
          <button mat-flat-button type="button" [disabled]="enCours() || toutEnConflit()" (click)="creer('SAUTER')" data-testid="serie-creer-sauter">
            {{ 'serie.creerSauter' | translate }}
          </button>
        }
      }
    </mat-dialog-actions>
  `,
  styles: `
    .large { inline-size: 100%; }
    .patient { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }
    .resultats { list-style: none; margin: 0 0 1rem; padding: 0; max-block-size: 12rem; overflow-y: auto; border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; }
    .option { inline-size: 100%; min-block-size: 2.75rem; padding-inline: 0.75rem; text-align: start; background: none; border: 0; cursor: pointer; font: inherit; color: inherit; }
    .option:hover, .option:focus-visible { background: var(--mat-sys-surface-container-high); }
    .ligne { display: flex; flex-wrap: wrap; gap: 0.75rem; }
    .ligne mat-form-field { flex: 1 1 9rem; }
    .jours { display: flex; flex-wrap: wrap; gap: 0.5rem; border: 0; padding: 0; margin: 0.5rem 0 1rem; }
    .jours legend { margin-block-end: 0.5rem; font-weight: 600; }
    .jour { display: inline-flex; align-items: center; gap: 0.4rem; min-block-size: 2.75rem; padding-inline: 0.9rem; border: 1px solid var(--mat-sys-outline); border-radius: 1.5rem; cursor: pointer; }
    .jour.coche { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); font-weight: 600; }
    .defile { overflow-x: auto; max-block-size: 18rem; overflow-y: auto; }
    table { inline-size: 100%; border-collapse: collapse; }
    th, td { padding: 0.4rem 0.6rem; text-align: start; border-block-end: 1px solid var(--mat-sys-outline-variant); }
    tr.conflit { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); font-weight: 700; }
    .pastille { display: inline-block; padding: 0.1rem 0.6rem; border-radius: 1rem; font-size: 0.85rem; }
    .conflit-pastille { background: var(--mat-sys-error); color: var(--mat-sys-on-error); }
    .libre-pastille { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); }
    .feries { display: flex; align-items: flex-start; gap: 0.6rem; min-block-size: 2.75rem; margin-block-end: 1rem; cursor: pointer; }
    .feries input { inline-size: 1.4rem; block-size: 1.4rem; margin-block-start: 0.2rem; }
    .feries .aide { display: block; opacity: 0.75; }
    .feries-sautes { padding: 0.25rem 0.75rem; margin-block-end: 0.75rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); }
    .feries-sautes p { margin-block: 0.25rem; font-weight: 600; }
    .feries-sautes ul { margin-block: 0.25rem; padding-inline-start: 1.25rem; }
    .alerte, .erreur { color: var(--mat-sys-error); font-weight: 600; }
  `,
})
export class SerieDialogComponent {
  protected readonly data = inject<SerieDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<SerieDialogComponent, SerieCreee>>(MatDialogRef);
  private readonly service = inject(AgendaService);
  private readonly auth = inject(AuthService);
  private readonly i18n = inject(I18nService);
  protected readonly cabinet = inject(CabinetStore);
  protected readonly praticiens = inject(PraticiensService);
  protected readonly patients = inject(PatientsStore);
  protected readonly nom = nomPraticien;
  protected readonly cleChamp = cleChamp;
  protected readonly joursSemaine = JOURS_SEMAINE;
  protected readonly nombreMin = NOMBRE_MIN;
  protected readonly nombreMax = NOMBRE_MAX;
  protected readonly dureeMin = DUREE_MIN;
  protected readonly dureeMax = DUREE_MAX;
  protected readonly champsErreur = ['nombre', 'heureDebut', 'dureeMinutes', 'dateDebut'] as const;

  protected readonly patient = signal<PatientResume | null>(this.data.patient ?? null);
  private readonly pecService = inject(PecService);
  private readonly pecsPatient = signal<PecResume[]>([]);
  /** PEC du patient choisi qui acceptent encore des séances (déposées et remboursées exclues). Aucune n'est choisie d'office. */
  protected readonly pecsProposees = computed(() => this.pecsPatient().filter((p) => !pecVerrouillee(p.statutCycle)));
  protected readonly jours = signal<ReadonlySet<JourSemaine>>(new Set());
  /** S3b-2 : saute les jours fériés du cabinet (défaut vrai) ; envoyé seulement s'il est décoché (absent = vrai côté serveur). */
  protected readonly sauterFeries = signal(true);
  protected readonly phase = signal<'saisie' | 'simulation'>('saisie');
  protected readonly simulation = signal<SimulationSerie | null>(null);
  protected readonly soumis = signal(false);
  protected readonly enCours = signal(false);
  /** Message de texte simple (TROP_DE_JOURS_FERIES : conseil sur la saisie, pas un déblocage). Les erreurs du catalogue passent par `erreurMetier`. */
  protected readonly erreur = signal<string | null>(null);
  protected readonly erreurMetier = signal<ErreurMetier | null>(null);
  protected readonly nombreConflits = computed(() => this.simulation()?.occurrences.filter((o) => o.conflit).length ?? 0);
  protected readonly toutEnConflit = computed(() => {
    const o = this.simulation()?.occurrences ?? [];
    return o.length > 0 && o.every((x) => x.conflit);
  });

  protected readonly form = new FormGroup({
    nombre: new FormControl<number | null>(NOMBRE_DEFAUT, [Validators.required, Validators.min(NOMBRE_MIN), Validators.max(NOMBRE_MAX), entier]),
    heureDebut: new FormControl('09:00', { nonNullable: true, validators: [Validators.required, Validators.pattern(/^([01]\d|2[0-3]):[0-5]\d$/)] }),
    // Préremplie avec la durée par défaut du cabinet ; modifiable (S3-11, S3-12).
    dureeMinutes: new FormControl<number | null>(this.cabinet.dureeSeanceDefautMinutes(), [Validators.required, Validators.min(DUREE_MIN), Validators.max(DUREE_MAX), entier]),
    dateDebut: new FormControl(aujourdhuiCabinet(this.cabinet.fuseau()), { nonNullable: true, validators: Validators.required }),
    praticienId: new FormControl('', { nonNullable: true }),
    pecId: new FormControl('', { nonNullable: true }),
  });

  constructor() {
    this.cabinet.charger();
    this.praticiens.charger();
    // PEC du patient (S4) : liste facultative, chargée pour le patient courant (lecture PEC requise).
    effect(() => {
      const p = this.patient();
      untracked(() => {
        this.pecsPatient.set([]);
        this.form.controls.pecId.setValue('');
        if (p && this.auth.a('PRISE_EN_CHARGE_LIRE')) this.pecService.lister(p.id).subscribe({ next: (l) => this.pecsPatient.set(l), error: () => undefined });
      });
    });
    effect(() => {
      const liste = this.praticiens.liste();
      untracked(() => this.choisirPraticienParDefaut(liste));
    });
    // Durée par défaut du cabinet chargée en retard : mise à jour tant que l'utilisateur n'a pas touché au champ (S3-11).
    effect(() => {
      const defaut = this.cabinet.dureeSeanceDefautMinutes();
      untracked(() => {
        const c = this.form.controls.dureeMinutes;
        if (c.pristine) c.setValue(defaut);
      });
    });
  }

  protected nomJour(i: number): string {
    return nomJourSemaine(i, this.i18n.langue());
  }

  protected basculerJour(j: JourSemaine): void {
    const s = new Set(this.jours());
    if (!s.delete(j)) s.add(j);
    this.jours.set(s);
  }

  protected choisirPatient(p: PatientResume): void {
    this.patient.set(p);
  }

  protected changerPatient(): void {
    this.patient.set(null);
  }

  protected jourLibelle(o: Occurrence): string {
    return formaterJourLong(jourDe(o.debut, this.cabinet.fuseau()), this.i18n.langue());
  }

  protected jourFerieLibelle(jour: string): string {
    return formaterJourLong(jour, this.i18n.langue());
  }

  protected plage(o: Occurrence): string {
    return `${formaterHeure(o.debut, this.cabinet.fuseau())} - ${formaterHeure(o.fin, this.cabinet.fuseau())}`;
  }

  /** Étape 1 : simulation (n'écrit rien). */
  protected verifier(): void {
    if (this.enCours()) return;
    this.soumis.set(true);
    this.form.markAllAsTouched();
    const corps = this.corps();
    if (!corps) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.erreurMetier.set(null);
    this.service.simuler(corps).subscribe({
      next: (s) => {
        this.enCours.set(false);
        this.simulation.set(s);
        this.phase.set('simulation');
      },
      error: (e: unknown) => this.surErreur(e, false),
    });
  }

  protected ajuster(): void {
    this.erreur.set(null);
    this.erreurMetier.set(null);
    this.phase.set('saisie');
  }

  /** Étape 2 : création, la seule qui écrit. REFUSER si aucun conflit simulé ; SAUTER pour ignorer les créneaux occupés. */
  protected creer(surConflit: SurConflit): void {
    if (this.enCours()) return;
    const corps = this.corps();
    if (!corps) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.erreurMetier.set(null);
    this.service.creerSerie({ ...corps, surConflit }).subscribe({
      next: (r) => this.ref.close(r),
      error: (e: unknown) => this.surErreur(e, true),
    });
  }

  private corps(): SerieRequest | null {
    const p = this.patient();
    if (!p || this.form.invalid || this.jours().size === 0) return null;
    const v = this.form.getRawValue();
    const corps: SerieRequest = {
      patientId: p.id,
      nombre: v.nombre!,
      joursSemaine: JOURS_SEMAINE.filter((j) => this.jours().has(j)),
      heureDebut: v.heureDebut,
      dureeMinutes: v.dureeMinutes!,
      dateDebut: v.dateDebut,
    };
    if (!this.sauterFeries()) corps.sauterJoursFeries = false;
    if (this.praticiens.plusieurs() && v.praticienId) corps.praticienId = v.praticienId;
    if (v.pecId && this.pecsProposees().some((x) => x.id === v.pecId)) corps.pecId = v.pecId;
    return corps;
  }

  protected nomAffiche(p: { prenom?: string | null; nom?: string | null }): string {
    return nomPatient(p);
  }

  private surErreur(e: unknown, creation: boolean): void {
    this.enCours.set(false);
    if (problemeDe(e)?.errors?.some((x) => x.code === 'TROP_DE_JOURS_FERIES')) {
      this.erreur.set('error.TROP_DE_JOURS_FERIES');
      return;
    }
    const conflits = conflitsDe(e);
    if (creation && conflits) {
      // Un créneau a été pris entre la simulation et la création : on marque les conflits annoncés et on revient à l'écran de simulation.
      const pris = new Set((conflits.conflits ?? []).map((c) => c.debut));
      this.simulation.update((s) => (s ? { ...s, occurrences: s.occurrences.map((o) => ({ ...o, conflit: o.conflit || pris.has(o.debut) })) } : s));
      this.phase.set('simulation');
      this.erreurMetier.set({ code: 'CRENEAU_OCCUPE' });
      return;
    }
    if (appliquerErreursServeur(e, this.form)) {
      this.phase.set('saisie');
      this.soumis.set(true);
      return;
    }
    this.erreurMetier.set(erreurMetierDe(e, { raisons: { VERSION_CONFLICT: 'RENDEZ_VOUS' } }));
  }

  /**
   * Plusieurs praticiens : choix OBLIGATOIRE (option vide « Choisir… »), prérempli seulement pour un praticien connecté
   * présent dans la liste ; la secrétaire choisit (S3-9). Un seul praticien : aucun sélecteur, aucun champ envoyé.
   */
  private choisirPraticienParDefaut(liste: { id: string }[]): void {
    const c = this.form.controls.praticienId;
    if (liste.length > 1) c.addValidators(Validators.required);
    else c.removeValidators(Validators.required);
    c.updateValueAndValidity();
    if (liste.length < 2 || c.value) return;
    const moi = this.auth.moi()?.id;
    const choix = liste.find((p) => p.id === moi);
    if (choix) c.setValue(choix.id);
  }
}
