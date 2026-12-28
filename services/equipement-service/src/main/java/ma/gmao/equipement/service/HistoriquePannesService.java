package ma.gmao.equipement.service;

import java.util.List;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import ma.gmao.equipement.client.MaintenanceClient;
import ma.gmao.equipement.dto.HistoriquePannesDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Historique des pannes et des OT, lu dans Maintenance ; masqué avec un message s'il ne répond pas. */
@Service
public class HistoriquePannesService {

    private static final Logger log = LoggerFactory.getLogger(HistoriquePannesService.class);

    private final MaintenanceClient maintenance;
    private final EquipementService equipements;
    private final CircuitBreaker disjoncteur;

    public HistoriquePannesService(MaintenanceClient maintenance, EquipementService equipements,
                                   CircuitBreakerRegistry disjoncteurs) {
        this.maintenance = maintenance;
        this.equipements = equipements;
        this.disjoncteur = disjoncteurs.circuitBreaker("maintenance-service");
    }

    public HistoriquePannesDto lire(Long equipementId) {
        // Refuse un équipement inconnu avant d'appeler Maintenance
        equipements.lire(equipementId);
        try {
            return new HistoriquePannesDto(true, null,
                    disjoncteur.executeSupplier(() -> maintenance.pannes(equipementId)));
        } catch (RuntimeException e) {
            log.warn("Maintenance Service indisponible : {}", e.toString());
            return new HistoriquePannesDto(false, "L'historique des pannes est momentanément indisponible.", List.of());
        }
    }
}
