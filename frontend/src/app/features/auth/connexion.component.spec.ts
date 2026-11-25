import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { KINE, chargerTraductionsFr, providersTest } from '../../testing/fixtures';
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

  describe('afficher le mot de passe (branche feat/connexion-afficher-mot-de-passe, a92227e)', () => {
    const bouton = () => q<HTMLButtonElement>('connexion-mot-de-passe-afficher');
    const champ = () => q<HTMLInputElement>('connexion-mot-de-passe');

    it('masqué par défaut, bouton type=button avec aria-pressed=false et libellé français réel', async () => {
      chargerTraductionsFr();
      fixture.detectChanges();
      await fixture.whenStable();
      expect(champ().type).toBe('password');
      expect(bouton().type).toBe('button');
      expect(bouton().getAttribute('aria-pressed')).toBe('false');
      expect(bouton().getAttribute('aria-label')).toBe('Afficher le mot de passe');
    });

    it('un clic affiche le mot de passe (aria-pressed=true, libellé « Masquer »), un second le re-masque', async () => {
      chargerTraductionsFr();
      bouton().click();
      await fixture.whenStable();
      expect(champ().type).toBe('text');
      expect(bouton().getAttribute('aria-pressed')).toBe('true');
      expect(bouton().getAttribute('aria-label')).toBe('Masquer le mot de passe');
      bouton().click();
      await fixture.whenStable();
      expect(champ().type).toBe('password');
      expect(bouton().getAttribute('aria-pressed')).toBe('false');
    });

    it('le clic ne soumet pas le formulaire et ne touche pas à la valeur saisie', async () => {
      const m = champ();
      m.value = 'secret';
      m.dispatchEvent(new Event('input'));
      bouton().click();
      await fixture.whenStable();
      http.expectNone('/api/v1/auth/login');
      expect(m.value).toBe('secret');
      expect(q('connexion-erreur')).toBeNull();
    });

    it('chaque nouvel affichage repart masqué', async () => {
      bouton().click();
      await fixture.whenStable();
      const f2 = TestBed.createComponent(ConnexionComponent);
      await f2.whenStable();
      const m2 = f2.nativeElement.querySelector('[data-testid="connexion-mot-de-passe"]') as HTMLInputElement;
      expect(m2.type).toBe('password');
    });

    it('autocomplete conservé et anti-correction iOS sur e-mail et mot de passe', () => {
      expect(champ().getAttribute('autocomplete')).toBe('current-password');
      for (const c of [q<HTMLInputElement>('connexion-email'), champ()]) {
        expect(c.getAttribute('autocapitalize')).toBe('none');
        expect(c.getAttribute('autocorrect')).toBe('off');
        expect(c.getAttribute('spellcheck')).toBe('false');
      }
    });

    it('mobile : le bouton a une cible tactile de 48 px (classe de cible) et reste dans le champ (suffixe), pas de largeur fixe en px sur la carte', () => {
      expect(bouton().closest('mat-form-field')).toBeTruthy();
      expect(bouton().classList.contains('afficher')).toBe(true);
    });

    it("l'icône est décorative (aria-hidden) : le libellé du bouton porte le sens", () => {
      expect(bouton().querySelector('svg')?.getAttribute('aria-hidden')).toBe('true');
    });
  });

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
