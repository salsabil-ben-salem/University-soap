# Tests automatiques du service SOAP.
# Usage (application demarree) :  powershell -ExecutionPolicy Bypass -File .\tests\run-tests.ps1
param([string]$Base = "http://localhost:8080")

Add-Type -AssemblyName System.Net.Http
$http = New-Object System.Net.Http.HttpClient
$url = "$Base/services/scolarite"
$script:pass = 0
$script:fail = 0

function Soap([string]$op, $params) {
    $inner = ""
    if ($params) { foreach ($k in $params.Keys) { $inner += "<$k>" + [System.Security.SecurityElement]::Escape([string]$params[$k]) + "</$k>" } }
    $xml = '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:sc="http://univ.tn/scolarite"><soapenv:Body><sc:' + $op + '>' + $inner + '</sc:' + $op + '></soapenv:Body></soapenv:Envelope>'
    $content = New-Object System.Net.Http.StringContent($xml, [System.Text.Encoding]::UTF8, "text/xml")
    $res = $http.PostAsync($url, $content).Result
    $doc = New-Object System.Xml.XmlDocument
    $doc.LoadXml($res.Content.ReadAsStringAsync().Result)
    $f = $doc.SelectSingleNode("//*[local-name()='faultstring']")
    $code = $doc.SelectSingleNode("//*[local-name()='detail']/*[local-name()='code']")
    [pscustomobject]@{ Fault = ($f -ne $null); Message = $(if ($f) { $f.InnerText } else { "" }); Code = $(if ($code) { $code.InnerText } else { "" }); Doc = $doc }
}
function Val($r, [string]$name) { $n = $r.Doc.SelectSingleNode("//*[local-name()='$name']"); if ($n) { $n.InnerText } }
function Items($r, [string]$tag) {
    foreach ($n in $r.Doc.SelectNodes("//*[local-name()='$tag']")) {
        $h = @{}
        foreach ($c in $n.ChildNodes) { $h[$c.LocalName] = $c.InnerText }
        $h
    }
}
function Check([string]$name, [bool]$ok, [string]$detail = "") {
    if ($ok) { Write-Host "  PASS  $name" -ForegroundColor Green; $script:pass++ }
    else { Write-Host "  FAIL  $name   $detail" -ForegroundColor Red; $script:fail++ }
}
function Login([string]$email, [string]$pwd) { Soap "login" ([ordered]@{ email = $email; motDePasse = $pwd }) }
function Num([string]$s) { [double]::Parse($s, [System.Globalization.CultureInfo]::InvariantCulture) }

Write-Host "`n== 1. Contrat WSDL"
$wsdl = $http.GetStringAsync("$url`?wsdl").Result
Check "Le WSDL est disponible" ($wsdl -like "*definitions*" -and $wsdl -like "*saisirNote*")

Write-Host "`n== 2. Connexion"
$r = Login "admin@univ.tn" "Admin@123"
Check "Admin : connexion reussie" ((-not $r.Fault) -and (Val $r "role") -eq "ADMIN") $r.Message
$admin = Val $r "token"
$r = Login "admin@univ.tn" "mauvais"
Check "Mauvais mot de passe refuse (401)" ($r.Fault -and $r.Message -like "*incorrect*")
$r = Soap "listEtudiants" ([ordered]@{ token = "faux-jeton" })
Check "Jeton invalide refuse (401)" ($r.Fault -and $r.Message -like "*Connexion requise*")

Write-Host "`n== 3. Donnees de base (admin)"
$r = Soap "listEtudiants" ([ordered]@{ token = $admin })
$etus = @(Items $r "etudiant")
Check "Liste des etudiants (au moins 3)" ($etus.Count -ge 3)
$amira = ($etus | Where-Object { $_.email -eq "amira.bensalah@univ.tn" }).id
$autre = ($etus | Where-Object { $_.id -ne $amira } | Select-Object -First 1).id
$r = Soap "listMatieres" ([ordered]@{ token = $admin })
$mats = @(Items $r "matiere")
$math = ($mats | Where-Object { $_.intitule -like "Math*" }).id
$info = ($mats | Where-Object { $_.intitule -like "Info*" }).id
Check "Liste des matieres (au moins 3)" ($mats.Count -ge 3)

