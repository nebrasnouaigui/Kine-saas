import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, finalize, tap } from 'rxjs';
import { ModifierParametresCabinet, ParametresCabinet } from '../api/agenda.models';
import { API } from '../auth/auth.service';
import { FUSEAU_PAR_DEFAUT } from '../i18n/dates-cabinet';

export const DUREE_DEFAUT_INITIALE = 30;
/** 7 % : défaut à la création d'un cabinet (points de base). */
export const TVA_DEFAUT_BP = 700;
/** Défaut du seuil « à déclarer » (le serveur est l'autorité : même valeur que `Cabinet.SEUIL_DECLARATION_DEFAUT_JOURS`). */
export const SEUIL_DECLARATION_DEFAUT_JOURS = 30;

/**
 * Paramètres du cabinet utiles à l'affichage (E-7) : fuseau (lecture seule), durée de séance par défaut et, depuis S6a, paramètres de facturation
 * (TVA, tarif par défaut, identifiant fiscal, adresse, mode essai).
 * Chargé après la connexion (GET /cabinet/parametres, permission AGENDA_LIRE) ; en mémoire seulement, vidé à la déconnexion.
 */
@Injectable({ providedIn: 'root' })
export class CabinetStore {
  private readonly http = inject(HttpClient);
  private enCours = false;

  readonly fuseau = signal(FUSEAU_PAR_DEFAUT);
  readonly dureeSeanceDefautMinutes = signal(DUREE_DEFAUT_INITIALE);
  readonly tauxTvaBp = signal(TVA_DEFAUT_BP);
  readonly tarifSeanceDefautMillimes = signal<number | null>(null);
  readonly identifiantFiscal = signal('');
  readonly adresse = signal('');
  /** Faux = mode essai : le bandeau l'affiche et les documents émis sont sans valeur fiscale. */
  readonly facturationReelle = signal(false);
  /** S7a : seuil d'alerte « à déclarer » en jours (1 à 365). */
  readonly seuilAlerteDeclarationJours = signal(SEUIL_DECLARATION_DEFAUT_JOURS);
  readonly charge = signal(false);

  /** Idempotent : sans effet si déjà chargé ou en cours de chargement ; une erreur autorise un nouvel essai. */
  charger(): void {
    if (this.charge() || this.enCours) return;
    this.enCours = true;
    this.http
      .get<ParametresCabinet>(`${API}/cabinet/parametres`)
      .pipe(finalize(() => (this.enCours = false)))
      .subscribe({ next: (p) => this.appliquer(p), error: () => undefined });
  }

  appliquer(p: ParametresCabinet): void {
    this.fuseau.set(p.fuseau || FUSEAU_PAR_DEFAUT);
    this.dureeSeanceDefautMinutes.set(p.dureeSeanceDefautMinutes);
    this.tauxTvaBp.set(p.tauxTvaBp ?? TVA_DEFAUT_BP);
    this.tarifSeanceDefautMillimes.set(p.tarifSeanceDefautMillimes ?? null);
    this.identifiantFiscal.set(p.identifiantFiscal ?? '');
    this.adresse.set(p.adresse ?? '');
    this.facturationReelle.set(p.facturationReelle ?? false);
    this.seuilAlerteDeclarationJours.set(p.seuilAlerteDeclarationJours ?? SEUIL_DECLARATION_DEFAUT_JOURS);
    this.charge.set(true);
  }

  /** PATCH (permission CABINET_PARAMETRER) : sans effet rétroactif sur les séries existantes (côté serveur). */
  modifierDuree(dureeSeanceDefautMinutes: number): Observable<ParametresCabinet> {
    return this.modifier({ dureeSeanceDefautMinutes });
  }

  /** PATCH partiel (S6a) : seuls les champs fournis sont envoyés ; la réponse est le nouvel état complet. */
  modifier(champs: ModifierParametresCabinet): Observable<ParametresCabinet> {
    return this.http.patch<ParametresCabinet>(`${API}/cabinet/parametres`, champs).pipe(tap((p) => this.appliquer(p)));
  }

  /** Déconnexion : retour aux valeurs par défaut (les mêmes que `appliquer` sur des paramètres vides). */
  vider(): void {
    this.appliquer({ fuseau: FUSEAU_PAR_DEFAUT, dureeSeanceDefautMinutes: DUREE_DEFAUT_INITIALE });
    this.charge.set(false);
  }
}
