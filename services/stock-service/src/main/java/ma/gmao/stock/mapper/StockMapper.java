package ma.gmao.stock.mapper;

import java.util.List;

import ma.gmao.stock.dto.DecisionDormanceDto;
import ma.gmao.stock.dto.EmplacementStockDto;
import ma.gmao.stock.dto.MouvementDto;
import ma.gmao.stock.dto.PieceDto;
import ma.gmao.stock.entity.DecisionDormance;
import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.Stock;
import ma.gmao.stock.repository.DatesPiece;

/** Conversion des entités en objets de l'API. */
public final class StockMapper {

    private StockMapper() {
    }

    /** Les dates sont null pour une pièce sans mouvement. */
    public static PieceDto versDto(Piece piece, DatesPiece dates) {
        Stock stock = piece.getStock();
        return new PieceDto(
                piece.getId(),
                piece.getReference(),
                piece.getDesignation(),
                piece.getUnite(),
                piece.getPrixUnitaire(),
                piece.getFournisseurId(),
                piece.getDelaiAppro(),
                piece.getClasseAbc(),
                piece.getCriticite(),
                piece.getStockMin(),
                piece.getStockMax(),
                piece.isSeuilsVerrouilles(),
                piece.getEtatDormance(),
                stock.getQuantitePhysique(),
                stock.getQuantiteReservee(),
                stock.getQuantiteDisponible(),
                stock.getQuantiteEnCommande(),
                // Somme des manques des réservations partielles : 0 tant que le service ne gère pas les réservations
                0,
                piece.estSousSeuilMin(),
                piece.getValeurStock(),
                dates == null ? null : dates.premiereEntree(),
                dates == null ? null : dates.derniereSortieOt(),
                List.of(new EmplacementStockDto(stock.getId(), stock.getEmplacement(),
                        stock.getQuantitePhysique(), stock.getQuantiteReservee())));
    }

    public static MouvementDto versDto(Mouvement mouvement) {
        return new MouvementDto(
                mouvement.getId(),
                mouvement.getPiece().getId(),
                mouvement.getType(),
                mouvement.getQuantite(),
                mouvement.getVariation(),
                mouvement.getQuantitePhysiqueApres(),
                mouvement.getOtId(),
                mouvement.getCommandeId(),
                mouvement.getMotif(),
                mouvement.getUtilisateurId(),
                mouvement.getDate());
    }

    public static DecisionDormanceDto versDto(DecisionDormance decision) {
        Mouvement mouvement = decision.getMouvement();
        return new DecisionDormanceDto(
                decision.getId(),
                decision.getPiece().getId(),
                decision.getDecision(),
                decision.getMotif(),
                decision.getAuteurId(),
                decision.getDate(),
                mouvement == null ? null : mouvement.getId());
    }
}