Write-Host "`n== 4. Validation des etudiants (T05, T06, T07)"
$stamp = Get-Date -Format "HHmmssfff"
$r = Soap "createEtudiant" ([ordered]@{ token = $admin; nom = "Test"; prenom = "Soap"; classe = "T1"; email = "abc"; motDePasse = "Test1234" })
Check "T05 Email invalide refuse (400)" ($r.Fault -and $r.Message -like "*invalide*") $r.Message
$r = Soap "createEtudiant" ([ordered]@{ token = $admin; nom = "Test"; prenom = "Soap"; classe = "T1"; email = "amira.bensalah@univ.tn"; motDePasse = "Test1234" })
Check "T06 Doublon d'email refuse (409)" ($r.Fault -and $r.Message -like "*utilis*") $r.Message
$r = Soap "createEtudiant" ([ordered]@{ token = $admin; prenom = "Soap"; classe = "T1"; email = "x$stamp@univ.tn"; motDePasse = "Test1234" })
Check "T07 Champ obligatoire manquant refuse (400)" ($r.Fault -and $r.Message -like "*obligatoires*") $r.Message

Write-Host "`n== 5. Notes et moyennes (T01 a T04, T08 a T10)"
function NewStudent([string]$tag) {
    $x = Soap "createEtudiant" ([ordered]@{ token = $admin; nom = "Test$tag"; prenom = "Soap"; classe = "T1"; email = "$tag$stamp@univ.tn"; motDePasse = "Test1234" })
    Val $x "id"
}
$sA = NewStudent "a"; $sB = NewStudent "b"; $sC = NewStudent "c"
Check "Etudiants de test crees" ($sA -and $sB -and $sC)

$r = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sA; idMatiere = $math; valeur = "14"; type = "examen" })
Check "T01 Note 14 acceptee" (-not $r.Fault) $r.Message
$r = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sA; idMatiere = $math; valeur = "21"; type = "examen" })
Check "T02 Note 21 refusee (400)" ($r.Fault -and $r.Message -like "*entre 0 et 20*") $r.Message
$r = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sA; idMatiere = $math; valeur = "-1"; type = "examen" })
Check "T03 Note -1 refusee (400)" ($r.Fault -and $r.Message -like "*entre 0 et 20*") $r.Message
$r = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = "999999"; idMatiere = $math; valeur = "10"; type = "TP" })
Check "T04 Etudiant inexistant refuse (404)" ($r.Fault -and $r.Message -like "*introuvable*") $r.Message
$r = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sA; idMatiere = $math; valeur = "10"; type = "oral" })
Check "Type de note inconnu refuse (400)" ($r.Fault -and $r.Message -like "*DS*") $r.Message

# T08 : Math coef 3 = 14 ; Info coef 2 = 12  ->  13.2 / assez bien / admis (coefficients de la base de demo : 3 et 2)
$null = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sA; idMatiere = $info; valeur = "12"; type = "examen" })
$r = Soap "getMoyenne" ([ordered]@{ token = $admin; idEtudiant = $sA })
Check "T08 Moyenne 13.2, assez bien, admis" ((Num (Val $r "moyenne")) -eq 13.2 -and (Val $r "mention") -eq "assez bien" -and (Val $r "statut") -eq "admis") "obtenu : $(Val $r 'moyenne') / $(Val $r 'mention') / $(Val $r 'statut')"

$null = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sB; idMatiere = $math; valeur = "16.5"; type = "examen" })
$null = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sB; idMatiere = $info; valeur = "16.5"; type = "examen" })
$r = Soap "getMoyenne" ([ordered]@{ token = $admin; idEtudiant = $sB })
Check "T09 Moyenne 16.5 -> tres bien, admis" ((Num (Val $r "moyenne")) -eq 16.5 -and (Val $r "mention") -like "tr?s bien" -and (Val $r "statut") -eq "admis") "obtenu : $(Val $r 'moyenne') / $(Val $r 'mention')"

$null = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sC; idMatiere = $math; valeur = "8"; type = "examen" })
$null = Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $sC; idMatiere = $info; valeur = "8"; type = "examen" })
$r = Soap "getMoyenne" ([ordered]@{ token = $admin; idEtudiant = $sC })
Check "T10 Moyenne 8 -> ajourne" ((Num (Val $r "moyenne")) -eq 8 -and (Val $r "statut") -like "ajourn*") "obtenu : $(Val $r 'moyenne') / $(Val $r 'statut')"

