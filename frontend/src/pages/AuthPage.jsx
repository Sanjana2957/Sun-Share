import { useState } from "react";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router-dom";
import { ArrowRight, Leaf, LockKeyhole, Mail, UserRound } from "lucide-react";
import { errorMessage } from "../api/client";
import { useAuth } from "../context/AuthContext";

export default function AuthPage({ register = false }) {
  const { user, login, register: createAccount } = useAuth();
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
    <main className="auth-page">
      <section className="auth-story">
        <Link className="brand brand-light" to="/">
          <span className="brand-mark"><Leaf size={21} /></span>
          <span>sunshare</span>
        </Link>
        <div className="story-copy">
          <span className="eyebrow">COMMUNITY ENERGY, CONNECTED</span>
          <h1>Better energy<br />starts <em>together.</em></h1>
          <p>See what your community is producing, share clean energy, and make every kilowatt count.</p>
        </div>
        <div className="story-foot"><span className="sun-dot" /> A brighter way to power your neighborhood</div>
        <div className="story-orb orb-one" /><div className="story-orb orb-two" />
      </section>
      <section className="auth-form-wrap">
        <div className="auth-form">
          <span className="mobile-brand"><Leaf size={20} /> SunShare</span>
          <div className="auth-heading">
            <span className="eyebrow">{register ? "START YOUR JOURNEY" : "WELCOME BACK"}</span>
            <h2>{register ? "Create your account" : "Sign in to SunShare"}</h2>
            <p>{register ? "Join the community and bring your clean-energy setup online." : "Your community energy, all in one place."}</p>
          </div>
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
          {register && <p className="small-muted">Public sign-up creates a prosumer account. Member and coordinator access is provided by your community administrator.</p>}
        </div>
      </section>
    </main>
  );
}
