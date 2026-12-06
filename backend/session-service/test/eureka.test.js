import test from 'node:test';
import assert from 'node:assert/strict';
import { construireInstance, demarrerEnregistrementEureka } from '../src/eureka.js';

test('construireInstance : format attendu par Eureka', () => {
  const i = construireInstance({ nom: 'session-service', port: 8087 });
  assert.equal(i.app, 'SESSION-SERVICE');
  assert.equal(i.vipAddress, 'session-service');
  assert.equal(i.status, 'UP');
  assert.equal(i.port.$, 8087);
  assert.equal(i.healthCheckUrl, 'http://localhost:8087/health');
});

test("enregistrement : POST /apps/{APP}, puis battement PUT, puis DELETE à l'arrêt", async () => {
  const appels = [];
  const fetchFn = async (url, opts = {}) => {
    appels.push({ url, methode: opts.method, corps: opts.body });
    return { status: opts.method === 'POST' ? 204 : 200 };
  };
  const silencieux = { log() {}, warn() {} };
  const r = demarrerEnregistrementEureka({
    nom: 'trust-service', port: 8088, env: { EUREKA_URL: 'http://eureka:8761/eureka/' },
    fetchFn, intervalleMs: 20, log: silencieux,
  });
  await new Promise((ok) => setTimeout(ok, 90));
  await r.arreter();
  assert.equal(appels[0].methode, 'POST');
  assert.equal(appels[0].url, 'http://eureka:8761/eureka/apps/TRUST-SERVICE');
  assert.equal(JSON.parse(appels[0].corps).instance.app, 'TRUST-SERVICE');
  assert.ok(appels.some((a) => a.methode === 'PUT' && a.url.endsWith('/localhost%3Atrust-service%3A8088')));
  assert.equal(appels.at(-1).methode, 'DELETE');
});

test('EUREKA_ENABLED=false : aucun appel réseau', async () => {
  let n = 0;
  const r = demarrerEnregistrementEureka({ nom: 'x', port: 1, env: { EUREKA_ENABLED: 'false' }, fetchFn: async () => { n++; return { status: 204 }; } });
  await r.arreter();
  assert.equal(n, 0);
});

test('Eureka injoignable : ne fait pas planter le service', async () => {
  const r = demarrerEnregistrementEureka({
    nom: 'x', port: 1, env: {}, fetchFn: async () => { throw new Error('ECONNREFUSED'); },
    intervalleMs: 1000, log: { log() {}, warn() {} },
  });
  await new Promise((ok) => setTimeout(ok, 20));
  await r.arreter();
});
