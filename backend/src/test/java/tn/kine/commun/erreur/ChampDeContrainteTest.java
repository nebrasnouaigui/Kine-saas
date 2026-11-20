package tn.kine.commun.erreur;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tn.kine.commun.erreur.Exceptions.ErreurChamp;

/** Association exacte (par nom) entre les CHECK nommés de V3 et les champs du contrat ; plus de « contains ». */
class ChampDeContrainteTest {

    @Test
    void chaque_check_nomme_correspond_a_son_champ() {
        assertThat(ApiExceptionHandler.champDeContrainte("ck_cabinet_duree_defaut")).isEqualTo(new ErreurChamp("dureeSeanceDefautMinutes", "OUT_OF_RANGE"));
        assertThat(ApiExceptionHandler.champDeContrainte("ck_serie_duree")).isEqualTo(new ErreurChamp("dureeMinutes", "OUT_OF_RANGE"));
        assertThat(ApiExceptionHandler.champDeContrainte("ck_rdv_fin_apres_debut")).isEqualTo(new ErreurChamp("dureeMinutes", "OUT_OF_RANGE"));
        assertThat(ApiExceptionHandler.champDeContrainte("ck_serie_nombre")).isEqualTo(new ErreurChamp("nombre", "OUT_OF_RANGE"));
    }

    @Test
    void un_nom_inconnu_ou_voisin_ne_correspond_a_rien() {
        assertThat(ApiExceptionHandler.champDeContrainte("ck_rdv_statut")).isEqualTo(new ErreurChamp("corps", "INVALID"));
        assertThat(ApiExceptionHandler.champDeContrainte("ck_autre_duree_xyz")).isEqualTo(new ErreurChamp("corps", "INVALID"));
        assertThat(ApiExceptionHandler.champDeContrainte(null)).isEqualTo(new ErreurChamp("corps", "INVALID"));
    }
}
