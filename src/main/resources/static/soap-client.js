// Petit client SOAP 1.1 (document/literal) pour le navigateur.
const SOAP_URL = '/services/scolarite';
const SOAP_NS = 'http://univ.tn/scolarite';
const xmlEsc = v => String(v).replace(/[<>&'"]/g, c => ({ '<': '&lt;', '>': '&gt;', '&': '&amp;', "'": '&apos;', '"': '&quot;' }[c]));
const asList = x => x === undefined ? [] : Array.isArray(x) ? x : [x];

// Convertit un élément XML en objet JS (les noms d'éléments répétés deviennent des tableaux).
function toObj(el) {
  const kids = [...el.children];
  if (!kids.length) return el.textContent;
  const o = {};
  for (const k of kids) {
    const v = toObj(k), n = k.localName;
    if (n in o) { if (!Array.isArray(o[n])) o[n] = [o[n]]; o[n].push(v); } else o[n] = v;
  }
  return o;
}

// Envoie <op> avec ses paramètres (dans l'ordre) ; les valeurs vides sont omises. Renvoie le contenu de <opResponse>.
async function soapCall(op, params = {}) {
  const inner = Object.entries(params)
    .filter(([, v]) => v !== undefined && v !== null && String(v).trim() !== '')
    .map(([k, v]) => `<${k}>${xmlEsc(String(v).trim())}</${k}>`).join('');
  const envelope = `<?xml version="1.0" encoding="UTF-8"?>` +
    `<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:sc="${SOAP_NS}">` +
    `<soapenv:Body><sc:${op}>${inner}</sc:${op}></soapenv:Body></soapenv:Envelope>`;
  let res;
  try {
    res = await fetch(SOAP_URL, { method: 'POST', headers: { 'Content-Type': 'text/xml; charset=utf-8', SOAPAction: '""' }, body: envelope });
  } catch { throw new Error('Serveur injoignable : vérifiez que l\'application est démarrée.'); }
  const doc = new DOMParser().parseFromString(await res.text(), 'text/xml');
  if (doc.getElementsByTagName('parsererror').length) throw new Error(`Réponse invalide du serveur (HTTP ${res.status}).`);
  const fault = doc.getElementsByTagNameNS('*', 'Fault')[0];
  if (fault) throw new Error(fault.getElementsByTagName('faultstring')[0]?.textContent || 'Erreur du service SOAP.');
  const body = doc.getElementsByTagNameNS('*', 'Body')[0];
  if (!body || !body.firstElementChild) throw new Error(`Réponse SOAP vide (HTTP ${res.status}).`);
  return toObj(body.firstElementChild);
}
