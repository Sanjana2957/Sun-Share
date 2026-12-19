import { useCallback, useEffect, useState } from "react";
import {
  Activity, AlertTriangle, ArrowUpRight, BarChart3, Bell, Check, ChevronDown,
  ChevronLeft, ChevronRight, CircleHelp, ClipboardCheck, CloudSun, Home, Leaf, LogOut, Menu,
  MessageSquareText, Moon, Pencil, Plus, Search, Settings2, ShieldCheck, Sun,
  Save, Trash2, Users, X, Zap,
} from "lucide-react";
import {
  Area, AreaChart, Bar, BarChart, CartesianGrid, ComposedChart, Legend, Line,
  ResponsiveContainer, Tooltip, XAxis, YAxis,
} from "recharts";
import { api, errorMessage } from "../api/client";
import { useAuth } from "../context/AuthContext";
import { useTheme } from "../context/ThemeContext";
import LiveEnergyMonitoring from "../components/LiveEnergyMonitoring";

const EMPTY = {
  installations: [], readings: [], devices: [], notifications: [], posts: [], reviews: [],
  community: { totalEnergyGenerated: 0, totalEnergyConsumed: 0, energyDifference: 0 },
};

const roleTitles = {
  PROSUMER: "Prosumer workspace",
  MEMBER: "Community member",
  COORDINATOR: "Coordinator console",
};

const menus = {
  PROSUMER: [
    ["Overview", Home], ["Group installations", Sun], ["Live Energy Monitoring", CloudSun], ["Energy readings", Activity],
    ["My devices", Zap], ["Notifications", Bell],
    ["Profile & accounts", Settings2],
  ],
  MEMBER: [
    ["Overview", Home], ["Group installations", Sun], ["Group analytics", BarChart3],
    ["Community", MessageSquareText], ["Profile & accounts", Settings2],
  ],
  COORDINATOR: [
    ["Overview", Home], ["Reading review", ClipboardCheck],
    ["Community reports", Activity],
    ["Profile & accounts", Settings2],
  ],
};

function localDate(date = new Date()) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function number(value) {
  return Number(value || 0);
}

function formatEnergy(value) {
  return `${number(value).toLocaleString(undefined, { maximumFractionDigits: 1 })} kWh`;
}

function friendlyDate(value) {
  if (!value) return "—";
  return new Date(`${String(value).slice(0, 10)}T12:00:00`).toLocaleDateString(undefined, {
    day: "numeric", month: "short", year: "numeric",
  });
}

function chartGroups(rows, period, mapRow) {
  const grouped = new Map();
  rows.forEach((row) => {
    const rawDate = String(row.readingDate || row.date).slice(0, 10);
    const date = new Date(`${rawDate}T12:00:00`);
    const key = period === "monthly"
      ? rawDate.slice(0, 7)
      : period === "weekly"
        ? (() => {
          const monday = new Date(date);
          monday.setDate(date.getDate() - ((date.getDay() + 6) % 7));
          return localDate(monday);
        })()
        : rawDate;
    const current = grouped.get(key) || { date: key, generated: 0, consumed: 0 };
    const values = mapRow(row);
    current.generated += values.generated;
    current.consumed += values.consumed;
    grouped.set(key, current);
  });
  return Array.from(grouped.values()).map((item) => ({
    ...item,
    date: period === "monthly"
      ? new Date(`${item.date}-01T12:00:00`).toLocaleDateString(undefined, { month: "short", year: "2-digit" })
      : period === "weekly"
        ? `Week of ${item.date.slice(5)}`
        : item.date.slice(5),
  }));
}

function ChartTooltip({ active, payload, label }) {
  if (!active || !payload?.length) return null;
  return (
    <div className="chart-tooltip">
      <strong>{label}</strong>
      {payload.map((point) => (
        <span key={point.dataKey} style={{ color: point.color }}>
          {point.name}: {formatEnergy(point.value)}
        </span>
      ))}
    </div>
  );
}

function StatCard({ title, value, note, icon: Icon, tone = "green" }) {
  return (
    <article className={`stat-card stat-card-${tone}`}>
      <div className="stat-card-top">
        <span className={`stat-icon ${tone}`}><Icon size={18} /></span>
        <span className="stat-note">{note}</span>
      </div>
      <span className="stat-label">{title}</span>
      <strong className="stat-value">{value}</strong>
    </article>
  );
}

function SectionTitle({ eyebrow, title, description, action, className = "" }) {
  return (
    <div className={`section-title ${className}`.trim()}>
      <div>
        {eyebrow && <span className="eyebrow">{eyebrow}</span>}
        <h2>{title}</h2>
        {description && <p>{description}</p>}
      </div>
      {action}
    </div>
  );
}

function EmptyState({ icon: Icon = CircleHelp, title, children }) {
  return (
    <div className="empty-state">
      <span className="empty-icon"><Icon size={22} /></span>
      <strong>{title}</strong>
      {children && <p>{children}</p>}
    </div>
  );
}

function StatusBadge({ status }) {
  const normalized = (status || "PENDING").toLowerCase();
  return <span className={`status-badge ${normalized}`}>{status || "PENDING"}</span>;
}

