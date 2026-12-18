import { createContext, useContext, useMemo, useState } from "react";
import { api } from "../api/client";

const AuthContext = createContext(null);

function storeSession(result) {
  const user = {
    id: result.userId ?? result.id,
    name: result.name || result.email?.split("@")[0] || "SunShare user",
    email: result.email,
    role: result.role,
  };
  localStorage.setItem("sunshare_token", result.token);
  localStorage.setItem("sunshare_user", JSON.stringify(user));
  return user;
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const token = localStorage.getItem("sunshare_token");
    const saved = localStorage.getItem("sunshare_user");
    if (!token || !saved) return null;
    try {
      return JSON.parse(saved);
    } catch {
      localStorage.removeItem("sunshare_user");
      localStorage.removeItem("sunshare_token");
      return null;
    }
  });

  const value = useMemo(() => ({
    user,
    async login(email, password) {
      const { data } = await api.post("/auth/login", { email, password });
      setUser(storeSession(data));
    },
    async register(name, email, password) {
      const { data } = await api.post("/auth/register", {
        name,
        email,
        password,
        role: "PROSUMER",
      });
      setUser(storeSession(data));
    },
    updateProfile(result) {
      setUser(storeSession(result));
    },
    async createRoleAccount(role, name, email, password) {
      const endpoint = role === "MEMBER"
        ? "/auth/community-members"
        : "/auth/coordinators";
      return api.post(endpoint, { name, email, password });
    },
    logout() {
      localStorage.removeItem("sunshare_token");
      localStorage.removeItem("sunshare_user");
      setUser(null);
    },
  }), [user]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used within AuthProvider");
  return context;
}
