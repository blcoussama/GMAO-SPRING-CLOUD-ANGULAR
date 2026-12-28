package ma.gmao.equipement.mapper;

import ma.gmao.equipement.dto.AtelierDto;
import ma.gmao.equipement.dto.EquipementDto;
import ma.gmao.equipement.dto.LigneNomenclatureDto;
import ma.gmao.equipement.entity.Atelier;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.LigneNomenclature;

/** Conversion des entités en objets de l'API. */
public final class EquipementMapper {

    private EquipementMapper() {
    }

    public static EquipementDto versDto(Equipement equipement) {
        Atelier atelier = equipement.getAtelier();
        return new EquipementDto(
                equipement.getId(),
                equipement.getCode(),
                equipement.getDesignation(),
                atelier.getId(),
                atelier.getNom(),
                atelier.getSite(),
                equipement.getFabricant(),
                equipement.getDateMiseEnService(),
                equipement.getCriticite(),
                equipement.getStatut());
    }

    public static AtelierDto versDto(Atelier atelier) {
        return new AtelierDto(atelier.getId(), atelier.getNom(), atelier.getSite());
    }

    public static LigneNomenclatureDto versDto(LigneNomenclature ligne) {
        return new LigneNomenclatureDto(ligne.getId(), ligne.getPieceId(), ligne.getQuantiteMontee());
    }
}
