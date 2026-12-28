package ma.gmao.maintenance.client;

import java.util.Optional;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import ma.gmao.maintenance.exception.MetierException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Réservations dans le Stock Service ; résultat vide quand il ne répond pas : la demande sera renvoyée. */
@Component
public class AppelsStock {

    private static final Logger log = LoggerFactory.getLogger(AppelsStock.class);

    private final StockClient client;
    private final CircuitBreaker disjoncteur;

    public AppelsStock(StockClient client, CircuitBreakerRegistry disjoncteurs) {
        this.client = client;
        this.disjoncteur = disjoncteurs.circuitBreaker("stock-service");
    }

    public Optional<StockClient.Resultat> reserver(StockClient.Demande demande) {
        try {
            return Optional.of(disjoncteur.executeSupplier(() -> client.reserver(demande)));
        } catch (FeignException.NotFound e) {
            throw MetierException.pieceIntrouvable();
        } catch (RuntimeException e) {
            log.warn("Stock Service indisponible, demande {} en attente d'envoi : {}", demande.demandeId(),
                    e.toString());
            return Optional.empty();
        }
    }
}
