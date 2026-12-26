import React, { useState } from 'react';
import {
  Music, PlayCircle, Zap, ListMusic,
  Smartphone, Ban, Mic2, ChevronDown, Radio
} from 'lucide-react';

const API = import.meta.env.VITE_API_URL || '';

const FEATURES = [
  { Icon: Zap, title: 'Instant Search & Suggestions', desc: 'Get real-time autocomplete suggestions with pre-warmed audio startup.' },
  { Icon: Radio, title: 'YT Music Up Next Radio', desc: 'Endless mood-matched related tracks without duplicate song uploads.' },
  { Icon: Mic2, title: 'Time-Synced Lyrics', desc: 'Follow along line-by-line with live LRC lyrics and tap-to-seek.' },
  { Icon: Smartphone, title: 'Android App & Lock-Screen', desc: 'Background playback, notification controls, and earbuds double-tap skip.' },
  { Icon: ListMusic, title: 'Playlists & Liked Library', desc: 'Create custom playlists and sync favourites across your devices.' },
  { Icon: Ban, title: 'Zero Ads Forever', desc: 'No audio ads, no forced video streams, and no subscription paywalls.' },
];

const FAQS = [
  {
    q: 'Is Relaxify really 100% free with zero ads?',
    a: 'Yes! Relaxify streams music cleanly without injecting audio ads, video interruptions, or subscription paywalls.',
  },
  {
    q: 'Can I use Relaxify on Android with lock-screen & earbuds controls?',
    a: 'Yes! Relaxify supports background playback, notification media controls, and double-tap earbud skipping on Android.',
  },
  {
    q: 'Why create an account?',
    a: 'Signing in lets you save Liked Songs, build custom playlists, and sync your search history across sessions.',
  },
  {
    q: 'How does Up Next keep matching the vibe?',
    a: 'Relaxify uses YouTube Music radio mixes and style-tag detection (like Lofi, Slowed + Reverb, or Party) while filtering repeated uploads.',
  },
];

