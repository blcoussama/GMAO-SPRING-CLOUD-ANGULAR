package ma.gmao.batch.config;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import ma.gmao.batch.calcul.CalculDormance;
import ma.gmao.batch.calcul.CalculSeuils;
import ma.gmao.batch.calcul.ClassificationAbc;
import ma.gmao.batch.calcul.Historique;
import ma.gmao.batch.calcul.Reglages;
import ma.gmao.batch.entity.DonneesPiece;
import ma.gmao.batch.entity.ResultatClassification;
import ma.gmao.batch.repository.ConsommationMensuelleRepository;
import ma.gmao.batch.repository.DonneesPieceRepository;
import ma.gmao.batch.repository.ParametreRepository;
import ma.gmao.batch.repository.ResultatClassificationRepository;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Les trois jobs du calcul mensuel, par lots de 100 pièces. Ils ne lisent et n'écrivent que dans batch_db ; une pièce
 * en erreur est ignorée, dans la limite de 10 par job. Paramètres : executionId et periode.
 */
@Configuration
public class JobsConfig {

    private static final int TAILLE_LOT = 100;
    private static final int PIECES_IGNOREES_MAX = 10;
    private static final String EXECUTION = "#{jobParameters['executionId']}";
    private static final String PERIODE = "#{jobParameters['periode']}";

    private final JobRepository executions;
    private final PlatformTransactionManager transactions;
    private final DonneesPieceRepository donnees;
    private final ResultatClassificationRepository resultats;
    private final ConsommationMensuelleRepository consommations;
    private final ParametreRepository parametres;

    public JobsConfig(JobRepository executions, PlatformTransactionManager transactions,
                      DonneesPieceRepository donnees, ResultatClassificationRepository resultats,
                      ConsommationMensuelleRepository consommations, ParametreRepository parametres) {
        this.executions = executions;
        this.transactions = transactions;
        this.donnees = donnees;
        this.resultats = resultats;
        this.consommations = consommations;
        this.parametres = parametres;
    }

    @Bean
    Job classificationAbcJob(Step classementStep, Step classificationStep) {
        return new JobBuilder("classificationAbcJob", executions).start(classementStep).next(classificationStep)
                .build();
    }

    @Bean
    Job recalculSeuilsJob(Step seuilsStep) {
        return new JobBuilder("recalculSeuilsJob", executions).start(seuilsStep).build();
    }

    @Bean
    Job piecesDormantesJob(Step dormanceStep) {
        return new JobBuilder("piecesDormantesJob", executions).start(dormanceStep).build();
    }

    /** Le pourcentage cumulé demande toutes les valeurs à la fois : calculé avant le traitement par lots. */
    @Bean
    Step classementStep() {
        return new StepBuilder("classementStep", executions).tasklet((contribution, contexte) -> {
            Map<String, Object> reglagesJob = contexte.getStepContext().getJobParameters();
            Historique historique = historique((String) reglagesJob.get("periode"));
            List<DonneesPiece> pieces = donnees.findByExecutionIdOrderByPieceId((Long) reglagesJob.get("executionId"));
            var valeurs = pieces.stream().collect(Collectors.toMap(DonneesPiece::getPieceId,
                    piece -> historique.valeur(piece.getPieceId(), piece.getPrixUnitaire())));
            Map<Long, Double> cumules = ClassificationAbc.pourcentagesCumules(valeurs);
            pieces.forEach(piece -> piece.classer(valeurs.get(piece.getPieceId()), cumules.get(piece.getPieceId())));
            donnees.saveAll(pieces);
            return RepeatStatus.FINISHED;
        }, transactions).build();
    }

    @Bean
    Step classificationStep(ListItemReader<DonneesPiece> piecesALire,
                            ItemProcessor<DonneesPiece, ResultatClassification> classer) {
        return parLots("classificationStep", piecesALire, classer);
    }

    @Bean
    Step seuilsStep(ListItemReader<DonneesPiece> piecesALire,
                    ItemProcessor<DonneesPiece, ResultatClassification> calculerSeuils) {
        return parLots("seuilsStep", piecesALire, calculerSeuils);
    }

