package ma.gmao.equipement.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** OT ni clôturé ni annulé d'un équipement (Maintenance Service). */
@Entity
public class OtOuvert {

    @Id
    private Long otId;

    private Long equipementId;

    /** La panne arrête l'équipement. */
    private boolean avecArret;

    /** Terminé, en attente de clôture : l'équipement fonctionne de nouveau. */
    private boolean termine;

    protected OtOuvert() {
        // Exigé par JPA
    }

    public OtOuvert(Long otId, Long equipementId, boolean avecArret) {
        this.otId = otId;
        this.equipementId = equipementId;
        this.avecArret = avecArret;
    }

    public void terminer() {
        this.termine = true;
    }

    public Long getOtId() {
        return otId;
    }

    public Long getEquipementId() {
        return equipementId;
    }

    public boolean isAvecArret() {
        return avecArret;
    }

    public boolean isTermine() {
        return termine;
    }
}
