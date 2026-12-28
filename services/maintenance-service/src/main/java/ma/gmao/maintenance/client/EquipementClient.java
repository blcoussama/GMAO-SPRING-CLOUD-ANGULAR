package ma.gmao.maintenance.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient("equipement-service")
public interface EquipementClient {

    @GetMapping("/api/equipements/{id}")
    Equipement lire(@PathVariable("id") Long id);

    @GetMapping("/api/equipements/{id}/nomenclature")
    List<LigneNomenclature> nomenclature(@PathVariable("id") Long id);

    /** Champs utiles de la fiche d'un équipement. */
    record Equipement(Long id, String code, int criticite, String statut) {

        public boolean estArchive() {
            return "ARCHIVE".equals(statut);
        }
    }

    record LigneNomenclature(Long pieceId, int quantiteMontee) {
    }
}
