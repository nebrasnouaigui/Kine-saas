import { ComponentFixture, TestBed } from '@angular/core/testing';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { I18nService } from '../../core/i18n/i18n.service';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { PARAMETRES, rdv } from '../../testing/agenda.fixtures';
import { SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { AgendaJourComponent } from './agenda-jour.component';
import { AgendaSemaineComponent } from './agenda-semaine.component';
import { JourAgenda } from './agenda.store';

const jour = (j: string, o: Partial<JourAgenda> = {}): JourAgenda => ({ jour: j, rdvs: [], ferie: null, nbSeancesFerie: 0, ...o });

describe('Bandeau « Férié » de l\'agenda (S3b-3)', () => {
  const q = <T extends HTMLElement>(el: HTMLElement, id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;

  async function preparer() {
    await TestBed.configureTestingModule({ imports: [AgendaJourComponent, AgendaSemaineComponent], providers: providersTest() }).compileComponents();
    connecterEn(SECRETAIRE);
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    chargerTraductionsFr();
  }

  describe('AgendaJourComponent (vue jour)', () => {
    let fixture: ComponentFixture<AgendaJourComponent>;
    const monter = async (j: JourAgenda) => {
      await preparer();
      fixture = TestBed.createComponent(AgendaJourComponent);
      fixture.componentRef.setInput('jour', j);
      await fixture.whenStable();
      fixture.detectChanges();
      return fixture.nativeElement as HTMLElement;
    };

    it('jour férié : bandeau en TEXTE « Férié : libellé », avec nom accessible', async () => {
      const el = await monter(jour('2026-12-09', { ferie: 'Férié de test' }));
      const b = q(el, 'jour-ferie-2026-12-09')!;
      expect(b).toBeTruthy();
      expect(b.textContent).toContain('Férié : Férié de test');
      expect(b.getAttribute('role')).toBe('note');
      expect(el.textContent).not.toMatch(/\b(agenda|common)\.[A-Za-z]/);
    });

    it('jour ordinaire : aucun bandeau', async () => {
      const el = await monter(jour('2026-12-08'));
      expect(q(el, 'jour-ferie-2026-12-08')).toBeNull();
      expect(el.querySelector('[data-testid^="jour-ferie-"]')).toBeNull();
    });

    it('jour férié sans séance : pas de ligne « séance planifiée »', async () => {
      const el = await monter(jour('2026-12-09', { ferie: 'Test' }));
      expect(q(el, 'jour-ferie-seances-2026-12-09')).toBeNull();
    });

    it('jour férié avec séances : le bandeau ajoute « N séance(s) planifiée(s) ce jour » (pluriel et singulier) ; les rendez-vous restent affichés', async () => {
      const mer = '2026-12-09T00:00:00Z';
      const el = await monter(jour('2026-12-09', { ferie: 'Test', nbSeancesFerie: 2, rdvs: [rdv('a', '09:00', 30, { debut: mer }), rdv('b', '10:00', 30, { debut: mer })] }));
      expect(q(el, 'jour-ferie-seances-2026-12-09')?.textContent).toContain('2 séances planifiées ce jour');
      expect(el.querySelectorAll('app-rdv-carte').length).toBe(2);
      expect(q(el, 'jour-vide-2026-12-09')).toBeNull();
      fixture.componentRef.setInput('jour', jour('2026-12-09', { ferie: 'Test', nbSeancesFerie: 1, rdvs: [rdv('a', '09:00', 30, { debut: mer })] }));
      fixture.detectChanges();
      expect(q(el, 'jour-ferie-seances-2026-12-09')?.textContent).toContain('1 séance planifiée ce jour');
    });
  });

  describe('RTL (arabe actif en test, drapeau de production éteint)', () => {
    afterEach(() => document.documentElement.setAttribute('dir', 'ltr'));

    it('dir=rtl : le bandeau et le décompte sont rendus (texte, date en arabe)', async () => {
      await preparer();
      TestBed.inject(I18nService).utiliser('ar');
      expect(document.documentElement.getAttribute('dir')).toBe('rtl');
      const fixture = TestBed.createComponent(AgendaJourComponent);
      fixture.componentRef.setInput('jour', jour('2026-12-09', { ferie: 'Férié de test', nbSeancesFerie: 2 }));
      await fixture.whenStable();
      fixture.detectChanges();
      const el = fixture.nativeElement as HTMLElement;
      expect(q(el, 'jour-ferie-2026-12-09')?.textContent).toContain('Férié de test');
      expect(q(el, 'jour-ferie-seances-2026-12-09')).toBeTruthy();
    });

    it('feuilles de style des écrans S3b en propriétés CSS logiques (aucun left, right, margin-left, padding-right, text-align: left)', () => {
      for (const f of ['agenda-jour.component.ts', 'serie-dialog.component.ts', '../cabinet/jours-feries.component.ts']) {
        const src = readFileSync(resolve(process.cwd(), 'src/app/features/agenda', f), 'utf8');
        expect(src, f).not.toMatch(/(margin|padding|border)-(left|right)|[^-]\b(left|right)\s*:|text-align:\s*(left|right)/);
      }
    });
  });

  describe('AgendaSemaineComponent (vue semaine)', () => {
    it('le bandeau est porté par la colonne du jour férié seulement', async () => {
      await preparer();
      const fixture = TestBed.createComponent(AgendaSemaineComponent);
      fixture.componentRef.setInput('jours', [jour('2026-12-08'), jour('2026-12-09', { ferie: 'Férié de test' }), jour('2026-12-10')]);
      await fixture.whenStable();
      fixture.detectChanges();
      const el = fixture.nativeElement as HTMLElement;
      expect(el.querySelectorAll('[data-testid^="jour-ferie-2026"]').length).toBe(1);
      expect(q(el, 'jour-ferie-2026-12-09')?.textContent).toContain('Férié : Férié de test');
    });
  });
});
