import { Component, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { URL_A_DECLARER_RESUME } from '../../testing/declaration.fixtures';
import { KINE, SECRETAIRE, providersTest } from '../../testing/fixtures';
import { Moi } from '../api/models';
import { AuthService } from '../auth/auth.service';
import { MENU } from './menu';
import { ShellComponent } from './shell.component';
import { ECRAN_MOBILE } from './utilisation-mobile';

@Component({ template: '' })
class Vide {}

const resume = (nbEnAlerte: number) => ({ seuilJours: 30, nbADeclarer: 3, nbEnAlerte, modeEssai: false });

/** S7a : entrée « Déclarations » du menu (permission DECLARATION_GERER, zone « Plus ») et pastille du nombre de factures en alerte (appel seulement si la permission est présente). */
describe('menu S7a : Déclarations et pastille « en alerte »', () => {
  let http: HttpTestingController;
  let appelsResume = 0;
  const q = (id: string) => document.body.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;

  async function monter(moi: Moi, mobile: boolean, reponse: unknown = resume(2)) {
    await TestBed.configureTestingModule({
      imports: [ShellComponent],
      providers: [...providersTest([{ path: '**', component: Vide }]), { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } }, { provide: ECRAN_MOBILE, useValue: signal(mobile) }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).login('a@example.test', 'b').subscribe();
    http.expectOne('/api/v1/auth/login').flush(moi);
    const f = TestBed.createComponent(ShellComponent);
    document.body.appendChild(f.nativeElement);
    await f.whenStable();
    f.detectChanges();
    appelsResume = 0;
    for (const r of http.match((x) => x.url === URL_A_DECLARER_RESUME)) {
      appelsResume++;
      if (reponse === 'erreur') r.flush({ status: 500, code: 'X' }, { status: 500, statusText: 'KO' });
      else r.flush(reponse as object);
    }
    await f.whenStable();
    f.detectChanges();
    return f;
  }
  afterEach(() => {
    document.body.innerHTML = '';
  });

  it('table du menu : /declarations, permission DECLARATION_GERER, zone « plus », testid menu-declarations', () => {
    const e = MENU.find((x) => x.chemin === '/declarations');
    expect(e).toMatchObject({ cle: 'menu.declarations', permission: 'DECLARATION_GERER', zone: 'plus', testid: 'menu-declarations' });
  });

  it('kiné, bureau : le lien « Déclarations » est dans la barre haute et la pastille affiche le nombre de factures en alerte', async () => {
    await monter(KINE, false, resume(2));
    expect(q('menu-declarations')).toBeTruthy();
    expect(q('menu-declarations-pastille')?.textContent?.trim()).toBe('2');
    expect(q('menu-declarations-pastille')?.getAttribute('aria-label')).toBeTruthy();
  });

  it('aucune facture en alerte : pas de pastille (jamais un « 0 » qui inquiète)', async () => {
    await monter(KINE, false, resume(0));
    expect(q('menu-declarations')).toBeTruthy();
    expect(q('menu-declarations-pastille')).toBeNull();
  });

  it('secrétaire : ni l’entrée, ni la pastille, et AUCUN appel de comptage (le serveur le refuserait, 403)', async () => {
    await monter(SECRETAIRE, false);
    expect(q('menu-declarations')).toBeNull();
    expect(q('menu-declarations-pastille')).toBeNull();
    expect(appelsResume).toBe(0);
    http.expectNone(URL_A_DECLARER_RESUME);
  });

  it('échec du comptage : pas de pastille, le menu reste utilisable (aucune erreur à l’écran)', async () => {
    await monter(KINE, false, 'erreur');
    expect(q('menu-declarations')).toBeTruthy();
    expect(q('menu-declarations-pastille')).toBeNull();
  });

  it('mobile : « Déclarations » est dans la feuille « Plus » (la barre basse garde ses trois onglets) avec sa pastille ; un point sur « Plus » annonce l’alerte', async () => {
    const f = await monter(KINE, true, resume(3));
    expect(q('menu-declarations')).toBeNull(); // feuille fermée
    expect(q('menu-plus-pastille')).toBeTruthy();
    q('menu-plus')!.click();
    await vi.waitFor(() => expect(q('feuille-plus')).toBeTruthy());
    f.detectChanges();
    expect(q('menu-declarations')).toBeTruthy();
    expect(q('menu-declarations-pastille')?.textContent?.trim()).toBe('3');
    expect(document.body.querySelectorAll('nav [data-testid^="menu-"]:not([data-testid="menu-plus"]):not([data-testid="menu-plus-pastille"])')).toHaveLength(3);
  });

  it('le comptage est relu en quittant ou en entrant dans les écrans de déclaration (la pastille suit les ajouts)', async () => {
    const f = await monter(KINE, false, resume(2));
    await TestBed.inject(Router).navigateByUrl('/declarations');
    f.detectChanges();
    await f.whenStable();
    f.detectChanges();
    const r = http.expectOne(URL_A_DECLARER_RESUME);
    r.flush(resume(1));
    await f.whenStable();
    f.detectChanges();
    expect(q('menu-declarations-pastille')?.textContent?.trim()).toBe('1');
    await TestBed.inject(Router).navigateByUrl('/agenda');
    f.detectChanges();
    await f.whenStable();
    f.detectChanges();
    http.expectOne(URL_A_DECLARER_RESUME).flush(resume(0));
    await f.whenStable();
    f.detectChanges();
    expect(q('menu-declarations-pastille')).toBeNull();
  });
});
