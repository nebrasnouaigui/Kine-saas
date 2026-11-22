import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { FacturationPec } from '../../core/api/facture-pec.models';
import { API } from '../../core/auth/auth.service';

/** Codes d'erreur de premier niveau que les écrans de mémoire et de facturation PEC savent traduire (error.<code>). */
export const CODES_ERREUR_FACTURE_PEC: readonly string[] = [
  'VALIDATION_ERROR', 'ACCES_REFUSE', 'RESSOURCE_INTROUVABLE', 'CSRF_INVALIDE', 'NON_AUTHENTIFIE',
  'PEC_NON_CONFIRMEE', 'ACCORD_REQUIS', 'TARIF_PEC_MANQUANT', 'AUCUNE_SEANCE_FACTURABLE', 'LISTE_SEANCES_CHANGEE', 'PEC_VERROUILLEE', 'PEC_FACTUREE',
];

/**
 * Client HTTP du contrat 0.9.0 (tag facturation-pec), lot 1 : aperçu seulement (GET /pec/{id}/facturation, permission FACTURE_PEC_GERER).
 * La génération (POST /pec/{id}/facture) arrive avec T3 : aucune méthode d'écriture avant.
 */
@Injectable({ providedIn: 'root' })
export class FacturePecService {
  private readonly http = inject(HttpClient);

  apercu(pecId: string): Observable<FacturationPec> {
    return this.http.get<FacturationPec>(`${API}/pec/${encodeURIComponent(pecId)}/facturation`);
  }
}
