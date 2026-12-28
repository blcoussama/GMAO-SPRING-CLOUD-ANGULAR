package ma.gmao.batch.dto;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import ma.gmao.batch.entity.Declenchement;
import ma.gmao.batch.entity.ExecutionCalcul;
import ma.gmao.batch.entity.StatutExecution;

/** Exécution du calcul mensuel et bilan de chacun de ses jobs. */
public record ExecutionDto(
        Long id,
        Declenchement declenchement,
        String auteurId,
        String periode,
        StatutExecution statut,
        Instant dateDebut,
        Instant dateFin,
        Long dureeSecondes,
        String messageErreur,
        Integer nouvellesPiecesDormantes,
        List<JobDto> jobs) {

    public record JobDto(String nom, StatutExecution statut, long lus, long ecrits, long ignores) {
    }

    public static ExecutionDto de(ExecutionCalcul execution) {
        Instant fin = execution.getDateFin();
        return new ExecutionDto(execution.getId(), execution.getDeclenchement(), execution.getAuteurId(),
                execution.getPeriode().toString(), execution.getStatut(), execution.getDateDebut(), fin,
                fin == null ? null : Duration.between(execution.getDateDebut(), fin).toSeconds(),
                execution.getMessageErreur(), execution.getNouvellesPiecesDormantes(),
                execution.getJobs().stream()
                        .map(job -> new JobDto(job.getNom(), job.getStatut(), job.getLus(), job.getEcrits(),
                                job.getIgnores()))
                        .toList());
    }
}
