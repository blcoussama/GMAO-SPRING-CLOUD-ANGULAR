package ma.gmao.analytics.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

import ma.gmao.analytics.entity.FaitAchat;
import ma.gmao.analytics.entity.FaitStock;
import ma.gmao.analytics.entity.FaitTempsArret;
import ma.gmao.analytics.messaging.FaitsConsommateur.Mouvement;
import ma.gmao.analytics.messaging.FaitsConsommateur.OtCree;
import ma.gmao.analytics.repository.FaitAchatRepository;
import ma.gmao.analytics.repository.FaitStockRepository;
import ma.gmao.analytics.repository.FaitTempsArretRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Met à jour les faits, dans la transaction qui traite l'événement. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class EnregistrementService {

    private final FaitTempsArretRepository tempsArret;
    private final FaitStockRepository stock;
    private final FaitAchatRepository achats;

    public EnregistrementService(FaitTempsArretRepository tempsArret, FaitStockRepository stock,
                                 FaitAchatRepository achats) {
        this.tempsArret = tempsArret;
        this.stock = stock;
        this.achats = achats;
    }

    public void creerOt(OtCree ot) {
        Instant debut = ot.dateDeclaration() == null ? ot.dateCreation() : ot.dateDeclaration();
        FaitTempsArret fait = new FaitTempsArret(ot.otId(), ot.equipementId(), "CORRECTIF".equals(ot.type()),
                Boolean.TRUE.equals(ot.avecArret()), debut);
        fait.affecter(ot.technicienIds() == null ? List.of() : ot.technicienIds());
        tempsArret.save(fait);
    }

    public void changerStatut(Long otId, String statut, Instant date) {
        tempsArret.findById(otId).ifPresent(fait -> fait.changerStatut(statut, date));
    }

    public void affecter(Long otId, List<String> technicienIds) {
        tempsArret.findById(otId).ifPresent(fait -> fait.affecter(technicienIds));
    }

    public void annuler(Long otId) {
        tempsArret.findById(otId).ifPresent(FaitTempsArret::annuler);
    }

    public void ajouterDemande(Long pieceId, boolean rupture, Instant date) {
        faitStock(pieceId, date).ajouterDemande(rupture);
    }

    public void ajouterMouvement(Mouvement mouvement) {
        int consommation = switch (mouvement.typeMouvement()) {
            case "SORTIE_OT" -> mouvement.quantite();
            case "RETOUR" -> -mouvement.quantite();
            default -> 0;
        };
        faitStock(mouvement.pieceId(), mouvement.date()).ajouterMouvement(consommation,
                mouvement.prixUnitaire().multiply(BigDecimal.valueOf(mouvement.quantitePhysiqueApres())));
    }

    public void ajouterAlerte(Long pieceId, Instant date) {
        faitAchat(pieceId, date).ajouterAlerte();
    }

    public void ajouterCommande(Long pieceId, int quantite, Instant date) {
        faitAchat(pieceId, date).ajouterCommande(quantite);
    }

    public void ajouterReception(Long pieceId, int quantite, Instant date) {
        faitAchat(pieceId, date).ajouterReception(quantite);
    }

    private FaitStock faitStock(Long pieceId, Instant date) {
        YearMonth mois = Periodes.mois(date);
        return stock.findByPieceIdAndMois(pieceId, mois)
                .orElseGet(() -> stock.save(new FaitStock(pieceId, mois)));
    }

    private FaitAchat faitAchat(Long pieceId, Instant date) {
        YearMonth mois = Periodes.mois(date);
        return achats.findByPieceIdAndMois(pieceId, mois)
                .orElseGet(() -> achats.save(new FaitAchat(pieceId, mois)));
    }
}
