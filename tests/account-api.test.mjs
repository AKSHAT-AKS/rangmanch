// AI-assisted regression tests. Run: node --test tests/account-api.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
const source = await readFile(new URL('../src/main/resources/static/account-api.js', import.meta.url), 'utf8');
const { createAccountApi } = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'));
const ok = (data) => ({ ok: true, status: 200, json: async () => data });
const fail = status => ({ ok: false, status });
const token = value => ok({ headerName: 'X-CSRF-TOKEN', token: value });

test('login refreshes CSRF and mutations use the rotated token', async () => {
  const calls = [];
  const replies = [token('before'), ok(), token('after'), ok(), ok()];
  const api = createAccountApi(async (path, options) => {
    calls.push({ path, ...options });
    return replies.shift();
  });
  await api.login('synthetic', 'test-password');
  await api.save(42);
  await api.remove(42);
  assert.deepEqual(calls.map(c => c.path), ['/account/csrf', '/account/login', '/account/csrf', '/account/watchlist/42', '/account/watchlist/42']);
  assert.equal(calls[1].headers['X-CSRF-TOKEN'], 'before');
  assert.equal(calls[3].headers['X-CSRF-TOKEN'], 'after');
  assert.equal(calls[4].method, 'DELETE');
  for (const c of calls) {
    assert.equal(c.credentials, 'same-origin');
    assert.equal(c.cache, 'no-store');
    assert.equal(c.redirect, 'error');
  }
});

test('403 invalidates cached CSRF without automatically replaying a write', async () => {
  const calls = [];
  const replies = [token('old'), fail(403), token('new'), ok()];
  const api = createAccountApi(async (path, options) => {
    calls.push({ path, ...options });
    return replies.shift();
  });
  await assert.rejects(api.save(1), { status: 403 });
  assert.equal(calls.length, 2);
  await api.save(1);
  assert.equal(calls[3].headers['X-CSRF-TOKEN'], 'new');
});

test('401 invalidates an in-flight read from the same session', async () => {
  let finish;
  const api = createAccountApi(async path => {
    if (path === '/account/watchlist') return new Promise(resolve => { finish = resolve; });
    return fail(401);
  });
  const pending = api.watchlist();
  const rejected = assert.rejects(pending, /Stale account response/);
  await assert.rejects(api.me(), { status: 401 });
  finish(ok([{ id: 1 }]));
  await rejected;
});

test('invalid title IDs never reach the network', async () => {
  const api = createAccountApi(async () => assert.fail('unexpected network request'));
  for (const id of [0, -1, 1.5, '1', Number.MAX_SAFE_INTEGER + 1]) {
    await assert.rejects(api.save(id), TypeError);
    await assert.rejects(api.remove(id), TypeError);
  }
});

test('session invalidation during JSON decoding rejects stale account data', async () => {
  let finish, started;
  const decoding = new Promise(resolve => { started = resolve; });
  const api = createAccountApi(async path => {
    if (path === '/account/watchlist') return {
      ok: true, status: 200,
      json: () => new Promise(resolve => { finish = resolve; started(); })
    };
    return fail(401);
  });
  const pending = api.watchlist();
  const rejected = assert.rejects(pending, /Stale account response/);
  await decoding;
  await assert.rejects(api.me(), { status: 401 });
  finish([{ id: 42 }]);
  await rejected;
});

test('malformed CSRF responses never trigger a mutation', async () => {
  for (const value of [
    null, { headerName: 'Authorization', token: 'synthetic' },
    { headerName: 'X-CSRF-TOKEN', token: '' },
    { headerName: 'X-CSRF-TOKEN', token: 42 }
  ]) {
    const calls = [];
    const api = createAccountApi(async path => {
      calls.push(path);
      return ok(value);
    });
    await assert.rejects(api.save(42), /Invalid CSRF response/);
    assert.deepEqual(calls, ['/account/csrf']);
  }
});

test('same-title writes wait for completion and recover after failure', async () => {
  let finish, started;
  const began = new Promise(resolve => { started = resolve; });
  const methods = [];
  const api = createAccountApi(async (path, options) => {
    if (path === '/account/csrf') return token('synthetic');
    methods.push(options.method);
    if (options.method === 'PUT') return new Promise(resolve => { finish = resolve; started(); });
    return ok();
  });
  const first = api.save(42);
  const rejected = assert.rejects(first, { status: 500 });
  await began;
  const second = api.remove(42);
  await new Promise(resolve => setImmediate(resolve));
  assert.deepEqual(methods, ['PUT']);
  finish(fail(500));
  await rejected;
  await second;
  assert.deepEqual(methods, ['PUT', 'DELETE']);
});

