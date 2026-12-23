import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController, TestRequest } from '@angular/common/http/testing';
import { MatDialog } from '@angular/material/dialog';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { providersTest } from '../../testing/fixtures';
import { ID_P1, ID_P2, erreur400, patient, resume } from '../../testing/patients.fixtures';
import { PatientFormulaireComponent } from './patient-formulaire.component';

const POST = (r: { url: string; method: string }) => r.url === '/api/v1/patients' && r.method === 'POST';
const PUT = (r: { url: string; method: string }) => r.url === `/api/v1/patients/${ID_P1}` && r.method === 'PUT';

describe('PatientFormulaireComponent', () => {
  let fixture: ComponentFixture<PatientFormulaireComponent>;
  let el: HTMLElement;
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.spyOn>;
  const dialogOpen = vi.fn();
  const q = <T extends HTMLElement>(id: string) => el.querySelector(`[data-testid="${id}"]`) as T | null;
  const maj = async () => {
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const saisir = (id: string, valeur: string) => {
    const c = q<HTMLInputElement | HTMLSelectElement>(id)!;
    c.value = valeur;
    c.dispatchEvent(new Event(c instanceof HTMLSelectElement ? 'change' : 'input'));
  };
  const soumettre = async () => {
    q<HTMLButtonElement>('formulaire-submit')!.click();
    await maj();
  };
  const remplirObligatoires = () => {
    saisir('patient-nom', 'Fictif');
    saisir('patient-prenom', 'Amel');
    saisir('patient-telephone', '00 000 101');
  };

  async function monter(id?: string) {
    dialogOpen.mockReset();
    await TestBed.configureTestingModule({
      imports: [PatientFormulaireComponent],
      providers: [...providersTest(), { provide: MatDialog, useValue: { open: dialogOpen } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(PatientFormulaireComponent);
    if (id) fixture.componentRef.setInput('id', id);
    el = fixture.nativeElement;
    await fixture.whenStable();
  }
  afterEach(() => http.verify());

  describe('création', () => {
    beforeEach(() => monter());

    it('refuse sans nom, prénom, téléphone : un message par champ, aucun appel API', async () => {
      await soumettre();
      http.expectNone(POST);
      expect(q('erreur-nom')?.textContent).toContain('validation.REQUIRED');
      expect(q('erreur-prenom')?.textContent).toContain('validation.REQUIRED');
      expect(q('erreur-telephone')?.textContent).toContain('validation.REQUIRED');
      expect(q('erreur-numeroPiece')).toBeNull();
      expect(q('erreur-numeroAffiliation')).toBeNull();
    });

    it('patient hors CNAM : 3 champs suffisent, bloc CNAM replié et vide sans erreur ni avertissement (S2-11)', async () => {
      expect(q('bloc-cnam')?.classList.contains('mat-expanded')).toBe(false);
      remplirObligatoires();
      await soumettre();
      const r = http.expectOne(POST);
      expect(r.request.body).toEqual({
        nom: 'Fictif', prenom: 'Amel', telephone: '00 000 101', dateNaissance: null, adresse: null, typePiece: null, numeroPiece: null,
        numeroAffiliation: null, typeAssure: null, pathologie: null, medecinPrescripteur: null,
      });
      expect(r.request.params.has('confirmerDoublon')).toBe(false);
      r.flush(patient({ id: ID_P1 }), { status: 201, statusText: 'Created' });
      expect(navigate).toHaveBeenCalledWith(['/patients', ID_P1]);
      expect(el.textContent).not.toContain('CNAM');
    });

    it('le libellé du champ affiliation dit « par défaut (repris dans les nouvelles PEC) » (S2-8)', () => {
      expect(el.textContent).toContain('patient.affiliationParDefaut');
    });

    it('passeport + numéro : enregistré (S2-12)', async () => {
      remplirObligatoires();
      saisir('patient-typePiece', 'PASSEPORT');
      saisir('patient-numeroPiece', 'XX000006');
      await soumettre();
      const r = http.expectOne(POST);
      expect(r.request.body).toMatchObject({ typePiece: 'PASSEPORT', numeroPiece: 'XX000006' });
      r.flush(patient(), { status: 201, statusText: 'Created' });
    });

    it('type de pièce sans numéro refusé (REQUIRED sur le numéro) ; numéro sans type refusé (REQUIRED sur le type)', async () => {
      remplirObligatoires();
      saisir('patient-typePiece', 'CIN');
      await soumettre();
      http.expectNone(POST);
      expect(q('erreur-numeroPiece')?.textContent).toContain('validation.REQUIRED');
      saisir('patient-typePiece', '');
      saisir('patient-numeroPiece', '00000001');
      await soumettre();
      http.expectNone(POST);
      expect(q('erreur-typePiece')?.textContent).toContain('validation.REQUIRED');
      expect(q('erreur-numeroPiece')).toBeNull();
    });

    it('affiliation et type d’assuré saisis : envoyés tels quels', async () => {
      remplirObligatoires();
      saisir('patient-numeroAffiliation', '99000001');
      saisir('patient-typeAssure', 'AYANT_DROIT');
      await soumettre();
      const r = http.expectOne(POST);
      expect(r.request.body).toMatchObject({ numeroAffiliation: '99000001', typeAssure: 'AYANT_DROIT' });
      r.flush(patient(), { status: 201, statusText: 'Created' });
    });

    it('médecin prescripteur ou pathologie : facultatifs, envoyés quand renseignés (S2-13)', async () => {
      remplirObligatoires();
      saisir('patient-pathologie', 'lombalgie (exemple)');
      await soumettre();
      const r = http.expectOne(POST);
      expect(r.request.body).toMatchObject({ pathologie: 'lombalgie (exemple)', medecinPrescripteur: null });
      r.flush(patient(), { status: 201, statusText: 'Created' });
    });

    it('naissance dans le futur refusée sans appel', async () => {
      remplirObligatoires();
      saisir('patient-dateNaissance', '2999-01-01');
      await soumettre();
      http.expectNone(POST);
      expect(q('erreur-dateNaissance')?.textContent).toContain('validation.DATE_FUTURE');
    });

    it('400 serveur : erreurs posées sur les champs (REQUIRED, INVALID_FORMAT, DATE_FUTURE) et effacées à la saisie', async () => {
      remplirObligatoires();
      await soumettre();
      http.expectOne(POST).flush(
        erreur400(['telephone', 'INVALID_FORMAT'], ['nom', 'INVALID_LENGTH'], ['numeroAffiliation', 'INVALID_LENGTH'], ['pathologie', 'CODE_INCONNU']),
        { status: 400, statusText: 'Bad Request' },
      );
      await maj();
      expect(q('erreur-telephone')?.textContent).toContain('validation.INVALID_FORMAT');
      expect(q('erreur-nom')?.textContent).toContain('validation.INVALID_LENGTH');
      expect(q('erreur-numeroAffiliation')?.textContent).toContain('validation.INVALID_LENGTH');
      expect(q('erreur-pathologie')?.textContent).toContain('validation.INVALID');
      expect(q('bloc-cnam')?.classList.contains('mat-expanded')).toBe(true);
      saisir('patient-telephone', '00 000 102');
      await maj();
      expect(q('erreur-telephone')).toBeNull();
    });

    it('400 sur un champ inconnu du formulaire : affiché hors champ', async () => {
      remplirObligatoires();
      await soumettre();
      http.expectOne(POST).flush(erreur400(['corps', 'INVALID_FORMAT']), { status: 400, statusText: 'Bad Request' });
      await maj();
      expect(q('formulaire-erreur-champ')?.textContent).toContain('corps');
    });

    it('403 : message i18n, pas de redirection', async () => {
      remplirObligatoires();
      await soumettre();
      http.expectOne(POST).flush({ status: 403, code: 'ACCES_REFUSE' }, { status: 403, statusText: 'Forbidden' });
      await maj();
      expect(q('formulaire-erreur')?.textContent).toContain('error.ACCES_REFUSE');
      expect(navigate).not.toHaveBeenCalled();
    });

    it('409 doublon : ouvre le dialogue ; « créer quand même » renvoie avec confirmerDoublon=true', async () => {
      const probleme = { status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['PIECE'], patientsExistants: [resume({ id: ID_P2 })] };
      dialogOpen.mockReturnValue({ afterClosed: () => of({ action: 'confirmer' }) });
      remplirObligatoires();
      await soumettre();
      http.expectOne(POST).flush(probleme, { status: 409, statusText: 'Conflict' });
      await fixture.whenStable();
      expect(dialogOpen).toHaveBeenCalledTimes(1);
      expect(dialogOpen.mock.calls[0][1].data).toEqual({ probleme, mode: 'creation' });
      const r2: TestRequest = http.expectOne(POST);
      expect(r2.request.params.get('confirmerDoublon')).toBe('true');
      r2.flush(patient(), { status: 201, statusText: 'Created' });
      expect(navigate).toHaveBeenCalledWith(['/patients', ID_P1]);
    });

    it('409 doublon : « ouvrir la fiche existante » navigue sans créer', async () => {
      dialogOpen.mockReturnValue({ afterClosed: () => of({ action: 'ouvrir', id: ID_P2 }) });
      remplirObligatoires();
      await soumettre();
      http.expectOne(POST).flush(
        { status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['AFFILIATION'], patientsExistants: [resume({ id: ID_P2 })] },
        { status: 409, statusText: 'Conflict' },
      );
      await fixture.whenStable();
      http.expectNone(POST);
      expect(navigate).toHaveBeenCalledWith(['/patients', ID_P2]);
    });

    it('409 doublon : annuler laisse le formulaire intact', async () => {
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      remplirObligatoires();
      await soumettre();
      http.expectOne(POST).flush({ status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['PIECE'] }, { status: 409, statusText: 'Conflict' });
      await maj();
      http.expectNone(POST);
      expect(navigate).not.toHaveBeenCalled();
      expect(q<HTMLButtonElement>('formulaire-submit')!.disabled).toBe(false);
    });

    it('double clic : une seule requête tant que la première est en cours', async () => {
      remplirObligatoires();
      q<HTMLButtonElement>('formulaire-submit')!.click();
      q<HTMLButtonElement>('formulaire-submit')!.click();
      await maj();
      const r = http.expectOne(POST);
      r.flush(patient(), { status: 201, statusText: 'Created' });
    });

    it('accessibilité : titre h1, champs obligatoires étiquetés', () => {
      expect(el.querySelectorAll('h1').length).toBe(1);
      expect(el.querySelector('main')).toBeNull(); // le <main> unique est dans le shell
      for (const id of ['patient-nom', 'patient-prenom', 'patient-telephone']) {
        expect(q<HTMLInputElement>(id)!.required).toBe(true);
        expect(q(id)!.closest('mat-form-field')?.querySelector('label, mat-label')).toBeTruthy();
      }
    });
  });

  describe('modification', () => {
    beforeEach(async () => {
      await monter(ID_P1);
      http.expectOne(`/api/v1/patients/${ID_P1}`).flush(patient({ id: ID_P1, adresse: 'Rue Imaginaire', numeroAffiliation: '99000001', typeAssure: 'ASSURE_PRINCIPAL' }));
      await maj();
    });

    it('préremplit la fiche et déplie le bloc CNAM quand il contient une valeur', () => {
      expect(q<HTMLInputElement>('patient-nom')!.value).toBe('Fictif');
      expect(q<HTMLInputElement>('patient-adresse')!.value).toBe('Rue Imaginaire');
      expect(q<HTMLSelectElement>('patient-typePiece')!.value).toBe('CIN');
      expect(q<HTMLInputElement>('patient-numeroAffiliation')!.value).toBe('99000001');
      expect(q('bloc-cnam')?.classList.contains('mat-expanded')).toBe(true);
    });

    it('PUT avec la version lue', async () => {
      saisir('patient-telephone', '00 000 777');
      await soumettre();
      const r = http.expectOne(PUT);
      expect(r.request.body.version).toBe(3);
      expect(r.request.body.telephone).toBe('00 000 777');
      r.flush(patient({ version: 4 }));
      expect(navigate).toHaveBeenCalledWith(['/patients', ID_P1]);
    });

    it('409 VERSION_CONFLICT : message et bouton recharger qui relit la fiche', async () => {
      await soumettre();
      http.expectOne(PUT).flush({ status: 409, code: 'VERSION_CONFLICT' }, { status: 409, statusText: 'Conflict' });
      await maj();
      expect(q('formulaire-conflit')?.textContent).toContain('error.VERSION_CONFLICT');
      q<HTMLButtonElement>('formulaire-recharger')!.click();
      await fixture.whenStable();
      http.expectOne(`/api/v1/patients/${ID_P1}`).flush(patient({ version: 5, telephone: '00 000 555' }));
      await maj();
      expect(q('formulaire-conflit')).toBeNull();
      expect(q<HTMLInputElement>('patient-telephone')!.value).toBe('00 000 555');
    });

    it('doublon en modification : dialogue en mode « modification »', async () => {
      dialogOpen.mockReturnValue({ afterClosed: () => of(undefined) });
      await soumettre();
      http.expectOne(PUT).flush({ status: 409, code: 'DOUBLON_PATIENT', champsEnDoublon: ['PIECE'] }, { status: 409, statusText: 'Conflict' });
      await fixture.whenStable();
      expect(dialogOpen.mock.calls[0][1].data.mode).toBe('modification');
    });
  });

  describe('modification d’une fiche introuvable', () => {
    it('404 : même message qu’un identifiant inexistant, formulaire masqué', async () => {
      await monter(ID_P1);
      http.expectOne(`/api/v1/patients/${ID_P1}`).flush({ status: 404, code: 'RESSOURCE_INTROUVABLE' }, { status: 404, statusText: 'Not Found' });
      await maj();
      expect(q('patient-introuvable')?.textContent).toContain('error.RESSOURCE_INTROUVABLE');
      expect(q('patient-form')).toBeNull();
    });
  });
});
