import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { RouterLink } from '@angular/router';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { Declaration, LigneDeclaration, MAX_FACTURES_PAR_DECLARATION } from '../../core/api/declaration.models';
import { problemeDe } from '../../core/api/erreur.util';
import { AuthService } from '../../core/auth/auth.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { FormatJourPipe, formaterDate } from '../../core/i18n/format-date.pipe';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { ReferentielStore } from '../../core/referentiel/referentiel.store';
import { actionDeclaration, bureauModifiable, declarationModifiable, statutDeclaration } from '../../core/statuts/statut-declaration';
import { BureauCnamPipe } from '../../shared/bureau-cnam/bureau-cnam.pipe';
import { DtPipe } from '../../shared/montant/dt.pipe';
import { NumeroDocumentComponent } from '../../shared/numero-document/numero-document.component';
import { ActionUi } from '../../shared/ui/action-ui';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';
import { ProchaineActionComponent } from '../../shared/ui/prochaine-action.component';
import { optionsDialogue } from '../../shared/ui/options-dialogue';
import { StatutBadgeComponent } from '../../shared/ui/statut-badge.component';
import { AjouterFacturesDialogComponent, AjouterFacturesDialogData } from './ajouter-factures-dialog.component';
import { BureauDeclarationDialogComponent, BureauDeclarationDialogData } from './bureau-declaration-dialog.component';
import { DeclarationService } from './declaration.service';

/**
 * Détail d'une déclaration (L1.3, L1.6, L1.12) : titre (code DEC ou « Brouillon du jj/mm/aaaa »), statut en mots (`core/statuts/statut-declaration`), bureau, résumé (nombre,
 * TTC, HT, TVA : TOUJOURS les valeurs du serveur, jamais recalculées ici) et tableau des factures triées par numéro. Sous 768 px le tableau devient une liste de cartes.
 * Brouillon : UN bouton principal « Ajouter des factures » (désactivé avec sa raison à 200 factures), « Changer le bureau » tant qu'il est vide, « Retirer » par facture
 * (réversible : la facture redevient « à déclarer », pas de boîte de confirmation). Confirmée ou plus : aucune écriture proposée, une phrase le dit. Le serveur reste l'autorité (409).
 */
