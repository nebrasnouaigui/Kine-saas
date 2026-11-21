import { Component, ElementRef, Injector, afterNextRender, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { JourFerie, LIBELLE_FERIE_MAX } from '../../core/api/agenda.models';
import { cleErreur } from '../../core/api/erreur.util';
import { JoursFeriesService } from '../../core/api/jours-feries.service';
import { AuthService } from '../../core/auth/auth.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { aujourdhuiCabinet, formaterJourLong } from '../../core/i18n/dates-cabinet';
import { I18nService } from '../../core/i18n/i18n.service';
import { AgendaService, CODES_ERREUR_AGENDA } from '../agenda/agenda.service';
import { appliquerErreursServeur, cleChamp } from '../agenda/erreurs-agenda';

const CODES_ERREUR_FERIES: readonly string[] = [...CODES_ERREUR_AGENDA, 'JOUR_FERIE_DEJA_EXISTANT'];

/**
 * Jours fériés du cabinet (S3b-1), section de l'écran Paramètres. La lecture (AGENDA_LIRE) liste l'année choisie ; l'écriture
 * (CABINET_PARAMETRER) ajoute ou supprime (suppression physique après confirmation, corriger = supprimer puis recréer).
 * Après un ajout, le nombre de séances déjà planifiées ce jour est lu dans l'agenda (le back ne le calcule pas, ADR-027) et signalé sans bloquer.
 */
@Component({
  selector: 'app-jours-feries',
  imports: [MatButtonModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <section class="feries" data-testid="jours-feries" aria-labelledby="jours-feries-titre">
      <h2 id="jours-feries-titre" data-testid="jours-feries-titre">{{ 'joursFeries.titre' | translate }}</h2>
      <p class="aide" data-testid="jours-feries-aide">{{ 'joursFeries.aide' | translate }}</p>

      @if (peutEcrire()) {
        <form [formGroup]="form" (submit)="$event.preventDefault(); ajouter()" class="formulaire" data-testid="jours-feries-form">
          <mat-form-field appearance="outline">
            <mat-label>{{ 'joursFeries.jour' | translate }}</mat-label>
            <input matInput type="date" formControlName="jour" data-testid="jours-feries-jour" />
          </mat-form-field>
          <mat-form-field appearance="outline" class="libelle">
            <mat-label>{{ 'joursFeries.libelle' | translate }}</mat-label>
            <input matInput type="text" formControlName="libelle" [attr.maxlength]="libelleMax" autocomplete="off" data-testid="jours-feries-libelle" />
          </mat-form-field>
          <button mat-flat-button type="submit" [disabled]="enCours()" data-testid="jours-feries-ajouter">{{ 'joursFeries.ajouter' | translate }}</button>
        </form>
        @if (form.controls.jour.touched && cle(form.controls.jour); as k) {
          <p class="erreur" role="alert" data-testid="jours-feries-jour-erreur">{{ k | translate }}</p>
        }
        @if (form.controls.libelle.touched && cle(form.controls.libelle); as k) {
          <p class="erreur" role="alert" data-testid="jours-feries-libelle-erreur">{{ k | translate }}</p>
        }
      }

      <div aria-live="polite">
        @if (message(); as m) {
          <p class="ok" role="status" data-testid="jours-feries-message">{{ m | translate }}</p>
        }
        @if (avertissement(); as n) {
          <p class="alerte" role="status" data-testid="jours-feries-avertissement">
            {{ (n === 1 ? 'joursFeries.seancesDejaPlanifiees.une' : 'joursFeries.seancesDejaPlanifiees.autres') | translate: { n: n } }}
          </p>
        }
        @if (erreur(); as k) {
          <p class="erreur" role="alert" data-testid="jours-feries-erreur-ajout">{{ k | translate }}</p>
        }
      </div>

      <label class="annee">
        {{ 'joursFeries.annee' | translate }}
        <select (change)="choisirAnnee($any($event.target).value)" data-testid="jours-feries-annee">
          @for (a of annees(); track a) {
            <option [value]="a" [selected]="a === annee()">{{ a }}</option>
          }
        </select>
      </label>

      @if (erreurChargement()) {
        <p class="erreur" role="alert" data-testid="jours-feries-erreur">
          {{ 'error.UNKNOWN' | translate }}
          <button mat-button type="button" (click)="charger()" data-testid="jours-feries-reessayer">{{ 'common.reessayer' | translate }}</button>
        </p>
      } @else if (charge() && liste().length === 0) {
        <p class="vide" data-testid="jours-feries-vide">{{ 'joursFeries.vide' | translate }}</p>
      }

      <ul class="liste" data-testid="jours-feries-liste">
        @for (f of liste(); track f.id) {
          <li class="ligne" [attr.data-testid]="'jour-ferie-ligne-' + f.id">
            <span class="date">{{ jourLibelle(f.jour) }}</span>
            <span class="texte">{{ f.libelle }}</span>
            @if (peutEcrire()) {
              @if (aConfirmer() === f.id) {
                <span class="confirmation" role="group" [attr.aria-labelledby]="'jour-ferie-question-' + f.id" [attr.data-testid]="'jour-ferie-confirmation-' + f.id">
                  <span [id]="'jour-ferie-question-' + f.id">{{ 'joursFeries.confirmerSuppression' | translate }}</span>
                  <button mat-flat-button type="button" [disabled]="enCours()" (click)="supprimer(f)" [attr.data-testid]="'jour-ferie-confirmer-' + f.id">
                    {{ 'joursFeries.confirmer' | translate }}
                  </button>
                  <button mat-button type="button" (click)="annulerConfirmation()" [attr.data-testid]="'jour-ferie-annuler-' + f.id">
                    {{ 'common.annuler' | translate }}
                  </button>
                </span>
              } @else {
                <button mat-stroked-button type="button" (click)="demanderConfirmation(f.id)" [attr.aria-label]="'joursFeries.supprimerLabel' | translate: { libelle: f.libelle }"
                  [attr.data-testid]="'jour-ferie-supprimer-' + f.id">{{ 'joursFeries.supprimer' | translate }}</button>
              }
            }
          </li>
        }
      </ul>
    </section>
  `,
  styles: `
    :host { display: block; }
    .feries { margin-block-start: 2rem; }
    .aide { opacity: 0.8; }
    .formulaire { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: flex-start; }
    .formulaire .libelle { flex: 1 1 14rem; }
    .formulaire button { min-block-size: 3.5rem; }
    .annee { display: inline-flex; align-items: center; gap: 0.5rem; margin-block: 0.5rem; }
    .annee select { min-block-size: 2.75rem; padding-inline: 0.5rem; font: inherit; }
    .liste { list-style: none; margin: 0; padding: 0; }
    .ligne { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem 1rem; padding-block: 0.5rem; border-block-end: 1px solid var(--mat-sys-outline-variant); }
    .ligne .date { font-weight: 600; text-transform: capitalize; min-inline-size: 11rem; }
    .ligne .texte { flex: 1 1 8rem; min-inline-size: 0; overflow-wrap: anywhere; }
    .ligne button { min-block-size: 2.75rem; }
    .confirmation { display: inline-flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; }
    .erreur { color: var(--mat-sys-error); }
    .alerte { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); }
    .ok { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-primary); background: var(--mat-sys-primary-container); }
    .vide { opacity: 0.7; }
  `,
})
export class JoursFeriesComponent {
  private readonly service = inject(JoursFeriesService);
  private readonly agenda = inject(AgendaService);
  private readonly auth = inject(AuthService);
  private readonly cabinet = inject(CabinetStore);
  private readonly i18n = inject(I18nService);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  protected readonly cle = cleChamp;
  protected readonly libelleMax = LIBELLE_FERIE_MAX;
  private readonly anneeCourante = aujourdhuiCabinet(this.cabinet.fuseau()).slice(0, 4);

  protected readonly annee = signal(this.anneeCourante);
  protected readonly annees = computed(() => {
    const c = Number(this.anneeCourante);
    return [...new Set([c - 1, c, c + 1, c + 2, Number(this.annee())])].sort((a, b) => a - b).map(String);
  });
  protected readonly liste = signal<JourFerie[]>([]);
  protected readonly charge = signal(false);
  protected readonly erreurChargement = signal(false);
  protected readonly enCours = signal(false);
  protected readonly message = signal<string | null>(null);
  protected readonly erreur = signal<string | null>(null);
  /** Nombre de séances actives déjà planifiées le jour qui vient d'être ajouté ; nul quand il n'y en a pas. */
  protected readonly avertissement = signal<number | null>(null);
  protected readonly aConfirmer = signal<string | null>(null);
  protected readonly peutEcrire = computed(() => this.auth.a('CABINET_PARAMETRER'));

  protected readonly form = new FormGroup({
    jour: new FormControl('', { nonNullable: true, validators: Validators.required }),
    libelle: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.maxLength(LIBELLE_FERIE_MAX), (c) => (c.value.trim() ? null : { required: true })] }),
  });

  constructor() {
    this.charger();
  }

  protected jourLibelle(jour: string): string {
    return formaterJourLong(jour, this.i18n.langue());
  }

  protected charger(): void {
    const a = this.annee();
    this.erreurChargement.set(false);
    this.service.lister(`${a}-01-01`, `${a}-12-31`).subscribe({
      next: (l) => {
        this.liste.set(l);
        this.charge.set(true);
      },
      error: () => this.erreurChargement.set(true),
    });
  }

  protected choisirAnnee(valeur: string): void {
    this.annee.set(valeur);
    this.message.set(null);
    this.avertissement.set(null);
    this.charger();
  }

  protected ajouter(): void {
    if (this.enCours()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const { jour, libelle } = this.form.getRawValue();
    this.enCours.set(true);
    this.message.set(null);
    this.erreur.set(null);
    this.avertissement.set(null);
    this.service.creer({ jour, libelle: libelle.trim() }).subscribe({
      next: (cree) => {
        this.enCours.set(false);
        this.form.reset({ jour: '', libelle: '' });
        this.message.set('joursFeries.ajoute');
        this.inserer(cree);
        this.compterSeances(cree.jour);
      },
      error: (e: unknown) => {
        this.enCours.set(false);
        if (!appliquerErreursServeur(e, this.form)) this.erreur.set(cleErreur(e, CODES_ERREUR_FERIES));
      },
    });
  }

  /** Ouvre la confirmation et donne le focus à « Oui, supprimer » (le bouton déclencheur disparaît du DOM). */
  protected demanderConfirmation(id: string): void {
    this.aConfirmer.set(id);
    this.donnerFocus(`jour-ferie-confirmer-${id}`);
  }

  protected annulerConfirmation(): void {
    this.aConfirmer.set(null);
    this.donnerFocus('jours-feries-ajouter');
  }

  /** Après le rendu suivant, focus sur l'élément portant ce data-testid (repli : la liste, rendue focalisable). */
  private donnerFocus(testid: string): void {
    afterNextRender(() => {
      const racine = this.hote.nativeElement;
      const cible = racine.querySelector<HTMLElement>(`[data-testid="${testid}"]`) ?? racine.querySelector<HTMLElement>('[data-testid="jours-feries-liste"]');
      if (cible && !cible.hasAttribute('tabindex') && cible.tagName === 'UL') cible.setAttribute('tabindex', '-1');
      cible?.focus();
    }, { injector: this.injector });
  }

  protected supprimer(f: JourFerie): void {
    if (this.enCours()) return;
    this.enCours.set(true);
    this.message.set(null);
    this.erreur.set(null);
    this.avertissement.set(null);
    this.service.supprimer(f.id).subscribe({
      next: () => {
        this.enCours.set(false);
        this.aConfirmer.set(null);
        this.liste.update((l) => l.filter((x) => x.id !== f.id));
        this.message.set('joursFeries.supprime');
        this.donnerFocus('jours-feries-ajouter');
      },
      error: (e: unknown) => {
        this.enCours.set(false);
        this.aConfirmer.set(null);
        this.erreur.set(cleErreur(e, CODES_ERREUR_FERIES));
        this.donnerFocus('jours-feries-ajouter');
      },
    });
  }

  /** Une année différente de celle affichée la fait basculer (rechargement) pour que la ligne ajoutée soit visible. */
  private inserer(f: JourFerie): void {
    if (f.jour.slice(0, 4) !== this.annee()) {
      this.annee.set(f.jour.slice(0, 4));
      this.charger();
      return;
    }
    this.liste.update((l) => [...l, f].sort((a, b) => a.jour.localeCompare(b.jour)));
  }

  /** Lecture de l'agenda du jour (séances PLANIFIE ou EFFECTUE) ; un échec est ignoré : l'avertissement est un confort. */
  private compterSeances(jour: string): void {
    this.agenda.lister({ from: jour, to: jour }).subscribe({
      next: (rdvs) => {
        const n = rdvs.filter((r) => r.statut === 'PLANIFIE' || r.statut === 'EFFECTUE').length;
        this.avertissement.set(n > 0 ? n : null);
      },
      error: () => undefined,
    });
  }
}
