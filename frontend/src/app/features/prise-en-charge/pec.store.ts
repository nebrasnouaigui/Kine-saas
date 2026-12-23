import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { EMPTY, Observable, catchError, defer, finalize, tap } from 'rxjs';
import { Subscription } from 'rxjs';
import { cleErreur, problemeDe } from '../../core/api/erreur.util';
import { ErreurMetier, erreurMetierDe } from '../../core/erreurs/erreur-metier';
import { DecisionAccord, Pec, PecResume } from '../../core/api/pec.models';
import { CODES_ERREUR_PEC, champsDe } from './erreurs-pec';
import { PecService } from './pec.service';

/** Erreur d'une action (accord, confirmation, réouverture) : message de déblocage et, le cas échéant, champs concernés (PEC_INCOMPLETE, PEC_FIGEE). */
export interface ErreurAction {
  erreur: ErreurMetier;
  champs: string[];
}

/**
 * État des écrans PEC (signals, ADR-011), une instance par écran. Rien n'est conservé ailleurs : les compteurs sont toujours ceux
 * de la dernière réponse du serveur (calculés, jamais stockés ni recalculés ici, ADR-024).
 */
@Injectable()
export class PecStore {
  private readonly service = inject(PecService);
  private appel: Subscription | null = null;

  readonly liste = signal<PecResume[]>([]);
  readonly listeChargee = signal(false);
  readonly pec = signal<Pec | null>(null);
  readonly chargement = signal(false);
  readonly introuvable = signal(false);
  readonly erreur = signal<string | null>(null);
  /** Une action d'écriture est en cours (évite le double clic). */
  readonly occupe = signal(false);
  readonly erreurAction = signal<ErreurAction | null>(null);

  constructor() {
    inject(DestroyRef).onDestroy(() => this.appel?.unsubscribe());
  }

  chargerListe(patientId: string): void {
    this.appel?.unsubscribe();
    this.chargement.set(true);
    this.erreur.set(null);
    this.appel = this.service.lister(patientId).subscribe({
      next: (l) => {
        this.liste.set(l);
        this.listeChargee.set(true);
        this.chargement.set(false);
      },
      error: (e: unknown) => {
        this.liste.set([]);
        this.listeChargee.set(true);
        this.chargement.set(false);
        this.erreur.set(cleErreur(e, CODES_ERREUR_PEC));
      },
    });
  }

  charger(id: string): void {
    this.appel?.unsubscribe();
    this.chargement.set(true);
    this.introuvable.set(false);
    this.erreur.set(null);
    this.erreurAction.set(null);
    this.appel = this.service.lire(id).subscribe({
      next: (p) => {
        this.pec.set(p);
        this.chargement.set(false);
      },
      error: (e: unknown) => {
        this.pec.set(null);
        this.chargement.set(false);
        if (problemeDe(e)?.code === 'RESSOURCE_INTROUVABLE') this.introuvable.set(true);
        else this.erreur.set(cleErreur(e, CODES_ERREUR_PEC));
      },
    });
  }

  /** Remplace la PEC affichée (après un rattachement par exemple) sans nouvel appel. */
  remplacer(p: Pec): void {
    this.pec.set(p);
  }

  accorder(decision: DecisionAccord, nbAutorisees: number | null): Observable<Pec> {
    const p = this.courante();
    return this.executer(this.service.enregistrerAccord(p.id, decision, nbAutorisees, p.version));
  }

  confirmer(): Observable<Pec> {
    const p = this.courante();
    return this.executer(this.service.confirmer(p.id, p.version));
  }

  rouvrir(): Observable<Pec> {
    const p = this.courante();
    return this.executer(this.service.rouvrir(p.id, p.version));
  }

  /** Exécute une écriture : succès => PEC remplacée ; échec => erreurAction (le flux se termine sans erreur pour l'appelant). */
  private executer(op: Observable<Pec>): Observable<Pec> {
    return defer(() => {
      this.occupe.set(true);
      this.erreurAction.set(null);
      return op;
    }).pipe(
      tap((p) => this.pec.set(p)),
      catchError((e: unknown) => {
        this.erreurAction.set({ erreur: erreurMetierDe(e, { raisons: { VERSION_CONFLICT: 'PEC' } }), champs: champsDe(e) });
        return EMPTY;
      }),
      finalize(() => this.occupe.set(false)),
    );
  }

  private courante(): Pec {
    const p = this.pec();
    if (!p) throw new Error('Aucune PEC chargée');
    return p;
  }
}
