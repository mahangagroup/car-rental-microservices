import axios from "axios";

// In production the frontend is served as a static bundle in users' browsers,
// which have no access to Railway's private network. All API traffic must go
// through the public gateway. VITE_API_BASE_URL is set to https://drivemcr.com
// in the Railway frontend service environment. The local dev Vite proxy
// (vite.config.ts → /api → localhost:8080) handles development automatically
// when this variable is left unset.
const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? "",
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem("accessToken");
  if (token) {
    config.headers = config.headers ?? {};
    config.headers["Authorization"] = `Bearer ${token}`;
  }
  return config;
});

// Force re-login for tokens issued without roles (old refresh bug): clear them so the user signs in again
(() => {
  try {
    const t = localStorage.getItem("accessToken");
    if (!t) return;
    const part = t.split(".")[1];
    if (!part) return;
    const payload = JSON.parse(atob(part.replace(/-/g, "+").replace(/_/g, "/")));
    if (!Array.isArray(payload.roles) || payload.roles.length === 0) {
      localStorage.removeItem("accessToken");
      localStorage.removeItem("refreshToken");
    }
  } catch { /* unreadable token: leave it, the normal 401 flow handles it */ }
})();

let isRefreshing = false;
let failedQueue: Array<{ resolve: (token: string) => void; reject: (err: any) => void }> = [];

const processQueue = (error: any, token: string | null = null) => {
  failedQueue.forEach(p => error ? p.reject(error) : p.resolve(token!));
  failedQueue = [];
};

api.interceptors.response.use(
  response => response,
  async error => {
    const original = error.config;
    if (error.response?.status === 401 && !original._retry) {
      if (isRefreshing) {
        return new Promise((resolve, reject) => {
          failedQueue.push({ resolve, reject });
        }).then(token => {
          original.headers["Authorization"] = "Bearer " + token;
          return api(original);
        }).catch(err => Promise.reject(err));
      }

      original._retry = true;
      isRefreshing = true;

      const refreshToken = localStorage.getItem("refreshToken");
      if (!refreshToken) {
        isRefreshing = false;
        localStorage.removeItem("accessToken");
        localStorage.removeItem("refreshToken");
        window.location.href = "/login?session=expired";
        return Promise.reject(error);
      }

      try {
        const res = await axios.post(
          (import.meta.env.VITE_API_BASE_URL ?? "") + "/api/auth/refresh",
          { refreshToken }
        );
        const newToken = res.data.accessToken;
        localStorage.setItem("accessToken", newToken);
        if (res.data.refreshToken) localStorage.setItem("refreshToken", res.data.refreshToken);
        api.defaults.headers.common["Authorization"] = "Bearer " + newToken;
        processQueue(null, newToken);
        original.headers["Authorization"] = "Bearer " + newToken;
        return api(original);
      } catch (refreshError) {
        processQueue(refreshError, null);
        localStorage.removeItem("accessToken");
        localStorage.removeItem("refreshToken");
        window.location.href = "/login?session=expired";
        return Promise.reject(refreshError);
      } finally {
        isRefreshing = false;
      }
    }
    return Promise.reject(error);
  }
);

export default api;
