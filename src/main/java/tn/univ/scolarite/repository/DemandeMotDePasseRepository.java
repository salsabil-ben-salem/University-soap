package tn.univ.scolarite.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.univ.scolarite.model.DemandeMotDePasse;

public interface DemandeMotDePasseRepository extends JpaRepository<DemandeMotDePasse, Long> {
    boolean existsByEmailIgnoreCase(String email);
    List<DemandeMotDePasse> findAllByOrderByDateDemandeAsc();
}
