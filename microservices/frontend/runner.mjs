import http from 'node:http';
import { randomUUID, timingSafeEqual } from 'node:crypto';
import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const manifest = JSON.parse(await readFile(path.resolve(here, '../scenarios/manifest.json'), 'utf8'));
const contentTypes = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png' };

function reply(res, status, body) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(JSON.stringify(body));
}

async function readBody(req, limit) {
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > limit) return null;
    chunks.push(chunk);
  }
  return Buffer.concat(chunks);
}

export function createRunner({ port = 13000, gateway = 'http://127.0.0.1:18080', workerToken, directory = path.join(here, 'dist') } = {}) {
  if (!Number.isInteger(port) || port < 1024 || port > 65535) throw new Error('Port invalide');
  if (!/^[a-f0-9]{64}$/.test(workerToken)) throw new Error('Jeton du worker invalide');
  const origin = 'http://127.0.0.1:' + port;
  const authorization = Buffer.from(`Bearer ${workerToken}`);
  const jobs = new Map();
  let active;
  let lastPoll = 0;
  let draining = false;

  return http.createServer(async (req, res) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Referrer-Policy', 'no-referrer');
    res.setHeader('Content-Security-Policy', "default-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'self'");
    try {
      if (req.headers.host !== '127.0.0.1:' + port) return reply(res, 403, { error: 'Hôte local requis' });
      const url = new URL(req.url, origin);
      if (url.pathname.startsWith('/lab/worker/')) {
        const supplied = Buffer.from(req.headers.authorization || '');
        if (req.method !== 'POST' || req.headers.origin || supplied.length !== authorization.length ||
            !timingSafeEqual(supplied, authorization)) return reply(res, 403, { error: 'Accès worker refusé' });
        if (url.pathname === '/lab/worker/poll') {
          lastPoll = Date.now();
          if (active?.status !== 'QUEUED') return reply(res, 200, { stop: draining && !active });
          active.status = 'RUNNING';
          return reply(res, 200, { job: active });
        }
        if (url.pathname === '/lab/worker/drain') {
          draining = true;
          if (active?.status === 'QUEUED') {
            Object.assign(active, { status: 'FAIL', error: 'Démonstration en cours d’arrêt.' });
            active = undefined;
          }
          return reply(res, 200, { busy: Boolean(active) });
        }
        const resultPath = /^\/lab\/worker\/results\/([a-f0-9-]+)$/.exec(url.pathname);
        if (!resultPath) return reply(res, 404, { error: 'Route worker inconnue' });
        const [ , id ] = resultPath;
        if (active?.id !== id || active.status !== 'RUNNING') {
          return reply(res, jobs.has(id) && ['PASS', 'FAIL'].includes(jobs.get(id).status) ? 200 : 409, {});
        }
        const body = await readBody(req, 512 * 1024);
        if (body === null) return reply(res, 413, { error: 'Résultat trop volumineux' });
        let report;
        try { report = JSON.parse(body); } catch { return reply(res, 400, { error: 'JSON invalide' }); }
        if (active?.id !== id) return reply(res, 409, {});
        const result = report?.result;
        const valid = result?.scenario === active.scenario && Array.isArray(result.assertions);
        const passed = report?.exitCode === 0 && valid && result.status === 'PASS' &&
          result.assertions.length > 0 && result.assertions.every(assertion => assertion?.passed === true);
        jobs.set(id, { ...(valid ? result : {}), id, scenario: active.scenario,
          status: passed ? 'PASS' : 'FAIL', error: passed ? null : (valid && result.error) || 'Le scénario a échoué sans rapport exploitable.' });
        active = undefined;
        return reply(res, 200, {});
      }
      if (!['GET', 'HEAD'].includes(req.method) && req.headers.origin !== origin) {
        return reply(res, 403, { error: 'Origine locale requise' });
      }
      if (req.method === 'GET' && url.pathname === '/lab/scenarios') {
        return reply(res, 200, manifest.scenarios);
      }
      if (req.method === 'GET' && url.pathname === '/lab/status') {
        return reply(res, 200, { busy: Boolean(active), workerReady: !draining && Date.now() - lastPoll < 10000 });
      }
      const start = /^\/lab\/scenarios\/([a-z.-]+)$/.exec(url.pathname);
      if (req.method === 'POST' && start) {
        if (req.headers['x-skim-runner'] !== '1') return reply(res, 403, { error: 'En-tête Demo Lab requis' });
        if (!manifest.scenarios.some(scenario => scenario.id === start[1])) return reply(res, 404, { error: 'Scénario inconnu' });
        if (active) return reply(res, 409, { error: 'Un scénario est déjà en cours' });
        if (draining || Date.now() - lastPoll >= 10000) return reply(res, 503, { error: 'Worker PowerShell indisponible' });
        const id = randomUUID();
        active = { id, scenario: start[1], status: 'QUEUED' };
        jobs.set(id, active);
        if (jobs.size > 24) jobs.delete(jobs.keys().next().value);
        return reply(res, 202, active);
      }
      const job = /^\/lab\/results\/([a-f0-9-]+)$/.exec(url.pathname);
      if (req.method === 'GET' && job) return reply(res, jobs.has(job[1]) ? 200 : 404, jobs.get(job[1]) || { error: 'Exécution inconnue' });
      if (url.pathname.startsWith('/api/v1/') && ['GET', 'POST', 'PUT', 'DELETE'].includes(req.method)) {
        const body = await readBody(req, 65536);
        if (body === null) return reply(res, 413, { error: 'Requête trop volumineuse' });
        const headers = { Accept: 'application/json' };
        for (const name of ['content-type', 'idempotency-key']) if (req.headers[name]) headers[name] = req.headers[name];
        const upstream = await fetch(gateway + url.pathname + url.search, { method: req.method, headers,
          body: body.length ? body : undefined, signal: AbortSignal.timeout(16000) });
        const outgoing = {};
        for (const name of ['content-type', 'location', 'retry-after']) {
          if (upstream.headers.has(name)) outgoing[name] = upstream.headers.get(name);
        }
        res.writeHead(upstream.status, outgoing);
        return res.end(Buffer.from(await upstream.arrayBuffer()));
      }
      if (!['GET', 'HEAD'].includes(req.method)) return reply(res, 405, { error: 'Méthode non disponible' });
      const relative = url.pathname === '/' ? 'index.html' : decodeURIComponent(url.pathname).slice(1);
      const file = path.resolve(directory, relative);
      if (!file.startsWith(path.resolve(directory) + path.sep)) return reply(res, 403, { error: 'Chemin interdit' });
      try {
        const data = await readFile(file);
        res.writeHead(200, { 'Content-Type': contentTypes[path.extname(file)] || 'application/octet-stream' });
        return res.end(req.method === 'HEAD' ? undefined : data);
      } catch {
        return reply(res, 404, { error: 'Ressource inconnue. Exécuter npm run build.' });
      }
    } catch {
      if (!res.headersSent) reply(res, 503, { error: 'Service local indisponible' });
      else res.end();
    }
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const port = Number(process.env.SKIM_FRONTEND_PORT || 13000);
  const workerToken = (await readFile(process.env.SKIM_WORKER_TOKEN_FILE || '/run/secrets/skim_worker', 'utf8')).trim();
  createRunner({ port, workerToken, gateway: process.env.SKIM_GATEWAY_URL })
    .listen(Number(process.env.SKIM_LISTEN_PORT || port), process.env.SKIM_LISTEN_HOST || '127.0.0.1');
}