@Component({
  selector: 'app-declaration-detail',
  imports: [BureauCnamPipe, ComptagePipe, DtPipe, ErreurMetierComponent, FormatJourPipe, MatButtonModule, MatProgressBarModule, NumeroDocumentComponent, ProchaineActionComponent, RouterLink, StatutBadgeComponent, TranslatePipe],
  template: `
    @if (chargement()) {
      <mat-progress-bar mode="indeterminate" [attr.aria-label]="'common.chargement' | translate" data-testid="declaration-chargement" />
    }
    @if (introuvable()) {
      <p role="alert" data-testid="declaration-introuvable">{{ 'error.RESSOURCE_INTROUVABLE' | translate }}</p>
      <a mat-button routerLink="/declarations" data-testid="declaration-retour-liste">{{ 'declaration.detail.introuvableRetour' | translate }}</a>
    } @else if (erreurChargement(); as e) {
      <app-erreur-metier [erreur]="e" testid="declaration-chargement-erreur" />
      <button mat-button type="button" (click)="charger()" data-testid="declaration-reessayer">{{ 'common.reessayer' | translate }}</button>
    } @else if (declaration(); as d) {
      <p class="retour"><a routerLink="/declarations" data-testid="declaration-retour">{{ 'declaration.detail.retour' | translate }}</a></p>
      <header class="entete">
        <h1 data-testid="declaration-titre">
          @if (d.codeAffiche) {
            <bdi dir="ltr">{{ d.codeAffiche }}</bdi>
          } @else {
            {{ 'declaration.brouillonDu' | translate: { date: jour(d.creeeLe) } }}
          }
        </h1>
        <span data-testid="declaration-statut"><app-statut-badge [libelleCle]="statut().libelleCle" [nuance]="statut().nuance" [code]="statut().code" /></span>
      </header>
      <p class="sous-titre">
        <span>{{ 'declaration.bureau' | translate }} : <bdi data-testid="declaration-bureau">{{ d.bureauCnam | bureauCnam: nomBureau(d.bureauCnam) }}</bdi></span>
        <span data-testid="declaration-creee">{{ (d.creeParNom ? 'declaration.creeePar' : 'declaration.creeeLe') | translate: { date: jour(d.creeeLe), nom: d.creeParNom } }}</span>
      </p>

      @if (d.avertissements.includes('BUREAU_CNAM_INCONNU')) {
        <p class="bandeau attention" data-nuance="attention" role="status" data-testid="declaration-avertissement-bureau">{{ 'avertissement.BUREAU_CNAM_INCONNU' | translate }}</p>
      }

      <section class="carte" [attr.aria-label]="'declaration.detail.resume' | translate">
        <h2>{{ 'declaration.detail.resume' | translate }}</h2>
        <dl class="resume">
          <div><dt>{{ 'declaration.detail.factures' | translate }}</dt><dd data-testid="declaration-resume-nb">{{ ('declaration.nbFactures' | comptage: d.resume.nbFactures) | translate: { n: d.resume.nbFactures } }}</dd></div>
          <div class="ttc"><dt>{{ 'declaration.detail.ttc' | translate }}</dt><dd data-testid="declaration-resume-ttc"><bdi dir="ltr" class="montant">{{ d.resume.totalTtcMillimes | dt }}</bdi></dd></div>
          <div><dt>{{ 'declaration.detail.ht' | translate }}</dt><dd data-testid="declaration-resume-ht"><bdi dir="ltr" class="montant">{{ d.resume.totalHtMillimes | dt }}</bdi></dd></div>
          <div><dt>{{ 'declaration.detail.tva' | translate }}</dt><dd data-testid="declaration-resume-tva"><bdi dir="ltr" class="montant">{{ d.resume.totalTvaMillimes | dt }}</bdi></dd></div>
        </dl>
        <p class="aide" data-testid="declaration-resume-aide">{{ 'declaration.detail.resumeAide' | translate }}</p>
        <p class="aide" data-testid="declaration-compteur">{{ 'declaration.detail.compteur' | translate: { n: d.resume.nbFactures, max: max } }}</p>
      </section>

      <div aria-live="polite">
        @if (message(); as m) {
          <p class="bandeau info" role="status" data-testid="declaration-message">{{ m.cle | translate: m.parametres }}</p>
        }
        @if (erreur(); as e) {
          <app-erreur-metier [erreur]="e" testid="declaration-erreur" />
        }
      </div>

      @if (modifiable()) {
        @if (pleine()) {
          <p class="bandeau attention" data-nuance="attention" data-testid="declaration-pleine">{{ 'declaration.detail.pleine' | translate: { max: max } }}</p>
        }
        <app-prochaine-action class="principal" [principale]="principale()" [secondaires]="secondaires()" />
      } @else {
        <p class="bandeau neutre" data-testid="declaration-figee">{{ 'declaration.detail.figee' | translate }}</p>
      }

      @if (d.lignes.length === 0) {
        <section class="vide" data-testid="declaration-lignes-vide">
          <h2>{{ 'declaration.detail.lignesVide' | translate }}</h2>
          @if (modifiable()) {
            <p>{{ 'declaration.detail.lignesVideTexte' | translate: { bureau: d.bureauCnam } }}</p>
          }
        </section>
      } @else if (mobile()) {
        <ul class="cartes" data-testid="declaration-cartes">
          @for (l of d.lignes; track l.factureId) {
            <li class="carte-ligne" [attr.data-testid]="'declaration-carte-' + l.factureId">
              <div class="haut">
                <strong>{{ l.clientNom }}</strong>
                <bdi dir="ltr" class="montant">{{ l.totalTtcMillimes | dt }}</bdi>
              </div>
              <dl class="details">
                <div><dt>{{ 'declaration.detail.col.pec' | translate }}</dt><dd><bdi dir="ltr">{{ l.pecCode }}</bdi></dd></div>
                <div><dt>{{ 'declaration.detail.col.numero' | translate }}</dt><dd><app-numero-document [numero]="l.numeroAffiche" /></dd></div>
                <div><dt>{{ 'declaration.detail.col.date' | translate }}</dt><dd>{{ l.dateEmission | formatJour }}</dd></div>
                <div><dt>{{ 'declaration.detail.col.premiere' | translate }}</dt><dd>{{ l.datePremiereSeance | formatJour }}</dd></div>
                <div><dt>{{ 'declaration.detail.col.derniere' | translate }}</dt><dd>{{ l.dateDerniereSeance | formatJour }}</dd></div>
                <div><dt>{{ 'declaration.detail.col.seances' | translate }}</dt><dd><bdi dir="ltr">{{ l.nbSeances }}</bdi></dd></div>
                <div><dt>{{ 'declaration.detail.col.frequence' | translate }}</dt><dd>{{ frequence(l) }}</dd></div>
              </dl>
              @if (modifiable() && peutEcrire()) {
                <button mat-stroked-button type="button" [disabled]="occupe()" (click)="retirer(l)" [attr.aria-label]="'declaration.detail.retirerLabel' | translate: { numero: l.numeroAffiche }" [attr.data-testid]="'declaration-retirer-' + l.factureId">{{ 'declaration.detail.retirer' | translate }}</button>
              }
            </li>
          }
        </ul>
      } @else {
        <table class="tableau" data-testid="declaration-tableau">
          <caption class="lecteur">{{ 'declaration.detail.tableau' | translate }}</caption>
          <thead>
            <tr>
              <th scope="col">{{ 'declaration.detail.col.patient' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.pec' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.numero' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.date' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.premiere' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.derniere' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.seances' | translate }}</th>
              <th scope="col">{{ 'declaration.detail.col.frequence' | translate }}</th>
              <th scope="col" class="droite">{{ 'declaration.detail.col.total' | translate }}</th>
              <th scope="col"><span class="lecteur">{{ 'declaration.detail.col.action' | translate }}</span></th>
            </tr>
          </thead>
          <tbody>
            @for (l of d.lignes; track l.factureId) {
              <tr [attr.data-testid]="'declaration-ligne-' + l.factureId">
                <th scope="row" class="patient">{{ l.clientNom }}</th>
                <td><bdi dir="ltr">{{ l.pecCode }}</bdi></td>
                <td><app-numero-document [numero]="l.numeroAffiche" /></td>
                <td>{{ l.dateEmission | formatJour }}</td>
                <td>{{ l.datePremiereSeance | formatJour }}</td>
                <td>{{ l.dateDerniereSeance | formatJour }}</td>
                <td><bdi dir="ltr">{{ l.nbSeances }}</bdi></td>
                <td>{{ frequence(l) }}</td>
                <td class="droite"><bdi dir="ltr" class="montant">{{ l.totalTtcMillimes | dt }}</bdi></td>
                <td>
                  @if (modifiable() && peutEcrire()) {
                    <button mat-stroked-button type="button" [disabled]="occupe()" (click)="retirer(l)" [attr.aria-label]="'declaration.detail.retirerLabel' | translate: { numero: l.numeroAffiche }" [attr.data-testid]="'declaration-retirer-' + l.factureId">{{ 'declaration.detail.retirer' | translate }}</button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    }
  `,
  styles: `
    :host { display: block; padding: var(--kine-espace-4); max-inline-size: 72rem; }
    h1 { margin: 0; font-size: var(--kine-titre-page); }
    h2 { margin: 0 0 var(--kine-espace-2); font-size: var(--kine-titre-section); }
    .retour { margin-block: 0 var(--kine-espace-2); }
    .entete { display: flex; flex-wrap: wrap; align-items: center; gap: var(--kine-espace-2) var(--kine-espace-3); }
    .sous-titre { display: flex; flex-wrap: wrap; gap: var(--kine-espace-1) var(--kine-espace-4); margin-block: var(--kine-espace-2) var(--kine-espace-3); color: var(--kine-texte-secondaire); }
    .carte { border: 1px solid var(--kine-separateur); border-radius: var(--kine-rayon); padding: var(--kine-espace-3); margin-block-end: var(--kine-espace-3); background: var(--kine-surface); }
    .resume { display: grid; grid-template-columns: repeat(auto-fit, minmax(9rem, 1fr)); gap: var(--kine-espace-2) var(--kine-espace-4); margin: 0; }
    .resume dt { font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire); }
    .resume dd { margin: 0; font-weight: 700; }
    .ttc dd { font-size: 1.25rem; }
    .montant { font-variant-numeric: tabular-nums; unicode-bidi: isolate; }
    .aide { margin: var(--kine-espace-2) 0 0; color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .bandeau { padding: var(--kine-espace-3); border-radius: var(--kine-rayon); border-inline-start: 4px solid; margin-block-end: var(--kine-espace-3); }
    .info { background: var(--kine-cours-fond); color: var(--kine-cours-texte); }
    .attention { background: var(--kine-attention-fond); color: var(--kine-attention-texte); }
    .neutre { background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); border-color: var(--kine-neutre-bord); }
    .principal { margin-block-end: var(--kine-espace-3); }
    app-erreur-metier { margin-block-end: var(--kine-espace-3); }
    .vide { padding: var(--kine-espace-4); border: 1px dashed var(--kine-neutre-bord); border-radius: var(--kine-rayon); background: var(--kine-neutre-fond); text-align: center; }
    .vide p { margin: 0; color: var(--kine-texte-secondaire); }
    .tableau { inline-size: 100%; border-collapse: collapse; }
    .tableau th, .tableau td { padding: var(--kine-espace-2); text-align: start; border-block-end: 1px solid var(--kine-separateur); vertical-align: middle; }
    .tableau thead th { font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire); font-weight: 600; }
    .tableau .droite { text-align: end; }
    .tableau .patient { font-weight: 600; }
    .lecteur { position: absolute; inline-size: 1px; block-size: 1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
    .tableau button, .cartes button { min-block-size: var(--kine-cible); }
    .cartes { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--kine-espace-2); }
    .carte-ligne { border: 1px solid var(--kine-separateur); border-radius: var(--kine-rayon); padding: var(--kine-espace-3); display: grid; gap: var(--kine-espace-2); background: var(--kine-surface); }
    .haut { display: flex; justify-content: space-between; align-items: baseline; gap: var(--kine-espace-2); flex-wrap: wrap; }
    .details { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--kine-espace-1) var(--kine-espace-3); margin: 0; }
    .details dt { font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire); }
    .details dd { margin: 0; overflow-wrap: anywhere; }
  `,
})
export class DeclarationDetailComponent {
  /** Paramètre de route `:id` (withComponentInputBinding). */
  readonly id = input.required<string>();

