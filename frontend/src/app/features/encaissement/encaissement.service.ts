import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Encaissement, OuvrirEncaissement } from '../../core/api/encaissement.models';
import { Facture } from '../../core/api/facture.models';
import { API } from '../../core/auth/auth.service';

/** Codes d'erreur de premier niveau que les écrans d'encaissement et de facture savent traduire (error.<code>). */
export const CODES_ERREUR_ENCAISSEMENT: readonly string[] = [
  'VALIDATION_ERROR', 'ACCES_REFUSE', 'RESSOURCE_INTROUVABLE', 'VERSION_CONFLICT', 'CSRF_INVALIDE', 'NON_AUTHENTIFIE',
  'SEANCE_NON_EFFECTUEE', 'SEANCE_ENCAISSEE', 'SEANCE_FACTUREE', 'ENCAISSEMENT_ABANDONNE', 'DOCUMENT_NON_FACTURABLE', 'FACTURE_DEJA_ANNULEE',
  'ENCAISSEMENT_NON_CORRIGEABLE', 'PAIEMENT_DEJA_ANNULE',
];

/** Client HTTP du contrat S6a (tag encaissement), lot 1 : ouvrir, lire, émettre la facture. Aucune donnée n'est conservée localement. */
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
}
