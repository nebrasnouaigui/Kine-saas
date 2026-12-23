// Écrit les cliquets src/styles/baseline-couleurs.json et baseline-rtl.json (état présent).
// À n'utiliser qu'à l'initialisation ou pour ABAISSER un compteur : toute augmentation est refusée en revue (risque A5).
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC, compterCouleurs, compterPhysiques, mesurerTout } from './garde-fous-lib.mjs';

mkdirSync(join(SRC, 'styles'), { recursive: true });
const ecrire = (nom, donnees) => writeFileSync(join(SRC, 'styles', nom), JSON.stringify(donnees, null, 2) + '\n');
const couleurs = mesurerTout(compterCouleurs, (f) => f.endsWith('_tokens.scss'));
const rtl = mesurerTout(compterPhysiques);
ecrire('baseline-couleurs.json', couleurs);
ecrire('baseline-rtl.json', rtl);
console.log(`couleurs : ${Object.keys(couleurs).length} fichiers ; propriétés physiques : ${Object.keys(rtl).length} fichiers`);