$r = Soap "listNotes" ([ordered]@{ token = $admin; idEtudiant = $sA })
Check "Consultation des notes de l'etudiant (2 notes)" (@(Items $r "note").Count -eq 2)

Write-Host "`n== 6. Droits de l'enseignant (karray = Mathematiques)"
$r = Login "karray@univ.tn" "Prof@123"
Check "Enseignant : connexion reussie" ((-not $r.Fault) -and (Val $r "role") -eq "ENSEIGNANT") $r.Message
$prof = Val $r "token"
$r = Soap "listMatieres" ([ordered]@{ token = $prof })
$pm = @(Items $r "matiere")
Check "Ne voit que sa matiere" ($pm.Count -eq 1 -and $pm[0].intitule -like "Math*")
$r = Soap "saisirNote" ([ordered]@{ token = $prof; idEtudiant = $sA; idMatiere = $math; valeur = "15"; type = "TP" })
Check "Peut saisir une note dans sa matiere" (-not $r.Fault) $r.Message
$r = Soap "saisirNote" ([ordered]@{ token = $prof; idEtudiant = $sA; idMatiere = $info; valeur = "15"; type = "TP" })
Check "Ne peut pas noter la matiere d'un collegue (403)" ($r.Fault -and $r.Message -like "*propres mati*") $r.Message
$r = Soap "createEtudiant" ([ordered]@{ token = $prof; nom = "N"; prenom = "N"; classe = "N"; email = "n$stamp@univ.tn"; motDePasse = "Test1234" })
Check "Ne peut pas creer un etudiant (403)" ($r.Fault -and $r.Message -like "*refus*") $r.Message
$r = Soap "getMoyenne" ([ordered]@{ token = $prof; idEtudiant = $sA })
Check "Peut consulter une moyenne" (-not $r.Fault) $r.Message

Write-Host "`n== 7. Droits de l'etudiant (Amira)"
$r = Login "amira.bensalah@univ.tn" "Etudiant123"
Check "Etudiant : connexion reussie" ((-not $r.Fault) -and (Val $r "role") -eq "ETUDIANT") $r.Message
$stu = Val $r "token"
$r = Soap "getMoyenne" ([ordered]@{ token = $stu; idEtudiant = $amira })
Check "Voit sa propre moyenne (13.2 avec la base de demo : Anglais sans examen n est pas compte)" ((-not $r.Fault) -and (Num (Val $r "moyenne")) -eq 13.2) "$(Val $r 'moyenne') $($r.Message)"
$r = Soap "getMoyenne" ([ordered]@{ token = $stu; idEtudiant = $autre })
Check "Ne voit pas la moyenne d'un autre (403)" ($r.Fault -and $r.Message -like "*propre moyenne*") $r.Message
$r = Soap "listEtudiants" ([ordered]@{ token = $stu })
Check "Ne peut pas lister les etudiants (403)" ($r.Fault -and $r.Message -like "*refus*") $r.Message
$r = Soap "saisirNote" ([ordered]@{ token = $stu; idEtudiant = $amira; idMatiere = $math; valeur = "20"; type = "DS" })
Check "Ne peut pas saisir de note (403)" ($r.Fault -and $r.Message -like "*refus*") $r.Message

Write-Host "`n== 8. Modification et suppression des notes"
$r = Soap "listNotes" ([ordered]@{ token = $admin; idEtudiant = $sA })
$nA = @(Items $r "note")
$mathNote = ($nA | Where-Object { $_.matiere -like "Math*" } | Select-Object -First 1).id
$infoNote = ($nA | Where-Object { $_.matiere -like "Info*" } | Select-Object -First 1).id
$r = Soap "updateNote" ([ordered]@{ token = $admin; id = $mathNote; valeur = "18"; type = "TP" })
Check "Admin modifie une note" ((-not $r.Fault) -and (Num (Val $r "valeur")) -eq 18) $r.Message
$r = Soap "updateNote" ([ordered]@{ token = $admin; id = $mathNote; valeur = "30"; type = "TP" })
Check "Modification avec une note de 30 refusee" ($r.Fault -and $r.Message -like "*entre 0 et 20*") $r.Message
$r = Soap "updateNote" ([ordered]@{ token = $prof; id = $infoNote; valeur = "5"; type = "TP" })
Check "Enseignant ne modifie pas la note d'un collegue (403)" ($r.Fault -and $r.Message -like "*propres mati*") $r.Message
$r = Soap "deleteNote" ([ordered]@{ token = $prof; id = $infoNote })
Check "Enseignant ne supprime pas la note d'un collegue (403)" ($r.Fault -and $r.Message -like "*propres mati*") $r.Message
$r = Soap "deleteNote" ([ordered]@{ token = $admin; id = $mathNote })
Check "Admin supprime une note" (-not $r.Fault) $r.Message
$r = Soap "updateNote" ([ordered]@{ token = $stu; id = $infoNote; valeur = "20"; type = "TP" })
Check "Etudiant ne peut pas modifier une note (403)" ($r.Fault -and $r.Message -like "*refus*") $r.Message

