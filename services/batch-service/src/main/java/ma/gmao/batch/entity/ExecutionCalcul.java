package ma.gmao.batch.entity;

import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Une exécution du calcul mensuel ; la base n'en accepte qu'une seule en cours. */
@Entity
public class ExecutionCalcul {

    private static final int LONGUEUR_MESSAGE = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Declenchement declenchement;

    /** Administrateur, pour un lancement manuel. */
    private String auteurId;

    /** Dernier mois de la période analysée. */
    private YearMonth periode;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private StatutExecution statut;

    /** Vrai pendant le calcul, puis null : la contrainte d'unicité refuse une seconde exécution. */
    private Boolean enCours;

    private Instant dateDebut;

    private Instant dateFin;

    private String messageErreur;

    private Integer nouvellesPiecesDormantes;

    @OneToMany(mappedBy = "execution", cascade = CascadeType.ALL)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<ExecutionJob> jobs = new ArrayList<>();

    protected ExecutionCalcul() {
        // Exigé par JPA
    }

    public ExecutionCalcul(Declenchement declenchement, String auteurId, YearMonth periode, Instant dateDebut) {
        this.declenchement = declenchement;
        this.auteurId = auteurId;
        this.periode = periode;
        this.dateDebut = dateDebut;
        this.statut = StatutExecution.EN_COURS;
        this.enCours = true;
    }

    public void ajouterJob(String nom, boolean reussi, long lus, long ecrits, long ignores) {
        jobs.add(new ExecutionJob(this, nom, reussi ? StatutExecution.REUSSIE : StatutExecution.ECHOUEE, lus, ecrits,
                ignores));
    }

    public void reussir(int nouvellesDormantes, Instant date) {
        terminer(StatutExecution.REUSSIE, date);
        this.nouvellesPiecesDormantes = nouvellesDormantes;
    }

    public void echouer(String message, Instant date) {
        terminer(StatutExecution.ECHOUEE, date);
        this.messageErreur = message.substring(0, Math.min(LONGUEUR_MESSAGE, message.length()));
    }

    private void terminer(StatutExecution fin, Instant date) {
        this.statut = fin;
        this.enCours = null;
        this.dateFin = date;
    }

    public Long getId() {
        return id;
    }

    public Declenchement getDeclenchement() {
        return declenchement;
    }

    public String getAuteurId() {
        return auteurId;
    }

    public YearMonth getPeriode() {
        return periode;
    }

    public StatutExecution getStatut() {
        return statut;
    }

    public Instant getDateDebut() {
        return dateDebut;
    }

    public Instant getDateFin() {
        return dateFin;
    }

    public String getMessageErreur() {
        return messageErreur;
    }

    public Integer getNouvellesPiecesDormantes() {
        return nouvellesPiecesDormantes;
    }

    public List<ExecutionJob> getJobs() {
        return List.copyOf(jobs);
    }
}
