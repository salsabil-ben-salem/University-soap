if (sessionStorage.getItem('session')) location.replace('index.html');
const g = id => document.getElementById(id);

// ----- Affichage d'un seul formulaire à la fois -----
const PANELS = ['f-login', 'f-forgot', 'f-signup'];
function showPanel(id) {
  PANELS.forEach(p => g(p).hidden = p !== id);
  ['err', 'forgot-ok', 'forgot-err', 'signup-ok', 'signup-err'].forEach(x => g(x).hidden = true);
}
g('to-forgot').addEventListener('click', () => showPanel('f-forgot'));
g('to-signup').addEventListener('click', () => showPanel('f-signup'));
document.querySelectorAll('[data-back]').forEach(b => b.addEventListener('click', () => showPanel('f-login')));

// ----- Connexion -----
g('f-login').addEventListener('submit', async e => {
  e.preventDefault();
  const err = g('err'); err.hidden = true;
  const f = e.target;
  try {
    const r = await soapCall('login', { email: f.email.value, motDePasse: f.motDePasse.value });
    sessionStorage.setItem('session', JSON.stringify(r.session));
    location.replace('index.html');
  } catch (ex) { err.textContent = ex.message; err.hidden = false; }
});

// ----- Mot de passe oublié -----
g('f-forgot').addEventListener('submit', async e => {
  e.preventDefault();
  const ok = g('forgot-ok'), err = g('forgot-err'); ok.hidden = true; err.hidden = true;
  try {
    const r = await soapCall('demanderReinitialisation', { email: e.target.email.value });
    ok.textContent = r.message; ok.hidden = false;
  } catch (ex) { err.textContent = ex.message; err.hidden = false; }
});

// ----- Créer un compte : demande transmise à l'administrateur -----
g('s-role').addEventListener('change', e => { g('s-classe').hidden = e.target.value !== 'ETUDIANT'; });
g('f-signup').addEventListener('submit', async e => {
  e.preventDefault();
  const ok = g('signup-ok'), err = g('signup-err'); ok.hidden = true; err.hidden = true;
  const f = e.target, student = f.role.value === 'ETUDIANT';
  try {
    const r = await soapCall('demanderCreationCompte', {
      nom: f.nom.value, prenom: f.prenom.value, classe: student ? f.classe.value : '', email: f.email.value, role: f.role.value });
    ok.textContent = r.message; ok.hidden = false;
    ['nom', 'prenom', 'classe', 'email'].forEach(k => f[k].value = '');
  } catch (ex) { err.textContent = ex.message; err.hidden = false; }
});
