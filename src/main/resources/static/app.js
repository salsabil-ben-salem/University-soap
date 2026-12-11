const $ = s => document.querySelector(s);
const esc = v => String(v ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));

// ----- Session et droits d'affichage (les droits réels sont vérifiés par le serveur) -----
const session = JSON.parse(sessionStorage.getItem('session') || 'null');
if (!session) { location.replace('login.html'); throw new Error('Non connecté'); }
const role = session.role;
const ROLES = { ADMIN: 'Administrateur', ENSEIGNANT: 'Enseignant', ETUDIANT: 'Étudiant' };
const ALLOWED = {
  ADMIN: ['etudiants', 'enseignants', 'matieres', 'notes', 'moyennes', 'demandes', 'compte'],
  ENSEIGNANT: ['notes', 'moyennes', 'compte'],
  ETUDIANT: ['moyennes', 'compte']
};
let students = [], subjects = [], teachers = [], demandes = [], demandesCompte = [], notesList = [];

// Appel SOAP authentifié : ajoute le jeton en premier paramètre.
async function soap(op, params = {}) {
  try {
    return await soapCall(op, { token: session.token, ...params });
  } catch (e) {
    if (e.message.startsWith('Connexion requise')) { sessionStorage.removeItem('session'); location.replace('login.html'); }
    throw e;
  }
}
function logout() {
  soapCall('logout', { token: session.token }).catch(() => {});
  sessionStorage.removeItem('session');
  location.replace('login.html');
}
// Nombre saisi avec virgule ou point -> texte numérique ; vide accepté (le serveur répondra « obligatoire »).
function num(v, message) {
  const s = String(v ?? '').trim().replace(',', '.');
  if (s !== '' && !Number.isFinite(Number(s))) throw new Error(message);
  return s;
}
let timer;
function toast(msg, err) {
  const t = $('#toast'); t.textContent = msg; t.className = 'show' + (err ? ' err' : '');
  clearTimeout(timer); timer = setTimeout(() => t.className = '', err ? 4500 : 5500);
}
const run = async fn => { try { await fn(); } catch (e) { toast(e.message, true); } };
const formData = f => Object.fromEntries(new FormData(f));
const table = (head, rows) => rows.length
  ? `<thead><tr>${head.map(h => `<th>${h}</th>`).join('')}</tr></thead><tbody>${rows.join('')}</tbody>`
  : `<tbody><tr><td class="empty">Aucune donnée pour le moment.</td></tr></tbody>`;
const pwdHint = (f, editing) => { f.motDePasse.placeholder = editing ? 'Laisser vide pour ne pas le changer' : '6 caractères minimum'; };

// ----- Interface selon le rôle -----
$('#user').textContent = `${session.nom} · ${ROLES[role]}`;
$('#logout').addEventListener('click', logout);
document.querySelectorAll('#tabs button').forEach(b => b.hidden = !ALLOWED[role].includes(b.dataset.tab));
function show(tab) {
  document.querySelectorAll('#tabs button').forEach(x => x.classList.toggle('on', x.dataset.tab === tab));
  document.querySelectorAll('.panel').forEach(p => p.hidden = p.id !== tab);
}
$('#tabs').addEventListener('click', e => { const b = e.target.closest('button'); if (b) show(b.dataset.tab); });
if (role === 'ETUDIANT') { $('#l-moy').hidden = true; $('#h-moy').textContent = 'Ma moyenne, ma mention et mon statut'; }
$('#l-prenom').hidden = $('#l-classe').hidden = role !== 'ETUDIANT';
show(ALLOWED[role][0]);

