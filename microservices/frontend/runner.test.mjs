import assert from 'node:assert/strict';
import { once } from 'node:events';
import test from 'node:test';
import { createRunner } from './runner.mjs';

const port = 31983;
const base = `http://127.0.0.1:${port}`;
const workerToken = 'a'.repeat(64);
const scenario = 'school.course-instructor';
const start = `/lab/scenarios/${scenario}`;
const browser = { Origin: base, 'X-Skim-Runner': '1' };
const worker = { Authorization: `Bearer ${workerToken}` };
const post = (path, headers, body) => fetch(base + path, { method: 'POST', headers, body });

test('browser requests require local origin, a listed scenario and a connected worker', async t => {
  const server = createRunner({ port, workerToken }).listen(port, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => server.close());

  assert.equal((await post(start, { ...browser, Origin: 'https://example.test' })).status, 403);
  assert.equal((await post(start, { Origin: base })).status, 403);
  assert.equal((await post('/lab/scenarios/arbitrary-program', browser)).status, 404);
  assert.equal((await post(start, browser)).status, 503);
  assert.equal((await post('/lab/worker/poll', browser)).status, 403);
  assert.equal((await post('/lab/worker/poll', { ...worker, Origin: base })).status, 403);

  assert.equal((await post('/lab/worker/poll', worker)).status, 200);
  const queued = await post(start, browser, JSON.stringify({ command: 'unrecognized' }));
  assert.equal(queued.status, 202);
  const { id } = await queued.json();
  assert.equal((await post(start, browser)).status, 409);
  assert.deepEqual(await (await post('/lab/worker/poll', worker)).json(), { job: { id, scenario, status: 'RUNNING' } });
  assert.deepEqual(await (await post('/lab/worker/poll', worker)).json(), { stop: false });

  const report = JSON.stringify({ exitCode: 1, result: { scenario, status: 'PASS', assertions: [{ passed: true }] } });
  assert.equal((await post(`/lab/worker/results/${id}`, browser, report)).status, 403);
  assert.equal((await post('/lab/worker/results/00000000-0000-0000-0000-000000000000', worker, report)).status, 409);
  assert.equal((await post(`/lab/worker/results/${id}`, worker, report)).status, 200);
  assert.equal((await (await fetch(`${base}/lab/results/${id}`)).json()).status, 'FAIL');
});

test('worker can report a verified pass and drain without abandoning an active scenario', async t => {
  const port = 31984;
  const base = `http://127.0.0.1:${port}`;
  const browser = { Origin: base, 'X-Skim-Runner': '1' };
  const post = (path, headers, body) => fetch(base + path, { method: 'POST', headers, body });
  const server = createRunner({ port, workerToken }).listen(port, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => server.close());

  await post('/lab/worker/poll', worker);
  const { id } = await (await post(start, browser)).json();
  await post('/lab/worker/poll', worker);
  assert.deepEqual(await (await post('/lab/worker/drain', worker)).json(), { busy: true });
  const report = JSON.stringify({ exitCode: 0, result: { scenario, status: 'PASS', assertions: [{ passed: true }] } });
  assert.equal((await post(`/lab/worker/results/${id}`, worker, report)).status, 200);
  assert.equal((await (await fetch(`${base}/lab/results/${id}`)).json()).status, 'PASS');
  assert.deepEqual(await (await post('/lab/worker/poll', worker)).json(), { stop: true });
  assert.equal((await post(start, browser)).status, 503);
});
