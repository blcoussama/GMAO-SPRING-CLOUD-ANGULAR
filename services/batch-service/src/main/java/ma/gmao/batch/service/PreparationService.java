package ma.gmao.batch.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import ma.gmao.batch.client.EquipementClient;
import ma.gmao.batch.client.EquipementClient.CriticitePiece;
import ma.gmao.batch.client.StockClient;
import ma.gmao.batch.entity.DonneesPiece;
import ma.gmao.batch.entity.EtatDormance;
import ma.gmao.batch.repository.DonneesPieceRepository;
import org.springframework.stereotype.Service;

/** Copie dans batch_db les pièces du Stock Service et leur criticité, avant de lancer les jobs. */
@Service
public class PreparationService {

    private static final int TAILLE_PAGE = 500;

    /** Pièce absente de toute nomenclature : criticité secondaire. */
    private static final int CRITICITE_PAR_DEFAUT = 3;

    private final StockClient stock;
    private final EquipementClient equipements;
    private final DonneesPieceRepository donnees;
    private final CircuitBreaker versStock;
    private final CircuitBreaker versEquipement;

    public PreparationService(StockClient stock, EquipementClient equipements, DonneesPieceRepository donnees,
                              CircuitBreakerRegistry disjoncteurs) {
        this.stock = stock;
        this.equipements = equipements;
        this.donnees = donnees;
        this.versStock = disjoncteurs.circuitBreaker("stock-service");
        this.versEquipement = disjoncteurs.circuitBreaker("equipement-service");
    }

    /** Un service qui ne répond pas arrête le calcul : les anciens seuils restent en place. */
    public void preparer(Long executionId) {
        List<StockClient.Piece> pieces = lirePieces();
        Map<Long, Integer> criticites = appeler("L'Equipement Service",
                () -> versEquipement.executeSupplier(equipements::criticites)).stream()
                .collect(Collectors.toMap(CriticitePiece::pieceId, CriticitePiece::criticite));
        donnees.saveAll(pieces.stream()
                .map(piece -> new DonneesPiece(executionId, piece.id(), piece.prixUnitaire(), piece.delaiAppro(),
                        piece.quantitePhysique(), piece.datePremiereEntree(), piece.dateDerniereSortieOt(),
                        piece.etatDormance() == EtatDormance.DORMANTE,
                        criticites.getOrDefault(piece.id(), CRITICITE_PAR_DEFAUT), criticites.containsKey(piece.id())))
                .toList());
    }

    private List<StockClient.Piece> lirePieces() {
        List<StockClient.Piece> pieces = new ArrayList<>();
        int numero = 0;
        StockClient.Pieces page;
        do {
            int aLire = numero;
            page = appeler("Le Stock Service",
                    () -> versStock.executeSupplier(() -> stock.lister(aLire, TAILLE_PAGE)));
            pieces.addAll(page.content());
            numero++;
        } while (numero < page.page().totalPages());
        return pieces;
    }

    StockClient.Bilan envoyer(StockClient.Resultats resultats) {
        return appeler("Le Stock Service", () -> versStock.executeSupplier(() -> stock.enregistrer(resultats)));
    }

    private static <T> T appeler(String service, Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RuntimeException e) {
            throw new IllegalStateException(service + " ne répond pas : " + e.getMessage(), e);
        }
    }
}