// ----- Chargement -----
async function load() {
  const staff = role !== 'ETUDIANT', admin = role === 'ADMIN';
  const [s, m, t, d, dc, c] = await Promise.all([
    staff ? soap('listEtudiants') : {}, staff ? soap('listMatieres') : {},
    admin ? soap('listEnseignants') : {}, admin ? soap('listDemandes') : {}, admin ? soap('listDemandesCompte') : {}, soap('getMonCompte')]);
  students = asList(s.etudiant); subjects = asList(m.matiere); teachers = asList(t.enseignant);
  demandes = asList(d.demande); demandesCompte = asList(dc.demandeCompte);

  $('#t-etu').innerHTML = table(['Nom', 'Prénom', 'Classe', 'Email', ''], students.map(s =>
    `<tr><td>${esc(s.nom)}</td><td>${esc(s.prenom)}</td><td>${esc(s.classe)}</td><td>${esc(s.email)}</td>
     <td class="r"><button class="btn ghost sm" data-edit="${s.id}">Modifier</button>
     <button class="btn del sm" data-del="${s.id}">Supprimer</button></td></tr>`));
  $('#t-ens').innerHTML = table(['Nom', 'Email', ''], teachers.map(t =>
    `<tr><td>${esc(t.nom)}</td><td>${esc(t.email)}</td>
     <td class="r"><button class="btn ghost sm" data-tedit="${t.id}">Modifier</button>
     <button class="btn del sm" data-tdel="${t.id}">Supprimer</button></td></tr>`));
  $('#t-mat').innerHTML = table(['Intitulé', 'Coefficient', 'Enseignant', ''], subjects.map(m =>
    `<tr><td>${esc(m.intitule)}</td><td>${Number(m.coefficient)}</td><td>${esc(m.enseignant) || '—'}</td>
     <td class="r"><button class="btn ghost sm" data-medit="${m.id}">Modifier</button>
     <button class="btn del sm" data-mdel="${m.id}">Supprimer</button></td></tr>`));
  $('#t-dem').innerHTML = table(['Date', 'Nom', 'Email', 'Rôle', ''], demandes.map(x =>
    `<tr><td>${esc(x.date)}</td><td>${esc(x.nom)}</td><td>${esc(x.email)}</td><td>${esc(ROLES[x.role] || x.role)}</td>
     <td class="r"><button class="btn sm" data-dreset="${x.id}">Réinitialiser</button>
     <button class="btn del sm" data-ddel="${x.id}">Ignorer</button></td></tr>`));
  $('#t-dc').innerHTML = table(['Date', 'Rôle', 'Nom', 'Prénom', 'Classe', 'Email', ''], demandesCompte.map(x =>
    `<tr><td>${esc(x.date)}</td><td>${esc(ROLES[x.role] || x.role)}</td><td>${esc(x.nom)}</td><td>${esc(x.prenom)}</td><td>${esc(x.classe) || '—'}</td><td>${esc(x.email)}</td>
     <td class="r"><button class="btn sm" data-dccreate="${x.id}">Créer le compte</button>
     <button class="btn del sm" data-dcdel="${x.id}">Ignorer</button></td></tr>`));
  const nbDem = demandes.length + demandesCompte.length;
  document.querySelector('#tabs [data-tab=demandes]').textContent = nbDem ? `Demandes (${nbDem})` : 'Demandes';

  document.querySelector('#f-mat [name=idEnseignant]').innerHTML = '<option value="">— Aucun —</option>' +
    teachers.map(t => `<option value="${t.id}">${esc(t.nom)}</option>`).join('');
  const opts = students.map(s => `<option value="${s.id}">${esc(s.nom)} ${esc(s.prenom)} (${esc(s.classe)})</option>`).join('');
  const keepNot = $('#v-not').value, keepMoy = $('#v-moy').value, f = $('#f-not');
  const keepForm = [f.idEtudiant.value, f.idMatiere.value];
  f.idEtudiant.innerHTML = opts; $('#v-not').innerHTML = opts; $('#v-moy').innerHTML = opts;
  f.idMatiere.innerHTML = subjects.map(m => `<option value="${m.id}">${esc(m.intitule)} (coef. ${Number(m.coefficient)})</option>`).join('');
  if (keepNot) $('#v-not').value = keepNot;
  if (keepMoy) $('#v-moy').value = keepMoy;
  if (keepForm[0]) f.idEtudiant.value = keepForm[0];
  if (keepForm[1]) f.idMatiere.value = keepForm[1];

  const cp = c.compte, cf = $('#f-compte');
  cf.nom.value = cp.nom ?? ''; cf.prenom.value = cp.prenom ?? ''; cf.classe.value = cp.classe ?? ''; cf.email.value = cp.email ?? '';
  await Promise.all([showNotes(), showAverage()]);
}
async function showNotes() {
  if (role === 'ETUDIANT') return;
  const id = $('#v-not').value;
  notesList = id ? asList((await soap('listNotes', { idEtudiant: id })).note) : [];
  $('#t-not').innerHTML = table(['Matière', 'Type', 'Note', ''], notesList.map(n =>
    `<tr><td>${esc(n.matiere)}</td><td>${esc(n.type)}</td><td>${Number(n.valeur)} / 20</td>
     <td class="r"><button class="btn ghost sm" data-nedit="${n.id}">Modifier</button>
     <button class="btn del sm" data-ndel="${n.id}">Supprimer</button></td></tr>`));
}
const val = v => v === undefined || v === '' ? '—' : Number(v);
async function showAverage() {
  const id = role === 'ETUDIANT' ? session.idEtudiant : $('#v-moy').value, box = $('#result');
  if (!id) { box.innerHTML = ''; return; }
  try {
    const r = (await soap('getMoyenne', { idEtudiant: id })).releve;
    box.innerHTML = `<div class="score"><div><span class="num">${Number(r.moyenne).toFixed(2)}</span><small>moyenne pondérée sur 20</small></div>
      <div><span class="badge ${r.statut === 'admis' ? 'admis' : 'ajourne'}">${esc(r.statut)}</span>
      <small>${r.mention ? 'Mention ' + esc(r.mention) : 'Aucune mention'}</small></div></div>
      ${r.provisoire === 'true' ? '<p class="hint prov">Moyenne provisoire : au moins une matière attend encore sa note d\'examen et n\'est pas comptée.</p>' : ''}
      <div class="scroll"><table>${table(['Matière', 'Coef.', 'Enseignant', 'DS', 'TP', 'Examen', 'Note de la matière'], asList(r.matiere).map(m =>
      `<tr><td>${esc(m.intitule)}</td><td>${Number(m.coefficient)}</td><td>${esc(m.enseignant) || '—'}</td>
       <td>${val(m.ds)}</td><td>${val(m.tp)}</td><td>${val(m.examen)}</td><td><strong>${m.note === undefined ? 'en attente' : Number(m.note)}</strong></td></tr>`))}</table></div>`;
  } catch (e) { box.innerHTML = `<p class="empty">${esc(e.message)}</p>`; }
}