Write-Host "`n== 9. Mon compte et mot de passe oublie"
$r = Login "a$stamp@univ.tn" "Test1234"
Check "Compte de test : connexion" (-not $r.Fault) $r.Message
$tokA = Val $r "token"
$r = Soap "getMonCompte" ([ordered]@{ token = $tokA })
Check "L'etudiant voit les details de son compte" ((Val $r "prenom") -eq "Soap" -and (Val $r "classe") -eq "T1") $r.Message
$r = Soap "updateMonCompte" ([ordered]@{ token = $tokA; email = "a$stamp@univ.tn"; motDePasseActuel = "faux"; nouveauMotDePasse = "Nouveau123" })
Check "Mot de passe actuel incorrect refuse" ($r.Fault -and $r.Message -like "*incorrect*") $r.Message
$r = Soap "updateMonCompte" ([ordered]@{ token = $tokA; email = "amira.bensalah@univ.tn"; motDePasseActuel = "Test1234" })
Check "Email deja utilise refuse" ($r.Fault -and $r.Message -like "*utilis*") $r.Message
$r = Soap "updateMonCompte" ([ordered]@{ token = $tokA; email = "new$stamp@univ.tn"; motDePasseActuel = "Test1234"; nouveauMotDePasse = "Nouveau123" })
Check "L'etudiant change son email et son mot de passe" ((-not $r.Fault) -and (Val $r "email") -eq "new$stamp@univ.tn") $r.Message
$r = Login "new$stamp@univ.tn" "Nouveau123"
Check "Connexion avec les nouveaux identifiants" (-not $r.Fault) $r.Message

$r = Soap "demanderReinitialisation" ([ordered]@{ email = "b$stamp@univ.tn" })
Check "Demande de mot de passe oublie envoyee" ((-not $r.Fault) -and ((Val $r "message").Length -gt 10)) $r.Message
$r = Soap "listDemandes" ([ordered]@{ token = $admin })
$dem = @(Items $r "demande") | Where-Object { $_.email -eq "b$stamp@univ.tn" } | Select-Object -First 1
Check "L'admin voit la demande" ($dem -ne $null)
$r = Soap "listDemandes" ([ordered]@{ token = $stu })
Check "Un etudiant ne voit pas les demandes (403)" ($r.Fault -and $r.Message -like "*refus*") $r.Message
$r = Soap "reinitialiserMotDePasse" ([ordered]@{ token = $admin; id = $dem.id })
$tmp = Val $r "motDePasseTemporaire"
Check "L'admin genere un mot de passe temporaire" ((-not $r.Fault) -and $tmp.Length -eq 8) $r.Message
$r = Login "b$stamp@univ.tn" $tmp
Check "Connexion avec le mot de passe temporaire" (-not $r.Fault) $r.Message

