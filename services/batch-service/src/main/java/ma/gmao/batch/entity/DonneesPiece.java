package ma.gmao.batch.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Copie d'une pièce lue dans Stock et Equipement au début d'une exécution. */
@Entity
public class DonneesPiece {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long executionId;

    private Long pieceId;

    private BigDecimal prixUnitaire;

    private int delaiAppro;

    private int quantitePhysique;

    private Instant datePremiereEntree;

    private Instant dateDerniereSortieOt;

    /** Dormante au calcul précédent : elle n'est pas signalée une seconde fois. */
    private boolean dejaDormante;

    private int criticite;

    private boolean dansNomenclature;

    private BigDecimal valeurConsommee;

    /** Null pour une pièce jamais consommée. */
    private Double pourcentageCumule;

    protected DonneesPiece() {
        // Exigé par JPA
    }

    public DonneesPiece(Long executionId, Long pieceId, BigDecimal prixUnitaire, int delaiAppro,
                        int quantitePhysique, Instant datePremiereEntree, Instant dateDerniereSortieOt,
                        boolean dejaDormante, int criticite, boolean dansNomenclature) {
        this.executionId = executionId;
        this.pieceId = pieceId;
        this.prixUnitaire = prixUnitaire;
        this.delaiAppro = delaiAppro;
        this.quantitePhysique = quantitePhysique;
        this.datePremiereEntree = datePremiereEntree;
        this.dateDerniereSortieOt = dateDerniereSortieOt;
        this.dejaDormante = dejaDormante;
        this.criticite = criticite;
        this.dansNomenclature = dansNomenclature;
    }

    public void classer(BigDecimal valeurConsommee, Double pourcentageCumule) {
        this.valeurConsommee = valeurConsommee;
        this.pourcentageCumule = pourcentageCumule;
    }

    public Long getPieceId() {
        return pieceId;
    }

    public BigDecimal getPrixUnitaire() {
        return prixUnitaire;
    }

    public int getDelaiAppro() {
        return delaiAppro;
    }

    public int getQuantitePhysique() {
        return quantitePhysique;
    }

    public Instant getDatePremiereEntree() {
        return datePremiereEntree;
    }

    public Instant getDateDerniereSortieOt() {
        return dateDerniereSortieOt;
    }

    public boolean isDejaDormante() {
        return dejaDormante;
    }

    public int getCriticite() {
        return criticite;
    }

    public boolean isDansNomenclature() {
        return dansNomenclature;
    }

    public BigDecimal getValeurConsommee() {
        return valeurConsommee;
    }

    public Double getPourcentageCumule() {
        return pourcentageCumule;
    }
}
