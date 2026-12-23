import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AuditFiltres, PageAuditLog } from '../../core/api/models';
import { API } from '../../core/auth/auth.service';

@Injectable({ providedIn: 'root' })
export class AuditService {
  private readonly http = inject(HttpClient);

  lister(f: AuditFiltres): Observable<PageAuditLog> {
    let params = new HttpParams().set('page', f.page).set('size', f.size);
    if (f.from) params = params.set('from', f.from);
    if (f.to) params = params.set('to', f.to);
    if (f.utilisateurId) params = params.set('utilisateurId', f.utilisateurId);
    if (f.patientId) params = params.set('patientId', f.patientId);
    if (f.action) params = params.set('action', f.action);
    return this.http.get<PageAuditLog>(`${API}/audit-logs`, { params });
  }
}