Write-Host "`n== 10. Demandes de creation de compte"
$mailReq = "req$stamp@univ.tn"
$r = Soap "demanderCreationCompte" ([ordered]@{ nom = "Demande"; prenom = "Test"; classe = "T2"; email = $mailReq; role = "ETUDIANT" })
Check "Demande de creation de compte envoyee (sans connexion)" ((-not $r.Fault) -and ((Val $r "message").Length -gt 10)) $r.Message
$r = Soap "demanderCreationCompte" ([ordered]@{ nom = "Demande"; prenom = "Test"; classe = "T2"; email = $mailReq; role = "ETUDIANT" })
Check "Doublon de demande refuse" ($r.Fault -and $r.Message -like "*attente*") $r.Message
$r = Soap "demanderCreationCompte" ([ordered]@{ nom = "X"; prenom = "Y"; email = "role$stamp@univ.tn"; role = "ADMIN" })
Check "Role admin refuse" ($r.Fault -and $r.Message -like "*ENSEIGNANT*") $r.Message
$r = Soap "demanderCreationCompte" ([ordered]@{ nom = "X"; prenom = "Y"; classe = "T2"; email = "amira.bensalah@univ.tn"; role = "ETUDIANT" })
Check "Email deja titulaire d'un compte refuse" ($r.Fault -and $r.Message -like "*existe*") $r.Message
$r = Soap "listDemandesCompte" ([ordered]@{ token = $stu })
Check "Un etudiant ne voit pas les demandes de compte (403)" ($r.Fault -and $r.Message -like "*refus*") $r.Message
$r = Soap "listDemandesCompte" ([ordered]@{ token = $admin })
$dc = @(Items $r "demandeCompte") | Where-Object { $_.email -eq $mailReq } | Select-Object -First 1
Check "L'admin voit la demande de creation" ($dc -ne $null)
$r = Soap "createEtudiant" ([ordered]@{ token = $admin; nom = "Demande"; prenom = "Test"; classe = "T2"; email = $mailReq; motDePasse = "Test1234" })
Check "L'admin cree le compte demande" (-not $r.Fault) $r.Message
$sD = Val $r "id"
$r = Soap "listDemandesCompte" ([ordered]@{ token = $admin })
Check "La demande disparait apres la creation du compte" (@(Items $r "demandeCompte" | Where-Object { $_.email -eq $mailReq }).Count -eq 0)
$r = Login $mailReq "Test1234"
Check "Le nouvel etudiant peut se connecter" (-not $r.Fault) $r.Message

Write-Host "`n== 11. Calcul universitaire de la moyenne"
$sE = NewStudent "e"; $sF = NewStudent "f"
function AddNote($stu, $mat, $val, $type) { Soap "saisirNote" ([ordered]@{ token = $admin; idEtudiant = $stu; idMatiere = $mat; valeur = $val; type = $type }) }
$null = AddNote $sE $math "12" "DS"
$null = AddNote $sE $math "15" "examen"
$null = AddNote $sE $info "10" "DS"
$null = AddNote $sE $info "14" "TP"
$null = AddNote $sE $info "12" "examen"
$r = Soap "getMoyenne" ([ordered]@{ token = $admin; idEtudiant = $sE })
Check "DS+examen = 30/70 ; DS+TP+examen = 20/20/60 -> moyenne 13.26, assez bien" ((Num (Val $r "moyenne")) -eq 13.26 -and (Val $r "mention") -eq "assez bien" -and (Val $r "provisoire") -eq "false") "obtenu : $(Val $r 'moyenne') / $(Val $r 'provisoire') $($r.Message)"
$null = AddNote $sF $math "15" "DS"
$r = Soap "getMoyenne" ([ordered]@{ token = $admin; idEtudiant = $sF })
Check "Sans note d'examen : pas de moyenne" ($r.Fault -and $r.Message -like "*examen*") $r.Message
$null = AddNote $sF $math "10" "examen"
$null = AddNote $sF $info "10" "DS"
$r = Soap "getMoyenne" ([ordered]@{ token = $admin; idEtudiant = $sF })
Check "Matiere sans examen exclue : moyenne 11.5, passable, provisoire" ((Num (Val $r "moyenne")) -eq 11.5 -and (Val $r "mention") -eq "passable" -and (Val $r "provisoire") -eq "true") "obtenu : $(Val $r 'moyenne') / $(Val $r 'provisoire') $($r.Message)"

Write-Host "`n== 12. Nettoyage"
foreach ($id in @($sA, $sB, $sC, $sD, $sE, $sF)) { $null = Soap "deleteEtudiant" ([ordered]@{ token = $admin; id = $id }) }
$r = Soap "listEtudiants" ([ordered]@{ token = $admin })
Check "Etudiants de test supprimes" (@(Items $r "etudiant").Count -eq $etus.Count)

Write-Host "`nResultat : $script:pass reussis, $script:fail echecs"
if ($script:fail -gt 0) { exit 1 }
