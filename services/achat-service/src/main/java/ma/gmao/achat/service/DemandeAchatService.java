package ma.gmao.achat.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import ma.gmao.achat.dto.DecisionDemandeAchatRequete;
import ma.gmao.achat.dto.DemandeAchatDto;
import ma.gmao.achat.dto.DemandeAchatRequete;
import ma.gmao.achat.entity.DemandeAchat;
import ma.gmao.achat.entity.StatutDA;
import ma.gmao.achat.exception.MetierException;
import ma.gmao.achat.mapper.AchatMapper;
import ma.gmao.achat.messaging.AlerteConsommateur.Alerte;
import ma.gmao.achat.messaging.EvenementsAchat;
import ma.gmao.achat.messaging.Notifications;
import ma.gmao.achat.messaging.Notifications.Destinataire;
import ma.gmao.achat.repository.CommandeRepository;
import ma.gmao.achat.repository.DemandeAchatRepository;
import ma.gmao.achat.repository.Filtres;
import ma.gmao.achat.repository.FournisseurRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Demandes d'achat : créées par une alerte ou à la main, puis validées, modifiées ou rejetées. */
@Service
public class DemandeAchatService {

    private final DemandeAchatRepository demandes;
    private final CommandeRepository commandes;
    private final FournisseurRepository fournisseurs;
    private final EvenementsAchat evenements;
    private final Notifications notifications;

    public DemandeAchatService(DemandeAchatRepository demandes, CommandeRepository commandes,
                               FournisseurRepository fournisseurs, EvenementsAchat evenements,
                               Notifications notifications) {
        this.demandes = demandes;
        this.commandes = commandes;
        this.fournisseurs = fournisseurs;
        this.evenements = evenements;
        this.notifications = notifications;
    }

    /** Urgentes d'abord, puis les plus anciennes. */
    @Transactional(readOnly = true)
    public Page<DemandeAchatDto> lister(List<StatutDA> statuts, Boolean urgente, Long pieceId, Long fournisseurId,
                                        Pageable page) {
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by(Sort.Order.desc("urgente"), Sort.Order.asc("dateCreation"), Sort.Order.asc("id")));
        return demandes.findAll(Filtres.demandes(statuts, urgente, pieceId, fournisseurId), pageTriee)
                .map(AchatMapper::versDto);
    }

    @Transactional(readOnly = true)
    public DemandeAchatDto lire(Long id) {
        return AchatMapper.versDto(trouver(id));
    }

    @Transactional
    public DemandeAchatDto creer(DemandeAchatRequete requete, String auteurId) {
        if (!fournisseurs.existsById(requete.fournisseurId())) {
            throw MetierException.fournisseurIntrouvable(requete.fournisseurId());
        }
        demandes.findByPieceOuverteId(requete.pieceId()).ifPresent(ouverte -> {
            throw MetierException.demandeDejaOuverte(ouverte.getId());
        });
        DemandeAchat demande = demandes.saveAndFlush(DemandeAchat.manuelle(requete.pieceId(),
                requete.fournisseurId(), requete.quantite(), requete.prixUnitaire(), requete.delaiApproJours(),
                auteurId, Instant.now()));
        annoncer(demande);
        return AchatMapper.versDto(demande);
    }

    /**
     * Crée la demande de la pièce, ou complète celle déjà ouverte. L'alerte a été calculée avec la quantité en
     * commande connue du stock à cet instant : ce qui a été demandé ou commandé depuis n'est pas racheté.
     */
    @Transactional
    public void traiterAlerte(Alerte alerte) {
        Optional<DemandeAchat> ouverte = demandes.findByPieceOuverteId(alerte.pieceId());
        long enCommande = commandes.quantiteAttendue(alerte.pieceId())
                + ouverte.map(DemandeAchat::getQuantite).orElse(0);
        long manque = alerte.quantiteEnCommande() + alerte.quantiteProposee() - enCommande;
        int aAcheter = (int) Math.clamp(manque, 0, alerte.quantiteProposee());
        if (ouverte.isPresent()) {
            completer(ouverte.get(), aAcheter, alerte.otId());
        } else if (aAcheter > 0) {
            annoncer(demandes.saveAndFlush(DemandeAchat.depuisAlerte(alerte.pieceId(),
                    alerte.fournisseurId(), aAcheter, alerte.prixUnitaire(), alerte.delaiApproJours(),
                    alerte.otId(), Instant.now())));
        }
    }

    private void completer(DemandeAchat demande, int supplement, Long otBloque) {
        int ancienneQuantite = demande.getQuantite();
        boolean devientUrgente = demande.completer(supplement, otBloque);
        if (supplement > 0 || devientUrgente) {
            evenements.modification(demande, ancienneQuantite);
        }
        if (devientUrgente) {
            prevenir(demande);
        }
    }

    private void annoncer(DemandeAchat demande) {
        evenements.ouverture(demande);
        prevenir(demande);
    }

    private void prevenir(DemandeAchat demande) {
        notifications.prevenir(Destinataire.MAGASIN, "DEMANDE_ACHAT_CREEE", demande.isUrgente()
                ? "Demande d'achat urgente n° " + demande.getId() + " : un ordre de travail attend cette pièce."
                : "Nouvelle demande d'achat n° " + demande.getId() + " à valider.", demande.isUrgente());
    }

    @Transactional
    public DemandeAchatDto decider(Long id, DecisionDemandeAchatRequete requete, String utilisateurId) {
        DemandeAchat demande = trouver(id);
        switch (requete.action()) {
            case VALIDER -> {
                demande.valider(utilisateurId, Instant.now());
                if (requete.quantite() != null) {
                    changerQuantite(demande, requete.quantite());
                }
            }
            case MODIFIER -> {
                if (requete.quantite() == null) {
                    throw MetierException.quantiteObligatoire();
                }
                changerQuantite(demande, requete.quantite());
            }
            case REJETER -> {
                if (requete.motifRejet() == null || requete.motifRejet().isBlank()) {
                    throw MetierException.motifObligatoire();
                }
                demande.rejeter(requete.motifRejet().strip(), utilisateurId, Instant.now());
                evenements.rejet(demande);
            }
        }
        return AchatMapper.versDto(demandes.saveAndFlush(demande));
    }

    private void changerQuantite(DemandeAchat demande, int quantite) {
        int ancienneQuantite = demande.getQuantite();
        demande.modifierQuantite(quantite);
        if (quantite != ancienneQuantite) {
            evenements.modification(demande, ancienneQuantite);
        }
    }

    private DemandeAchat trouver(Long id) {
        return demandes.findById(id).orElseThrow(() -> MetierException.demandeIntrouvable(id));
    }
}
