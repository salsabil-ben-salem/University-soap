package tn.univ.scolarite.soap;

import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;
import jakarta.xml.soap.SOAPConstants;
import jakarta.xml.soap.SOAPException;
import jakarta.xml.soap.SOAPFactory;
import jakarta.xml.soap.SOAPFault;
import jakarta.xml.ws.soap.SOAPFaultException;
import java.util.List;
import java.util.function.Supplier;
import javax.xml.namespace.QName;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tn.univ.scolarite.exception.ApiException;
import tn.univ.scolarite.model.Etudiant;
import tn.univ.scolarite.model.Matiere;
import tn.univ.scolarite.model.Utilisateur;
import tn.univ.scolarite.service.AuthService;
import tn.univ.scolarite.service.Dto.EnseignantRequest;
import tn.univ.scolarite.service.Dto.EtudiantRequest;
import tn.univ.scolarite.service.Dto.MatiereRequest;
import tn.univ.scolarite.service.Dto.NoteRequest;
import tn.univ.scolarite.service.ScolariteService;
import tn.univ.scolarite.soap.dto.CompteDto;
import tn.univ.scolarite.soap.dto.DemandeCompteDto;
import tn.univ.scolarite.soap.dto.DemandeDto;
import tn.univ.scolarite.soap.dto.EnseignantDto;
import tn.univ.scolarite.soap.dto.MoyenneDto;
import tn.univ.scolarite.soap.dto.NoteDto;
import tn.univ.scolarite.soap.dto.SessionDto;

/**
 * Service web SOAP 1.1 (document/literal). WSDL : /services/scolarite?wsdl
 * Toutes les opérations (sauf login) exigent le jeton obtenu par login, passé dans le paramètre "token".
 * Les erreurs sont renvoyées sous forme de SOAP Fault (faultcode Client/Server, faultstring = message clair).
 */
@Component
@RequiredArgsConstructor
@WebService(serviceName = "ScolariteService", portName = "ScolaritePort", targetNamespace = ScolariteSoapService.NS)
public class ScolariteSoapService {
    public static final String NS = "http://univ.tn/scolarite";

    private final ScolariteService service;
    private final AuthService auth;

    // ----- utilitaires -----
    private Utilisateur user(String token) {
        Utilisateur u = auth.find(token);
        if (u == null) throw new ApiException(401, "Connexion requise : veuillez vous reconnecter.");
        return u;
    }

    private <T> T run(Supplier<T> action) {
        try {
            return action.get();
        } catch (ApiException e) {
            throw fault(e);
        }
    }

    private SOAPFaultException fault(ApiException e) {
        try {
            QName code = new QName(SOAPConstants.URI_NS_SOAP_1_1_ENVELOPE, e.getStatus() < 500 ? "Client" : "Server");
            SOAPFault f = SOAPFactory.newInstance().createFault(e.getMessage(), code);
            return new SOAPFaultException(f);
        } catch (SOAPException ex) {
            throw new IllegalStateException(e.getMessage());
        }
    }

    // ----- authentification -----
    @WebMethod @WebResult(name = "session")
    public SessionDto login(@WebParam(name = "email") String email, @WebParam(name = "motDePasse") String motDePasse) {
        return run(() -> auth.login(email, motDePasse));
    }

    @WebMethod
    public void logout(@WebParam(name = "token") String token) {
        run(() -> { auth.logout(token); return null; });
    }

    // ----- étudiants -----
    @WebMethod @WebResult(name = "etudiant")
    public List<Etudiant> listEtudiants(@WebParam(name = "token") String token) {
        return run(() -> service.listEtudiants(user(token)));
    }

    @WebMethod @WebResult(name = "etudiant")
    public Etudiant getEtudiant(@WebParam(name = "token") String token, @WebParam(name = "id") Long id) {
        return run(() -> service.getEtudiant(user(token), id));
    }

