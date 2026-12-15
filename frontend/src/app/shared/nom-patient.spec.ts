import { describe, expect, it } from 'vitest';
import { nomPatient } from './nom-patient';

/** U2.9 : à l'écran, l'ordre d'affichage est « Prénom Nom » partout (D-C4, défaut proposé, QO-77). */
describe('nomPatient (ordre d’affichage « Prénom Nom »)', () => {
  it('prénom puis nom', () => {
    expect(nomPatient({ prenom: 'Camille', nom: 'Aubrac' })).toBe('Camille Aubrac');
  });

  it('un prénom vide ou absent ne laisse ni espace ni « null »', () => {
    expect(nomPatient({ prenom: '', nom: 'Aubrac' })).toBe('Aubrac');
    expect(nomPatient({ prenom: null, nom: 'Aubrac' })).toBe('Aubrac');
    expect(nomPatient({ nom: 'Aubrac' })).toBe('Aubrac');
  });

  it('patient archivé ou indisponible (nom et prénom vides) : chaîne vide, l’écran affiche son propre texte', () => {
    expect(nomPatient({ prenom: '', nom: '' })).toBe('');
    expect(nomPatient({})).toBe('');
  });

  it('les espaces superflus sont retirés', () => {
    expect(nomPatient({ prenom: ' Noé ', nom: ' Delorme ' })).toBe('Noé Delorme');
  });
});