test('queued writes never cross a session invalidation', async () => {
  let finish, started;
  const began = new Promise(resolve => { started = resolve; });
  const methods = [];
  const api = createAccountApi(async (path, options) => {
    if (path === '/account/csrf') return token('synthetic');
    if (path === '/account/me') return fail(401);
    methods.push(options.method);
    return new Promise(resolve => { finish = resolve; started(); });
  });
  const first = assert.rejects(api.save(42), /Stale account response/);
  await began;
  const second = assert.rejects(api.remove(42), /Stale account request/);
  await assert.rejects(api.me(), { status: 401 });
  finish(ok());
  await Promise.all([first, second]);
  assert.deepEqual(methods, ['PUT']);
});

test('authentication transition excludes competing auth and account operations', async () => {
  let finish, started;
  const began = new Promise(resolve => { started = resolve; });
  const calls = [];
  const api = createAccountApi(async (path) => {
    calls.push(path);
    if (path === '/account/csrf') return token('synthetic');
    if (path === '/account/login') return new Promise(resolve => { finish = resolve; started(); });
    return ok({ username: 'synthetic' });
  });
  const login = api.login('synthetic', 'test-password');
  await began;
  await assert.rejects(api.login('other', 'test-password'), /transition already in progress/);
  await assert.rejects(api.logout(), /transition already in progress/);
  await assert.rejects(api.me(), /transition in progress/);
  await assert.rejects(api.watchlist(), /transition in progress/);
  await assert.rejects(api.save(42), /transition in progress/);
  await assert.rejects(api.remove(42), /transition in progress/);
  assert.deepEqual(calls, ['/account/csrf', '/account/login']);
  finish(ok());
  await login;
  assert.deepEqual(await api.me(), { username: 'synthetic' });
});

test('authentication guard releases after a failed login and failed logout', async () => {
  const replies = [token('initial'), fail(500), fail(500), ok({ username: 'synthetic' })];
  const calls = [];
  const api = createAccountApi(async path => {
    calls.push(path);
    return replies.shift();
  });
  await assert.rejects(api.login('synthetic', 'test-password'), { status: 500 });
  await assert.rejects(api.logout(), { status: 500 });
  assert.deepEqual(await api.me(), { username: 'synthetic' });
  assert.deepEqual(calls, ['/account/csrf', '/account/login', '/account/logout', '/account/me']);
});

test('logout drains dispatched writes and rejects queued writes before changing session', async () => {
  let finish, started;
  const began = new Promise(resolve => { started = resolve; });
  const calls = [];
  const api = createAccountApi(async (path, options) => {
    calls.push([path, options.method]);
    if (path === '/account/csrf') return token('synthetic');
    if (options.method === 'PUT') return new Promise(resolve => { finish = resolve; started(); });
    return ok();
  });
  const first = assert.rejects(api.save(42), /Stale account response/);
  await began;
  const queued = assert.rejects(api.remove(42), /Stale account request/);
  const logout = api.logout();
  await assert.rejects(api.save(43), /transition in progress/);
  await new Promise(resolve => setImmediate(resolve));
  assert.deepEqual(calls, [['/account/csrf', undefined], ['/account/watchlist/42', 'PUT']]);
  finish(ok());
  await Promise.all([first, queued, logout]);
  assert.deepEqual(calls, [['/account/csrf', undefined], ['/account/watchlist/42', 'PUT'], ['/account/logout', 'POST']]);
});

test('login drains a failed dispatched write before fetching fresh CSRF', async () => {
  let finish, started;
  const began = new Promise(resolve => { started = resolve; });
  const calls = [];
  let tokens = 0;
  const api = createAccountApi(async (path, options) => {
    calls.push([path, options.method, options.headers?.['X-CSRF-TOKEN']]);
    if (path === '/account/csrf') return token('token-' + (++tokens));
    if (options.method === 'PUT') return new Promise(resolve => { finish = resolve; started(); });
    return ok();
  });
  const first = assert.rejects(api.save(42), /Stale account response/);
  await began;
  const queued = assert.rejects(api.remove(42), /Stale account request/);
  const login = api.login('synthetic', 'test-password');
  await new Promise(resolve => setImmediate(resolve));
  assert.deepEqual(calls.map(c => c[0]), ['/account/csrf', '/account/watchlist/42']);
  finish(fail(500));
  await Promise.all([first, queued, login]);
  assert.deepEqual(calls, [
    ['/account/csrf', undefined, undefined],
    ['/account/watchlist/42', 'PUT', 'token-1'],
    ['/account/csrf', undefined, undefined],
    ['/account/login', 'POST', 'token-2'],
    ['/account/csrf', undefined, undefined]
  ]);
});

const sessionSource = await readFile(new URL('../src/main/resources/static/account-session.js', import.meta.url), 'utf8');
const { createAccountSession } = await import('data:text/javascript;base64,' + Buffer.from(sessionSource).toString('base64'));

