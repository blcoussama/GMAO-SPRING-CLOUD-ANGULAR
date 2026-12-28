package ma.gmao.equipement.entity;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Équipement de production, rattaché à un atelier. Seules les colonnes modifiées sont mises à jour : une
 * modification de la fiche n'écrase pas l'état changé au même moment par un événement.
 */
@Entity
@DynamicUpdate
public class Equipement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;

    private String designation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Atelier atelier;

    private String fabricant;

    private LocalDate dateMiseEnService;

    /** 1 = critique, 2 = importante, 3 = secondaire. */
    private int criticite;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutEquipement statut;

    protected Equipement() {
        // Exigé par JPA
    }

    /** Un nouvel équipement est toujours en service. */
    public Equipement(String code, String designation, Atelier atelier, String fabricant,
                      LocalDate dateMiseEnService, int criticite) {
        modifier(code, designation, atelier, fabricant, dateMiseEnService, criticite);
        this.statut = StatutEquipement.EN_SERVICE;
    }

    /** Remplace les données de l'équipement ; le statut ne change pas. */
    public final void modifier(String code, String designation, Atelier atelier, String fabricant,
                               LocalDate dateMiseEnService, int criticite) {
        this.code = code;
        this.designation = designation;
        this.atelier = atelier;
        this.fabricant = fabricant;
        this.dateMiseEnService = dateMiseEnService;
        this.criticite = criticite;
    }

    public void archiver() {
        this.statut = StatutEquipement.ARCHIVE;
    }

    /** État déduit des OT ; un équipement archivé le reste. */
    public void signalerPanne(boolean enPanne) {
        if (!estArchive()) {
            this.statut = enPanne ? StatutEquipement.EN_PANNE : StatutEquipement.EN_SERVICE;
        }
    }

    public boolean estArchive() {
        return statut == StatutEquipement.ARCHIVE;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getDesignation() {
        return designation;
    }

    public Atelier getAtelier() {
        return atelier;
    }

    public String getFabricant() {
        return fabricant;
    }

    public LocalDate getDateMiseEnService() {
        return dateMiseEnService;
    }

    public int getCriticite() {
        return criticite;
    }

    public StatutEquipement getStatut() {
        return statut;
    }
}
