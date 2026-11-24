import { Component, DestroyRef, computed, effect, inject, signal, untracked } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { Subscription } from 'rxjs';
import { AgendaService } from '../../features/agenda/agenda.service';
import { IconeComponent } from '../../shared/ui/icone.component';
import { NomIcone } from '../../shared/ui/icones';
import { RendezVous } from '../api/agenda.models';
import { AuthService } from '../auth/auth.service';
import { CabinetStore } from '../cabinet/cabinet.store';
import { aujourdhuiCabinet, formaterHeure, formaterJourLong } from '../i18n/dates-cabinet';
import { I18nService } from '../i18n/i18n.service';

/** Au plus 5 séances sur l'accueil : le reste est dans l'agenda (U1a.7). */
export const SEANCES_ACCUEIL_MAX = 5;

type NuanceAccueil = 'neutre' | 'succes' | 'attention';
const STATUTS: Record<string, { nuance: NuanceAccueil; icone: NomIcone; cle: string }> = {
  PLANIFIE: { nuance: 'neutre', icone: 'horloge', cle: 'statut.PLANIFIE' },
  EFFECTUE: { nuance: 'succes', icone: 'coche', cle: 'statut.EFFECTUE' },
  ABSENT: { nuance: 'attention', icone: 'alerte', cle: 'statut.ABSENT' },
  ANNULE: { nuance: 'neutre', icone: 'fermer', cle: 'statut.ANNULE' },
};
const STATUT_INCONNU = { nuance: 'neutre' as NuanceAccueil, icone: 'info' as NomIcone, cle: 'statut.INCONNU' };

interface Raccourci {
  testid: string;
  chemin: string;
  cle: string;
}

/**
 * Accueil (route /accueil, décision D2) : bonjour, date DU CABINET, séances du jour (agenda existant, aucune route d'API nouvelle) et raccourcis selon les droits.
 * Le statut est le mot de l'agenda actuel ; le module de statuts commun (S-UI-2) le remplacera.
 */
@Component({
  selector: 'app-accueil',
  imports: [RouterLink, TranslatePipe, MatButtonModule, IconeComponent],
  template: `
    <section class="accueil">
      <h1 data-testid="accueil-titre">{{ 'accueil.bienvenue' | translate: { nom: auth.moi()?.prenom || auth.moi()?.nom } }}</h1>
      <p class="date" data-testid="accueil-date">{{ dateLongue() }}</p>

      @if (peutLireAgenda()) {
        @if (erreur()) {
          <div class="message" role="alert" data-testid="accueil-erreur">
            <app-icone nom="erreur" />
            <span>{{ 'accueil.erreur' | translate }}</span>
            <button mat-stroked-button type="button" data-testid="accueil-reessayer" (click)="charger(jour())">{{ 'common.reessayer' | translate }}</button>
          </div>
        } @else if (seances(); as liste) {
          @if (liste.length === 0) {
            <div class="vide" data-testid="accueil-vide">
              <p>{{ 'accueil.vide.texte' | translate }} @if (auth.a('AGENDA_ECRIRE')) { {{ 'accueil.vide.planifier' | translate }} }</p>
              <a mat-flat-button routerLink="/agenda" data-testid="accueil-vide-action">
                {{ (auth.a('AGENDA_ECRIRE') ? 'accueil.vide.action.planifier' : 'accueil.vide.action.ouvrir') | translate }}
              </a>
            </div>
          } @else {
            <h2>{{ 'accueil.seancesDuJour' | translate }}</h2>
            <ul class="seances" data-testid="accueil-seances">
              @for (r of liste; track r.id) {
                <li class="carte" [class.fin]="r.statut === 'ANNULE'" [attr.data-testid]="'accueil-seance-' + r.id">
                  <div class="tete">
                    <span class="heure">{{ heure(r) }}</span>
                    <span [class]="'badge ' + statut(r).nuance" [attr.data-testid]="'accueil-statut-' + r.id">
                      <app-icone [nom]="statut(r).icone" />{{ statut(r).cle | translate }}
                    </span>
                  </div>
                  <span class="nom">{{ nomPatient(r) || ('audit.patient_indisponible' | translate) }}</span>
                  <a routerLink="/agenda" [attr.data-testid]="'accueil-seance-lien-' + r.id">{{ 'accueil.voirAgenda' | translate }}</a>
                </li>
              }
            </ul>
            @if (plusDeSeances()) {
              <a routerLink="/agenda" data-testid="accueil-voir-tout">{{ 'accueil.voirTout' | translate }}</a>
            }
          }
        } @else {
          <p class="secondaire" role="status">{{ 'common.chargement' | translate }}</p>
        }
      }

      @if (raccourcis().length > 0) {
        <h2>{{ 'accueil.raccourcis' | translate }}</h2>
        <div class="raccourcis">
          @for (c of raccourcis(); track c.testid; let premier = $first) {
            @if (premier) {
              <a mat-flat-button [routerLink]="c.chemin" [attr.data-testid]="c.testid">{{ c.cle | translate }}</a>
            } @else {
              <a mat-stroked-button [routerLink]="c.chemin" [attr.data-testid]="c.testid">{{ c.cle | translate }}</a>
            }
          }
        </div>
      }
    </section>
  `,
  styles: `
    .accueil { display: flex; flex-direction: column; gap: var(--kine-espace-3); padding: var(--kine-espace-4); max-inline-size: 40rem; margin-inline: auto; }
    h1 { margin: 0; font-size: var(--kine-titre-page); line-height: 1.2; }
    h2 { margin: 0; font-size: var(--kine-titre-section); }
    .date, .secondaire { margin: 0; font-size: var(--kine-texte-petit); color: var(--kine-texte-secondaire); }
    .seances { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--kine-espace-2); }
    .carte { display: flex; flex-direction: column; gap: var(--kine-espace-2); padding: var(--kine-espace-3); background: var(--kine-surface); border: 1px solid var(--kine-separateur); border-inline-start: 4px solid var(--kine-bord); border-radius: var(--kine-rayon); }
    .carte.fin { background: var(--kine-neutre-fond); }
    .tete { display: flex; align-items: center; justify-content: space-between; gap: var(--kine-espace-2); }
    .heure { font-weight: 700; }
    .nom { font-weight: 700; font-size: 1.125rem; }
    .carte.fin .nom { text-decoration: line-through; }
    .carte a { display: inline-flex; align-items: center; min-block-size: var(--kine-cible); }
    .badge { display: inline-flex; align-items: center; gap: var(--kine-espace-1); padding-inline: var(--kine-espace-2); min-block-size: 1.75rem; border: 1px solid; border-radius: var(--kine-rayon-pastille); font-size: var(--kine-texte-petit); font-weight: 600; white-space: nowrap; }
    .neutre { background: var(--kine-neutre-fond); color: var(--kine-neutre-texte); border-color: var(--kine-neutre-bord); }
    .succes { background: var(--kine-succes-fond); color: var(--kine-succes-texte); border-color: var(--kine-succes-bord); }
    .attention { background: var(--kine-attention-fond); color: var(--kine-attention-texte); border-color: var(--kine-attention-bord); }
    .message { display: flex; align-items: center; flex-wrap: wrap; gap: var(--kine-espace-2); padding: var(--kine-espace-3); background: var(--kine-erreur-fond); color: var(--kine-erreur-texte); border: 1px solid var(--kine-erreur-bord); border-radius: var(--kine-rayon); font-weight: 600; }
    .vide { display: flex; flex-direction: column; align-items: center; text-align: center; gap: var(--kine-espace-3); padding-block: var(--kine-espace-5); }
    .vide p { margin: 0; color: var(--kine-texte-secondaire); }
    .raccourcis { display: flex; flex-direction: column; gap: var(--kine-espace-2); }
  `,
})
export class AccueilComponent {
  protected readonly auth = inject(AuthService);
  private readonly cabinet = inject(CabinetStore);
  private readonly agenda = inject(AgendaService);
  private readonly i18n = inject(I18nService);
  private appel: Subscription | null = null;

