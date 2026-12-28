package ma.gmao.batch.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

@FeignClient("equipement-service")
public interface EquipementClient {

    /** Pièces présentes dans une nomenclature ; les autres sont de criticité 3. */
    @GetMapping("/internal/nomenclatures")
    List<CriticitePiece> criticites();

    record CriticitePiece(Long pieceId, int criticite) {
    }
}
