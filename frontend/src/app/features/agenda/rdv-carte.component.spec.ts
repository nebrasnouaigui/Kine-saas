import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RendezVous } from '../../core/api/agenda.models';
import { ECRAN_MOBILE } from '../../core/layout/utilisation-mobile';
import { CabinetStore } from '../../core/cabinet/cabinet.store';
import { PARAMETRES, rdv } from '../../testing/agenda.fixtures';
import { KINE, SECRETAIRE, chargerTraductionsFr, connecterEn, providersTest } from '../../testing/fixtures';
import { ActionRdv, RdvCarteComponent } from './rdv-carte.component';

const pecResume = (o: object = {}) => ({ id: 'pec-1', code: '13/2026/0001', statutAccord: 'ACCORDEE', restantes: 4, alerte: false, ...o });

/** U2.2 à U2.6 : une seule action principale par carte de séance, les autres conservées dans le DOM avec leurs data-testid. */
describe('RdvCarteComponent (S-UI-2)', () => {
  function monter(r: RendezVous, opts: { moi?: typeof KINE; mobile?: boolean; compact?: boolean } = {}) {
    TestBed.configureTestingModule({
      imports: [RdvCarteComponent],
      providers: [...providersTest(), provideRouter([]), { provide: ECRAN_MOBILE, useValue: signal(opts.mobile ?? false) }],
    });
    chargerTraductionsFr();
    connecterEn(opts.moi ?? KINE);
    TestBed.inject(CabinetStore).appliquer(PARAMETRES);
    const f = TestBed.createComponent(RdvCarteComponent);
    f.componentRef.setInput('rdv', r);
    if (opts.compact) f.componentRef.setInput('compact', true);
    const emises: ActionRdv[] = [];
    f.componentInstance.action.subscribe((a) => emises.push(a));
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    const q = (id: string) => el.querySelector(`[data-testid="${id}"]`) as HTMLElement | null;
    return { f, el, q, emises, principaux: () => Array.from(el.querySelectorAll('button.mat-mdc-unelevated-button')) as HTMLElement[] };
  }

  describe('une seule action principale, selon le tableau de statuts (U2.2)', () => {
    it('séance Prévue : « Marquer comme faite » (le bouton Effectué actuel, même data-testid)', () => {
      const { q, principaux } = monter(rdv('a', '09:00'));
      expect(principaux()).toHaveLength(1);
      expect(principaux()[0].getAttribute('data-testid')).toBe('rdv-action-EFFECTUE-a');
      expect(principaux()[0].textContent?.trim()).toBe('Marquer comme faite');
      expect(q('rdv-statut-a')?.textContent).toContain('Prévue');
    });

    it('séance faite : « Encaisser » (même data-testid rdv-encaisser-<id>), statut « Faite »', () => {
      const { q, principaux } = monter(rdv('a', '09:00', 30, { statut: 'EFFECTUE' }));
      expect(principaux().map((b) => b.getAttribute('data-testid'))).toEqual(['rdv-encaisser-a']);
      expect(principaux()[0].textContent?.trim()).toBe('Encaisser');
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE');
    });

    it('séance faite hors accord : « Faite, hors accord CNAM » (nuance Attention, jamais Erreur), principal « Encaisser »', () => {
      const { q, principaux, el } = monter(rdv('a', '09:00', 30, { statut: 'EFFECTUE', horsAccord: true, pec: pecResume({ restantes: 0 }) }));
      expect(q('rdv-statut-a')?.textContent).toContain('Faite, hors accord CNAM');
      expect(el.querySelector('[data-testid="rdv-statut-a"] [data-nuance]')?.getAttribute('data-nuance')).toBe('attention');
      expect(principaux().map((b) => b.getAttribute('data-testid'))).toEqual(['rdv-encaisser-a']);
      expect(q('rdv-hors-accord-a')).not.toBeNull();
    });

    it('séance faite, accord en attente (kiné) : « Saisir la réponse de la CNAM » est le principal ; « Encaisser » reste dans les autres actions', () => {
      const { q, principaux, emises } = monter(rdv('a', '09:00', 30, { statut: 'EFFECTUE', pec: pecResume({ statutAccord: 'EN_ATTENTE', restantes: null }) }));
      expect(q('rdv-statut-a')?.textContent).toContain('Faite, accord en attente');
      expect(principaux().map((b) => b.getAttribute('data-testid'))).toEqual(['rdv-saisir-accord-a']);
      expect(q('autres-actions')?.contains(q('rdv-encaisser-a'))).toBe(true);
      principaux()[0].click();
      expect(emises).toEqual([{ type: 'accord', rdv: expect.objectContaining({ id: 'a' }) }]);
    });

    it.each(['ABSENT', 'ANNULE'] as const)('séance %s : « Replanifier » (l’action « Remettre à planifié » existante, même data-testid), autres actions repliées', (statut) => {
      const { q, principaux, emises } = monter(rdv('a', '09:00', 30, { statut }));
      expect(principaux().map((b) => b.getAttribute('data-testid'))).toEqual(['rdv-action-PLANIFIE-a']);
      expect(principaux()[0].textContent?.trim()).toBe('Replanifier');
      expect(q('autres-actions')).not.toBeNull();
      principaux()[0].click();
      expect(emises).toEqual([{ type: 'statut', statut: 'PLANIFIE', rdv: expect.objectContaining({ id: 'a' }) }]);
    });

    it('séance annulée : carte atténuée, libellé « Annulée »', () => {
      const { el, q } = monter(rdv('a', '09:00', 30, { statut: 'ANNULE' }));
      expect(el.querySelector('article')?.classList.contains('attenuee')).toBe(true);
      expect(q('rdv-statut-a')?.textContent).toContain('Annulée');
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('ANNULE');
    });

    it('séance Patient absent : libellé « Patient absent »', () => {
      const { q } = monter(rdv('a', '09:00', 30, { statut: 'ABSENT' }));
      expect(q('rdv-statut-a')?.textContent).toContain('Patient absent');
    });
  });

  describe('toutes les actions existantes restent dans le DOM avec leurs data-testid (U2.3)', () => {
    it('séance Prévue avec PEC : Absent, Annulé, Détacher, Déplacer, Durée', () => {
      const { q } = monter(rdv('a', '09:00', 30, { pec: pecResume() }));
      for (const id of ['rdv-action-ABSENT-a', 'rdv-action-ANNULE-a', 'rdv-detacher-a', 'rdv-deplacer-a', 'rdv-modifier-duree-a']) expect(q(id), id).not.toBeNull();
      expect(q('rdv-rattacher-a')).toBeNull();
    });

    it('séance Prévue sans PEC : « Rattacher à une PEC » à la place de « Détacher »', () => {
      const { q } = monter(rdv('a', '09:00'));
      expect(q('rdv-rattacher-a')).not.toBeNull();
      expect(q('rdv-detacher-a')).toBeNull();
    });

    it('séance faite : Absent, Annulé, Remettre à planifié (PLANIFIE), Déplacer, Durée, Détacher et Encaisser', () => {
      const { q } = monter(rdv('a', '09:00', 30, { statut: 'EFFECTUE', pec: pecResume() }));
      for (const id of ['rdv-action-ABSENT-a', 'rdv-action-ANNULE-a', 'rdv-action-PLANIFIE-a', 'rdv-deplacer-a', 'rdv-modifier-duree-a', 'rdv-detacher-a', 'rdv-encaisser-a']) expect(q(id), id).not.toBeNull();
      expect(q('rdv-action-PLANIFIE-a')?.textContent?.trim()).toBe('Remettre à planifié');
    });

    it('séance absente : Marquer comme faite (correction), Annulé et Rattacher restent disponibles ; pas de Déplacer ni Durée (séance inactive)', () => {
      const { q } = monter(rdv('a', '09:00', 30, { statut: 'ABSENT' }));
      for (const id of ['rdv-action-EFFECTUE-a', 'rdv-action-ANNULE-a', 'rdv-rattacher-a']) expect(q(id), id).not.toBeNull();
      expect(q('rdv-deplacer-a')).toBeNull();
      expect(q('rdv-modifier-duree-a')).toBeNull();
    });

    it('≥ 768 px : les autres actions sont visibles dans un groupe déplié (aucun menu à ouvrir) ; mobile : repliées dans un details, testids présents', () => {
      const bureau = monter(rdv('a', '09:00'));
      expect(bureau.el.querySelector('details')).toBeNull();
      TestBed.resetTestingModule();
      const mobile = monter(rdv('a', '09:00'), { mobile: true });
      expect(mobile.el.querySelector('details')).not.toBeNull();
      expect((mobile.el.querySelector('details') as HTMLDetailsElement).open).toBe(false);
      expect(mobile.q('rdv-action-ABSENT-a')).not.toBeNull();
    });

    it('chaque clic émet la même action que l’ancienne carte (le parent exécute)', () => {
      const { q, emises } = monter(rdv('a', '09:00', 30, { pec: pecResume() }));
      q('rdv-action-ABSENT-a')!.click();
      q('rdv-deplacer-a')!.click();
      q('rdv-modifier-duree-a')!.click();
      q('rdv-detacher-a')!.click();
      expect(emises.map((e) => e.type)).toEqual(['statut', 'deplacer', 'duree', 'detacher']);
    });

    it('aria-labels contextuels (patient « Prénom Nom » et heure) conservés sur les boutons', () => {
      const { q } = monter(rdv('a', '09:00', 30, { pec: pecResume() }));
      expect(q('rdv-action-ABSENT-a')?.getAttribute('aria-label')).toContain('Amel Fictif');
      expect(q('rdv-detacher-a')?.getAttribute('aria-label')).toContain('09:00');
    });
  });

  describe('garde-fous de la revue (R11, R14, R15, R17)', () => {
    it('R11 : « sans accord » seulement sur une séance FAITE dont l’accord est en attente', () => {
      const enAttente = pecResume({ statutAccord: 'EN_ATTENTE', restantes: null });
      expect(monter(rdv('a', '09:00', 30, { statut: 'EFFECTUE', pec: enAttente })).q('rdv-sans-accord-a')).not.toBeNull();
      for (const statut of ['PLANIFIE', 'ABSENT', 'ANNULE'] as const) {
        TestBed.resetTestingModule();
        expect(monter(rdv('a', '09:00', 30, { statut, pec: enAttente })).q('rdv-sans-accord-a'), statut).toBeNull();
      }
    });

    it.each(['PLANIFIE', 'EFFECTUE', 'ABSENT', 'ANNULE'] as const)('R14 : séance %s, l’action qui mène à ce même statut n’est pas proposée', (statut) => {
      const { q } = monter(rdv('a', '09:00', 30, { statut }));
      expect(q(`rdv-action-${statut}-a`)).toBeNull();
    });

    it.each(['PLANIFIE', 'ABSENT', 'ANNULE'] as const)('R15 : séance %s (non effectuée), « Encaisser » n’est pas proposé (le serveur répondrait 409)', (statut) => {
      const { q } = monter(rdv('a', '09:00', 30, { statut }));
      expect(q('rdv-encaisser-a')).toBeNull();
    });

    it('R17 : sans la permission ENCAISSER, séance faite : ni bouton principal ni action « Encaisser »', () => {
      const sansEncaisser = { ...KINE, permissions: KINE.permissions.filter((p) => p !== 'ENCAISSER') };
      const { q } = monter(rdv('a', '09:00', 30, { statut: 'EFFECTUE' }), { moi: sansEncaisser });
      expect(q('rdv-encaisser-a')).toBeNull();
    });
  });

  /** D-120 : le paiement de la séance est connu de l'agenda (`RendezVous.encaissement`, objet ou null, clé toujours présente). */
  describe('paiement connu de l’agenda (D-120, U2.2)', () => {
    const faite = (o: Partial<RendezVous> = {}) => rdv('a', '09:00', 30, { statut: 'EFFECTUE', ...o });
    const enc = (statut: string, soldeMillimes = 0) => ({ statut, soldeMillimes }) as unknown as RendezVous['encaissement'];

    it('encaissement null ou absent : « Faite », principal « Encaisser » (comportement d’avant)', () => {
      for (const r of [faite({ encaissement: null }), faite()]) {
        TestBed.resetTestingModule();
        const { q, principaux } = monter(r);
        expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE');
        expect(principaux().map((b) => b.textContent?.trim())).toEqual(['Encaisser']);
      }
    });

    it('AUCUN : « Faite, à encaisser » (Attention), principal « Encaisser » (rdv-encaisser-<id>)', () => {
      const { q, principaux, el } = monter(faite({ encaissement: enc('AUCUN', 26500) }));
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE_A_ENCAISSER');
      expect(q('rdv-statut-a')?.textContent).toContain('Faite, à encaisser');
      expect(el.querySelector('[data-testid="rdv-statut-a"] [data-nuance]')?.getAttribute('data-nuance')).toBe('attention');
      expect(principaux().map((b) => [b.getAttribute('data-testid'), b.textContent?.trim()])).toEqual([['rdv-encaisser-a', 'Encaisser']]);
    });

    it('PARTIEL : « Faite, paiement partiel », principal « Encaisser le reste » qui émet l’action encaisser', () => {
      const { q, principaux, emises } = monter(faite({ encaissement: enc('PARTIEL', 11500) }));
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE_PARTIEL');
      expect(q('rdv-statut-a')?.textContent).toContain('Faite, paiement partiel');
      expect(principaux().map((b) => [b.getAttribute('data-testid'), b.textContent?.trim()])).toEqual([['rdv-encaisser-a', 'Encaisser le reste']]);
      principaux()[0].click();
      expect(emises).toEqual([{ type: 'encaisser', rdv: expect.objectContaining({ id: 'a' }) }]);
    });

    it('SOLDE sans PEC : « Faite et payée », principal « Remettre la facture »', () => {
      const { q, principaux } = monter(faite({ encaissement: enc('SOLDE') }));
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE_PAYEE');
      expect(q('rdv-statut-a')?.textContent).toContain('Faite et payée');
      expect(principaux().map((b) => [b.getAttribute('data-testid'), b.textContent?.trim()])).toEqual([['rdv-encaisser-a', 'Remettre la facture']]);
    });

    it('SOLDE avec PEC et accord : « Faite et payée », aucun bouton principal d’encaissement', () => {
      const { q, principaux } = monter(faite({ encaissement: enc('SOLDE'), pec: pecResume() }));
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE_PAYEE');
      expect(principaux()).toEqual([]);
    });

    it('« hors accord » et « accord en attente » priment sur le paiement', () => {
      const horsAccord = monter(faite({ horsAccord: true, pec: pecResume({ restantes: 0 }), encaissement: enc('PARTIEL', 5000) }));
      expect(horsAccord.q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE_HORS_ACCORD');
      TestBed.resetTestingModule();
      const attente = monter(faite({ pec: pecResume({ statutAccord: 'EN_ATTENTE', restantes: null }), encaissement: enc('SOLDE') }));
      expect(attente.q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE_SANS_ACCORD');
    });

    it('valeur de paiement inconnue (futur serveur) : « Faite », jamais d’erreur', () => {
      const { q } = monter(faite({ encaissement: enc('QUELQUE_CHOSE') }));
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('EFFECTUE');
    });

    it('séance non effectuée : un paiement parasite ne change ni le statut ni le bouton', () => {
      const { q, principaux } = monter(rdv('a', '09:00', 30, { statut: 'PLANIFIE', encaissement: enc('SOLDE') }));
      expect(q('rdv-statut-a')?.getAttribute('data-code')).toBe('PLANIFIE');
      expect(principaux().map((b) => b.getAttribute('data-testid'))).toEqual(['rdv-action-EFFECTUE-a']);
    });

    it('sans la permission ENCAISSER : ni « Encaisser le reste » ni « Remettre la facture » (jamais de bouton vers un 403)', () => {
      const sansEncaisser = { ...KINE, permissions: KINE.permissions.filter((p) => p !== 'ENCAISSER') };
      for (const e of [enc('PARTIEL', 1), enc('SOLDE')]) {
        TestBed.resetTestingModule();
        const { q } = monter(faite({ encaissement: e }), { moi: sansEncaisser });
        expect(q('rdv-encaisser-a')).toBeNull();
      }
    });

    it('la secrétaire (droit ENCAISSER) garde « Encaisser le reste »', () => {
      const { principaux } = monter(faite({ encaissement: enc('PARTIEL', 1) }), { moi: SECRETAIRE });
      expect(principaux().map((b) => b.textContent?.trim())).toEqual(['Encaisser le reste']);
    });
  });

  it('R23 : la hauteur minimale du bloc est proportionnelle à la durée (0,16 rem par minute)', () => {
    const hauteur = (d: number) => {
      const { el } = monter(rdv('a', '09:00', d));
      const v = parseFloat((el.querySelector('article') as HTMLElement).style.minBlockSize);
      TestBed.resetTestingModule();
      return v;
    };
    expect(hauteur(30)).toBeCloseTo(4.8, 5);
    expect(hauteur(45)).toBeCloseTo(7.2, 5);
    expect(hauteur(60)).toBeCloseTo(9.6, 5);
  });

  describe('droits (U2.5) : jamais de bouton qui mène à un 403', () => {
    it('secrétaire, séance Prévue dont l’accord est épuisé : « À faire par le kiné : valider la séance au-delà de l’accord » à la place du bouton', () => {
      const { q, el, principaux } = monter(rdv('a', '09:00', 30, { pec: pecResume({ restantes: 0 }) }), { moi: SECRETAIRE });
      expect(el.textContent).toContain("À faire par le kiné : valider la séance au-delà de l'accord");
      expect(q('rdv-action-EFFECTUE-a')).toBeNull();
      expect(principaux()).toHaveLength(0);
    });

    it('kiné, même séance : le bouton « Marquer comme faite » et le dialogue de confirmation restent inchangés', () => {
      const { q, principaux } = monter(rdv('a', '09:00', 30, { pec: pecResume({ restantes: 0 }) }), { moi: KINE });
      expect(principaux().map((b) => b.getAttribute('data-testid'))).toEqual(['rdv-action-EFFECTUE-a']);
      expect(q('rdv-action-EFFECTUE-a')?.textContent?.trim()).toBe('Marquer comme faite');
    });

    it('secrétaire, séance Prévue avec séances restantes : le bouton reste', () => {
      const { principaux } = monter(rdv('a', '09:00', 30, { pec: pecResume({ restantes: 3 }) }), { moi: SECRETAIRE });
      expect(principaux().map((b) => b.getAttribute('data-testid'))).toEqual(['rdv-action-EFFECTUE-a']);
    });

    it('secrétaire, séance faite avec accord en attente : « À faire par le kiné : saisir la réponse de la CNAM », « Encaisser » reste utilisable', () => {
      const { q, el } = monter(rdv('a', '09:00', 30, { statut: 'EFFECTUE', pec: pecResume({ statutAccord: 'EN_ATTENTE', restantes: null }) }), { moi: SECRETAIRE });
      expect(el.textContent).toContain('À faire par le kiné : saisir la réponse de la CNAM');
      expect(q('rdv-saisir-accord-a')).toBeNull();
      expect(q('rdv-encaisser-a')).not.toBeNull();
    });

    it('sans droit d’écriture sur l’agenda : aucune action de statut, de déplacement ni de durée', () => {
      const { q } = monter(rdv('a', '09:00'), { moi: { ...SECRETAIRE, permissions: ['AGENDA_LIRE', 'PATIENT_LIRE'] } });
      for (const id of ['rdv-action-EFFECTUE-a', 'rdv-action-ABSENT-a', 'rdv-deplacer-a', 'rdv-modifier-duree-a', 'rdv-rattacher-a']) expect(q(id), id).toBeNull();
    });
  });

  describe('contenu de la carte', () => {
    it('le patient s’affiche « Prénom Nom » (U2.9), lien vers sa fiche', () => {
      const { q } = monter(rdv('a', '09:00'));
      expect(q('rdv-patient-a')?.textContent?.trim()).toBe('Amel Fictif');
      expect(q('rdv-patient-a')?.getAttribute('href')).toContain('/patients/');
    });

    it('patient archivé ou indisponible : texte dédié, pas de lien', () => {
      const r = rdv('a', '09:00');
      const { q } = monter({ ...r, patient: { ...r.patient, nom: '', prenom: '' } });
      expect(q('rdv-patient-a')?.getAttribute('href')).toBeNull();
    });

    it('le statut garde le mot ET l’icône (jamais la couleur seule)', () => {
      const { q } = monter(rdv('a', '09:00'));
      expect(q('rdv-statut-a')?.querySelector('app-icone svg')).not.toBeNull();
      expect(q('rdv-statut-a')?.textContent?.trim().length).toBeGreaterThan(3);
    });

    it('heure, durée et data-statut technique conservés', () => {
      const { q, el } = monter(rdv('a', '09:00', 45));
      expect(q('rdv-heure-a')?.textContent).toContain('09:00');
      expect(q('rdv-duree-a')?.textContent).toContain('45');
      expect(el.querySelector('article')?.getAttribute('data-statut')).toBe('PLANIFIE');
    });

    it('mode compact (vue Semaine, grand écran) : mêmes actions, boutons compacts', () => {
      const { q } = monter(rdv('a', '09:00'), { compact: true });
      expect(q('prochaine-action')?.getAttribute('data-compact')).toBe('true');
      expect(q('rdv-action-ABSENT-a')).not.toBeNull();
    });

    it('une erreur de l’action s’affiche DANS la carte (U2.7), avec le data-testid de l’écran', () => {
      TestBed.configureTestingModule({ imports: [RdvCarteComponent], providers: [...providersTest(), provideRouter([])] });
      chargerTraductionsFr();
      connecterEn(KINE);
      TestBed.inject(CabinetStore).appliquer(PARAMETRES);
      const f = TestBed.createComponent(RdvCarteComponent);
      f.componentRef.setInput('rdv', rdv('a', '09:00'));
      f.componentRef.setInput('erreur', { code: 'CRENEAU_OCCUPE' });
      f.detectChanges();
      const bloc = (f.nativeElement as HTMLElement).querySelector('[data-testid="agenda-erreur-action"]');
      expect(bloc?.getAttribute('data-code')).toBe('CRENEAU_OCCUPE');
    });
  });

  /** Trou révélé par le mutant M2 (revue interne S-UI-3b) : sans le droit, une action n'affiche PAS « À faire par le kiné » partout, seulement pour les deux cas prévus. */
  describe('droits : le texte « À faire par » est réservé aux deux cas prévus (D-128)', () => {
    it('sans ENCAISSER, séance faite non payée ou partielle : ni bouton ni texte « À faire par »', () => {
      const sansEncaisser = { ...KINE, permissions: KINE.permissions.filter((p) => p !== 'ENCAISSER') };
      for (const e of [null, { statut: 'AUCUN', soldeMillimes: 5 }, { statut: 'PARTIEL', soldeMillimes: 5 }, { statut: 'SOLDE', soldeMillimes: 0 }]) {
        TestBed.resetTestingModule();
        const { el, q } = monter(rdv('a', '09:00', 30, { statut: 'EFFECTUE', encaissement: e as RendezVous['encaissement'] }), { moi: sansEncaisser });
        expect(q('rdv-encaisser-a'), JSON.stringify(e)).toBeNull();
        expect(q('action-reservee'), JSON.stringify(e)).toBeNull();
        expect(el.textContent).not.toContain('À faire par');
      }
    });

    it('sans le droit d’écrire dans l’agenda, séance prévue : ni bouton « Marquer comme faite » ni texte « À faire par »', () => {
      const { el, q } = monter(rdv('a', '09:00'), { moi: { ...SECRETAIRE, permissions: ['AGENDA_LIRE', 'PATIENT_LIRE'] } });
      expect(q('rdv-action-EFFECTUE-a')).toBeNull();
      expect(q('action-reservee')).toBeNull();
      expect(el.textContent).not.toContain('À faire par');
    });
  });
});
