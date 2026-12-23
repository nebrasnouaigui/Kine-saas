import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { Moi } from '../api/models';
import { KINE, SECRETAIRE, providersTest } from '../../testing/fixtures';
import { AuthService } from '../auth/auth.service';
import { ARABE_ACTIF } from '../i18n/langue.config';
import { ShellComponent } from './shell.component';
import { ECRAN_MOBILE } from './utilisation-mobile';

@Component({ template: '' })
class Vide {}

/** T8 à T11, U1a.4 : barre basse sous 768 px, barre haute au-dessus, jamais deux navigations dans le DOM. Le mobile est simulé par le jeton ECRAN_MOBILE. */
describe('ShellComponent mobile (U1a.4)', () => {
  let http: HttpTestingController;
  const q = (id: string) => document.body.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;

  async function monter(moi: Moi, mobile = true, arabe = false) {
    await TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [
        ...providersTest([
          { path: 'agenda', component: Vide },
          { path: 'caisse', component: Vide },
          { path: 'impayes', component: Vide },
        ]),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } }, // jsdom ne joue aucune animation CSS
        { provide: ECRAN_MOBILE, useValue: signal(mobile) },
        { provide: ARABE_ACTIF, useValue: arabe },
      ],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush(moi);
    const f = TestBed.createComponent(ShellComponent);
    document.body.appendChild(f.nativeElement);
    await f.whenStable();
    f.detectChanges();
    return f;
  }
  const ouvrirPlus = async (f: Awaited<ReturnType<typeof monter>>) => {
    q('menu-plus')!.click();
    await vi.waitFor(() => expect(q('feuille-plus')).toBeTruthy());
    f.detectChanges();
  };
  afterEach(() => {
    document.body.innerHTML = '';
  });

  it('T9 : barre basse avec Agenda, Patients, Caisse et Plus ; aucune mat-toolbar ; une seule nav', async () => {
    const f = await monter(KINE);
    for (const id of ['menu-agenda', 'menu-patients', 'menu-caisse', 'menu-plus']) expect(q(id), id).toBeTruthy();
    expect(f.nativeElement.querySelector('mat-toolbar')).toBeNull();
    expect(document.body.querySelectorAll('nav').length).toBe(1);
    expect(q('menu')?.tagName).toBe('NAV');
  });

  it('T9 : le nom de l’utilisateur reste visible dans la barre haute fine (utilisateur-courant), et le bandeau de marque aussi', async () => {
    await monter(KINE);
    expect(q('utilisateur-courant')?.textContent).toContain('Kine');
    expect(q('menu-accueil')).toBeTruthy();
  });

  it('T9 : les entrées de la feuille ne sont PAS dans le DOM feuille fermée (un identifiant = un élément visible)', async () => {
    await monter(KINE);
    for (const id of ['menu-impayes', 'menu-utilisateurs', 'menu-audit', 'menu-parametres', 'deconnexion']) expect(q(id), id).toBeNull();
  });

  it('T9 : l’entrée active porte aria-current="page" et les autres non (le repère n’est pas la couleur seule)', async () => {
    const f = await monter(KINE);
    await TestBed.inject(Router).navigateByUrl('/caisse');
    f.detectChanges();
    expect(q('menu-caisse')?.getAttribute('aria-current')).toBe('page');
    expect(q('menu-agenda')?.getAttribute('aria-current')).toBeNull();
    expect(q('menu-caisse')?.textContent?.trim()).toBe('menu.caisse'); // le mot est dans l'onglet
    expect(q('menu-caisse')?.querySelector('svg[aria-hidden="true"]')).toBeTruthy();
  });

  it('T9 : cibles tactiles de 48 px au moins (classe onglet = hauteur du jeton --kine-cible, lue dans le style du composant)', async () => {
    const src = (await import('node:fs')).readFileSync('src/app/core/layout/navigation-basse.component.ts', 'utf8');
    expect(src).toMatch(/min-block-size:\s*(?:var\(--kine-barre-basse\)|4rem|64px)/);
  });

  it('T10 secrétaire : Impayés et Déconnexion dans la feuille ; ni Utilisateurs, ni Journal, ni Paramètres', async () => {
    const f = await monter(SECRETAIRE);
    await ouvrirPlus(f);
    expect(q('menu-impayes')).toBeTruthy();
    expect(q('deconnexion')).toBeTruthy();
    for (const id of ['menu-utilisateurs', 'menu-audit', 'menu-parametres']) expect(q(id), id).toBeNull();
  });

  it('T10 kiné : Impayés, Utilisateurs, Journal d’accès, Paramètres et Déconnexion dans la feuille', async () => {
    const f = await monter(KINE);
    await ouvrirPlus(f);
    for (const id of ['menu-impayes', 'menu-utilisateurs', 'menu-audit', 'menu-parametres', 'deconnexion']) expect(q(id), id).toBeTruthy();
  });

  it('T11 : la feuille est un dialogue nommé ; Échap la ferme ; ses entrées disparaissent du DOM', async () => {
    const f = await monter(KINE);
    await ouvrirPlus(f);
    const feuille = q('feuille-plus')!;
    const dialogue = feuille.closest('[role="dialog"]')!;
    expect(dialogue).toBeTruthy();
    expect(dialogue.getAttribute('aria-label')).toBeTruthy();
    const echap = new KeyboardEvent('keydown', { key: 'Escape', code: 'Escape', bubbles: true });
    Object.defineProperty(echap, 'keyCode', { value: 27 }); // le répartiteur du CDK lit encore keyCode
    document.body.dispatchEvent(echap);
    await vi.waitFor(() => expect(q('menu-impayes')).toBeNull(), { timeout: 3000 });
  });

  it('T11 : un lien de la feuille navigue ET referme la feuille', async () => {
    const f = await monter(KINE);
    await ouvrirPlus(f);
    q('menu-impayes')!.click();
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/impayes'));
    await vi.waitFor(() => expect(q('menu-impayes')).toBeNull(), { timeout: 3000 });
  });

  it('T11 : Déconnexion depuis la feuille appelle logout puis /connexion', async () => {
    const f = await monter(KINE);
    await ouvrirPlus(f);
    const nav = vi.fn().mockResolvedValue(true);
    TestBed.inject(Router).navigate = nav as unknown as Router['navigate'];
    q('deconnexion')!.click();
    http.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    expect(nav).toHaveBeenCalledWith(['/connexion']);
  });

  it('T9 : Plus est marqué courant quand la page ouverte est une entrée de la feuille (Impayés)', async () => {
    const f = await monter(KINE);
    await TestBed.inject(Router).navigateByUrl('/impayes');
    f.detectChanges();
    expect(q('menu-plus')?.getAttribute('aria-current')).toBe('page');
    expect(q('menu-agenda')?.getAttribute('aria-current')).toBeNull();
  });

  it('mot de passe temporaire : ni barre basse ni entrées (comme la barre haute), seul le nom reste', async () => {
    await monter({ ...KINE, doitChangerMotDePasse: true });
    expect(q('menu-agenda')).toBeNull();
    expect(q('menu-plus')).toBeNull();
  });

  it('M1 : mot de passe temporaire en mobile, le bouton Déconnexion est dans l’en-tête (sinon aucune sortie) et déconnecte', async () => {
    await monter({ ...KINE, doitChangerMotDePasse: true });
    expect(q('menu-plus')).toBeNull();
    const b = q('deconnexion');
    expect(b).toBeTruthy();
    expect(b!.closest('header')).toBeTruthy();
    expect(document.body.querySelectorAll('[data-testid="deconnexion"]').length).toBe(1);
    const nav = vi.fn().mockResolvedValue(true);
    TestBed.inject(Router).navigate = nav as unknown as Router['navigate'];
    b!.click();
    http.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    expect(nav).toHaveBeenCalledWith(['/connexion']);
  });

  it('M1 : avec la barre basse, l’en-tête mobile ne porte PAS Déconnexion (un seul identifiant, dans la feuille)', async () => {
    await monter(KINE);
    expect(q('deconnexion')).toBeNull();
  });

  it('arabe masqué : aucun bouton de langue en mobile (drapeau arabeActif faux)', async () => {
    await monter(KINE, true, false);
    expect(q('langue-bascule')).toBeNull();
  });

  it('T8 non-régression : en mode bureau, la barre haute actuelle est conservée, aucune barre basse, une seule nav', async () => {
    const f = await monter(KINE, false);
    expect(f.nativeElement.querySelector('mat-toolbar')).toBeTruthy();
    for (const id of ['menu-agenda', 'menu-patients', 'menu-caisse', 'menu-impayes', 'menu-utilisateurs', 'menu-audit', 'menu-parametres', 'deconnexion']) expect(q(id), id).toBeTruthy();
    expect(q('menu-plus')).toBeNull();
    expect(document.body.querySelectorAll('nav').length).toBe(1);
  });

  it('le contenu de <main> ne passe pas sous la barre basse (classe de marge basse en mobile seulement)', async () => {
    const f = await monter(KINE);
    expect(f.nativeElement.querySelector('main').classList.contains('avec-barre')).toBe(true);
    TestBed.resetTestingModule();
    const g = await monter(KINE, false);
    expect(g.nativeElement.querySelector('main').classList.contains('avec-barre')).toBe(false);
  });
});