    @WebMethod @WebResult(name = "etudiant")
    public Etudiant createEtudiant(@WebParam(name = "token") String token, @WebParam(name = "nom") String nom,
            @WebParam(name = "prenom") String prenom, @WebParam(name = "classe") String classe, @WebParam(name = "email") String email,
            @WebParam(name = "motDePasse") String motDePasse) {
        return run(() -> service.createEtudiant(user(token), new EtudiantRequest(nom, prenom, classe, email, motDePasse)));
    }

    @WebMethod @WebResult(name = "etudiant")
    public Etudiant updateEtudiant(@WebParam(name = "token") String token, @WebParam(name = "id") Long id,
            @WebParam(name = "nom") String nom, @WebParam(name = "prenom") String prenom,
            @WebParam(name = "classe") String classe, @WebParam(name = "email") String email,
            @WebParam(name = "motDePasse") String motDePasse) {
        return run(() -> service.updateEtudiant(user(token), id, new EtudiantRequest(nom, prenom, classe, email, motDePasse)));
    }

    @WebMethod
    public void deleteEtudiant(@WebParam(name = "token") String token, @WebParam(name = "id") Long id) {
        run(() -> { service.deleteEtudiant(user(token), id); return null; });
    }

    // ----- matières -----
    @WebMethod @WebResult(name = "matiere")
    public List<Matiere> listMatieres(@WebParam(name = "token") String token) {
        return run(() -> service.listMatieres(user(token)));
    }

    @WebMethod @WebResult(name = "matiere")
    public Matiere createMatiere(@WebParam(name = "token") String token, @WebParam(name = "intitule") String intitule,
            @WebParam(name = "coefficient") Double coefficient, @WebParam(name = "idEnseignant") Long idEnseignant) {
        return run(() -> service.createMatiere(user(token), new MatiereRequest(intitule, coefficient, idEnseignant)));
    }

    @WebMethod @WebResult(name = "matiere")
    public Matiere updateMatiere(@WebParam(name = "token") String token, @WebParam(name = "id") Long id,
            @WebParam(name = "intitule") String intitule, @WebParam(name = "coefficient") Double coefficient,
            @WebParam(name = "idEnseignant") Long idEnseignant) {
        return run(() -> service.updateMatiere(user(token), id, new MatiereRequest(intitule, coefficient, idEnseignant)));
    }

    @WebMethod
    public void deleteMatiere(@WebParam(name = "token") String token, @WebParam(name = "id") Long id) {
        run(() -> { service.deleteMatiere(user(token), id); return null; });
    }

    // ----- enseignants -----
    @WebMethod @WebResult(name = "enseignant")
    public List<EnseignantDto> listEnseignants(@WebParam(name = "token") String token) {
        return run(() -> service.listEnseignants(user(token)));
    }

    @WebMethod @WebResult(name = "enseignant")
    public EnseignantDto createEnseignant(@WebParam(name = "token") String token, @WebParam(name = "nom") String nom,
            @WebParam(name = "email") String email, @WebParam(name = "motDePasse") String motDePasse) {
        return run(() -> service.createEnseignant(user(token), new EnseignantRequest(nom, email, motDePasse)));
    }

    @WebMethod @WebResult(name = "enseignant")
    public EnseignantDto updateEnseignant(@WebParam(name = "token") String token, @WebParam(name = "id") Long id,
            @WebParam(name = "nom") String nom, @WebParam(name = "email") String email, @WebParam(name = "motDePasse") String motDePasse) {
        return run(() -> service.updateEnseignant(user(token), id, new EnseignantRequest(nom, email, motDePasse)));
    }

    @WebMethod
    public void deleteEnseignant(@WebParam(name = "token") String token, @WebParam(name = "id") Long id) {
        run(() -> { service.deleteEnseignant(user(token), id); return null; });
    }

