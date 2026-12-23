// Usage : node scripts/mesurer-poids.mjs <dossier de sortie de ng build> [--consigner]
// Compare le poids initial (octets) à frontend/poids-initial.json ; échoue s'il augmente. --consigner écrit la nouvelle valeur (acte de revue).
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { RACINE, poidsInitial } from './garde-fous-lib.mjs';

const [, , sortie, option] = process.argv;
if (!sortie) {
  console.error('Usage : node scripts/mesurer-poids.mjs <dossier de sortie de ng build> [--consigner]');
  process.exit(2);
}
const { total } = poidsInitial(join(sortie, 'browser'));
const fichierRef = join(RACINE, 'poids-initial.json');
const ref = JSON.parse(readFileSync(fichierRef, 'utf8'));
console.log(`Initial mesuré : ${(total / 1000).toFixed(2)} kB (${total} octets) ; consigné : ${(ref.octets / 1000).toFixed(2)} kB (${ref.octets} octets).`);
if (option === '--consigner') {
  writeFileSync(fichierRef, JSON.stringify({ octets: total, note: ref.note }, null, 2) + '\n');
  console.log('Valeur consignée.');
} else if (total > ref.octets) {
  console.error('ECHEC : le bundle initial a augmenté (D-21, ADR-030 décision 10).');
  process.exit(1);
}
