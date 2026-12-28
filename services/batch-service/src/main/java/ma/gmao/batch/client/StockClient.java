package ma.gmao.batch.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import ma.gmao.batch.entity.ClasseAbc;
import ma.gmao.batch.entity.EtatDormance;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient("stock-service")
public interface StockClient {

    @GetMapping("/api/pieces")
    Pieces lister(@RequestParam("page") int page, @RequestParam("size") int taille);

    @PutMapping("/internal/pieces/parametres")
    Bilan enregistrer(@RequestBody Resultats resultats);

    record Pieces(List<Piece> content, Page page) {
    }

    record Page(int totalPages) {
    }

    record Piece(Long id, BigDecimal prixUnitaire, int delaiAppro, int quantitePhysique, EtatDormance etatDormance,
                 Instant datePremiereEntree, Instant dateDerniereSortieOt) {
    }

    record Resultats(String periode, List<Ligne> pieces) {
    }

    /** Seuils null : ceux de la pièce ne changent pas. */
    record Ligne(Long pieceId, ClasseAbc classeAbc, int criticite, EtatDormance etatDormance, Integer stockMin,
                 Integer stockMax) {
    }

    record Bilan(int piecesMisesAJour, int seuilsIgnoresVerrouilles, int alertesEmises) {
    }
}
