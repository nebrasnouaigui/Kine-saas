import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { AuditLog, PageAuditLog } from '../../core/api/models';
import { Router } from '@angular/router';
import { vi } from 'vitest';
import { providersTest } from '../../testing/fixtures';
import { AuditJournalComponent } from './audit-journal.component';

const ligne = (action: AuditLog['action'], i: number): AuditLog => ({
  id: `30000000-0000-4000-8000-00000000000${i}`, occurredAt: '2026-11-15T09:00:00+01:00', utilisateurId: null,
  utilisateurNom: 'Kine Demo', action, ressourceType: null, ressourceId: null, ressourceLibelle: null, patientId: null, ip: '127.0.0.1',
});
const page = (content: AuditLog[], total = content.length): PageAuditLog => ({ content, page: 0, size: 20, totalElements: total });

describe('AuditJournalComponent', () => {
  let fixture: ComponentFixture<AuditJournalComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [AuditJournalComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AuditJournalComponent);
    el = fixture.nativeElement;
    await fixture.whenStable();
  });
  afterEach(() => http.verify());

  it('affiche le type de ressource (clé i18n) et le libellé (nom du patient)', async () => {
    const l: AuditLog = { ...ligne('READ_PATIENT', 3), ressourceType: 'PATIENT', ressourceLibelle: 'Fictif Alice', patientId: 'p' };
    http.expectOne((r) => r.url === '/api/v1/audit-logs').flush(page([l, { ...ligne('LOGIN', 4), ressourceType: 'PEC_FUTUR' }]));
    await fixture.whenStable();
    fixture.detectChanges();
    const cellules = el.querySelectorAll('[data-testid="audit-ressource"]');
    expect(cellules[0].textContent).toContain('audit.ressource.PATIENT');
    expect(cellules[0].querySelector('[data-testid="audit-ressource-libelle"]')?.textContent).toContain('Fictif Alice');
    // type inconnu toléré : affiché tel quel, sans libellé
    expect(cellules[1].textContent).toContain('PEC_FUTUR');
    expect(cellules[1].querySelector('[data-testid="audit-ressource-libelle"]')).toBeNull();
  });

  it('S1-8 : affiche le nom du patient ; S1-9 : « patient indisponible » quand le libellé est nul (sans erreur)', async () => {
    const connu: AuditLog = { ...ligne('READ_PATIENT', 5), ressourceType: 'PATIENT', ressourceLibelle: 'Fictif Alice', patientId: 'p1' };
    const archive: AuditLog = { ...ligne('READ_PATIENT', 6), ressourceType: 'PATIENT', ressourceLibelle: null, patientId: 'p2' };
    const consent: AuditLog = { ...ligne('CREATE_CONSENTEMENT', 7), ressourceType: 'CONSENTEMENT', ressourceLibelle: null, patientId: 'p2' };
    const sansPatient: AuditLog = { ...ligne('READ_AUDIT', 8), ressourceType: 'AUDIT' };
    http.expectOne((r) => r.url === '/api/v1/audit-logs').flush(page([connu, archive, consent, sansPatient]));
    await fixture.whenStable();
    fixture.detectChanges();
    const cellules = el.querySelectorAll('[data-testid="audit-ressource"]');
    expect(cellules[0].textContent).toContain('Fictif Alice');
    expect(cellules[0].querySelector('[data-testid="audit-patient-indisponible"]')).toBeNull();
    expect(cellules[1].querySelector('[data-testid="audit-patient-indisponible"]')?.textContent).toContain('audit.patient_indisponible');
    expect(cellules[2].querySelector('[data-testid="audit-patient-indisponible"]')?.textContent).toContain('audit.patient_indisponible');
    expect(cellules[3].querySelector('[data-testid="audit-patient-indisponible"]')).toBeNull();
    expect(q('audit-erreur')).toBeNull();
  });

  it("filtre par patientId (paramètre d'URL) : transmis au contrat, avec bouton pour retirer le filtre", async () => {
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({ imports: [AuditJournalComponent], providers: providersTest() }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(AuditJournalComponent);
    fixture.componentRef.setInput('patientId', '30000000-0000-4000-8000-000000000001');
    el = fixture.nativeElement;
    await fixture.whenStable();
    const r = http.expectOne((req) => req.url === '/api/v1/audit-logs');
    expect(r.request.params.get('patientId')).toBe('30000000-0000-4000-8000-000000000001');
    r.flush(page([]));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('audit-patient-filtre')).toBeTruthy();
    q<HTMLButtonElement>('audit-patient-filtre-retirer').click();
    expect(navigate).toHaveBeenCalledWith(['/audit']);
  });

  it('sans filtre patient : pas de paramètre patientId ni de bandeau de filtre', async () => {
    const r = http.expectOne((req) => req.url === '/api/v1/audit-logs');
    expect(r.request.params.has('patientId')).toBe(false);
    r.flush(page([]));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('audit-patient-filtre')).toBeNull();
  });

  it('charge la première page (20) et affiche action et utilisateur', async () => {
    const r = http.expectOne((req) => req.url === '/api/v1/audit-logs');
    expect(r.request.params.get('page')).toBe('0');
    expect(r.request.params.get('size')).toBe('20');
    expect(r.request.params.has('from')).toBe(false);
    r.flush(page([ligne('LOGIN', 1), ligne('LOGOUT', 2)]));
    await fixture.whenStable();
    fixture.detectChanges();
    const lignes = el.querySelectorAll('[data-testid="audit-ligne"]');
    expect(lignes.length).toBe(2);
    expect(lignes[0].textContent).toContain('audit.actions.LOGIN');
    expect(lignes[0].textContent).toContain('Kine Demo');
  });

  it('filtre par dates et action puis revient à la page 0', async () => {
    http.expectOne((req) => req.url === '/api/v1/audit-logs').flush(page([]));
    await fixture.whenStable();
    const set = (id: string, v: string) => {
      const i = q<HTMLInputElement>(id);
      i.value = v;
      i.dispatchEvent(new Event('input'));
    };
    set('audit-from', '2026-11-01');
    set('audit-to', '2026-11-15');
    q<HTMLButtonElement>('audit-filtrer').click();
    await fixture.whenStable();
    const r = http.expectOne((req) => req.url === '/api/v1/audit-logs');
    expect(r.request.params.get('from')).toBe('2026-11-01');
    expect(r.request.params.get('to')).toBe('2026-11-15');
    expect(r.request.params.get('page')).toBe('0');
    r.flush(page([]));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('audit-vide')).toBeTruthy();
  });

  it('403 : affiche une erreur i18n', async () => {
    http.expectOne((req) => req.url === '/api/v1/audit-logs').flush({ status: 403, code: 'F' }, { status: 403, statusText: 'F' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(q('audit-erreur').textContent).toContain('error.UNKNOWN');
  });

  it('N2 : erreur 400 après un chargement réussi vide la liste et garde l erreur', async () => {
    http.expectOne((req) => req.url === '/api/v1/audit-logs').flush(page([ligne('LOGIN', 1), ligne('LOGOUT', 2)], 2));
    await fixture.whenStable();
    fixture.detectChanges();
    expect(el.querySelectorAll('[data-testid="audit-ligne"]').length).toBe(2);
    q<HTMLButtonElement>('audit-filtrer').click();
    await fixture.whenStable();
    http.expectOne((req) => req.url === '/api/v1/audit-logs').flush({ status: 400, code: 'X' }, { status: 400, statusText: 'Bad Request' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(el.querySelectorAll('[data-testid="audit-ligne"]').length).toBe(0);
    expect(q('audit-erreur')).toBeTruthy();
    expect(q<HTMLElement>('audit-paginator').textContent).not.toContain('2 of 2');
  });
});
