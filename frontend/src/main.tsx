import Matches from './Matches'
import Notifications from './Notifications'
import Applications from './Applications'
import SavedJobs from './SavedJobs'
import Profile from "./Profile"
import { AccountPage, Login } from './Identity'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { Details, Directory } from './CatalogPages'
import App from './App'
import Discovery from './Discovery'
import Dashboard from './Dashboard'
import '@fontsource-variable/bricolage-grotesque'
import '@fontsource-variable/fraunces/wght-italic.css'
import './index.css'

function Page() {
  const path = location.pathname
  if (path === '/matches') return <Matches />
  if (path === '/notifications') return <Notifications />
  if (path === '/login') return <Login />
  if (path === '/applications') return <Applications />
  if (path === '/saved-jobs') return <SavedJobs />
  if (path === '/profile') return <Profile />
  if (path === '/account') return <AccountPage />
  if (path === '/dashboard') return <Dashboard />
  if (path === '/jobs') return <Discovery />
  if (path.startsWith('/jobs/')) return <Details id={path.slice(6)} />
  if (path === '/sources') return <Directory />
  return <App />
}

createRoot(document.getElementById('root')!).render(<StrictMode><Page /></StrictMode>)
