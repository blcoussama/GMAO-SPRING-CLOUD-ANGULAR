package ma.gmao.achat.mapper;

import java.time.LocalDate;

import ma.gmao.achat.dto.CommandeDto;
import ma.gmao.achat.dto.DemandeAchatDto;
import ma.gmao.achat.dto.FournisseurDto;
import ma.gmao.achat.entity.Commande;
import ma.gmao.achat.entity.DemandeAchat;
import ma.gmao.achat.entity.Fournisseur;

/** Conversion des entités en objets de l'API. */
public final class AchatMapper {

    private AchatMapper() {
    }

    public static FournisseurDto versDto(Fournisseur fournisseur) {
        return new FournisseurDto(fournisseur.getId(), fournisseur.getRaisonSociale(), fournisseur.getEmail(),
                fournisseur.getDelaiMoyen());
    }

    public static DemandeAchatDto versDto(DemandeAchat demande) {
        return new DemandeAchatDto(demande.getId(), demande.getPieceId(), demande.getFournisseurId(),
                demande.getOtId(), demande.getQuantite(), demande.getPrixUnitaire(), demande.getDelaiApproJours(),
                demande.isUrgente(), demande.getOrigine(), demande.getStatut(), demande.getMotifRejet(),
                demande.getDateCreation(), demande.getDecideurId(), demande.getDateDecision(),
                demande.getCommandeId());
    }

    public static CommandeDto versDto(Commande commande, LocalDate aujourdHui) {
        return new CommandeDto(commande.getId(), commande.getNumero(), commande.getFournisseurId(),
                commande.getStatut(), commande.getDateCommande(), commande.getDateLivraisonPrevue(),
                commande.estEnRetard(aujourdHui), commande.getMotifAnnulation(),
                commande.getLignes().stream()
                        .map(ligne -> new CommandeDto.Ligne(ligne.getPieceId(), ligne.getQuantite(),
                                ligne.getQuantiteRecue(), ligne.getPrixUnitaire(), ligne.getDemandeAchatId()))
                        .toList(),
                commande.getReceptions().stream()
                        .map(reception -> new CommandeDto.Reception(reception.getId(), reception.getDateReception(),
                                reception.getAuteurId(), reception.getQuantites().entrySet().stream()
                                .map(ligne -> new CommandeDto.LigneRecue(ligne.getKey(), ligne.getValue())).toList()))
                        .toList());
    }
}
