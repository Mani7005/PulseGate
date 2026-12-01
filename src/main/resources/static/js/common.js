// Shared helpers for every page.
const PG = {
  csrf() {
    const token = document.querySelector('meta[name="_csrf"]');
    const header = document.querySelector('meta[name="_csrf_header"]');
    return token && header ? { [header.content]: token.content } : {};
  },

  async api(path, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    let res;
    try {
      res = await fetch(path, {
        ...options,
        headers: {
          'Content-Type': 'application/json',
          ...(method === 'GET' ? {} : PG.csrf()),
          ...(options.headers || {}),
        },
      });
    } catch {
      const err = new Error("Can't reach the server. Check your connection and that the app is running.");
      err.status = 0;
      throw err;
    }
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch { data = null; }
    if (!res.ok) {
      const err = new Error((data && (data.detail || data.title)) || `Request failed (${res.status})`);
      err.status = res.status;
      err.code = data && data.code;
      throw err;
    }
    return data;
  },

  rupees(n) {
    return '₹' + Number(n).toLocaleString('en-IN');
  },

  escape(value) {
    const div = document.createElement('div');
    div.textContent = value == null ? '' : String(value);
    return div.innerHTML;
  },
};
