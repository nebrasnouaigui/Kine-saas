import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { KINE, providersTest } from '../../testing/fixtures';
import { ARABE_ACTIF } from '../../core/i18n/langue.config';
import { ConnexionComponent } from './connexion.component';

describe('ConnexionComponent', () => {
  let fixture: ComponentFixture<ConnexionComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let nav: ReturnType<typeof vi.fn>;

  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T;
  async function saisir(email: string, mdp: string) {
    const e = q<HTMLInputElement>('connexion-email');
    const m = q<HTMLInputElement>('connexion-mot-de-passe');
    e.value = email;
    e.dispatchEvent(new Event('input'));
    m.value = mdp;
    m.dispatchEvent(new Event('input'));
    q<HTMLButtonElement>('connexion-submit').click();
    await fixture.whenStable();
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [ConnexionComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    nav = vi.fn().mockResolvedValue(true);
    TestBed.inject(Router).navigate = nav as unknown as Router['navigate'];
    fixture = TestBed.createComponent(ConnexionComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  });
  afterEach(() => http.verify());

  it('boutons de langue absents quand le drapeau arabe est désactivé', () => {
    expect(el.querySelector('[data-testid="langue-ar"]')).toBeNull();
    expect(el.querySelector('[data-testid="langue-fr"]')).toBeNull();
  });

  it('boutons FR/AR avec lang et aria-label quand le drapeau est activé', async () => {
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({
      imports: [ConnexionComponent],
      providers: [...providersTest(), { provide: ARABE_ACTIF, useValue: true }],
    }).compileComponents();
    const f = TestBed.createComponent(ConnexionComponent);
    await f.whenStable();
    const ar = f.nativeElement.querySelector('[data-testid="langue-ar"]') as HTMLElement;
    expect(ar.getAttribute('lang')).toBe('ar');
    expect(ar.getAttribute('aria-label')).toBeTruthy();
    expect((f.nativeElement.querySelector('[data-testid="langue-fr"]') as HTMLElement).getAttribute('lang')).toBe('fr');
    TestBed.inject(HttpTestingController); // aucun appel HTTP attendu
  });

  it('429 (limitation de débit, corps non problem+json) : message dédié', async () => {
    await saisir('kine@example.test', 'x');
    http.expectOne('/api/v1/auth/login').flush('<html>Too Many Requests</html>', { status: 429, statusText: 'Too Many Requests' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('connexion-erreur').textContent).toContain('error.TROP_DE_TENTATIVES');
    expect(nav).not.toHaveBeenCalled();
  });

  it("n'envoie rien si le formulaire est vide et signale les champs requis", async () => {
    q<HTMLButtonElement>('connexion-submit').click();
    await fixture.whenStable();
    http.expectNone('/api/v1/auth/login');
    expect(el.textContent).toContain('validation.REQUIRED');
  });

  it('connexion réussie : appelle le contrat et redirige vers l\'accueil', async () => {
    await saisir('kine@example.test', 'motdepasse-demo-12');
    const r = http.expectOne('/api/v1/auth/login');
    expect(r.request.body).toEqual({ email: 'kine@example.test', motDePasse: 'motdepasse-demo-12' });
    r.flush(KINE);
    await fixture.whenStable();
    expect(nav).toHaveBeenCalledWith(['/']);
  });

  it('mot de passe temporaire : redirige vers le changement obligatoire', async () => {
    await saisir('secretaire@example.test', 'temporaire-12345');
    http.expectOne('/api/v1/auth/login').flush({ ...KINE, doitChangerMotDePasse: true });
    await fixture.whenStable();
    expect(nav).toHaveBeenCalledWith(['/changer-mot-de-passe']);
  });

  it('401 : affiche le message générique via clé i18n et réactive le bouton', async () => {
    await saisir('kine@example.test', 'mauvais-mot-de-passe');
    http.expectOne('/api/v1/auth/login').flush({ status: 401, code: 'AUTH' }, { status: 401, statusText: 'U' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('connexion-erreur').textContent).toContain('error.IDENTIFIANTS_INVALIDES');
    expect(q<HTMLButtonElement>('connexion-submit').disabled).toBe(false);
    expect(nav).not.toHaveBeenCalled();
  });

  it("désactive le bouton pendant l'appel et ignore un second envoi", async () => {
    await saisir('kine@example.test', 'motdepasse-demo-12');
    fixture.detectChanges();
    expect(q<HTMLButtonElement>('connexion-submit').disabled).toBe(true);
    q<HTMLButtonElement>('connexion-submit').click();
    http.expectOne('/api/v1/auth/login').flush(KINE);
  });

  it('erreur réseau : message dédié', async () => {
    await saisir('kine@example.test', 'motdepasse-demo-12');
    http.expectOne('/api/v1/auth/login').error(new ProgressEvent('error'));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('connexion-erreur').textContent).toContain('error.NETWORK');
  });

  it('429 (limitation de débit, corps non problem+json) : message dédié', async () => {
    await saisir('kine@example.test', 'x');
    http.expectOne('/api/v1/auth/login').flush('<html>Too Many Requests</html>', { status: 429, statusText: 'Too Many Requests' });
    await fixture.whenStable();
    expect(q('connexion-erreur').textContent).toContain('error.TROP_DE_TENTATIVES');
    expect(nav).not.toHaveBeenCalled();
  });
});
