import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AvoirRequest, Facture, MotifAvoir } from '../../core/api/facture.models';
import { API } from '../../core/auth/auth.service';

/** Client HTTP du contrat S6a (tag facture) : lire une facture ou un avoir, annuler par avoir. Il n'existe aucune route de suppression. */
@Injectable({ providedIn: 'root' })
export class FactureService {
  private readonly http = inject(HttpClient);

  lire(id: string): Observable<Facture> {
    return this.http.get<Facture>(`${API}/factures/${encodeURIComponent(id)}`);
  }

  /** Permission ENCAISSEMENT_ANNULER (KINE). Renvoie l'AVOIR créé ; la facture d'origine passe ANNULEE et garde son numéro. */
  annulerParAvoir(id: string, motif: MotifAvoir): Observable<Facture> {
    const corps: AvoirRequest = { motif };
    return this.http.post<Facture>(`${API}/factures/${encodeURIComponent(id)}/avoir`, corps);
  }
}
