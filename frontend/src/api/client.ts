import axios from "axios";

const gatewayUrl = import.meta.env.VITE_GATEWAY_URL || window.location.origin;

const api = axios.create({
  baseURL: gatewayUrl,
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
