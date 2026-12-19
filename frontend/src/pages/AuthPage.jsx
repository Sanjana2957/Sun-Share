import { useState } from "react";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router-dom";
import {
  ArrowRight, BarChart3, Leaf, LockKeyhole, Mail, Moon, ShieldCheck, Sparkles,
  Sun, UserRound, Users, Zap,
} from "lucide-react";
import { errorMessage } from "../api/client";
import { useAuth } from "../context/AuthContext";
import { useTheme } from "../context/ThemeContext";

export default function AuthPage({ register = false }) {
  const { user, login, register: createAccount } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [search] = useSearchParams();
  const [values, setValues] = useState({ name: "", email: "", password: "" });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to="/dashboard" replace />;

  function change(event) {
    setValues({ ...values, [event.target.name]: event.target.value });
  }

  async function submit(event) {
    event.preventDefault();
    setError("");
    setBusy(true);
    try {
      if (register) await createAccount(values.name.trim(), values.email.trim(), values.password);
      else await login(values.email.trim(), values.password);
      navigate("/dashboard", { replace: true });
    } catch (requestError) {
      setError(errorMessage(requestError, "We couldn't sign you in."));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className={`auth-page${register ? " auth-page-register" : ""}`}>
      <header className="auth-topbar">
        <Link className="auth-brand" to="/">
          <span className="brand-mark"><Leaf size={21} /></span>
          <span className="auth-brand-copy"><strong>sunshare</strong><small>COMMUNITY ENERGY</small></span>
        </Link>
        <div className="auth-top-actions">
          <span className="auth-secure"><ShieldCheck size={15} /> Secure community access</span>
          <button
            className="icon-button theme-toggle auth-theme-toggle"
            aria-label={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
            aria-pressed={theme === "dark"}
            title={theme === "dark" ? "Switch to light theme" : "Switch to dark theme"}
            onClick={toggleTheme}
          >
            {theme === "dark" ? <Sun size={18} /> : <Moon size={18} />}
          </button>
        </div>
      </header>

      <div className="auth-shell">
        <section className="auth-visual" aria-label="SunShare platform overview">
          <div className="visual-topline"><span className="visual-live-dot" /> COMMUNITY ENERGY, CONNECTED</div>
          <div className="visual-copy">
            <span className="visual-kicker"><Sparkles size={14} /> A brighter way to power your neighborhood</span>
            <h1>Clean energy.<br /><em>Shared momentum.</em></h1>
            <p>Bring your local energy story together—from the panels on your roof to the people powering change beside you.</p>
          </div>
          <div className="visual-features">
            <div><span><Sun size={17} /></span><strong>Production insights</strong><small>See your clean-energy contribution</small></div>
            <div><span><Users size={17} /></span><strong>Community connected</strong><small>Make local energy visible</small></div>
            <div><span><BarChart3 size={17} /></span><strong>Progress, made clear</strong><small>Follow activity and approvals</small></div>
          </div>
          <div className="visual-art" aria-hidden="true">
            <div className="art-halo art-halo-one" />
            <div className="art-halo art-halo-two" />
            <div className="art-sun"><Sun size={24} /></div>
            <div className="art-spark art-spark-one"><Zap size={15} /></div>
            <div className="art-spark art-spark-two"><Leaf size={16} /></div>
            <svg viewBox="0 0 460 180" role="presentation">
              <path className="art-chart-fill" d="M0 145 C45 138 54 100 105 112 S174 89 214 98 S275 52 323 73 S390 31 460 14 V180 H0Z" />
              <path className="art-chart-line" d="M0 145 C45 138 54 100 105 112 S174 89 214 98 S275 52 323 73 S390 31 460 14" />
              <circle cx="323" cy="73" r="5" /><circle cx="460" cy="14" r="5" />
            </svg>
            <div className="art-caption"><span className="art-caption-icon"><Leaf size={15} /></span><span><strong>Energy that brings us together</strong><small>Designed for your local community</small></span></div>
          </div>
        </section>

        <section className="auth-content">
          <div className="auth-mobile-brand"><span className="brand-mark"><Leaf size={18} /></span><strong>sunshare</strong></div>
          <div className="auth-form">
            <span className="auth-form-label">{register ? "GET STARTED" : "WELCOME BACK"}</span>
            <div className="auth-heading">
              <h2>{register ? "Create your account" : "Sign in to SunShare"}</h2>
              <p>{register ? "Join your community’s clean-energy network." : "Your community energy, all in one place."}</p>
            </div>
            {register && <div className="account-role"><span><Sun size={15} /></span><div><strong>Prosumer account</strong><small>Public registration is for energy producers</small></div></div>}
            {search.get("expired") && <div className="notice warning">Your session expired. Please sign in again.</div>}
            {error && <div className="notice error">{error}</div>}
            <form onSubmit={submit} className="form-stack">
              {register && (
                <label className="field">
                  <span>Your name</span>
                  <div className="input-icon"><UserRound size={17} /><input name="name" value={values.name} onChange={change} autoComplete="name" required maxLength={100} placeholder="e.g. Alex Green" /></div>
                </label>
              )}
              <label className="field">
                <span>Email address</span>
                <div className="input-icon"><Mail size={17} /><input name="email" type="email" value={values.email} onChange={change} autoComplete="email" required maxLength={254} placeholder="you@example.com" /></div>
              </label>
              <label className="field">
                <span>Password</span>
                <div className="input-icon"><LockKeyhole size={17} /><input name="password" type="password" value={values.password} onChange={change} autoComplete={register ? "new-password" : "current-password"} required minLength={8} maxLength={register ? 72 : 100} placeholder="At least 8 characters" /></div>
              </label>
              <button className="button button-primary auth-submit" disabled={busy}>
                {busy ? <span className="spinner" /> : <>{register ? "Create account" : "Sign in"} <ArrowRight size={17} /></>}
              </button>
            </form>
            <p className="auth-switch">
              {register ? "Already part of the community?" : "New to clean community energy?"}
              {" "}<Link to={register ? "/login" : "/register"}>{register ? "Sign in" : "Create an account"}</Link>
            </p>
            {register && <p className="small-muted">Member and coordinator access is provided by your community administrator.</p>}
          </div>
        </section>
      </div>
      <footer className="auth-footer"><span>© SunShare · Community energy, connected</span><span><ShieldCheck size={14} /> Your energy workspace, in one place</span></footer>
    </main>
  );
}
