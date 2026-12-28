package ma.gmao.batch.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Bilan d'un job d'une exécution, repris des métadonnées Spring Batch. */
@Entity
public class ExecutionJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private ExecutionCalcul execution;

    private String nom;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutExecution statut;

    private long lus;

    private long ecrits;

    /** Pièces en erreur, ignorées sans bloquer les autres. */
    private long ignores;

    protected ExecutionJob() {
        // Exigé par JPA
    }

    ExecutionJob(ExecutionCalcul execution, String nom, StatutExecution statut, long lus, long ecrits,
                 long ignores) {
        this.execution = execution;
        this.nom = nom;
        this.statut = statut;
        this.lus = lus;
        this.ecrits = ecrits;
        this.ignores = ignores;
    }

    public String getNom() {
        return nom;
    }

    public StatutExecution getStatut() {
        return statut;
    }

    public long getLus() {
        return lus;
    }

    public long getEcrits() {
        return ecrits;
    }

    public long getIgnores() {
        return ignores;
    }
}
