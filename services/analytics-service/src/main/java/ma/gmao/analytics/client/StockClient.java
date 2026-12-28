package ma.gmao.analytics.client;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient("stock-service")
public interface StockClient {

    @GetMapping("/api/pieces")
    Pieces lister(@RequestParam("page") int page, @RequestParam("size") int taille);

    record Pieces(List<Piece> content, Page page) {
    }

    record Page(int totalPages) {
    }

    record Piece(Long id, String classeAbc, int criticite, String etatDormance, BigDecimal valeurStock) {
    }
}
