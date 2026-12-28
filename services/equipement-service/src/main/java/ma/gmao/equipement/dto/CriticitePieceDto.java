package ma.gmao.equipement.dto;

import java.util.List;

/** Criticité d'une pièce : la plus grave des équipements non archivés qui la contiennent. */
public record CriticitePieceDto(Long pieceId, int criticite, List<Long> equipementIds) {
}
