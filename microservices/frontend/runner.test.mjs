import assert from 'node:assert/strict';
import { once } from 'node:events';
import test from 'node:test';
import { createRunner } from './runner.mjs';

test('runner requires local origin and accepts only predefined local scripts', async () => {
  const port = 31983;
  const base = 'http://127.0.0.1:' + port;
  let invocation;
  const server = createRunner({ port, launch(executable, args, options, done) {
    invocation = { executable, args, options };
    setImmediate(() => done(null, JSON.stringify({ scenario:'school.course-instructor', status:'PASS', assertions:[] })));
  }});
  server.listen(port, '127.0.0.1');
  await once(server, 'listening');
  try {
    const route = base + '/lab/scenarios/school.course-instructor';
    assert.equal((await fetch(route,{method:'POST',headers:{Origin:'https://example.test','X-Skim-Runner':'1'}})).status,403);
    assert.equal((await fetch(route,{method:'POST',headers:{Origin:base}})).status,403);
    assert.equal((await fetch(base+'/lab/scenarios/something-else',{method:'POST',headers:{Origin:base,'X-Skim-Runner':'1'}})).status,404);
    assert.equal(invocation, undefined);
    const response = await fetch(route,{method:'POST',headers:{Origin:base,'X-Skim-Runner':'1'}});
    assert.equal(response.status,202);
    const launched = await response.json();
    assert.equal(invocation.executable,'powershell.exe');
    assert.ok(invocation.args.some(value=>value.endsWith('Invoke-SkimScenario.ps1')));
    assert.equal((await (await fetch(base+'/lab/results/'+launched.id)).json()).status,'PASS');
  } finally { server.close(); }
});
