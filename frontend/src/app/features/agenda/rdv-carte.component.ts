import { Component, computed, inject, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { RendezVous, StatutRendezVous } from '../../core/api/agenda.models';
import { PraticiensService, nomPraticien } from '../../core/api/praticiens.service';
import { AuthService } from '../../core/auth/auth.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ErreurMetier } from '../../core/erreurs/erreur-metier';
import { formaterHeure } from '../../core/i18n/dates-cabinet';
import { EntreeStatutSeance, actionPrincipaleSeance, statutSeance } from '../../core/statuts/statut-seance';
import { nomPatient } from '../../shared/nom-patient';
import { ActionUi } from '../../shared/ui/action-ui';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { ProchaineActionComponent } from '../../shared/ui/prochaine-action.component';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { PecPastilleComponent } from '../prise-en-charge/pec-pastille.component';

export type ActionRdv =
  | { type: 'statut'; statut: StatutRendezVous; rdv: RendezVous }
  | { type: 'deplacer'; rdv: RendezVous }
  | { type: 'duree'; rdv: RendezVous }
  | { type: 'rattacher'; rdv: RendezVous }
  | { type: 'detacher'; rdv: RendezVous }
  | { type: 'encaisser'; rdv: RendezVous }
  /** Ouvre la fiche de la PEC de la séance, où l'accord de la CNAM se saisit (séance faite, accord en attente). */
  | { type: 'accord'; rdv: RendezVous };

/** Hauteur minimale d'un bloc : proportionnelle à la durée (0,16 rem par minute : 30 min = 4,8 rem, 45 min = 7,2 rem). */
export const REM_PAR_MINUTE = 0.16;

/**
 * Une séance : heure de début ET durée, patient « Prénom Nom » (lien vers la fiche), statut en mots (`StatutBadge` : mot + icône + nuance), pastille de PEC,
 * UN SEUL bouton principal choisi par le module de statuts (`core/statuts`) et toutes les autres actions sous « Autres actions » (S-UI-2, ADR-030 décision 4).
 * Les `data-testid` des actions existantes sont conservés ; le parent exécute les actions. Un droit manquant remplace le bouton par « À faire par le kiné : ... ».
 */
@Component({
  selector: 'app-rdv-carte',
  imports: [ErreurMetierComponent, PecPastilleComponent, ProchaineActionComponent, RouterLink, StatutBadgeComponent, TranslatePipe],
  template: `
    @let r = rdv();
    <article class="carte" [class.inactif]="!actif()" [class.attenuee]="r.statut === 'ANNULE'" [attr.data-statut]="r.statut" [attr.data-duree]="r.dureeMinutes"
      [style.min-block-size.rem]="hauteur()" [attr.data-testid]="'rdv-' + r.id">
      <header>
        <span class="heure" [attr.data-testid]="'rdv-heure-' + r.id">{{ heure() }}</span>
        <span class="duree" [attr.data-testid]="'rdv-duree-' + r.id">{{ 'agenda.dureeMin' | translate: { n: r.dureeMinutes } }}</span>
        <span class="statut" [attr.data-testid]="'rdv-statut-' + r.id" [attr.data-code]="statut().code">
          <app-statut-badge [libelleCle]="statut().libelleCle" [nuance]="statut().nuance" [code]="statut().code" [icone]="statut().icone" />
        </span>
      </header>
      @if (nomAffiche()) {
        <a class="patient" [routerLink]="['/patients', r.patient.id]" [attr.data-testid]="'rdv-patient-' + r.id">{{ nomAffiche() }}</a>
      } @else {
        <span class="patient indisponible" [attr.data-testid]="'rdv-patient-' + r.id">{{ 'audit.patient_indisponible' | translate }}</span>
      }
      @if (r.pec) {
        <div class="pec">
          <app-pec-pastille [pec]="r.pec" />
          @if (r.horsAccord) {
            <span class="signal hors" [attr.data-testid]="'rdv-hors-accord-' + r.id">{{ 'agenda.badge.horsAccord' | translate }}</span>
          } @else if (r.statut === 'EFFECTUE' && r.pec.statutAccord === 'EN_ATTENTE') {
            <span class="signal" [attr.data-testid]="'rdv-sans-accord-' + r.id">{{ 'agenda.badge.sansAccord' | translate }}</span>
          }
        </div>
      }
      @if (praticiens.plusieurs()) {
        <span class="praticien" [attr.data-testid]="'rdv-praticien-' + r.id">{{ nomPraticien(r.praticien) }}</span>
      }
      @if (erreur(); as e) {
        <!-- U2.7, D-C11 : l'erreur d'une action apparaît DANS la carte concernée, avec le focus, visible sans défilement manuel. -->
        <app-erreur-metier [erreur]="e" testid="agenda-erreur-action" />
      }
      @if (principale() || secondaires().length > 0) {
        <app-prochaine-action class="actions" [principale]="principale()" [secondaires]="secondaires()" [compact]="compact()" />
      }
    </article>
  `,
  styles: `
    :host { display: block; }
    .carte { display: flex; flex-direction: column; gap: var(--kine-espace-1); box-sizing: border-box; padding: var(--kine-espace-2) var(--kine-espace-3); border: 1px solid var(--kine-separateur); border-inline-start-width: 6px; border-radius: var(--kine-rayon); background: var(--kine-surface); }
    .carte[data-statut='PLANIFIE'] { border-inline-start-color: var(--kine-neutre-bord); }
    .carte[data-statut='EFFECTUE'] { border-inline-start-color: var(--kine-succes-bord); }
    .carte[data-statut='ABSENT'], .carte[data-statut='ANNULE'] { border-inline-start-color: var(--kine-neutre-bord); }
    .attenuee { opacity: 0.8; background: var(--kine-neutre-fond); }
    .inactif .patient { text-decoration: line-through; }
    header { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2); }
    .heure { font-weight: 700; }
    .duree { color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .patient { display: block; padding-block: 0.125rem; font-weight: 600; color: inherit; overflow-wrap: anywhere; }
    .praticien { font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire); }
    .pec { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-1); }
    .signal { padding: 0.1rem 0.6rem; border-radius: var(--kine-rayon-pastille); font-size: var(--kine-texte-petit); background: var(--kine-attention-fond); color: var(--kine-attention-texte); border: 1px solid var(--kine-attention-bord); }
    .signal.hors { font-weight: 700; }
    .actions { margin-block-start: auto; }
  `,
})
export class RdvCarteComponent {
  readonly rdv = input.required<RendezVous>();
  /** Erreur de la dernière action sur CETTE séance (le parent ne la transmet qu'à la carte concernée). */
  readonly erreur = input<ErreurMetier | null>(null);
  /** Vue Semaine d'un grand écran : boutons compacts pour que la carte tienne en 200 px (U2.4). */
  readonly compact = input(false);
  readonly action = output<ActionRdv>();

  protected readonly auth = inject(AuthService);
  protected readonly praticiens = inject(PraticiensService);
  private readonly cabinet = inject(CabinetStore);
  protected readonly nomPraticien = nomPraticien;

  protected readonly nomAffiche = computed(() => nomPatient(this.rdv().patient));
  protected readonly heure = computed(() => formaterHeure(this.rdv().debut, this.cabinet.fuseau()));
  protected readonly hauteur = computed(() => this.rdv().dureeMinutes * REM_PAR_MINUTE);
  protected readonly actif = computed(() => this.rdv().statut === 'PLANIFIE' || this.rdv().statut === 'EFFECTUE');
  private readonly contexte = computed(() => ({ patient: this.nomAffiche(), heure: this.heure() }));

  /**
   * Entrée du module de statuts. Le paiement vient de `RendezVous.encaissement` (D-120, contrat 0.10.0 : objet ou null, clé parfois absente) : son `statut`
   * (AUCUN, PARTIEL, SOLDE) est passé TEL QUEL en `paiement`, c'est le module de statuts qui nomme les états (« à encaisser », « partiel », « payée »).
   */
  private readonly entree = computed<EntreeStatutSeance>(() => {
    const r = this.rdv();
    return { statut: r.statut, horsAccord: r.horsAccord, accord: r.pec?.statutAccord ?? null, paiement: r.encaissement?.statut as EntreeStatutSeance['paiement'] };
  });
  protected readonly statut = computed(() => statutSeance(this.entree()));

  /** Séance Prévue d'une PEC dont l'accord est épuisé : la marquer faite est « hors accord », ce que seul le kiné peut confirmer (trou 11, U2.5). */
  private readonly auDelaDeLAccord = computed(() => {
    const r = this.rdv();
    return r.statut === 'PLANIFIE' && !!r.pec && r.pec.statutAccord !== 'EN_ATTENTE' && r.pec.restantes !== null && r.pec.restantes !== undefined && r.pec.restantes <= 0;
  });

  /** Une action de la carte : le libellé est lu en contexte (patient et heure) par les lecteurs d'écran ; `evenement` est exécuté par le parent. */
  private ui(a: Omit<ActionUi, 'declencher' | 'ariaLabelParametres'>, evenement: ActionRdv): ActionUi {
    return { ...a, ariaLabelParametres: this.contexte(), declencher: () => this.action.emit(evenement) };
  }

  private statutUi(s: StatutRendezVous, libelleCle: string): ActionUi {
    const r = this.rdv();
    return this.ui(
      { id: `statut-${s}`, libelleCle, ariaLabelCle: `agenda.actionLabel.${s}`, testid: 'rdv-action-' + s + '-' + r.id, permission: 'AGENDA_ECRIRE' },
      { type: 'statut', statut: s, rdv: r },
    );
  }

  private encaisserUi(libelleCle: string): ActionUi {
    const r = this.rdv();
    return this.ui({ id: 'encaisser', libelleCle, ariaLabelCle: 'agenda.actionLabel.encaisser', testid: 'rdv-encaisser-' + r.id, permission: 'ENCAISSER' }, { type: 'encaisser', rdv: r });
  }

  /** L'action principale, par la colonne « Prochaine action recommandée » du module de statuts (U2.2). */
  protected readonly principale = computed<ActionUi | null>(() => {
    const r = this.rdv();
    const type = actionPrincipaleSeance(this.entree());
    let a: ActionUi | null = null;
    switch (type) {
      case 'MARQUER_FAITE':
        a = this.statutUi('EFFECTUE', 'agenda.action.EFFECTUE');
        // U2.5 : une secrétaire ne peut pas valider seule une séance au-delà de l'accord ; elle lit qui doit le faire, sans bouton qui mène à un refus.
        if (this.auDelaDeLAccord()) a = { ...a, permission: 'PRISE_EN_CHARGE_ECRIRE', roleLibelleCle: 'agenda.roleAction.validerHorsAccord' };
        break;
      case 'ENCAISSER':
        a = this.encaisserUi('agenda.action.encaisser');
        break;
      case 'ENCAISSER_RESTE':
        a = this.encaisserUi('agenda.action.encaisserReste');
        break;
      case 'REMETTRE_FACTURE':
        a = this.encaisserUi('agenda.action.remettreFacture');
        break;
      case 'SAISIR_ACCORD':
        a = this.ui(
          {
            id: 'accord', libelleCle: 'agenda.action.SAISIR_ACCORD', ariaLabelCle: 'agenda.actionLabel.SAISIR_ACCORD', testid: 'rdv-saisir-accord-' + r.id,
            permission: 'PRISE_EN_CHARGE_ECRIRE', roleLibelleCle: 'agenda.roleAction.saisirAccord',
          },
          { type: 'accord', rdv: r },
        );
        break;
      case 'REPLANIFIER':
        a = this.statutUi('PLANIFIE', 'agenda.action.REPLANIFIER');
        break;
      default:
        return null;
    }
    // Sans le droit, `ProchaineAction` (garde unique, D-128) affiche « À faire par le kiné : ... » pour les deux cas prévus (hors accord, accord en attente) et rien sinon.
    return { ...a, texteSansDroit: !!a.roleLibelleCle };
  });

  /** Toutes les autres actions existantes, dans le DOM avec leurs data-testid (U2.3). Celles dont le droit manque sont omises par `ProchaineAction` (D-128). */
  protected readonly secondaires = computed<ActionUi[]>(() => {
    const r = this.rdv();
    const principale = this.principale();
    const liste: ActionUi[] = [];
    for (const s of ['EFFECTUE', 'ABSENT', 'ANNULE', 'PLANIFIE'] as const) {
      if (s === r.statut) continue;
      liste.push(this.statutUi(s, s === 'EFFECTUE' ? 'agenda.action.EFFECTUE' : `agenda.action.${s}`));
    }
    if (r.statut === 'EFFECTUE') liste.push(this.encaisserUi('agenda.action.encaisser'));
    if (this.auth.a('PRISE_EN_CHARGE_LIRE')) {
      liste.push(
        r.pec
          ? this.ui({ id: 'detacher', libelleCle: 'rattachement.detacher', ariaLabelCle: 'rattachement.detacherLabel', testid: 'rdv-detacher-' + r.id, permission: 'AGENDA_ECRIRE' }, { type: 'detacher', rdv: r })
          : this.ui({ id: 'rattacher', libelleCle: 'rattachement.action', ariaLabelCle: 'rattachement.actionLabel', testid: 'rdv-rattacher-' + r.id, permission: 'AGENDA_ECRIRE' }, { type: 'rattacher', rdv: r }),
      );
    }
    if (this.actif()) {
      liste.push(this.ui({ id: 'deplacer', libelleCle: 'agenda.action.deplacer', ariaLabelCle: 'agenda.actionLabel.deplacer', testid: 'rdv-deplacer-' + r.id, permission: 'AGENDA_ECRIRE' }, { type: 'deplacer', rdv: r }));
      liste.push(this.ui({ id: 'duree', libelleCle: 'agenda.action.duree', ariaLabelCle: 'agenda.actionLabel.duree', testid: 'rdv-modifier-duree-' + r.id, permission: 'AGENDA_ECRIRE' }, { type: 'duree', rdv: r }));
    }
    // L'action déjà principale n'est pas répétée (la permission n'est PAS filtrée ici : une seule garde, dans `ProchaineAction`).
    return liste.filter((a) => a.testid !== principale?.testid);
  });
}
