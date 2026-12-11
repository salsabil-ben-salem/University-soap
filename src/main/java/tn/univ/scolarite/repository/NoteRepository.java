package tn.univ.scolarite.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.univ.scolarite.model.Note;

public interface NoteRepository extends JpaRepository<Note, Long> {
    List<Note> findByIdEtudiantOrderByIdAsc(Long idEtudiant);
    void deleteByIdEtudiant(Long idEtudiant);
    void deleteByIdMatiere(Long idMatiere);
}
