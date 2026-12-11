package tn.univ.scolarite.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.univ.scolarite.exception.ApiException;
import tn.univ.scolarite.model.*;
import tn.univ.scolarite.repository.*;
import tn.univ.scolarite.service.Dto.*;
import tn.univ.scolarite.soap.dto.*;

/** Logique métier : validation, droits par rôle, calcul de la moyenne. Appelée par le service SOAP. */
@Service
@RequiredArgsConstructor
public class ScolariteService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Set<String> TYPES = Set.of("DS", "examen", "TP");

    private final EtudiantRepository etudiants;
    private final MatiereRepository matieres;
    private final NoteRepository notes;
    private final UtilisateurRepository users;
    private final PasswordEncoder encoder;
    private final DemandeMotDePasseRepository demandes;
    private final DemandeCompteRepository demandesCompte;

    private static boolean blank(String s) { return s == null || s.isBlank(); }
    private static double round(double v) { return Math.round(v * 100.0) / 100.0; }
    private static void requireRole(Utilisateur u, String... roles) {
        if (!Arrays.asList(roles).contains(u.getRole()))
            throw new ApiException(403, "Accès refusé : vous n'avez pas les droits nécessaires.");
    }

    // ---------- Étudiants ----------
    public List<Etudiant> listEtudiants(Utilisateur u) {
        requireRole(u, Roles.ADMIN, Roles.ENSEIGNANT);
        return etudiants.findAllByOrderByNomAscPrenomAsc();
    }

    public Etudiant getEtudiant(Long id) {
        if (id == null) throw new ApiException(400, "L'identifiant de l'étudiant est obligatoire.");
        return etudiants.findById(id).orElseThrow(() -> new ApiException(404, "Étudiant introuvable."));
    }

    public Etudiant getEtudiant(Utilisateur u, Long id) {
        requireRole(u, Roles.ADMIN, Roles.ENSEIGNANT);
        return getEtudiant(id);
    }

    private void checkEtudiant(EtudiantRequest r) {
        if (r == null || blank(r.nom()) || blank(r.prenom()) || blank(r.classe()) || blank(r.email()))
            throw new ApiException(400, "Les champs nom, prénom, classe et email sont obligatoires.");
        if (!EMAIL.matcher(r.email().trim()).matches()) throw new ApiException(400, "Le format de l'email est invalide.");
    }

    /** Crée l'étudiant ET son compte de connexion (mot de passe initial : Roles.DEFAULT_STUDENT_PASSWORD). */
    @Transactional
    public Etudiant createEtudiant(Utilisateur u, EtudiantRequest r) {
        requireRole(u, Roles.ADMIN);
        checkEtudiant(r);
        if (blank(r.motDePasse()) || r.motDePasse().length() < 6)
            throw new ApiException(400, "Le mot de passe est obligatoire (6 caractères minimum).");
        String email = r.email().trim();
        if (etudiants.existsByEmail(email) || users.existsByEmailIgnoreCase(email))
            throw new ApiException(409, "Cet email est déjà utilisé.");
        Etudiant e = etudiants.save(new Etudiant(null, r.nom().trim(), r.prenom().trim(), r.classe().trim(), email));
        users.save(new Utilisateur(null, email, encoder.encode(r.motDePasse()), Roles.ETUDIANT,
            e.getPrenom() + " " + e.getNom(), e.getId()));
        demandesCompte.deleteByEmailIgnoreCase(email);
        return e;
    }

    @Transactional
    public Etudiant updateEtudiant(Utilisateur u, Long id, EtudiantRequest r) {
        requireRole(u, Roles.ADMIN);
        Etudiant e = getEtudiant(id);
        checkEtudiant(r);
        if (!blank(r.motDePasse()) && r.motDePasse().length() < 6)
            throw new ApiException(400, "Le mot de passe doit contenir au moins 6 caractères.");
        String email = r.email().trim();
        if (etudiants.existsByEmailAndIdNot(email, id)
            || users.findByEmailIgnoreCase(email).filter(x -> !id.equals(x.getIdEtudiant())).isPresent())
            throw new ApiException(409, "Cet email est déjà utilisé.");
        e.setNom(r.nom().trim()); e.setPrenom(r.prenom().trim()); e.setClasse(r.classe().trim()); e.setEmail(email);
        etudiants.save(e);
        users.findByIdEtudiant(id).ifPresent(acc -> {
            acc.setEmail(email); acc.setNom(e.getPrenom() + " " + e.getNom());
            if (!blank(r.motDePasse())) acc.setMotDePasse(encoder.encode(r.motDePasse()));
            users.save(acc);
        });
        return e;
    }

    /** Supprime l'étudiant, ses notes et son compte. */
    @Transactional
    public void deleteEtudiant(Utilisateur u, Long id) {
        requireRole(u, Roles.ADMIN);
        getEtudiant(id);
        notes.deleteByIdEtudiant(id);
        users.deleteByIdEtudiant(id);
        etudiants.deleteById(id);
    }

    // ---------- Enseignants (comptes) ----------
    private EnseignantDto teacherView(Utilisateur t) { return new EnseignantDto(t.getId(), t.getNom(), t.getEmail()); }

    public List<EnseignantDto> listEnseignants(Utilisateur u) {
        requireRole(u, Roles.ADMIN);
        return users.findByRoleOrderByNomAsc(Roles.ENSEIGNANT).stream().map(this::teacherView).toList();
    }

    @Transactional
    public EnseignantDto createEnseignant(Utilisateur u, EnseignantRequest r) {
        requireRole(u, Roles.ADMIN);
        if (r == null || blank(r.nom()) || blank(r.email()) || blank(r.motDePasse()))
            throw new ApiException(400, "Le nom, l'email et le mot de passe sont obligatoires.");
        if (!EMAIL.matcher(r.email().trim()).matches()) throw new ApiException(400, "Le format de l'email est invalide.");
        if (r.motDePasse().length() < 6) throw new ApiException(400, "Le mot de passe doit contenir au moins 6 caractères.");
        if (users.existsByEmailIgnoreCase(r.email().trim())) throw new ApiException(409, "Cet email est déjà utilisé.");
        Utilisateur t = users.save(new Utilisateur(null, r.email().trim(), encoder.encode(r.motDePasse()),
            Roles.ENSEIGNANT, r.nom().trim(), null));
        demandesCompte.deleteByEmailIgnoreCase(t.getEmail());
        return teacherView(t);
    }

    private Utilisateur getEnseignant(Long id) {
        if (id == null) throw new ApiException(400, "L'identifiant de l'enseignant est obligatoire.");
        return users.findById(id).filter(x -> Roles.ENSEIGNANT.equals(x.getRole()))
            .orElseThrow(() -> new ApiException(404, "Enseignant introuvable."));
    }

    /** Mot de passe facultatif : vide = on garde l'ancien. Le nom est répercuté sur ses matières. */
    @Transactional
    public EnseignantDto updateEnseignant(Utilisateur u, Long id, EnseignantRequest r) {
        requireRole(u, Roles.ADMIN);
        Utilisateur t = getEnseignant(id);
        if (r == null || blank(r.nom()) || blank(r.email())) throw new ApiException(400, "Le nom et l'email sont obligatoires.");
        String email = r.email().trim();
        if (!EMAIL.matcher(email).matches()) throw new ApiException(400, "Le format de l'email est invalide.");
        if (!blank(r.motDePasse()) && r.motDePasse().length() < 6)
            throw new ApiException(400, "Le mot de passe doit contenir au moins 6 caractères.");
        if (users.findByEmailIgnoreCase(email).filter(x -> !x.getId().equals(id)).isPresent())
            throw new ApiException(409, "Cet email est déjà utilisé.");
        t.setNom(r.nom().trim()); t.setEmail(email);
        if (!blank(r.motDePasse())) t.setMotDePasse(encoder.encode(r.motDePasse()));
        users.save(t);
        for (Matiere m : matieres.findByIdEnseignantOrderByIntituleAsc(id)) { m.setEnseignant(t.getNom()); matieres.save(m); }
        return teacherView(t);
    }

    /** Supprime le compte ; ses matières restent, sans enseignant. */
    @Transactional
    public void deleteEnseignant(Utilisateur u, Long id) {
        requireRole(u, Roles.ADMIN);
        getEnseignant(id);
        for (Matiere m : matieres.findByIdEnseignantOrderByIntituleAsc(id)) { m.setIdEnseignant(null); m.setEnseignant(""); matieres.save(m); }
        users.deleteById(id);
    }

    // ---------- Matières ----------
    public List<Matiere> listMatieres(Utilisateur u) {
        requireRole(u, Roles.ADMIN, Roles.ENSEIGNANT);
        return Roles.ADMIN.equals(u.getRole()) ? matieres.findAllByOrderByIntituleAsc()
            : matieres.findByIdEnseignantOrderByIntituleAsc(u.getId());
    }

    private Matiere getMatiere(Long id) {
        if (id == null) throw new ApiException(400, "L'identifiant de la matière est obligatoire.");
        return matieres.findById(id).orElseThrow(() -> new ApiException(404, "Matière introuvable."));
    }

    private void fillMatiere(Matiere m, MatiereRequest r, Long selfId) {
        if (r == null || blank(r.intitule())) throw new ApiException(400, "L'intitulé est obligatoire.");
        if (r.coefficient() == null || r.coefficient().isNaN() || r.coefficient() <= 0)
            throw new ApiException(400, "Le coefficient doit être un nombre positif.");
        String titre = r.intitule().trim();
        boolean doublon = selfId == null ? matieres.existsByIntituleIgnoreCase(titre)
            : matieres.existsByIntituleIgnoreCaseAndIdNot(titre, selfId);
        if (doublon) throw new ApiException(409, "Cette matière existe déjà.");
        Utilisateur prof = null;
        if (r.idEnseignant() != null)
            prof = users.findById(r.idEnseignant()).filter(x -> Roles.ENSEIGNANT.equals(x.getRole()))
                .orElseThrow(() -> new ApiException(400, "Enseignant invalide."));
        m.setIntitule(titre); m.setCoefficient(r.coefficient());
        m.setEnseignant(prof == null ? "" : prof.getNom()); m.setIdEnseignant(prof == null ? null : prof.getId());
    }

    public Matiere createMatiere(Utilisateur u, MatiereRequest r) {
        requireRole(u, Roles.ADMIN);
        Matiere m = new Matiere();
        fillMatiere(m, r, null);
        return matieres.save(m);
    }

    public Matiere updateMatiere(Utilisateur u, Long id, MatiereRequest r) {
        requireRole(u, Roles.ADMIN);
        Matiere m = getMatiere(id);
        fillMatiere(m, r, id);
        return matieres.save(m);
    }

    /** Supprime la matière et les notes qui lui sont rattachées. */
    @Transactional
    public void deleteMatiere(Utilisateur u, Long id) {
        requireRole(u, Roles.ADMIN);
        getMatiere(id);
        notes.deleteByIdMatiere(id);
        matieres.deleteById(id);
    }

    // ---------- Notes ----------
    public NoteDto createNote(Utilisateur u, NoteRequest r) {
        requireRole(u, Roles.ADMIN, Roles.ENSEIGNANT);
        if (r == null || r.idEtudiant() == null || r.idMatiere() == null || r.valeur() == null || blank(r.type()))
            throw new ApiException(400, "Les champs idEtudiant, idMatiere, valeur et type sont obligatoires.");
        checkNote(r.valeur(), r.type());
        getEtudiant(r.idEtudiant());
        Matiere m = getMatiere(r.idMatiere());
        if (Roles.ENSEIGNANT.equals(u.getRole()) && !u.getId().equals(m.getIdEnseignant()))
            throw new ApiException(403, "Vous ne pouvez saisir des notes que pour vos propres matières.");
        Note n = notes.save(new Note(null, r.idEtudiant(), r.idMatiere(), r.valeur(), r.type()));
        return new NoteDto(n.getId(), n.getIdEtudiant(), n.getIdMatiere(), m.getIntitule(), n.getValeur(), n.getType());
    }

    /** Admin : toutes les notes. Enseignant : uniquement les notes de ses matières. */
    public List<NoteDto> notesOf(Utilisateur u, Long idEtudiant) {
        requireRole(u, Roles.ADMIN, Roles.ENSEIGNANT);
        getEtudiant(idEtudiant);
        Map<Long, Matiere> ms = matieres.findAll().stream().collect(Collectors.toMap(Matiere::getId, m -> m));
        boolean admin = Roles.ADMIN.equals(u.getRole());
        return notes.findByIdEtudiantOrderByIdAsc(idEtudiant).stream()
            .filter(n -> admin || u.getId().equals(ms.get(n.getIdMatiere()).getIdEnseignant()))
            .map(n -> new NoteDto(n.getId(), n.getIdEtudiant(), n.getIdMatiere(),
                ms.get(n.getIdMatiere()).getIntitule(), n.getValeur(), n.getType()))
            .sorted(Comparator.comparing(NoteDto::getMatiere))
            .toList();
    }

    // ---------- Notes : modification et suppression ----------
    private void checkNote(Double valeur, String type) {
        if (valeur == null || valeur.isNaN() || valeur < 0 || valeur > 20)
            throw new ApiException(400, "La note doit être comprise entre 0 et 20.");
        if (blank(type) || !TYPES.contains(type)) throw new ApiException(400, "Le type doit être DS, examen ou TP.");
    }

    /** Charge la note si l'utilisateur a le droit de la modifier (admin : toutes ; enseignant : ses matières). */
    private Note noteAccessible(Utilisateur u, Long id) {
        requireRole(u, Roles.ADMIN, Roles.ENSEIGNANT);
        if (id == null) throw new ApiException(400, "L'identifiant de la note est obligatoire.");
        Note n = notes.findById(id).orElseThrow(() -> new ApiException(404, "Note introuvable."));
        if (Roles.ENSEIGNANT.equals(u.getRole()) && !u.getId().equals(getMatiere(n.getIdMatiere()).getIdEnseignant()))
            throw new ApiException(403, "Vous ne pouvez modifier que les notes de vos propres matières.");
        return n;
    }

    public NoteDto updateNote(Utilisateur u, Long id, Double valeur, String type) {
        Note n = noteAccessible(u, id);
        checkNote(valeur, type);
        n.setValeur(valeur);
        n.setType(type);
        notes.save(n);
        return new NoteDto(n.getId(), n.getIdEtudiant(), n.getIdMatiere(), getMatiere(n.getIdMatiere()).getIntitule(), n.getValeur(), n.getType());
    }

    public void deleteNote(Utilisateur u, Long id) { notes.deleteById(noteAccessible(u, id).getId()); }

    // ---------- Mon compte (tous les rôles) ----------
    public CompteDto getCompte(Utilisateur u) {
        if (Roles.ETUDIANT.equals(u.getRole())) {
            Etudiant e = getEtudiant(u.getIdEtudiant());
            return new CompteDto(e.getNom(), e.getPrenom(), e.getClasse(), e.getEmail(), u.getRole());
        }
        return new CompteDto(u.getNom(), null, null, u.getEmail(), u.getRole());
    }

    /** Seuls l'email et le mot de passe sont modifiables ; le mot de passe actuel est exigé. */
    @Transactional
    public CompteDto updateCompte(Utilisateur u, String email, String actuel, String nouveau) {
        if (blank(email) || blank(actuel)) throw new ApiException(400, "L'email et le mot de passe actuel sont obligatoires.");
        if (!encoder.matches(actuel, u.getMotDePasse())) throw new ApiException(400, "Le mot de passe actuel est incorrect.");
        String mail = email.trim();
        if (!EMAIL.matcher(mail).matches()) throw new ApiException(400, "Le format de l'email est invalide.");
        if (!blank(nouveau) && nouveau.length() < 6)
            throw new ApiException(400, "Le nouveau mot de passe doit contenir au moins 6 caractères.");
        boolean pris = users.findByEmailIgnoreCase(mail).filter(x -> !x.getId().equals(u.getId())).isPresent()
            || (u.getIdEtudiant() != null && etudiants.existsByEmailAndIdNot(mail, u.getIdEtudiant()));
        if (pris) throw new ApiException(409, "Cet email est déjà utilisé.");
        u.setEmail(mail);
        if (!blank(nouveau)) u.setMotDePasse(encoder.encode(nouveau));
        users.save(u);
        if (u.getIdEtudiant() != null) { Etudiant e = getEtudiant(u.getIdEtudiant()); e.setEmail(mail); etudiants.save(e); }
        return getCompte(u);
    }

    // ---------- Demandes de création de compte ----------
    /** Public : un futur étudiant ou enseignant demande la création de son compte à l'administration. */
    public String demanderCreationCompte(String nom, String prenom, String classe, String email, String role) {
        if (blank(nom) || blank(prenom) || blank(email) || blank(role))
            throw new ApiException(400, "Le nom, le prénom, l'email et le rôle sont obligatoires.");
        if (!Roles.ETUDIANT.equals(role) && !Roles.ENSEIGNANT.equals(role))
            throw new ApiException(400, "Le rôle doit être ETUDIANT ou ENSEIGNANT.");
        if (Roles.ETUDIANT.equals(role) && blank(classe))
            throw new ApiException(400, "La classe est obligatoire pour un étudiant.");
        String mail = email.trim();
        if (!EMAIL.matcher(mail).matches()) throw new ApiException(400, "Le format de l'email est invalide.");
        if (users.existsByEmailIgnoreCase(mail) || etudiants.existsByEmail(mail))
            throw new ApiException(409, "Un compte existe déjà avec cette adresse email : utilisez « Mot de passe oublié » si besoin.");
        if (demandesCompte.existsByEmailIgnoreCase(mail))
            throw new ApiException(409, "Une demande est déjà en attente pour cette adresse email.");
        demandesCompte.save(new DemandeCompte(null, nom.trim(), prenom.trim(),
            Roles.ETUDIANT.equals(role) ? classe.trim() : "", mail, role, LocalDateTime.now()));
        return "Votre demande a été transmise à l'administration. Un administrateur créera votre compte et vous communiquera votre mot de passe.";
    }

    public List<DemandeCompteDto> listDemandesCompte(Utilisateur u) {
        requireRole(u, Roles.ADMIN);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        return demandesCompte.findAllByOrderByDateDemandeAsc().stream()
            .map(d -> new DemandeCompteDto(d.getId(), d.getNom(), d.getPrenom(), d.getClasse(), d.getEmail(),
                d.getRole(), d.getDateDemande().format(f))).toList();
    }

    public void supprimerDemandeCompte(Utilisateur u, Long id) {
        requireRole(u, Roles.ADMIN);
        if (id == null) throw new ApiException(400, "L'identifiant de la demande est obligatoire.");
        demandesCompte.delete(demandesCompte.findById(id).orElseThrow(() -> new ApiException(404, "Demande introuvable.")));
    }

    // ---------- Mot de passe oublié ----------
    private static final String ALPHABET = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    /** Réponse identique que le compte existe ou non (aucune fuite d'information). Les comptes admin sont ignorés. */
    public String demanderReinitialisation(String email) {
        if (blank(email)) throw new ApiException(400, "L'email est obligatoire.");
        users.findByEmailIgnoreCase(email.trim())
            .filter(x -> !Roles.ADMIN.equals(x.getRole()))
            .filter(x -> !demandes.existsByEmailIgnoreCase(x.getEmail()))
            .ifPresent(x -> demandes.save(new DemandeMotDePasse(null, x.getEmail(), x.getNom(), x.getRole(), LocalDateTime.now())));
        return "Si cette adresse correspond à un compte, la demande a été transmise à l'administration, qui vous communiquera un mot de passe temporaire.";
    }

    private DemandeMotDePasse getDemande(Long id) {
        if (id == null) throw new ApiException(400, "L'identifiant de la demande est obligatoire.");
        return demandes.findById(id).orElseThrow(() -> new ApiException(404, "Demande introuvable."));
    }

    public List<DemandeDto> listDemandes(Utilisateur u) {
        requireRole(u, Roles.ADMIN);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        return demandes.findAllByOrderByDateDemandeAsc().stream()
            .map(d -> new DemandeDto(d.getId(), d.getNom(), d.getEmail(), d.getRole(), d.getDateDemande().format(f))).toList();
    }

    /** Génère un mot de passe temporaire (affiché une seule fois à l'administrateur) et clôt la demande. */
    @Transactional
    public String reinitialiserMotDePasse(Utilisateur u, Long id) {
        requireRole(u, Roles.ADMIN);
        DemandeMotDePasse d = getDemande(id);
        Utilisateur cible = users.findByEmailIgnoreCase(d.getEmail())
            .orElseThrow(() -> new ApiException(404, "Le compte concerné n'existe plus : ignorez cette demande."));
        SecureRandom rnd = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(rnd.nextInt(ALPHABET.length())));
        cible.setMotDePasse(encoder.encode(sb.toString()));
        users.save(cible);
        demandes.delete(d);
        return sb.toString();
    }

    public void supprimerDemande(Utilisateur u, Long id) {
        requireRole(u, Roles.ADMIN);
        demandes.delete(getDemande(id));
    }

    // ---------- Moyenne, mention, statut ----------
    static String mention(double avg) {
        if (avg < 10) return null;
        if (avg >= 16) return "très bien";
        if (avg >= 14) return "bien";
        if (avg >= 12) return "assez bien";
        return "passable";
    }

    // Poids du contrôle continu (DS, TP) dans la note d'une matière ; l'examen compte pour le reste.
    private static final double CC_UN_TYPE = 0.30;     // DS seul ou TP seul : 30 % contrôle continu / 70 % examen
    private static final double CC_DEUX_TYPES = 0.40;  // DS et TP : 20 % + 20 % / 60 % examen

    private static Double moyenneType(List<Note> notes, String type) {
        OptionalDouble avg = notes.stream().filter(n -> type.equals(n.getType())).mapToDouble(Note::getValeur).average();
        return avg.isPresent() ? avg.getAsDouble() : null;
    }

    /** Note d'une matière. L'examen est obligatoire (sinon null). Sans contrôle continu, l'examen compte pour 100 %. */
    static Double noteMatiere(Double ds, Double tp, Double examen) {
        if (examen == null) return null;
        if (ds == null && tp == null) return examen;
        double cc, poidsCc;
        if (ds != null && tp != null) { cc = (ds + tp) / 2; poidsCc = CC_DEUX_TYPES; }
        else { cc = ds != null ? ds : tp; poidsCc = CC_UN_TYPE; }
        return poidsCc * cc + (1 - poidsCc) * examen;
    }

    /** Admin et enseignant : tout étudiant. Étudiant : uniquement sa propre moyenne. */
    public MoyenneDto moyenne(Utilisateur u, Long id) {
        if (Roles.ETUDIANT.equals(u.getRole())) {
            if (id == null || !id.equals(u.getIdEtudiant()))
                throw new ApiException(403, "Vous ne pouvez consulter que votre propre moyenne.");
        } else requireRole(u, Roles.ADMIN, Roles.ENSEIGNANT);
        getEtudiant(id);
        List<Note> list = notes.findByIdEtudiantOrderByIdAsc(id);
        if (list.isEmpty()) throw new ApiException(404, "Aucune note enregistrée : moyenne impossible.");
        Map<Long, List<Note>> parMatiere = list.stream().collect(
            Collectors.groupingBy(Note::getIdMatiere, LinkedHashMap::new, Collectors.toList()));
        double somme = 0, coefs = 0;
        boolean provisoire = false;
        List<MatiereNoteDto> detail = new ArrayList<>();
        for (Map.Entry<Long, List<Note>> e : parMatiere.entrySet()) {
            Matiere m = getMatiere(e.getKey());
            Double ds = moyenneType(e.getValue(), "DS"), tp = moyenneType(e.getValue(), "TP"), ex = moyenneType(e.getValue(), "examen");
            Double note = noteMatiere(ds, tp, ex);
            if (note == null) provisoire = true;                 // matière sans examen : en attente, hors moyenne
            else { somme += note * m.getCoefficient(); coefs += m.getCoefficient(); }
            detail.add(new MatiereNoteDto(m.getIntitule(), m.getCoefficient(), m.getEnseignant() == null ? "" : m.getEnseignant(),
                ds == null ? null : round(ds), tp == null ? null : round(tp), ex == null ? null : round(ex),
                note == null ? null : round(note)));
        }
        if (coefs == 0) throw new ApiException(404, "Aucune matière complète : la note d'examen est nécessaire pour calculer la moyenne.");
        double avg = round(somme / coefs);
        return new MoyenneDto(id, avg, mention(avg), avg >= 10 ? "admis" : "ajourné", provisoire, detail);
    }
}