    @Bean
    Step dormanceStep(ListItemReader<DonneesPiece> piecesALire,
                      ItemProcessor<DonneesPiece, ResultatClassification> evaluerDormance) {
        return parLots("dormanceStep", piecesALire, evaluerDormance);
    }

    private Step parLots(String nom, ListItemReader<DonneesPiece> lecture,
                         ItemProcessor<DonneesPiece, ResultatClassification> traitement) {
        ItemWriter<ResultatClassification> ecriture = resultats::saveAll;
        return new StepBuilder(nom, executions).<DonneesPiece, ResultatClassification>chunk(TAILLE_LOT)
                .transactionManager(transactions)
                .reader(lecture)
                .processor(traitement)
                .writer(ecriture)
                .faultTolerant()
                .skip(RuntimeException.class)
                .skipLimit(PIECES_IGNOREES_MAX)
                .build();
    }

    @Bean
    @StepScope
    ListItemReader<DonneesPiece> piecesALire(@Value(EXECUTION) Long executionId) {
        return new ListItemReader<>(donnees.findByExecutionIdOrderByPieceId(executionId));
    }

    @Bean
    @StepScope
    ItemProcessor<DonneesPiece, ResultatClassification> classer(@Value(EXECUTION) Long executionId,
                                                                @Value(PERIODE) String periode) {
        Reglages reglages = reglages();
        return piece -> new ResultatClassification(executionId, piece.getPieceId(), YearMonth.parse(periode),
                piece.getValeurConsommee(), ClassificationAbc.classer(piece.getPourcentageCumule(), reglages),
                piece.getCriticite());
    }

    /** Une pièce avec trop peu d'historique garde ses seuils : elle est passée sans être écrite. */
    @Bean
    @StepScope
    ItemProcessor<DonneesPiece, ResultatClassification> calculerSeuils(@Value(EXECUTION) Long executionId,
                                                                       @Value(PERIODE) String periode) {
        Reglages reglages = reglages();
        Historique historique = historique(periode);
        return piece -> {
            int mois = historique.moisDisponibles(piece.getDatePremiereEntree());
            if (mois < reglages.historiqueMinimumMois()) {
                return null;
            }
            ResultatClassification resultat = resultat(executionId, piece);
            double z = reglages.coefficientZ(resultat.getCriticite(), resultat.getClasseAbc());
            CalculSeuils.Seuils seuils = CalculSeuils.calculer(historique.quantites(piece.getPieceId(), mois),
                    YearMonth.parse(periode), piece.getDelaiAppro(), z, reglages.periodeRevueJours(),
                    piece.isDansNomenclature() && piece.getCriticite() == 1 ? 1 : 0);
            resultat.fixerSeuils(z, seuils.min(), seuils.max());
            return resultat;
        };
    }

    @Bean
    @StepScope
    ItemProcessor<DonneesPiece, ResultatClassification> evaluerDormance(@Value(EXECUTION) Long executionId,
                                                                        @Value(PERIODE) String periode) {
        Reglages reglages = reglages();
        Historique historique = historique(periode);
        Instant limite = ZonedDateTime.now(Historique.FUSEAU).minusMonths(reglages.dormanceMois()).toInstant();
        return piece -> {
            ResultatClassification resultat = resultat(executionId, piece);
            resultat.fixerDormance(CalculDormance.evaluer(piece, limite, historique.nbSorties(piece.getPieceId()),
                    reglages.rotationLenteMaxSorties()));
            return resultat;
        };
    }

    private ResultatClassification resultat(Long executionId, DonneesPiece piece) {
        return resultats.findByExecutionIdAndPieceId(executionId, piece.getPieceId())
                .orElseThrow(() -> new IllegalStateException("Pièce " + piece.getPieceId() + " non classée"));
    }

    private Reglages reglages() {
        return Reglages.de(parametres.findAll());
    }

    private Historique historique(String periode) {
        YearMonth fin = YearMonth.parse(periode);
        int mois = reglages().periodeMois();
        return new Historique(fin, mois, consommations.findByMoisBetween(Historique.debut(fin, mois), fin));
    }
}
