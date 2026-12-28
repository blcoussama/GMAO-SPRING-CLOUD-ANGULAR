package ma.gmao.maintenance.service;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import ma.gmao.maintenance.client.AppelsEquipement;
import ma.gmao.maintenance.client.AppelsStock;
import ma.gmao.maintenance.client.StockClient;
import ma.gmao.maintenance.dto.DemandePiecesRequete;
import ma.gmao.maintenance.dto.DemandePiecesResultatDto;
import ma.gmao.maintenance.dto.DemandePiecesResultatDto.Etat;
import ma.gmao.maintenance.dto.PiecesProposeesDto;
import ma.gmao.maintenance.entity.BesoinPiece;
import ma.gmao.maintenance.entity.EtatEnvoi;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.StatutOT;
import ma.gmao.maintenance.exception.MetierException;
import ma.gmao.maintenance.messaging.EvenementsOt;
import ma.gmao.maintenance.messaging.Notifications;
import ma.gmao.maintenance.repository.BesoinPieceRepository;
import ma.gmao.maintenance.repository.OrdreTravailRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Demandes de pièces d'un OT. Une demande est d'abord enregistrée, puis envoyée au Stock Service : s'il ne répond
 * pas, elle est renvoyée plus tard avec le même identifiant, sans double réservation.
 */
@Service
public class DemandePiecesService {

    private static final Logger log = LoggerFactory.getLogger(DemandePiecesService.class);

    /** Une demande plus récente est peut-être en cours d'envoi. */
    private static final Duration DELAI_AVANT_RELANCE = Duration.ofMinutes(1);

    private final OrdreTravailRepository ots;
    private final BesoinPieceRepository besoins;
    private final AppelsStock stock;
    private final AppelsEquipement equipements;
    private final TransactionTemplate transaction;
    private final EvenementsOt evenements;
    private final Notifications notifications;

    public DemandePiecesService(OrdreTravailRepository ots, BesoinPieceRepository besoins, AppelsStock stock,
                                AppelsEquipement equipements, TransactionTemplate transaction,
                                EvenementsOt evenements, Notifications notifications) {
        this.ots = ots;
        this.besoins = besoins;
        this.stock = stock;
        this.equipements = equipements;
        this.transaction = transaction;
        this.evenements = evenements;
        this.notifications = notifications;
    }

    public PiecesProposeesDto proposer(Long otId, Utilisateur utilisateur) {
        Long equipementId = transaction.execute(etat -> trouver(otId, utilisateur).getEquipementId());
        return equipements.nomenclature(equipementId)
                .map(lignes -> new PiecesProposeesDto(true, lignes.stream()
                        .map(ligne -> new PiecesProposeesDto.Piece(ligne.pieceId(), ligne.quantiteMontee()))
                        .toList()))
                .orElseGet(() -> new PiecesProposeesDto(false, List.of()));
    }

    public DemandePiecesResultatDto demander(Long otId, DemandePiecesRequete requete, Utilisateur utilisateur) {
        // Une pièce demandée deux fois compte pour une seule ligne
        Map<Long, Integer> quantites = requete.lignes().stream().collect(Collectors.toMap(
                DemandePiecesRequete.Ligne::pieceId, DemandePiecesRequete.Ligne::quantite, Integer::sum,
                LinkedHashMap::new));
        UUID demandeId = UUID.randomUUID();
        int priorite = transaction.execute(etat -> {
            OrdreTravail ot = trouver(otId, utilisateur);
            ot.demanderPieces(demandeId, quantites, Instant.now());
            return ot.getPriorite();
        });
        return envoyer(demandeId, otId, priorite, quantites);
    }

    /** Renvoie les demandes que le Stock Service n'a pas reçues ; celles d'un OT terminé ou annulé sont ignorées. */
    @Scheduled(initialDelayString = "${gmao.relance-demandes.intervalle}",
            fixedDelayString = "${gmao.relance-demandes.intervalle}")
    public void relancer() {
        relancerCellesDAvant(Instant.now().minus(DELAI_AVANT_RELANCE));
    }

