package ma.gmao.batch.service;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

import ma.gmao.batch.calcul.Historique;
import ma.gmao.batch.client.StockClient;
import ma.gmao.batch.dto.ExecutionDto;
import ma.gmao.batch.entity.Declenchement;
import ma.gmao.batch.entity.DonneesPiece;
import ma.gmao.batch.entity.EtatDormance;
import ma.gmao.batch.entity.ExecutionCalcul;
import ma.gmao.batch.entity.ResultatClassification;
import ma.gmao.batch.entity.StatutExecution;
import ma.gmao.batch.exception.MetierException;
import ma.gmao.batch.messaging.Notifications;
import ma.gmao.batch.messaging.Notifications.Destinataire;
import ma.gmao.batch.repository.DonneesPieceRepository;
import ma.gmao.batch.repository.ExecutionCalculRepository;
import ma.gmao.batch.repository.ResultatClassificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Calcul mensuel : lecture des pièces, trois jobs, puis envoi des résultats au Stock Service seulement si tout a
 * réussi. En cas d'échec, les anciens seuils restent en place et l'administrateur est prévenu.
 */
@Service
public class CalculMensuelService {

    private static final Logger log = LoggerFactory.getLogger(CalculMensuelService.class);

    private static final String ENVOI = "envoiResultatsStock";

    private final ExecutionCalculRepository executions;
    private final DonneesPieceRepository donnees;
    private final ResultatClassificationRepository resultats;
    private final PreparationService preparation;
    private final JobOperator lanceur;
    private final List<Job> jobs;
    private final Notifications notifications;
    private final TransactionTemplate transaction;
    private final Executor executeur;

    public CalculMensuelService(ExecutionCalculRepository executions, DonneesPieceRepository donnees,
                                ResultatClassificationRepository resultats, PreparationService preparation,
                                JobOperator lanceur, Job classificationAbcJob, Job recalculSeuilsJob,
                                Job piecesDormantesJob, Notifications notifications,
                                TransactionTemplate transaction, Executor executeurCalcul) {
        this.executions = executions;
        this.donnees = donnees;
        this.resultats = resultats;
        this.preparation = preparation;
        this.lanceur = lanceur;
        this.jobs = List.of(classificationAbcJob, recalculSeuilsJob, piecesDormantesJob);
        this.notifications = notifications;
        this.transaction = transaction;
        this.executeur = executeurCalcul;
    }

    /** Le calcul continue en arrière-plan ; le mois analysé est celui qui vient de finir. */
    public ExecutionDto lancer(Declenchement declenchement, String auteurId) {
        ExecutionDto execution = creer(declenchement, auteurId);
        executeur.execute(() -> executer(execution.id(), execution.periode()));
        return execution;
    }

    private ExecutionDto creer(Declenchement declenchement, String auteurId) {
        try {
            return transaction.execute(etat -> {
                if (executions.existsByStatut(StatutExecution.EN_COURS)) {
                    throw MetierException.calculDejaEnCours();
                }
                YearMonth periode = YearMonth.now(Historique.FUSEAU).minusMonths(1);
                return ExecutionDto.de(executions.saveAndFlush(
                        new ExecutionCalcul(declenchement, auteurId, periode, Instant.now())));
            });
        } catch (DataIntegrityViolationException e) {
            // Deux lancements simultanés : la contrainte d'unicité refuse le second
            throw MetierException.calculDejaEnCours();
        }
    }

    private void executer(Long id, String periode) {
        try {
            preparation.preparer(id);
            JobParameters parametres = new JobParametersBuilder()
                    .addLong("executionId", id).addString("periode", periode).toJobParameters();
            for (Job job : jobs) {
                lancer(id, job, parametres);
            }
            envoyer(id, periode);
            log.info("Calcul mensuel {} réussi pour {}", id, periode);
        } catch (Exception e) {
            log.error("Calcul mensuel {} en échec", id, e);
            signalerEchec(id, e.getMessage() == null ? e.toString() : e.getMessage());
        } finally {
            transaction.executeWithoutResult(etat -> donnees.supprimer(id));
        }
    }

