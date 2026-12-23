// Génère frontend/src/testids.reference.txt, ou le complète : le script n'AJOUTE jamais de retrait. Un identifiant disparu reste dans la référence
// et fait échouer le garde-fou ; le retirer de la référence est un acte de revue, à justifier dans le commit.
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { SRC, referenceActuelle } from './garde-fous-lib.mjs';

const chemin = join(SRC, 'testids.reference.txt');
const deja = existsSync(chemin) ? readFileSync(chemin, 'utf8').split('\n').filter(Boolean) : [];
const toutes = [...new Set([...deja, ...referenceActuelle()])].sort();
writeFileSync(chemin, toutes.join('\n') + '\n');
console.log(`${toutes.length} identifiants dans la référence (${toutes.length - deja.length} ajoutés).`);
