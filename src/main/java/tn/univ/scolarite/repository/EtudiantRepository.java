package tn.univ.scolarite.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.univ.scolarite.model.Etudiant;

public interface EtudiantRepository extends JpaRepository<Etudiant, Long> {
    boolean existsByEmail(String email);
    boolean existsByEmailAndIdNot(String email, Long id);
    List<Etudiant> findAllByOrderByNomAscPrenomAsc();
}
