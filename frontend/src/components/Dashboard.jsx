import React, { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { Key, Users, Activity } from 'lucide-react'

function Dashboard() {
  const navigate = useNavigate()
  const [stats, setStats] = useState({
    totalCredentials: 0,
    discoverableCredentials: 0,
    totalUsers: 0,
  })
  const [recentCredentials, setRecentCredentials] = useState([])

  useEffect(() => {
    fetchStats()
    fetchRecentCredentials()
  }, [])

  const fetchStats = async () => {
    try {
      const [credentialsRes, discoverableRes] = await Promise.all([
        fetch('/api/webauthn/credentials'),
        fetch('/api/webauthn/credentials/discoverable')
      ])

      if (credentialsRes.ok && discoverableRes.ok) {
        const credentials = await credentialsRes.json()
        const discoverable = await discoverableRes.json()
        
        const uniqueUsers = new Set(credentials.map(c => c.username)).size
        
        setStats({
          totalCredentials: credentials.length,
          discoverableCredentials: discoverable.length,
          totalUsers: uniqueUsers,
        })
      }
    } catch (error) {
      console.error('Failed to fetch stats:', error)
    }
  }

  const fetchRecentCredentials = async () => {
    try {
      const response = await fetch('/api/webauthn/credentials')
      if (response.ok) {
        const credentials = await response.json()
        const recent = credentials
          .sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
          .slice(0, 5)
        setRecentCredentials(recent)
      }
    } catch (error) {
      console.error('Failed to fetch recent credentials:', error)
    }
  }

  return (
    <div className="dashboard">
      <h1>FIDO2 Demo Dashboard</h1>
      
      {/* Stats Cards */}
      <div className="grid" style={{ gridTemplateColumns: 'repeat(auto-fit, minmax(250px, 1fr))' }}>
        <div className="card">
          <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
            <Key size={32} color="#2196f3" />
            <div>
              <h3>{stats.totalCredentials}</h3>
              <p>Total Credentials</p>
            </div>
          </div>
        </div>
        
        <div className="card">
          <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
            <Activity size={32} color="#ff9800" />
            <div>
              <h3>{stats.discoverableCredentials}</h3>
              <p>Discoverable Keys</p>
            </div>
          </div>
        </div>
        
        <div className="card">
          <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
            <Users size={32} color="#9c27b0" />
            <div>
              <h3>{stats.totalUsers}</h3>
              <p>Registered Users</p>
            </div>
          </div>
        </div>
      </div>

      <div className="grid">
        {/* Recent Credentials */}
        <div className="card">
          <h2>Recent Credentials</h2>
          {recentCredentials.length === 0 ? (
            <div style={{ textAlign: 'center', padding: '2rem', color: '#666' }}>
              <Key size={48} style={{ opacity: 0.5 }} />
              <p>No credentials registered yet</p>
            </div>
          ) : (
            <div>
              {recentCredentials.map(credential => (
                <div key={credential.id} className="credential-item">
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                    <div>
                      <h4>{credential.displayName}</h4>
                      <p style={{ margin: '0.25rem 0', opacity: 0.8 }}>@{credential.username}</p>
                      <p style={{ fontSize: '0.9em', opacity: 0.7 }}>
                        Created: {new Date(credential.createdAt).toLocaleDateString()}
                        {credential.discoverable && <span style={{ marginLeft: '1rem', color: '#4caf50' }}>🔍 Discoverable</span>}
                      </p>
                    </div>
                    <div>
                      <span style={{ 
                        fontSize: '0.8em', 
                        padding: '0.25rem 0.5rem', 
                        background: 'rgba(76, 175, 80, 0.2)', 
                        borderRadius: '4px',
                        color: '#4caf50'
                      }}>
                        {credential.signatureCount} uses
                      </span>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Quick Actions */}
      <div className="card">
        <h2>Quick Actions</h2>
        <div style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap' }}>
          <button
            className="btn-primary"
            onClick={() => navigate('/register')}
          >
            Register New Credential
          </button>
          <button
            className="btn-success"
            onClick={() => navigate('/authenticate')}
          >
            Test Authentication
          </button>
          <button
            className="btn-warning"
            onClick={() => navigate('/credentials')}
          >
            Manage Credentials
          </button>
          <button
            className="btn-danger"
            onClick={() => navigate('/devices')}
          >
            Reset Credentials
          </button>
        </div>
      </div>
    </div>
  )
}

export default Dashboard