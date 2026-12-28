package ma.gmao.batch.entity;

import java.math.BigDecimal;
import java.time.YearMonth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Résultat du calcul mensuel pour une pièce, complété par chacun des trois jobs. */
@Entity
public class ResultatClassification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long executionId;

    private Long pieceId;

    private YearMonth periode;

    private BigDecimal valeurConsommation;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private ClasseAbc classeAbc;

    private int criticite;

    @Column(name = "coefficient_z")
    private Double coefficientZ;

    /** Seuils null avec moins de 3 mois d'historique : ceux de la pièce ne changent pas. */
    private Integer stockMin;

    private Integer stockMax;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private EtatDormance etatDormance;

    protected ResultatClassification() {
        // Exigé par JPA
    }

    public ResultatClassification(Long executionId, Long pieceId, YearMonth periode, BigDecimal valeurConsommation,
                                  ClasseAbc classeAbc, int criticite) {
        this.executionId = executionId;
        this.pieceId = pieceId;
        this.periode = periode;
        this.valeurConsommation = valeurConsommation;
        this.classeAbc = classeAbc;
        this.criticite = criticite;
    }

    public void fixerSeuils(double coefficientZ, int stockMin, int stockMax) {
        this.coefficientZ = coefficientZ;
        this.stockMin = stockMin;
        this.stockMax = stockMax;
    }

    public void fixerDormance(EtatDormance etatDormance) {
        this.etatDormance = etatDormance;
    }

    public Long getPieceId() {
        return pieceId;
    }

    public BigDecimal getValeurConsommation() {
        return valeurConsommation;
    }

    public ClasseAbc getClasseAbc() {
        return classeAbc;
    }

    public int getCriticite() {
        return criticite;
    }

    public Double getCoefficientZ() {
        return coefficientZ;
    }

    public Integer getStockMin() {
        return stockMin;
    }

    public Integer getStockMax() {
        return stockMax;
    }

    public EtatDormance getEtatDormance() {
        return etatDormance;
    }
}
