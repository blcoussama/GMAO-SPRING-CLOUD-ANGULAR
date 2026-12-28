package ma.gmao.batch.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Valeur chiffrée utilisée par les règles, modifiable par l'administrateur. */
@Entity
public class Parametre {

    @Id
    private String cle;

    private String valeur;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private TypeParametre type;

    private String description;

    private int ordre;

    protected Parametre() {
        // Exigé par JPA
    }

    public void modifier(String valeur) {
        this.valeur = valeur;
    }

    public String getCle() {
        return cle;
    }

    public String getValeur() {
        return valeur;
    }

    public TypeParametre getType() {
        return type;
    }

    public String getDescription() {
        return description;
    }
}
