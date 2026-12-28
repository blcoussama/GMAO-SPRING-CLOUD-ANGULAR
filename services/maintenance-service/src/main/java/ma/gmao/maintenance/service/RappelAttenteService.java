package ma.gmao.maintenance.service;

import java.time.Duration;
import java.time.Instant;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import ma.gmao.maintenance.client.BatchClient;
import ma.gmao.maintenance.entity.HistoriqueStatut;
import ma.gmao.maintenance.messaging.Notifications;
import ma.gmao.maintenance.messaging.Notifications.Destinataire;
import ma.gmao.maintenance.repository.HistoriqueStatutRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Prévient le responsable quand un OT attend une pièce depuis trop longtemps, une seule fois par attente. */
@Service
public class RappelAttenteService {

    private static final Logger log = LoggerFactory.getLogger(RappelAttenteService.class);

    private static final String DELAI = "maintenance.delai-rappel-attente-heures";
    private static final int DELAI_PAR_DEFAUT = 24;

    private final HistoriqueStatutRepository historique;
    private final BatchClient batch;
    private final CircuitBreaker disjoncteur;
    private final Notifications notifications;
    private final TransactionTemplate transaction;

    public RappelAttenteService(HistoriqueStatutRepository historique, BatchClient batch,
                                CircuitBreakerRegistry disjoncteurs, Notifications notifications,
                                TransactionTemplate transaction) {
        this.historique = historique;
        this.batch = batch;
        this.disjoncteur = disjoncteurs.circuitBreaker("batch-service");
        this.notifications = notifications;
        this.transaction = transaction;
    }

    @Scheduled(cron = "${gmao.rappel-attente.cron}", zone = "Africa/Casablanca")
    public void rappeler() {
        int heures = delaiEnHeures();
        transaction.executeWithoutResult(etat -> historique
                .attentesASignaler(Instant.now().minus(Duration.ofHours(heures)))
                .forEach(attente -> signaler(attente, heures)));
    }

    private void signaler(HistoriqueStatut attente, int heures) {
        attente.marquerRappelEnvoye();
        notifications.prevenir(Destinataire.MAINTENANCE, "OT_ATTENTE_PIECE_PROLONGEE",
                attente.getOrdreTravail().getNumero() + " attend une pièce depuis plus de " + heures + " heures.", true);
    }

    /** Paramètre modifiable par l'administrateur ; 24 h si le Batch Service ne répond pas. */
    private int delaiEnHeures() {
        try {
            return disjoncteur.executeSupplier(() -> batch.parametres(DELAI)).stream()
                    .filter(parametre -> DELAI.equals(parametre.cle()))
                    .map(parametre -> Integer.parseInt(parametre.valeur()))
                    .findFirst().orElse(DELAI_PAR_DEFAUT);
        } catch (RuntimeException e) {
            log.warn("Délai de rappel illisible, {} h par défaut : {}", DELAI_PAR_DEFAUT, e.toString());
            return DELAI_PAR_DEFAUT;
        }
    }
}