  /** Jour du CABINET (E-7) : suit le fuseau quand il se charge après la connexion. */
  protected readonly jour = computed(() => aujourdhuiCabinet(this.cabinet.fuseau()));
  protected readonly dateLongue = computed(() => formaterJourLong(this.jour(), this.i18n.langue()));
  protected readonly peutLireAgenda = computed(() => this.auth.a('AGENDA_LIRE'));
  protected readonly erreur = signal(false);
  private readonly lues = signal<RendezVous[] | null>(null);
  private readonly triees = computed(() => [...(this.lues() ?? [])].sort((a, b) => a.debut.localeCompare(b.debut)));
  protected readonly seances = computed<RendezVous[] | null>(() => (this.lues() === null ? null : this.triees().slice(0, SEANCES_ACCUEIL_MAX)));
  protected readonly plusDeSeances = computed(() => (this.lues()?.length ?? 0) > SEANCES_ACCUEIL_MAX);

  protected readonly raccourcis = computed<Raccourci[]>(() => {
    const liste: Raccourci[] = [];
    if (this.auth.a('PATIENT_ECRIRE')) liste.push({ testid: 'raccourci-nouveau-patient', chemin: '/patients/nouveau', cle: 'accueil.raccourci.nouveauPatient' });
    if (this.auth.a('AGENDA_LIRE')) liste.push({ testid: 'raccourci-agenda', chemin: '/agenda', cle: 'accueil.raccourci.agenda' });
    if (this.auth.a('ENCAISSER')) liste.push({ testid: 'raccourci-caisse', chemin: '/caisse', cle: 'accueil.raccourci.caisse' });
    if (liste.length === 0 && this.auth.a('PATIENT_LIRE')) liste.push({ testid: 'raccourci-patients', chemin: '/patients', cle: 'accueil.raccourci.patients' });
    return liste;
  });

  constructor() {
    effect(() => {
      const jour = this.jour();
      if (!this.peutLireAgenda()) return;
      untracked(() => this.charger(jour));
    });
    inject(DestroyRef).onDestroy(() => this.appel?.unsubscribe());
  }

  protected charger(jour: string): void {
    this.appel?.unsubscribe();
    this.erreur.set(false);
    this.lues.set(null);
    this.appel = this.agenda.lister({ from: jour, to: jour }).subscribe({
      next: (r) => this.lues.set(r),
      error: () => this.erreur.set(true),
    });
  }

  protected heure(r: RendezVous): string {
    return formaterHeure(r.debut, this.cabinet.fuseau());
  }

  protected statut(r: RendezVous) {
    return STATUTS[r.statut] ?? STATUT_INCONNU;
  }

  protected nomPatient(r: RendezVous): string {
    return `${r.patient.prenom ?? ''} ${r.patient.nom ?? ''}`.trim();
  }
}
