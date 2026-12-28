package ma.gmao.maintenance.mapper;

import java.util.List;

import ma.gmao.maintenance.dto.CompteRenduDto;
import ma.gmao.maintenance.dto.OtDetailDto;
import ma.gmao.maintenance.dto.OtResumeDto;
import ma.gmao.maintenance.dto.PanneDto;
import ma.gmao.maintenance.dto.PanneResumeDto;
import ma.gmao.maintenance.entity.Affectation;
import ma.gmao.maintenance.entity.CompteRendu;
import ma.gmao.maintenance.entity.OrdreTravail;
import ma.gmao.maintenance.entity.Panne;

/** Conversion des entités en objets de l'API. */
public final class OtMapper {

    private OtMapper() {
    }

    public static OtResumeDto versResume(OrdreTravail ot) {
        return new OtResumeDto(ot.getId(), ot.getNumero(), ot.getType(), ot.getEquipementId(), panneId(ot),
                ot.getPriorite(), ot.getStatut(), technicienIds(ot), ot.getDateCreation(), ot.getDateCloture());
    }

    public static OtDetailDto versDetail(OrdreTravail ot) {
        Panne panne = ot.getPanne();
        CompteRendu compteRendu = ot.getCompteRendu();
        return new OtDetailDto(
                ot.getId(),
                ot.getNumero(),
                ot.getType(),
                ot.getEquipementId(),
                panneId(ot),
                ot.getPriorite(),
                ot.getStatut(),
                technicienIds(ot),
                ot.getDateCreation(),
                ot.getDateCloture(),
                panne == null ? null : panne.getDescription(),
                panne == null ? null : versDto(panne),
                ot.getHistorique().stream()
                        .map(periode -> new OtDetailDto.Historique(periode.getStatut(), periode.getDateDebut(),
                                periode.getDateFin(), periode.getUtilisateurId(), periode.getCommentaire()))
                        .toList(),
                ot.getAffectations().stream()
                        .map(affectation -> new OtDetailDto.Affectation(affectation.getTechnicienId(),
                                affectation.getDateAffectation()))
                        .toList(),
                ot.getBesoins().stream()
                        .map(besoin -> new OtDetailDto.Besoin(besoin.getId(), besoin.getPieceId(),
                                besoin.getQuantite(), besoin.getDemandeId(), besoin.getEtatEnvoi(),
                                besoin.getDateDemande()))
                        .toList(),
                ot.isPiecesManquantes(),
                compteRendu == null ? null : versDto(compteRendu));
    }

    public static PanneDto versDto(Panne panne) {
        return new PanneDto(panne.getId(), panne.getEquipementId(), panne.getDescription(), panne.getGravite(),
                panne.isAvecArret(), panne.getDateDeclaration(), panne.getDeclarantId());
    }

    public static CompteRenduDto versDto(CompteRendu compteRendu) {
        return new CompteRenduDto(compteRendu.getId(), compteRendu.getCause(), compteRendu.getActions(),
                compteRendu.getDateSaisie(), compteRendu.getStatut(), compteRendu.getCommentaireRenvoi());
    }

    public static PanneResumeDto versPanneResume(OrdreTravail ot) {
        Panne panne = ot.getPanne();
        return new PanneResumeDto(panne.getId(), panne.getDateDeclaration(), panne.getDescription(),
                panne.getGravite(), panne.isAvecArret(), ot.getId(), ot.getNumero(), ot.getStatut(),
                ot.getDateCloture());
    }

    private static Long panneId(OrdreTravail ot) {
        return ot.getPanne() == null ? null : ot.getPanne().getId();
    }

    private static List<String> technicienIds(OrdreTravail ot) {
        return ot.getAffectations().stream().map(Affectation::getTechnicienId).toList();
    }
}
