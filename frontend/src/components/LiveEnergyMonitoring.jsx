import { useEffect, useMemo, useState } from "react";
import {
  Activity, AlertTriangle, BatteryCharging, CloudSun, Gauge, RefreshCw, Sun, Zap,
} from "lucide-react";
import {
  Area, AreaChart, Bar, BarChart, CartesianGrid, Legend, Line, LineChart,
  ResponsiveContainer, Tooltip, XAxis, YAxis,
} from "recharts";
import { api, errorMessage } from "../api/client";

const REFRESH_INTERVAL_MS = 2000;
const HISTORY_INTERVAL_MS = 30000;
const SUMMARY_INTERVAL_MS = 60000;

function energy(value) {
  return `${Number(value || 0).toLocaleString(undefined, { maximumFractionDigits: 2 })} kWh`;
}

function power(value) {
  return `${Number(value || 0).toLocaleString(undefined, { maximumFractionDigits: 2 })} kW`;
}

function chartTime(value) {
  return value
    ? new Date(value).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
    : "Now";
}

function updatedTime(value) {
  return value
    ? new Date(value).toLocaleTimeString([], {
      hour: "2-digit", minute: "2-digit", second: "2-digit",
    })
    : "—";
}

function latestDailyPoints(snapshots = []) {
  const byDay = new Map();
  snapshots.forEach((snapshot) => {
    const previous = byDay.get(snapshot.localDate);
    if (!previous || previous.recordedAt < snapshot.recordedAt) {
      byDay.set(snapshot.localDate, snapshot);
    }
  });
  return Array.from(byDay.values())
    .sort((left, right) => left.localDate.localeCompare(right.localDate))
    .map((snapshot) => ({
      date: new Date(`${snapshot.localDate}T12:00:00`).toLocaleDateString([], {
        month: "short", day: "numeric",
      }),
      generated: snapshot.generatedTodayKwh,
      consumed: snapshot.consumedTodayKwh,
    }));
}

function currentHistoryPoint(current) {
  return current ? [{
    recordedAt: current.updatedAt,
    solarPowerKw: current.solarPowerKw,
    consumptionPowerKw: current.consumptionPowerKw,
    generatedTodayKwh: current.generatedTodayKwh,
    consumedTodayKwh: current.consumedTodayKwh,
  }] : [];
}

function MeterCard({ icon: Icon, label, value, note, tone = "" }) {
  return (
    <article className="meter-card">
      <div className={`meter-card-icon ${tone}`}><Icon size={18} /></div>
      <span>{label}</span>
      <strong>{value}</strong>
      {note && <small>{note}</small>}
    </article>
  );
}

function ChartPanel({ title, description, children }) {
  return (
    <section className="panel meter-chart-panel">
      <div className="panel-heading">
        <div><h3>{title}</h3><p>{description}</p></div>
      </div>
      {children}
    </section>
  );
}

function EmptyChart({ text }) {
  return <div className="meter-chart-empty">{text}</div>;
}