  private readonly service = inject(DeclarationService);
  private readonly auth = inject(AuthService);
  private readonly i18n = inject(TranslateService);
  private readonly dialog = inject(MatDialog);
  private readonly cabinet = inject(CabinetStore);
  private readonly referentiel = inject(ReferentielStore);
  protected readonly mobile = inject(ECRAN_MOBILE);
  protected readonly max = MAX_FACTURES_PAR_DECLARATION;

  protected readonly declaration = signal<Declaration | null>(null);
  protected readonly chargement = signal(false);
  protected readonly introuvable = signal(false);
  protected readonly erreurChargement = signal<ErreurMetier | null>(null);
  protected readonly erreur = signal<ErreurMetier | null>(null);
  protected readonly message = signal<{ cle: string; parametres?: Record<string, unknown> } | null>(null);
  protected readonly occupe = signal(false);
  private sequence = 0;

  protected readonly statut = computed(() => statutDeclaration(this.declaration()?.statut ?? ''));
  protected readonly modifiable = computed(() => declarationModifiable(this.declaration()?.statut ?? ''));
  protected readonly pleine = computed(() => (this.declaration()?.resume.nbFactures ?? 0) >= MAX_FACTURES_PAR_DECLARATION);
  protected readonly peutEcrire = computed(() => this.auth.a('DECLARATION_GERER'));

