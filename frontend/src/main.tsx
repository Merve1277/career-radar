import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App'
import Dashboard from './Dashboard'
import '@fontsource-variable/bricolage-grotesque'
import '@fontsource-variable/fraunces/wght-italic.css'
import './index.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>{location.pathname === '/dashboard' ? <Dashboard /> : <App />}</StrictMode>,
)