// ----- Étudiants -----
$('#f-etu').addEventListener('submit', e => { e.preventDefault(); run(async () => {
  const f = e.target, d = formData(f);
  const p = { nom: d.nom, prenom: d.prenom, classe: d.classe, email: d.email, motDePasse: d.motDePasse };
  d.id ? await soap('updateEtudiant', { id: d.id, ...p }) : await soap('createEtudiant', p);
  f.reset(); f.elements.id.value = ''; pwdHint(f, false);
  toast(d.id ? 'Étudiant modifié.' : 'Étudiant enregistré : son compte de connexion est créé.'); await load();
}); });
$('#t-etu').addEventListener('click', e => {
  const ed = e.target.dataset.edit, del = e.target.dataset.del, f = $('#f-etu');
  if (ed) { const s = students.find(x => x.id == ed);
    for (const k of ['id', 'nom', 'prenom', 'classe', 'email']) f.elements[k].value = s[k];
    f.motDePasse.value = ''; pwdHint(f, true); f.nom.focus(); }
  if (del && confirm('Supprimer cet étudiant, son compte et toutes ses notes ?')) run(async () => {
    await soap('deleteEtudiant', { id: del }); toast('Étudiant supprimé.'); await load(); });
});
$('#r-etu').addEventListener('click', () => { const f = $('#f-etu'); f.elements.id.value = ''; pwdHint(f, false); });

// ----- Enseignants -----
$('#f-ens').addEventListener('submit', e => { e.preventDefault(); run(async () => {
  const f = e.target, d = formData(f), p = { nom: d.nom, email: d.email, motDePasse: d.motDePasse };
  d.id ? await soap('updateEnseignant', { id: d.id, ...p }) : await soap('createEnseignant', p);
  f.reset(); f.elements.id.value = ''; pwdHint(f, false);
  toast(d.id ? 'Enseignant modifié.' : 'Enseignant enregistré : il apparaît maintenant dans la liste des matières.'); await load();
}); });
$('#t-ens').addEventListener('click', e => {
  const ed = e.target.dataset.tedit, del = e.target.dataset.tdel, f = $('#f-ens');
  if (ed) { const t = teachers.find(x => x.id == ed);
    f.elements.id.value = t.id; f.nom.value = t.nom; f.email.value = t.email; f.motDePasse.value = '';
    pwdHint(f, true); f.nom.focus(); }
  if (del && confirm('Supprimer ce compte enseignant ? Ses matières resteront sans enseignant.')) run(async () => {
    await soap('deleteEnseignant', { id: del }); toast('Enseignant supprimé.'); await load(); });
});
$('#r-ens').addEventListener('click', () => { const f = $('#f-ens'); f.elements.id.value = ''; pwdHint(f, false); });

// ----- Matières -----
$('#f-mat').addEventListener('submit', e => { e.preventDefault(); run(async () => {
  const f = e.target, d = formData(f);
  const p = { intitule: d.intitule, coefficient: num(d.coefficient, 'Le coefficient doit être un nombre positif.'), idEnseignant: d.idEnseignant };
  d.id ? await soap('updateMatiere', { id: d.id, ...p }) : await soap('createMatiere', p);
  f.reset(); f.elements.id.value = ''; toast(d.id ? 'Matière modifiée.' : 'Matière ajoutée.'); await load();
}); });
$('#t-mat').addEventListener('click', e => {
  const ed = e.target.dataset.medit, del = e.target.dataset.mdel, f = $('#f-mat');
  if (ed) { const m = subjects.find(x => x.id == ed);
    f.elements.id.value = m.id; f.intitule.value = m.intitule; f.coefficient.value = Number(m.coefficient);
    f.idEnseignant.value = m.idEnseignant ?? ''; f.intitule.focus(); }
  if (del && confirm('Supprimer cette matière et toutes les notes qui lui sont rattachées ?')) run(async () => {
    await soap('deleteMatiere', { id: del }); toast('Matière supprimée.'); await load(); });
});
$('#r-mat').addEventListener('click', () => { $('#f-mat').elements.id.value = ''; });