    private void lancer(Long id, Job job, JobParameters parametres) throws Exception {
        JobExecution resultat = lanceur.start(job, parametres);
        boolean reussi = resultat.getStatus() == BatchStatus.COMPLETED;
        long lus = 0;
        long ecrits = 0;
        long ignores = 0;
        for (StepExecution etape : resultat.getStepExecutions()) {
            lus += etape.getReadCount();
            ecrits += etape.getWriteCount();
            ignores += etape.getSkipCount();
        }
        enregistrerJob(id, job.getName(), reussi, lus, ecrits, ignores);
        if (!reussi) {
            throw new IllegalStateException("Le job " + job.getName() + " a échoué : "
                    + resultat.getAllFailureExceptions().stream().map(Throwable::getMessage)
                    .collect(Collectors.joining(" ; ")));
        }
    }

    /** Tout est envoyé en une fois : le Stock Service enregistre toutes les pièces, ou aucune. */
    private void envoyer(Long id, String periode) {
        List<ResultatClassification> calcules = resultats.findByExecutionIdOrderByPieceId(id).stream()
                .filter(resultat -> resultat.getEtatDormance() != null).toList();
        try {
            StockClient.Bilan bilan = preparation.envoyer(new StockClient.Resultats(periode, calcules.stream()
                    .map(resultat -> new StockClient.Ligne(resultat.getPieceId(), resultat.getClasseAbc(),
                            resultat.getCriticite(), resultat.getEtatDormance(), resultat.getStockMin(),
                            resultat.getStockMax()))
                    .toList()));
            enregistrerJob(id, ENVOI, true, calcules.size(), bilan.piecesMisesAJour(), 0);
        } catch (RuntimeException e) {
            enregistrerJob(id, ENVOI, false, calcules.size(), 0, 0);
            throw e;
        }
        Set<Long> dejaDormantes = donnees.findByExecutionIdOrderByPieceId(id).stream()
                .filter(DonneesPiece::isDejaDormante).map(DonneesPiece::getPieceId).collect(Collectors.toSet());
        int nouvelles = (int) calcules.stream()
                .filter(resultat -> resultat.getEtatDormance() == EtatDormance.DORMANTE)
                .filter(resultat -> !dejaDormantes.contains(resultat.getPieceId())).count();
        transaction.executeWithoutResult(etat -> {
            executions.findById(id).orElseThrow().reussir(nouvelles, Instant.now());
            if (nouvelles > 0) {
                notifications.prevenir(Destinataire.MAGASIN, "PIECES_DORMANTES", "Le calcul mensuel a trouvé "
                        + nouvelles + " nouvelle(s) pièce(s) dormante(s) : décidez de leur sort.", false);
            }
        });
    }

    private void enregistrerJob(Long id, String nom, boolean reussi, long lus, long ecrits, long ignores) {
        transaction.executeWithoutResult(etat ->
                executions.findById(id).orElseThrow().ajouterJob(nom, reussi, lus, ecrits, ignores));
    }

    private void signalerEchec(Long id, String message) {
        transaction.executeWithoutResult(etat -> {
            executions.findById(id).orElseThrow().echouer(message, Instant.now());
            notifications.prevenir(Destinataire.ADMIN, "CALCUL_MENSUEL_ECHEC",
                    "Le calcul mensuel a échoué : les anciens seuils restent en place. Vous pouvez le relancer.", true);
        });
    }

    /** Service arrêté pendant un calcul : l'exécution est fermée, pour pouvoir en lancer une autre. */
    @Transactional
    public void fermerExecutionsInterrompues() {
        executions.findByStatut(StatutExecution.EN_COURS)
                .forEach(execution -> execution.echouer("Calcul interrompu par un arrêt du service.", Instant.now()));
    }

    /** De la plus récente à la plus ancienne. */
    @Transactional(readOnly = true)
    public Page<ExecutionDto> lister(Pageable page) {
        return executions.findAll(PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by(Sort.Direction.DESC, "dateDebut", "id"))).map(ExecutionDto::de);
    }
}
