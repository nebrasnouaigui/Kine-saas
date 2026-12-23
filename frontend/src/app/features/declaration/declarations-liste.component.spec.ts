import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, vi } from 'vitest';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { ID_DECLARATION, ID_DECLARATION_2, URL_DECLARATIONS, declaration, page, resumeDeclaration } from '../../testing/declaration.fixtures';
import { chargerTraductionsFr, connecterEn, KINE, providersTest } from '../../testing/fixtures';
import { CENTRES, URL_CENTRES } from '../../testing/pec.fixtures';
import { DeclarationsListeComponent } from './declarations-liste.component';

@Component({ template: '' })
class Vide {}

describe('DeclarationsListeComponent (L1.1 création, L1.12 liste)', () => {
  const dialogOpen = vi.fn();
  let fixture: ComponentFixture<DeclarationsListeComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const texte = (id: string) => q(id)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  const requete = () => http.expectOne((r) => r.url === URL_DECLARATIONS && r.method === 'GET');

  async function monter(p: ReturnType<typeof page> | null = page([]), mobile = false) {
    dialogOpen.mockReset();
    await TestBed.configureTestingModule({
      imports: [DeclarationsListeComponent],
      providers: [...providersTest([{ path: '**', component: Vide }]), { provide: MatDialog, useValue: { open: dialogOpen } }, { provide: ECRAN_MOBILE, useValue: signal(mobile) }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    chargerTraductionsFr();
    connecterEn(KINE);
    fixture = TestBed.createComponent(DeclarationsListeComponent);
    el = fixture.nativeElement;
    fixture.detectChanges();
    http.expectOne(URL_CENTRES).flush(CENTRES);
    if (p) {
      requete().flush(p);
      await maj();
    }
  }
  afterEach(() => http.verify());

  it('demande la page 0, 20 par page, sans filtre de statut', async () => {
    await monter(null);
    const r = requete();
    expect([r.request.params.get('page'), r.request.params.get('size'), r.request.params.has('statut')]).toEqual(['0', '20', false]);
    r.flush(page([]));
    await maj();
  });

  it('chaque déclaration : « Brouillon du jj/mm/aaaa » (pas de code), statut en mots, bureau avec son nom, nombre de factures, total TTC, lien vers le détail', async () => {
    await monter(page([resumeDeclaration({ bureauCnam: '13', nbFactures: 2, totalTtcMillimes: 230000 })]));
    const l = q(`declaration-ligne-${ID_DECLARATION}`)!;
    expect(l.textContent).toContain('Brouillon du 25/11/2026');
    expect(l.querySelector('[data-code="BROUILLON"]')).toBeTruthy();
    expect(l.textContent).toContain('13 (Ben Arous)');
    expect(l.textContent).toContain('2 factures');
    expect(l.textContent).toContain('230,000 DT');
    expect(q<HTMLAnchorElement>(`declaration-ouvrir-${ID_DECLARATION}`)!.getAttribute('href')).toBe(`/declarations/${ID_DECLARATION}`);
    expect(el.textContent).not.toMatch(/\b(declaration|statut|common|error)\.[A-Za-z]/);
  });

  it('une déclaration confirmée porte son code DEC (LTR) à la place de « Brouillon du... »', async () => {
    await monter(page([resumeDeclaration({ id: ID_DECLARATION_2, statut: 'CONFIRMEE', codeAffiche: 'DEC/11/2026/001', code: { annee: 2026, mois: 11, numero: 1 } })]));
    const l = q(`declaration-ligne-${ID_DECLARATION_2}`)!;
    expect(l.textContent).toContain('DEC/11/2026/001');
    expect(l.textContent).not.toContain('Brouillon du');
    expect(l.querySelector('[data-code="CONFIRMEE"]')).toBeTruthy();
    expect(l.querySelector('bdi[dir="ltr"]')).toBeTruthy();
  });

  it('aucune déclaration : état vide piloté par la table (data-code DECLARATIONS), le bouton principal reste celui de l’en-tête (un seul « Nouvelle déclaration »)', async () => {
    await monter(page([]));
    expect(q('declarations-vide')?.getAttribute('data-code')).toBe('DECLARATIONS');
    expect(q('declarations-vide')?.querySelector('button')).toBeNull();
    expect(el.querySelectorAll('[data-testid="declarations-nouvelle"]')).toHaveLength(1);
  });

  it('« Nouvelle déclaration » ouvre la boîte du bureau en mode création ; la déclaration créée s’ouvre aussitôt (peu de clics)', async () => {
    await monter(page([]));
    const router = TestBed.inject(Router);
    dialogOpen.mockReturnValue({ afterClosed: () => of(declaration()) });
    q<HTMLButtonElement>('declarations-nouvelle')!.click();
    await maj();
    expect(dialogOpen).toHaveBeenCalledWith(expect.anything(), expect.objectContaining({ data: { mode: 'creer' } }));
    await fixture.whenStable();
    expect(router.url).toBe(`/declarations/${ID_DECLARATION}`);
  });

  it('boîte fermée sans valeur : on reste sur la liste', async () => {
    await monter(page([]));
    const router = TestBed.inject(Router);
    dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
    q<HTMLButtonElement>('declarations-nouvelle')!.click();
    await maj();
    expect(router.url).toBe('/');
  });

  it('un lien mène aux factures à déclarer', async () => {
    await monter();
    expect(q<HTMLAnchorElement>('declarations-a-declarer')!.getAttribute('href')).toBe('/declarations/a-declarer');
  });

  it('paginateur : plus de 20 déclarations, la page suivante redemande page=1', async () => {
    await monter({ ...page(Array.from({ length: 20 }, (_, i) => resumeDeclaration({ id: `81000000-0000-4000-8000-${String(i + 10).padStart(12, '0')}` }))), totalElements: 25 });
    expect(q('declarations-paginator')).toBeTruthy();
    fixture.componentInstance['changerPage']({ pageIndex: 1, pageSize: 20, length: 25 });
    const r = requete();
    expect(r.request.params.get('page')).toBe('1');
    r.flush(page([]));
    await maj();
  });

  it('erreur de chargement : message de déblocage et « Réessayer »', async () => {
    await monter(null);
    requete().flush({ status: 500, code: 'ERREUR' }, { status: 500, statusText: 'KO' });
    await maj();
    expect(q('declarations-erreur')).toBeTruthy();
    q<HTMLButtonElement>('declarations-reessayer')!.click();
    requete().flush(page([]));
    await maj();
    expect(q('declarations-erreur')).toBeNull();
  });

  it('mobile : mêmes informations, cartes sans débordement (liste, pas de tableau)', async () => {
    await monter(page([resumeDeclaration({ nbFactures: 1, totalTtcMillimes: 115000 })]), true);
    expect(el.querySelector('table')).toBeNull();
    expect(texte(`declaration-ligne-${ID_DECLARATION}`)).toContain('115,000 DT');
  });
});
