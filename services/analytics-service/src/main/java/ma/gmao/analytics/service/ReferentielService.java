package ma.gmao.analytics.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import ma.gmao.analytics.client.EquipementClient;
import ma.gmao.analytics.client.StockClient;
import ma.gmao.analytics.entity.EquipementConnu;
import ma.gmao.analytics.entity.PieceConnue;
import ma.gmao.analytics.repository.EquipementConnuRepository;
import ma.gmao.analytics.repository.PieceConnueRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Équipements et pièces lus dans leur service. Chaque lecture réussie est gardée en base : si le service ne répond
 * pas, les dernières valeurs connues sont utilisées.
 */
@Service
public class ReferentielService {

    private static final Logger log = LoggerFactory.getLogger(ReferentielService.class);

    private static final int TAILLE_PAGE = 1000;
    private static final Duration FRAICHEUR = Duration.ofSeconds(30);

    private final EquipementClient equipementClient;
    private final StockClient stockClient;
    private final EquipementConnuRepository equipements;
    private final PieceConnueRepository pieces;
    private final CircuitBreaker versEquipement;
    private final CircuitBreaker versStock;
    private final TransactionTemplate copieSeparee;

    private volatile Instant equipementsLus = Instant.MIN;
    private volatile Instant piecesLues = Instant.MIN;

    public ReferentielService(EquipementClient equipementClient, StockClient stockClient,
                              EquipementConnuRepository equipements, PieceConnueRepository pieces,
                              CircuitBreakerRegistry disjoncteurs, PlatformTransactionManager transactions) {
        this.equipementClient = equipementClient;
        this.stockClient = stockClient;
        this.equipements = equipements;
        this.pieces = pieces;
        this.versEquipement = disjoncteurs.circuitBreaker("equipement-service");
        this.versStock = disjoncteurs.circuitBreaker("stock-service");
        this.copieSeparee = new TransactionTemplate(transactions);
        this.copieSeparee.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** aJour est faux quand les valeurs viennent de la dernière lecture réussie. */
    public record Pieces(List<PieceConnue> liste, boolean aJour) {
    }

    public List<EquipementConnu> equipements() {
        synchronized (versEquipement) {
            if (estPerime(equipementsLus) && actualiser("Equipement Service", this::copierEquipements)) {
                equipementsLus = Instant.now();
            }
        }
        return equipements.findAll();
    }

    public Pieces pieces() {
        boolean aJour = true;
        synchronized (versStock) {
            if (estPerime(piecesLues)) {
                aJour = actualiser("Stock Service", this::copierPieces);
                if (aJour) {
                    piecesLues = Instant.now();
                }
            }
        }
        return new Pieces(pieces.findAll(), aJour);
    }

    private static boolean estPerime(Instant lecture) {
        return Instant.now().minus(FRAICHEUR).isAfter(lecture);
    }

    /**
     * Une seule copie à la fois, validée dans sa propre transaction : deux demandes simultanées n'enregistrent pas la
     * même nouvelle pièce, et une copie en échec n'annule pas la lecture en cours.
     */
    private boolean actualiser(String service, Runnable copie) {
        try {
            copieSeparee.executeWithoutResult(etat -> copie.run());
            return true;
        } catch (RuntimeException e) {
            log.warn("{} indisponible, dernières valeurs connues utilisées : {}", service, e.toString());
            return false;
        }
    }

    private void copierEquipements() {
        List<EquipementConnu> lus = new ArrayList<>();
        int numero = 0;
        int total;
        do {
            int page = numero;
            EquipementClient.Equipements reponse = lire(versEquipement,
                    () -> equipementClient.lister(page, TAILLE_PAGE));
            reponse.content().forEach(equipement -> lus.add(new EquipementConnu(equipement.id(),
                    equipement.code() + " — " + equipement.designation(), equipement.atelierId(),
                    equipement.atelierNom(), "ARCHIVE".equals(equipement.statut()))));
            total = reponse.page().totalPages();
            numero++;
        } while (numero < total);
        equipements.saveAll(lus);
    }

    private void copierPieces() {
        List<PieceConnue> lues = new ArrayList<>();
        int numero = 0;
        int total;
        do {
            int page = numero;
            StockClient.Pieces reponse = lire(versStock, () -> stockClient.lister(page, TAILLE_PAGE));
            reponse.content().forEach(piece -> lues.add(new PieceConnue(piece.id(), piece.classeAbc(),
                    piece.criticite(), piece.etatDormance(), piece.valeurStock())));
            total = reponse.page().totalPages();
            numero++;
        } while (numero < total);
        pieces.saveAll(lues);
    }

    private static <T> T lire(CircuitBreaker disjoncteur, Supplier<T> appel) {
        return disjoncteur.executeSupplier(appel);
    }
}
