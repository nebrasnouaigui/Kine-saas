/**
 * Nom d'un patient tel qu'il s'affiche À L'ÉCRAN : « Prénom Nom » (U2.9, D-C4). Les documents imprimés (facture, reçu, avoir) copient ce qui a été émis
 * et ne passent pas par ici. Les champs vides (patient archivé ou indisponible) ne laissent ni espace ni « null ».
 */
export function nomPatient(p: { prenom?: string | null; nom?: string | null }): string {
  return [p.prenom, p.nom].map((x) => (x ?? '').trim()).filter(Boolean).join(' ');
}
