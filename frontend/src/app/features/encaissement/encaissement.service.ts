import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Caisse, CorrigerRequest, Encaissement, ModePaiement, OuvrirEncaissement, PageEncaissement, PaiementEmis, PaiementRequest, Recu, SoldePatient,
} from '../../core/api/encaissement.models';
import { Facture } from '../../core/api/facture.models';
import { ErreurMetier } from '../../core/erreurs/erreur-metier';
import { API } from '../../core/auth/auth.service';

/** Codes d'erreur de premier niveau que les écrans d'encaissement et de facture savent traduire (error.<code>). */
export const CODES_ERREUR_ENCAISSEMENT: readonly string[] = [
  'VALIDATION_ERROR', 'ACCES_REFUSE', 'RESSOURCE_INTROUVABLE', 'VERSION_CONFLICT', 'CSRF_INVALIDE', 'NON_AUTHENTIFIE',
  'SEANCE_NON_EFFECTUEE', 'SEANCE_ENCAISSEE', 'SEANCE_FACTUREE', 'ENCAISSEMENT_ABANDONNE', 'DOCUMENT_NON_FACTURABLE', 'FACTURE_DEJA_ANNULEE',
  'ENCAISSEMENT_NON_CORRIGEABLE', 'PAIEMENT_DEJA_ANNULE',
];

/** Résultat de fermeture d'un dialogue dont l'écran parent est périmé (409 de concurrence) : le parent relit le détail et affiche l'erreur. */
export interface RechargementDemande {
  recharger: true;
  /** L'erreur à afficher dans le parent APRÈS relecture (S-UI-3a : message de déblocage, avec sa raison). */
  erreur: ErreurMetier;
}
export const estRechargement = (r: unknown): r is RechargementDemande => !!r && typeof r === 'object' && (r as RechargementDemande).recharger === true;
/** Codes qui prouvent que l'écran est périmé (l'état serveur a changé depuis sa lecture). */
export const CODES_ECRAN_PERIME: readonly string[] = ['PAIEMENT_DEJA_ANNULE', 'VERSION_CONFLICT', 'RESSOURCE_INTROUVABLE', 'ENCAISSEMENT_NON_CORRIGEABLE', 'ENCAISSEMENT_ABANDONNE', 'SEANCE_NON_EFFECTUEE'];

/** Client HTTP du contrat S6a (tag encaissement), ouvrir, lire, émettre la facture, payer, annuler un paiement, reçu, caisse, impayés, solde, corriger. Aucune donnée n'est conservée localement. */
@Injectable({ providedIn: 'root' })
export class EncaissementService {
  private readonly http = inject(HttpClient);

  /** Idempotent côté serveur (200 si déjà ouvert). `tarifTotalMillimes` nul ou absent : le serveur prend le tarif par défaut du cabinet. */
  ouvrir(rendezVousId: string, tarifTotalMillimes: number | null): Observable<Encaissement> {
    const corps: OuvrirEncaissement = tarifTotalMillimes === null ? { rendezVousId } : { rendezVousId, tarifTotalMillimes };
    return this.http.post<Encaissement>(`${API}/encaissements`, corps);
  }

  lire(id: string): Observable<Encaissement> {
    return this.http.get<Encaissement>(`${API}/encaissements/${encodeURIComponent(id)}`);
  }

  /** Idempotent : une redemande renvoie la même facture sans consommer de numéro. Refusé pour un document RECU (409 DOCUMENT_NON_FACTURABLE). */
  emettreFacture(id: string): Observable<Facture> {
    return this.http.post<Facture>(`${API}/encaissements/${encodeURIComponent(id)}/facture`, {});
  }

  /** T4. Montant en millimes entiers (1 au solde), mode fixe, `version` de l'encaissement. Renvoie le paiement, le reçu OU la facture, et l'encaissement à jour. */
  payer(id: string, montantMillimes: number, mode: ModePaiement, version: number): Observable<PaiementEmis> {
    const corps: PaiementRequest = { montantMillimes, mode, version };
    return this.http.post<PaiementEmis>(`${API}/encaissements/${encodeURIComponent(id)}/paiements`, corps);
  }

  /** T5, permission ENCAISSEMENT_ANNULER. Écriture inverse : rien n'est supprimé, le reçu passe ANNULE. */
  annulerPaiement(paiementId: string): Observable<PaiementEmis> {
    return this.http.post<PaiementEmis>(`${API}/paiements/${encodeURIComponent(paiementId)}/annulation`, {});
  }

  lireRecu(id: string): Observable<Recu> {
    return this.http.get<Recu>(`${API}/recus/${encodeURIComponent(id)}`);
  }

  /** T6. `date` (yyyy-MM-dd, jour du cabinet) absente : aujourd'hui côté serveur. */
  caisse(date?: string): Observable<Caisse> {
    const params = date ? new HttpParams().set('date', date) : undefined;
    return this.http.get<Caisse>(`${API}/caisse`, { params });
  }

  /** T7. Impayés : encaissements OUVERTS dont le solde est supérieur à 0 (liste paginée côté serveur). */
  impayes(page: number, size: number, patientId?: string | null): Observable<PageEncaissement> {
    let params = new HttpParams().set('soldeRestant', true).set('page', page).set('size', size);
    if (patientId) params = params.set('patientId', patientId);
    return this.http.get<PageEncaissement>(`${API}/encaissements`, { params });
  }

  solde(patientId: string): Observable<SoldePatient> {
    return this.http.get<SoldePatient>(`${API}/patients/${encodeURIComponent(patientId)}/solde`);
  }

  /** T8, permission ENCAISSEMENT_ANNULER. Re-fige l'instantané ; 409 ENCAISSEMENT_NON_CORRIGEABLE tant qu'un paiement non annulé ou une facture active existe. */
  corriger(id: string, version: number, tarifTotalMillimes: number | null): Observable<Encaissement> {
    const corps: CorrigerRequest = tarifTotalMillimes === null ? { version } : { version, tarifTotalMillimes };
    return this.http.post<Encaissement>(`${API}/encaissements/${encodeURIComponent(id)}/corriger`, corps);
  }
}
