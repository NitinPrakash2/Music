import React from 'react';

export function SkeletonHome() {
  return (
    <div className="rx-skel-page">
      <div className="rx-skel-chips">
        {[60, 82, 70, 86, 68].map((w, i) => (
          <div key={i} className="rx-skel rx-skel-chip" style={{ width: w }} />
        ))}
      </div>
      <div className="rx-skel rx-skel-hero" />
      <div className="rx-skel rx-skel-heading" />
      <div className="rx-skel-cards">
        {[0, 1, 2, 3].map(i => (
          <div key={i} className="rx-skel-card">
            <div className="rx-skel rx-skel-thumb" />
            <div className="rx-skel rx-skel-line" style={{ width: '82%' }} />
            <div className="rx-skel rx-skel-line sm" style={{ width: '56%' }} />
          </div>
        ))}
      </div>
      <div className="rx-skel rx-skel-heading" style={{ marginTop: 22 }} />
      <div className="rx-skel-rows">
        {[0, 1, 2, 3].map(i => (
          <div key={i} className="rx-skel-row">
            <div className="rx-skel rx-skel-row-img" />
            <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 7 }}>
              <div className="rx-skel rx-skel-line" style={{ width: '72%' }} />
              <div className="rx-skel rx-skel-line sm" style={{ width: '44%' }} />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

export function SkeletonGrid({ count = 8 }) {
  return (
    <div className="rx-skel-grid">
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} className="rx-skel-card">
          <div className="rx-skel rx-skel-thumb" />
          <div className="rx-skel rx-skel-line" style={{ width: '84%' }} />
          <div className="rx-skel rx-skel-line sm" style={{ width: '54%' }} />
        </div>
      ))}
    </div>
  );
}

export function SkeletonRows({ count = 7 }) {
  return (
    <div className="rx-skel-rows" style={{ padding: '8px 4px' }}>
      {Array.from({ length: count }).map((_, i) => (
        <div key={i} className="rx-skel-row">
          <div className="rx-skel rx-skel-row-img" />
          <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 7 }}>
            <div className="rx-skel rx-skel-line" style={{ width: `${60 + (i % 3) * 12}%` }} />
            <div className="rx-skel rx-skel-line sm" style={{ width: `${36 + (i % 2) * 14}%` }} />
          </div>
        </div>
      ))}
    </div>
  );
}
