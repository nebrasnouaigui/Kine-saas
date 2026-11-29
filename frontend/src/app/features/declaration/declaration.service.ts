import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ADeclarer, ADeclarerResume, AjouterFacturesDeclaration, BureauDeclarationRequest, Declaration, PageDeclarations } from '../../core/api/declaration.models';
import { API } from '../../core/auth/auth.service';

const enc = encodeURIComponent;

/**
 * Client HTTP du contrat 0.12.0, lot 1 (tag declaration), permission DECLARATION_GERER (kiné). Il n'existe AUCUNE route de suppression : le retrait d'une facture est un
 * POST (le lien retiré est conservé côté serveur, ADR-031). Confirmer, déposer et terminer sont du lot 2 : leurs méthodes n'existent pas encore.
 * Si le serveur réel dévie du contrat, ce fichier et `core/api/declaration.models.ts` sont les seuls à changer.
 */
@Injectable({ providedIn: 'root' })
export class DeclarationService {
  private readonly http = inject(HttpClient);

  /** Crée un BROUILLON vide pour un bureau (400 `bureauCnam` REQUIRED ; avertissement non bloquant BUREAU_CNAM_INCONNU dans la réponse). */
  creer(bureauCnam: string): Observable<Declaration> {
    const corps: BureauDeclarationRequest = { bureauCnam: bureauCnam.trim() };
    return this.http.post<Declaration>(`${API}/declarations`, corps);
  }

  /** La plus récente d'abord ; `statut` filtre (facultatif). */
  lister(page: number, taille: number, statut?: string): Observable<PageDeclarations> {
    let params = new HttpParams().set('page', page).set('size', taille);
    if (statut) params = params.set('statut', statut);
    return this.http.get<PageDeclarations>(`${API}/declarations`, { params });
  }

  lire(id: string): Observable<Declaration> {
    return this.http.get<Declaration>(`${API}/declarations/${enc(id)}`);
  }

  /** Brouillon VIDE seulement (409 DECLARATION_NON_VIDE sinon). */
  changerBureau(id: string, bureauCnam: string): Observable<Declaration> {
    const corps: BureauDeclarationRequest = { bureauCnam: bureauCnam.trim() };
    return this.http.put<Declaration>(`${API}/declarations/${enc(id)}/bureau`, corps);
  }

  /** Factures CNAM à déclarer, regroupées par bureau côté écran ; au plus 500 (`tronque`). */
  aDeclarer(): Observable<ADeclarer> {
    return this.http.get<ADeclarer>(`${API}/factures-a-declarer`);
  }

  /** Comptes de la pastille du menu : des nombres seuls. */
  resume(): Observable<ADeclarerResume> {
    return this.http.get<ADeclarerResume>(`${API}/factures-a-declarer/resume`);
  }

  /** Factures à déclarer du BUREAU du brouillon (`nbAutreBureau` compte celles des autres bureaux, non listées). */
  proposees(id: string): Observable<ADeclarer> {
    return this.http.get<ADeclarer>(`${API}/declarations/${enc(id)}/factures-proposees`);
  }

  /** De 1 à 50 factures, tout ou rien ; la déclaration à jour revient (lignes et résumé). */
  ajouter(id: string, factureIds: string[]): Observable<Declaration> {
    const corps: AjouterFacturesDeclaration = { factureIds };
    return this.http.post<Declaration>(`${API}/declarations/${enc(id)}/factures`, corps);
  }

  /** Retire une facture d'un BROUILLON : un POST, jamais un DELETE ; la facture redevient « à déclarer » avec le même numéro. */
  retirer(id: string, factureId: string): Observable<Declaration> {
    return this.http.post<Declaration>(`${API}/declarations/${enc(id)}/factures/${enc(factureId)}/retrait`, null);
  }
}
