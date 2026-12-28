package ma.gmao.analytics.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Copie du libellé et de l'atelier d'un équipement (Equipement Service). */
@Entity
public class EquipementConnu {

    @Id
    private Long id;

    private String libelle;

    private Long atelierId;

    private String atelierNom;

    private boolean archive;

    protected EquipementConnu() {
        // Exigé par JPA
    }

    public EquipementConnu(Long id, String libelle, Long atelierId, String atelierNom, boolean archive) {
        this.id = id;
        this.libelle = libelle;
        this.atelierId = atelierId;
        this.atelierNom = atelierNom;
        this.archive = archive;
    }

    public Long getId() {
        return id;
    }

    public String getLibelle() {
        return libelle;
    }

    public Long getAtelierId() {
        return atelierId;
    }

    public String getAtelierNom() {
        return atelierNom;
    }

    public boolean isArchive() {
        return archive;
    }
}
