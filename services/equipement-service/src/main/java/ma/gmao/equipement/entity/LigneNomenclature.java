package ma.gmao.equipement.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Pièce montée sur un équipement, avec sa quantité ; une pièce ne figure qu'une fois par équipement. */
@Entity
public class LigneNomenclature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Equipement equipement;

    /** Identifiant de la pièce dans le Stock Service. */
    private Long pieceId;

    private int quantiteMontee;

    protected LigneNomenclature() {
        // Exigé par JPA
    }

    public LigneNomenclature(Equipement equipement, Long pieceId, int quantiteMontee) {
        this.equipement = equipement;
        this.pieceId = pieceId;
        this.quantiteMontee = quantiteMontee;
    }

    public Long getId() {
        return id;
    }

    public Equipement getEquipement() {
        return equipement;
    }

    public Long getPieceId() {
        return pieceId;
    }

    public int getQuantiteMontee() {
        return quantiteMontee;
    }
}
