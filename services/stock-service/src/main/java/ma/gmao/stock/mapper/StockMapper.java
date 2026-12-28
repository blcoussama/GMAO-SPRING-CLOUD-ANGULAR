package ma.gmao.stock.mapper;

import java.util.List;
import java.util.UUID;

import ma.gmao.stock.dto.DecisionDormanceDto;
import ma.gmao.stock.dto.EmplacementStockDto;
import ma.gmao.stock.dto.MouvementDto;
import ma.gmao.stock.dto.PieceDto;
import ma.gmao.stock.dto.ReservationDto;
import ma.gmao.stock.dto.ReservationResultatDto;
import ma.gmao.stock.entity.DecisionDormance;
import ma.gmao.stock.entity.Mouvement;
import ma.gmao.stock.entity.Piece;
import ma.gmao.stock.entity.Reservation;
import ma.gmao.stock.entity.Stock;
import ma.gmao.stock.repository.DatesPiece;

/** Conversion des entités en objets de l'API. */
public final class StockMapper {

    private StockMapper() {
    }

    /** Les dates sont null pour une pièce sans mouvement ; manquante : somme des manques des réservations. */
    public static PieceDto versDto(Piece piece, DatesPiece dates, int manquante) {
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
                manquante,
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

    public static ReservationDto versDto(Reservation reservation) {
        Piece piece = reservation.getPiece();
        return new ReservationDto(
                reservation.getId(),
                reservation.getOtId(),
                piece.getId(),
                piece.getReference(),
                piece.getDesignation(),
                reservation.getDemandeId(),
                reservation.getPriorite(),
                reservation.getQuantiteDemandee(),
                reservation.getQuantiteReservee(),
                reservation.getQuantiteManquante(),
                reservation.getQuantiteSortie(),
                reservation.getDateDemande(),
                reservation.getStatut());
    }

    public static ReservationResultatDto versResultat(UUID demandeId, Long otId, boolean complete,
                                                      List<Reservation> lignes) {
        return new ReservationResultatDto(demandeId, otId, complete, lignes.stream()
                .map(ligne -> new ReservationResultatDto.Ligne(ligne.getId(), ligne.getPiece().getId(),
                        ligne.getQuantiteDemandee(), ligne.getQuantiteReservee(), ligne.getQuantiteManquante(),
                        ligne.getStatut()))
                .toList());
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
