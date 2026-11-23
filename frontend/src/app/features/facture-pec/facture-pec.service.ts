import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { FacturationPec, FacturePec, GenererFacturePecRequest } from '../../core/api/facture-pec.models';
import { AvoirRequest, MotifAvoir } from '../../core/api/facture.models';
import { API } from '../../core/auth/auth.service';

/** Codes d'erreur de premier niveau que les écrans de mémoire et de facturation PEC savent traduire (error.<code>). */
export const CODES_ERREUR_FACTURE_PEC: readonly string[] = [
  'VALIDATION_ERROR', 'ACCES_REFUSE', 'RESSOURCE_INTROUVABLE', 'CSRF_INVALIDE', 'NON_AUTHENTIFIE',
  'PEC_NON_CONFIRMEE', 'ACCORD_REQUIS', 'TARIF_PEC_MANQUANT', 'AUCUNE_SEANCE_FACTURABLE', 'LISTE_SEANCES_CHANGEE', 'PEC_VERROUILLEE', 'PEC_FACTUREE',
  'FACTURE_DEJA_ANNULEE', 'SEANCE_FACTUREE',
];

/** Résultat de la génération : 201 = facture créée, 200 = la facture existait déjà (même facture, aucun numéro consommé). */
export interface ResultatGeneration {
  facture: FacturePec;
  dejaGeneree: boolean;
}

/**
 * Client HTTP du contrat 0.9.0 (tag facturation-pec) : aperçu, génération idempotente, lecture d'une facture CNAM et avoir.
 * Il n'existe AUCUNE route de modification ni de suppression (S6b-12) : une erreur se corrige par un avoir puis une nouvelle facture.
 */
@Injectable({ providedIn: 'root' })
export class FacturePecService {
  private readonly http = inject(HttpClient);

  /** Permission FACTURE_PEC_GERER (KINE). Rien n'est écrit, aucun numéro n'est consommé. */
  apercu(pecId: string): Observable<FacturationPec> {
    return this.http.get<FacturationPec>(`${API}/pec/${encodeURIComponent(pecId)}/facturation`);
  }

  /**
   * Génère la facture CNAM de la PEC. Le corps porte le nombre de séances et le total de l'APERÇU affiché (le serveur répond 409 LISTE_SEANCES_CHANGEE
   * en cas d'écart). Idempotent : redemander renvoie la même facture (200).
   */
  generer(pecId: string, corps: GenererFacturePecRequest): Observable<ResultatGeneration> {
    return this.http
      .post<FacturePec>(`${API}/pec/${encodeURIComponent(pecId)}/facture`, corps, { observe: 'response' })
      .pipe(map((r) => ({ facture: r.body as FacturePec, dejaGeneree: r.status === 200 })));
  }

  lire(id: string): Observable<FacturePec> {
    return this.http.get<FacturePec>(`${API}/factures-pec/${encodeURIComponent(id)}`);
  }

  /** Permissions ENCAISSEMENT_ANNULER ET FACTURE_PEC_GERER. Renvoie l'AVOIR ; la facture passe ANNULEE et ses séances sont libérées. */
  annulerParAvoir(id: string, motif: MotifAvoir): Observable<FacturePec> {
    const corps: AvoirRequest = { motif };
    return this.http.post<FacturePec>(`${API}/factures-pec/${encodeURIComponent(id)}/avoir`, corps);
  }
}
