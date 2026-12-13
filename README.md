# 🎓 Portail universitaire — Service web SOAP

![Java](https://img.shields.io/badge/Java-17%2B-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F)
![Apache CXF](https://img.shields.io/badge/Apache%20CXF-SOAP%201.1-blue)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-database-336791)

Mini-projet **SOA et services web** (Sujet 2 : *Gestion d'étudiants et de notes*).

Un service web **SOAP 1.1** (document/literal) publié avec Apache CXF, une base **PostgreSQL**, et une interface **HTML / CSS / JavaScript** qui appelle le service en envoyant de vraies enveloppes XML SOAP.

---

## 📑 Sommaire

- [Fonctionnalités](#-fonctionnalités)
- [Architecture](#-architecture)
- [Prérequis](#-prérequis)
- [Installation et lancement](#-installation-et-lancement)
- [Comptes de démonstration](#-comptes-de-démonstration)
- [Le service SOAP](#-le-service-soap)
- [Calcul de la moyenne](#-calcul-de-la-moyenne)
- [Tests](#-tests)
- [Structure du projet](#-structure-du-projet)

---

## ✨ Fonctionnalités

- Gestion des **étudiants**, **enseignants** et **matières** (CRUD complet)
- Saisie des **notes** (DS, TP, examen) et calcul automatique des **moyennes** avec mentions
- **Authentification par jeton** et gestion des droits par rôle (administrateur, enseignant, étudiant)
- Demandes de **réinitialisation de mot de passe** et de **création de compte**, traitées par l'administrateur
- Gestion de son propre compte (email, mot de passe)
- Erreurs renvoyées sous forme de **SOAP Fault** avec un message clair

## 🏗️ Architecture

```mermaid
flowchart LR
    UI["Interface web<br/>HTML / CSS / JS"] -- "SOAP (XML)" --> WS["Service SOAP<br/>Apache CXF"]
    WS --> SRV["Logique métier<br/>et droits"]
    SRV --> REPO["Spring Data JPA"]
    REPO --> DB[("PostgreSQL<br/>scolarite")]
```

## 🧰 Prérequis

- **JDK 17+**
- **Maven 3.9+** (ou les extensions VS Code *Extension Pack for Java* et *Spring Boot Extension Pack*)
- **PostgreSQL**

## 🚀 Installation et lancement

**1. Créer la base de données** (une seule fois) :

```powershell
& "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -c "CREATE DATABASE scolarite;"
```

**2. Configurer le mot de passe PostgreSQL** dans `src/main/resources/application.properties` :

```properties
spring.datasource.password=VOTRE_MOT_DE_PASSE
```

> Alternative : définir la variable d'environnement `SPRING_DATASOURCE_PASSWORD`.

**3. Lancer l'application** :

```bash
mvn spring-boot:run
```

Sous VS Code, il suffit d'ouvrir `ScolariteApplication.java` et de cliquer sur **Run**.

**4. Ouvrir l'application** :

| Ressource | URL |
|---|---|
| Interface web | http://localhost:8080 |
| Contrat WSDL | http://localhost:8080/services/scolarite?wsdl |
| Endpoint SOAP (POST) | http://localhost:8080/services/scolarite |

Les tables sont créées automatiquement au premier démarrage, avec des données de démonstration.

## 🔑 Comptes de démonstration

| Rôle | Email | Mot de passe | Accès |
|---|---|---|---|
| Administrateur | `admin@univ.tn` | `Admin@123` | tout |
| Enseignant | `karray@univ.tn` (Mathématiques) | `Prof@123` | notes de ses matières + moyennes |
| Enseignant | `hamdi@univ.tn`, `jebali@univ.tn` | `Prof@123` | idem |
| Étudiant | `amira.bensalah@univ.tn` | `Etudiant123` | sa propre moyenne |
| Étudiant | `youssef.trabelsi@univ.tn`, `salma.gharbi@univ.tn` | `Etudiant123` | idem |

## 📡 Le service SOAP

- **Adresse** : `POST /services/scolarite`
- **Espace de noms** : `http://univ.tn/scolarite`
- `login` renvoie un **jeton** ; toutes les autres opérations le reçoivent dans le paramètre `token`.

### Exemple de requête

```xml
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                  xmlns:sc="http://univ.tn/scolarite">
  <soapenv:Body>
    <sc:login>
      <email>admin@univ.tn</email>
      <motDePasse>Admin@123</motDePasse>
    </sc:login>
  </soapenv:Body>
</soapenv:Envelope>
```

### Opérations

| Opération | Paramètres (après `token`) | Rôles |
|---|---|---|
| `login` | email, motDePasse | tous |
| `logout` | — | connecté |
| `listEtudiants` / `getEtudiant` | — / id | admin, enseignant |
| `createEtudiant` / `updateEtudiant` | (id), nom, prenom, classe, email, motDePasse (facultatif à la modification) | admin |
| `deleteEtudiant` | id | admin |
| `listMatieres` | — (l'enseignant ne voit que les siennes) | admin, enseignant |
| `createMatiere` / `updateMatiere` | (id), intitule, coefficient, idEnseignant | admin |
| `deleteMatiere` | id | admin |
| `listEnseignants` / `createEnseignant` / `updateEnseignant` / `deleteEnseignant` | …, nom, email, motDePasse | admin |
| `saisirNote` | idEtudiant, idMatiere, valeur (0–20), type (DS, examen, TP) | admin, enseignant (ses matières) |
| `listNotes` | idEtudiant | admin, enseignant |
| `getMoyenne` | idEtudiant | admin, enseignant, étudiant (la sienne) |
| `updateNote` / `deleteNote` | id (, valeur, type) | admin, enseignant (ses matières) |
| `getMonCompte` / `updateMonCompte` | — / email, motDePasseActuel, nouveauMotDePasse | tous (email et mot de passe seulement) |
| `demanderReinitialisation` | email *(sans jeton)* | public |
| `listDemandes` / `reinitialiserMotDePasse` / `supprimerDemande` | — / id / id | admin |
| `demanderCreationCompte` | nom, prenom, classe, email, role *(sans jeton)* | public |
| `listDemandesCompte` / `supprimerDemandeCompte` | — / id | admin |

### Demandes de compte et de mot de passe

- **Mot de passe oublié** : la personne saisit son email sur la page de connexion. La demande apparaît dans l'onglet **Demandes** de l'administrateur, qui génère un mot de passe temporaire (affiché une seule fois). Les comptes administrateur ne passent pas par ce circuit.
- **Créer un compte** : la page de connexion explique qu'il faut passer par l'administration et envoie une demande, visible dans l'onglet **Demandes**. Le bouton « Créer le compte » préremplit le formulaire ; à l'enregistrement, la demande disparaît.

### Erreurs

Les erreurs sont renvoyées en **SOAP Fault** (`faultcode` Client ou Server, `faultstring` = message clair : champ invalide, non connecté, accès refusé, introuvable, doublon).

## 🧮 Calcul de la moyenne

Méthode universitaire :

- **Note de matière** = contrôle continu (DS, TP) + examen
  - contrôle continu : **30 %** s'il n'y a qu'un seul type, **40 %** avec les deux
  - examen : le reste
  - l'examen est **obligatoire**, sinon la matière est « en attente » et la moyenne est provisoire
- **Moyenne générale** = Σ(note de matière × coefficient) ÷ Σ(coefficients), arrondie à 2 décimales
- **Admis** à partir de 10

| Mention | Moyenne |
|---|---|
| Passable | ≥ 10 |
| Assez bien | ≥ 12 |
| Bien | ≥ 14 |
| Très bien | ≥ 16 |

Les poids sont les constantes `CC_UN_TYPE` et `CC_DEUX_TYPES` de `ScolariteService.java`.

## ✅ Tests

Application démarrée :

1. Ouvrir `/services/scolarite?wsdl` : le contrat XML s'affiche.
2. Lancer les tests automatiques (tous doivent afficher **PASS**) :
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\tests\run-tests.ps1
   ```
3. Tests manuels : via l'interface, ou avec **SoapUI / Postman** et les fichiers `tests/*.xml`.

## 📁 Structure du projet

```
University-soap/
├── database/                  script SQL de la base
├── src/main/java/tn/univ/scolarite/
│   ├── soap/                  service SOAP et types (DTO)
│   ├── service/               logique métier et droits
│   ├── repository/            accès aux données (Spring Data JPA)
│   ├── model/                 entités de la base
│   ├── exception/             gestion des erreurs
│   └── config/SoapConfig.java publication du service
├── src/main/resources/
│   ├── application.properties configuration
│   └── static/                interface web (soap-client.js = client SOAP)
├── tests/                     tests SOAP (XML + script PowerShell)
└── pom.xml
```
