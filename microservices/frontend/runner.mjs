import http from 'node:http';
import { execFile } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const scripts = path.resolve(here, '../scripts');
const manifest = JSON.parse(await readFile(path.resolve(here, '../scenarios/manifest.json'), 'utf8'));
const commands = new Map([
  ['skiers.piste-assignment', ['Invoke-SkimScenario.ps1', '-Scenario', 'skiers.piste-assignment']],
  ['school.course-instructor', ['Invoke-SkimScenario.ps1', '-Scenario', 'school.course-instructor']],
  ['registrations.capacity-cqrs', ['Test-SkimRegistration.ps1']],
  ['resilience.piste-faults', ['Test-SkimResilience.ps1']],
  ['pistes.two-instance-balance', ['Test-SkimScale.ps1', ...(process.env.SKIM_DEMO_LOCAL_BUILD === 'true' ? ['-LocalBuild'] : [])]],
  ['observability.distributed-trace', ['Test-SkimObservability.ps1']],
]);
const contentTypes = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png' };

function reply(res, status, body) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(JSON.stringify(body));
}

function extractResult(stdout, scenario) {
  const end = stdout.lastIndexOf('}');
  let start = stdout.indexOf('{');
  while (start >= 0 && start <= end) {
    try {
      const result = JSON.parse(stdout.slice(start, end + 1));
      if (result.scenario === scenario && Array.isArray(result.assertions)) return result;
    } catch {}
    start = stdout.indexOf('{', start + 1);
  }
  return null;
}

export function createRunner({ port = 13000, gatewayPort = 18080, launch = execFile, directory = path.join(here, 'dist') } = {}) {
  if (![port, gatewayPort].every(value => Number.isInteger(value) && value >= 1024 && value <= 65535)) throw new Error('Port invalide');
  const origin = 'http://127.0.0.1:' + port;
  const gateway = 'http://127.0.0.1:' + gatewayPort;
  const jobs = new Map();
  let busy = false;

  return http.createServer(async (req, res) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Referrer-Policy', 'no-referrer');
    res.setHeader('Content-Security-Policy', "default-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'self'");
    try {
      if (req.headers.host !== '127.0.0.1:' + port) return reply(res, 403, { error: 'Hôte local requis' });
      const url = new URL(req.url, origin);
      if (!['GET', 'HEAD'].includes(req.method) && req.headers.origin !== origin) {
        return reply(res, 403, { error: 'Origine locale requise' });
      }
      if (req.method === 'GET' && url.pathname === '/lab/scenarios') {
        return reply(res, 200, manifest.scenarios.filter(scenario => commands.has(scenario.id)));
      }
      if (req.method === 'GET' && url.pathname === '/lab/status') return reply(res, 200, { busy });
      const start = /^\/lab\/scenarios\/([a-z.-]+)$/.exec(url.pathname);
      if (req.method === 'POST' && start) {
        const command = commands.get(start[1]);
        if (!command) return reply(res, 404, { error: 'Scénario inconnu' });
        if (busy) return reply(res, 409, { error: 'Un scénario est déjà en cours' });
        if (req.headers['x-skim-runner'] !== '1') return reply(res, 403, { error: 'En-tête Demo Lab requis' });
        busy = true;
        const id = randomUUID();
        jobs.set(id, { id, scenario: start[1], status: 'RUNNING' });
        if (jobs.size > 24) jobs.delete(jobs.keys().next().value);
        const [script, ...args] = command;
        launch('powershell.exe',
          ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-File', path.join(scripts, script),
            ...args, '-GatewayPort', String(gatewayPort)],
          { cwd: path.resolve(here, '../..'), timeout: 240000, maxBuffer: 512 * 1024, windowsHide: true },
          (error, stdout) => {
            const result = extractResult(stdout, start[1]);
            jobs.set(id, { ...result, id, scenario: start[1],
              status: !error && result?.status === 'PASS' ? 'PASS' : 'FAIL',
              error: result?.error || (error ? 'Le scénario a échoué ou dépassé son délai.' : result ? null : 'Sortie du scénario illisible.') });
            busy = false;
          });
        return reply(res, 202, jobs.get(id));
      }
      const job = /^\/lab\/results\/([a-f0-9-]+)$/.exec(url.pathname);
      if (req.method === 'GET' && job) return reply(res, jobs.has(job[1]) ? 200 : 404, jobs.get(job[1]) || { error: 'Exécution inconnue' });
      if (url.pathname.startsWith('/api/v1/') && ['GET', 'POST', 'PUT', 'DELETE'].includes(req.method)) {
        const chunks = [];
        let size = 0;
        for await (const chunk of req) {
          size += chunk.length;
          if (size > 65536) return reply(res, 413, { error: 'Requête trop volumineuse' });
          chunks.push(chunk);
        }
        const headers = { Accept: 'application/json' };
        for (const name of ['content-type', 'idempotency-key']) if (req.headers[name]) headers[name] = req.headers[name];
        const upstream = await fetch(gateway + url.pathname + url.search, { method: req.method, headers,
          body: chunks.length ? Buffer.concat(chunks) : undefined, signal: AbortSignal.timeout(16000) });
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
  createRunner({ port, gatewayPort: Number(process.env.SKIM_GATEWAY_PORT || 18080) })
    .listen(port, '127.0.0.1', () => console.log('Station Ski http://127.0.0.1:' + port));
}