// ----- Notes (saisie, modification, suppression) -----
function resetNote() {
  const f = $('#f-not');
  f.elements.id.value = ''; f.valeur.value = '';
  f.idEtudiant.disabled = false; f.idMatiere.disabled = false;
  $('#note-mode').hidden = true;
}
$('#f-not').addEventListener('submit', e => { e.preventDefault(); run(async () => {
  const f = e.target, id = f.elements.id.value, student = f.idEtudiant.value;
  const valeur = num(f.valeur.value, 'La note doit être un nombre entre 0 et 20.');
  if (id) await soap('updateNote', { id, valeur, type: f.type.value });
  else await soap('saisirNote', { idEtudiant: student, idMatiere: f.idMatiere.value, valeur, type: f.type.value });
  toast(id ? 'Note modifiée.' : 'Note enregistrée.'); resetNote(); $('#v-not').value = student; await load();
}); });
$('#t-not').addEventListener('click', e => {
  const ed = e.target.dataset.nedit, del = e.target.dataset.ndel, f = $('#f-not');
  if (ed) { const n = notesList.find(x => x.id == ed);
    f.elements.id.value = n.id; f.idEtudiant.value = n.idEtudiant; f.idMatiere.value = n.idMatiere;
    f.valeur.value = Number(n.valeur); f.type.value = n.type;
    f.idEtudiant.disabled = true; f.idMatiere.disabled = true;
    $('#note-mode').hidden = false; f.valeur.focus(); }
  if (del && confirm('Supprimer cette note ?')) run(async () => {
    await soap('deleteNote', { id: del }); toast('Note supprimée.'); resetNote(); await load(); });
});
$('#r-not').addEventListener('click', resetNote);
$('#v-not').addEventListener('change', () => run(showNotes));
$('#v-moy').addEventListener('change', showAverage);

// ----- Demandes de mot de passe oublié (admin) -----
$('#t-dem').addEventListener('click', e => {
  const reset = e.target.dataset.dreset, del = e.target.dataset.ddel;
  if (reset) { const d = demandes.find(x => x.id == reset);
    if (confirm(`Générer un mot de passe temporaire pour ${d.nom} (${d.email}) ?`)) run(async () => {
      const r = await soap('reinitialiserMotDePasse', { id: reset });
      await load();
      alert(`Mot de passe temporaire pour ${d.nom} (${d.email}) :\n\n${r.motDePasseTemporaire}\n\nCommuniquez-le à cette personne : elle pourra le changer dans « Mon compte ».\nIl ne sera plus affiché.`);
    }); }
  if (del && confirm('Ignorer cette demande ?')) run(async () => { await soap('supprimerDemande', { id: del }); toast('Demande ignorée.'); await load(); });
});

// ----- Demandes de création de compte (admin) : préremplit le formulaire, la demande est retirée à l'enregistrement -----
$('#t-dc').addEventListener('click', e => {
  const create = e.target.dataset.dccreate, del = e.target.dataset.dcdel;
  if (create) {
    const d = demandesCompte.find(x => x.id == create);
    if (d.role === 'ETUDIANT') {
      const f = $('#f-etu'); f.reset(); f.elements.id.value = ''; pwdHint(f, false);
      f.nom.value = d.nom; f.prenom.value = d.prenom; f.classe.value = d.classe ?? ''; f.email.value = d.email;
      show('etudiants'); f.motDePasse.focus();
    } else {
      const f = $('#f-ens'); f.reset(); f.elements.id.value = ''; pwdHint(f, false);
      f.nom.value = `${d.prenom} ${d.nom}`.trim(); f.email.value = d.email;
      show('enseignants'); f.motDePasse.focus();
    }
    toast('Formulaire prérempli : choisissez un mot de passe puis enregistrez. La demande sera retirée automatiquement.');
  }
  if (del && confirm('Ignorer cette demande de création de compte ?')) run(async () => {
    await soap('supprimerDemandeCompte', { id: del }); toast('Demande ignorée.'); await load(); });
});

// ----- Mon compte (tous les rôles) : seuls l'email et le mot de passe changent -----
$('#f-compte').addEventListener('submit', e => { e.preventDefault(); run(async () => {
  const f = e.target;
  await soap('updateMonCompte', { email: f.email.value, motDePasseActuel: f.motDePasseActuel.value, nouveauMotDePasse: f.nouveauMotDePasse.value });
  f.nouveauMotDePasse.value = ''; f.motDePasseActuel.value = '';
  toast('Vos informations ont été mises à jour.'); await load();
}); });

run(load);