function LiveEnergyMonitoring({ user }) {
  const [installations, setInstallations] = useState([]);
  const [selectedId, setSelectedId] = useState("");
  const [current, setCurrent] = useState(null);
  const [history, setHistory] = useState([]);
  const [daily, setDaily] = useState(null);
  const [monthly, setMonthly] = useState(null);
  const [coordinatorSummary, setCoordinatorSummary] = useState(null);
  const [historyHours, setHistoryHours] = useState("24");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [historyError, setHistoryError] = useState("");

  const isCoordinator = user.role === "COORDINATOR";
  const installationId = selectedId || String(installations[0]?.id || "");

  useEffect(() => {
    if (isCoordinator) return undefined;
    let active = true;
    setLoading(true);
    api.get("/virtual-meter/my-installations")
      .then(({ data }) => {
        if (!active) return;
        const available = Array.isArray(data) ? data : [];
        setInstallations(available);
        setSelectedId((previous) => available.some((item) => String(item.id) === previous)
          ? previous
          : String(available[0]?.id || ""));
        setError("");
      })
      .catch((requestError) => {
        if (active) setError(errorMessage(requestError, "Unable to load your installations."));
      })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [isCoordinator]);

  useEffect(() => {
    if (!isCoordinator) return undefined;
    let active = true;
    let inFlight = false;
    const refresh = async () => {
      if (inFlight) return;
      inFlight = true;
      try {
        const { data } = await api.get("/virtual-meter/coordinator/summary");
        if (active) {
          setCoordinatorSummary(data);
          setError("");
        }
      } catch (requestError) {
        if (active) setError(errorMessage(requestError, "Unable to load simulated meter summary."));
      } finally {
        inFlight = false;
        if (active) setLoading(false);
      }
    };
    refresh();
    const timer = window.setInterval(refresh, REFRESH_INTERVAL_MS);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [isCoordinator]);

  useEffect(() => {
    if (isCoordinator || !installationId) {
      setCurrent(null);
      setHistory([]);
      setDaily(null);
      setMonthly(null);
      return undefined;
    }

    let active = true;
    let currentInFlight = false;
    const base = `/virtual-meter/installation/${installationId}`;
    setCurrent(null);
    setHistory([]);
    setDaily(null);
    setMonthly(null);
    const refreshCurrent = async () => {
      if (currentInFlight) return;
      currentInFlight = true;
      try {
        const { data } = await api.get(`${base}/current`);
        if (active) {
          setCurrent(data);
          setError("");
        }
      } catch (requestError) {
        if (active) setError(errorMessage(requestError, "Unable to load this installation's meter."));
      } finally {
        currentInFlight = false;
        if (active) setLoading(false);
      }
    };
    const refreshHistory = async () => {
      try {
        const { data } = await api.get(`${base}/history`, { params: { hours: historyHours } });
        if (active) {
          setHistory(Array.isArray(data) ? data : []);
          setHistoryError("");
        }
      } catch (requestError) {
        if (active) setHistoryError(errorMessage(requestError, "Unable to load meter history."));
      }
    };
    const refreshSummaries = async () => {
      try {
        const [dailyResponse, monthlyResponse] = await Promise.all([
          api.get(`${base}/daily-summary`),
          api.get(`${base}/monthly-summary`),
        ]);
        if (active) {
          setDaily(dailyResponse.data);
          setMonthly(monthlyResponse.data);
        }
      } catch (requestError) {
        if (active) setHistoryError(errorMessage(requestError, "Unable to load meter summaries."));
      }
    };

    setLoading(true);
    setError("");
    setHistoryError("");
    refreshCurrent();
    refreshHistory();
    refreshSummaries();
    const currentTimer = window.setInterval(refreshCurrent, REFRESH_INTERVAL_MS);
    const historyTimer = window.setInterval(refreshHistory, HISTORY_INTERVAL_MS);
    const summaryTimer = window.setInterval(refreshSummaries, SUMMARY_INTERVAL_MS);
    return () => {
      active = false;
      window.clearInterval(currentTimer);
      window.clearInterval(historyTimer);
      window.clearInterval(summaryTimer);
    };
  }, [historyHours, installationId, isCoordinator]);

  const selectedInstallation = useMemo(
    () => installations.find((item) => String(item.id) === installationId),
    [installations, installationId],
  );
  const powerHistory = useMemo(() => {
    const rows = history.map((snapshot) => ({
      recordedAt: snapshot.recordedAt,
      solarPowerKw: snapshot.solarPowerKw,
      consumptionPowerKw: snapshot.consumptionPowerKw,
      generatedTodayKwh: snapshot.generatedTodayKwh,
      consumedTodayKwh: snapshot.consumedTodayKwh,
    }));
    return rows.length ? rows : currentHistoryPoint(current);
  }, [current, history]);
  const dailyHistory = useMemo(
    () => latestDailyPoints(monthly?.snapshots || []),
    [monthly],
  );

  if (loading && !current && !coordinatorSummary && installations.length === 0) {
    return <main className="loading-screen"><span className="spinner spinner-large" /><p>Loading simulated energy monitoring…</p></main>;
  }

  if (isCoordinator) {
    return (
      <CoordinatorMonitoring
        summary={coordinatorSummary}
        error={error}
        loading={loading}
      />
    );
  }

  return (
    <section className="live-meter-page">
      <div className="section-title live-meter-title">
        <div>
          <span className="eyebrow">VIRTUAL SMART METER</span>
          <h2>Live Energy Monitoring</h2>
          <p>Estimated readings fluctuate every two seconds. Solar output is zero after sunset; simulated household demand continues.</p>
        </div>
        {installations.length > 0 && (
          <label className="meter-installation-select">
            <span>Installation</span>
            <select value={installationId} onChange={(event) => setSelectedId(event.target.value)}>
              {installations.map((item) => (
                <option key={item.id} value={item.id}>{item.installationName}</option>
              ))}
            </select>
          </label>
        )}
      </div>

      <div className="meter-simulated-banner">
        <span className="meter-simulated-dot" />
        <strong>SIMULATED DATA</strong>
        <span>Software estimates only; these are not physical meter readings and are never submitted for approval.</span>
      </div>

      {error && <div className="notice warning notice-flex"><AlertTriangle size={17} /><span>{error}</span></div>}
      {historyError && <div className="notice warning notice-flex"><AlertTriangle size={17} /><span>{historyError}</span></div>}

      {!loading && installations.length === 0 && (
        <div className="panel"><div className="meter-empty-state">
          <Sun size={24} />
          <strong>No accessible installations</strong>
          <span>Virtual meter data is available only for installations you own or participate in.</span>
        </div></div>
      )}

      {selectedInstallation && current && (
        <>
          <div className="meter-context-row">
            <div>
              <strong>{selectedInstallation.installationName}</strong>
              <span>{selectedInstallation.location}{selectedInstallation.region ? ` · ${selectedInstallation.region}` : ""} · {selectedInstallation.capacityKw} kW</span>
              {selectedInstallation.participantNames?.length > 0 && (
                <span>Participants: {selectedInstallation.participantNames.join(", ")}</span>
              )}
            </div>
            <div className="meter-source">
              <span className="meter-source-badge">{current.source}</span>
              <span>{current.dataSource === "WEATHER_BASED_SIMULATION" ? "Weather-based simulation" : "Fallback simulation"}</span>
              <small>Updated {updatedTime(current.updatedAt)}</small>
            </div>
          </div>

          <div className="meter-cards-grid">
            <MeterCard icon={Sun} label="Solar production" value={power(current.solarPowerKw)} note={current.solarPowerKw === 0 ? "No sunlight at this local hour" : "Weather-based current estimate"} />
            <MeterCard icon={Zap} label="Installation consumption" value={power(current.consumptionPowerKw)} note={current.consumptionSource === "FALLBACK_DEMO_PROFILE" ? "Simulated household and device load" : "Registered devices + household base load"} tone="blue" />
            <MeterCard icon={Activity} label="Energy surplus / deficit" value={power(current.surplusDeficitKw)} note="Production minus consumption" tone={current.surplusDeficitKw >= 0 ? "mint" : "amber"} />
            <MeterCard icon={Sun} label="Generated today" value={energy(current.generatedTodayKwh)} note="Simulated estimate" />
            <MeterCard icon={Zap} label="Consumed today" value={energy(current.consumedTodayKwh)} note="Installation total" tone="blue" />
            <MeterCard icon={Sun} label="Generated this month" value={energy(current.generatedThisMonthKwh)} note={monthly?.period || "Simulated estimate"} />
            <MeterCard icon={Zap} label="Consumed this month" value={energy(current.consumedThisMonthKwh)} note={monthly?.period || "Simulated estimate"} tone="blue" />
            {current.myConsumptionPowerKw !== null && current.myConsumptionPowerKw !== undefined && (
              <MeterCard
                icon={Activity}
                label="My current consumption"
                value={power(current.myConsumptionPowerKw)}
                note={`My estimate today: ${energy(current.myConsumedTodayKwh)}`}
                tone="mint"
              />
            )}
          </div>

          <div className="meter-chart-grid">
            <ChartPanel title="Live production vs consumption" description={`Recent simulated power, shown over the last ${historyHours} hours.`}>
              <div className="meter-chart-controls">
                <label>History
                  <select value={historyHours} onChange={(event) => setHistoryHours(event.target.value)}>
                    <option value="6">6 hours</option>
                    <option value="12">12 hours</option>
                    <option value="24">24 hours</option>
                    <option value="168">7 days</option>
                  </select>
                </label>
              </div>
              {powerHistory.length > 0 ? (
                <div className="meter-chart-wrap">
                  <ResponsiveContainer width="100%" height="100%">
                    <AreaChart data={powerHistory}>
                      <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="recordedAt" tickFormatter={chartTime} minTickGap={24} />
                      <YAxis unit=" kW" width={58} />
                      <Tooltip labelFormatter={chartTime} formatter={(value) => [`${value} kW`, "Power"]} />
                      <Legend />
                      <Area type="monotone" dataKey="solarPowerKw" name="Solar production" stroke="var(--chart-production)" fill="var(--chart-production-fill)" />
                      <Area type="monotone" dataKey="consumptionPowerKw" name="Consumption" stroke="var(--chart-consumption)" fill="var(--chart-consumption-fill)" />
                    </AreaChart>
                  </ResponsiveContainer>
                </div>
              ) : <EmptyChart text="Snapshots appear here as the virtual meter runs." />}
            </ChartPanel>

            <ChartPanel title="Today's energy activity" description="Cumulative generated and consumed energy from simulated snapshots.">
              {daily?.snapshots?.length > 0 ? (
                <div className="meter-chart-wrap">
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={daily.snapshots}>
                      <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="recordedAt" tickFormatter={chartTime} minTickGap={24} />
                      <YAxis unit=" kWh" width={62} />
                      <Tooltip labelFormatter={chartTime} formatter={(value) => [`${value} kWh`]} />
                      <Legend />
                      <Line type="monotone" dataKey="generatedTodayKwh" name="Generated" stroke="var(--chart-production)" dot={false} />
                      <Line type="monotone" dataKey="consumedTodayKwh" name="Consumed" stroke="var(--chart-consumption)" dot={false} />
                    </LineChart>
                  </ResponsiveContainer>
                </div>
              ) : <EmptyChart text="Today's simulated energy history is being collected." />}
            </ChartPanel>
          </div>

          <div className="meter-chart-grid meter-chart-grid-lower">
            <ChartPanel title="Daily comparison this month" description="Latest simulated daily totals recorded for this installation.">
              {dailyHistory.length > 0 ? (
                <div className="meter-chart-wrap">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={dailyHistory}>
                      <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="date" minTickGap={16} />
                      <YAxis unit=" kWh" width={62} />
                      <Tooltip formatter={(value) => [`${value} kWh`]} />
                      <Legend />
                      <Bar dataKey="generated" name="Generated" fill="var(--chart-production)" radius={[4, 4, 0, 0]} />
                      <Bar dataKey="consumed" name="Consumed" fill="var(--chart-consumption)" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              ) : <EmptyChart text="Monthly comparisons appear after snapshots are collected." />}
            </ChartPanel>

            <section className="panel meter-info-panel">
              <div className="panel-heading"><div><h3>Estimated system details</h3><p>Values below are simulated, not measured.</p></div><Gauge size={19} /></div>
              <div className="meter-estimated-list">
                <div><span>Estimated voltage</span><strong>{current.estimatedVoltageV} V</strong></div>
                <div><span>Estimated current</span><strong>{current.estimatedCurrentA} A</strong></div>
                <div><span>Estimated power factor</span><strong>{current.estimatedPowerFactor}</strong></div>
                <div><span>Solar performance</span><strong>{current.solarPerformancePercent}%</strong></div>
                {current.batteryChargePercent !== null && current.batteryChargePercent !== undefined && (
                  <div><span>Simulated battery charge</span><strong><BatteryCharging size={14} /> {current.batteryChargePercent}%</strong></div>
                )}
              </div>
              {user.role !== "PROSUMER" && (
                <div className="meter-weather-box">
                  <CloudSun size={17} />
                  <div>
                    <strong>{current.weatherCondition || "Weather unavailable"}</strong>
                    <span>
                      {current.temperatureCelsius !== null && current.temperatureCelsius !== undefined
                        ? `${current.temperatureCelsius}°C · `
                        : ""}
                      {current.cloudCoverPercent !== null && current.cloudCoverPercent !== undefined
                        ? `${current.cloudCoverPercent}% cloud cover · `
                        : ""}
                      {current.rainfallMillimeters !== null && current.rainfallMillimeters !== undefined
                        ? `${current.rainfallMillimeters} mm rain`
                        : "Current weather estimate"}
                    </span>
                  </div>
                </div>
              )}
              <p className="meter-source-note">
                {current.dataSource === "WEATHER_BASED_SIMULATION"
                  ? "Production is shaped by the current weather forecast."
                  : "Weather is unavailable; a clearly labelled fallback solar model is active."}
              </p>
            </section>
          </div>
        </>
      )}
    </section>
  );
}

function CoordinatorMonitoring({ summary, error, loading }) {
  const installations = summary?.installations || [];
  const dailyHistory = summary?.dailyHistory || [];
  const installationChart = installations.map((item) => ({
    name: item.installationName,
    production: item.solarPowerKw,
    consumption: item.consumptionPowerKw,
  }));

  return (
    <section className="live-meter-page">
      <div className="section-title live-meter-title">
        <div>
          <span className="eyebrow">COORDINATOR OVERVIEW</span>
          <h2>Live Energy Monitoring</h2>
          <p>Installation-wide virtual meter estimates, separate from approved community readings.</p>
        </div>
        <span className="meter-updating"><RefreshCw size={14} className={loading ? "meter-spin" : ""} /> Refreshes every 2 seconds</span>
      </div>
      <div className="meter-simulated-banner">
        <span className="meter-simulated-dot" />
        <strong>SIMULATED DATA</strong>
        <span>These estimates are not physical meter measurements and cannot be approved as submitted readings.</span>
      </div>
      {error && <div className="notice warning notice-flex"><AlertTriangle size={17} /><span>{error}</span></div>}
      {summary && (
        <>
          <div className="meter-cards-grid meter-coordinator-cards">
            <MeterCard icon={Sun} label="Installations monitored" value={summary.installationsMonitored} note="Accessible system-wide" />
            <MeterCard icon={Sun} label="Current solar production" value={power(summary.currentProductionKw)} note="Aggregate simulated power" />
            <MeterCard icon={Zap} label="Current consumption" value={power(summary.currentConsumptionKw)} note="Aggregate simulated power" tone="blue" />
            <MeterCard icon={Activity} label="Energy surplus / deficit" value={power(summary.currentSurplusDeficitKw)} note="Production minus consumption" tone="mint" />
            <MeterCard icon={Sun} label="Generated today" value={energy(summary.generatedTodayKwh)} note="Simulated estimate" />
            <MeterCard icon={Zap} label="Consumed today" value={energy(summary.consumedTodayKwh)} note="Simulated estimate" tone="blue" />
          </div>
          <div className="meter-chart-grid">
            <ChartPanel title="Installation-wise current power" description="Simulated production and consumption; no approved readings are included.">
              {installationChart.length > 0 ? (
                <div className="meter-chart-wrap">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={installationChart}>
                      <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="name" minTickGap={16} />
                      <YAxis unit=" kW" width={58} />
                      <Tooltip formatter={(value) => [`${value} kW`]} />
                      <Legend />
                      <Bar dataKey="production" name="Solar production" fill="var(--chart-production)" radius={[4, 4, 0, 0]} />
                      <Bar dataKey="consumption" name="Consumption" fill="var(--chart-consumption)" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              ) : <EmptyChart text="No installations are available to monitor." />}
            </ChartPanel>
            <ChartPanel title="Historical daily comparison" description="Latest aggregate simulated totals from saved snapshots.">
              {dailyHistory.length > 0 ? (
                <div className="meter-chart-wrap">
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={dailyHistory}>
                      <CartesianGrid stroke="var(--chart-grid)" vertical={false} />
                      <XAxis dataKey="date" minTickGap={16} />
                      <YAxis unit=" kWh" width={62} />
                      <Tooltip formatter={(value) => [`${value} kWh`]} />
                      <Legend />
                      <Line type="monotone" dataKey="generatedKwh" name="Generated" stroke="var(--chart-production)" dot={false} />
                      <Line type="monotone" dataKey="consumedKwh" name="Consumed" stroke="var(--chart-consumption)" dot={false} />
                    </LineChart>
                  </ResponsiveContainer>
                </div>
              ) : <EmptyChart text="Daily comparison will populate after the first snapshots." />}
            </ChartPanel>
          </div>
          <section className="panel meter-installation-table-panel">
            <div className="panel-heading"><div><h3>Installation monitoring</h3><p>Simulated values only. Actual approvals are managed separately.</p></div></div>
            <div className="meter-table-scroll">
              <table className="meter-table">
                <thead><tr><th>Installation</th><th>Source / weather</th><th>Solar</th><th>Consumption</th><th>Balance</th><th>Generated today</th><th>Consumed today</th><th>Solar performance</th></tr></thead>
                <tbody>
                  {installations.map((item) => (
                    <tr key={item.installationId}>
                      <td><strong>{item.installationName}</strong></td>
                      <td><span className="meter-source-badge">{item.source}</span><small>{item.weatherCondition || (item.dataSource === "WEATHER_BASED_SIMULATION" ? "Weather-based" : "Fallback")}</small></td>
                      <td>{power(item.solarPowerKw)}</td>
                      <td>{power(item.consumptionPowerKw)}</td>
                      <td>{power(item.surplusDeficitKw)}</td>
                      <td>{energy(item.generatedTodayKwh)}</td>
                      <td>{energy(item.consumedTodayKwh)}</td>
                      <td>{item.solarPerformancePercent}%</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
          <p className="meter-footnote">Last update: {summary.updatedAt ? new Date(summary.updatedAt).toLocaleTimeString() : "—"}. All coordinator monitoring figures are simulated and are never treated as approved actual readings.</p>
        </>
      )}
    </section>
  );
}

export default LiveEnergyMonitoring;
