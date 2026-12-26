// AI-assisted session controller; intentionally not wired into the public demo.
export function createAccountSession(api) {
  let epoch = 0;
  let busy = false;
  let state = Object.freeze({ phase: "uncertain", identity: null, membership: null });
  function publish(phase, identity = null, membership = null) {
    state = Object.freeze({ phase, identity, membership });
    return state;
  }
  async function reconcile(current) {
    publish("reconciling");
    try {
      const identity = await api.me();
      const membership = await api.watchlist();
      if (current === epoch) publish("ready", identity, membership);
    } catch (error) {
      if (current === epoch) publish(error?.status === 401 ? "anonymous" : "uncertain");
    }
    return state;
  }
  async function transition(phase, operation) {
    if (busy) throw new Error("Account transition in progress");
    busy = true;
    const current = ++epoch;
    publish(phase);
    try {
      // A rejected authentication request does not establish session identity.
      if (operation) {
        try { await operation(); } catch { /* reconcile actual session below */ }
      }
      return await reconcile(current);
    } finally {
      busy = false;
    }
  }
  return Object.freeze({
    snapshot: () => state,
    refresh: () => transition("reconciling"),
    login: (username, password) =>
      transition("authenticating", () => api.login(username, password)),
    logout: () => transition("signing-out", () => api.logout())
  });
}
