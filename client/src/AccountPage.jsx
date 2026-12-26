import { useState } from 'react'
import { Eye, EyeOff, UserCog, AlertCircle, CheckCircle2, AlertTriangle, ShieldCheck, Loader2 } from 'lucide-react'
import { apiFetch } from './api'

function EyeBtn({ show, onToggle }) {
  return (
    <button
      type="button"
      onClick={onToggle}
      className="account-eye-btn"
      aria-label={show ? 'Hide password' : 'Show password'}
    >
      {show ? <EyeOff size={17} /> : <Eye size={17} />}
    </button>
  )
}

export default function AccountPage({ user, onLogout }) {
  const [form, setForm] = useState({ name: user?.name || '', currentPassword: '', newPassword: '', confirmPassword: '' })
  const [show, setShow] = useState({ current: false, new: false, confirm: false })
  const [msg, setMsg] = useState({ text: '', error: false })
  const [loading, setLoading] = useState(false)

  const [deletePassword, setDeletePassword] = useState('')
  const [showDeletePass, setShowDeletePass] = useState(false)
  const [deleteLoading, setDeleteLoading] = useState(false)
  const [deleteMsg, setDeleteMsg] = useState({ text: '', error: false })

  const set = (k, v) => setForm(f => ({ ...f, [k]: v }))
  const toggleShow = (k) => setShow(s => ({ ...s, [k]: !s[k] }))

  const handleSave = async (e) => {
    e.preventDefault()
    setMsg({ text: '', error: false })
    if (!form.currentPassword) return setMsg({ text: 'Current password is required', error: true })
    if (form.newPassword && form.newPassword.length < 6) {
      return setMsg({ text: 'New password must be at least 6 characters', error: true })
    }
    if (form.newPassword && form.newPassword !== form.confirmPassword) {
      return setMsg({ text: 'New passwords do not match', error: true })
    }
    setLoading(true)
    try {
      const res = await apiFetch('/api/auth/update', {
        method: 'PUT',
        body: JSON.stringify({
          name: form.name.trim() || user?.name,
          currentPassword: form.currentPassword,
          newPassword: form.newPassword || undefined,
        }),
      })
      const data = await res.json()
      if (!res.ok) throw new Error(data.error || 'Failed to update account')
      localStorage.setItem('rx_user', JSON.stringify(data.user))
      setMsg({
        text: form.newPassword ? 'Profile & password updated successfully!' : 'Profile updated successfully!',
        error: false,
      })
      setForm(f => ({ ...f, name: data.user?.name || f.name, currentPassword: '', newPassword: '', confirmPassword: '' }))
    } catch (err) {
      setMsg({ text: err.message, error: true })
    } finally {
      setLoading(false)
    }
  }

  const handleDelete = async () => {
    setDeleteMsg({ text: '', error: false })
    if (!deletePassword) return setDeleteMsg({ text: 'Password is required', error: true })
    setDeleteLoading(true)
    try {
      const res = await apiFetch('/api/auth/delete', {
        method: 'DELETE',
        body: JSON.stringify({ password: deletePassword }),
      })
      const data = await res.json()
      if (!res.ok) throw new Error(data.error || 'Failed to delete account')
      onLogout()
    } catch (err) {
      setDeleteMsg({ text: err.message, error: true })
    } finally {
      setDeleteLoading(false)
    }
  }

  const newPassValid = !form.newPassword || form.newPassword.length >= 6
  const passwordsMatch = Boolean(form.newPassword && form.confirmPassword && form.newPassword === form.confirmPassword)
  const passwordsMismatch = Boolean(form.newPassword && form.confirmPassword && form.newPassword !== form.confirmPassword)

  return (
    <div className="account-page">
      <style>{`
        .account-page {
          width: 100%;
          max-width: 600px;
          padding-bottom: 96px;
        }
        .account-header {
          display: flex;
          align-items: center;
          gap: 14px;
          margin-bottom: 24px;
          padding-bottom: 18px;
          border-bottom: 1px solid rgba(255, 255, 255, 0.08);
        }
        .account-avatar {
          width: 52px;
          height: 52px;
          border-radius: 50%;
          background: linear-gradient(135deg, #1ed760, #169c46);
          display: flex;
          align-items: center;
          justify-content: center;
          font-size: 20px;
          font-weight: 800;
          color: #05190d;
          flex-shrink: 0;
          box-shadow: inset 0 1px 0 rgba(255,255,255,0.4), 0 8px 20px rgba(0,0,0,0.35);
        }
        .account-title {
          font-size: 24px;
          font-weight: 800;
          color: #ffffff;
          letter-spacing: -0.02em;
          margin: 0;
        }
        .account-email {
          font-size: 13px;
          color: #a1a1aa;
          margin: 3px 0 0;
          word-break: break-all;
        }
        .account-card,
        .account-danger-card {
          position: relative;
          overflow: hidden;
          border-radius: 20px;
          padding: 22px;
          margin-bottom: 18px;
          backdrop-filter: blur(24px) saturate(200%);
          -webkit-backdrop-filter: blur(24px) saturate(200%);
          animation: iosSpringUp 0.42s cubic-bezier(0.22, 1, 0.36, 1);
        }
        .account-card {
          background: linear-gradient(180deg, rgba(255, 255, 255, 0.07) 0%, rgba(16, 18, 22, 0.52) 100%);
          border: 1px solid rgba(255, 255, 255, 0.12);
          box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.22), 0 14px 36px rgba(0, 0, 0, 0.35);
        }
        .account-danger-card {
          background: linear-gradient(180deg, rgba(248, 113, 113, 0.08) 0%, rgba(28, 14, 16, 0.52) 100%);
          border: 1px solid rgba(248, 113, 113, 0.2);
          box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.12), 0 14px 36px rgba(0, 0, 0, 0.35);
        }
        .account-card-title {
          font-size: 15px;
          font-weight: 700;
          color: #ffffff;
          margin-bottom: 18px;
          display: flex;
          align-items: center;
          gap: 8px;
        }
        .account-danger-title {
          font-size: 15px;
          font-weight: 700;
          color: #fca5a5;
          margin-bottom: 8px;
          display: flex;
          align-items: center;
          gap: 8px;
        }
        .account-danger-desc {
          font-size: 12.5px;
          color: #a1a1aa;
          margin-bottom: 16px;
          line-height: 1.55;
        }
        .account-divider {
          height: 1px;
          background: rgba(255, 255, 255, 0.07);
          margin: 18px 0 16px;
        }
        .account-section-label {
          font-size: 11px;
          font-weight: 700;
          color: #a1a1aa;
          text-transform: uppercase;
          letter-spacing: 0.08em;
          margin-bottom: 14px;
          display: flex;
          align-items: center;
          gap: 6px;
        }
        .account-label {
          font-size: 11.5px;
          font-weight: 600;
          color: #a1a1aa;
          display: flex;
          align-items: center;
          justify-content: space-between;
          margin-bottom: 6px;
          text-transform: uppercase;
          letter-spacing: 0.05em;
        }
        .account-field {
          position: relative;
          margin-bottom: 14px;
        }
        .account-input {
          width: 100%;
          padding: 11px 40px 11px 13px;
          border-radius: 12px;
          background: rgba(0, 0, 0, 0.35);
          border: 1px solid rgba(255, 255, 255, 0.1);
          color: #ffffff;
          font-size: 13.5px;
          outline: none;
          box-sizing: border-box;
          font-family: inherit;
          transition: border-color 0.2s ease, background 0.2s ease, box-shadow 0.2s ease;
        }
        .account-input::placeholder { color: #52525b; }
        .account-input:focus {
          border-color: rgba(30, 215, 96, 0.6);
          background: rgba(0, 0, 0, 0.55);
          box-shadow: 0 0 0 3px rgba(30, 215, 96, 0.12);
        }
        .account-input:-webkit-autofill,
        .account-input:-webkit-autofill:hover,
        .account-input:-webkit-autofill:focus {
          -webkit-box-shadow: 0 0 0 1000px #0d1114 inset !important;
          -webkit-text-fill-color: #ffffff !important;
          caret-color: #ffffff;
        }
        .account-eye-btn {
          position: absolute;
          right: 10px;
          top: 50%;
          transform: translateY(-50%);
          background: none;
          border: none;
          cursor: pointer;
          color: #71717a;
          display: flex;
          align-items: center;
          padding: 5px;
          border-radius: 8px;
          transition: color 0.15s ease;
        }
        .account-eye-btn:hover { color: #ffffff; }
        .account-msg {
          font-size: 12.5px;
          padding: 10px 13px;
          border-radius: 12px;
          margin-bottom: 14px;
          display: flex;
          align-items: center;
          gap: 8px;
          animation: iosPopIn 0.25s cubic-bezier(0.22, 1, 0.36, 1);
        }
        .account-msg.err {
          background: rgba(248, 113, 113, 0.12);
          color: #fca5a5;
          border: 1px solid rgba(248, 113, 113, 0.25);
        }
        .account-msg.ok {
          background: rgba(30, 215, 96, 0.12);
          color: #86efac;
          border: 1px solid rgba(30, 215, 96, 0.28);
        }
        .account-save-btn {
          padding: 11px 22px;
          border-radius: 12px;
          font-size: 13.5px;
          font-weight: 700;
          display: inline-flex;
          align-items: center;
          justify-content: center;
          gap: 8px;
          cursor: pointer;
        }
        .account-delete-btn {
          padding: 11px 22px;
          border-radius: 12px;
          font-size: 13.5px;
          font-weight: 700;
          display: inline-flex;
          align-items: center;
          justify-content: center;
          gap: 8px;
          cursor: pointer;
          background: linear-gradient(180deg, rgba(248, 113, 113, 0.24) 0%, rgba(185, 28, 28, 0.22) 100%);
          border: 1px solid rgba(248, 113, 113, 0.38);
          color: #fecaca;
          backdrop-filter: blur(18px) saturate(180%);
          -webkit-backdrop-filter: blur(18px) saturate(180%);
          box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.22), 0 6px 18px rgba(0, 0, 0, 0.3);
          transition: transform 0.25s cubic-bezier(0.34, 1.56, 0.64, 1), background 0.2s ease, opacity 0.2s ease;
        }
        .account-delete-btn:disabled,
        .account-save-btn:disabled {
          opacity: 0.45;
          cursor: not-allowed;
        }

        @media (max-width: 640px) {
          .account-header { gap: 12px; margin-bottom: 18px; padding-bottom: 14px; }
          .account-avatar { width: 44px; height: 44px; font-size: 17px; }
          .account-title { font-size: 20px; }
          .account-email { font-size: 12px; }
          .account-card, .account-danger-card { padding: 16px; border-radius: 18px; margin-bottom: 14px; }
          .account-input { padding: 10px 38px 10px 12px; font-size: 13px; }
          .account-save-btn, .account-delete-btn { width: 100%; padding: 11px 16px; font-size: 13px; }
        }
      `}</style>

      <div className="account-header">
        <div className="account-avatar">{user?.name?.[0]?.toUpperCase()}</div>
        <div style={{ minWidth: 0 }}>
          <h1 className="account-title">My Account</h1>
          <p className="account-email">{user?.email}</p>
        </div>
      </div>

      {/* Update Profile & Password */}
      <div className="account-card">
        <div className="account-card-title">
          <UserCog size={18} style={{ color: '#1ed760' }} />
          Update Profile
        </div>

        {msg.text && (
          <div className={`account-msg ${msg.error ? 'err' : 'ok'}`}>
            {msg.error ? <AlertCircle size={15} /> : <CheckCircle2 size={15} />}
            <span>{msg.text}</span>
          </div>
        )}

        <form onSubmit={handleSave}>
          <label className="account-label">Display Name</label>
          <div className="account-field">
            <input
              className="account-input"
              value={form.name}
              onChange={e => set('name', e.target.value)}
              placeholder="Your name"
            />
          </div>

          <div className="account-divider" />
          <div className="account-section-label">
            <ShieldCheck size={14} style={{ color: '#1ed760' }} />
            Change Password
          </div>

          <label className="account-label">
            <span>Current Password <span style={{ color: '#f87171' }}>*</span></span>
          </label>
          <div className="account-field">
            <input
              className="account-input"
              type={show.current ? 'text' : 'password'}
              value={form.currentPassword}
              onChange={e => set('currentPassword', e.target.value)}
              placeholder="Required to save any changes"
            />
            <EyeBtn show={show.current} onToggle={() => toggleShow('current')} />
          </div>

          <label className="account-label">
            <span>New Password <span style={{ color: '#71717a', fontWeight: 400, textTransform: 'none' }}>(optional)</span></span>
            {form.newPassword && (
              <span style={{ color: newPassValid ? '#86efac' : '#fca5a5', textTransform: 'none', fontWeight: 500 }}>
                {newPassValid ? '✓ 6+ chars' : 'Min 6 chars'}
              </span>
            )}
          </label>
          <div className="account-field">
            <input
              className="account-input"
              type={show.new ? 'text' : 'password'}
              value={form.newPassword}
              onChange={e => set('newPassword', e.target.value)}
              placeholder="Min 6 characters"
            />
            <EyeBtn show={show.new} onToggle={() => toggleShow('new')} />
          </div>

          {form.newPassword && (
            <>
              <label className="account-label">
                <span>Confirm New Password</span>
                {passwordsMismatch && <span style={{ color: '#fca5a5', textTransform: 'none', fontWeight: 500 }}>✗ Doesn't match</span>}
                {passwordsMatch && <span style={{ color: '#86efac', textTransform: 'none', fontWeight: 500 }}>✓ Matches</span>}
              </label>
              <div className="account-field">
                <input
                  className="account-input"
                  style={{
                    borderColor: passwordsMatch
                      ? 'rgba(74, 222, 128, 0.5)'
                      : passwordsMismatch
                        ? 'rgba(248, 113, 113, 0.5)'
                        : undefined,
                  }}
                  type={show.confirm ? 'text' : 'password'}
                  value={form.confirmPassword}
                  onChange={e => set('confirmPassword', e.target.value)}
                  placeholder="Re-enter new password"
                />
                <EyeBtn show={show.confirm} onToggle={() => toggleShow('confirm')} />
              </div>
            </>
          )}

          <button type="submit" className="cta-btn account-save-btn" disabled={loading}>
            {loading ? <><Loader2 size={15} className="spin" /> Saving...</> : 'Save Changes'}
          </button>
        </form>
      </div>

      {/* Delete Account */}
      <div className="account-danger-card">
        <div className="account-danger-title">
          <AlertTriangle size={18} />
          Delete Account
        </div>
        <p className="account-danger-desc">
          This will permanently delete your account, all playlists, liked songs, and search history. This action <strong style={{ color: '#fca5a5' }}>cannot be undone</strong>.
        </p>

        {deleteMsg.text && (
          <div className={`account-msg ${deleteMsg.error ? 'err' : 'ok'}`}>
            {deleteMsg.error ? <AlertCircle size={15} /> : <CheckCircle2 size={15} />}
            <span>{deleteMsg.text}</span>
          </div>
        )}

        <label className="account-label" style={{ color: '#fca5a5' }}>Enter your password to confirm</label>
        <div className="account-field" style={{ marginBottom: 16 }}>
          <input
            className="account-input"
            style={{ borderColor: 'rgba(248, 113, 113, 0.3)' }}
            type={showDeletePass ? 'text' : 'password'}
            value={deletePassword}
            onChange={e => setDeletePassword(e.target.value)}
            placeholder="Your current password"
          />
          <EyeBtn show={showDeletePass} onToggle={() => setShowDeletePass(v => !v)} />
        </div>

        <button
          type="button"
          className="account-delete-btn"
          onClick={handleDelete}
          disabled={deleteLoading || !deletePassword}
        >
          {deleteLoading ? <><Loader2 size={15} className="spin" /> Deleting...</> : 'Delete My Account'}
        </button>
      </div>
    </div>
  )
}
