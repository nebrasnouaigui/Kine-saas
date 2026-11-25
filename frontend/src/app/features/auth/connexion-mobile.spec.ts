import { readFileSync } from 'node:fs';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { providersTest } from '../../testing/fixtures';
import { AuthService } from '../../core/auth/auth.service';
import { ConnexionComponent } from './connexion.component';

/** T14, U1a.6 : connexion en une colonne, libellés visibles, erreur annoncée sous le formulaire, message en trois parties (quoi, comment, qui). */
describe('ConnexionComponent mobile (U1a.6)', () => {
  let fixture: ComponentFixture<ConnexionComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T;

  async function monter(motif?: string) {
    await TestBed.configureTestingModule({ imports: [ConnexionComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(Router).navigate = vi.fn().mockResolvedValue(true) as unknown as Router['navigate'];
    fixture = TestBed.createComponent(ConnexionComponent);
    if (motif) fixture.componentRef.setInput('motif', motif);
    el = fixture.nativeElement;
    await fixture.whenStable();
  }
  async function echouer(statut: number) {
    q<HTMLInputElement>('connexion-email').value = 'kine@example.test';
    q<HTMLInputElement>('connexion-email').dispatchEvent(new Event('input'));
    q<HTMLInputElement>('connexion-mot-de-passe').value = 'x';
    q<HTMLInputElement>('connexion-mot-de-passe').dispatchEvent(new Event('input'));
    q<HTMLButtonElement>('connexion-submit').click();
    await fixture.whenStable();
    const r = http.expectOne('/api/v1/auth/login');
    if (statut === 0) r.error(new ProgressEvent('error'));
    else r.flush({ status: statut }, { status: statut, statusText: 'x' });
    await fixture.whenStable();
    fixture.detectChanges();
  }
  afterEach(() => http.verify());

  it('champs : e-mail de type email, autocomplete identifiant et mot de passe, libellés toujours visibles (mat-label)', async () => {
    await monter();
    const email = q<HTMLInputElement>('connexion-email');
    expect(email.type).toBe('email');
    expect(email.getAttribute('autocomplete')).toBe('username');
    expect(q<HTMLInputElement>('connexion-mot-de-passe').getAttribute('autocomplete')).toBe('current-password');
    expect(el.querySelectorAll('mat-label').length).toBe(2);
    expect(email.getAttribute('inputmode')).toBe('email');
  });

  it('une colonne : le formulaire est un conteneur flex en colonne sans grille à deux colonnes ; bouton plein largeur de 48 px au moins', async () => {
    await monter();
    const src = readFileSync('src/app/features/auth/connexion.component.ts', 'utf8');
    expect(src).toMatch(/flex-direction:\s*column/);
    expect(src).not.toMatch(/grid-template-columns:\s*[^;]*\s[^;]*;/); // pas de grille multi-colonnes
    expect(src).toMatch(/min-block-size:\s*var\(--kine-cible\)/);
  });

  it('identifiants faux (401) : message en trois parties, role="alert", code stable, placé SOUS le bouton de validation', async () => {
    await monter();
    await echouer(401);
    const e = q('connexion-erreur');
    expect(e.getAttribute('role')).toBe('alert');
    expect(e.getAttribute('data-code')).toBe('IDENTIFIANTS_INVALIDES');
    expect(e.querySelector('[data-partie="quoi"]')?.textContent).toContain('error.IDENTIFIANTS_INVALIDES');
    expect(e.querySelector('[data-partie="comment"]')?.textContent).toContain('auth.connexion.erreur.IDENTIFIANTS_INVALIDES.comment');
    expect(e.querySelector('[data-partie="qui"]')?.textContent).toContain('auth.connexion.erreur.IDENTIFIANTS_INVALIDES.qui');
    expect(q('connexion-submit').compareDocumentPosition(e) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(e.querySelector('svg[aria-hidden="true"]')).toBeTruthy(); // icône : la couleur ne porte jamais seule l'information
  });

  it.each([
    [429, 'TROP_DE_TENTATIVES'],
    [0, 'NETWORK'],
    [500, 'UNKNOWN'],
  ])('statut %i : message %s en trois parties', async (statut, code) => {
    await monter();
    await echouer(statut);
    const e = q('connexion-erreur');
    expect(e.getAttribute('data-code')).toBe(code);
    for (const partie of ['quoi', 'comment', 'qui']) expect(e.querySelector(`[data-partie="${partie}"]`), partie).toBeTruthy();
    expect(e.querySelector('[data-partie="comment"]')?.textContent).toContain(`auth.connexion.erreur.${code}.comment`);
  });

  it('session expirée (retour avec motif=session) : message en trois parties, annoncé poliment (role="status"), pas d’erreur de connexion', async () => {
    await monter('session');
    fixture.detectChanges();
    const s = q('connexion-session-expiree');
    expect(s.getAttribute('role')).toBe('status');
    expect(s.getAttribute('data-code')).toBe('SESSION_EXPIREE');
    for (const partie of ['quoi', 'comment', 'qui']) expect(s.querySelector(`[data-partie="${partie}"]`), partie).toBeTruthy();
    expect(q('connexion-erreur')).toBeNull();
  });

  it('session expirée signalée par l’intercepteur (drapeau de AuthService) : même message, effacé après une connexion réussie', async () => {
    await monter();
    TestBed.inject(AuthService).signalerSessionExpiree();
    fixture.detectChanges();
    expect(q('connexion-session-expiree')).toBeTruthy();
    q<HTMLInputElement>('connexion-email').value = 'kine@example.test';
    q<HTMLInputElement>('connexion-email').dispatchEvent(new Event('input'));
    q<HTMLInputElement>('connexion-mot-de-passe').value = 'x';
    q<HTMLInputElement>('connexion-mot-de-passe').dispatchEvent(new Event('input'));
    q<HTMLButtonElement>('connexion-submit').click();
    await fixture.whenStable();
    http.expectOne('/api/v1/auth/login').flush({ id: '1', email: 'k@example.test', nom: 'D', prenom: 'K', role: 'KINE', cabinetId: 'c', cabinetNom: 'C', permissions: [], doitChangerMotDePasse: false });
    expect(TestBed.inject(AuthService).sessionExpiree()).toBe(false);
  });

  it('les clés des cas de connexion existent en fr ET en ar (parité ADR-010), le 401 ne promet rien de plus que le serveur (anti-énumération)', () => {
    const lire = (l: string) => JSON.parse(readFileSync(`public/i18n/${l}.json`, 'utf8')) as { auth: { connexion: { erreur: Record<string, Record<string, string>> } }; error: Record<string, string> };
    for (const l of ['fr', 'ar']) {
      const j = lire(l);
      for (const code of ['IDENTIFIANTS_INVALIDES', 'TROP_DE_TENTATIVES', 'NETWORK', 'UNKNOWN', 'SESSION_EXPIREE']) {
        expect(j.auth.connexion.erreur[code]?.['comment'], `${l} ${code} comment`).toBeTruthy();
        expect(j.auth.connexion.erreur[code]?.['qui'], `${l} ${code} qui`).toBeTruthy();
      }
      expect(j.error['SESSION_EXPIREE'], `${l} error.SESSION_EXPIREE`).toBeTruthy();
    }
    const fr = lire('fr');
    // D-103 (maquette M1.8) : la phrase « quoi » dit « incorrects OU temporairement bloqué ». Les e2e lisent désormais `data-code`, plus ce texte.
    expect(fr.error['IDENTIFIANTS_INVALIDES']).toBe('Identifiants incorrects ou compte temporairement bloqué.');
    expect(fr.auth.connexion.erreur['IDENTIFIANTS_INVALIDES']['qui']).toBe('Si le blocage dure, demandez au kiné.');
    // Le message dit « incorrects OU temporairement bloqués » : il ne confirme jamais qu'un compte existe ou est bloqué (ADR-004).
    expect(fr.auth.connexion.erreur['IDENTIFIANTS_INVALIDES']['comment']).toBe("Vérifiez l'e-mail et le mot de passe ; après 5 essais le compte est bloqué 15 minutes.");
  });
});
