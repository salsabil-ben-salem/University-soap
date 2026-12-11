# Portail universitaire — Service web SOAP (Spring Boot + CXF + PostgreSQL)

Mini-projet SOA et services web (Sujet 2). Service **SOAP 1.1** document/literal, base PostgreSQL, interface HTML/CSS/JS
qui appelle le service en SOAP (enveloppes XML).

## Prérequis
JDK 17+, Maven 3.9+ (ou les extensions VS Code « Extension Pack for Java » + « Spring Boot Extension Pack »), PostgreSQL.

## Lancer
1. Créer la base une fois : `& "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -c "CREATE DATABASE scolarite;"`
2. Mettre votre mot de passe PostgreSQL dans `src/main/resources/application.properties`.
3. `mvn spring-boot:run`
4. Ouvrir http://localhost:8080 (interface) — le contrat WSDL est sur http://localhost:8080/services/scolarite?wsdl

## Comptes de démonstration
| Rôle | Email | Mot de passe | Accès |
|---|---|---|---|
| Administrateur | admin@univ.tn | Admin@123 | tout |
| Enseignant | karray@univ.tn (Mathématiques) | Prof@123 | notes de ses matières + moyennes |
| Enseignant | hamdi@univ.tn, jebali@univ.tn | Prof@123 | idem |
| Étudiant | amira.bensalah@univ.tn | Etudiant123 | sa propre moyenne |
| Étudiant | youssef.trabelsi@univ.tn, salma.gharbi@univ.tn | Etudiant123 | idem |

## Le service SOAP
Adresse : `POST /services/scolarite` · espace de noms : `http://univ.tn/scolarite`.
`login` renvoie un jeton ; toutes les autres opérations le reçoivent dans le paramètre `token`.

| Opération | Paramètres (après `token`) | Rôles |
|---|---|---|
| login | email, motDePasse | tous |
| logout | — | connecté |
| listEtudiants / getEtudiant | — / id | admin, enseignant |
| createEtudiant / updateEtudiant | (id), nom, prenom, classe, email, motDePasse (facultatif à la modification) | admin |
| deleteEtudiant | id | admin |
| listMatieres | — (l'enseignant ne voit que les siennes) | admin, enseignant |
| createMatiere / updateMatiere | (id), intitule, coefficient, idEnseignant | admin |
| deleteMatiere | id | admin |
| listEnseignants / createEnseignant / updateEnseignant / deleteEnseignant | …, nom, email, motDePasse | admin |
| saisirNote | idEtudiant, idMatiere, valeur (0–20), type (DS, examen, TP) | admin, enseignant (ses matières) |
| listNotes | idEtudiant | admin, enseignant |
| getMoyenne | idEtudiant | admin, enseignant, étudiant (la sienne) |
| updateNote / deleteNote | id (, valeur, type) | admin, enseignant (ses matières) |
| getMonCompte / updateMonCompte | — / email, motDePasseActuel, nouveauMotDePasse | tous (email et mot de passe seulement) |
| demanderReinitialisation | email (sans jeton) | public |
| listDemandes / reinitialiserMotDePasse / supprimerDemande | — / id / id | admin |
| demanderCreationCompte | nom, prenom, classe, email, role (sans jeton) | public |
| listDemandesCompte / supprimerDemandeCompte | — / id | admin |

**Mot de passe oublié :** la personne saisit son email sur la page de connexion ; la demande apparaît dans l'onglet « Demandes » de l'admin, qui génère un mot de passe temporaire (affiché une fois). Les comptes admin ne passent pas par ce circuit.
**Créer un compte :** sur la page de connexion, « Créer un compte » explique qu'il faut passer par l'administration et envoie une demande, visible dans l'onglet « Demandes ». « Créer le compte » préremplit le formulaire ; à l'enregistrement, la demande disparaît.
**Calcul de la moyenne (méthode universitaire) :** note de matière = contrôle continu (DS, TP : 30 % s'il n'y a qu'un type, 40 % avec les deux) + examen (le reste) ; l'examen est obligatoire, sinon la matière est « en attente » et la moyenne est provisoire. Moyenne générale = Σ(note de matière × coefficient) ÷ Σ(coefficients), arrondie à 2 décimales ; admis à partir de 10 ; mentions : passable ≥ 10, assez bien ≥ 12, bien ≥ 14, très bien ≥ 16. Les poids sont les constantes `CC_UN_TYPE` et `CC_DEUX_TYPES` de `ScolariteService.java`.

Erreurs : **SOAP Fault** (`faultcode` Client ou Server, `faultstring` = message clair : champ invalide, non connecté, accès refusé, introuvable, doublon).

## Vérifier que tout fonctionne
1. Application démarrée → ouvrir `/services/scolarite?wsdl` : le contrat XML s'affiche.
2. Tests automatiques : `powershell -ExecutionPolicy Bypass -File .\tests\run-tests.ps1` (tous les tests doivent afficher PASS).
3. Tests manuels dans l'interface (voir les étapes données avec le projet) ou avec SoapUI / Postman et les fichiers `tests/*.xml`.

## Structure
`soap/` service SOAP et types · `service/` logique métier et droits · `repository/` + `model/` base de données ·
`config/SoapConfig.java` publication du service · `static/` interface (`soap-client.js` = client SOAP) · `tests/` tests SOAP.
