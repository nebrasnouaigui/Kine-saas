import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { MemoireSeances } from '../../core/api/memoire.models';
import { API } from '../../core/auth/auth.service';

/** Client HTTP du contrat 0.9.0 (tag facturation-pec) : mémoire de séances d'une PEC, lecture seule (permission MEMOIRE_SEANCES_LIRE, audité). */
@Injectable({ providedIn: 'root' })
export class MemoireSeancesService {
  private readonly http = inject(HttpClient);

  lire(pecId: string): Observable<MemoireSeances> {
    return this.http.get<MemoireSeances>(`${API}/pec/${encodeURIComponent(pecId)}/memoire-seances`);
  }
}
