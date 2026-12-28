package ma.gmao.batch.service;

import java.util.concurrent.ScheduledFuture;

import ma.gmao.batch.calcul.Historique;
import ma.gmao.batch.entity.Declenchement;
import ma.gmao.batch.exception.MetierException;
import ma.gmao.batch.repository.ParametreRepository;
import ma.gmao.batch.service.ParametreService.PlanificationModifiee;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Lance le calcul le 1er du mois à 02:00, ou au moment choisi par l'administrateur (paramètre calcul.cron). */
@Component
public class PlanificationCalcul {

    private static final Logger log = LoggerFactory.getLogger(PlanificationCalcul.class);

    private final TaskScheduler planificateur;
    private final ParametreRepository parametres;
    private final CalculMensuelService calcul;

    private ScheduledFuture<?> prochainCalcul;

    public PlanificationCalcul(TaskScheduler planificateur, ParametreRepository parametres,
                               CalculMensuelService calcul) {
        this.planificateur = planificateur;
        this.parametres = parametres;
        this.calcul = calcul;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void demarrer() {
        calcul.fermerExecutionsInterrompues();
        planifier();
    }

    @TransactionalEventListener(classes = PlanificationModifiee.class, phase = TransactionPhase.AFTER_COMMIT)
    public synchronized void planifier() {
        if (prochainCalcul != null) {
            prochainCalcul.cancel(false);
        }
        String cron = parametres.findById(ParametreService.CRON).orElseThrow().getValeur();
        prochainCalcul = planificateur.schedule(this::lancer, new CronTrigger(cron, Historique.FUSEAU));
        log.info("Calcul mensuel planifié : {}", cron);
    }

    private void lancer() {
        try {
            calcul.lancer(Declenchement.PLANIFIE, null);
        } catch (MetierException e) {
            log.warn("Calcul planifié non lancé : {}", e.getMessage());
        }
    }
}
