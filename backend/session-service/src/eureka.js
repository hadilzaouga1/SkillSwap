// Enregistrement d'un service Node dans Eureka (API REST d'Eureka, sans dépendance).
// Activé par défaut ; désactiver avec EUREKA_ENABLED=false. Adresse : EUREKA_URL (défaut http://localhost:8761/eureka).
// Le service apparaît dans le tableau de bord Eureka (http://localhost:8761) et reçoit un battement de cœur toutes les 30 s.

export function construireInstance({ nom, port, hote = 'localhost' }) {
  const app = nom.toUpperCase();
  const base = `http://${hote}:${port}`;
  return {
    instanceId: `${hote}:${nom}:${port}`,
    hostName: hote,
    app,
    ipAddr: hote === 'localhost' ? '127.0.0.1' : hote,
    vipAddress: nom,
    secureVipAddress: nom,
    status: 'UP',
    port: { $: Number(port), '@enabled': 'true' },
    securePort: { $: 443, '@enabled': 'false' },
    homePageUrl: `${base}/`,
    statusPageUrl: `${base}/health`,
    healthCheckUrl: `${base}/health`,
    dataCenterInfo: { '@class': 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo', name: 'MyOwn' },
    metadata: { langage: 'node' },
  };
}

export function demarrerEnregistrementEureka({ nom, port, env = process.env, fetchFn = fetch, intervalleMs = 30000, log = console }) {
  if (env.EUREKA_ENABLED === 'false') return { arreter: async () => {} };
  const url = (env.EUREKA_URL || 'http://localhost:8761/eureka').replace(/\/+$/, '');
  const instance = construireInstance({ nom, port, hote: env.EUREKA_INSTANCE_HOST || 'localhost' });
  const cible = `${url}/apps/${instance.app}`;
  let minuteur = null;
  let enregistre = false;

  async function enregistrer() {
    try {
      const rep = await fetchFn(cible, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ instance }),
      });
      enregistre = rep.status >= 200 && rep.status < 300;
      if (enregistre) log.log(`[${nom}] enregistré dans Eureka (${url})`);
      else log.warn(`[${nom}] Eureka a refusé l'enregistrement : HTTP ${rep.status}`);
    } catch (e) {
      enregistre = false;
      log.warn(`[${nom}] Eureka injoignable (${e.message}), nouvel essai dans ${intervalleMs / 1000} s`);
    }
  }

  async function battement() {
    if (!enregistre) return enregistrer();
    try {
      const rep = await fetchFn(`${cible}/${encodeURIComponent(instance.instanceId)}`, { method: 'PUT' });
      if (rep.status === 404) await enregistrer(); // Eureka a oublié l'instance
    } catch {
      enregistre = false;
    }
  }

  enregistrer();
  minuteur = setInterval(battement, intervalleMs);
  minuteur.unref?.();

  async function arreter() {
    clearInterval(minuteur);
    if (!enregistre) return;
    try {
      await fetchFn(`${cible}/${encodeURIComponent(instance.instanceId)}`, { method: 'DELETE' });
    } catch {
      /* arrêt : on ignore */
    }
  }
  for (const sig of ['SIGINT', 'SIGTERM']) {
    process.once(sig, () => arreter().finally(() => process.exit(0)));
  }
  return { arreter };
}
