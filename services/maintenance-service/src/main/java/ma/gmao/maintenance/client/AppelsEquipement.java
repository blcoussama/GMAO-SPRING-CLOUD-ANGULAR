package ma.gmao.maintenance.client;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import ma.gmao.maintenance.exception.MetierException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Lecture dans l'Equipement Service ; résultat vide quand il ne répond pas. */
@Component
public class AppelsEquipement {

    private static final Logger log = LoggerFactory.getLogger(AppelsEquipement.class);

    private final EquipementClient client;
    private final CircuitBreaker disjoncteur;

    public AppelsEquipement(EquipementClient client, CircuitBreakerRegistry disjoncteurs) {
        this.client = client;
        this.disjoncteur = disjoncteurs.circuitBreaker("equipement-service");
    }

    public Optional<EquipementClient.Equipement> lire(Long id) {
        return appeler(id, () -> client.lire(id));
    }

    public Optional<List<EquipementClient.LigneNomenclature>> nomenclature(Long id) {
        return appeler(id, () -> client.nomenclature(id));
    }

    private <T> Optional<T> appeler(Long id, Supplier<T> appel) {
        try {
            return Optional.of(disjoncteur.executeSupplier(appel));
        } catch (FeignException.NotFound e) {
            throw MetierException.equipementIntrouvable(id);
        } catch (RuntimeException e) {
            log.warn("Equipement Service indisponible : {}", e.toString());
            return Optional.empty();
        }
    }
}
