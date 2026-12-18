import axios from "axios";

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || "http://localhost:8080/api",
  headers: { "Content-Type": "application/json" },
  timeout: 15000,
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem("sunshare_token");
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem("sunshare_token");
      localStorage.removeItem("sunshare_user");
      if (window.location.pathname !== "/login") {
        window.location.assign("/login?expired=1");
      }
    }
    return Promise.reject(error);
  },
);

export function errorMessage(error, fallback = "Something went wrong.") {
  const responseMessage = error.response?.data?.detail
    || error.response?.data?.message
    || error.response?.data?.title;
  if (typeof responseMessage === "string") return responseMessage;
  if (Array.isArray(error.response?.data?.errors)) {
    return error.response.data.errors.map((item) => item.defaultMessage || item.message || String(item)).join(", ");
  }
  return error.message || fallback;
}
