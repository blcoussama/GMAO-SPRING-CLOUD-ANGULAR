package ma.gmao.batch.dto;

import ma.gmao.batch.entity.Parametre;
import ma.gmao.batch.entity.TypeParametre;

public record ParametreDto(String cle, String valeur, TypeParametre type, String description) {

    public static ParametreDto de(Parametre parametre) {
        return new ParametreDto(parametre.getCle(), parametre.getValeur(), parametre.getType(),
                parametre.getDescription());
    }
}
