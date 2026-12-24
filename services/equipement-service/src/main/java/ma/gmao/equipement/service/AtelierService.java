package ma.gmao.equipement.service;

import java.util.List;

import ma.gmao.equipement.dto.AtelierDto;
import ma.gmao.equipement.mapper.EquipementMapper;
import ma.gmao.equipement.repository.AtelierRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AtelierService {

    private final AtelierRepository ateliers;

    public AtelierService(AtelierRepository ateliers) {
        this.ateliers = ateliers;
    }

    /** Tous les ateliers, regroupés par site. */
    @Transactional(readOnly = true)
    public List<AtelierDto> lister() {
        return ateliers.findAll(Sort.by("site", "nom")).stream()
                .map(EquipementMapper::versDto)
                .toList();
    }
}
