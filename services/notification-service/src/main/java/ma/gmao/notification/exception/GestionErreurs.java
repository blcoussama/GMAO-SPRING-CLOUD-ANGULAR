package ma.gmao.notification.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import ma.gmao.notification.dto.ErreurDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Traduit toutes les erreurs au format commun { status, code, message, timestamp, details? }. */
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GestionErreurs.class);

    private static final String VALIDATION_ECHOUEE = "VALIDATION_ECHOUEE";
    private static final String CHAMPS_INVALIDES = "Certains champs sont manquants ou invalides.";

    /** Règle de gestion non respectée. */
    @ExceptionHandler(MetierException.class)
    ResponseEntity<Object> refusMetier(MetierException e) {
        return reponse(e.getStatut(), e.getCode(), e.getMessage(), e.getDetails());
    }

    /** Deux modifications simultanées de la même donnée : la seconde est refusée. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<Object> modificationSimultanee(OptimisticLockingFailureException e) {
        return refusMetier(MetierException.modificationSimultanee());
    }

    /** Rôle insuffisant (@PreAuthorize). */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> accesRefuse(AccessDeniedException e) {
        return reponse(HttpStatus.FORBIDDEN, "ACCES_REFUSE", "Votre rôle ne permet pas cette action.", Map.of());
    }

    /** Erreur non prévue : le détail reste dans les journaux, jamais dans la réponse. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> erreurInattendue(Exception e) {
        log.error("Erreur inattendue", e);
        return reponse(HttpStatus.INTERNAL_SERVER_ERROR, "ERREUR_INTERNE",
                "Une erreur inattendue est survenue.", Map.of());
    }

    /** Corps de requête refusé par @Valid : un message par champ. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        Map<String, Object> details = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(erreur -> details.putIfAbsent(erreur.getField(), erreur.getDefaultMessage()));
        return reponse(statut, VALIDATION_ECHOUEE, CHAMPS_INVALIDES, details);
    }

    /** Paramètre d'URL hors limites (priorite=5). */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException e, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        Map<String, Object> details = new LinkedHashMap<>();
        e.getParameterValidationResults().forEach(resultat -> details.putIfAbsent(
                String.valueOf(resultat.getMethodParameter().getParameterName()),
                resultat.getResolvableErrors().getFirst().getDefaultMessage()));
        return reponse(statut, VALIDATION_ECHOUEE, CHAMPS_INVALIDES, details);
    }

    /** Paramètre d'URL du mauvais type (statut=INCONNU, identifiant non numérique). */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException e, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        Map<String, Object> details = e instanceof MethodArgumentTypeMismatchException parametre
                ? Map.of(parametre.getName(), "Valeur invalide.")
                : Map.of();
        return reponse(statut, VALIDATION_ECHOUEE, CHAMPS_INVALIDES, details);
    }

    /** JSON illisible, ou valeur du mauvais type (date, nombre). */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException e, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        return reponse(statut, VALIDATION_ECHOUEE,
                "Le corps de la requête est absent, mal formé ou contient une valeur du mauvais type.", Map.of());
    }

    /** Autres erreurs de Spring MVC (chemin inconnu, méthode non autorisée…). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object corps, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        return ResponseEntity.status(statut).headers(entetes)
                .body(erreur(statut, "REQUETE_INVALIDE", "La requête n'est pas reconnue par ce service.", Map.of()));
    }

    private static ResponseEntity<Object> reponse(
            HttpStatusCode statut, String code, String message, Map<String, Object> details) {
        return ResponseEntity.status(statut).body(erreur(statut, code, message, details));
    }

    private static ErreurDto erreur(HttpStatusCode statut, String code, String message, Map<String, Object> details) {
        return new ErreurDto(statut.value(), code, message, Instant.now(), details);
    }
}
