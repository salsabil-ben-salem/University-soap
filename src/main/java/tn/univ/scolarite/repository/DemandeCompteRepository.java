package tn.univ.scolarite.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.univ.scolarite.model.DemandeCompte;

public interface DemandeCompteRepository extends JpaRepository<DemandeCompte, Long> {
    boolean existsByEmailIgnoreCase(String email);
    void deleteByEmailIgnoreCase(String email);
    List<DemandeCompte> findAllByOrderByDateDemandeAsc();
}