export default function DashboardPage() {
  const { user, logout, updateProfile } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const [section, setSection] = useState("Overview");
  const [data, setData] = useState(EMPTY);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [errors, setErrors] = useState([]);
  const [notice, setNotice] = useState(null);
  const [selectedInstallation, setSelectedInstallation] = useState("");
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false);
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const refresh = useCallback(async (background = false) => {
    background ? setRefreshing(true) : setLoading(true);
    setErrors([]);
    const tasks = [
      ["installations", user.role === "COORDINATOR"
        ? Promise.resolve({ data: [] })
        : api.get("/installations"), []],
      ["readings", api.get("/energy-readings"), []],
      ["community", user.role === "PROSUMER"
        ? Promise.resolve({ data: EMPTY.community })
        : api.get("/community-stats"), EMPTY.community],
    ];
    if (user.role === "PROSUMER") {
      tasks.push(["notifications", api.get("/notifications"), []]);
    }
    if (user.role === "MEMBER") {
      tasks.push(["posts", api.get("/community-posts"), []]);
    }
    if (user.role === "PROSUMER") {
      tasks.push(["devices", api.get("/electronic-devices"), []]);
    }
    if (user.role === "COORDINATOR") {
      tasks.push(["reviews", api.get("/reading-reviews"), []]);
    }
    const results = await Promise.all(tasks.map(async ([key, request, fallback]) => {
      try {
        const response = await request;
        return [key, response.data ?? fallback, null];
      } catch (error) {
        return [key, fallback, `${key}: ${errorMessage(error)}`];
      }
    }));
    const next = { ...EMPTY };
    const nextErrors = [];
    for (const [key, value, error] of results) {
      next[key] = value;
      if (error) nextErrors.push(error);
    }
    setData(next);
    setErrors(nextErrors);
    if (!selectedInstallation && next.installations[0]) {
      setSelectedInstallation(String(next.installations[0].id));
    }
    setLoading(false);
    setRefreshing(false);
  }, [selectedInstallation, user.role]);

  useEffect(() => { refresh(); }, [refresh]);

  const runAction = useCallback(async (action, successMessage) => {
    setNotice(null);
    try {
      await action();
      setNotice({ type: "success", text: successMessage });
      await refresh(true);
      return true;
    } catch (error) {
      setNotice({ type: "error", text: errorMessage(error) });
      return false;
    }
  }, [refresh]);

  const activeInstallation = data.installations.find(
    (installation) => String(installation.id) === selectedInstallation,
  ) || data.installations[0];
  const approvedReadings = data.readings.filter((reading) => reading.status === "APPROVED");
  const personalGenerated = approvedReadings.reduce((sum, item) => sum + number(item.energyGenerated), 0);
  const personalConsumed = approvedReadings.reduce((sum, item) => sum + number(item.energyConsumed), 0);
  const readingsUnavailable = errors.some((error) => error.startsWith("readings:"));
  const communityUnavailable = errors.some((error) => error.startsWith("community:"));
  const [installationStats, setInstallationStats] = useState(null);
  const [installationStatsError, setInstallationStatsError] = useState("");

  useEffect(() => {
    let active = true;
    setInstallationStats(null);
    setInstallationStatsError("");
    if (user.role !== "MEMBER" || !activeInstallation) return () => { active = false; };
    api.get(`/community-stats/installation/${activeInstallation.id}`)
      .then(({ data: stats }) => { if (active) setInstallationStats(stats); })
      .catch((error) => { if (active) setInstallationStatsError(errorMessage(error)); });
    return () => { active = false; };
  }, [activeInstallation?.id, user.role]);

  const reportedGenerated = user.role === "PROSUMER"
    ? (readingsUnavailable ? null : personalGenerated)
    : (communityUnavailable ? null : number(data.community.totalEnergyGenerated));
  const reportedConsumed = user.role === "PROSUMER"
    ? (readingsUnavailable ? null : personalConsumed)
    : (communityUnavailable ? null : number(data.community.totalEnergyConsumed));

  if (loading) {
    return <main className="loading-screen"><span className="spinner spinner-large" /><p>Loading your energy workspace…</p></main>;
  }

  const pageProps = { data, user, selectedInstallation, setSelectedInstallation, runAction, refresh, setNotice };

  return (
    <div
      className={`app-shell${sidebarCollapsed ? " sidebar-collapsed" : ""}${sidebarOpen ? " sidebar-open" : ""}`}
      data-role={user.role.toLowerCase()}
    >
      <aside className="sidebar">
        <div className="sidebar-brand">
          <div className="sidebar-brand-lockup">
            <span className="brand-mark"><Leaf size={21} /></span><span className="sidebar-brand-name">sunshare</span>
          </div>
          <button
            className="icon-button sidebar-toggle"
            title={sidebarCollapsed ? "Expand sidebar" : "Collapse sidebar"}
            aria-label={sidebarCollapsed ? "Expand sidebar" : "Collapse sidebar"}
            onClick={() => setSidebarCollapsed((collapsed) => !collapsed)}
          >
            {sidebarCollapsed ? <ChevronRight size={16} /> : <ChevronLeft size={16} />}
          </button>
        </div>
        <div className="workspace-label">YOUR ENERGY WORKSPACE</div>
        <div className="role-pill"><span />{roleTitles[user.role] || user.role}</div>
        <nav className="side-nav" aria-label="Main navigation">
          {(menus[user.role] || menus.MEMBER).map(([label, Icon]) => (
            <button
              key={label}
              title={label}
              aria-current={section === label ? "page" : undefined}
              className={`nav-item ${section === label ? "active" : ""}`}
              onClick={() => { setSection(label); setSidebarOpen(false); }}
            >
              <Icon size={18} /><span>{label}</span>
              {label === "Notifications" && data.notifications.some((item) => !item.read && !item.isRead) && <i className="nav-unread" />}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="sidebar-help"><span className="help-mark"><Leaf size={16} /></span><strong>Energy, shared</strong><small>Every local contribution adds up.</small></div>
          <div className="user-profile">
            <div className="avatar">{(user.name || "S").slice(0, 1).toUpperCase()}</div>
            <div className="user-copy" title={user.email}><strong>{user.name}</strong><small>Account ID: {user.id}</small></div>
            <button className="icon-button logout-button" title="Sign out" onClick={logout}><LogOut size={17} /></button>
          </div>
        </div>
      </aside>
      <button className="sidebar-overlay" aria-label="Close navigation" onClick={() => setSidebarOpen(false)} />
      <main className="main-panel">
        <header className="topbar">
          <div className="breadcrumb">
            <button
              className="icon-button mobile-menu-button"
              aria-label={sidebarOpen ? "Close navigation" : "Open navigation"}
              onClick={() => setSidebarOpen((open) => !open)}
            >
              {sidebarOpen ? <X size={17} /> : <Menu size={17} />}
            </button>
            <span>SunShare</span><ChevronRight size={14} /><strong>{section}</strong>
          </div>
          <div className="topbar-actions">
            <button
              className="icon-button theme-toggle"
              aria-label={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
              aria-pressed={theme === "dark"}
              title={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
              onClick={toggleTheme}
            >
              {theme === "dark" ? <Sun size={18} /> : <Moon size={18} />}
            </button>
            <button className="icon-button" aria-label="Refresh data" onClick={() => refresh(true)} title="Refresh"><Settings2 size={18} /></button>
            <span className="topbar-date">{new Date().toLocaleDateString(undefined, { weekday: "short", month: "short", day: "numeric" })}</span>
            <div className="avatar avatar-small">{(user.name || "S").slice(0, 1).toUpperCase()}</div>
            <button className="button button-subtle topbar-logout" onClick={logout}>
              <LogOut size={15} /><span>Sign out</span>
            </button>
          </div>
        </header>
        <div className="page-content">
          {(errors.length > 0 || installationStatsError) && (
            <div className="notice warning notice-flex">
              <AlertTriangle size={17} />
              <span>Some workspace data could not be loaded. {errors.join(" · ")} {installationStatsError}</span>
              <button className="text-button" onClick={() => refresh(true)}>Retry</button>
            </div>
          )}
          {notice && (
            <div className={`notice notice-flex ${notice.type}`}>
              {notice.type === "success" ? <Check size={17} /> : <AlertTriangle size={17} />}
              <span>{notice.text}</span><button className="notice-close" aria-label="Dismiss" onClick={() => setNotice(null)}><X size={15} /></button>
            </div>
          )}
          {section === "Overview" && (
            <OverviewSection
              {...pageProps}
              errors={errors}
              activeInstallation={activeInstallation}
              generated={reportedGenerated}
              consumed={reportedConsumed}
              installationStats={installationStats}
            />
          )}
          {section === "Group installations" && user.role !== "COORDINATOR" && (
            <InstallationsSection {...pageProps} />
          )}
          {section === "Group analytics" && user.role === "MEMBER" && <DemoAnalyticsSection />}
          {section === "Live Energy Monitoring" && user.role === "PROSUMER" && <LiveEnergyMonitoring user={user} />}
          {section === "Energy readings" && user.role === "PROSUMER" && (
            <ReadingsSection {...pageProps} />
          )}
          {section === "My devices" && <DevicesSection {...pageProps} />}
          {section === "Community" && user.role === "MEMBER" && <CommunitySection {...pageProps} />}
          {section === "Reading review" && <CoordinatorSection {...pageProps} />}
          {section === "Community reports" && <ReportsSection {...pageProps} />}
          {section === "Notifications" && user.role === "PROSUMER" && <NotificationsSection {...pageProps} />}
          {section === "Profile & accounts" && <ProfileSection user={user} updateProfile={updateProfile} />}
          {refreshing && <span className="refresh-indicator"><span className="spinner" /> Refreshing workspace</span>}
        </div>
      </main>
    </div>
  );
}

function OverviewSection({ data, errors, user, selectedInstallation, setSelectedInstallation, activeInstallation, generated, consumed, installationStats }) {
  const [period, setPeriod] = useState("daily");
  const [activitySource, setActivitySource] = useState(user.role === "MEMBER" ? "demo" : "live");
  const [solarSource, setSolarSource] = useState(user.role === "MEMBER" ? "demo" : "live");
  const [demoInstallations, setDemoInstallations] = useState([]);
  const [demoInstallationId, setDemoInstallationId] = useState("");
  const [demoInstallationsError, setDemoInstallationsError] = useState("");
  const [demoSummary, setDemoSummary] = useState(null);
  const [demoError, setDemoError] = useState("");
  const [history, setHistory] = useState([]);
  const [historyError, setHistoryError] = useState("");
  const [forecast, setForecast] = useState([]);
  const [forecastError, setForecastError] = useState("");
  const [co2, setCo2] = useState(null);
  const [carbonError, setCarbonError] = useState("");
  const [region, setRegion] = useState(activeInstallation?.region || activeInstallation?.location || "");
  const [carbonBusy, setCarbonBusy] = useState(false);
  const [forecastBusy, setForecastBusy] = useState(false);
  const [forecastRefresh, setForecastRefresh] = useState(0);
  const [rankings, setRankings] = useState([]);
  const readingsUnavailable = errors.some((error) => error.startsWith("readings:"));
  const installationsUnavailable = errors.some((error) => error.startsWith("installations:"));
  const postsUnavailable = errors.some((error) => error.startsWith("posts:"));
  const ownedInstallations = data.installations.filter((item) =>
    String(item.prosumer?.id) === String(user.id));
  const forecastTargetKey = user.role === "PROSUMER"
    ? ownedInstallations.map((item) => item.id).join(",")
    : activeInstallation?.id ? String(activeInstallation.id) : "";

  useEffect(() => {
    let active = true;
    if (user.role !== "MEMBER") return () => { active = false; };
    api.get("/demo-analytics/installations")
      .then(({ data: rows }) => {
        if (active) {
          setDemoInstallations(rows);
          setDemoInstallationsError("");
        }
      })
      .catch((error) => {
        if (active) setDemoInstallationsError(errorMessage(error));
      });
    return () => { active = false; };
  }, [user.role]);

  useEffect(() => {
    setRegion(activeInstallation?.region || activeInstallation?.location || "");
  }, [activeInstallation?.id]);

  useEffect(() => {
    let active = true;
    if (activitySource === "demo" || solarSource === "demo") {
      api.get("/demo-analytics/overview", {
        params: {
          period,
          installationId: demoInstallationId || undefined,
        },
      })
        .then(({ data: result }) => {
          if (!active) return;
          setDemoSummary(result);
          setDemoError("");
          if (activitySource === "demo") {
            const pointLimit = period === "daily" ? 7 : period === "weekly" ? 8 : 12;
            setHistory(result.trends.slice(-pointLimit).map((point) => ({
              date: point.label,
              generated: number(point.approvedEnergyGeneratedKwh),
              consumed: number(point.approvedEnergyConsumedKwh),
            })));
            setHistoryError("");
          }
        })
        .catch((error) => {
          if (active) {
            setDemoSummary(null);
            setDemoError(errorMessage(error));
            if (activitySource === "demo") {
              setHistory([]);
              setHistoryError(errorMessage(error));
            }
          }
        });
    } else {
      setDemoSummary(null);
      setDemoError("");
    }

    if (activitySource === "demo") {
      return () => { active = false; };
    }

    const duration = period === "daily" ? 7 : period === "weekly" ? 56 : 365;
    const end = new Date();
    const start = new Date();
    start.setDate(start.getDate() - duration + 1);
    if (user.role === "PROSUMER") {
      const startKey = localDate(start);
      const endKey = localDate(end);
      const entries = data.readings.filter((entry) => entry.status === "APPROVED" && entry.readingDate >= startKey && entry.readingDate <= endKey);
      setHistory(chartGroups(entries, period, (entry) => ({
        generated: number(entry.energyGenerated),
        consumed: number(entry.energyConsumed),
      })));
      setHistoryError("");
      return () => { active = false; };
    }
    if (user.role === "MEMBER" && !selectedInstallation) {
      setHistory([]);
      setHistoryError("");
      return () => { active = false; };
    }
    const params = { startDate: localDate(start), endDate: localDate(end) };
    if (user.role === "MEMBER" && selectedInstallation) params.installationId = selectedInstallation;
    api.get("/community-stats/history", { params })
      .then(({ data: rows }) => {
        if (active) {
          setHistory(chartGroups(rows, period, (row) => ({
            generated: number(row.totalEnergyGenerated),
            consumed: number(row.totalEnergyConsumed),
          })));
          setHistoryError("");
        }
      })
      .catch((error) => { if (active) { setHistory([]); setHistoryError(errorMessage(error)); } });
    return () => { active = false; };
  }, [activitySource, solarSource, period, user.role, selectedInstallation, data.readings, demoInstallationId]);

  useEffect(() => {
    let active = true;
    if (user.role !== "MEMBER" || !data.installations.length) return () => { active = false; };
    api.get("/community-stats/leaderboard")
      .then(({ data: rows }) => {
        if (active) setRankings(rows.map((item) => ({
          id: item.installationId,
          installationName: item.installationName,
          generated: number(item.totalEnergyGenerated),
          consumed: number(item.totalEnergyConsumed),
        })));
      })
      .catch(() => { if (active) setRankings([]); });
    return () => { active = false; };
  }, [user.role, data.installations]);

  useEffect(() => {
    let active = true;
    if (user.role === "COORDINATOR" || (user.role === "MEMBER" && solarSource === "demo")) {
      setForecast([]);
      setForecastError("");
      return () => { active = false; };
    }

    const installationIds = forecastTargetKey
      ? forecastTargetKey.split(",").filter(Boolean)
      : [];
    if (!installationIds.length) {
      setForecast([]);
      setForecastError("");
      return () => { active = false; };
    }

    setForecastBusy(true);
    setForecastError("");
    Promise.all(installationIds.map((id) => api.get(`/solar-predictions/${id}`)))
      .then((responses) => {
        if (!active) return;
        const byDate = new Map();
        responses.flatMap((response) => response.data).forEach((day) => {
          const current = byDate.get(day.date) || { date: day.date, predictedEnergyKWh: 0 };
          current.predictedEnergyKWh += number(day.predictedEnergyKWh);
          byDate.set(day.date, current);
        });
        setForecast(Array.from(byDate.values()).sort((left, right) => left.date.localeCompare(right.date)));
      })
      .catch((error) => {
        if (active && user.role !== "PROSUMER") {
          setForecastError(errorMessage(error, "The production estimate is unavailable."));
        }
      })
      .finally(() => {
        if (active) setForecastBusy(false);
      });
    return () => { active = false; };
  }, [forecastTargetKey, forecastRefresh, solarSource, user.role]);

  const displayedGenerated = history.reduce((sum, item) => sum + number(item.generated), 0);
  const displayedConsumed = history.reduce((sum, item) => sum + number(item.consumed), 0);
  const solarDemoRows = demoSummary?.trends.slice(-(period === "daily" ? 7 : period === "weekly" ? 8 : 12)) || [];
  const demoInstallationName = demoInstallationId
    ? demoInstallations.find((item) => item.installationId === demoInstallationId)?.installationName || demoInstallationId
    : "All demo installations";

  async function calculateCarbon(event) {
    event.preventDefault();
    setCarbonBusy(true);
    setCarbonError("");
    setCo2(null);
    try {
      const { data: estimate } = await api.get("/emission-factors/calculate", {
        params: { region: region.trim() || undefined, energyGenerated: number(generated) },
      });
      setCo2(estimate);
    } catch (error) {
      setCarbonError(errorMessage(error, "Unable to calculate the carbon estimate."));
    } finally {
      setCarbonBusy(false);
    }
  }

  useEffect(() => {
    let active = true;
    if (user.role === "COORDINATOR") return () => { active = false; };

    setCarbonBusy(true);
    setCarbonError("");
    api.get("/emission-factors/calculate", {
      params: { region: region.trim() || undefined, energyGenerated: number(generated) },
    })
      .then(({ data: estimate }) => { if (active) setCo2(estimate); })
      .catch((error) => { if (active) setCarbonError(errorMessage(error, "Unable to calculate the carbon estimate.")); })
      .finally(() => { if (active) setCarbonBusy(false); });
    return () => { active = false; };
  }, [generated, region, user.role]);
  return (
    <>
      <SectionTitle
        className={`overview-hero overview-hero-${user.role.toLowerCase()}`}
        eyebrow={new Date().toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" }).toUpperCase()}
        title={`Good energy, ${user.name.split(" ")[0]}.`}
        description={user.role === "PROSUMER"
          ? "Your personal energy activity and solar estimates."
          : user.role === "MEMBER"
            ? "Here’s what’s happening across your clean-energy community."
            : "Community readings and activity for coordinator review."}
        action={user.role === "MEMBER" && data.installations.length > 0 && (
          <label className="select-compact">
            <span>Installation</span>
            <select value={selectedInstallation} onChange={(event) => setSelectedInstallation(event.target.value)}>
              {data.installations.map((item) => <option key={item.id} value={item.id}>{item.installationName}</option>)}
            </select><ChevronDown size={15} />
          </label>
        )}
      />
      {user.role === "MEMBER" && !activeInstallation && (
        <div className="notice warning notice-flex"><Users size={17} /><span>You are not part of a shared installation yet. Ask an installation owner to add your account.</span></div>
      )}
      <div className="stats-grid">
        <StatCard title={user.role === "MEMBER" ? "Community production" : "Energy produced"} value={generated === null ? "—" : formatEnergy(generated)} note={generated === null ? "Unavailable" : "Approved readings"} icon={Sun} />
        <StatCard title={user.role === "MEMBER" ? "Community consumption" : "Energy consumed"} value={consumed === null ? "—" : formatEnergy(consumed)} note={consumed === null ? "Unavailable" : "Approved readings"} icon={Zap} tone="blue" />
        <StatCard title="Energy difference" value={generated === null || consumed === null ? "—" : formatEnergy(generated - consumed)} note={generated === null || consumed === null ? "Data unavailable" : "Production minus use"} icon={Activity} tone={generated !== null && consumed !== null && generated >= consumed ? "mint" : "amber"} />
        <StatCard
          title={user.role === "PROSUMER" ? "Predicted this week" : user.role === "COORDINATOR" ? "Submitted readings" : "Pending review"}
          value={user.role === "PROSUMER"
            ? forecastBusy ? "Loading…" : forecast.length ? formatEnergy(forecast.reduce((sum, day) => sum + number(day.predictedEnergyKWh), 0)) : "—"
            : readingsUnavailable ? "—" : user.role === "COORDINATOR" ? data.readings.length : data.readings.filter((item) => item.status === "PENDING").length}
          note={user.role === "PROSUMER" ? "Estimated output in 7 days" : readingsUnavailable ? "Unavailable" : user.role === "COORDINATOR" ? "Across the community" : "Your submissions"}
          icon={user.role === "PROSUMER" ? CloudSun : ClipboardCheck}
          tone={user.role === "PROSUMER" ? "blue" : "purple"}
        />
      </div>
      <div className={`dashboard-grid${user.role === "COORDINATOR" ? " coordinator-grid" : ""}`}>
        <section className="panel chart-panel">
          <div className="panel-heading">
            <div>
              <h3>{activitySource === "demo" ? "Synthetic demo energy activity" : user.role === "PROSUMER" ? "Your energy activity" : user.role === "MEMBER" ? "Shared installation activity" : "Community energy activity"}</h3>
              <p>{activitySource === "demo"
                ? `${demoInstallationName} · CSV demo data · latest ${period === "daily" ? 7 : period === "weekly" ? 8 : 12} ${period} points`
                : user.role === "PROSUMER" ? "Approved readings you submitted" : user.role === "MEMBER" ? "Approved aggregate for the selected installation" : "Approved totals, kept private to the community"}</p>
            </div>
            <div className="dashboard-chart-controls">
              {user.role !== "PROSUMER" && (activitySource === "demo" || solarSource === "demo") && (
                <label className="filter-select demo-installation-select">
                  <select aria-label="Synthetic demo installation" value={demoInstallationId} onChange={(event) => setDemoInstallationId(event.target.value)}>
                    <option value="">All demo installations</option>
                    {demoInstallations.map((item) => <option key={item.installationId} value={item.installationId}>{item.installationName}</option>)}
                  </select>
                </label>
              )}
              {user.role !== "PROSUMER" && demoInstallationsError && (activitySource === "demo" || solarSource === "demo") && <span className="inline-error">{demoInstallationsError}</span>}
              <div className="segmented">
                {["daily", "weekly", "monthly"].map((item) => <button key={item} className={period === item ? "selected" : ""} onClick={() => setPeriod(item)}>{item}</button>)}
              </div>
              {user.role !== "PROSUMER" && (
                <div className="segmented source-segmented" aria-label="Energy activity data source">
                  {["live", "demo"].map((item) => <button key={item} className={activitySource === item ? "selected" : ""} onClick={() => setActivitySource(item)}>{item === "live" ? "Actual" : "Demo"}</button>)}
                </div>
              )}
            </div>
          </div>
          {activitySource === "demo" && history.length > 0 && (
            <div className="demo-mini-summary">
              <span>Approved production: <strong>{formatEnergy(displayedGenerated)}</strong></span>
              <span>Approved consumption: <strong>{formatEnergy(displayedConsumed)}</strong></span>
            </div>
          )}
          {historyError ? <div className="chart-empty">{historyError}</div> : history.length ? (
            <div className="chart-wrap">
              <ResponsiveContainer width="100%" height={280}>
                <AreaChart data={history} margin={{ top: 8, right: 8, left: -18, bottom: 0 }}>
                  <defs>
                    <linearGradient id="generatedFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="var(--chart-production)" stopOpacity={0.17} /><stop offset="100%" stopColor="var(--chart-production)" stopOpacity={0} /></linearGradient>
                    <linearGradient id="consumedFill" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stopColor="var(--chart-consumption)" stopOpacity={0.14} /><stop offset="100%" stopColor="var(--chart-consumption)" stopOpacity={0} /></linearGradient>
                  </defs>
                  <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                  <XAxis dataKey="date" tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                  <YAxis tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                  <Tooltip content={<ChartTooltip />} />
                  <Legend iconType="circle" wrapperStyle={{ fontSize: 12, color: "var(--text-soft)" }} />
                  <Area type="monotone" dataKey="generated" name="Produced" stroke="var(--chart-production)" strokeWidth={2.5} fill="url(#generatedFill)" connectNulls />
                  <Area type="monotone" dataKey="consumed" name="Consumed" stroke="var(--chart-consumption)" strokeWidth={2.5} fill="url(#consumedFill)" connectNulls />
                </AreaChart>
              </ResponsiveContainer>
            </div>
          ) : <div className="chart-empty"><Activity size={21} /><span>{activitySource === "demo" ? "No synthetic CSV records are available for this selection." : "No approved readings in this period yet."}</span></div>}
        </section>
        {user.role === "PROSUMER" ? (
          <section className="panel forecast-panel">
            <div className="panel-heading">
              <div><h3>Estimated production</h3><p>Estimated output for the next seven days across your installations.</p></div>
              <span className="weather-icon"><Sun size={21} /></span>
            </div>
            {ownedInstallations.length === 0 ? (
              <EmptyState icon={Sun} title="No production estimate yet">Create an installation to see estimated output here.</EmptyState>
            ) : forecast.length ? (
              <>
                <div className="forecast-summary">Estimated next 7 days <strong>{formatEnergy(forecast.reduce((sum, day) => sum + number(day.predictedEnergyKWh), 0))}</strong></div>
                <div className="forecast-list">
                  {forecast.map((day) => (
                    <div className="forecast-row forecast-row-simple" key={day.date}>
                      <div className="forecast-day"><span>{friendlyDate(day.date)}</span></div>
                      <strong>{formatEnergy(day.predictedEnergyKWh)}</strong>
                    </div>
                  ))}
                </div>
              </>
            ) : (
              <p className="forecast-hint">{forecastBusy ? "Calculating estimated production…" : "Estimated production is temporarily unavailable."}</p>
            )}
            {ownedInstallations.length > 0 && (
              <button className="button button-subtle button-full" onClick={() => setForecastRefresh((value) => value + 1)} disabled={forecastBusy}>
                {forecastBusy ? <span className="spinner" /> : <Sun size={16} />} Refresh estimate
              </button>
            )}
          </section>
        ) : user.role === "MEMBER" ? (
        <section className="panel forecast-panel">
          <div className="panel-heading">
            <div><h3>Solar outlook · demo trends</h3><p>Synthetic CSV weather and generation history; not a forecast.</p></div>
            <span className="weather-icon"><CloudSun size={21} /></span>
          </div>
          {solarSource === "demo" ? (
            demoError ? <div className="chart-empty">{demoError}</div> : solarDemoRows.length ? (
              <>
                <div className="chart-wrap solar-demo-chart">
                  <ResponsiveContainer width="100%" height={280}>
                    <ComposedChart data={solarDemoRows} margin={{ top: 8, right: 6, left: -18, bottom: 0 }}>
                      <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="label" tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                      <YAxis yAxisId="energy" tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                      <YAxis yAxisId="weather" orientation="right" tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                      <Tooltip />
                      <Legend wrapperStyle={{ fontSize: 12 }} />
                      <Bar yAxisId="energy" dataKey="approvedEnergyGeneratedKwh" name="Approved generation (kWh)" fill="var(--chart-production)" radius={[3, 3, 0, 0]} />
                      <Line yAxisId="weather" type="monotone" dataKey="averageSolarRadiationKwhM2" name="Solar radiation (kWh/m²)" stroke="var(--chart-warning)" strokeWidth={2} dot={false} />
                    </ComposedChart>
                  </ResponsiveContainer>
                </div>
                <div className="weather-demo-facts">
                  <span>Latest recorded temperature <strong>{number(solarDemoRows[solarDemoRows.length - 1].averageTemperatureC).toFixed(1)} °C</strong></span>
                  <span>Average cloud cover <strong>{number(solarDemoRows.reduce((sum, row) => sum + number(row.averageCloudCoverPercent), 0) / solarDemoRows.length).toFixed(1)}%</strong></span>
                </div>
              </>
            ) : <div className="chart-empty"><CloudSun size={21} /><span>Loading synthetic weather and solar trends…</span></div>
          ) : !activeInstallation ? (
            <EmptyState title="Add an installation first">A location and capacity are needed for a live forecast.</EmptyState>
          ) : (
            <>
              {forecast.length > 0 ? (
                <>
                  <div className="forecast-summary">Estimated next 7 days <strong>{formatEnergy(forecast.reduce((sum, day) => sum + number(day.predictedEnergyKWh), 0))}</strong></div>
                  <div className="forecast-list">
                    {forecast.map((day) => (
                      <div className="forecast-row" key={day.date}>
                        <div className="forecast-day"><span>{friendlyDate(day.date)}</span><small>{day.weatherDescription} · {day.precipitationProbabilityPercent}% rain</small></div>
                        <small>{Math.round(number(day.maximumTemperatureCelsius))}°C</small>
                        <strong>{formatEnergy(day.predictedEnergyKWh)}</strong>
                        <small className="forecast-radiation">{number(day.solarRadiationKWhPerSquareMeter).toFixed(1)} kWh/m² solar radiation · {number(day.installationCapacityKW)} kW system</small>
                      </div>
                    ))}
                  </div>
                </>
              ) : (
                <p className="forecast-hint">
                  {forecastBusy
                    ? "Getting the latest weather forecast…"
                    : `Forecast for ${activeInstallation.location}, based on live weather data.`}
                </p>
              )}
              <button className="button button-subtle button-full" onClick={() => setForecastRefresh((value) => value + 1)} disabled={forecastBusy}>{forecastBusy ? <span className="spinner" /> : <CloudSun size={16} />} {forecast.length ? "Update forecast" : "Refresh 7-day forecast"}</button>
            </>
          )}
          {solarSource === "live" && forecastError && <p className="inline-error">{forecastError}</p>}
        </section>
        ) : null}
      </div>
      {user.role !== "COORDINATOR" && (
        <div className="dashboard-grid lower-grid">
          <section className="panel">
            <div className="panel-heading"><div><h3>Carbon impact</h3><p>Estimated from approved production; regional factors are used when configured.</p></div><span className="stat-icon mint"><Leaf size={18} /></span></div>
            <form className="inline-form carbon-form" onSubmit={calculateCarbon}>
              <label className="field"><span>Emission-factor region (optional)</span><input value={region} onChange={(event) => setRegion(event.target.value)} placeholder="Uses the default grid estimate if no regional factor exists" /></label>
              <button className="button button-primary" disabled={carbonBusy}>{carbonBusy ? <span className="spinner" /> : "Update estimate"}</button>
            </form>
            {co2 !== null && <div className="carbon-result"><strong>{number(co2).toLocaleString(undefined, { maximumFractionDigits: 2 })}</strong><span>kg CO₂ avoided from {formatEnergy(generated)} of approved production</span></div>}
            {carbonError && <p className="inline-error">{carbonError}</p>}
          </section>
          <section className="panel">
            <div className="panel-heading"><div><h3>At a glance</h3><p>Your workspace at a glance</p></div><span className="stat-icon blue"><Users size={18} /></span></div>
            <div className="quick-facts">
              <div><span>{user.role === "PROSUMER" ? "My installations" : "Shared installations"}</span><strong>{errors.some((error) => error.startsWith("installations:")) ? "—" : user.role === "PROSUMER" ? ownedInstallations.length : data.installations.length}</strong></div>
              {user.role === "MEMBER" && <div><span>Community posts</span><strong>{errors.some((error) => error.startsWith("posts:")) ? "—" : data.posts.length}</strong></div>}
              {user.role === "PROSUMER" && <div><span>Unread notifications</span><strong>{errors.some((error) => error.startsWith("notifications:")) ? "—" : data.notifications.filter((item) => !item.read && !item.isRead).length}</strong></div>}
            </div>
            {user.role === "MEMBER" && rankings.length > 0 && (
              <div className="leaderboard">
                <div className="leaderboard-title"><strong>Installation leaderboard</strong><span>By approved shared production</span></div>
                {rankings.slice(0, 4).map((item, index) => <div className="leader-row" key={item.id}><span className="rank">{String(index + 1).padStart(2, "0")}</span><span>{item.installationName}</span><strong>{formatEnergy(item.generated)}</strong></div>)}
              </div>
            )}
            {user.role === "MEMBER" && activeInstallation && <div className="fact-foot"><span>Selected shared installation</span><strong>{activeInstallation.installationName} · {formatEnergy(installationStats?.totalEnergyGenerated)} produced / {formatEnergy(installationStats?.totalEnergyConsumed)} consumed</strong></div>}
          </section>
        </div>
      )}
    </>
  );
}

function InstallationsSection({ data, user, runAction, refresh, setNotice }) {
  const emptyForm = { installationName: "", location: "", region: "", capacity: "", installationType: "SOLAR", isShared: false };
  const [form, setForm] = useState(emptyForm);
  const [editing, setEditing] = useState(null);
  const [detailsId, setDetailsId] = useState("");
  const [installationFilter, setInstallationFilter] = useState("all");
  const [expanded, setExpanded] = useState({});
  const [members, setMembers] = useState({});
  const [stats, setStats] = useState({});
  const [statsErrors, setStatsErrors] = useState({});
  const [co2Estimates, setCo2Estimates] = useState({});
  const [co2Errors, setCo2Errors] = useState({});
  const [memberSearch, setMemberSearch] = useState({});
  const [candidates, setCandidates] = useState({});
  const [searchErrors, setSearchErrors] = useState({});
  const [searching, setSearching] = useState({});
  const [membershipChanges, setMembershipChanges] = useState({});
  const [savingMembership, setSavingMembership] = useState({});

  useEffect(() => {
    let active = true;
    Promise.all(data.installations.map(async (item) => {
      try {
        const [statResponse, memberResponse] = await Promise.all([
          api.get(`/community-stats/installation/${item.id}`),
          api.get(`/installations/${item.id}/members`),
        ]);
        return [item.id, statResponse.data, memberResponse.data, null];
      } catch (error) {
        return [item.id, null, [], errorMessage(error)];
      }
    })).then((rows) => {
      if (!active) return;
      const nextStats = {};
      const nextMembers = {};
      const nextErrors = {};
      rows.forEach(([id, value, people, error]) => {
        nextStats[id] = value;
        nextMembers[id] = people;
        if (error) nextErrors[id] = error;
      });
      setStats(nextStats);
      setMembers(nextMembers);
      setStatsErrors(nextErrors);
    });
    return () => { active = false; };
  }, [data.installations]);

  useEffect(() => {
    let active = true;
    const available = data.installations.filter((item) => stats[item.id]);
    Promise.all(available.map(async (item) => {
      try {
        const { data: estimate } = await api.get("/emission-factors/calculate", {
          params: {
            region: item.region?.trim() || undefined,
            energyGenerated: number(stats[item.id].totalEnergyGenerated),
          },
        });
        return [item.id, number(estimate), null];
      } catch (error) {
        return [item.id, null, errorMessage(error)];
      }
    })).then((rows) => {
      if (!active) return;
      const nextEstimates = {};
      const nextErrors = {};
      rows.forEach(([id, value, error]) => {
        if (value !== null) nextEstimates[id] = value;
        if (error) nextErrors[id] = error;
      });
      setCo2Estimates(nextEstimates);
      setCo2Errors(nextErrors);
    });
    return () => { active = false; };
  }, [data.installations, stats]);

  const isOwner = (installation) => String(installation.prosumer?.id) === String(user.id);
  const canCreate = user.role === "PROSUMER";
  const selectedDetails = data.installations.find((item) => String(item.id) === detailsId);
  const filteredInstallations = data.installations.filter((item) => {
    if (installationFilter === "owned") return isOwner(item);
    if (installationFilter === "shared") return Boolean(item.isShared);
    if (installationFilter === "participating") return !isOwner(item) && Boolean(item.isShared);
    return true;
  });
  const visibleInstallations = selectedDetails ? [selectedDetails] : filteredInstallations;

  function updateMembershipChanges(installationId, update) {
    setMembershipChanges((current) => {
      const previous = current[installationId] || { additions: [], removals: [] };
      const nextChanges = update(previous);
      if (!nextChanges.additions.length && !nextChanges.removals.length) {
        const next = { ...current };
        delete next[installationId];
        return next;
      }
      return { ...current, [installationId]: nextChanges };
    });
  }

  async function submitInstallation(event) {
    event.preventDefault();
    const body = { ...form, capacity: Number(form.capacity) };
    const endpoint = editing ? `/installations/${editing.id}` : "/installations";
    const method = editing ? "put" : "post";
    const success = await runAction(
      () => api[method](endpoint, body),
      editing ? "Installation updated." : "Installation created.",
    );
    if (success) {
      setEditing(null);
      setForm(emptyForm);
    }
  }

  function startEdit(installation) {
    setEditing(installation);
    setForm({
      installationName: installation.installationName || "",
      location: installation.location || "",
      region: installation.region || "",
      capacity: installation.capacity ?? "",
      installationType: installation.installationType || "SOLAR",
      isShared: Boolean(installation.isShared),
    });
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  async function searchMembers(installation) {
    const query = (memberSearch[installation.id] || "").trim();
    if (query.length < 2) {
      setSearchErrors({ ...searchErrors, [installation.id]: "Enter at least two characters to search." });
      return;
    }
    setSearching({ ...searching, [installation.id]: true });
    setSearchErrors({ ...searchErrors, [installation.id]: "" });
    try {
      const { data: results } = await api.get(
        `/installations/${installation.id}/member-candidates`,
        { params: { query } },
      );
      setCandidates({ ...candidates, [installation.id]: results });
    } catch (error) {
      setSearchErrors({ ...searchErrors, [installation.id]: errorMessage(error) });
      setCandidates({ ...candidates, [installation.id]: [] });
    } finally {
      setSearching({ ...searching, [installation.id]: false });
    }
  }

  function addMember(installation, candidate) {
    updateMembershipChanges(installation.id, (changes) => ({
      ...changes,
      additions: changes.additions.some((item) => String(item.id) === String(candidate.id))
        ? changes.additions
        : [...changes.additions, candidate],
    }));
    setCandidates((current) => ({
      ...current,
      [installation.id]: (current[installation.id] || []).filter((item) => String(item.id) !== String(candidate.id)),
    }));
  }

  function removeMember(installation, person) {
    if (!window.confirm(`Remove ${person.name} from ${installation.installationName}?`)) return;
    updateMembershipChanges(installation.id, (changes) => ({
      ...changes,
      removals: changes.removals.some((item) => String(item.id) === String(person.id))
        ? changes.removals
        : [...changes.removals, person],
    }));
  }

  function undoMemberChange(installation, person) {
    updateMembershipChanges(installation.id, (changes) => ({
      additions: changes.additions.filter((item) => String(item.id) !== String(person.id)),
      removals: changes.removals.filter((item) => String(item.id) !== String(person.id)),
    }));
  }

  async function saveMemberChanges(installation) {
    const changes = membershipChanges[installation.id];
    if (!changes || savingMembership[installation.id]) return;

    setSavingMembership((current) => ({ ...current, [installation.id]: true }));
    setNotice(null);
    try {
      for (const person of changes.removals) {
        await api.delete(`/installations/${installation.id}/members/${person.id}`);
        updateMembershipChanges(installation.id, (current) => ({
          ...current,
          removals: current.removals.filter((item) => String(item.id) !== String(person.id)),
        }));
      }
      for (const candidate of changes.additions) {
        await api.post(`/installations/${installation.id}/members/${candidate.id}`);
        updateMembershipChanges(installation.id, (current) => ({
          ...current,
          additions: current.additions.filter((item) => String(item.id) !== String(candidate.id)),
        }));
      }
      setNotice({ type: "success", text: "Participant changes saved." });
      await refresh(true);
    } catch (error) {
      setNotice({ type: "error", text: `Unable to save all participant changes. ${errorMessage(error)}` });
      await refresh(true);
    } finally {
      setSavingMembership((current) => ({ ...current, [installation.id]: false }));
    }
  }

  return (
    <>
      <SectionTitle
        eyebrow={selectedDetails ? "GROUP INSTALLATION DETAILS" : "ENERGY ASSETS"}
        title={selectedDetails ? selectedDetails.installationName : user.role === "MEMBER" ? "Shared installations" : "Group installations"}
        description={selectedDetails ? "Shared approved totals, participant information, and your own private readings." : "Manage renewable installations, participant access, and approved shared totals."}
        action={selectedDetails && <button className="button button-subtle" onClick={() => setDetailsId("")}><ChevronRight size={15} className="back-chevron" /> All installations</button>}
      />
      {canCreate && !selectedDetails && (
        <section className="panel form-panel">
          <div className="panel-heading">
            <div><h3>{editing ? "Edit installation" : "Create an installation"}</h3><p>Set the system details and choose whether it is shared with participants.</p></div>
            {editing && <button className="icon-button" aria-label="Cancel edit" onClick={() => { setEditing(null); setForm(emptyForm); }}><X size={17} /></button>}
          </div>
          <form className="form-grid installation-form" onSubmit={submitInstallation}>
            <label className="field"><span>Installation name</span><input required maxLength={100} value={form.installationName} onChange={(e) => setForm({ ...form, installationName: e.target.value })} placeholder="Rooftop solar — main house" /></label>
            <label className="field"><span>Location</span><input required maxLength={180} value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} placeholder="City or site" /></label>
            <label className="field"><span>Region</span><input required maxLength={100} value={form.region} onChange={(e) => setForm({ ...form, region: e.target.value })} placeholder="State or emission-factor region" /></label>
            <label className="field"><span>Capacity (kW)</span><input type="number" min="0.1" step="0.1" required value={form.capacity} onChange={(e) => setForm({ ...form, capacity: e.target.value })} placeholder="e.g. 5.5" /></label>
            <label className="field"><span>Installation type</span><select value={form.installationType} onChange={(e) => setForm({ ...form, installationType: e.target.value })}><option value="SOLAR">Solar</option><option value="WIND">Wind</option><option value="HYBRID">Hybrid</option><option value="OTHER">Other</option></select></label>
            <label className="check-field"><input type="checkbox" checked={form.isShared} onChange={(e) => setForm({ ...form, isShared: e.target.checked })} /><span>Share this installation with participants</span></label>
            <div className="form-actions"><button className="button button-primary"><Plus size={16} />{editing ? "Save changes" : "Create installation"}</button></div>
          </form>
        </section>
      )}
      {!selectedDetails && data.installations.length > 0 && (
        <div className="installation-filters" role="group" aria-label="Filter installations">
          {[
            ["all", "All installations", data.installations.length],
            ["owned", "My installations", data.installations.filter(isOwner).length],
            ["participating", "Shared with me", data.installations.filter((item) => !isOwner(item) && item.isShared).length],
            ["shared", "Shared installations", data.installations.filter((item) => item.isShared).length],
          ].map(([value, label, count]) => (
            <button key={value} className={installationFilter === value ? "selected" : ""} onClick={() => setInstallationFilter(value)}>
              {label}<span>{count}</span>
            </button>
          ))}
        </div>
      )}
      {visibleInstallations.length === 0 ? (
        <EmptyState icon={Sun} title="No installations to show">
          {canCreate ? "Create your first installation to start sharing energy data." : "Once you join an installation, its shared details will appear here."}
        </EmptyState>
      ) : (
        <div className={`installation-grid ${selectedDetails ? "installation-detail-view" : ""}`}>
          {visibleInstallations.map((item) => {
            const mine = data.readings.filter((reading) =>
              String(reading.submittedBy?.id) === String(user.id)
              && String(reading.installation?.id) === String(item.id));
            const myApproved = mine.filter((reading) => reading.status === "APPROVED");
            const personalGenerated = myApproved.reduce((sum, reading) => sum + number(reading.energyGenerated), 0);
            const personalConsumed = myApproved.reduce((sum, reading) => sum + number(reading.energyConsumed), 0);
            const canManage = isOwner(item) || user.role === "COORDINATOR";
            const people = members[item.id] || [];
            const changes = membershipChanges[item.id] || { additions: [], removals: [] };
            const peopleWithPendingAdds = [
              ...people,
              ...changes.additions.filter((candidate) =>
                !people.some((person) => String(person.id) === String(candidate.id))),
            ];
            const pendingChangeCount = changes.additions.length + changes.removals.length;
            return (
              <article className="panel installation-card" key={item.id}>
                <div className="installation-card-head">
                  <span className="installation-mark"><Sun size={21} /></span>
                  <div><span className="eyebrow">{item.installationType || "RENEWABLE"} · {item.isShared ? "SHARED" : "PRIVATE"}</span><h3>{item.installationName}</h3></div>
                  {isOwner(item) && <span className="owner-tag">Owner</span>}
                </div>
                <p className="installation-location">{item.location}{item.region ? ` · ${item.region}` : ""} <span>·</span> {number(item.capacity)} kW</p>
                <div className="installation-totals">
                  <div><small>Approved group production</small><strong>{stats[item.id] ? formatEnergy(stats[item.id].totalEnergyGenerated) : statsErrors[item.id] ? "Unavailable" : "Loading…"}</strong></div>
                  <div><small>Approved group consumption</small><strong>{stats[item.id] ? formatEnergy(stats[item.id].totalEnergyConsumed) : statsErrors[item.id] ? "Unavailable" : "Loading…"}</strong></div>
                </div>
                {statsErrors[item.id] && <p className="inline-error">{statsErrors[item.id]}</p>}
                <div className="card-actions">
                  <button className="button button-subtle" onClick={() => { setExpanded({ ...expanded, [item.id]: true }); setDetailsId(String(item.id)); }}>
                    View group details <ChevronDown size={15} />
                  </button>
                  {isOwner(item) && <>
                    <button className="button button-subtle" onClick={() => startEdit(item)}><Pencil size={15} /> Edit</button>
                    <button className="button button-danger-ghost" onClick={() => window.confirm("Delete this installation? Existing readings may prevent deletion.") && runAction(() => api.delete(`/installations/${item.id}`), "Installation deleted.")}><Trash2 size={15} /> Delete</button>
                  </>}
                </div>
                {expanded[item.id] && (
                  <div className="group-details">
                    <div className="group-detail-facts">
                      <div><small>Owner</small><strong>{item.prosumer?.name || "—"}</strong></div>
                      <div><small>Type and capacity</small><strong>{item.installationType || "Renewable"} · {number(item.capacity)} kW</strong></div>
                      <div><small>Approved energy balance</small><strong>{stats[item.id] ? formatEnergy(number(stats[item.id].totalEnergyGenerated) - number(stats[item.id].totalEnergyConsumed)) : "—"}</strong></div>
                      <div><small>Participants</small><strong>{people.length + changes.additions.length - changes.removals.length}</strong></div>
                      <div><small>Estimated CO₂ savings</small><strong>{co2Estimates[item.id] !== undefined ? `${co2Estimates[item.id].toLocaleString(undefined, { maximumFractionDigits: 2 })} kg` : co2Errors[item.id] ? "Unavailable" : "Calculating…"}</strong>{co2Errors[item.id] && <small>{co2Errors[item.id]}</small>}</div>
                    </div>
                    <div className="personal-group-stats">
                      <strong>Your approved readings</strong>
                      <span>Production {formatEnergy(personalGenerated)} · Consumption {formatEnergy(personalConsumed)} · Balance {formatEnergy(personalGenerated - personalConsumed)}</span>
                      <small>{mine.length} personal readings total, including {mine.filter((reading) => reading.status === "PENDING").length} pending review.</small>
                    </div>
                    <div className="group-participants-heading"><strong>Participants</strong><span>Names and roles only; individual readings remain private. Save to apply queued changes.</span></div>
                    {peopleWithPendingAdds.length === 0 ? <p className="small-muted">Participant details are unavailable.</p> : (
                      <div className="member-list">
                        {peopleWithPendingAdds.map((person) => {
                          const owner = String(person.id) === String(item.prosumer?.id);
                          const pendingAddition = changes.additions.some((candidate) => String(candidate.id) === String(person.id));
                          const pendingRemoval = changes.removals.some((candidate) => String(candidate.id) === String(person.id));
                          return (
                            <span className="member-row" key={person.id}>
                              <span className="mini-avatar">{person.name?.slice(0, 1) || "?"}</span>
                              <span className="member-name">{person.name}<small>{owner ? "Owner" : person.role || "Participant"}{pendingAddition ? " · Addition pending" : pendingRemoval ? " · Removal pending" : ""}</small></span>
                              {canManage && !owner && (
                                <button
                                  className={`text-button ${pendingAddition || pendingRemoval ? "" : "danger-text"}`}
                                  disabled={Boolean(savingMembership[item.id])}
                                  onClick={() => pendingAddition || pendingRemoval
                                    ? undoMemberChange(item, person)
                                    : removeMember(item, person)}
                                >
                                  {pendingAddition ? "Undo add" : pendingRemoval ? "Undo removal" : "Remove"}
                                </button>
                              )}
                            </span>
                          );
                        })}
                      </div>
                    )}
                    {canManage && item.isShared && (
                      <div className="participant-management">
                        <form className="participant-search" onSubmit={(event) => { event.preventDefault(); searchMembers(item); }}>
                          <label className="search-field"><Search size={15} /><input value={memberSearch[item.id] || ""} onChange={(event) => setMemberSearch({ ...memberSearch, [item.id]: event.target.value })} placeholder="Search registered users by name or email" /></label>
                          <button className="button button-subtle" disabled={searching[item.id] || Boolean(savingMembership[item.id])}>{searching[item.id] ? <span className="spinner" /> : "Search"}</button>
                        </form>
                        {searchErrors[item.id] && <p className="inline-error">{searchErrors[item.id]}</p>}
                        {(candidates[item.id] || []).map((candidate) => (
                          <div className="candidate-row" key={candidate.id}>
                            <span><strong>{candidate.name}</strong><small>{candidate.role}</small></span>
                            <button className="button button-subtle" disabled={Boolean(savingMembership[item.id])} onClick={() => addMember(item, candidate)}><Plus size={14} /> Add</button>
                          </div>
                        ))}
                        {candidates[item.id]?.length === 0 && !searchErrors[item.id] && <p className="small-muted">No matching eligible users.</p>}
                        {pendingChangeCount > 0 && (
                          <button
                            className="button button-primary save-participants-button"
                            disabled={Boolean(savingMembership[item.id])}
                            onClick={() => saveMemberChanges(item)}
                          >
                            {savingMembership[item.id] ? <span className="spinner" /> : <Save size={15} />}
                            Save changes ({pendingChangeCount})
                          </button>
                        )}
                      </div>
                    )}
                    {canManage && !item.isShared && <p className="small-muted">This installation is private. Edit it and enable sharing before adding participants.</p>}
                  </div>
                )}
              </article>
            );
          })}
        </div>
      )}
    </>
  );
}

function DemoAnalyticsSection() {
  const [installations, setInstallations] = useState([]);
  const [selectedInstallation, setSelectedInstallation] = useState("");
  const [filters, setFilters] = useState({ period: "monthly", startDate: "", endDate: "" });
  const [appliedFilters, setAppliedFilters] = useState(filters);
  const [analytics, setAnalytics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [installationsError, setInstallationsError] = useState("");
  const [privateStats, setPrivateStats] = useState(null);
  const [privateStatsError, setPrivateStatsError] = useState(null);
  const [privateStatsLoading, setPrivateStatsLoading] = useState(false);

  useEffect(() => {
    let active = true;
    api.get("/demo-analytics/installations")
      .then(({ data: rows }) => { if (active) setInstallations(rows); })
      .catch((requestError) => { if (active) setInstallationsError(errorMessage(requestError)); });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError("");
    const params = {
      period: appliedFilters.period,
      startDate: appliedFilters.startDate || undefined,
      endDate: appliedFilters.endDate || undefined,
      installationId: selectedInstallation || undefined,
    };
    api.get("/demo-analytics/overview", { params })
      .then(({ data: result }) => { if (active) setAnalytics(result); })
      .catch((requestError) => {
        if (active) {
          setAnalytics(null);
          setError(errorMessage(requestError));
        }
      })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [appliedFilters, selectedInstallation]);

  function applyFilters(event) {
    event.preventDefault();
    if (filters.startDate && filters.endDate && filters.startDate > filters.endDate) {
      setError("Start date must be on or before end date.");
      return;
    }
    setAppliedFilters({ ...filters });
  }

  async function loadMyPrivateStats() {
    if (!selectedInstallation) return;
    const installationId = selectedInstallation;
    setPrivateStatsLoading(true);
    setPrivateStatsError(null);
    try {
      const { data: result } = await api.get(
        `/demo-analytics/installations/${installationId}/me`,
        {
          params: {
            startDate: appliedFilters.startDate || undefined,
            endDate: appliedFilters.endDate || undefined,
          },
        },
      );
      setPrivateStats({ installationId, ...result });
    } catch (requestError) {
      setPrivateStatsError({ installationId, message: errorMessage(requestError) });
      setPrivateStats(null);
    } finally {
      setPrivateStatsLoading(false);
    }
  }

  return (
    <>
      <SectionTitle
        eyebrow="SYNTHETIC DEMONSTRATION DATA"
        title="Group analytics"
        description="Weather and energy trends from the bundled synthetic CSV datasets, kept separate from live database readings."
      />
      <div className="notice notice-flex demo-data-notice">
        <ShieldCheck size={17} />
        <span>Demonstration analytics only. Approved and pending records are summarized separately; these values are never combined with live energy readings. Private CSV participant records stay unavailable until an explicit account mapping is configured.</span>
      </div>
      {(error || installationsError) && <div className="notice error notice-flex"><AlertTriangle size={17} /><span>{error || installationsError}</span></div>}
      <section className="panel form-panel">
        <div className="panel-heading"><div><h3>Filter analytics</h3><p>Choose an installation and reporting period from the available CSV dates.</p></div><span className="stat-icon blue"><BarChart3 size={18} /></span></div>
        <form className="report-form demo-filter-form" onSubmit={applyFilters}>
          <label className="field"><span>Installation</span><select value={selectedInstallation} onChange={(event) => setSelectedInstallation(event.target.value)}><option value="">All demo installations</option>{installations.map((item) => <option key={item.installationId} value={item.installationId}>{item.installationName} ({item.installationId})</option>)}</select></label>
          <label className="field"><span>Period</span><select value={filters.period} onChange={(event) => setFilters({ ...filters, period: event.target.value })}><option value="daily">Daily</option><option value="weekly">Weekly</option><option value="monthly">Monthly</option><option value="yearly">Yearly</option></select></label>
          <label className="field"><span>From</span><input type="date" value={filters.startDate} onChange={(event) => setFilters({ ...filters, startDate: event.target.value })} /></label>
          <label className="field"><span>To</span><input type="date" value={filters.endDate} onChange={(event) => setFilters({ ...filters, endDate: event.target.value })} /></label>
          <button className="button button-primary"><BarChart3 size={15} /> Apply filters</button>
        </form>
      </section>
      {loading ? <div className="panel chart-empty"><span className="spinner spinner-large" /><span>Loading synthetic analytics…</span></div> : analytics ? (
        <>
          <div className="stats-grid">
            <StatCard title="Approved production" value={formatEnergy(analytics.approvedEnergyGeneratedKwh)} note={`${analytics.approvedReadingCount} approved records`} icon={Sun} />
            <StatCard title="Approved consumption" value={formatEnergy(analytics.approvedEnergyConsumedKwh)} note="Synthetic aggregate" icon={Zap} tone="blue" />
            <StatCard title="Approved energy balance" value={formatEnergy(analytics.approvedEnergyBalanceKwh)} note="Production minus consumption" icon={Activity} tone={analytics.approvedEnergyBalanceKwh >= 0 ? "mint" : "amber"} />
            <StatCard title="Pending production" value={formatEnergy(analytics.pendingEnergyGeneratedKwh)} note={`${analytics.pendingReadingCount} pending records; excluded from approved totals`} icon={ClipboardCheck} tone="purple" />
          </div>
          <div className="demo-carbon-summary"><Leaf size={17} /><span>Estimated CO₂ savings from approved synthetic production:</span><strong>{number(analytics.estimatedCo2AvoidedKg).toLocaleString(undefined, { maximumFractionDigits: 2 })} kg</strong></div>
          <div className="dashboard-grid">
            <section className="panel chart-panel demo-chart-panel">
              <div className="panel-heading"><div><h3>Production vs. consumption</h3><p>{analytics.period} approved values only</p></div><span className="stat-icon mint"><Activity size={18} /></span></div>
              {analytics.trends.length ? (
                <div className="chart-wrap">
                  <ResponsiveContainer width="100%" height={280}>
                    <BarChart data={analytics.trends} margin={{ top: 8, right: 8, left: -18, bottom: 0 }}>
                      <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="label" tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                      <YAxis tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                      <Tooltip />
                      <Legend wrapperStyle={{ fontSize: 12 }} />
                      <Bar dataKey="approvedEnergyGeneratedKwh" name="Approved production" fill="var(--chart-production)" radius={[3, 3, 0, 0]} />
                      <Bar dataKey="approvedEnergyConsumedKwh" name="Approved consumption" fill="var(--chart-consumption)" radius={[3, 3, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              ) : <div className="chart-empty"><Activity size={21} /><span>No CSV records match these filters.</span></div>}
            </section>
            <section className="panel chart-panel demo-chart-panel">
              <div className="panel-heading"><div><h3>Solar radiation and generation</h3><p>Approved generation with average synthetic solar radiation</p></div><span className="weather-icon"><CloudSun size={21} /></span></div>
              {analytics.trends.length ? (
                <div className="chart-wrap">
                  <ResponsiveContainer width="100%" height={280}>
                    <ComposedChart data={analytics.trends} margin={{ top: 8, right: 6, left: -18, bottom: 0 }}>
                      <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="label" tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                      <YAxis yAxisId="energy" tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                      <YAxis yAxisId="weather" orientation="right" tickLine={false} axisLine={false} tick={{ fill: "var(--chart-axis)", fontSize: 11 }} />
                      <Tooltip />
                      <Legend wrapperStyle={{ fontSize: 12 }} />
                      <Bar yAxisId="energy" dataKey="approvedEnergyGeneratedKwh" name="Approved generation (kWh)" fill="var(--chart-production)" radius={[3, 3, 0, 0]} />
                      <Line yAxisId="weather" type="monotone" dataKey="averageSolarRadiationKwhM2" name="Solar radiation (kWh/m²)" stroke="var(--chart-warning)" strokeWidth={2} dot={false} />
                    </ComposedChart>
                  </ResponsiveContainer>
                </div>
              ) : <div className="chart-empty"><CloudSun size={21} /><span>No weather records match these filters.</span></div>}
            </section>
          </div>
          <section className="panel table-panel">
            <div className="panel-heading"><div><h3>Installation comparison</h3><p>Approved totals only; pending records are displayed as a separate count.</p></div><span className="stat-icon blue"><Users size={18} /></span></div>
            {analytics.installations.length ? (
              <div className="table-scroll"><table><thead><tr><th>Installation</th><th>Approved production</th><th>Approved consumption</th><th>Energy balance</th><th>Pending records</th></tr></thead><tbody>
                {analytics.installations.map((item) => <tr key={item.installationId}><td><strong>{item.installationName}</strong><span className="cell-sub">{item.installationId}</span></td><td>{formatEnergy(item.approvedEnergyGeneratedKwh)}</td><td>{formatEnergy(item.approvedEnergyConsumedKwh)}</td><td>{formatEnergy(item.approvedEnergyBalanceKwh)}</td><td>{item.pendingReadingCount ? <span className="status-badge pending">{item.pendingReadingCount} PENDING</span> : <span className="muted">None</span>}</td></tr>)}
              </tbody></table></div>
            ) : <EmptyState title="No installation totals for this date range" />}
          </section>
          <section className="panel table-panel weather-table-panel">
            <div className="panel-heading"><div><h3>Weather trends</h3><p>Average weather conditions from the synthetic daily dataset.</p></div><span className="weather-icon"><CloudSun size={20} /></span></div>
            <div className="table-scroll"><table><thead><tr><th>Period</th><th>Solar radiation</th><th>Temperature</th><th>Humidity</th><th>Cloud cover</th><th>Rainfall</th></tr></thead><tbody>
              {analytics.trends.map((row) => <tr key={row.periodStart}><td>{row.label}</td><td>{row.averageSolarRadiationKwhM2.toFixed(2)} kWh/m²</td><td>{row.averageTemperatureC.toFixed(1)} °C</td><td>{row.averageHumidityPercent.toFixed(1)}%</td><td>{row.averageCloudCoverPercent.toFixed(1)}%</td><td>{row.averageRainfallMm.toFixed(1)} mm</td></tr>)}
            </tbody></table></div>
          </section>
          <section className="panel table-panel private-demo-panel">
            <div className="panel-heading">
              <div><h3>My private demo readings</h3><p>Only rows associated with your authenticated account are requested.</p></div>
              <button className="button button-subtle" onClick={loadMyPrivateStats} disabled={!selectedInstallation || privateStatsLoading}>
                {privateStatsLoading ? <span className="spinner" /> : <ShieldCheck size={15} />}
                {privateStatsLoading ? "Loading" : "Load my private stats"}
              </button>
            </div>
            {!selectedInstallation ? <p className="small-muted">Select one synthetic installation above to request your personal demo data.</p> : (
              <>
                {privateStatsError?.installationId === selectedInstallation && <p className="inline-error">{privateStatsError.message}</p>}
                {privateStats?.installationId === selectedInstallation && (
                  <>
                    <div className="private-demo-summary">
                      <StatCard title="My approved production" value={formatEnergy(privateStats.approvedEnergyGeneratedKwh)} note={`${privateStats.approvedReadingCount} approved`} icon={Sun} />
                      <StatCard title="My approved consumption" value={formatEnergy(privateStats.approvedEnergyConsumedKwh)} note="Private synthetic rows" icon={Zap} tone="blue" />
                      <StatCard title="My energy balance" value={formatEnergy(privateStats.approvedEnergyBalanceKwh)} note="Approved only" icon={Activity} tone="mint" />
                      <StatCard title="My pending production" value={formatEnergy(privateStats.pendingEnergyGeneratedKwh)} note={`${privateStats.pendingReadingCount} pending`} icon={ClipboardCheck} tone="purple" />
                    </div>
                    <div className="private-reading-list"><div className="table-scroll"><table><thead><tr><th>Date</th><th>Production</th><th>Consumption</th><th>Balance</th><th>Status</th></tr></thead><tbody>
                      {privateStats.readings.map((row) => <tr key={`${row.installationId}-${row.readingDate}`}><td>{friendlyDate(row.readingDate)}</td><td>{formatEnergy(row.energyGeneratedKwh)}</td><td>{formatEnergy(row.energyConsumedKwh)}</td><td>{formatEnergy(row.energyBalanceKwh)}</td><td><StatusBadge status={row.status} /></td></tr>)}
                    </tbody></table></div></div>
                  </>
                )}
              </>
            )}
          </section>
        </>
      ) : <EmptyState icon={BarChart3} title="Analytics unavailable">The demonstration dataset could not be loaded.</EmptyState>}
    </>
  );
}

function ReadingsSection({ data, user, selectedInstallation, runAction }) {
  const [form, setForm] = useState({ readingDate: localDate(), energyGenerated: "", energyConsumed: "", installationId: selectedInstallation || "" });
  const [editing, setEditing] = useState(null);
  const [filter, setFilter] = useState("ALL");
  const [remarks, setRemarks] = useState({});
  const [reviewLoading, setReviewLoading] = useState({});

  useEffect(() => {
    if (!form.installationId && selectedInstallation) setForm((value) => ({ ...value, installationId: selectedInstallation }));
  }, [selectedInstallation, form.installationId]);

  const visible = data.readings.filter((item) => filter === "ALL" || item.status === filter);

  async function submit(event) {
    event.preventDefault();
    const body = {
      readingDate: form.readingDate,
      energyGenerated: Number(form.energyGenerated),
      energyConsumed: Number(form.energyConsumed),
      installation: { id: Number(form.installationId) },
    };
    const endpoint = editing ? `/energy-readings/${editing.id}` : "/energy-readings";
    const method = editing ? "put" : "post";
    const success = await runAction(() => api[method](endpoint, body), editing ? "Reading updated." : "Reading submitted for coordinator review.");
    if (success) {
      setEditing(null);
      setForm({ readingDate: localDate(), energyGenerated: "", energyConsumed: "", installationId: selectedInstallation || "" });
    }
  }

  async function loadReview(id) {
    setReviewLoading({ ...reviewLoading, [id]: true });
    try {
      const response = await api.get(`/energy-readings/${id}/review`);
      setRemarks({
        ...remarks,
        [id]: response.status === 204
          ? "No coordinator remarks yet."
          : response.data.remarks || "No coordinator remarks.",
      });
    } catch (error) {
      setRemarks({ ...remarks, [id]: errorMessage(error) });
    } finally {
      setReviewLoading({ ...reviewLoading, [id]: false });
    }
  }

  const isCoordinator = user.role === "COORDINATOR";

  return (
    <>
      <SectionTitle eyebrow="ENERGY JOURNAL" title={isCoordinator ? "Submitted readings" : "Energy readings"} description={isCoordinator ? "Review submitted production and consumption records." : "Submit your daily energy and follow its coordinator review status."} />
      {!isCoordinator && data.installations.length > 0 && (
        <section className="panel form-panel">
          <div className="panel-heading"><div><h3>{editing ? "Update pending reading" : "Submit a reading"}</h3><p>One submission per installation, participant, and date.</p></div></div>
          <form className="form-grid reading-form" onSubmit={submit}>
            <label className="field"><span>Installation</span><select required value={form.installationId} onChange={(e) => setForm({ ...form, installationId: e.target.value })}>{data.installations.map((item) => <option key={item.id} value={item.id}>{item.installationName}</option>)}</select></label>
            <label className="field"><span>Reading date</span><input type="date" required max={localDate()} value={form.readingDate} onChange={(e) => setForm({ ...form, readingDate: e.target.value })} /></label>
            <label className="field"><span>Energy produced (kWh)</span><input type="number" min="0" step="0.01" required value={form.energyGenerated} onChange={(e) => setForm({ ...form, energyGenerated: e.target.value })} /></label>
            <label className="field"><span>Energy consumed (kWh)</span><input type="number" min="0" step="0.01" required value={form.energyConsumed} onChange={(e) => setForm({ ...form, energyConsumed: e.target.value })} /></label>
            <div className="form-actions"><button className="button button-primary"><Plus size={16} />{editing ? "Save reading" : "Submit for review"}</button>{editing && <button type="button" className="button button-subtle" onClick={() => { setEditing(null); setForm({ readingDate: localDate(), energyGenerated: "", energyConsumed: "", installationId: selectedInstallation || "" }); }}>Cancel</button>}</div>
          </form>
        </section>
      )}
      {!isCoordinator && data.installations.length === 0 && <div className="notice warning notice-flex"><Users size={17} /><span>Join or create an installation before submitting readings.</span></div>}
      <section className="panel table-panel">
        <div className="panel-heading"><div><h3>{isCoordinator ? "All submissions" : "Your reading history"}</h3><p>Coordinator status and remarks update after review.</p></div>
          <label className="filter-select"><Search size={15} /><select value={filter} onChange={(e) => setFilter(e.target.value)}><option value="ALL">All statuses</option><option value="PENDING">Pending</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option></select></label>
        </div>
        {visible.length === 0 ? <EmptyState icon={Activity} title="No readings found">Submitted readings will be listed here.</EmptyState> : (
          <div className="table-scroll"><table><thead><tr><th>Date</th>{isCoordinator && <th>Participant</th>}<th>Installation</th><th>Produced</th><th>Consumed</th><th>Status</th>{!isCoordinator && <th>Actions</th>}</tr></thead>
            <tbody>{visible.map((item) => <tr key={item.id}>
              <td>{friendlyDate(item.readingDate)}</td>{isCoordinator && <td><strong>{item.submittedBy?.name || "—"}</strong><small className="cell-sub">{item.submittedBy?.email}</small></td>}
              <td>{item.installation?.installationName || "—"}</td><td>{formatEnergy(item.energyGenerated)}</td><td>{formatEnergy(item.energyConsumed)}</td>
              <td><div className="status-cell"><StatusBadge status={item.status} />{!isCoordinator && <button className="text-button" onClick={() => loadReview(item.id)}>{reviewLoading[item.id] ? "…" : "Remarks"}</button>}</div>{remarks[item.id] && <small className="remarks-copy">{remarks[item.id]}</small>}</td>
              {!isCoordinator && <td>{item.status === "PENDING" ? <div className="table-actions"><button title="Edit pending reading" className="icon-button" onClick={() => { setEditing(item); setForm({ readingDate: item.readingDate, energyGenerated: item.energyGenerated, energyConsumed: item.energyConsumed, installationId: String(item.installation?.id || "") }); }}><Pencil size={15} /></button><button title="Delete pending reading" className="icon-button danger-icon" onClick={() => window.confirm("Delete this pending reading?") && runAction(() => api.delete(`/energy-readings/${item.id}`), "Reading deleted.")}><Trash2 size={15} /></button></div> : <span className="muted">—</span>}</td>}
            </tr>)}</tbody></table></div>
        )}
      </section>
    </>
  );
}

function DevicesSection({ data, user, runAction }) {
  const [form, setForm] = useState({ deviceName: "", powerRatingWatts: "", quantity: 1, dailyUsageHours: "" });
  const [editing, setEditing] = useState(null);
  const [serverStats, setServerStats] = useState({});
  const [loadError, setLoadError] = useState("");
  const [statsLoading, setStatsLoading] = useState(true);

  useEffect(() => {
    setStatsLoading(true);
    api.get(`/electronic-devices/user/${user.id}/statistics`)
      .then(({ data: result }) => { setServerStats(result); setLoadError(""); })
      .catch((error) => setLoadError(errorMessage(error)))
      .finally(() => setStatsLoading(false));
  }, [user.id, data.devices]);

  const deviceRows = data.devices.map((device) => ({
    ...device,
    daily: number(device.powerRatingWatts) * number(device.quantity) * number(device.dailyUsageHours) / 1000,
  }));
  const topDevice = [...deviceRows].sort((a, b) => b.daily - a.daily)[0];

  async function submit(event) {
    event.preventDefault();
    const body = {
      ...form,
      deviceName: form.deviceName.trim(),
      powerRatingWatts: Number(form.powerRatingWatts),
      quantity: Number(form.quantity),
      dailyUsageHours: Number(form.dailyUsageHours),
    };
    const success = await runAction(
      () => api[editing ? "put" : "post"](editing ? `/electronic-devices/${editing.id}` : "/electronic-devices", body),
      editing ? "Device updated." : "Device added.",
    );
    if (success) {
      setEditing(null);
      setForm({ deviceName: "", powerRatingWatts: "", quantity: 1, dailyUsageHours: "" });
    }
  }

  return (
    <>
      <SectionTitle eyebrow="HOME ENERGY" title="Your devices" description="Estimate appliance usage and find your biggest energy opportunities." />
      <div className="stats-grid device-stats">
        <StatCard title="Estimated daily use" value={statsLoading ? "Loading…" : loadError ? "Unavailable" : formatEnergy(serverStats.TOTAL_DAILY_CONSUMPTION)} note="From your device list" icon={Zap} />
        <StatCard title="Estimated monthly use" value={statsLoading ? "Loading…" : loadError ? "Unavailable" : formatEnergy(serverStats.TOTAL_MONTHLY_CONSUMPTION)} note="30-day estimate" icon={Activity} tone="blue" />
        <StatCard title="Highest-consuming device" value={topDevice ? topDevice.deviceName : "—"} note={topDevice ? `${formatEnergy(topDevice.daily)} each day` : "Add a device to compare"} icon={ArrowUpRight} tone="amber" />
      </div>
      {loadError && <div className="notice warning">{loadError}</div>}
      <section className="panel form-panel">
        <div className="panel-heading"><div><h3>{editing ? "Edit device" : "Add an electronic device"}</h3><p>Daily consumption uses rated watts × quantity × hours ÷ 1,000.</p></div>{editing && <button className="icon-button" onClick={() => setEditing(null)}><X size={17} /></button>}</div>
        <form className="form-grid device-form" onSubmit={submit}>
          <label className="field"><span>Device name</span><input required maxLength={100} value={form.deviceName} onChange={(e) => setForm({ ...form, deviceName: e.target.value })} placeholder="Refrigerator" /></label>
          <label className="field"><span>Power rating (W)</span><input type="number" min="1" step="1" required value={form.powerRatingWatts} onChange={(e) => setForm({ ...form, powerRatingWatts: e.target.value })} /></label>
          <label className="field"><span>Quantity</span><input type="number" min="1" step="1" required value={form.quantity} onChange={(e) => setForm({ ...form, quantity: e.target.value })} /></label>
          <label className="field"><span>Daily use (hours)</span><input type="number" min="0" max="24" step="0.25" required value={form.dailyUsageHours} onChange={(e) => setForm({ ...form, dailyUsageHours: e.target.value })} /></label>
          <div className="form-actions"><button className="button button-primary"><Plus size={16} />{editing ? "Save device" : "Add device"}</button></div>
        </form>
      </section>
      <section className="panel table-panel">
        <div className="panel-heading"><div><h3>Device estimates</h3><p>{deviceRows.length} saved device{deviceRows.length === 1 ? "" : "s"}</p></div></div>
        {deviceRows.length === 0 ? <EmptyState icon={Zap} title="No devices added yet">Add appliances to get a personalized consumption estimate.</EmptyState> : (
          <div className="table-scroll"><table><thead><tr><th>Device</th><th>Power</th><th>Quantity</th><th>Hours / day</th><th>Daily estimate</th><th>Monthly estimate</th><th>Actions</th></tr></thead><tbody>
            {deviceRows.map((device) => <tr key={device.id}><td><strong>{device.deviceName}</strong></td><td>{device.powerRatingWatts} W</td><td>{device.quantity}</td><td>{device.dailyUsageHours} h</td><td>{formatEnergy(device.daily)}</td><td>{formatEnergy(device.daily * 30)}</td><td><div className="table-actions"><button className="icon-button" title="Edit device" onClick={() => { setEditing(device); setForm({ deviceName: device.deviceName, powerRatingWatts: device.powerRatingWatts, quantity: device.quantity, dailyUsageHours: device.dailyUsageHours }); }}><Pencil size={15} /></button><button className="icon-button danger-icon" title="Delete device" onClick={() => window.confirm(`Remove ${device.deviceName}?`) && runAction(() => api.delete(`/electronic-devices/${device.id}`), "Device removed.")}><Trash2 size={15} /></button></div></td></tr>)}
          </tbody></table></div>
        )}
      </section>
      <section className="suggestion-box"><span className="suggestion-icon"><Leaf size={20} /></span><div><strong>Energy-saving idea</strong><p>{topDevice ? `Your highest estimated daily use is ${topDevice.deviceName}. Try reducing its daily runtime or switching it off when not needed.` : "Add your devices to identify your highest-consuming appliance and get a more relevant saving tip."}</p></div></section>
    </>
  );
}

function CommunitySection({ data, user, runAction }) {
  const [form, setForm] = useState({ title: "", content: "" });
  const [editing, setEditing] = useState(null);

  async function submit(event) {
    event.preventDefault();
    const success = await runAction(
      () => api[editing ? "put" : "post"](editing ? `/community-posts/${editing.id}` : "/community-posts", form),
      editing ? "Post updated." : "Your community post is live.",
    );
    if (success) { setEditing(null); setForm({ title: "", content: "" }); }
  }

  return (
    <>
      <SectionTitle eyebrow="COMMUNITY" title="Energy in conversation" description="Share a project update, celebrate a milestone, or learn from your neighbors." />
      <section className="panel form-panel">
        <div className="panel-heading"><div><h3>{editing ? "Edit your post" : "Start a conversation"}</h3><p>Posts are visible to signed-in community members.</p></div></div>
        <form onSubmit={submit} className="post-form">
          <label className="field"><span>Title</span><input required maxLength={140} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="A small win from our rooftop solar…" /></label>
          <label className="field"><span>Message</span><textarea required maxLength={2000} rows="3" value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} placeholder="Tell the community what's happening." /></label>
          <div className="form-actions"><button className="button button-primary"><MessageSquareText size={16} />{editing ? "Save post" : "Publish post"}</button>{editing && <button type="button" className="button button-subtle" onClick={() => { setEditing(null); setForm({ title: "", content: "" }); }}>Cancel</button>}</div>
        </form>
      </section>
      <div className="post-list">
        {data.posts.length === 0 ? <EmptyState icon={MessageSquareText} title="No community activity yet">Be the first to share an update.</EmptyState> : data.posts.map((post) => (
          <article className="panel post-card" key={post.id}>
            <div className="post-avatar">{post.user?.name?.slice(0, 1) || "S"}</div><div className="post-body">
              <div className="post-meta"><strong>{post.user?.name || "Community member"}</strong><span>{friendlyDate(post.createdAt)}</span></div>
              <h3>{post.title}</h3><p>{post.content}</p>
              {post.user?.id === user.id && <div className="post-actions"><button className="text-button" onClick={() => { setEditing(post); setForm({ title: post.title, content: post.content }); window.scrollTo({ top: 0, behavior: "smooth" }); }}><Pencil size={14} /> Edit</button><button className="text-button danger-text" onClick={() => window.confirm("Delete this post?") && runAction(() => api.delete(`/community-posts/${post.id}`), "Post deleted.")}><Trash2 size={14} /> Delete</button></div>}
            </div>
          </article>
        ))}
      </div>
    </>
  );
}

function CoordinatorSection({ data, runAction }) {
  const [filter, setFilter] = useState("PENDING");
  const [remarks, setRemarks] = useState({});
  const [saving, setSaving] = useState({});
  const [search, setSearch] = useState("");
  const visible = data.readings.filter((item) => {
    const matchesStatus = filter === "ALL" || item.status === filter;
    const query = search.toLowerCase();
    const matchesSearch = !query || [item.submittedBy?.name, item.submittedBy?.email, item.installation?.installationName].some((value) => value?.toLowerCase().includes(query));
    return matchesStatus && matchesSearch;
  });
  const flagged = data.readings.filter((item) =>
    item.installation?.capacity && number(item.energyGenerated) > number(item.installation.capacity) * 12,
  );

  async function review(reading, decision) {
    setSaving({ ...saving, [reading.id]: true });
    const success = await runAction(() => api.post("/reading-reviews", {
      decision,
      remarks: remarks[reading.id] || "",
      energyReading: { id: reading.id },
    }), `Reading ${decision.toLowerCase()}.`);
    setSaving({ ...saving, [reading.id]: false });
  }

  return (
    <>
      <SectionTitle eyebrow="COORDINATOR" title="Reading review" description="Review submissions, compare prior records, and leave clear remarks for participants." action={<span className="review-count"><span />{data.readings.filter((item) => item.status === "PENDING").length} awaiting review</span>} />
      {flagged.length > 0 && <section className="alert-panel"><div className="alert-heading"><AlertTriangle size={18} /><div><strong>Manual review alerts</strong><span>Unusual production values are flagged for a human review only. No reading is rejected automatically.</span></div></div><div className="alert-chips">{flagged.slice(0, 6).map((item) => <span key={item.id}>{item.installation?.installationName}: {formatEnergy(item.energyGenerated)} on {friendlyDate(item.readingDate)}</span>)}</div></section>}
      <section className="panel table-panel">
        <div className="panel-heading"><div><h3>Reading queue</h3><p>All submitted readings and current review decisions.</p></div><div className="table-controls"><label className="search-field"><Search size={15} /><input placeholder="Search participant or installation" value={search} onChange={(e) => setSearch(e.target.value)} /></label><label className="filter-select"><select value={filter} onChange={(e) => setFilter(e.target.value)}><option value="PENDING">Pending</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option><option value="ALL">All statuses</option></select></label></div></div>
        {visible.length === 0 ? <EmptyState icon={ClipboardCheck} title="No matching readings">Try another status or search term.</EmptyState> : (
          <div className="table-scroll"><table><thead><tr><th>Date</th><th>Prosumer / participant</th><th>Installation</th><th>Produced</th><th>Consumed</th><th>Status</th><th>Review</th></tr></thead><tbody>
            {visible.map((item) => <tr key={item.id}>
              <td>{friendlyDate(item.readingDate)}{item.energyGenerated > number(item.installation?.capacity) * 12 && <span className="manual-flag"><AlertTriangle size={12} /> Manual check</span>}</td>
              <td><strong>{item.submittedBy?.name || "—"}</strong><small className="cell-sub">{item.submittedBy?.email}</small></td><td>{item.installation?.installationName || "—"}<small className="cell-sub">Capacity {item.installation?.capacity ?? "—"} kW</small></td>
              <td>{formatEnergy(item.energyGenerated)}</td><td>{formatEnergy(item.energyConsumed)}</td><td><StatusBadge status={item.status} /></td>
              <td>{item.status === "PENDING" ? <div className="review-actions"><input aria-label={`Remarks for reading ${item.id}`} placeholder="Optional remarks" value={remarks[item.id] || ""} onChange={(e) => setRemarks({ ...remarks, [item.id]: e.target.value })} /><div><button className="button button-approve" disabled={saving[item.id]} onClick={() => review(item, "APPROVED")}><Check size={14} /> Approve</button><button className="button button-reject" disabled={saving[item.id]} onClick={() => review(item, "REJECTED")}><X size={14} /> Reject</button></div></div> : <span className="muted">{data.reviews.find((review) => review.energyReading?.id === item.id)?.remarks || "Reviewed"}</span>}</td>
            </tr>)}
          </tbody></table></div>
        )}
      </section>
      <section className="panel history-panel">
        <div className="panel-heading"><div><h3>Recent review history</h3><p>Coordinator decisions recorded by the backend.</p></div><ShieldCheck size={20} className="soft-icon" /></div>
        {data.reviews.length === 0 ? <p className="small-muted">No review decisions have been recorded yet.</p> : <div className="review-history">{[...data.reviews].sort((a, b) => String(b.reviewedAt).localeCompare(String(a.reviewedAt))).slice(0, 8).map((review) => <div key={review.id}><StatusBadge status={review.decision} /><span>{review.energyReading?.submittedBy?.name || review.energyReading?.installation?.installationName || "Reading"} · {friendlyDate(review.reviewedAt)}</span><small>{review.remarks || "No remarks"}</small></div>)}</div>}
      </section>
    </>
  );
}

function ReportsSection() {
  const [range, setRange] = useState(() => {
    const end = new Date();
    const start = new Date();
    start.setDate(start.getDate() - 29);
    return { startDate: localDate(start), endDate: localDate(end) };
  });
  const [report, setReport] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function generate(event) {
    event.preventDefault();
    if (range.startDate > range.endDate) {
      setError("Start date must be on or before end date.");
      return;
    }
    setBusy(true);
    setError("");
    try {
      const { data: result } = await api.get("/community-stats/date-range", { params: range });
      setReport(result);
    } catch (requestError) {
      setError(errorMessage(requestError));
      setReport(null);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <SectionTitle eyebrow="COORDINATOR" title="Community reports" description="Review approved community production and consumption for a date range." />
      <section className="panel form-panel">
        <div className="panel-heading"><div><h3>Community date-range report</h3><p>Totals include approved submissions only.</p></div></div>
        <form className="report-form" onSubmit={generate}>
          <label className="field"><span>From</span><input type="date" required value={range.startDate} onChange={(e) => setRange({ ...range, startDate: e.target.value })} /></label>
          <label className="field"><span>To</span><input type="date" required value={range.endDate} onChange={(e) => setRange({ ...range, endDate: e.target.value })} /></label>
          <button className="button button-primary" disabled={busy}>{busy ? <span className="spinner" /> : <Activity size={16} />} Generate report</button>
        </form>
        {error && <p className="inline-error">{error}</p>}
        {report && <div className="report-results"><div><small>Community production</small><strong>{formatEnergy(report.totalEnergyGenerated)}</strong></div><div><small>Community consumption</small><strong>{formatEnergy(report.totalEnergyConsumed)}</strong></div><div><small>Energy difference</small><strong>{formatEnergy(number(report.totalEnergyGenerated) - number(report.totalEnergyConsumed))}</strong></div></div>}
      </section>
    </>
  );
}

function NotificationsSection({ data, runAction }) {
  return (
    <>
      <SectionTitle eyebrow="UPDATES" title="Notifications" description="Review important updates about your readings and community." />
      <div className="notification-list">
        {data.notifications.length === 0 ? <EmptyState icon={Bell} title="You’re all caught up">New reading decisions will appear here.</EmptyState> : [...data.notifications].sort((a, b) => String(b.createdAt).localeCompare(String(a.createdAt))).map((item) => {
          const read = item.read ?? item.isRead;
          return <article className={`panel notification-card ${read ? "is-read" : ""}`} key={item.id}>
            <span className={`notification-mark ${read ? "" : "unread"}`}><Bell size={17} /></span><div><div className="notification-top"><strong>{item.title}</strong><span>{friendlyDate(item.createdAt)}</span></div><p>{item.message}</p></div>
            {!read && <button className="text-button" onClick={() => runAction(() => api.put(`/notifications/${item.id}/read`), "Notification marked as read.")}><Check size={15} /> Mark read</button>}
          </article>;
        })}
      </div>
    </>
  );
}

function ProfileSection({ user, updateProfile }) {
  const [profile, setProfile] = useState({ name: user.name, email: user.email, role: user.role });
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [profileBusy, setProfileBusy] = useState(false);
  const [profileLoading, setProfileLoading] = useState(true);
  const [account, setAccount] = useState({ name: "", email: "", password: "" });
  const [accountBusy, setAccountBusy] = useState(false);
  const [status, setStatus] = useState(null);
  const canCreateAccount = user.role === "MEMBER" || user.role === "COORDINATOR";
  const accountRole = user.role === "MEMBER" ? "MEMBER" : "COORDINATOR";

  useEffect(() => {
    let active = true;
    api.get("/profile/me")
      .then(({ data: result }) => {
        if (active) setProfile(result);
      })
      .catch((error) => {
        if (active) setStatus({ type: "error", text: errorMessage(error, "Unable to load your profile.") });
      })
      .finally(() => {
        if (active) setProfileLoading(false);
      });
    return () => { active = false; };
  }, []);

  async function saveProfile(event) {
    event.preventDefault();
    setProfileBusy(true);
    setStatus(null);
    try {
      const { data: result } = await api.put("/profile/me", {
        name: profile.name.trim(),
        email: profile.email.trim(),
        currentPassword,
        newPassword: newPassword || null,
      });
      updateProfile(result);
      setProfile({ name: result.name, email: result.email, role: result.role });
      setCurrentPassword("");
      setNewPassword("");
      setStatus({ type: "success", text: "Profile updated. Your session has been refreshed." });
    } catch (error) {
      setStatus({ type: "error", text: errorMessage(error, "Unable to update your profile.") });
    } finally {
      setProfileBusy(false);
    }
  }

  async function createAccount(event) {
    event.preventDefault();
    setAccountBusy(true);
    setStatus(null);
    try {
      const { data: created } = await api.post(
        accountRole === "MEMBER" ? "/auth/community-members" : "/auth/coordinators",
        {
          name: account.name.trim(),
          email: account.email.trim(),
          password: account.password,
        },
      );
      setAccount({ name: "", email: "", password: "" });
      setStatus({
        type: "success",
        text: `${created.role} account created for ${created.email}. They can now sign in on the common login page.`,
      });
    } catch (error) {
      setStatus({ type: "error", text: errorMessage(error, "Unable to create the account.") });
    } finally {
      setAccountBusy(false);
    }
  }

  return (
    <>
      <SectionTitle
        eyebrow="ACCOUNT SETTINGS"
        title="Profile & accounts"
        description={canCreateAccount
          ? "Update your sign-in details and manage role-authorized account creation."
          : "Update your sign-in details."}
      />
      {status && <div className={`notice ${status.type}`}>{status.text}</div>}
      <div className="dashboard-grid profile-grid">
        <section className="panel form-panel">
          <div className="panel-heading">
            <div><h3>Your profile</h3><p>Your role is managed by SunShare and cannot be changed here.</p></div>
            <span className="stat-icon mint"><Settings2 size={18} /></span>
          </div>
          {profileLoading ? <div className="chart-empty"><span className="spinner" /> Loading profile…</div> : (
            <form className="form-grid profile-form" onSubmit={saveProfile}>
              <label className="field"><span>Name</span><input required maxLength={100} value={profile.name || ""} onChange={(event) => setProfile({ ...profile, name: event.target.value })} /></label>
              <label className="field"><span>Email</span><input required type="email" maxLength={254} value={profile.email || ""} onChange={(event) => setProfile({ ...profile, email: event.target.value })} /></label>
              <label className="field"><span>Role</span><input value={roleTitles[profile.role] || profile.role || ""} disabled /></label>
              <label className="field"><span>Current password (required to save)</span><input type="password" autoComplete="current-password" required value={currentPassword} onChange={(event) => setCurrentPassword(event.target.value)} /></label>
              <label className="field"><span>New password (optional, max 72 UTF-8 bytes)</span><input type="password" autoComplete="new-password" minLength={8} maxLength={72} value={newPassword} onChange={(event) => setNewPassword(event.target.value)} placeholder="At least 8 characters" /></label>
              <div className="form-actions"><button className="button button-primary" disabled={profileBusy}>{profileBusy ? <span className="spinner" /> : <Check size={16} />} Save profile</button></div>
            </form>
          )}
        </section>
        {canCreateAccount ? (
          <section className="panel form-panel">
            <div className="panel-heading">
              <div>
                <h3>{accountRole === "MEMBER" ? "Create a community member" : "Create a coordinator"}</h3>
                <p>Only your current role can create another account of the same role.</p>
              </div>
              <span className="stat-icon blue"><Users size={18} /></span>
            </div>
            <form className="form-grid profile-form" onSubmit={createAccount}>
              <label className="field"><span>Name</span><input required maxLength={100} value={account.name} onChange={(event) => setAccount({ ...account, name: event.target.value })} /></label>
              <label className="field"><span>Email</span><input required type="email" maxLength={254} value={account.email} onChange={(event) => setAccount({ ...account, email: event.target.value })} /></label>
              <label className="field"><span>Initial password (max 72 UTF-8 bytes)</span><input required type="password" minLength={8} maxLength={72} autoComplete="new-password" value={account.password} onChange={(event) => setAccount({ ...account, password: event.target.value })} /></label>
              <div className="form-actions"><button className="button button-primary" disabled={accountBusy}>{accountBusy ? <span className="spinner" /> : <Plus size={16} />} Create {accountRole === "MEMBER" ? "member" : "coordinator"} account</button></div>
            </form>
          </section>
        ) : null}
      </div>
    </>
  );
}