    // ----- notes et moyennes -----
    @WebMethod @WebResult(name = "note")
    public NoteDto saisirNote(@WebParam(name = "token") String token, @WebParam(name = "idEtudiant") Long idEtudiant,
            @WebParam(name = "idMatiere") Long idMatiere, @WebParam(name = "valeur") Double valeur, @WebParam(name = "type") String type) {
        return run(() -> service.createNote(user(token), new NoteRequest(idEtudiant, idMatiere, valeur, type)));
    }

    @WebMethod @WebResult(name = "note")
    public List<NoteDto> listNotes(@WebParam(name = "token") String token, @WebParam(name = "idEtudiant") Long idEtudiant) {
        return run(() -> service.notesOf(user(token), idEtudiant));
    }

    @WebMethod @WebResult(name = "releve")
    public MoyenneDto getMoyenne(@WebParam(name = "token") String token, @WebParam(name = "idEtudiant") Long idEtudiant) {
        return run(() -> service.moyenne(user(token), idEtudiant));
    }

    // ----- notes : modification et suppression -----
    @WebMethod @WebResult(name = "note")
    public NoteDto updateNote(@WebParam(name = "token") String token, @WebParam(name = "id") Long id,
            @WebParam(name = "valeur") Double valeur, @WebParam(name = "type") String type) {
        return run(() -> service.updateNote(user(token), id, valeur, type));
    }

    @WebMethod
    public void deleteNote(@WebParam(name = "token") String token, @WebParam(name = "id") Long id) {
        run(() -> { service.deleteNote(user(token), id); return null; });
    }

    // ----- mon compte (tous les rôles) -----
    @WebMethod @WebResult(name = "compte")
    public CompteDto getMonCompte(@WebParam(name = "token") String token) {
        return run(() -> service.getCompte(user(token)));
    }

    @WebMethod @WebResult(name = "compte")
    public CompteDto updateMonCompte(@WebParam(name = "token") String token, @WebParam(name = "email") String email,
            @WebParam(name = "motDePasseActuel") String motDePasseActuel, @WebParam(name = "nouveauMotDePasse") String nouveauMotDePasse) {
        return run(() -> service.updateCompte(user(token), email, motDePasseActuel, nouveauMotDePasse));
    }

    // ----- mot de passe oublié -----
    @WebMethod @WebResult(name = "message")
    public String demanderReinitialisation(@WebParam(name = "email") String email) {
        return run(() -> service.demanderReinitialisation(email));
    }

    @WebMethod @WebResult(name = "demande")
    public List<DemandeDto> listDemandes(@WebParam(name = "token") String token) {
        return run(() -> service.listDemandes(user(token)));
    }

    @WebMethod @WebResult(name = "motDePasseTemporaire")
    public String reinitialiserMotDePasse(@WebParam(name = "token") String token, @WebParam(name = "id") Long id) {
        return run(() -> service.reinitialiserMotDePasse(user(token), id));
    }

    @WebMethod
    public void supprimerDemande(@WebParam(name = "token") String token, @WebParam(name = "id") Long id) {
        run(() -> { service.supprimerDemande(user(token), id); return null; });
    }

    // ----- demandes de création de compte -----
    @WebMethod @WebResult(name = "message")
    public String demanderCreationCompte(@WebParam(name = "nom") String nom, @WebParam(name = "prenom") String prenom,
            @WebParam(name = "classe") String classe, @WebParam(name = "email") String email, @WebParam(name = "role") String role) {
        return run(() -> service.demanderCreationCompte(nom, prenom, classe, email, role));
    }

    @WebMethod @WebResult(name = "demandeCompte")
    public List<DemandeCompteDto> listDemandesCompte(@WebParam(name = "token") String token) {
        return run(() -> service.listDemandesCompte(user(token)));
    }

    @WebMethod
    public void supprimerDemandeCompte(@WebParam(name = "token") String token, @WebParam(name = "id") Long id) {
        run(() -> { service.supprimerDemandeCompte(user(token), id); return null; });
    }
}
