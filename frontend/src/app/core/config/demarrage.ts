import { firstValueFrom } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { ConfigService } from './config.service';

/**
 * Séquence de démarrage (contrat v0.2) : GET /config PUIS GET /auth/me.
 * Ainsi le cookie XSRF-TOKEN existe avant toute écriture. Ne bloque jamais l'application sur une erreur.
 */
export async function demarrer(config: ConfigService, auth: AuthService): Promise<void> {
  await firstValueFrom(config.charger());
  try {
    await firstValueFrom(auth.chargerMoi());
  } catch {
    /* erreur réseau ou serveur : l'écran de connexion/gardes prendront le relais */
  }
}
