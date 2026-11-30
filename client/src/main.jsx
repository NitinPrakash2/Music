import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './App.css'
import App from './App.jsx'
import { isNativeAndroid } from './nativeAudio'

const apkVer = import.meta.env.VITE_APP_VERSION_CODE
if (isNativeAndroid() && apkVer) {
  const origFetch = window.fetch.bind(window)
  window.fetch = (input, init = {}) => {
    const headers = new Headers(init.headers || (input instanceof Request ? input.headers : undefined) || {})
    if (!headers.has('X-App-Version')) {
      headers.set('X-App-Version', String(apkVer))
    }
    return origFetch(input, { ...init, headers })
  }
}

createRoot(document.getElementById('root')).render(
  <StrictMode><App /></StrictMode>
)
