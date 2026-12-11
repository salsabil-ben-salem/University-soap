package tn.univ.scolarite;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import tn.univ.scolarite.model.*;
import tn.univ.scolarite.repository.*;

@SpringBootApplication
public class ScolariteApplication {
    public static void main(String[] args) { SpringApplication.run(ScolariteApplication.class, args); }

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    /** Données et comptes de démonstration, créés uniquement s'ils n'existent pas encore. */
    @Bean
    CommandLineRunner seed(EtudiantRepository e, MatiereRepository m, NoteRepository n, UtilisateurRepository u, PasswordEncoder enc) {
        return args -> {
            if (e.count() == 0) {
                Etudiant a = e.save(new Etudiant(null, "Ben Salah", "Amira", "LI2-A", "amira.bensalah@univ.tn"));
                Etudiant y = e.save(new Etudiant(null, "Trabelsi", "Youssef", "LI2-A", "youssef.trabelsi@univ.tn"));
                Etudiant s = e.save(new Etudiant(null, "Gharbi", "Salma", "LI2-B", "salma.gharbi@univ.tn"));
                Matiere ma = m.save(new Matiere(null, "Mathématiques", 3.0, "M. Karray", null));
                Matiere in = m.save(new Matiere(null, "Informatique", 2.0, "Mme Hamdi", null));
                Matiere an = m.save(new Matiere(null, "Anglais", 1.0, "Mme Jebali", null));
                Object[][] d = {{a, ma, 14, "examen"}, {a, in, 12, "examen"}, {a, an, 15, "DS"},
                                {y, ma, 17, "examen"}, {y, in, 16, "TP"}, {y, an, 15, "examen"},
                                {s, ma, 8, "examen"}, {s, in, 9, "DS"}, {s, an, 10, "TP"}};
                for (Object[] r : d)
                    n.save(new Note(null, ((Etudiant) r[0]).getId(), ((Matiere) r[1]).getId(), ((Integer) r[2]).doubleValue(), (String) r[3]));
            }
            if (u.count() == 0) {
                u.save(new Utilisateur(null, "admin@univ.tn", enc.encode("Admin@123"), Roles.ADMIN, "Administration", null));
                String[][] profs = {{"M. Karray", "karray@univ.tn"}, {"Mme Hamdi", "hamdi@univ.tn"}, {"Mme Jebali", "jebali@univ.tn"}};
                for (String[] p : profs) {
                    Utilisateur t = u.save(new Utilisateur(null, p[1], enc.encode("Prof@123"), Roles.ENSEIGNANT, p[0], null));
                    for (Matiere x : m.findAll())
                        if (t.getNom().equals(x.getEnseignant())) { x.setIdEnseignant(t.getId()); m.save(x); }
                }
                for (Etudiant s : e.findAll())
                    u.save(new Utilisateur(null, s.getEmail(), enc.encode(Roles.DEFAULT_STUDENT_PASSWORD), Roles.ETUDIANT,
                        s.getPrenom() + " " + s.getNom(), s.getId()));
            }
        };
    }
}
