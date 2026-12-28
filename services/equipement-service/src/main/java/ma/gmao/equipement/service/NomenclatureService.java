package ma.gmao.equipement.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import ma.gmao.equipement.dto.CriticitePieceDto;
import ma.gmao.equipement.dto.LigneNomenclatureDto;
import ma.gmao.equipement.dto.LigneNomenclatureRequete;
import ma.gmao.equipement.entity.ActionEquipement;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.HistoriqueEquipement;
import ma.gmao.equipement.entity.LigneNomenclature;
import ma.gmao.equipement.entity.StatutEquipement;
import ma.gmao.equipement.exception.MetierException;
import ma.gmao.equipement.mapper.EquipementMapper;
import ma.gmao.equipement.repository.EquipementRepository;
import ma.gmao.equipement.repository.HistoriqueEquipementRepository;
import ma.gmao.equipement.repository.LigneNomenclatureRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nomenclature des équipements ; chaque ajout et chaque retrait est tracé (qui, quand). */
@Service
public class NomenclatureService {

    private final LigneNomenclatureRepository lignes;
    private final EquipementRepository equipements;
    private final HistoriqueEquipementRepository historique;

    public NomenclatureService(LigneNomenclatureRepository lignes, EquipementRepository equipements,
                               HistoriqueEquipementRepository historique) {
        this.lignes = lignes;
        this.equipements = equipements;
        this.historique = historique;
    }

    /** Lignes dans l'ordre d'ajout. */
    @Transactional(readOnly = true)
    public List<LigneNomenclatureDto> lister(Long equipementId) {
        trouverEquipement(equipementId);
        return lignes.findByEquipementIdOrderById(equipementId).stream().map(EquipementMapper::versDto).toList();
    }

    /** Une pièce ne figure qu'une fois par équipement ; l'ajout compte au calcul mensuel suivant. */
    @Transactional
    public LigneNomenclatureDto ajouter(Long equipementId, LigneNomenclatureRequete requete, String utilisateurId) {
        Equipement equipement = trouverEquipement(equipementId);
        if (lignes.existsByEquipementIdAndPieceId(equipementId, requete.pieceId())) {
            throw MetierException.pieceDejaDansNomenclature(requete.pieceId());
        }
        LigneNomenclature ligne = enregistrer(
                new LigneNomenclature(equipement, requete.pieceId(), requete.quantiteMontee()));
        tracer(ligne, ActionEquipement.AJOUT_PIECE, utilisateurId);
        return EquipementMapper.versDto(ligne);
    }

    @Transactional
    public void retirer(Long equipementId, Long ligneId, String utilisateurId) {
        trouverEquipement(equipementId);
        LigneNomenclature ligne = lignes.findByIdAndEquipementId(ligneId, equipementId)
                .orElseThrow(() -> MetierException.ligneNomenclatureIntrouvable(ligneId));
        // Aucune ligne supprimée : une autre demande vient de la retirer
        if (lignes.supprimer(ligneId) == 0) {
            throw MetierException.ligneNomenclatureIntrouvable(ligneId);
        }
        tracer(ligne, ActionEquipement.RETRAIT_PIECE, utilisateurId);
    }

    /**
     * Criticité de chaque pièce présente dans une nomenclature : la plus grave de ses équipements
     * (le plus petit chiffre). Les équipements archivés ne comptent pas.
     */
    @Transactional(readOnly = true)
    public List<CriticitePieceDto> criticitesPieces() {
        Map<Long, List<Equipement>> equipementsParPiece = lignes
                .findByEquipementStatutNotOrderByPieceIdAscEquipementIdAsc(StatutEquipement.ARCHIVE).stream()
                .collect(Collectors.groupingBy(LigneNomenclature::getPieceId, LinkedHashMap::new,
                        Collectors.mapping(LigneNomenclature::getEquipement, Collectors.toList())));
        return equipementsParPiece.entrySet().stream()
                .map(piece -> criticite(piece.getKey(), piece.getValue()))
                .toList();
    }

    private static CriticitePieceDto criticite(Long pieceId, List<Equipement> montesSur) {
        int plusGrave = montesSur.stream().mapToInt(Equipement::getCriticite).min().orElseThrow();
        return new CriticitePieceDto(pieceId, plusGrave, montesSur.stream().map(Equipement::getId).toList());
    }

    private Equipement trouverEquipement(Long id) {
        return equipements.findById(id).orElseThrow(() -> MetierException.equipementIntrouvable(id));
    }

    private LigneNomenclature enregistrer(LigneNomenclature ligne) {
        try {
            return lignes.saveAndFlush(ligne);
        } catch (DataIntegrityViolationException e) {
            // Deux ajouts simultanés de la même pièce : la contrainte d'unicité refuse le second
            if (String.valueOf(e.getMessage()).toLowerCase().contains("uk_ligne_nomenclature_piece")) {
                throw MetierException.pieceDejaDansNomenclature(ligne.getPieceId());
            }
            throw e;
        }
    }

    private void tracer(LigneNomenclature ligne, ActionEquipement action, String utilisateurId) {
        historique.save(new HistoriqueEquipement(ligne, action, utilisateurId, Instant.now()));
    }
}
