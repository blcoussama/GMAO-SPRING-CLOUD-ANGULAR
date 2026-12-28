package ma.gmao.maintenance.dto;

import java.util.List;

/** Nomenclature de l'équipement ; disponible est faux quand l'Equipement Service ne répond pas. */
public record PiecesProposeesDto(boolean disponible, List<Piece> pieces) {

    public record Piece(Long pieceId, int quantiteMontee) {
    }
}
