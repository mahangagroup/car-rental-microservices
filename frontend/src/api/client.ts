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

export default api;
