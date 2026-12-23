import { Component, computed, effect, inject, input, signal, untracked, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { FactureRef } from '../../core/api/encaissement.models';
import { Pec, formaterDt, pecVerrouillee } from '../../core/api/pec.models';
import { nomPraticien } from '../../core/api/praticiens.service';
import { AuthService } from '../../core/auth/auth.service';
import { etapesPec } from '../../core/statuts/etapes-pec';
import { ErreurMetier } from '../../core/erreurs/erreur-metier';
import { nomPatient } from '../../shared/nom-patient';
import { ActionUi } from '../../shared/ui/action-ui';
import { AideContextuelleComponent } from '../../shared/ui/aide-contextuelle.component';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { EtapesComponent } from '../../shared/ui/etapes.component';
import { IconeComponent } from '../../shared/ui/icone.component';
import { MessageDeblocageComponent } from '../../shared/ui/message-deblocage.component';
import { ProchaineActionComponent } from '../../shared/ui/prochaine-action.component';
import { FormatJourPipe } from '../../core/i18n/format-date.pipe';
import { FacturationPecPanneauComponent } from '../facture-pec/facturation-pec-panneau.component';
import { BureauCnamPipe } from '../../shared/bureau-cnam/bureau-cnam.pipe';
import { AccordDialogComponent, AccordDialogData, AccordDialogResultat } from './accord-dialog.component';
import { PecCompteursComponent } from './pec-compteurs.component';
import { PecStatutsComponent } from './pec-statuts.component';
import { PecStore } from './pec.store';
import { RattacherSerieDialogComponent, RattacherSerieDialogData } from './rattacher-serie-dialog.component';

/**
 * Détail d'une PEC : statuts de cycle et d'accord en mots (tableaux 2.1 et 2.2), stepper à 4 étapes et UN SEUL bouton principal (U3b.1, `core/statuts/etapes-pec`),
 * bureau « 13 (Ben Arous) », alertes hiérarchisées (Erreur, puis Attention, puis Neutre : jamais trois blocs rouges, U3b.3), compteurs, signal « sans accord »,
 * actions secondaires selon le cycle et la permission (la secrétaire lit « À faire par le kiné : ... »). Confirmer = validation interne (n'exige pas d'accord reçu,
 * refusée si l'accord est REFUSEE).
 */
@Component({
  selector: 'app-pec-detail',
  providers: [PecStore],
  imports: [AideContextuelleComponent, ComptagePipe, BureauCnamPipe, ErreurMetierComponent, EtapesComponent, FacturationPecPanneauComponent, FormatJourPipe, IconeComponent, MatButtonModule, MatProgressBarModule, MessageDeblocageComponent, PecCompteursComponent, PecStatutsComponent, ProchaineActionComponent, RouterLink, TranslatePipe],
  template: `
    @if (store.chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="pec-chargement" />
    }
    @if (store.introuvable()) {
      <p role="alert" data-testid="pec-introuvable">{{ 'error.RESSOURCE_INTROUVABLE' | translate }}</p>
    } @else if (store.erreur(); as cle) {
      <p class="erreur" role="alert" data-testid="pec-chargement-erreur">{{ cle | translate }}</p>
      <button mat-button type="button" (click)="charger()" data-testid="pec-reessayer">{{ 'common.reessayer' | translate }}</button>
    } @else if (store.pec(); as p) {
      <div class="entete">
        <div>
          <h1 data-testid="pec-code" dir="ltr">{{ p.code }}</h1>
          <bdi data-testid="pec-bureau">{{ p.bureauCnam | bureauCnam: p.bureauCnamNom }}</bdi>
        </div>
        <app-pec-statuts [cycle]="p.statutCycle" [accord]="p.statutAccord" [autorisees]="p.nbAutorisees" [prescrites]="p.nbPrescrites" />
      </div>
      <p>
        <a [routerLink]="['/patients', p.patient.id]" data-testid="pec-retour">{{ 'pec.retourPatient' | translate }}</a>
        : <span data-testid="pec-patient">{{ nom(p.patient) }}</span>
      </p>

      <!-- S-UI-4a (F3) : les mots techniques de l'écran, chacun avec son aide (texte du glossaire, 60 mots au plus). -->
      <p class="termes" data-testid="pec-termes">
        <span class="mots">{{ 'pec.motsAConnaitre' | translate }}</span>
        <span class="terme">{{ 'glossaire.accord.libelle' | translate }}<app-aide-contextuelle terme="accord" /></span>
        <span class="terme">{{ 'glossaire.confirmee.libelle' | translate }}<app-aide-contextuelle terme="confirmee" /></span>
        <span class="terme">{{ 'glossaire.horsAccord.libelle' | translate }}<app-aide-contextuelle terme="horsAccord" /></span>
      </p>

      <app-etapes [etapes]="vueEtapes().etapes" />
      @if (vueEtapes().texteAttenteCle; as t) {
        <p class="texte-attente" data-testid="pec-texte-attente">{{ t | translate }}</p>
      }
      <app-prochaine-action class="principal-pec" [principale]="principale()" />

      <!-- U3b.3 (D-C7) : Erreur (ce qui bloque), puis Attention (à traiter), puis Neutre (information, dans la carte des compteurs). Jamais trois blocs rouges. -->
      <div aria-live="polite" data-testid="pec-alertes">
        @if (message(); as m) {
          <p class="bandeau info" role="status" data-testid="pec-message">{{ m | translate }}</p>
        }
        @if (p.statutAccord === 'REFUSEE') {
          <app-message-deblocage code="PEC_REFUSEE" testid="pec-deblocage-refus" [focus]="false" />
        }
        @if (!p.patient.consentementRecueilli) {
          <section class="bandeau attention" data-nuance="attention" data-testid="pec-bandeau-consentement">
            <app-icone nom="alerte" />
            <span>{{ 'pec.consentementNonRecueilli' | translate }}</span>
            <a mat-button [routerLink]="['/patients', p.patient.id]" data-testid="pec-bandeau-consentement-lien">{{ 'pec.ouvrirFiche' | translate }}</a>
          </section>
        }
        @if (p.avertissements.includes('BUREAU_CNAM_INCONNU')) {
          <p class="bandeau attention" data-nuance="attention" role="status" data-testid="pec-avertissement-bureau">{{ 'avertissement.BUREAU_CNAM_INCONNU' | translate }}</p>
        }
        @if (sansAccord(p) > 0) {
          <p class="bandeau attention" data-nuance="attention" role="status" data-testid="pec-sans-accord">{{ ('pec.sansAccord' | comptage: sansAccord(p)) | translate: { n: sansAccord(p) } }}</p>
        }
        @if (store.erreurAction(); as e) {
          <app-erreur-metier [erreur]="avecContexte(e.erreur)" testid="pec-erreur" />
          @if (e.champs.length) {
            <section class="bandeau erreur-bandeau" data-testid="pec-champs">
              <span>{{ (e.erreur.code === 'PEC_FIGEE' ? 'pec.figee' : 'pec.incomplete') | translate }}</span>
              <ul>
                @for (c of e.champs; track c) {
                  <li [attr.data-testid]="'pec-champ-' + c">{{ 'pec.champ.' + c | translate }}</li>
                }
              </ul>
            </section>
          }
        }
      </div>

      <section class="carte" [attr.aria-label]="'pec.compteur.faites' | translate">
        <app-pec-compteurs [compteurs]="p.compteurs" />
      </section>

      <section class="carte">
        <dl>
          <dt>{{ 'pec.affiliation' | translate }}</dt>
          <dd data-testid="pec-affiliation" dir="ltr">{{ p.affiliationRacine || '-' }} / {{ p.affiliationCle || '-' }}</dd>
          <dt>{{ 'qualite.libelle' | translate }}</dt>
          <dd data-testid="pec-qualite">{{ p.qualite ? ('qualite.' + p.qualite | translate) : ('qualite.aucune' | translate) }}</dd>
          @if (p.nomAssure) {
            <dt>{{ 'pec.champ.nomAssure' | translate }}</dt><dd data-testid="pec-nom-assure">{{ p.nomAssure }}</dd>
          }
          <dt>{{ 'pec.tarif' | translate }}</dt><dd data-testid="pec-tarif">{{ tarif(p) }}</dd>
          @if (p.frequenceParSemaine) {
            <dt>{{ 'pec.champ.frequenceParSemaine' | translate }}</dt>
            <dd data-testid="pec-frequence">{{ 'pec.frequenceValeur' | translate: { n: p.frequenceParSemaine } }}</dd>
          }
          @if (p.referenceOrdonnance) {
            <dt>{{ 'pec.champ.referenceOrdonnance' | translate }}</dt><dd data-testid="pec-ordonnance">{{ p.referenceOrdonnance }}</dd>
          }
          <dt>{{ 'pec.responsable' | translate }}</dt><dd data-testid="pec-responsable">{{ nomResp(p) }}</dd>
          <dt>{{ 'pec.premiereSeance' | translate }}</dt><dd data-testid="pec-premiere">{{ p.premiereSeance | formatJour }}</dd>
          <dt>{{ 'pec.derniereSeance' | translate }}</dt><dd data-testid="pec-derniere">{{ p.derniereSeance | formatJour }}</dd>
        </dl>
      </section>

      @if (auth.a('MEMOIRE_SEANCES_LIRE')) {
        <div class="actions no-print">
          <a mat-stroked-button [routerLink]="['/pec', p.id, 'memoire']" [attr.aria-label]="'memoire.ouvrirLabel' | translate: { code: p.code }" data-testid="pec-memoire">{{ 'memoire.ouvrir' | translate }}</a>
          <app-aide-contextuelle terme="memoire" />
        </div>
      }
      @if (auth.a('FACTURE_PEC_GERER')) {
        <app-facturation-pec-panneau [pecId]="p.id" [version]="p.version" [accord]="p.statutAccord" [actionConfirmer]="lancerConfirmer" [actionAccord]="lancerAccord" (factureActive)="factureLue.set(true); factureCnam.set($event)" />
      }

      @if (auth.a('PRISE_EN_CHARGE_ECRIRE') && !verrouillee()) {
        <div class="actions" role="group" [attr.aria-label]="'pec.titre' | translate">
          <button mat-stroked-button type="button" [disabled]="store.occupe()" (click)="ouvrirAccord()"
            [attr.aria-label]="'pec.actionLabel.accord' | translate: { code: p.code }" data-testid="pec-accord-ouvrir">{{ 'pec.action.accord' | translate }}</button>
          @if (p.statutCycle === 'BROUILLON' && p.statutAccord === 'REFUSEE') {
            <span data-testid="pec-refusee-info">{{ 'pec.refuseeNonConfirmable' | translate }}</span>
          }
          @if (p.statutCycle === 'CONFIRMEE') {
            <!-- U3a.2 (D-C2) : avec une facture CNAM active, « Rouvrir » est désactivé AVANT le clic et la raison est écrite à côté.
                 Il reste focalisable (aria-disabled, pas disabled) : le clic affiche l'explication au lieu d'un aller-retour vers le serveur. -->
            <button mat-stroked-button type="button" [disabled]="store.occupe()" (click)="rouvrir()" [class.bloque]="rouvertureBloquee()"
              [attr.aria-disabled]="rouvertureBloquee() ? 'true' : null" [attr.aria-describedby]="rouvertureBloquee() ? 'pec-rouvrir-raison' : null"
              [attr.aria-label]="'pec.actionLabel.rouvrir' | translate: { code: p.code }" data-testid="pec-rouvrir">{{ 'pec.action.rouvrir' | translate }}</button>
            @if (rouvertureBloquee()) {
              <span id="pec-rouvrir-raison" class="raison" data-testid="pec-rouvrir-raison">{{ 'pec.rouvrirBloquee' | translate }}</span>
            }
          }
          <a mat-stroked-button [routerLink]="['/pec', p.id, 'modifier']" [attr.aria-label]="'pec.actionLabel.modifier' | translate: { code: p.code }" data-testid="pec-modifier">{{ 'pec.action.modifier' | translate }}</a>
          <button mat-stroked-button type="button" [disabled]="store.occupe()" (click)="rattacherSerie()"
            [attr.aria-label]="'pec.actionLabel.rattacherSerie' | translate: { code: p.code }" data-testid="pec-rattacher-serie">{{ 'pec.action.rattacherSerie' | translate }}</button>
        </div>
      } @else if (auth.a('PRISE_EN_CHARGE_LIRE') && !verrouillee()) {
        <!-- U2.5 : jamais de bouton qui mène à un refus ; la secrétaire lit qui doit agir. -->
        <p class="reserve" data-testid="pec-reserve-kine">{{ 'ui.aFaire.KINE' | translate: { action: 'agenda.roleAction.rattacherSerie' | translate } }}</p>
      }
    }
  `,
  styles: `
    :host { display: block; padding: 1rem; max-inline-size: 60rem; }
    .reserve { margin: 0 0 1rem; padding: var(--kine-espace-3); border: 1px dashed var(--kine-neutre-bord); border-radius: var(--kine-rayon); background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); font-weight: 600; }
    .termes { display: flex; flex-wrap: wrap; align-items: center; gap: 0 var(--kine-espace-3); margin-block: 0; color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .terme { display: inline-flex; align-items: center; }
    .entete { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; }
    h1 { margin: 0; }
    .carte { border: 1px solid var(--mat-sys-outline-variant); border-radius: 0.5rem; padding: 1rem; margin-block-end: 1rem; }
    dl { display: grid; grid-template-columns: minmax(10rem, max-content) 1fr; gap: 0.4rem 1.5rem; margin: 0; }
    dt { font-weight: 600; }
    dd { margin: 0; overflow-wrap: anywhere; }
    .actions { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; margin-block-end: 1rem; }
    .actions button, .actions a { min-block-size: 2.75rem; }
    .bandeau { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem; padding: 0.75rem 1rem; margin-block-end: 0.75rem; border-radius: 0.5rem; border-inline-start: 6px solid; }
    .erreur-bandeau { background: var(--kine-erreur-fond); color: var(--kine-erreur-texte); }
    .attention { background: var(--kine-attention-fond); color: var(--kine-attention-texte); }
    .info { background: var(--kine-cours-fond); color: var(--kine-cours-texte); }
    .texte-attente { margin: 0 0 var(--kine-espace-3); color: var(--kine-texte-secondaire); }
    .principal-pec { margin-block: var(--kine-espace-3); }
    app-message-deblocage { margin-block-end: 0.75rem; }
    .erreur { color: var(--mat-sys-error); }
    .bloque { opacity: 0.7; border-style: dashed; }
    .raison { font-size: var(--kine-texte-petit); max-inline-size: 28rem; }
  `,
})
export class PecDetailComponent {
  /** Paramètre de route `:id` (withComponentInputBinding). */
  readonly id = input.required<string>();

  protected readonly store = inject(PecStore);
  protected readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly panneau = viewChild(FacturationPecPanneauComponent);
  protected readonly nom = nomPatient;
  protected readonly message = signal<string | null>(null);
  /** Facture CNAM active de la dernière lecture du panneau de facturation (kiné seul ; nulle pour la secrétaire, qui ne rouvre pas). */
  protected readonly factureCnam = signal<FactureRef | null>(null);
  /** Vrai dès que le panneau de facturation a lu la facture : avant, ou sans le droit (secrétaire), l'état de la facture est INCONNU (le stepper ne le devine pas). */
  protected readonly factureLue = signal(false);
  protected readonly rouvertureBloquee = computed(() => {
    const f = this.factureCnam();
    return !!f && f.type === 'FACTURE' && f.statut === 'EMISE';
  });
  protected readonly verrouillee = computed(() => pecVerrouillee(this.store.pec()?.statutCycle ?? ''));

  /** Stepper (U3b.1) : une table de décision, aucune règle ajoutée. */
  protected readonly vueEtapes = computed(() => {
    const p = this.store.pec();
    const f = this.factureCnam();
    const facture = this.auth.a('FACTURE_PEC_GERER') && this.factureLue() ? (this.rouvertureBloquee() ? 'ACTIVE' : 'AUCUNE') : 'INCONNUE';
    return etapesPec({
      cycle: p?.statutCycle ?? '', accord: p?.statutAccord ?? '', faites: p?.compteurs.faites ?? 0, autorisees: p?.nbAutorisees ?? 0, prescrites: p?.nbPrescrites ?? 0,
      facture, numeroFacture: f?.numeroAffiche,
      // S7a (D14) : l'étape « Déclaration » n'existe que pour un compte qui a DECLARATION_GERER (la secrétaire garde 4 étapes). Facture réelle SEULEMENT si le serveur le dit
      // explicitement (`essai: false`) : un champ absent est traité comme un essai, on ne propose jamais « Ajouter à une déclaration » dans le doute.
      ...(this.auth.a('DECLARATION_GERER') ? { declaration: { essai: f?.essai !== false, declaree: f?.declaration ?? null } } : {}),
    });
  });

  /** L'UNIQUE bouton principal de la fiche, choisi par le stepper. Sans le droit : « À faire par le kiné : ... » (garde unique dans `ProchaineAction`, D-128). */
  protected readonly principale = computed<ActionUi | null>(() => {
    const p = this.store.pec();
    if (!p) return null;
    const action = this.vueEtapes().action;
    const ecrire = { permission: 'PRISE_EN_CHARGE_ECRIRE', roleLibelleCle: 'pec.rolePrincipal.' + action } as const;
    const facturer = { permission: 'FACTURE_PEC_GERER', roleLibelleCle: 'pec.rolePrincipal.' + action } as const;
    switch (action) {
      case 'CONFIRMER':
        return this.verrouillee() ? null : {
          id: 'confirmer', libelleCle: 'pec.principal.CONFIRMER', ariaLabelCle: 'pec.actionLabel.confirmer', ariaLabelParametres: { code: p.code }, testid: 'pec-confirmer', ...ecrire,
          desactivee: this.store.occupe(), raisonCle: 'common.chargement', declencher: () => this.confirmer(),
        };
      case 'CORRIGER_ACCORD':
        return this.verrouillee() ? null : { id: 'corriger-accord', libelleCle: 'pec.principal.CORRIGER_ACCORD', testid: 'pec-corriger-accord', ...ecrire, declencher: () => this.ouvrirAccord() };
      case 'APERCU_FACTURE':
        return { id: 'apercu-facture', libelleCle: 'pec.principal.APERCU_FACTURE', testid: 'pec-apercu-facture', ...facturer, declencher: () => this.panneau()?.ouvrirGeneration() };
      case 'DECLARER':
        return {
          id: 'declarer', libelleCle: 'pec.principal.DECLARER', testid: 'pec-declarer', permission: 'DECLARATION_GERER', roleLibelleCle: 'pec.rolePrincipal.DECLARER',
          declencher: () => void this.router.navigate(['/declarations', 'a-declarer']),
        };
      case 'IMPRIMER_FACTURE':
        return { id: 'imprimer-facture', libelleCle: 'pec.principal.IMPRIMER_FACTURE', testid: 'pec-imprimer-facture', ...facturer, declencher: () => this.ouvrirFacture() };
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

  /** Premières actions de déblocage proposées par le panneau de facturation (PEC non confirmée, accord requis). */
  protected readonly lancerConfirmer = (): void => this.confirmer();
  protected readonly lancerAccord = (): void => this.ouvrirAccord();

  protected ouvrirFacture(): void {
    const f = this.factureCnam();
    if (f) void this.router.navigate(['/factures-pec', f.id]);
  }

  protected charger(): void {
    this.message.set(null);
    this.store.charger(this.id());
  }

  protected tarif(p: Pec): string {
    return formaterDt(p.tarifCnamMillimes);
  }

  protected nomResp(p: Pec): string {
    return nomPraticien(p.responsable);
  }

  /** Séances faites alors que l'accord est en attente : signal « sans accord » (S4-7), calculé à l'affichage. */
  protected sansAccord(p: Pec): number {
    return p.statutAccord === 'EN_ATTENTE' ? p.compteurs.faites : 0;
  }

  protected ouvrirAccord(): void {
    const pec = this.store.pec();
    if (!pec) return;
    this.dialog
      .open<AccordDialogComponent, AccordDialogData, AccordDialogResultat>(AccordDialogComponent, { width: '32rem', maxWidth: '96vw', data: { pec } })
      .afterClosed()
      .subscribe((r) => {
        if (!r) return;
        this.store.accorder(r.decision, r.nbAutorisees).subscribe(() => this.message.set('pec.message.accordEnregistre'));
      });
  }

  protected confirmer(): void {
    this.message.set(null);
    this.store.confirmer().subscribe(() => this.message.set('pec.message.confirmee'));
  }

  /** Moyens de se débloquer proposés dans le message : recharger CETTE PEC (le bouton garde son data-testid `pec-recharger`). */
  protected avecContexte(e: ErreurMetier): ErreurMetier {
    return { ...e, contexte: { ...e.contexte, recharger: () => this.charger(), lienRecharger: { testid: 'pec-recharger' } } };
  }

  protected rouvrir(): void {
    this.message.set(null);
    if (this.rouvertureBloquee()) {
      // La facture CNAM active est déjà connue : on affiche l'explication (PEC_FACTUREE) sans appeler le serveur.
      this.store.erreurAction.set({ erreur: { code: 'PEC_FACTUREE' }, champs: [] });
      return;
    }
    this.store.rouvrir().subscribe(() => this.message.set('pec.message.rouverte'));
  }

  protected rattacherSerie(): void {
    const pec = this.store.pec();
    if (!pec) return;
    this.dialog
      .open<RattacherSerieDialogComponent, RattacherSerieDialogData, Pec>(RattacherSerieDialogComponent, { width: '42rem', maxWidth: '96vw', data: { pec } })
      .afterClosed()
      .subscribe((p) => {
        if (!p) return;
        this.store.remplacer(p);
        this.message.set('pec.message.serieRattachee');
      });
  }
}
