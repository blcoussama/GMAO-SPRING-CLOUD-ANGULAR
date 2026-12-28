package ma.gmao.achat.repository;

import ma.gmao.achat.entity.Fournisseur;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FournisseurRepository extends JpaRepository<Fournisseur, Long> {

    Page<Fournisseur> findByRaisonSocialeContainingIgnoreCase(String recherche, Pageable page);
}
