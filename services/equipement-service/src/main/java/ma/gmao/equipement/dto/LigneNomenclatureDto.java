package ma.gmao.equipement.dto;

/** Pièce montée sur un équipement, avec sa quantité. */
public record LigneNomenclatureDto(Long id, Long pieceId, int quantiteMontee) {
}