    void relancerCellesDAvant(Instant date) {
        Map<UUID, List<BesoinPiece>> demandes = besoins
                .findByEtatEnvoiAndDateDemandeBeforeAndOrdreTravailStatutNotInOrderById(
                        EtatEnvoi.EN_ATTENTE_ENVOI, date, StatutOT.finis())
                .stream().collect(Collectors.groupingBy(BesoinPiece::getDemandeId, LinkedHashMap::new,
                        Collectors.toList()));
        demandes.forEach((demandeId, lignes) -> {
            OrdreTravail ot = lignes.getFirst().getOrdreTravail();
            Map<Long, Integer> quantites = lignes.stream()
                    .collect(Collectors.toMap(BesoinPiece::getPieceId, BesoinPiece::getQuantite));
            try {
                Etat etat = envoyer(demandeId, ot.getId(), ot.getPriorite(), quantites).etat();
                log.info("Demande de pièces {} relancée : {}", demandeId, etat);
            } catch (RuntimeException e) {
                // Une demande en erreur n'empêche pas de relancer les autres
                log.warn("Demande de pièces {} non relancée : {}", demandeId, e.getMessage());
            }
        });
    }

    /** Événement du Stock Service ; sans effet si la réponse à la demande a déjà changé l'OT. */
    public void actualiserReservations(Long otId, boolean complete) {
        transaction.executeWithoutResult(etat -> ots.findById(otId).ifPresentOrElse(ot -> {
            EvenementsOt.Etat avant = EvenementsOt.Etat.de(ot);
            ot.actualiserReservations(complete, Instant.now());
            evenements.changements(ot, avant, null);
        }, () -> log.warn("Réservation ignorée : l'OT {} n'existe pas", otId)));
    }

    /** Le texte suit le numéro de l'OT. */
    public void prevenirTechniciens(Long otId, String type, String texte) {
        transaction.executeWithoutResult(etat -> ots.findById(otId).ifPresent(ot ->
                notifications.prevenirTechniciens(EvenementsOt.Etat.de(ot).technicienIds(), type,
                        ot.getNumero() + " : " + texte)));
    }

    private DemandePiecesResultatDto envoyer(UUID demandeId, Long otId, int priorite, Map<Long, Integer> quantites) {
        StockClient.Demande demande = new StockClient.Demande(demandeId, otId, priorite, quantites.entrySet().stream()
                .map(ligne -> new StockClient.LigneDemande(ligne.getKey(), ligne.getValue())).toList());
        Optional<StockClient.Resultat> resultat;
        try {
            resultat = stock.reserver(demande);
        } catch (MetierException pieceIntrouvable) {
            transaction.executeWithoutResult(etat -> ot(otId).retirerDemande(demandeId));
            throw pieceIntrouvable;
        }
        return transaction.execute(etat -> {
            OrdreTravail ot = ot(otId);
            EvenementsOt.Etat avant = EvenementsOt.Etat.de(ot);
            resultat.ifPresent(recu -> ot.enregistrerReservation(demandeId, recu.complete(), Instant.now()));
            evenements.changements(ot, avant, null);
            return versDto(demande, resultat, ot.getStatut());
        });
    }

    private static DemandePiecesResultatDto versDto(StockClient.Demande demande,
                                                    Optional<StockClient.Resultat> resultat, StatutOT statut) {
        if (resultat.isEmpty()) {
            return new DemandePiecesResultatDto(demande.demandeId(), Etat.EN_ATTENTE_ENVOI, statut,
                    demande.lignes().stream()
                            .map(ligne -> new DemandePiecesResultatDto.Ligne(ligne.pieceId(), ligne.quantite(), null,
                                    null, null))
                            .toList());
        }
        return new DemandePiecesResultatDto(demande.demandeId(),
                resultat.get().complete() ? Etat.COMPLETE : Etat.PARTIELLE, statut,
                resultat.get().lignes().stream()
                        .map(ligne -> new DemandePiecesResultatDto.Ligne(ligne.pieceId(), ligne.quantiteDemandee(),
                                ligne.reservationId(), ligne.quantiteReservee(), ligne.quantiteManquante()))
                        .toList());
    }

    private OrdreTravail trouver(Long id, Utilisateur utilisateur) {
        OrdreTravail ot = ot(id);
        if (utilisateur.estLimiteASesOt() && !ot.estAffecteA(utilisateur.id())) {
            throw MetierException.otNonAffecte();
        }
        return ot;
    }

    private OrdreTravail ot(Long id) {
        return ots.findById(id).orElseThrow(() -> MetierException.otIntrouvable(id));
    }
}
