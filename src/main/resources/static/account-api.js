// AI-assisted opt-in account client; does not modify the anonymous demo.
export function createAccountApi(fetcher = globalThis.fetch.bind(globalThis)) {
  let generation = 0;
  let csrf = null;
  let authPending = false;
  async function exclusiveAuth(operation) {
    if (authPending) throw new Error("Account transition already in progress");
    authPending = true;
    try { return await operation(); }
    finally { authPending = false; }
  }
  const itemQueues = new Map();
  async function request(path, options = {}, epoch = generation) {
    const response = await fetcher(path, {
      ...options, credentials: "same-origin", cache: "no-store", redirect: "error"
    });
    if (epoch !== generation) throw new Error("Stale account response");
    if (!response.ok) {
      if (response.status === 401) { generation++; csrf = null; }
      if (response.status === 403) csrf = null;
      const error = new Error("Account request failed: " + response.status);
      error.status = response.status;
      throw error;
    }
    return response;
  }
  async function token(epoch) {
    if (csrf) return csrf;
    const response = await request("/account/csrf", {}, epoch);
    const value = await response.json();
    if (epoch !== generation) throw new Error("Stale account response");
    if (!value || typeof value.headerName !== "string" ||
        !/^X-[A-Za-z0-9-]+$/i.test(value.headerName) ||
        typeof value.token !== "string" || !value.token)
      throw new Error("Invalid CSRF response");
    csrf = value;
    return value;
  }
  async function mutate(path, method, body, epoch) {
    const value = await token(epoch);
    if (epoch !== generation) throw new Error("Stale account request");
    const headers = { [value.headerName]: value.token };
    if (body !== undefined) headers["Content-Type"] = "application/x-www-form-urlencoded";
    await request(path, { method, headers, body }, epoch);
  }
  async function read(path) {
    if (authPending) throw new Error("Account transition in progress");
    const epoch = generation;
    const response = await request(path, {}, epoch);
    const data = await response.json();
    if (epoch !== generation) throw new Error("Stale account response");
    return data;
  }
  function itemPath(id) {
    if (!Number.isSafeInteger(id) || id <= 0) throw new TypeError("Invalid title ID");
    return "/account/watchlist/" + id;
  }
  async function queueItem(id, method) {
    if (authPending) throw new Error("Account transition in progress");
    const path = itemPath(id);
    const epoch = generation;
    const previous = itemQueues.get(path) || Promise.resolve();
    const pending = previous.catch(() => {}).then(() => {
      if (epoch !== generation) throw new Error("Stale account request");
      return mutate(path, method, undefined, epoch);
    });
    itemQueues.set(path, pending);
    try { await pending; }
    finally { if (itemQueues.get(path) === pending) itemQueues.delete(path); }
  }
  return {
    login: (username, password) => exclusiveAuth(async () => {
      const epoch = ++generation;
      csrf = null;
      // Drain dispatched writes before changing the browser session.
      await Promise.allSettled([...itemQueues.values()]);
      await mutate("/account/login", "POST",
        new URLSearchParams({ username, password }), epoch);
      csrf = null;
      await token(epoch);
    }),
    logout: () => exclusiveAuth(async () => {
      const epoch = ++generation;
      await Promise.allSettled([...itemQueues.values()]);
      try { await mutate("/account/logout", "POST", undefined, epoch); }
      finally { if (epoch === generation) { generation++; csrf = null; } }
    }),
    me: () => read("/account/me"),
    watchlist: () => read("/account/watchlist"),
    save: id => queueItem(id, "PUT"),
    remove: id => queueItem(id, "DELETE")
  };
}
