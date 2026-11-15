import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CreerUtilisateur, ModifierUtilisateur, Utilisateur } from '../../core/api/models';
import { API } from '../../core/auth/auth.service';

@Injectable({ providedIn: 'root' })
export class UtilisateursService {
  private readonly http = inject(HttpClient);

  lister(): Observable<Utilisateur[]> {
    return this.http.get<Utilisateur[]>(`${API}/utilisateurs`);
  }
  creer(body: CreerUtilisateur): Observable<Utilisateur> {
    return this.http.post<Utilisateur>(`${API}/utilisateurs`, body);
  }
  modifier(id: string, body: ModifierUtilisateur): Observable<Utilisateur> {
    return this.http.patch<Utilisateur>(`${API}/utilisateurs/${id}`, body);
  }
}
