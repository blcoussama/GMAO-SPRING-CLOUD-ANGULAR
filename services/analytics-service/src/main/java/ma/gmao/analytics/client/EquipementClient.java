package ma.gmao.analytics.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient("equipement-service")
public interface EquipementClient {

    @GetMapping("/api/equipements")
    Equipements lister(@RequestParam("page") int page, @RequestParam("size") int taille);

    record Equipements(List<Equipement> content, Page page) {
    }

    record Page(int totalPages) {
    }

    record Equipement(Long id, String code, String designation, Long atelierId, String atelierNom, String statut) {
    }
}
