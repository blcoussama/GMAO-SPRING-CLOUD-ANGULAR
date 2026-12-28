package ma.gmao.batch.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.gmao.batch.dto.ParametreDto;
import ma.gmao.batch.dto.ParametreRequete;
import ma.gmao.batch.entity.Parametre;
import ma.gmao.batch.exception.MetierException;
import ma.gmao.batch.repository.ParametreRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Paramètres du calcul, modifiables par l'administrateur ; pris en compte au calcul suivant. */
@Service
public class ParametreService {

    static final String CRON = "calcul.cron";
    private static final String LIMITE_A = "abc.limite-a";
    private static final String LIMITE_B = "abc.limite-b";
    private static final int ENTIER_MAX = 1000;

    private final ParametreRepository parametres;
    private final ApplicationEventPublisher application;

    public ParametreService(ParametreRepository parametres, ApplicationEventPublisher application) {
        this.parametres = parametres;
        this.application = application;
    }

    /** Le moment du calcul automatique a changé. */
    public record PlanificationModifiee() {
    }

    @Transactional(readOnly = true)
    public List<ParametreDto> lister() {
        return parametres.findAllByOrderByOrdre().stream().map(ParametreDto::de).toList();
    }

    @Transactional(readOnly = true)
    public List<ParametreDto> lister(Collection<String> cles) {
        return parametres.findByCleInOrderByOrdre(cles).stream().map(ParametreDto::de).toList();
    }

    /** Tout ou rien : une valeur invalide annule toutes les modifications. */
    @Transactional
    public List<ParametreDto> modifier(List<ParametreRequete> demandes) {
        Map<String, Parametre> connus = parametres.findAll().stream()
                .collect(Collectors.toMap(Parametre::getCle, Function.identity()));
        for (ParametreRequete demande : demandes) {
            Parametre parametre = connus.get(demande.cle());
            if (parametre == null) {
                throw MetierException.parametreInconnu(demande.cle());
            }
            String valeur = demande.valeur().strip();
            controler(parametre, valeur);
            parametre.modifier(valeur);
        }
        if (nombre(connus.get(LIMITE_A)) >= nombre(connus.get(LIMITE_B))) {
            throw MetierException.parametreInvalide(LIMITE_A,
                    "la limite de la classe A doit être inférieure à celle de la classe B.");
        }
        if (demandes.stream().anyMatch(demande -> CRON.equals(demande.cle()))) {
            application.publishEvent(new PlanificationModifiee());
        }
        return lister();
    }

    private static void controler(Parametre parametre, String valeur) {
        String cle = parametre.getCle();
        switch (parametre.getType()) {
            case ENTIER -> {
                if (!valeur.matches("\\d{1,4}") || Integer.parseInt(valeur) < 1
                        || Integer.parseInt(valeur) > ENTIER_MAX) {
                    throw MetierException.parametreInvalide(cle, "un entier entre 1 et " + ENTIER_MAX + " est attendu.");
                }
            }
            case DECIMAL -> {
                // Un pourcentage ou un coefficient z : 100 au plus
                if (!valeur.matches("\\d{1,3}(\\.\\d{1,4})?") || Double.parseDouble(valeur) > 100) {
                    throw MetierException.parametreInvalide(cle, "un nombre entre 0 et 100 est attendu.");
                }
            }
            case CRON -> {
                if (!CronExpression.isValidExpression(valeur)) {
                    throw MetierException.parametreInvalide(cle, "une expression cron à 6 champs est attendue.");
                }
            }
        }
    }

    private static double nombre(Parametre parametre) {
        return Double.parseDouble(parametre.getValeur());
    }
}
