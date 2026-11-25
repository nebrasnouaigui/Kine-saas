import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur, problemeDe } from '../../core/api/erreur.util';
import { Patient } from '../../core/api/patient.models';
import { PecResume } from '../../core/api/pec.models';
import { AuthService } from '../../core/auth/auth.service';
import { FormatDatePipe, FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { Nuance } from '../../core/statuts/nuances';
import { prochaineActionPatient } from '../../core/statuts/prochaine-action-patient';
import { nomPatient } from '../../shared/nom-patient';
import { ActionUi } from '../../shared/ui/action-ui';
import { ProchaineActionComponent } from '../../shared/ui/prochaine-action.component';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { cleChampManquant } from './completude';
import {
  ConsentementDialogComponent, ConsentementDialogData, ConsentementDialogResultat,
} from './consentement-dialog.component';
import { SoldePatientPanneauComponent } from '../encaissement/solde-patient-panneau.component';
import { PecListeComponent } from '../prise-en-charge/pec-liste.component';
import { CODES_ERREUR_PATIENT, PatientsService } from './patients.service';

/**
 * Fiche patient : bandeaux « consentement non recueilli » et « fiche incomplète » (liste des champs fournie par le serveur),
 * identité, pièce, clinique, assurance (affichée seulement si renseignée : aucun message CNAM pour un patient hors CNAM),
 * consentement (donner, retirer).
 */
@Component({
  selector: 'app-patient-detail',
  imports: [
    FormatDatePipe, FormatJourPipe, MatButtonModule, MatProgressBarModule, PecListeComponent, ProchaineActionComponent, RouterLink, SoldePatientPanneauComponent,
    StatutBadgeComponent, TranslatePipe,
  ],
  template: `
    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="detail-chargement" />
    }
    @if (introuvable()) {
      <h1>{{ 'patient.detail.titre' | translate }}</h1>
      <p role="alert" data-testid="patient-introuvable">{{ 'error.RESSOURCE_INTROUVABLE' | translate }}</p>
      <a mat-button routerLink="/patients" data-testid="detail-retour">{{ 'patient.retourListe' | translate }}</a>
    } @else if (erreur(); as cle) {
      <h1>{{ 'patient.detail.titre' | translate }}</h1>
      <p class="erreur" role="alert" data-testid="detail-erreur">{{ cle | translate }}</p>
      <button mat-button type="button" (click)="charger()" data-testid="detail-reessayer">{{ 'common.reessayer' | translate }}</button>
      <a mat-button routerLink="/patients">{{ 'patient.retourListe' | translate }}</a>
    } @else if (patient(); as p) {
      <div class="entete">
        <h1 data-testid="detail-nom">{{ nom(p) }}</h1>
        <app-statut-badge data-testid="detail-consentement-statut" [libelleCle]="consentement(p).libelleCle" [nuance]="consentement(p).nuance" [code]="consentement(p).code" />
        <a mat-button routerLink="/patients" data-testid="detail-retour">{{ 'patient.retourListe' | translate }}</a>
      </div>

      <!-- U2.8 : UNE prochaine action, choisie par la table de décision (core/statuts) ; les autres actions sont rangées à côté, sans menu. -->
      <div class="prochaine">
        <app-prochaine-action [principale]="principale()" />
      </div>
      <div class="actions autres" role="group" [attr.aria-label]="'ui.autresActions' | translate">
        @if (auth.a('PATIENT_ECRIRE')) {
          <a mat-stroked-button [routerLink]="['/patients', p.id, 'modifier']" data-testid="detail-modifier">{{ 'patient.modifier' | translate }}</a>
        }
        @if (auth.a('AGENDA_ECRIRE') && typeAction() !== 'PLANIFIER_SERIE') {
          <a mat-stroked-button routerLink="/agenda" [queryParams]="{ patient: p.id }" data-testid="detail-nouvelle-serie">{{ 'patient.nouvelleSerie' | translate }}</a>
        }
        @if (auth.a('AUDIT_LIRE')) {
          <a mat-stroked-button routerLink="/audit" [queryParams]="{ patientId: p.id }" data-testid="detail-journal">{{ 'patient.quiAConsulte' | translate }}</a>
        }
      </div>

      <div aria-live="polite">
        @if (message(); as m) {
          <p class="bandeau info" role="status" data-testid="detail-message">{{ m | translate }}</p>
        }
        @if (!p.consentementRecueilli) {
          <section class="bandeau alerte" data-testid="bandeau-consentement" [attr.aria-label]="'consentement.titre' | translate">
            <span data-testid="bandeau-consentement-texte">{{ (p.consentement?.retireLe ? 'consentement.retireBandeau' : 'consentement.nonRecueilli') | translate }}</span>
          </section>
        }
        @if (p.champsManquants.length > 0) {
          <section class="bandeau attention" data-testid="bandeau-incomplete" [attr.aria-label]="'completude.titre' | translate">
            <span>{{ 'completude.message' | translate }}</span>
            <ul>
              @for (c of p.champsManquants; track c) {
                <li data-testid="champ-manquant">{{ libelleChamp(c) | translate }}</li>
              }
            </ul>
          </section>
        }
      </div>

      <section class="carte" [attr.aria-label]="'patient.bloc.identite' | translate">
        <h2>{{ 'patient.bloc.identite' | translate }}</h2>
        <dl>
          <dt>{{ 'patient.dateNaissance' | translate }}</dt><dd data-testid="detail-dateNaissance">{{ p.dateNaissance | formatJour }}</dd>
          <dt>{{ 'patient.telephone' | translate }}</dt><dd data-testid="detail-telephone" dir="ltr">{{ p.telephone }}</dd>
          <dt>{{ 'patient.adresse' | translate }}</dt><dd data-testid="detail-adresse">{{ p.adresse || '-' }}</dd>
          <dt>{{ 'patient.bloc.piece' | translate }}</dt>
          <dd data-testid="detail-piece">
            @if (p.typePiece && p.numeroPiece) { {{ 'patient.typePiece.' + p.typePiece | translate }} {{ p.numeroPiece }} } @else { - }
          </dd>
        </dl>
      </section>

      <section class="carte" [attr.aria-label]="'patient.bloc.clinique' | translate">
        <h2>{{ 'patient.bloc.clinique' | translate }}</h2>
        <dl>
          <dt>{{ 'patient.medecinPrescripteur' | translate }}</dt><dd data-testid="detail-medecinPrescripteur">{{ p.medecinPrescripteur || '-' }}</dd>
          <dt>{{ 'patient.pathologie' | translate }}</dt><dd data-testid="detail-pathologie">{{ p.pathologie || '-' }}</dd>
        </dl>
      </section>

      @if (p.numeroAffiliation || p.typeAssure) {
        <section class="carte" data-testid="detail-cnam" [attr.aria-label]="'patient.bloc.cnam' | translate">
          <h2>{{ 'patient.bloc.cnam' | translate }}</h2>
          <dl>
            <dt>{{ 'patient.affiliationParDefaut' | translate }}</dt><dd data-testid="detail-affiliation">{{ p.numeroAffiliation || '-' }}</dd>
            <dt>{{ 'patient.typeAssure.label' | translate }}</dt>
            <dd data-testid="detail-typeAssure">{{ p.typeAssure ? ('patient.typeAssure.' + p.typeAssure | translate) : '-' }}</dd>
          </dl>
        </section>
      }

      @if (auth.a('PRISE_EN_CHARGE_LIRE')) {
        <app-pec-liste [patientId]="p.id" [patientNom]="nom(p)" (liste)="pecs.set($event)" />
      }

      @if (auth.a('ENCAISSER')) {
        <app-solde-patient-panneau [patientId]="p.id" />
      }

      <section class="carte" data-testid="detail-consentement" [attr.aria-label]="'consentement.titre' | translate">
        <h2>{{ 'consentement.titre' | translate }}</h2>
        @if (p.consentementRecueilli && p.consentement; as c) {
          <p data-testid="consentement-etat">{{ 'consentement.recueilli' | translate: { date: (c.recueilliLe | formatDate), nom: c.recueilliParNom } }}</p>
          <p class="version">
            {{ 'consentement.version' | translate: { version: c.versionTexte } }}
            @if (estBrouillon(c.versionTexte)) {
              <span class="pastille" data-testid="consentement-brouillon-badge">{{ 'consentement.brouillonCourt' | translate }}</span>
            }
          </p>
        } @else if (p.consentementRecueilli) {
          <p data-testid="consentement-etat">{{ 'consentement.recueilliSansDetail' | translate }}</p>
        } @else if (p.consentement?.retireLe; as retire) {
          <p data-testid="consentement-etat">{{ 'consentement.retire' | translate: { date: (retire | formatDate) } }}</p>
        } @else {
          <p data-testid="consentement-etat">{{ 'consentement.nonRecueilli' | translate }}</p>
        }
        @if (auth.a('CONSENTEMENT_ECRIRE') && p.consentementRecueilli) {
          <button mat-stroked-button type="button" (click)="ouvrirConsentement('retirer')" data-testid="consentement-retirer">{{ 'consentement.retirer.bouton' | translate }}</button>
        }
      </section>
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 60rem; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-block-end: var(--kine-espace-3); }
    .prochaine { max-inline-size: 24rem; margin-block: var(--kine-espace-3) var(--kine-espace-2); }
    .entete app-statut-badge { margin-inline-end: auto; }
    .bandeau { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; padding: 0.75rem 1rem; margin-block-end: 0.75rem; border-radius: 0.5rem; border-inline-start: 6px solid; }
    .alerte { background: var(--mat-sys-error-container); color: var(--mat-sys-on-error-container); }
    .attention { background: var(--mat-sys-tertiary-container); color: var(--mat-sys-on-tertiary-container); justify-content: flex-start; }
    .attention ul { margin: 0; }
    .info { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); }
    .carte { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 0 1rem 1rem; margin-block-end: 1rem; }
    dl { display: grid; grid-template-columns: minmax(10rem, max-content) 1fr; gap: 0.4rem 1.5rem; margin: 0; }
    dt { font-weight: 600; }
    dd { margin: 0; overflow-wrap: anywhere; }
    .version { font-size: 0.9rem; opacity: 0.85; }
    .pastille { margin-inline-start: 0.5rem; padding: 0.1rem 0.5rem; border-radius: 1rem; background: var(--mat-sys-tertiary-container); }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class PatientDetailComponent {
  /** Paramètre de route `:id` (withComponentInputBinding). */
  readonly id = input.required<string>();

  protected readonly auth = inject(AuthService);
  private readonly service = inject(PatientsService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);

  protected readonly patient = signal<Patient | null>(null);
  protected readonly chargement = signal(false);
  protected readonly introuvable = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);

  /** PEC du patient, remontées par la liste de PEC (nulle tant qu'elle n'est pas chargée : on ne suppose rien). */
  protected readonly pecs = signal<PecResume[] | null>(null);
  protected readonly nom = (p: Patient): string => nomPatient(p);

  protected consentement(p: Patient): { libelleCle: string; nuance: Nuance; code: string } {
    if (p.consentementRecueilli) return { libelleCle: 'consentement.statut.RECUEILLI', nuance: 'succes', code: 'CONSENTEMENT_RECUEILLI' };
    if (p.consentement?.retireLe) return { libelleCle: 'consentement.statut.RETIRE', nuance: 'attention', code: 'CONSENTEMENT_RETIRE' };
    return { libelleCle: 'consentement.statut.NON_RECUEILLI', nuance: 'attention', code: 'CONSENTEMENT_NON_RECUEILLI' };
  }

  /** Table de décision U2.8 (core/statuts) : la décision ne dépend pas du droit ; le droit remplace seulement le bouton par « À faire par le kiné : ... ». */
  protected readonly typeAction = computed(() => {
    const p = this.patient();
    if (!p) return null;
    const pecs = this.pecs();
    return prochaineActionPatient({
      consentementRecueilli: p.consentementRecueilli,
      patientCnam: !!(p.numeroAffiliation || p.typeAssure),
      nbPec: this.auth.a('PRISE_EN_CHARGE_LIRE') && pecs ? pecs.length : null,
      aSeriePlanifiee: pecs && pecs.length > 0 ? pecs.some((x) => x.compteurs.planifiees > 0) : null,
    });
  });

  protected readonly principale = computed<ActionUi | null>(() => {
    const p = this.patient();
    switch (this.typeAction()) {
      case 'RECUEILLIR_CONSENTEMENT':
        return {
          id: 'consentement', libelleCle: p?.consentement?.retireLe ? 'consentement.donnerNouveau' : 'consentement.donner.recueillir', roleLibelleCle: 'consentement.donner.recueillir',
          testid: 'consentement-donner', permission: 'CONSENTEMENT_ECRIRE', declencher: () => this.ouvrirConsentement('donner'),
        };
      case 'CREER_PEC':
        return {
          id: 'creer-pec', libelleCle: 'patient.action.creerPec', testid: 'detail-creer-pec', permission: 'PRISE_EN_CHARGE_ECRIRE',
          declencher: () => void this.router.navigate(['/patients', this.id(), 'pec', 'nouveau']),
        };
      case 'PLANIFIER_SERIE':
        return {
          id: 'planifier-serie', libelleCle: 'patient.planifierSerie', testid: 'detail-nouvelle-serie', permission: 'AGENDA_ECRIRE',
          declencher: () => void this.router.navigate(['/agenda'], { queryParams: { patient: this.id() } }),
        };
      case 'OUVRIR_AGENDA':
        return { id: 'ouvrir-agenda', libelleCle: 'patient.ouvrirAgenda', testid: 'detail-ouvrir-agenda', permission: 'AGENDA_LIRE', declencher: () => void this.router.navigate(['/agenda']) };
      default:
        return null;
    }
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
  }

  protected charger(messageApres?: string): void {
    this.chargement.set(true);
    this.introuvable.set(false);
    this.erreur.set(null);
    this.message.set(null);
    this.service.lire(this.id()).subscribe({
      next: (p) => {
        this.patient.set(p);
        this.chargement.set(false);
        if (messageApres) this.message.set(messageApres);
      },
      error: (e: unknown) => {
        this.patient.set(null);
        this.chargement.set(false);
        if (problemeDe(e)?.code === 'RESSOURCE_INTROUVABLE') this.introuvable.set(true);
        else this.erreur.set(cleErreur(e, CODES_ERREUR_PATIENT));
      },
    });
  }

  protected libelleChamp(c: string): string {
    return cleChampManquant(c) ?? c;
  }

  protected estBrouillon(version: string): boolean {
    return version.toUpperCase().includes('BROUILLON');
  }

  protected ouvrirConsentement(mode: 'donner' | 'retirer'): void {
    this.dialog
      .open<ConsentementDialogComponent, ConsentementDialogData, ConsentementDialogResultat>(ConsentementDialogComponent, {
        data: { patientId: this.id(), mode },
      })
      .afterClosed()
      .subscribe((r) => {
        if (!r) return;
        if (r === 'DEJA_ACTIF') {
          this.charger('consentement.dejaActif');
        } else if (r === true) {
          // La date de retrait est celle du serveur (DELETE renvoie 204) : on recharge la fiche.
          this.charger('consentement.messageRetire');
        } else {
          this.patient.update((p) => (p ? { ...p, consentementRecueilli: true, consentement: r } : p));
          this.message.set('consentement.messageEnregistre');
        }
      });
  }
}