  /** UN seul bouton principal (statut-declaration) ; « Changer le bureau » seulement pour un brouillon vide. Le droit manquant est géré par `ProchaineAction` (D-128). */
  protected readonly principale = computed<ActionUi | null>(() => {
    const d = this.declaration();
    if (!d || actionDeclaration(d.statut) !== 'AJOUTER_FACTURES') return null;
    return {
      id: 'ajouter', libelleCle: 'declaration.detail.ajouter', roleLibelleCle: 'declaration.detail.roleAjouter', testid: 'declaration-ajouter', permission: 'DECLARATION_GERER',
      desactivee: this.pleine(), raisonCle: 'declaration.detail.pleineCourt', declencher: () => this.ouvrirAjout(),
    };
  });
  protected readonly secondaires = computed<ActionUi[]>(() => {
    const d = this.declaration();
    if (!d || !bureauModifiable(d.statut, d.resume.nbFactures)) return [];
    return [{ id: 'changer-bureau', libelleCle: 'declaration.detail.changerBureau', testid: 'declaration-changer-bureau', permission: 'DECLARATION_GERER', declencher: () => this.ouvrirBureau() }];
  });

  constructor() {
    this.referentiel.charger();
    effect(() => {
      this.id();
      untracked(() => this.charger());
    });
  }

