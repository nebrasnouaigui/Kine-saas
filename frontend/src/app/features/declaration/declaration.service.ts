import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ADeclarer, ADeclarerResume, AjouterFacturesDeclaration, BureauDeclarationRequest, Declaration, DepotDeclarationRequest, FacturesImprimablesDeclaration, MemoiresImprimablesDeclaration, PageDeclarations } from '../../core/api/declaration.models';
import { API } from '../../core/auth/auth.service';

const enc = encodeURIComponent;

/**
 * Client HTTP du contrat 0.13.0, lots 1 et 2 (tag declaration), permission DECLARATION_GERER (kiné). Il n'existe AUCUNE route de suppression : le retrait d'une facture est un
 * POST (le lien retiré est conservé côté serveur, ADR-031). La route du fichier de déclaration (404 tant que S7b n'existe pas) n'a volontairement AUCUNE méthode ici : le bouton « Générer fichier » n'appelle rien.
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

  /** Confirme un BROUILLON : le code `DEC/MM/AAAA/NNN` est attribué (409 DECLARATION_VIDE, DECLARATION_INCOMPLETE avec la liste des factures, TRANSITION_INTERDITE). IRRÉVERSIBLE. */
  confirmer(id: string): Observable<Declaration> {
    return this.http.post<Declaration>(`${API}/declarations/${enc(id)}/confirmation`, null);
  }

  /**
   * Dépose une déclaration CONFIRMÉE : les PEC passent à « Déposée à la CNAM » (H7a-2). IRRÉVERSIBLE. `dateDepot` (yyyy-MM-dd) : absent = le jour du cabinet ;
   * 400 `dateDepot` OUT_OF_RANGE (params min et max) s'il est futur ou avant la confirmation.
   */
  deposer(id: string, dateDepot?: string): Observable<Declaration> {
    const corps: DepotDeclarationRequest = dateDepot ? { dateDepot } : {};
    return this.http.post<Declaration>(`${API}/declarations/${enc(id)}/depot`, corps);
  }

  /** Clôture manuelle d'une déclaration DÉPOSÉE (route `cloture`) : AUCUN effet sur les PEC, jamais « remboursée » (H7a-3). IRRÉVERSIBLE. */
  terminer(id: string): Observable<Declaration> {
    return this.http.post<Declaration>(`${API}/declarations/${enc(id)}/cloture`, null);
  }

  /** Factures de la déclaration à imprimer, dans l'ordre des numéros (permissions DECLARATION_GERER ET FACTURE_PEC_GERER). */
  facturesImprimables(id: string): Observable<FacturesImprimablesDeclaration> {
    return this.http.get<FacturesImprimablesDeclaration>(`${API}/declarations/${enc(id)}/factures-imprimables`);
  }

  /** Mémoires de séances, un par PEC (permissions DECLARATION_GERER ET MEMOIRE_SEANCES_LIRE). */
  memoires(id: string): Observable<MemoiresImprimablesDeclaration> {
    return this.http.get<MemoiresImprimablesDeclaration>(`${API}/declarations/${enc(id)}/memoires-seances`);
  }
}