test('session publishes identity and membership together after failed login', async () => {
  let finish, started;
  const began = new Promise(resolve => { started = resolve; });
  const identity = { username: 'synthetic' };
  const session = createAccountSession({
    login: async () => { throw new Error('response lost'); },
    me: async () => identity,
    watchlist: () => new Promise(resolve => { finish = resolve; started(); })
  });
  const pending = session.login('synthetic', 'test-password');
  await began;
  assert.deepEqual(session.snapshot(), { phase: 'reconciling', identity: null, membership: null });
  await assert.rejects(session.logout(), /transition in progress/);
  finish([42]);
  assert.deepEqual(await pending, { phase: 'ready', identity, membership: [42] });
});

test('session clears old identity on logout and distinguishes uncertainty from 401', async () => {
  let failure;
  const session = createAccountSession({
    me: async () => { if (failure) throw failure; return { username: 'synthetic' }; },
    watchlist: async () => [42],
    logout: async () => { throw new Error('response lost'); }
  });
  assert.equal((await session.refresh()).phase, 'ready');
  failure = new Error('network unavailable');
  const pending = session.logout();
  assert.deepEqual(session.snapshot(), { phase: 'signing-out', identity: null, membership: null });
  assert.deepEqual(await pending, { phase: 'uncertain', identity: null, membership: null });
  failure = Object.assign(new Error('unauthorized'), { status: 401 });
  assert.deepEqual(await session.refresh(), { phase: 'anonymous', identity: null, membership: null });
});


// Exercise the actual preview script with a minimal DOM/event harness, not a real BFCache.
test('restored preview hides stale membership until pending login and fresh check settle', async () => {
  const html = await readFile(new URL('../src/main/resources/static/account-preview.html', import.meta.url), 'utf8');
  const { runInNewContext } = await import('node:vm');
  const handlers = {};
  const element = () => ({
    hidden: false, disabled: false, value: '', children: [],
    addEventListener(name, fn) { this[name] = fn; },
    replaceChildren() { this.children = []; },
    append(item) { this.children.push(item); }
  });
  const nodes = Object.fromEntries(['login','status','refresh','logout','details','membership'].map(id => [id, element()]));
  const username = element(), password = element();
  nodes.login.elements = Object.assign([username, password, element()], { username, password });
  username.value = 'synthetic';
  password.value = 'test-password';
  let finishLogin, finishRefresh, checks = 0;
  let state = { phase: 'anonymous' };
  const session = {
    snapshot: () => state,
    login: () => new Promise(resolve => { finishLogin = () => {
      state = { phase: 'ready', membership: [42] }; resolve();
    }; }),
    refresh: () => new Promise(resolve => { checks++; finishRefresh = () => {
      state = { phase: 'anonymous' }; resolve();
    }; })
  };
  const script = html.match(/<script type="module">([\s\S]*?)<\/script>/)[1]
    .replace(/^import .*;$/gm, '');
  runInNewContext(script, {
    createAccountApi: () => ({}), createAccountSession: () => session,
    document: { querySelector: selector => nodes[selector.slice(1)], createElement: element },
    window: { addEventListener: (name, fn) => { handlers[name] = fn; } }
  });
  nodes.login.submit({ preventDefault() {} });
  assert.equal(password.value, '');
  handlers.pagehide();
  assert.equal(nodes.refresh.disabled, true);
  assert.equal(nodes.logout.disabled, true);
  for (const control of nodes.login.elements) assert.equal(control.disabled, true);
  assert.equal(nodes.details.hidden, true);
  assert.equal(nodes.membership.children.length, 0);
  handlers.pageshow({ persisted: true });
  assert.equal(checks, 0);
  assert.equal(nodes.details.hidden, true);
  finishLogin();
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(checks, 1);
  assert.equal(nodes.details.hidden, true);
  assert.equal(nodes.membership.children.length, 0);
  assert.equal(nodes.logout.disabled, true);
  assert.equal(nodes.refresh.disabled, true);
  finishRefresh();
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(nodes.status.textContent, 'Not signed in.');
  assert.equal(nodes.refresh.disabled, false);
  assert.equal(nodes.details.hidden, true);
});

test('partial membership failure never publishes authenticated identity', async () => {
  let failRead = false;
  const session = createAccountSession({
    me: async () => ({ accountId: 7 }),
    watchlist: async () => {
      if (failRead) throw Object.assign(new Error('unavailable'), { status: 503 });
      return [42];
    }
  });
  assert.equal((await session.refresh()).phase, 'ready');
  failRead = true;
  assert.deepEqual(await session.refresh(), {
    phase: 'uncertain', identity: null, membership: null
  });
  failRead = false;
  assert.deepEqual(await session.refresh(), {
    phase: 'ready', identity: { accountId: 7 }, membership: [42]
  });
});