  protected charger(): void {
    const numero = ++this.sequence;
    this.chargement.set(true);
    this.introuvable.set(false);
    this.erreurChargement.set(null);
    this.erreur.set(null);
    this.service.lire(this.id()).subscribe({
      next: (d) => {
        if (numero !== this.sequence) return;
        this.chargement.set(false);
        this.declaration.set(d);
      },
      error: (e: unknown) => {
        if (numero !== this.sequence) return;
        this.chargement.set(false);
        if (problemeDe(e)?.code === 'RESSOURCE_INTROUVABLE') this.introuvable.set(true);
        else this.erreurChargement.set(erreurMetierDe(e));
      },
    });
  }

  protected nomBureau(code: string): string | null {
    return this.referentiel.nomDuBureau(code);
  }

  /** Jour du cabinet (dd/MM/yyyy) d'un instant. */
  protected jour(instant: string): string {
    return formaterDate(instant, false, this.cabinet.fuseau()).slice(0, 10);
  }

  protected frequence(l: LigneDeclaration): string {
    return l.frequenceParSemaine ? this.traduire('pec.frequenceValeur', { n: l.frequenceParSemaine }) : '-';
  }

  private traduire(cle: string, parametres: Record<string, unknown>): string {
    return this.i18n.instant(cle, parametres) as string;
  }

  protected retirer(l: LigneDeclaration): void {
    const d = this.declaration();
    if (!d || this.occupe()) return;
    this.occupe.set(true);
    this.erreur.set(null);
    this.message.set(null);
    this.service.retirer(d.id, l.factureId).subscribe({
      next: (apres) => {
        this.occupe.set(false);
        this.declaration.set(apres);
        this.message.set({ cle: 'declaration.detail.retiree', parametres: { numero: l.numeroAffiche } });
      },
      error: (e: unknown) => {
        this.occupe.set(false);
        this.erreur.set(this.avecRechargement(erreurMetierDe(e)));
      },
    });
  }

  protected ouvrirAjout(): void {
    const d = this.declaration();
    if (!d) return;
    const data: AjouterFacturesDialogData = { declaration: d };
    this.dialog
      .open<AjouterFacturesDialogComponent, AjouterFacturesDialogData, Declaration>(AjouterFacturesDialogComponent, { ...optionsDialogue(this.mobile()), data })
      .afterClosed()
      .subscribe((apres) => {
        if (!apres) return;
        const ajoutees = apres.resume.nbFactures - d.resume.nbFactures;
        this.declaration.set(apres);
        this.erreur.set(null);
        this.message.set({ cle: ajoutees >= 2 ? 'declaration.detail.ajoutees.plusieurs' : 'declaration.detail.ajoutees.une', parametres: { n: ajoutees } });
      });
  }

  protected ouvrirBureau(): void {
    const d = this.declaration();
    if (!d) return;
    const data: BureauDeclarationDialogData = { mode: 'changer', declaration: d };
    this.dialog
      .open<BureauDeclarationDialogComponent, BureauDeclarationDialogData, Declaration>(BureauDeclarationDialogComponent, { ...optionsDialogue(this.mobile()), data })
      .afterClosed()
      .subscribe((apres) => {
        if (!apres) return;
        this.declaration.set(apres);
        this.erreur.set(null);
        this.message.set({ cle: 'declaration.detail.bureauChange' });
      });
  }

  /** « Recharger » relit CETTE déclaration sans quitter la page (erreurs d'état périmé). */
  private avecRechargement(e: ErreurMetier): ErreurMetier {
    return { ...e, contexte: { ...e.contexte, recharger: () => this.charger() } };
  }
}
