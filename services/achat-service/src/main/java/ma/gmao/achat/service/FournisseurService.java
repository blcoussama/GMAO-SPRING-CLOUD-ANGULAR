package ma.gmao.achat.service;

import ma.gmao.achat.dto.FournisseurDto;
import ma.gmao.achat.dto.FournisseurRequete;
import ma.gmao.achat.entity.Fournisseur;
import ma.gmao.achat.exception.MetierException;
import ma.gmao.achat.mapper.AchatMapper;
import ma.gmao.achat.repository.FournisseurRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FournisseurService {

    private final FournisseurRepository fournisseurs;

    public FournisseurService(FournisseurRepository fournisseurs) {
        this.fournisseurs = fournisseurs;
    }

    @Transactional(readOnly = true)
    public Page<FournisseurDto> lister(String recherche, Pageable page) {
        Pageable pageTriee = PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by("raisonSociale", "id"));
        return fournisseurs.findByRaisonSocialeContainingIgnoreCase(recherche.strip(), pageTriee)
                .map(AchatMapper::versDto);
    }

    @Transactional(readOnly = true)
    public FournisseurDto lire(Long id) {
        return AchatMapper.versDto(trouver(id));
    }

    @Transactional
    public FournisseurDto creer(FournisseurRequete requete) {
        return AchatMapper.versDto(fournisseurs.save(
                new Fournisseur(requete.raisonSociale(), requete.email(), requete.delaiMoyen())));
    }

    @Transactional
    public FournisseurDto modifier(Long id, FournisseurRequete requete) {
        Fournisseur fournisseur = trouver(id);
        fournisseur.modifier(requete.raisonSociale(), requete.email(), requete.delaiMoyen());
        return AchatMapper.versDto(fournisseur);
    }

    private Fournisseur trouver(Long id) {
        return fournisseurs.findById(id).orElseThrow(() -> MetierException.fournisseurIntrouvable(id));
    }
}
