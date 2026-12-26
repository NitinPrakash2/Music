import { useRef, useState } from 'react';
import { ChevronLeft, User, Mail, Lock, Eye, EyeOff, AlertCircle, Loader2, ArrowRight } from 'lucide-react';

const API = import.meta.env.VITE_API_URL || '';

export default function Auth({ onAuth, onBack }) {
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [showPass, setShowPass] = useState(false);
  const [dropletAnim, setDropletAnim] = useState('');
  const [dragPct, setDragPct] = useState(null);
  const toggleRef = useRef(null);
  const dragStartRef = useRef(null);

  const switchMode = (nextMode) => {
    if (nextMode === mode) return;
    setDropletAnim(nextMode === 'signup' ? 'to-signup' : 'to-login');
    setMode(nextMode);
    setError('');
  };

  const handleTogglePointerDown = (e) => {
    const el = toggleRef.current;
    if (!el) return;
    dragStartRef.current = { x: e.clientX, moved: false };
  };

  const handleTogglePointerMove = (e) => {
    const start = dragStartRef.current;
    const el = toggleRef.current;
    if (!start || !el) return;
    if (Math.abs(e.clientX - start.x) > 6) start.moved = true;
    if (!start.moved) return;
    const rect = el.getBoundingClientRect();
    const rel = ((e.clientX - rect.left) / rect.width) * 100;
    const clamped = Math.max(0, Math.min(100, (rel - 25) * 2));
    setDragPct(clamped);
  };

  const handleTogglePointerUp = () => {
    const start = dragStartRef.current;
    dragStartRef.current = null;
    if (!start || !start.moved) {
      setDragPct(null);
      return;
    }
    const targetMode = (dragPct ?? (mode === 'login' ? 0 : 100)) >= 50 ? 'signup' : 'login';
    setDragPct(null);
    switchMode(targetMode);
  };

  const set = (k, v) => setForm(f => ({ ...f, [k]: v }));

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const body = mode === 'login'
        ? { email: form.email, password: form.password }
        : { name: form.name, email: form.email, password: form.password };
      const res = await fetch(`${API}/api/auth/${mode}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Something went wrong');
      localStorage.setItem('rx_token', data.token);
      localStorage.setItem('rx_user', JSON.stringify(data.user));
      onAuth(data.user);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  const isLogin = mode === 'login';

  return (
    <>
      <style>
        {`
          @import url('https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap');

          .auth-wrapper {
            min-height: 100vh;
            min-height: 100dvh;
            display: flex;
            flex-direction: column;
            align-items: center;
            justify-content: center;
            background-color: #050505;
            background-image:
              radial-gradient(circle at 50% -10%, rgba(30, 215, 96, 0.2) 0%, transparent 55%),
              radial-gradient(circle at 85% 90%, rgba(16, 185, 129, 0.08) 0%, transparent 45%);
            font-family: 'Plus Jakarta Sans', -apple-system, BlinkMacSystemFont, sans-serif;
            padding: 20px;
            color: #ffffff;
            position: relative;
            overflow-x: hidden;
            overflow-y: auto;
          }

          /* Subtle vinyl groove rings in background */
          .vinyl-ring {
            position: fixed;
            border-radius: 50%;
            border: 1px solid rgba(30, 215, 96, 0.06);
            pointer-events: none;
            top: 50%;
            left: 50%;
            transform: translate(-50%, -50%);
            z-index: 0;
          }
          .vinyl-ring.r1 { width: 380px; height: 380px; }
          .vinyl-ring.r2 { width: 560px; height: 560px; border-color: rgba(255, 255, 255, 0.03); }
          .vinyl-ring.r3 { width: 740px; height: 740px; border-color: rgba(30, 215, 96, 0.03); }

          .auth-card {
            width: 100%;
            max-width: 420px;
            background: rgba(18, 18, 20, 0.72);
            border: 1px solid rgba(255, 255, 255, 0.08);
            border-radius: 28px;
            padding: 36px 34px 32px;
            backdrop-filter: blur(24px);
            -webkit-backdrop-filter: blur(24px);
            box-shadow: 0 28px 60px rgba(0, 0, 0, 0.55), 0 0 0 1px rgba(255, 255, 255, 0.02) inset;
            z-index: 1;
            animation: cardEntrance 0.45s cubic-bezier(0.16, 1, 0.3, 1) forwards;
            opacity: 0;
            transform: translateY(14px);
            position: relative;
          }

          .auth-topbar {
            display: flex;
            align-items: center;
            justify-content: space-between;
            margin-bottom: 18px;
          }

          .back-btn {
            width: 36px;
            height: 36px;
            display: inline-flex;
            align-items: center;
            justify-content: center;
            padding: 0;
            background: linear-gradient(180deg, rgba(255, 255, 255, 0.08) 0%, rgba(255, 255, 255, 0.03) 100%);
            border: 1px solid rgba(255, 255, 255, 0.12);
            border-radius: 50%;
            color: #e4e4e7;
            cursor: pointer;
            backdrop-filter: blur(16px);
            -webkit-backdrop-filter: blur(16px);
            box-shadow: 0 1px 0 rgba(255, 255, 255, 0.08) inset, 0 4px 12px rgba(0, 0, 0, 0.35);
            transition: background 0.2s ease, border-color 0.2s ease, color 0.2s ease, transform 0.2s cubic-bezier(0.16, 1, 0.3, 1);
          }
          .back-btn svg {
            transition: transform 0.2s cubic-bezier(0.16, 1, 0.3, 1);
          }
          .back-btn:hover {
            background: rgba(255, 255, 255, 0.12);
            border-color: rgba(30, 215, 96, 0.45);
            color: #1ed760;
          }
          .back-btn:hover svg {
            transform: translateX(-1.5px);
          }
          .back-btn:active {
            transform: scale(0.92);
          }

          /* Animated Music Equalizer Pill */
          .eq-pill {
            display: inline-flex;
            align-items: center;
            gap: 7px;
            padding: 5px 11px;
            border-radius: 100px;
            background: rgba(30, 215, 96, 0.1);
            border: 1px solid rgba(30, 215, 96, 0.22);
            color: #1ed760;
            font-size: 0.72rem;
            font-weight: 600;
            letter-spacing: 0.2px;
          }
          .eq-bars {
            display: inline-flex;
            align-items: flex-end;
            gap: 2px;
            height: 11px;
          }
          .eq-bars span {
            width: 2.5px;
            background: #1ed760;
            border-radius: 2px;
            animation: eqBounce 1s ease-in-out infinite;
          }
          .eq-bars span:nth-child(1) { height: 5px; animation-delay: 0s; }
          .eq-bars span:nth-child(2) { height: 11px; animation-delay: 0.2s; }
          .eq-bars span:nth-child(3) { height: 7px; animation-delay: 0.4s; }
          .eq-bars span:nth-child(4) { height: 9px; animation-delay: 0.15s; }

          .auth-header {
            text-align: center;
            margin-bottom: 22px;
          }

          .auth-logo {
            display: inline-flex;
            align-items: center;
            justify-content: center;
            width: 52px;
            height: 52px;
            background: rgba(30, 215, 96, 0.12);
            border: 1px solid rgba(30, 215, 96, 0.22);
            border-radius: 16px;
            margin-bottom: 12px;
            box-shadow: none;
          }

          .auth-title {
            font-size: 1.6rem;
            font-weight: 800;
            color: #ffffff;
            margin: 0 0 4px;
            letter-spacing: -0.02em;
          }

          .auth-subtitle {
            font-size: 0.88rem;
            color: #a1a1aa;
            margin: 0;
          }

          /* Segmented Control — iOS 26 Liquid Water Droplet */
          .toggle-container {
            display: flex;
            background: rgba(255, 255, 255, 0.03);
            border-radius: 16px;
            padding: 4px;
            margin-bottom: 22px;
            border: 1px solid rgba(255, 255, 255, 0.08);
            box-shadow: inset 0 2px 8px rgba(0, 0, 0, 0.55);
            position: relative;
            touch-action: pan-y;
            user-select: none;
          }

          .toggle-btn {
            flex: 1;
            padding: 9px 0;
            border-radius: 12px;
            font-size: 0.85rem;
            font-weight: 700;
            border: none;
            cursor: pointer;
            transition: color 0.25s ease;
            background: transparent;
            color: #71717a;
            position: relative;
            z-index: 2;
            font-family: inherit;
          }

          .toggle-btn.active {
            color: #ffffff;
          }

          .toggle-slider {
            position: absolute;
            top: 4px;
            bottom: 4px;
            width: calc(50% - 4px);
            background: linear-gradient(180deg, rgba(255, 255, 255, 0.1) 0%, rgba(255, 255, 255, 0.02) 100%);
            border: 1px solid rgba(255, 255, 255, 0.18);
            border-radius: 12px;
            backdrop-filter: blur(18px) saturate(220%) contrast(1.08);
            -webkit-backdrop-filter: blur(18px) saturate(220%) contrast(1.08);
            transition: transform 0.46s cubic-bezier(0.22, 1, 0.36, 1);
            will-change: transform;
            z-index: 1;
            overflow: hidden;
            box-shadow:
              inset 0 1px 0 rgba(255, 255, 255, 0.42),
              inset 0 -1px 0 rgba(0, 0, 0, 0.35),
              0 4px 14px rgba(0, 0, 0, 0.4);
          }

          .toggle-slider::before {
            content: '';
            position: absolute;
            inset: 0;
            border-radius: inherit;
            background: radial-gradient(
              ellipse 80% 55% at 50% 15%,
              rgba(255, 255, 255, 0.24) 0%,
              rgba(110, 231, 183, 0.06) 55%,
              transparent 80%
            );
            pointer-events: none;
          }

          .toggle-slider::after {
            content: '';
            position: absolute;
            inset: 0;
            border-radius: inherit;
            padding: 1px;
            background: linear-gradient(135deg, rgba(255,255,255,0.45), rgba(110,231,183,0.18) 55%, rgba(255,255,255,0.22));
            -webkit-mask: linear-gradient(#fff 0 0) content-box, linear-gradient(#fff 0 0);
            -webkit-mask-composite: xor;
            mask-composite: exclude;
            pointer-events: none;
          }

          .toggle-slider.is-dragging {
            transition: none;
          }

          .toggle-droplet-glint {
            position: absolute;
            inset: -2px;
            border-radius: inherit;
            background: radial-gradient(
              circle at 50% 50%,
              rgba(255, 255, 255, 0.32) 0%,
              rgba(110, 231, 183, 0.14) 45%,
              transparent 72%
            );
            opacity: 0;
            pointer-events: none;
            animation: dropletRipple 0.5s cubic-bezier(0.22, 1, 0.36, 1) forwards;
          }

          @keyframes dropletRipple {
            0% { opacity: 0.75; transform: scaleX(0.65) scaleY(0.82); }
            50% { opacity: 0.45; transform: scaleX(1.15) scaleY(1.06); }
            100% { opacity: 0; transform: scaleX(1.35) scaleY(1.1); }
          }

          .name-field-wrap {
            max-height: 0;
            opacity: 0;
            overflow: hidden;
            transform: translateY(-6px);
            transition:
              max-height 0.38s cubic-bezier(0.22, 1, 0.36, 1),
              opacity 0.28s ease,
              transform 0.36s cubic-bezier(0.22, 1, 0.36, 1);
            pointer-events: none;
          }
          .name-field-wrap.open {
            max-height: 110px;
            opacity: 1;
            transform: translateY(0);
            pointer-events: auto;
          }

          /* Form Styles */
          .form-group {
            margin-bottom: 15px;
            position: relative;
          }

          .form-label {
            font-size: 0.72rem;
            font-weight: 700;
            color: #a1a1aa;
            display: block;
            margin-bottom: 6px;
            text-transform: uppercase;
            letter-spacing: 0.6px;
          }

          .input-wrapper {
            position: relative;
            display: flex;
            align-items: center;
          }

          .input-icon {
            position: absolute;
            left: 14px;
            color: #71717a;
            transition: color 0.25s ease;
            pointer-events: none;
          }

          .auth-input {
            width: 100%;
            padding: 13px 14px 13px 42px;
            border-radius: 14px;
            background: rgba(255, 255, 255, 0.04);
            border: 1px solid rgba(255, 255, 255, 0.1);
            color: #ffffff;
            font-size: 0.92rem;
            font-family: inherit;
            outline: none;
            transition: all 0.25s ease;
          }

          .auth-input::placeholder {
            color: #52525b;
          }

          .auth-input:-webkit-autofill,
          .auth-input:-webkit-autofill:hover,
          .auth-input:-webkit-autofill:focus,
          .auth-input:-webkit-autofill:active {
            -webkit-box-shadow: 0 0 0 1000px #0d120f inset !important;
            -webkit-text-fill-color: #ffffff !important;
            caret-color: #ffffff;
            transition: background-color 5000s ease-in-out 0s;
          }

          .auth-input:hover {
            border-color: rgba(255, 255, 255, 0.2);
            background: rgba(255, 255, 255, 0.06);
          }

          .auth-input:focus {
            border-color: #1ed760;
            background: rgba(0, 0, 0, 0.65);
            box-shadow: 0 0 0 3px rgba(30, 215, 96, 0.12);
          }

          .auth-input:focus + .input-icon,
          .auth-input:not(:placeholder-shown) + .input-icon {
            color: #1ed760;
          }

          .error-msg {
            background: rgba(239, 68, 68, 0.1);
            border: 1px solid rgba(239, 68, 68, 0.25);
            border-radius: 12px;
            padding: 10px 13px;
            font-size: 0.82rem;
            color: #fca5a5;
            display: flex;
            align-items: center;
            gap: 8px;
            margin-bottom: 14px;
            animation: slideDown 0.25s ease;
          }

          .submit-btn {
            width: 100%;
            margin-top: 6px;
            padding: 11px 18px;
            border-radius: 12px;
            border: none;
            background: #1ed760;
            color: #050505;
            font-size: 0.88rem;
            font-weight: 700;
            cursor: pointer;
            transition: background 0.2s ease, transform 0.15s ease;
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 7px;
            font-family: inherit;
          }

          .submit-btn:hover:not(:disabled) {
            background: #25e56a;
          }

          .submit-btn:active:not(:disabled) {
            transform: scale(0.98);
          }

          .submit-btn:disabled {
            background: rgba(255, 255, 255, 0.06);
            color: rgba(255, 255, 255, 0.72);
            cursor: not-allowed;
            transform: none;
            box-shadow: none;
          }

          .loading-spinner {
            animation: spin 1s linear infinite;
          }

          .auth-footer {
            text-align: center;
            font-size: 0.84rem;
            color: #71717a;
            margin-top: 20px;
            margin-bottom: 0;
          }

          .auth-footer span {
            color: #ffffff;
            cursor: pointer;
            font-weight: 600;
            transition: color 0.2s ease;
          }

          .auth-footer span:hover {
            color: #1ed760;
          }

          .eye-btn {
            position: absolute;
            right: 12px;
            background: none;
            border: none;
            cursor: pointer;
            color: #71717a;
            display: flex;
            align-items: center;
            padding: 5px;
            border-radius: 8px;
            transition: color 0.2s ease, background 0.2s ease;
          }

          .eye-btn:hover {
            color: #1ed760;
            background: rgba(30, 215, 96, 0.08);
          }

          /* Mobile-First Native Music App Layout */
          @media (max-width: 520px) {
            .auth-wrapper {
              justify-content: flex-start;
              padding: 14px 16px 24px;
            }
            .auth-card {
              background: transparent;
              border: none;
              box-shadow: none;
              backdrop-filter: none;
              -webkit-backdrop-filter: none;
              border-radius: 0;
              padding: 4px 2px 16px;
              max-width: 100%;
            }
            .auth-topbar { margin-bottom: 14px; }
            .auth-header { margin-bottom: 18px; }
            .auth-logo { width: 46px; height: 46px; border-radius: 14px; margin-bottom: 10px; }
            .auth-title { font-size: 1.45rem; }
            .auth-subtitle { font-size: 0.84rem; }
            .toggle-container { margin-bottom: 18px; }
            .form-group { margin-bottom: 13px; }
            .auth-input { padding: 12px 14px 12px 40px; font-size: 0.9rem; border-radius: 13px; }
            .submit-btn { padding: 10px 16px; font-size: 0.86rem; }
            .auth-footer { margin-top: 16px; font-size: 0.82rem; }
          }

          /* Animations */
          @keyframes cardEntrance {
            to { opacity: 1; transform: translateY(0); }
          }
          @keyframes slideDown {
            from { opacity: 0; transform: translateY(-8px); }
            to { opacity: 1; transform: translateY(0); }
          }
          @keyframes spin {
            100% { transform: rotate(360deg); }
          }
          @keyframes eqBounce {
            0%, 100% { transform: scaleY(0.45); }
            50% { transform: scaleY(1); }
          }
        `}
      </style>

      <div className="auth-wrapper">
        <div className="vinyl-ring r1" />
        <div className="vinyl-ring r2" />
        <div className="vinyl-ring r3" />

        <div className="auth-card">
          <div className="auth-topbar">
            <button onClick={onBack} className="back-btn" type="button" aria-label="Back" title="Back">
              <ChevronLeft size={18} strokeWidth={2.2} />
            </button>
            <div className="eq-pill">
              <span className="eq-bars" aria-hidden="true">
                <span />
                <span />
                <span />
                <span />
              </span>
              Ad-Free Audio
            </div>
          </div>

          <div className="auth-header">
            <div className="auth-logo">
              <img src="/logo.svg" alt="Relaxify" style={{ width: 34, height: 34, borderRadius: 10 }} />
            </div>
            <h1 className="auth-title">
              Relax<span style={{ color: '#1ed760' }}>ify</span>
            </h1>
            <p className="auth-subtitle">
              {isLogin ? 'Welcome back to your music.' : 'Start your ad-free journey.'}
            </p>
          </div>

          <div
            ref={toggleRef}
            className="toggle-container"
            onPointerDown={handleTogglePointerDown}
            onPointerMove={handleTogglePointerMove}
            onPointerUp={handleTogglePointerUp}
            onPointerCancel={handleTogglePointerUp}
          >
            <div
              className={`toggle-slider ${dragPct !== null ? 'is-dragging' : ''}`}
              style={{
                transform: dragPct !== null
                  ? `translateX(${dragPct}%) scaleX(1.06) scaleY(0.94)`
                  : isLogin
                    ? 'translateX(0%)'
                    : 'translateX(100%)',
              }}
            >
              <span key={mode} className="toggle-droplet-glint" />
            </div>
            <button
              className={`toggle-btn ${isLogin ? 'active' : ''}`}
              onClick={() => switchMode('login')}
              type="button"
            >
              Sign In
            </button>
            <button
              className={`toggle-btn ${!isLogin ? 'active' : ''}`}
              onClick={() => switchMode('signup')}
              type="button"
            >
              Sign Up
            </button>
          </div>

          <form onSubmit={submit}>
            <div className={`name-field-wrap ${!isLogin ? 'open' : ''}`}>
              <div className="form-group">
                <label className="form-label">Full Name</label>
                <div className="input-wrapper">
                  <input
                    className="auth-input"
                    type="text"
                    placeholder="Your name"
                    value={form.name}
                    required={!isLogin}
                    disabled={isLogin}
                    onChange={e => set('name', e.target.value)}
                  />
                  <User size={17} className="input-icon" />
                </div>
              </div>
            </div>

            <div className="form-group">
              <label className="form-label">Email Address</label>
              <div className="input-wrapper">
                <input
                  className="auth-input"
                  type="email"
                  placeholder="you@example.com"
                  value={form.email}
                  required
                  onChange={e => set('email', e.target.value)}
                />
                <Mail size={17} className="input-icon" />
              </div>
            </div>

            <div className="form-group">
              <label className="form-label">Password</label>
              <div className="input-wrapper">
                <input
                  className="auth-input"
                  type={showPass ? 'text' : 'password'}
                  placeholder={isLogin ? '••••••••' : 'Minimum 6 characters'}
                  value={form.password}
                  required
                  onChange={e => set('password', e.target.value)}
                  style={{ paddingRight: 44 }}
                />
                <Lock size={17} className="input-icon" />
                <button type="button" className="eye-btn" onClick={() => setShowPass(v => !v)} tabIndex={-1}>
                  {showPass ? <EyeOff size={17} /> : <Eye size={17} />}
                </button>
              </div>
            </div>

            {error && (
              <div className="error-msg">
                <AlertCircle size={17} />
                {error}
              </div>
            )}

            <button type="submit" className="submit-btn" disabled={loading}>
              {loading ? (
                <>
                  <Loader2 size={17} className="loading-spinner" />
                  {isLogin ? 'Authenticating...' : 'Setting up...'}
                </>
              ) : (
                <>
                  {isLogin ? 'Sign In to Relaxify' : 'Create Account'}
                  <ArrowRight size={17} />
                </>
              )}
            </button>
          </form>

          <p className="auth-footer">
            {isLogin ? 'New to the platform? ' : 'Already have an account? '}
            <span onClick={() => switchMode(isLogin ? 'signup' : 'login')}>
              {isLogin ? 'Create an account' : 'Sign in instead'}
            </span>
          </p>
        </div>
      </div>
    </>
  );
}