export default function Landing({ onEnter, onSignIn }) {
  const [openFaq, setOpenFaq] = useState(0);

  return (
    <>
      <style>
        {`
          @import url('https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap');

          * { box-sizing: border-box; margin: 0; padding: 0; }
          body, html {
            background-color: #050505;
            color: #ffffff;
            font-family: 'Plus Jakarta Sans', sans-serif;
            scroll-behavior: smooth;
            overflow-x: hidden;
          }

          .section-padding {
            padding: 4.5rem 5%;
            width: 100%;
            display: flex;
            flex-direction: column;
            align-items: center;
          }

          .section-title {
            font-size: clamp(1.55rem, 3.8vw, 2.6rem);
            font-weight: 800;
            margin-bottom: 0.65rem;
            text-align: center;
            letter-spacing: -0.025em;
            line-height: 1.15;
          }

          .section-subtitle {
            font-size: clamp(0.9rem, 1.9vw, 1.05rem);
            color: #a1a1aa;
            text-align: center;
            max-width: 540px;
            margin-bottom: 2.5rem;
            line-height: 1.55;
          }

          /* HEADER */
          .header {
            position: fixed;
            top: 0; left: 0; right: 0;
            height: 62px;
            display: flex;
            align-items: center;
            justify-content: space-between;
            padding: 0 5%;
            background: rgba(5, 5, 5, 0.8);
            backdrop-filter: blur(20px);
            -webkit-backdrop-filter: blur(20px);
            border-bottom: 1px solid rgba(255, 255, 255, 0.06);
            z-index: 1000;
          }

          .logo {
            font-size: 1.28rem;
            font-weight: 800;
            letter-spacing: -0.4px;
            display: flex;
            align-items: center;
            gap: 8px;
            cursor: pointer;
          }
          .logo-word { display: inline-flex; align-items: baseline; }
          .logo-word span { color: #1ed760; }

          .nav-links { display: flex; gap: 28px; }
          .nav-links a {
            color: #a1a1aa;
            text-decoration: none;
            font-size: 0.9rem;
            font-weight: 500;
            transition: color 0.2s ease;
          }
          .nav-links a:hover { color: #ffffff; }

          .header-btn {
            background: rgba(255, 255, 255, 0.08);
            color: #f4f4f5;
            border: 1px solid rgba(255, 255, 255, 0.16);
            border-radius: 100px;
            padding: 6px 16px;
            font-size: 0.84rem;
            font-weight: 600;
            cursor: pointer;
            transition: all 0.2s ease;
            font-family: inherit;
          }
          .header-btn:hover { background: rgba(255, 255, 255, 0.16); color: #ffffff; }

          /* HERO */
          .hero-section {
            min-height: 88svh;
            padding: 88px 5% 4rem;
            display: flex;
            flex-direction: column;
            align-items: center;
            justify-content: center;
            text-align: center;
            position: relative;
            background-image: radial-gradient(ellipse at 50% 6%, rgba(30, 215, 96, 0.14) 0%, transparent 65%);
          }

          .badge {
            background: rgba(30, 215, 96, 0.08);
            border: 1px solid rgba(30, 215, 96, 0.22);
            color: #1ed760;
            padding: 5px 13px;
            border-radius: 100px;
            font-size: 0.78rem;
            font-weight: 600;
            margin-bottom: 1.25rem;
            display: inline-flex;
            align-items: center;
            gap: 6px;
            animation: slideDown 0.5s ease-out;
          }

          .hero-title {
            font-size: clamp(2.05rem, 6.2vw, 4.6rem);
            font-weight: 800;
            line-height: 1.08;
            margin: 0 0 1rem;
            letter-spacing: -0.03em;
            max-width: 780px;
            animation: fadeUp 0.6s ease-out;
          }

          .hero-title span {
            background: linear-gradient(135deg, #1ed760 0%, #f59e0b 100%);
            -webkit-background-clip: text;
            -webkit-text-fill-color: transparent;
          }

          .hero-subtitle {
            font-size: clamp(0.92rem, 2vw, 1.12rem);
            color: #a1a1aa;
            max-width: 520px;
            margin: 0 0 1.85rem;
            line-height: 1.58;
            animation: fadeUp 0.75s ease-out;
          }

          .cta-group {
            display: flex;
            flex-wrap: wrap;
            justify-content: center;
            align-items: center;
            gap: 10px;
            animation: fadeUp 0.9s ease-out;
          }

          .cta-btn {
            background: #1ed760;
            color: #070707;
            border: none;
            border-radius: 100px;
            padding: 9px 18px;
            font-size: 0.85rem;
            font-weight: 700;
            cursor: pointer;
            display: inline-flex;
            align-items: center;
            justify-content: center;
            gap: 6px;
            transition: background 0.2s ease, transform 0.2s ease;
            font-family: inherit;
            width: auto;
          }
          .cta-btn:hover { background: rgba(255, 255, 255, 0.18); transform: translateY(-1px); }

          /* STATS STRIP (Minimal glass bar, no heavy box) */
          .stats-container {
            display: grid;
            grid-template-columns: repeat(3, 1fr);
            gap: 1rem;
            width: 100%;
            max-width: 780px;
            padding: 1.5rem 1rem;
            border-top: 1px solid rgba(255, 255, 255, 0.07);
            border-bottom: 1px solid rgba(255, 255, 255, 0.07);
          }
          .stat-item { text-align: center; }
          .stat-number { font-size: clamp(1.4rem, 3vw, 2rem); font-weight: 800; color: #1ed760; margin-bottom: 0.2rem; }
          .stat-label { font-size: 0.8rem; color: #a1a1aa; font-weight: 500; }

          /* FEATURES - Premium open editorial grid (no heavy boxes) */
          .features-grid {
            display: grid;
            grid-template-columns: repeat(3, minmax(0, 1fr));
            gap: 2rem 2.25rem;
            width: 100%;
            max-width: 1080px;
          }
          .feature-item {
            display: flex;
            align-items: flex-start;
            gap: 14px;
            padding: 0.5rem 0;
            transition: transform 0.2s ease;
          }
          .feature-item:hover { transform: translateY(-2px); }
          .feature-icon-wrapper {
            background: linear-gradient(135deg, rgba(30, 215, 96, 0.16), rgba(30, 215, 96, 0.04));
            border: 1px solid rgba(30, 215, 96, 0.22);
            width: 42px; height: 42px;
            border-radius: 12px;
            display: flex; align-items: center; justify-content: center;
            color: #1ed760;
            flex-shrink: 0;
          }
          .feature-title { font-size: 1rem; font-weight: 700; margin-bottom: 0.3rem; color: #f4f4f5; }
          .feature-desc { color: #a1a1aa; font-size: 0.87rem; line-height: 1.52; }

          /* FAQ - Minimal divider accordion (always visible, never vanishes) */
          .faq-grid { width: 100%; max-width: 720px; display: flex; flex-direction: column; }
          .faq-item {
            border-bottom: 1px solid rgba(255, 255, 255, 0.08);
            padding: 1.05rem 0.25rem;
            cursor: pointer;
            transition: border-color 0.2s ease;
          }
          .faq-item:first-child { border-top: 1px solid rgba(255, 255, 255, 0.08); }
          .faq-item.open { border-bottom-color: rgba(30, 215, 96, 0.35); }
          .faq-q-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
          .faq-question { font-size: 0.98rem; font-weight: 600; color: #f4f4f5; text-align: left; }
          .faq-item.open .faq-question { color: #1ed760; }
          .faq-chevron { color: #a1a1aa; flex-shrink: 0; transition: transform 0.22s ease; }
          .faq-item.open .faq-chevron { transform: rotate(180deg); color: #1ed760; }
          .faq-answer { color: #a1a1aa; font-size: 0.88rem; line-height: 1.58; margin-top: 0.6rem; text-align: left; }

          /* FOOTER */
          .footer {
            background: #030303;
            border-top: 1px solid rgba(255, 255, 255, 0.06);
            padding: 3rem 5% 1.5rem;
          }
          .footer-grid {
            max-width: 1080px;
            margin: 0 auto 2rem;
            display: grid;
            grid-template-columns: 2fr 1fr 1fr;
            gap: 2rem;
          }
          .footer-brand p { color: #a1a1aa; font-size: 0.86rem; line-height: 1.55; margin-top: 0.75rem; max-width: 280px; }
          .footer-col h4 { font-size: 0.9rem; font-weight: 700; margin-bottom: 0.85rem; }
          .footer-col ul { list-style: none; display: flex; flex-direction: column; gap: 9px; }
          .footer-col a { color: #a1a1aa; text-decoration: none; font-size: 0.85rem; transition: color 0.2s; }
          .footer-col a:hover { color: #ffffff; }
          .footer-bottom {
            max-width: 1080px;
            margin: 0 auto;
            border-top: 1px solid rgba(255, 255, 255, 0.05);
            padding-top: 1.25rem;
            display: flex;
            justify-content: space-between;
            color: #71717a;
            font-size: 0.8rem;
          }

          @media (max-width: 860px) {
            .features-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 1.5rem; }
          }

          @media (max-width: 768px) {
            .header { height: 56px; padding: 0 4.5%; }
            .logo { font-size: 1.15rem; gap: 7px; }
            .nav-links { display: none; }
            .header-btn { padding: 5px 13px; font-size: 0.8rem; }
            .section-padding { padding: 2.75rem 5%; }
            .hero-section { min-height: auto; padding: 86px 5% 2.75rem; }
            .badge { font-size: 0.72rem; padding: 4px 11px; margin-bottom: 1rem; }
            .hero-title { font-size: clamp(1.85rem, 8.2vw, 2.35rem); margin-bottom: 0.75rem; }
            .hero-subtitle { font-size: 0.88rem; margin-bottom: 1.35rem; }
            .cta-btn { padding: 8px 16px; font-size: 0.82rem; }
            .stats-container { gap: 0.5rem; padding: 1.15rem 0.25rem; }
            .stat-label { font-size: 0.72rem; }
            .features-grid { grid-template-columns: 1fr; gap: 1.25rem; }
            .feature-icon-wrapper { width: 38px; height: 38px; border-radius: 10px; }
            .feature-title { font-size: 0.94rem; }
            .feature-desc { font-size: 0.83rem; }
            .faq-question { font-size: 0.9rem; }
            .faq-answer { font-size: 0.83rem; }
            .footer { padding: 2.25rem 5% 1.25rem; }
            .footer-grid { grid-template-columns: 1fr; gap: 1.5rem; }
            .footer-bottom { flex-direction: column; gap: 0.5rem; text-align: center; }
          }

          @keyframes fadeUp { from { opacity: 0; transform: translateY(16px); } to { opacity: 1; transform: translateY(0); } }
          @keyframes slideDown { from { opacity: 0; transform: translateY(-10px); } to { opacity: 1; transform: translateY(0); } }
        `}
      </style>

      {/* HEADER */}
      <header className="header">
        <div className="logo" onClick={onEnter}>
          <img src="/logo.svg" alt="Relaxify" style={{ width: 26, height: 26, borderRadius: 7 }} />
          <span className="logo-word">Relax<span>ify</span></span>
        </div>
        <nav className="nav-links">
          <a href="#features">Features</a>
          <a href="#faq">FAQ</a>
        </nav>
        <button className="header-btn" onClick={onSignIn || onEnter}>Sign In</button>
      </header>

      {/* HERO */}
      <section className="hero-section">
        <div className="badge">
          <Music size={13} />
          100% Free &middot; Ad-Free Music
        </div>
        <h1 className="hero-title">
          All your music. <br />
          Zero <span>interruptions.</span>
        </h1>
        <p className="hero-subtitle">
          Stream millions of tracks with instant search, time-synced lyrics, and YouTube Music-style Up Next radio — completely ad-free.
        </p>
        <div className="cta-group">
          <button className="cta-btn" onClick={onEnter}>
            <PlayCircle size={16} />
            Start Listening
          </button>
        </div>
      </section>

      {/* STATS */}
      <div className="section-padding" style={{ paddingTop: 0, paddingBottom: 0 }}>
        <div className="stats-container">
          <div className="stat-item">
            <div className="stat-number">100M+</div>
            <div className="stat-label">Tracks</div>
          </div>
          <div className="stat-item">
            <div className="stat-number">0</div>
            <div className="stat-label">Audio Ads</div>
          </div>
          <div className="stat-item">
            <div className="stat-number">Hi-Fi</div>
            <div className="stat-label">Clean Audio</div>
          </div>
        </div>
      </div>

      {/* FEATURES */}
      <section id="features" className="section-padding">
        <h2 className="section-title">Everything you need to vibe.</h2>
        <p className="section-subtitle">
          Built for instant playback, synced lyrics, and seamless listening on both mobile and desktop.
        </p>

        <div className="features-grid">
          {FEATURES.map(({ Icon, title, desc }, idx) => (
            <div className="feature-item" key={idx}>
              <div className="feature-icon-wrapper">
                <Icon size={20} />
              </div>
              <div>
                <h3 className="feature-title">{title}</h3>
                <p className="feature-desc">{desc}</p>
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* FAQ */}
      <section id="faq" className="section-padding" style={{ background: '#080808' }}>
        <h2 className="section-title">Frequently Asked Questions</h2>
        <p className="section-subtitle">Quick answers about Relaxify Web &amp; Android.</p>

        <div className="faq-grid">
          {FAQS.map((item, idx) => {
            const isOpen = openFaq === idx;
            return (
              <div
                className={`faq-item${isOpen ? ' open' : ''}`}
                key={idx}
                onClick={() => setOpenFaq(isOpen ? -1 : idx)}
              >
                <div className="faq-q-row">
                  <div className="faq-question">{item.q}</div>
                  <ChevronDown size={17} className="faq-chevron" />
                </div>
                {isOpen && <div className="faq-answer">{item.a}</div>}
              </div>
            );
          })}
        </div>
      </section>

      {/* FOOTER */}
      <footer className="footer">
        <div className="footer-grid">
          <div className="footer-brand">
            <div className="logo" style={{ fontSize: '1.15rem' }} onClick={onEnter}>
              <img src="/logo.svg" alt="Relaxify" style={{ width: 24, height: 24, borderRadius: 7 }} />
              <span className="logo-word">Relax<span>ify</span></span>
            </div>
            <p>A fast, ad-free music streaming experience for Web and Android with synced lyrics and smart Up Next radio.</p>
          </div>

          <div className="footer-col">
            <h4>App</h4>
            <ul>
              <li><a href="#" onClick={onEnter}>Web Player</a></li>
              <li><a href="#features">Features</a></li>
              <li><a href="#faq">FAQ</a></li>
            </ul>
          </div>

          <div className="footer-col">
            <h4>Project</h4>
            <ul>
              <li><a href="https://github.com/NitinPrakash2/Music" target="_blank" rel="noreferrer">Source Code (GitHub)</a></li>
              <li><a href={`${API}/api-docs/`} target="_blank" rel="noreferrer">API Docs (Swagger)</a></li>
              <li><a href="https://github.com/NitinPrakash2/Music/issues" target="_blank" rel="noreferrer">Report an Issue</a></li>
            </ul>
          </div>
        </div>

        <div className="footer-bottom">
          <span>&copy; {new Date().getFullYear()} Relaxify.</span>
          <span>Made by Nitin Prakash for music lovers.</span>
        </div>
      </footer>
    </>
  );
}
