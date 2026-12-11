package tn.univ.scolarite.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.univ.scolarite.model.Matiere;

public interface MatiereRepository extends JpaRepository<Matiere, Long> {
    boolean existsByIntituleIgnoreCase(String intitule);
    boolean existsByIntituleIgnoreCaseAndIdNot(String intitule, Long id);
    List<Matiere> findAllByOrderByIntituleAsc();
    List<Matiere> findByIdEnseignantOrderByIntituleAsc(Long idEnseignant);
}
