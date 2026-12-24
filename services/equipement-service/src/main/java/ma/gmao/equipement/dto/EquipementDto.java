package ma.gmao.equipement.dto;

import java.time.LocalDate;

import ma.gmao.equipement.entity.StatutEquipement;

public record EquipementDto(
        Long id,
        String code,
        String designation,
        Long atelierId,
        String atelierNom,
        String site,
        String fabricant,
        LocalDate dateMiseEnService,
        int criticite,
        StatutEquipement statut) {
}
