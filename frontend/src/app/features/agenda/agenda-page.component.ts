import { Component, DestroyRef, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { RendezVous, SerieCreee, StatutRendezVous } from '../../core/api/agenda.models';
import { Encaissement } from '../../core/api/encaissement.models';
import { ContexteDeblocage } from '../../core/erreurs/catalogue-deblocage';
import { erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ActionUi } from '../../shared/ui/action-ui';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { EtatVideComponent } from '../../shared/ui/etat-vide.component';
import { ErreurAgenda } from './erreurs-agenda';
import { PraticiensService, nomPraticien } from '../../core/api/praticiens.service';
import { AuthService } from '../../core/auth/auth.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { aujourdhuiCabinet, formaterJourLong, jourDe } from '../../core/i18n/dates-cabinet';
import { formaterJour } from '../../core/i18n/format-date.pipe';
import { I18nService } from '../../core/i18n/i18n.service';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { cleComptage, formeComptage } from '../../core/i18n/pluriel';
import { OPTIONS_DIALOGUE_BUREAU, optionsDialogue } from '../../shared/ui/options-dialogue';
import { EncaissementDialogComponent, EncaissementDialogData } from '../encaissement/encaissement-dialog.component';
import { PatientsService } from '../patients/patients.service';
import { AgendaJourComponent } from './agenda-jour.component';
import { AgendaSemaineComponent } from './agenda-semaine.component';
import { AgendaService } from './agenda.service';
import { AgendaStore } from './agenda.store';
import { DeplacerDialogComponent, DeplacerDialogData } from './deplacer-dialog.component';
import { DureeDialogComponent, DureeDialogData } from './duree-dialog.component';
import { horsAccordDe } from '../prise-en-charge/erreurs-pec';
import { HorsAccordDialogComponent, HorsAccordDialogData } from '../prise-en-charge/hors-accord-dialog.component';
import { RattacherRdvDialogComponent, RattacherRdvDialogData } from './rattacher-rdv-dialog.component';
import { ActionRdv } from './rdv-carte.component';
import { SerieDialogComponent, SerieDialogData } from './serie-dialog.component';

const OPTIONS_DIALOGUE = OPTIONS_DIALOGUE_BUREAU;

/**
 * Écran agenda (jour ou semaine), route par défaut après connexion. Peu de clics : naviguer, « Nouvelle série »,
 * changer un statut d'un seul geste, déplacer ou changer la durée d'une séance. Le sélecteur de praticien n'existe
 * que s'il y a plusieurs praticiens (le défaut du filtre est le praticien connecté).
 */
@Component({
  selector: 'app-agenda-page',
  providers: [AgendaStore],
  imports: [AgendaJourComponent, AgendaSemaineComponent, ErreurMetierComponent, EtatVideComponent, MatButtonModule, MatFormFieldModule, MatInputModule, MatProgressBarModule, TranslatePipe],
  template: `
    <div class="entete">
      <h1 data-testid="agenda-titre">{{ 'agenda.titre' | translate }}</h1>
      @if (auth.a('AGENDA_ECRIRE')) {
        <button mat-flat-button type="button" (click)="nouvelleSerie()" data-testid="agenda-nouvelle-serie">{{ 'agenda.nouvelleSerie' | translate }}</button>
      }
    </div>

    <div class="outils">
      <nav class="navigation" [attr.aria-label]="'agenda.navigation' | translate">
        <button mat-stroked-button type="button" (click)="store.precedent()" data-testid="agenda-precedent">{{ 'agenda.precedent' | translate }}</button>
        <button mat-stroked-button type="button" (click)="store.aujourdhui()" data-testid="agenda-aujourdhui">{{ 'agenda.aujourdhui' | translate }}</button>
        <button mat-stroked-button type="button" (click)="store.suivant()" data-testid="agenda-suivant">{{ 'agenda.suivant' | translate }}</button>
      </nav>
      <span class="periode" aria-live="polite" data-testid="agenda-periode">{{ periodeLibelle() }}</span>
      <div class="modes" role="group" [attr.aria-label]="'agenda.mode' | translate">
        <button mat-stroked-button type="button" [attr.aria-pressed]="store.mode() === 'jour'" [class.actif]="store.mode() === 'jour'"
          (click)="store.basculer('jour')" data-testid="agenda-mode-jour">{{ 'agenda.jour' | translate }}</button>
        <button mat-stroked-button type="button" [attr.aria-pressed]="store.mode() === 'semaine'" [class.actif]="store.mode() === 'semaine'"
          (click)="store.basculer('semaine')" data-testid="agenda-mode-semaine">{{ 'agenda.semaine' | translate }}</button>
      </div>
      @if (praticiens.plusieurs()) {
        <mat-form-field appearance="outline" class="praticien">
          <mat-label>{{ 'praticien.label' | translate }}</mat-label>
          <select matNativeControl (change)="choisirPraticien($any($event.target).value)" data-testid="agenda-praticien">
            <option value="" [selected]="!store.praticienFiltre()" data-testid="agenda-praticien-tous">{{ 'praticien.tous' | translate }}</option>
            @for (p of praticiens.liste(); track p.id) {
              <option [value]="p.id" [selected]="store.praticienFiltre() === p.id" [attr.data-testid]="'agenda-praticien-option-' + p.id">{{ nom(p) }}</option>
            }
          </select>
        </mat-form-field>
      }
    </div>

    @if (store.chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="agenda-chargement" />
    }
    <div aria-live="polite">
      @if (message(); as m) {
        <p class="bandeau info" role="status" data-testid="agenda-message">{{ m.cle | translate: m.params }}</p>
      }
      @if (erreurAction(); as e) {
        @if (!e.rdvId) {
          <app-erreur-metier [erreur]="e.erreur" testid="agenda-erreur-action" />
        }
      }
      @if (store.erreur(); as cle) {
        <p class="erreur" role="alert" data-testid="agenda-erreur">
          {{ cle | translate }}
          <button mat-button type="button" (click)="store.recharger()" data-testid="agenda-reessayer">{{ 'common.reessayer' | translate }}</button>
        </p>
      }
      @if (store.charge() && !store.chargement() && !store.erreur() && total() === 0) {
        <div data-testid="agenda-vide">
          <app-etat-vide titreCle="agenda.videTitre" texteCle="agenda.vide" [action]="actionVide" />
        </div>
      }
    </div>

    @if (store.mode() === 'semaine') {
      <app-agenda-semaine [jours]="store.parJour()" [aujourdhui]="aujourdhui()" [erreur]="erreurAction()" (action)="agir($event)" />
    } @else {
      @for (j of store.parJour(); track j.jour) {
        <app-agenda-jour [jour]="j" [aujourdhui]="j.jour === aujourdhui()" [erreur]="erreurAction()" (action)="agir($event)" />
      }
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; }
    .outils { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; margin-block: 0.75rem; }
    .navigation, .modes { display: flex; gap: 0.4rem; }
    .navigation button, .modes button { min-block-size: 2.75rem; }
    .modes .actif { background: var(--mat-sys-secondary-container); font-weight: 700; }
    .periode { flex: 1 1 12rem; font-weight: 600; }
    .praticien { min-inline-size: 14rem; margin-block-start: 0.5rem; }
    .erreur { color: var(--mat-sys-error); }
    .bandeau { padding: 0.5rem 0.75rem; border-inline-start: 4px solid var(--mat-sys-primary); background: var(--mat-sys-primary-container); }
  `,
})
export class AgendaPageComponent {
  protected readonly store = inject(AgendaStore);
  protected readonly auth = inject(AuthService);
  protected readonly praticiens = inject(PraticiensService);
  private readonly cabinet = inject(CabinetStore);
  private readonly service = inject(AgendaService);
  private readonly patientsService = inject(PatientsService);
  private readonly dialog = inject(MatDialog);
  private readonly i18n = inject(I18nService);
  private readonly router = inject(Router);
  private readonly mobile = inject(ECRAN_MOBILE);
  protected readonly nom = nomPraticien;

  /** Query param `patient` : ouvre directement « Nouvelle série » pour ce patient (depuis sa fiche). */
  readonly patient = input<string | undefined>();

  /** État vide (U2, onboarding 4a) : explique la situation et propose l'action principale ; sans le droit, « À faire par le kiné : planifier une série ». */
  protected readonly actionVide: ActionUi = {
    id: 'vide-planifier', libelleCle: 'agenda.videAction', roleLibelleCle: 'agenda.videAction', testid: 'agenda-vide-planifier', permission: 'AGENDA_ECRIRE',
    declencher: () => this.nouvelleSerie(),
  };
  protected readonly message = signal<{ cle: string; params: Record<string, number> } | null>(null);
  protected readonly erreurAction = signal<ErreurAgenda | null>(null);
  protected readonly aujourdhui = computed(() => aujourdhuiCabinet(this.cabinet.fuseau()));
  protected readonly total = computed(() => this.store.rendezVous().length);
  protected readonly periodeLibelle = computed(() => {
    const { from, to } = this.store.periode();
    return this.store.mode() === 'jour'
      ? formaterJourLong(from, this.i18n.langue())
      : `${formaterJour(from)} - ${formaterJour(to)}`;
  });
  private filtreInitialise = false;
  private serieDemandee = false;

  constructor() {
    this.cabinet.charger();
    this.praticiens.charger();
    this.store.recharger();
    // Plusieurs praticiens : le filtre par défaut est le praticien connecté (une seule fois ; recharge seulement s'il change).
    effect(() => {
      const liste = this.praticiens.liste();
      untracked(() => {
        if (this.filtreInitialise || !liste.length) return;
        this.filtreInitialise = true;
        const avant = this.store.praticienFiltre();
        this.store.appliquerFiltreParDefaut(this.auth.moi()?.id ?? '', liste);
        if (this.store.praticienFiltre() !== avant) this.store.recharger();
      });
    });
    effect(() => {
      const id = this.patient();
      untracked(() => {
        if (!id || this.serieDemandee) return;
        this.serieDemandee = true;
        this.patientsService.lire(id).subscribe({
          next: (p) => this.nouvelleSerie({ patient: p }),
          error: (e: unknown) => this.erreurAction.set({ erreur: erreurMetierDe(e), rdvId: null }),
        });
        void this.router.navigate([], { queryParams: { patient: null }, queryParamsHandling: 'merge', replaceUrl: true });
      });
    });
    inject(DestroyRef).onDestroy(() => this.dialog.closeAll());
  }

  protected choisirPraticien(id: string): void {
    this.store.choisirPraticien(id || null);
  }

  protected nouvelleSerie(data: SerieDialogData = {}): void {
    this.dialog
      .open<SerieDialogComponent, SerieDialogData, SerieCreee>(SerieDialogComponent, { ...OPTIONS_DIALOGUE, data })
      .afterClosed()
      .subscribe((r) => {
        if (!r) return;
        const sautees = r.datesSautees?.length ?? 0;
        const n = r.rendezVous.length;
        const cle = sautees ? `agenda.message.serieCreeeSautees.${formeComptage(n)}.${formeComptage(sautees)}` : cleComptage('agenda.message.serieCreee', n);
        this.message.set({ cle, params: { n, s: sautees } });
        const premier = r.rendezVous[0];
        if (premier) this.store.allerA(jourDe(premier.debut, this.cabinet.fuseau()));
        this.store.recharger();
      });
  }

  protected agir(a: ActionRdv): void {
    this.message.set(null);
    this.erreurAction.set(null);
    if (a.type === 'statut') {
      this.changerStatut(a.rdv, a.statut, false);
      return;
    }
    if (a.type === 'detacher') {
      this.service.rattacherRendezVous(a.rdv.id, null, a.rdv.version).subscribe({
        next: (r) => {
          this.store.remplacer(r);
          this.message.set({ cle: 'rattachement.messageDetache', params: {} });
        },
        error: (e: unknown) => this.surErreurAction(e, a.rdv),
      });
      return;
    }
    if (a.type === 'accord') {
      // « Faite, accord en attente » : l'accord de la CNAM se saisit dans la fiche de la PEC (le droit est contrôlé par le bouton et par le serveur).
      if (a.rdv.pec) void this.router.navigate(['/pec', a.rdv.pec.id]);
      return;
    }
    if (a.type === 'encaisser') {
      this.dialog
        .open<EncaissementDialogComponent, EncaissementDialogData, Encaissement>(EncaissementDialogComponent, { ...optionsDialogue(this.mobile()), data: { rdv: a.rdv } })
        .afterClosed()
        .subscribe((e) => {
          if (!e) return;
          this.message.set({ cle: 'encaissement.message.ouvert', params: {} });
          // D-120 : l'état de paiement (« Faite, paiement partiel », « Faite et payée ») vient du serveur : on relit les séances plutôt que de le deviner.
          this.store.recharger();
        });
      return;
    }
    if (a.type === 'rattacher') {
      this.dialog
        .open<RattacherRdvDialogComponent, RattacherRdvDialogData, RendezVous>(RattacherRdvDialogComponent, { ...OPTIONS_DIALOGUE, data: { rdv: a.rdv } })
        .afterClosed()
        .subscribe((r) => {
          if (!r) return;
          this.store.remplacer(r);
          this.message.set({ cle: 'rattachement.messageRattache', params: {} });
        });
      return;
    }
    const ouverture = a.type === 'deplacer'
      ? this.dialog.open<DeplacerDialogComponent, DeplacerDialogData, RendezVous>(DeplacerDialogComponent, { ...OPTIONS_DIALOGUE, data: { rdv: a.rdv } })
      : this.dialog.open<DureeDialogComponent, DureeDialogData, RendezVous>(DureeDialogComponent, { ...OPTIONS_DIALOGUE, data: { rdv: a.rdv } });
    ouverture.afterClosed().subscribe((r) => {
      if (r) this.apresModification(r);
    });
  }

  /** Changement de statut ; un 409 HORS_ACCORD_CONFIRMATION_REQUISE ouvre la confirmation, puis rejoue avec confirmerHorsAccord (S4-6). */
  private changerStatut(rdv: RendezVous, statut: StatutRendezVous, confirmer: boolean): void {
    this.service.changerStatut(rdv.id, statut, rdv.version, confirmer).subscribe({
      next: (r) => this.apresModification(r),
      error: (e: unknown) => {
        const h = horsAccordDe(e);
        if (h) {
          this.dialog
            .open<HorsAccordDialogComponent, HorsAccordDialogData, boolean>(HorsAccordDialogComponent, { data: { nbHorsAccord: h.nbHorsAccord } })
            .afterClosed()
            .subscribe((oui) => {
              // U3a.3 : seul le kiné peut confirmer ; une secrétaire n'envoie JAMAIS confirmerHorsAccord (le dialogue ne propose pas « Confirmer »).
              if (oui && this.auth.a('PRISE_EN_CHARGE_ECRIRE')) this.changerStatut(rdv, statut, true);
            });
          return;
        }
        this.surErreurAction(e, rdv);
      },
    });
  }

  private surErreurAction(e: unknown, rdv: RendezVous): void {
    this.erreurAction.set({ erreur: erreurMetierDe(e, { raisons: { VERSION_CONFLICT: 'RENDEZ_VOUS' }, contexte: this.contexteDeblocage(rdv) }), rdvId: rdv.id });
    this.store.recharger(); // version périmée, créneau repris ou PEC verrouillée : l'écran est resynchronisé
  }

  /**
   * Moyens de se débloquer pour le kiné : recharger l'agenda ; pour une séance facturée ou encaissée, la fiche de la PEC (facture CNAM) ou la boîte
   * d'encaissement de la séance (facture ou paiement du patient). Le rdv ne porte pas l'identifiant de la facture : on ouvre l'objet qui la montre.
   */
  private contexteDeblocage(rdv: RendezVous): ContexteDeblocage {
    const parLaPec = !!rdv.pec && !rdv.horsAccord;
    return {
      recharger: () => this.store.recharger(),
      ...(parLaPec ? { cheminLien: `/pec/${rdv.pec!.id}` } : { actionLien: () => this.agir({ type: 'encaisser', rdv }) }),
    };
  }

  private apresModification(r: RendezVous): void {
    this.store.remplacer(r);
    this.message.set({ cle: 'agenda.message.misAJour', params: {} });
  }
}
