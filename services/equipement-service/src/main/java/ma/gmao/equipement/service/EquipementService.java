package ma.gmao.equipement.service;

import java.time.Instant;

import ma.gmao.equipement.dto.EquipementDto;
import ma.gmao.equipement.dto.EquipementRequete;
import ma.gmao.equipement.entity.ActionEquipement;
import ma.gmao.equipement.entity.Atelier;
import ma.gmao.equipement.entity.Equipement;
import ma.gmao.equipement.entity.HistoriqueEquipement;
import ma.gmao.equipement.entity.StatutEquipement;
import ma.gmao.equipement.exception.MetierException;
import ma.gmao.equipement.mapper.EquipementMapper;
import ma.gmao.equipement.repository.AtelierRepository;
import ma.gmao.equipement.repository.EquipementRepository;
import ma.gmao.equipement.repository.FiltresEquipement;
import ma.gmao.equipement.repository.HistoriqueEquipementRepository;
import ma.gmao.equipement.repository.OtOuvertRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gestion des équipements et de leur criticité ; chaque action est tracée (qui, quand). */
@Service
public class EquipementService {

    private final EquipementRepository equipements;
    private final AtelierRepository ateliers;
    private final HistoriqueEquipementRepository historique;
    private final OtOuvertRepository ots;

    public EquipementService(EquipementRepository equipements, AtelierRepository ateliers,
                             HistoriqueEquipementRepository historique, OtOuvertRepository ots) {
        this.equipements = equipements;
        this.ateliers = ateliers;
        this.historique = historique;
        this.ots = ots;
    }

    /** Page d'équipements triée par code : l'ordre reste le même d'une page à l'autre. */
    @Transactional(readOnly = true)
    public Page<EquipementDto> lister(StatutEquipement statut, Long atelierId, Integer criticite, String recherche,
                                      Pageable page) {
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(), Sort.by("code"));
        return equipements.findAll(FiltresEquipement.avec(statut, atelierId, criticite, recherche), pageTriee)
                .map(EquipementMapper::versDto);
    }

    @Transactional(readOnly = true)
    public EquipementDto lire(Long id) {
        return EquipementMapper.versDto(trouver(id));
    }

    @Transactional
    public EquipementDto creer(EquipementRequete requete, String utilisateurId) {
        if (equipements.existsByCode(requete.code())) {
            throw MetierException.codeDejaUtilise(requete.code());
        }
        Equipement equipement = new Equipement(requete.code(), requete.designation(),
                trouverAtelier(requete.atelierId()), requete.fabricant(), requete.dateMiseEnService(),
                requete.criticite());
        return enregistrer(equipement, ActionEquipement.CREATION, utilisateurId);
    }

    /** Le statut n'est pas modifiable ici ; une nouvelle criticité compte au calcul mensuel suivant. */
    @Transactional
    public EquipementDto modifier(Long id, EquipementRequete requete, String utilisateurId) {
        Equipement equipement = trouver(id);
        if (equipements.existsByCodeAndIdNot(requete.code(), id)) {
            throw MetierException.codeDejaUtilise(requete.code());
        }
        equipement.modifier(requete.code(), requete.designation(), trouverAtelier(requete.atelierId()),
                requete.fabricant(), requete.dateMiseEnService(), requete.criticite());
        return enregistrer(equipement, ActionEquipement.MODIFICATION, utilisateurId);
    }

    @Transactional
    public EquipementDto archiver(Long id, String utilisateurId) {
        Equipement equipement = trouver(id);
        if (equipement.estArchive()) {
            throw MetierException.equipementDejaArchive();
        }
        if (ots.existsByEquipementId(id)) {
            throw MetierException.otEnCours();
        }
        equipement.archiver();
        return enregistrer(equipement, ActionEquipement.ARCHIVAGE, utilisateurId);
    }

    private Equipement trouver(Long id) {
        return equipements.findById(id).orElseThrow(() -> MetierException.equipementIntrouvable(id));
    }

    private Atelier trouverAtelier(Long id) {
        return ateliers.findById(id).orElseThrow(() -> MetierException.atelierIntrouvable(id));
    }

    /** Enregistre l'équipement et sa trace dans la même transaction. */
    private EquipementDto enregistrer(Equipement equipement, ActionEquipement action, String utilisateurId) {
        Equipement enregistre;
        try {
            enregistre = equipements.saveAndFlush(equipement);
        } catch (DataIntegrityViolationException e) {
            // Deux demandes simultanées avec le même code : la contrainte d'unicité refuse la seconde
            if (String.valueOf(e.getMessage()).toLowerCase().contains("uk_equipement_code")) {
                throw MetierException.codeDejaUtilise(equipement.getCode());
            }
            throw e;
        }
        historique.save(new HistoriqueEquipement(enregistre, action, utilisateurId, Instant.now()));
        return EquipementMapper.versDto(enregistre);
    }
}
