package tn.univ.scolarite.soap.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Détail d'une matière dans le relevé : moyennes par type de note et note finale de la matière. */
@Data @NoArgsConstructor @AllArgsConstructor
@XmlAccessorType(XmlAccessType.FIELD)
public class MatiereNoteDto {
    private String intitule;
    private double coefficient;
    private String enseignant;
    private Double ds;        // absents (null) si aucune note de ce type
    private Double tp;
    private Double examen;
    private Double note;      // absente tant que la note d'examen manque
}
