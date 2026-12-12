import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';

const links = [
  ['home', 'Vue d’ensemble', '◫'], ['skiers', 'Skieurs', '◉'], ['pistes', 'Pistes', '◆'],
  ['courses', 'Cours', '▤'], ['registrations', 'Inscriptions', '✓'], ['lab', 'Demo Lab', '⎇']
];
const dashboards = [
  ['Swagger', 'http://127.0.0.1:18080/swagger-ui.html'], ['Eureka', 'http://127.0.0.1:18761'],
  ['Grafana', 'http://127.0.0.1:13001/d/station-ski'], ['Zipkin', 'http://127.0.0.1:19411/zipkin/'],
  ['Axon', 'http://127.0.0.1:18024']
];
const tables = {
  skiers: { title:'Skieurs', action:'Ajouter un skieur', fields:[
    ['firstName','Prénom'],['lastName','Nom'],['dateOfBirth','Date de naissance','date'],['city','Ville'],
    ['startDate','Début de l’abonnement','date'],['price','Tarif','number'],['typeSub','Type',['MONTHLY','SEMESTRIEL','ANNUAL']]],
    columns:[['id','ID'],['firstName','Prénom'],['lastName','Nom'],['city','Ville'],['subscription','Abonnement']] },
  pistes: { title:'Pistes', action:'Ajouter une piste', fields:[
    ['namePiste','Nom de piste'],['color','Couleur',['GREEN','BLUE','RED','BLACK']],['length','Longueur (m)','number'],['slope','Pente','number']],
    columns:[['id','ID'],['namePiste','Piste'],['color','Couleur'],['length','Longueur (m)'],['slope','Pente']] },
  courses: { title:'Cours', action:'Ajouter un cours', fields:[
    ['typeCourse','Type',['INDIVIDUAL','COLLECTIVE_ADULT','COLLECTIVE_CHILDREN']],['support','Support',['SKI','SNOWBOARD']],
    ['level','Niveau','number'],['price','Tarif','number'],['timeSlot','Créneau','number']],
    columns:[['id','ID'],['typeCourse','Type'],['support','Support'],['level','Niveau'],['instructorId','Moniteur']] },
  registrations: { title:'Inscriptions', action:'Inscrire un skieur', fields:[
    ['skierId','ID skieur','number'],['courseId','ID cours','number'],['week','Semaine ISO']],
    columns:[['id','ID'],['skierId','Skieur'],['courseId','Cours'],['week','Semaine ISO'],['state','État']] }
};
async function call(url, options) {
  const res = await fetch(url, options);
  const data = res.status !== 204 && res.headers.get('content-type')?.includes('json') ? await res.json() : null;
  if (!res.ok) throw new Error(data?.detail || data?.error || 'HTTP ' + res.status);
  return data;
}
function label(value) {
  const entries = {GREEN:'Verte',BLUE:'Bleue',RED:'Rouge',BLACK:'Noire',MONTHLY:'Mensuel',SEMESTRIEL:'Semestriel',
    ANNUAL:'Annuel',CONFIRMED:'Confirmée',INDIVIDUAL:'Individuel',COLLECTIVE_ADULT:'Collectif adultes',
    COLLECTIVE_CHILDREN:'Collectif enfants',SKI:'Ski',SNOWBOARD:'Snowboard'};
  return entries[value] || value;
}
function Resource({ resource }) {
  const config = tables[resource];
  const [rows,setRows] = useState([]);
  const [showForm,setShowForm] = useState(false);
  const [edit,setEdit] = useState(null);
  const [error,setError] = useState('');
  const [status,setStatus] = useState('');
  const [page,setPage] = useState(0);
  const [total,setTotal] = useState(0);
  const [saving,setSaving] = useState(false);
  const base = '/api/v1/' + resource;
  function load() {
    return call(base + '?size=12&page=' + page).then(result => { setRows(result.items); setTotal(result.total); })
      .catch(e => setError(e.message));
  }
  useEffect(() => { load(); }, [page, resource]);
  async function save(event) {
    event.preventDefault();
    setError(''); setStatus(''); setSaving(true);
    try {
      const data = Object.fromEntries(new FormData(event.currentTarget));
      for (const [key,,type] of config.fields) if (type === 'number') data[key] = Number(data[key]);
      if (resource === 'skiers') {
        data.subscription = { startDate:data.startDate, price:data.price, typeSub:data.typeSub };
        delete data.startDate; delete data.price; delete data.typeSub;
      }
      const headers = { 'Content-Type':'application/json' };
      if (resource === 'registrations') headers['Idempotency-Key'] = crypto.randomUUID();
      await call(edit ? base + '/' + edit.id : base, { method:edit?'PUT':'POST', headers, body:JSON.stringify(data) });
      setShowForm(false); setEdit(null);
      setStatus(resource === 'registrations' ? 'Inscription confirmée. La vue se met à jour après projection.' : 'Enregistré.');
      await load();
      if (resource === 'registrations') setTimeout(load, 1500);
    } catch (e) { setError(e.message); }
    finally { setSaving(false); }
  }
  async function remove(id) {
    if (!window.confirm(resource === 'pistes' ? 'Archiver cette piste ?' : 'Supprimer ce skieur et son abonnement lié ?')) return;
    setError('');
    try { await call(base + '/' + id, {method:'DELETE'}); await load(); }
    catch (e) { setError(e.message); }
  }
  return <section>
    <header className="page-title"><div><h1>{config.title}</h1><p>{total} élément{total !== 1 ? 's' : ''}</p></div>
      <button className="primary" onClick={() => {setEdit(null);setShowForm(v=>!v);}}>{showForm ? 'Fermer le formulaire' : '+ ' + config.action}</button></header>
    {error && <p className="notice danger" role="alert">{error}</p>}
    {status && <p className="notice" role="status">{status}</p>}
    {showForm && <form className="sheet form" key={edit?.id || 'new'} onSubmit={save}>
      {config.fields.map(([key,title,type]) => <label key={key}>{title}{Array.isArray(type) ?
        <select name={key} defaultValue={edit?.[key]}>{type.map(option=><option key={option} value={option}>{label(option)}</option>)}</select>
        : <input name={key} type={type || 'text'} placeholder={key==='week'?'2027-W10':undefined} defaultValue={edit?.[key]}
          step={type==='number' && key==='price'?'0.01':undefined} required={key !== 'city'} />}</label>)}
      <button className="primary" disabled={saving}>{saving?'Enregistrement…':'Enregistrer'}</button>
    </form>}
    <div className="sheet"><div className="scroll"><table><thead><tr>{config.columns.map(([key,title])=><th key={key}>{title}</th>)}<th>Actions</th></tr></thead>
      <tbody>{rows.map(row=><tr key={row.id}>{config.columns.map(([key])=><td key={key}>
        {key==='subscription' ? label(row.subscription?.typeSub) || '—' : label(row[key]) ?? '—'}</td>)}
        <td>{resource==='courses'&&<button onClick={()=>{setEdit(row);setShowForm(true);}}>Modifier</button>}
          {['skiers','pistes'].includes(resource)&&<button onClick={()=>remove(row.id)}>{resource==='pistes'?'Archiver':'Supprimer'}</button>}
          {resource==='registrations'&&<span className="tag">Projetée</span>}</td></tr>)}</tbody></table>
      {rows.length===0&&<p className="empty">Aucun élément disponible.</p>}</div>
      <div className="pagination"><button disabled={page===0} onClick={()=>setPage(page-1)}>Précédent</button><span>Page {page+1}</span>
        <button disabled={(page+1)*12>=total} onClick={()=>setPage(page+1)}>Suivant</button>
        <button onClick={load}>Actualiser</button></div></div>
  </section>;
}
function Home({ navigate }) {
  const [stats,setStats] = useState({});
  useEffect(() => { Promise.all(Object.keys(tables).map(async key => {
    try { const data=await call('/api/v1/'+key+'?size=1'); return [key,data.total]; } catch { return [key,null]; }
  })).then(items=>setStats(Object.fromEntries(items))); }, []);
  return <section><header className="page-title"><div><h1>Vue d’ensemble</h1><p>Gestion des activités de la station</p></div>
    <button className="primary" onClick={()=>navigate('lab')}>Ouvrir Demo Lab</button></header>
    <div className="cards">{Object.entries(tables).map(([key,config],index)=><button className="stat" key={key} onClick={()=>navigate(key)}>
      <span className={'stat-icon tint-'+index}>{links[index+1][2]}</span><span>{config.title}</span><strong>{stats[key] ?? '—'}</strong></button>)}</div>
    <div className="sheet dashlinks"><h2>Outils de la pile</h2>{dashboards.map(([name,href])=><a key={name} href={href} target="_blank" rel="noreferrer">{name} ↗</a>)}</div>
  </section>;
}
function Lab() {
  const [scenarios,setScenarios]=useState([]);
  const [result,setResult]=useState(null);
  const [error,setError]=useState('');
  const active = ['QUEUED','RUNNING'].includes(result?.status);
  const selected = scenarios.find(scenario => scenario.id === result?.scenario);
  const groups = [['faults','Pannes isolées'], ['mechanisms','Mécanismes de résilience'],
    ['distributed','CQRS, répartition et observabilité'], ['regression','Recettes de non-régression']];
  const phases = {initial:'Avant la panne', injection:'Injection', incident:'Pendant la panne',
    restoration:'Restauration', recovery:'Après restauration'};
  useEffect(()=>{call('/lab/scenarios').then(setScenarios).catch(e=>setError(e.message));},[]);
  async function run(scenario) {
    setError('');setResult({scenario:scenario.id,status:'RUNNING'});
    try {
      let job=await call('/lab/scenarios/'+scenario.id,{method:'POST',headers:{'X-Skim-Runner':'1'}});
      while(['QUEUED','RUNNING'].includes(job.status)){
        await new Promise(resolve=>setTimeout(resolve,1200));
        job=await call('/lab/results/'+job.id); setResult(job);
      }
      setResult(job);
    } catch(e) {setError(e.message);setResult(null);}
  }
  return <section className="demo-lab"><header className="page-title"><div><h1>Demo Lab</h1><p>Exécute un scénario à la fois pour observer ses requêtes sur la pile active.</p></div></header>
    {error&&<p className="notice danger" role="alert">{error}</p>}
    <div className="lab-grid"><div className="lab-controls">{groups.map(([group, heading]) => <section className="sheet lab-group" key={group}>
      <h2>{heading}</h2>
      {scenarios.filter(scenario => scenario.group === group).map(scenario => <article className="scenario" key={scenario.id}>
        <h3>{scenario.label}</h3><p>{scenario.description ?? scenario.preconditions.join(' · ')}</p>
        <button disabled={active} aria-label={'Exécuter : '+scenario.label} onClick={()=>run(scenario)}>Exécuter</button>
      </article>)}
    </section>)}</div><div className="sheet results" aria-live="polite"><h2>Résultats</h2>
      {!result&&<p>Sélectionne un scénario pour afficher ses assertions.</p>}
      {result&&<><p><span className={'tag '+result.status.toLowerCase()}>{active?'En cours':result.status}</span> {selected?.label ?? result.scenario}</p>
        {active && <p>Le scénario exécute les requêtes et restaure la dépendance avant de publier le verdict.</p>}
        {result.error&&<p className="notice danger">{result.error}</p>}
        {result.timeline?.length > 0 && <ol className="lab-timeline">{result.timeline.map((step,i)=><li key={i}>
          <small>{phases[step.phase]}</small><strong>{step.label}</strong><p>{step.detail}</p>
          {step.http && <div className="lab-proof"><code>{step.http.method} {step.http.path}</code>
            <span className={'tag '+(step.http.status < 400 ? 'pass' : 'fail')}>HTTP {step.http.status}</span>
            <small>{step.http.elapsedMs} ms</small></div>}
        </li>)}</ol>}
        {result.assertions?.length > 0 && <details open={!result.timeline?.length || result.status === 'FAIL'}>
          <summary>Assertions vérifiées ({result.assertions.length})</summary>
          <ul className="assertions">{result.assertions.map((item,i)=><li key={i}><span>{item.passed?'✓':'×'}</span>
            <div>{item.label}<small>Attendu {String(item.expected)} · Reçu {String(item.observed)}</small></div></li>)}</ul>
        </details>}
        {result.requests?.length > 0 && <details><summary>Requêtes HTTP ({result.requests.length})</summary>
          <ul className="assertions">{result.requests.map((request,i)=><li key={i}><code>{request.method} {request.path}</code>
            <small>{request.status} · {request.elapsedMs} ms</small></li>)}</ul></details>}
        <a href="http://127.0.0.1:13001/d/station-ski" target="_blank" rel="noreferrer">Métriques Grafana ↗</a>
        {result.traceId&&<a href={'http://127.0.0.1:19411/zipkin/traces/'+result.traceId} target="_blank" rel="noreferrer">Ouvrir la trace Zipkin ↗</a>}</>}
    </div></div>
  </section>;
}
function App() {
  const [page,setPage]=useState('home');
  return <div className="layout"><aside><div className="brand"><span>◆</span><div>Station Ski<small>Console de gestion</small></div></div>
    <nav aria-label="Navigation">{links.map(([key,text,icon])=><button key={key} className={page===key?'selected':''}
      aria-current={page===key?'page':undefined} onClick={()=>setPage(key)}><span>{icon}</span>{text}</button>)}</nav></aside>
    <main>{page==='home'?<Home navigate={setPage}/>:page==='lab'?<Lab/>:<Resource key={page} resource={page}/>}</main></div>;
}
createRoot(document.getElementById('root')).render(<App/>);
