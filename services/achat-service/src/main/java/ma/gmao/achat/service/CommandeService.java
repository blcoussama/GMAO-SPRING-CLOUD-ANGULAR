package ma.gmao.achat.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import ma.gmao.achat.dto.CommandeDto;
import ma.gmao.achat.dto.ReceptionRequete;
import ma.gmao.achat.entity.Commande;
import ma.gmao.achat.entity.DemandeAchat;
import ma.gmao.achat.entity.Reception;
import ma.gmao.achat.entity.StatutCommande;
import ma.gmao.achat.entity.StatutDA;
import ma.gmao.achat.exception.MetierException;
import ma.gmao.achat.mapper.AchatMapper;
import ma.gmao.achat.messaging.EchangesFournisseur;
import ma.gmao.achat.messaging.EvenementsAchat;
import ma.gmao.achat.repository.CommandeRepository;
import ma.gmao.achat.repository.DemandeAchatRepository;
import ma.gmao.achat.repository.Filtres;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Commandes aux fournisseurs : envoi, confirmation, réceptions et annulation. */
@Service
public class CommandeService {

    private static final Logger log = LoggerFactory.getLogger(CommandeService.class);

    /** Une date de livraison est un jour au Maroc. */
    private static final ZoneId FUSEAU = ZoneId.of("Africa/Casablanca");

    private final CommandeRepository commandes;
    private final DemandeAchatRepository demandes;
    private final EvenementsAchat evenements;
    private final EchangesFournisseur fournisseur;

    public CommandeService(CommandeRepository commandes, DemandeAchatRepository demandes, EvenementsAchat evenements,
                           EchangesFournisseur fournisseur) {
        this.commandes = commandes;
        this.demandes = demandes;
        this.evenements = evenements;
        this.fournisseur = fournisseur;
    }

    /** De la plus récente à la plus ancienne. */
    @Transactional(readOnly = true)
    public Page<CommandeDto> lister(List<StatutCommande> statuts, Long fournisseurId, Boolean enRetard,
                                    Pageable page) {
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by(Sort.Direction.DESC, "dateCommande", "id"));
        return commandes.findAll(Filtres.commandes(statuts, fournisseurId, enRetard, aujourdHui()), pageTriee)
                .map(this::versDto);
    }

    @Transactional(readOnly = true)
    public CommandeDto lire(Long id) {
        return versDto(trouver(id));
    }

    /** Regroupe des demandes validées d'un même fournisseur, puis envoie la commande. */
    @Transactional
    public CommandeDto passer(Set<Long> demandeIds, String auteurId) {
        List<DemandeAchat> aCommander = demandeIds.stream().sorted()
                .map(id -> demandes.findById(id).orElseThrow(() -> MetierException.demandeIntrouvable(id)))
                .toList();
        aCommander.stream().filter(demande -> demande.getStatut() != StatutDA.VALIDEE).findFirst()
                .ifPresent(demande -> {
                    throw MetierException.statutDemandeIncompatible(demande.getStatut());
                });
        if (aCommander.stream().map(DemandeAchat::getFournisseurId).distinct().count() > 1) {
            throw MetierException.fournisseursDifferents();
        }
        Commande commande = commandes.save(
                new Commande(aCommander.getFirst().getFournisseurId(), auteurId, Instant.now()));
        aCommander.forEach(commande::ajouter);
        commandes.saveAndFlush(commande);
        evenements.envoi(commande);
        fournisseur.envoyer(commande);
        return versDto(commande);
    }

    /** Réponse du fournisseur, sans effet sur une commande annulée ou déjà confirmée. */
    @Transactional
    public void confirmer(Long id, LocalDate dateLivraison) {
        boolean confirmee = commandes.findById(id).map(commande -> commande.confirmer(dateLivraison)).orElse(false);
        if (!confirmee) {
            log.info("Confirmation ignorée pour la commande {}", id);
        }
    }

    @Transactional
    public CommandeDto recevoir(Long id, ReceptionRequete requete, String auteurId) {
        Commande commande = trouver(id);
        Map<Long, Integer> quantites = requete.lignes().stream().collect(Collectors.toMap(
                ReceptionRequete.Ligne::pieceId, ReceptionRequete.Ligne::quantiteRecue, Integer::sum, TreeMap::new));
        Reception reception = commande.recevoir(quantites, auteurId, Instant.now());
        commandes.saveAndFlush(commande);
        evenements.reception(commande, reception);
        return versDto(commande);
    }

    /** Ce qui n'est pas reçu n'est plus attendu : le stock vérifie de nouveau ses alertes. */
    @Transactional
    public CommandeDto annuler(Long id, String motif, String utilisateurId) {
        Commande commande = trouver(id);
        commande.annuler(motif, utilisateurId, Instant.now());
        commandes.saveAndFlush(commande);
        evenements.annulation(commande, utilisateurId);
        return versDto(commande);
    }

    private Commande trouver(Long id) {
        return commandes.findById(id).orElseThrow(() -> MetierException.commandeIntrouvable(id));
    }

    private CommandeDto versDto(Commande commande) {
        return AchatMapper.versDto(commande, aujourdHui());
    }

    private static LocalDate aujourdHui() {
        return LocalDate.now(FUSEAU);
    }
}
