package tn.univ.scolarite.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.univ.scolarite.model.Utilisateur;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {
    Optional<Utilisateur> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<Utilisateur> findByIdEtudiant(Long idEtudiant);
    void deleteByIdEtudiant(Long idEtudiant);
    List<Utilisateur> findByRoleOrderByNomAsc(String role);
}
