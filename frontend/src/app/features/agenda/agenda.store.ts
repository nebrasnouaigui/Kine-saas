import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import { JourFerie, PraticienResume, RendezVous } from '../../core/api/agenda.models';
import { cleErreur } from '../../core/api/erreur.util';
import { JoursFeriesService } from '../../core/api/jours-feries.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { ajouterJours, aujourdhuiCabinet, jourDe, lundiDe } from '../../core/i18n/dates-cabinet';
import { AgendaService, CODES_ERREUR_AGENDA } from './agenda.service';

export type ModeAgenda = 'jour' | 'semaine';

export interface JourAgenda {
  jour: string;
  rdvs: RendezVous[];
  /** Libellé du jour férié du cabinet (S3b-3) ; nul si ce n'est pas un jour férié. */
  ferie: string | null;
  /** Séances actives (PLANIFIE ou EFFECTUE) posées un jour férié ; 0 sinon. Rien n'est masqué ni déplacé. */
  nbSeancesFerie: number;
}

/**
 * État de l'écran agenda (signals, ADR-011) : une instance par écran, rien n'est conservé ailleurs.
 * Les jours sont des dates DU CABINET (fuseau de CabinetStore) ; le serveur filtre par période et par praticien.
 */
@Injectable()
export class AgendaStore {
  private readonly service = inject(AgendaService);
  private readonly cabinet = inject(CabinetStore);
  private readonly feries = inject(JoursFeriesService);
  private appel: Subscription | null = null;
  private appelFeries: Subscription | null = null;

  /** U2.1 : sur téléphone (< 768 px) la vue Jour est la vue par défaut, la vue Semaine reste accessible ; au-delà, la semaine comme avant. */
  readonly mode = signal<ModeAgenda>(inject(ECRAN_MOBILE)() ? 'jour' : 'semaine');
  readonly jourRef = signal(aujourdhuiCabinet(this.cabinet.fuseau()));
  readonly praticienFiltre = signal<string | null>(null);
  readonly rendezVous = signal<RendezVous[]>([]);
  /** Jours fériés de la période affichée (S3b-3) ; vide si leur lecture échoue : l'agenda s'affiche quand même. */
  readonly joursFeries = signal<JourFerie[]>([]);
  readonly chargement = signal(false);
  readonly erreur = signal<string | null>(null);
  /** Vrai après la première réponse (évite d'afficher « aucun rendez-vous » avant d'avoir chargé). */
  readonly charge = signal(false);

  readonly periode = computed(() => {
    const ref = this.jourRef();
    if (this.mode() === 'jour') return { from: ref, to: ref };
    const lundi = lundiDe(ref);
    return { from: lundi, to: ajouterJours(lundi, 6) };
  });

  readonly jours = computed(() => {
    const { from } = this.periode();
    return Array.from({ length: this.mode() === 'jour' ? 1 : 7 }, (_, i) => ajouterJours(from, i));
  });

  /** Rendez-vous groupés par jour du cabinet, triés par heure de début. */
  readonly parJour = computed<JourAgenda[]>(() => {
    const fuseau = this.cabinet.fuseau();
    const liste = this.rendezVous();
    const feries = new Map(this.joursFeries().map((f) => [f.jour, f.libelle]));
    return this.jours().map((jour) => {
      const rdvs = liste.filter((r) => jourDe(r.debut, fuseau) === jour).sort((a, b) => a.debut.localeCompare(b.debut));
      const ferie = feries.get(jour) ?? null;
      const nbSeancesFerie = ferie === null ? 0 : rdvs.filter((r) => r.statut === 'PLANIFIE' || r.statut === 'EFFECTUE').length;
      return { jour, rdvs, ferie, nbSeancesFerie };
    });
  });

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      this.appel?.unsubscribe();
      this.appelFeries?.unsubscribe();
    });
  }

  precedent(): void {
    this.decaler(-1);
  }

  suivant(): void {
    this.decaler(1);
  }

  aujourdhui(): void {
    this.jourRef.set(aujourdhuiCabinet(this.cabinet.fuseau()));
    this.recharger();
  }

  basculer(mode: ModeAgenda): void {
    if (mode === this.mode()) return;
    this.mode.set(mode);
    this.recharger();
  }

  /** Positionne le jour de référence SANS charger (l'appelant décide) ; sert au premier affichage et après une création. */
  allerA(jour: string): void {
    this.jourRef.set(jour);
  }

  choisirPraticien(id: string | null): void {
    this.praticienFiltre.set(id);
    this.recharger();
  }

  /** Défaut du filtre (plan S3) : le praticien connecté s'il y a plusieurs praticiens ; sinon aucun filtre. Sans chargement. */
  appliquerFiltreParDefaut(moiId: string, praticiens: PraticienResume[]): void {
    if (praticiens.length > 1 && praticiens.some((p) => p.id === moiId)) this.praticienFiltre.set(moiId);
  }

  recharger(): void {
    this.appel?.unsubscribe();
    this.chargement.set(true);
    this.erreur.set(null);
    const { from, to } = this.periode();
    this.chargerFeries(from, to);
    this.appel = this.service.lister({ from, to, praticienId: this.praticienFiltre() ?? undefined }).subscribe({
      next: (l) => {
        this.rendezVous.set(l);
        this.chargement.set(false);
        this.charge.set(true);
      },
      error: (e: unknown) => {
        this.rendezVous.set([]);
        this.erreur.set(cleErreur(e, CODES_ERREUR_AGENDA));
        this.chargement.set(false);
        this.charge.set(true);
      },
    });
  }

  /** Remplace un rendez-vous modifié ; le retire de l'écran s'il sort de la période affichée. */
  remplacer(r: RendezVous): void {
    const fuseau = this.cabinet.fuseau();
    const dedans = this.jours().includes(jourDe(r.debut, fuseau));
    this.rendezVous.update((l) => (dedans ? l.map((x) => (x.id === r.id ? r : x)) : l.filter((x) => x.id !== r.id)));
  }

  /** Une requête bornée par la période ; un échec est ignoré (pas de bandeau, pas d'erreur d'agenda). */
  private chargerFeries(from: string, to: string): void {
    this.appelFeries?.unsubscribe();
    this.appelFeries = this.feries.lister(from, to).subscribe({
      next: (l) => this.joursFeries.set(l),
      error: () => this.joursFeries.set([]),
    });
  }

  private decaler(sens: 1 | -1): void {
    this.jourRef.update((j) => ajouterJours(j, sens * (this.mode() === 'jour' ? 1 : 7)));
    this.recharger();
  }
}
