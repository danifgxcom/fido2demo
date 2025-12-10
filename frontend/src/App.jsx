import React from 'react'
import { BrowserRouter as Router, Routes, Route, NavLink } from 'react-router-dom'
import { ToastContainer } from 'react-toastify'
import 'react-toastify/dist/ReactToastify.css'
// import './App.css' // Removed this line

import Dashboard from './components/Dashboard'
import Registration from './components/Registration'
import Authentication from './components/Authentication'
import Credentials from './components/Credentials'
import DeviceManager from './components/DeviceManager'

function App() {
  return (
    <Router>
      <div className="app">
        <nav className="sidebar">
          <div className="sidebar-header">
            <h2>FIDO2 Demo</h2>
          </div>
          <ul>
            <li><NavLink to="/" end>Dashboard</NavLink></li>
            <li><NavLink to="/register">Register</NavLink></li>
            <li><NavLink to="/authenticate">Authenticate</NavLink></li>
            <li><NavLink to="/credentials">Credentials</NavLink></li>
            <li><NavLink to="/devices">Reset</NavLink></li>
          </ul>
        </nav>
        <main className="main-content">
          <Routes>
            <Route path="/" element={<Dashboard />} />
            <Route path="/register" element={<Registration />} />
            <Route path="/authenticate" element={<Authentication />} />
            <Route path="/credentials" element={<Credentials />} />
            <Route path="/devices" element={<DeviceManager />} />
          </Routes>
        </main>
        <ToastContainer
          position="bottom-right"
          autoClose={5000}
          hideProgressBar={false}
          newestOnTop={false}
          closeOnClick
          rtl={false}
          pauseOnFocusLoss
          draggable
          pauseOnHover
          theme="dark"
        />
      </div>
    </Router>
  )
}

export default App