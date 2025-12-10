import React, { useState, useEffect } from 'react'
import { toast } from 'react-toastify'
import { Key, Trash2, RefreshCw, Eye, EyeOff, Search } from 'lucide-react'

function Credentials() {
  const [credentials, setCredentials] = useState([])
  const [loading, setLoading] = useState(true)
  const [searchTerm, setSearchTerm] = useState('')
  const [showDetails, setShowDetails] = useState({})
  const [filter, setFilter] = useState('all') // all, discoverable, regular

  useEffect(() => {
    fetchCredentials()
  }, [])

  const fetchCredentials = async () => {
    setLoading(true)
    try {
      const response = await fetch('/api/webauthn/credentials')
      if (response.ok) {
        const data = await response.json()
        setCredentials(data)
      } else {
        toast.error('Failed to fetch credentials')
      }
    } catch (error) {
      console.error('Error fetching credentials:', error)
      toast.error('Error fetching credentials')
    } finally {
      setLoading(false)
    }
  }

  const deleteCredential = async (credentialId, username) => {
    if (!confirm(`Are you sure you want to delete the credential for ${username}?`)) {
      return
    }

    try {
      const response = await fetch(`/api/webauthn/credentials/${credentialId}`, {
        method: 'DELETE'
      })

      if (response.ok) {
        toast.success('Credential deleted successfully')
        fetchCredentials()
      } else {
        const error = await response.json()
        toast.error(error.error || 'Failed to delete credential')
      }
    } catch (error) {
      console.error('Error deleting credential:', error)
      toast.error('Error deleting credential')
    }
  }

  const deleteAllUserCredentials = async (username) => {
    if (!confirm(`Are you sure you want to delete ALL credentials for user ${username}?`)) {
      return
    }

    try {
      const response = await fetch(`/api/webauthn/credentials/user/${username}`, {
        method: 'DELETE'
      })

      if (response.ok) {
        toast.success(`All credentials deleted for user ${username}`)
        fetchCredentials()
      } else {
        const error = await response.json()
        toast.error(error.error || 'Failed to delete credentials')
      }
    } catch (error) {
      console.error('Error deleting user credentials:', error)
      toast.error('Error deleting user credentials')
    }
  }

  const toggleDetails = (credentialId) => {
    setShowDetails(prev => ({
      ...prev,
      [credentialId]: !prev[credentialId]
    }))
  }

  const formatDate = (dateString) => {
    return new Date(dateString).toLocaleString()
  }

  const formatAaguid = (aaguid) => {
    if (aaguid === 'unknown' || !aaguid) return 'Unknown'
    return aaguid
  }

  const getDeviceIcon = (deviceVendor, deviceName) => {
    // Check vendor first, then device name
    const vendor = (deviceVendor || '').toLowerCase()
    const name = (deviceName || '').toLowerCase()

    if (vendor.includes('google') || name.includes('titan')) {
      return '🔑' // Google Titan
    }
    if (vendor.includes('yubico') || name.includes('yubikey')) {
      return '🔐' // YubiKey
    }
    if (vendor.includes('apple') || name.includes('touch id') || name.includes('face id')) {
      return '🍎' // Apple
    }
    if (vendor.includes('microsoft') || name.includes('windows hello')) {
      return '🪟' // Windows
    }
    if (vendor.includes('testing') || name.includes('virtual')) {
      return '🧪' // Virtual/Test
    }
    return '🛡️' // Generic FIDO2 device
  }

  const filteredCredentials = credentials
    .filter(cred => {
      const matchesSearch = 
        cred.username.toLowerCase().includes(searchTerm.toLowerCase()) ||
        cred.displayName.toLowerCase().includes(searchTerm.toLowerCase()) ||
        cred.credentialId.toLowerCase().includes(searchTerm.toLowerCase())
      
      const matchesFilter = 
        filter === 'all' ||
        (filter === 'discoverable' && cred.discoverable) ||
        (filter === 'regular' && !cred.discoverable)
      
      return matchesSearch && matchesFilter
    })
    .sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))

  const groupedCredentials = filteredCredentials.reduce((groups, cred) => {
    const username = cred.username
    if (!groups[username]) {
      groups[username] = []
    }
    groups[username].push(cred)
    return groups
  }, {})

  if (loading) {
    return (
      <div className="credentials" style={{ textAlign: 'center', padding: '2rem' }}>
        <RefreshCw size={48} className="animate-spin" />
        <p>Loading credentials...</p>
      </div>
    )
  }

  return (
    <div className="credentials">
      <div style={{ textAlign: 'center', marginBottom: '2rem' }}>
        <Key size={48} color="#646cff" />
        <h1>Credential Management</h1>
        <p>Manage registered FIDO2 credentials</p>
      </div>

      {/* Stats and Controls */}
      <div className="card" style={{ marginBottom: '2rem' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '1rem' }}>
          <div style={{ display: 'flex', gap: '2rem' }}>
            <div>
              <strong>{credentials.length}</strong>
              <p style={{ margin: 0, fontSize: '0.9em', opacity: 0.8 }}>Total Credentials</p>
            </div>
            <div>
              <strong>{credentials.filter(c => c.discoverable).length}</strong>
              <p style={{ margin: 0, fontSize: '0.9em', opacity: 0.8 }}>Discoverable</p>
            </div>
            <div>
              <strong>{Object.keys(groupedCredentials).length}</strong>
              <p style={{ margin: 0, fontSize: '0.9em', opacity: 0.8 }}>Users</p>
            </div>
          </div>
          <button
            onClick={fetchCredentials}
            className="btn-primary"
            style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}
          >
            <RefreshCw size={16} />
            Refresh
          </button>
        </div>
      </div>

      {/* Search and Filter */}
      <div className="card" style={{ marginBottom: '2rem' }}>
        <div style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap' }}>
          <div style={{ flex: 1, minWidth: '250px' }}>
            <div style={{ position: 'relative' }}>
              <Search size={20} style={{ 
                position: 'absolute', 
                left: '0.75rem', 
                top: '50%', 
                transform: 'translateY(-50%)',
                opacity: 0.5
              }} />
              <input
                type="text"
                placeholder="Search by username, display name, or credential ID..."
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                style={{ paddingLeft: '2.5rem' }}
              />
            </div>
          </div>
          <div>
            <select
              value={filter}
              onChange={(e) => setFilter(e.target.value)}
              style={{ minWidth: '150px' }}
            >
              <option value="all">All Credentials</option>
              <option value="discoverable">Discoverable Only</option>
              <option value="regular">Regular Only</option>
            </select>
          </div>
        </div>
      </div>

      {filteredCredentials.length === 0 ? (
        <div className="card" style={{ textAlign: 'center', padding: '3rem' }}>
          <Key size={64} style={{ opacity: 0.3 }} />
          <h3>No credentials found</h3>
          <p>
            {credentials.length === 0 
              ? "No credentials have been registered yet." 
              : "No credentials match your search criteria."
            }
          </p>
          {credentials.length === 0 && (
            <button
              onClick={() => window.location.href = '/register'}
              className="btn-primary"
              style={{ marginTop: '1rem' }}
            >
              Register Your First Credential
            </button>
          )}
        </div>
      ) : (
        <div>
          {Object.entries(groupedCredentials).map(([username, userCredentials]) => (
            <div key={username} className="card" style={{ marginBottom: '2rem' }}>
              <div style={{ 
                display: 'flex', 
                justifyContent: 'space-between', 
                alignItems: 'center',
                marginBottom: '1rem',
                paddingBottom: '1rem',
                borderBottom: '1px solid rgba(255, 255, 255, 0.1)'
              }}>
                <div>
                  <h3 style={{ margin: 0 }}>{userCredentials[0].displayName}</h3>
                  <p style={{ margin: '0.25rem 0', opacity: 0.8 }}>@{username}</p>
                  <p style={{ margin: 0, fontSize: '0.9em', opacity: 0.6 }}>
                    {userCredentials.length} credential{userCredentials.length !== 1 ? 's' : ''}
                  </p>
                </div>
                <button
                  onClick={() => deleteAllUserCredentials(username)}
                  className="btn-danger"
                  style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}
                >
                  <Trash2 size={16} />
                  Delete All
                </button>
              </div>

              {userCredentials.map(credential => (
                <div key={credential.id} className="credential-item">
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                    <div style={{ flex: 1 }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', marginBottom: '0.5rem' }}>
                        <span style={{ fontSize: '1.5em' }}>
                          {getDeviceIcon(credential.deviceVendor, credential.deviceName)}
                        </span>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem' }}>
                          <strong style={{ fontSize: '1.1em' }}>
                            {credential.deviceName || 'Unknown Device'}
                          </strong>
                          <span style={{ fontFamily: 'monospace', fontSize: '0.85em', opacity: 0.7 }}>
                            {credential.credentialId.substring(0, 24)}...
                          </span>
                        </div>
                        {credential.discoverable && (
                          <span style={{
                            background: 'rgba(76, 175, 80, 0.2)',
                            color: '#4caf50',
                            padding: '0.2rem 0.5rem',
                            borderRadius: '4px',
                            fontSize: '0.8em',
                            marginLeft: '0.5rem'
                          }}>
                            🔍 Discoverable
                          </span>
                        )}
                        {credential.suspiciousActivity && (
                          <span style={{
                            background: 'rgba(244, 67, 54, 0.2)',
                            color: '#f44336',
                            padding: '0.2rem 0.5rem',
                            borderRadius: '4px',
                            fontSize: '0.8em',
                            marginLeft: '0.5rem',
                            fontWeight: 'bold'
                          }}>
                            ⚠️ SUSPICIOUS
                          </span>
                        )}
                      </div>

                      <div style={{ fontSize: '0.9em', opacity: 0.8, marginLeft: '2.5rem' }}>
                        <p style={{ margin: '0.25rem 0' }}>
                          <strong>Vendor:</strong> {credential.deviceVendor || 'Unknown'}
                          {credential.deviceModel && ` | ${credential.deviceModel}`}
                        </p>
                        <p style={{ margin: '0.25rem 0' }}>
                          <strong>Created:</strong> {formatDate(credential.createdAt)}
                        </p>
                        {credential.lastUsedAt && (
                          <p style={{ margin: '0.25rem 0' }}>
                            <strong>Last used:</strong> {formatDate(credential.lastUsedAt)}
                          </p>
                        )}
                        <p style={{ margin: '0.25rem 0' }}>
                          <strong>Uses:</strong> {credential.signatureCount}
                        </p>
                      </div>

                      {showDetails[credential.id] && (
                        <div style={{
                          marginTop: '1rem',
                          padding: '1rem',
                          background: 'rgba(255, 255, 255, 0.05)',
                          borderRadius: '4px',
                          fontSize: '0.9em'
                        }}>
                          <h4 style={{ marginTop: 0, marginBottom: '0.75rem', color: '#646cff' }}>Device Information</h4>
                          <p><strong>AAGUID:</strong> {formatAaguid(credential.aaguid)}</p>
                          <p><strong>Device:</strong> {credential.deviceName} ({credential.deviceVendor})</p>

                          <h4 style={{ marginTop: '1rem', marginBottom: '0.75rem', color: '#646cff' }}>Attestation Details</h4>
                          <p><strong>Format:</strong> {credential.attestationType || 'Unknown'}</p>
                          <p><strong>Verified:</strong> {credential.attestationVerified ?
                            <span style={{ color: '#4caf50' }}>✅ Yes</span> :
                            <span style={{ color: '#f44336' }}>❌ No</span>}
                          </p>
                          {credential.attestationTrustPath && (
                            <p><strong>Trust Path:</strong> {credential.attestationTrustPath}</p>
                          )}
                          {credential.attestationDetails && credential.attestationDetails !== '{}' && (
                            <div style={{ marginTop: '0.5rem' }}>
                              <strong>Details:</strong>
                              <pre style={{
                                background: 'rgba(0, 0, 0, 0.3)',
                                padding: '0.5rem',
                                borderRadius: '4px',
                                marginTop: '0.25rem',
                                overflow: 'auto',
                                fontSize: '0.85em'
                              }}>
                                {JSON.stringify(JSON.parse(credential.attestationDetails), null, 2)}
                              </pre>
                            </div>
                          )}

                          <h4 style={{ marginTop: '1rem', marginBottom: '0.75rem', color: '#646cff' }}>Security Status</h4>
                          {credential.suspiciousActivity ? (
                            <div style={{
                              background: 'rgba(244, 67, 54, 0.15)',
                              border: '1px solid rgba(244, 67, 54, 0.5)',
                              borderRadius: '4px',
                              padding: '0.75rem',
                              marginBottom: '0.75rem'
                            }}>
                              <p style={{ margin: 0, color: '#f44336', fontWeight: 'bold' }}>
                                ⚠️ SECURITY ALERT: Suspicious Activity Detected
                              </p>
                              <p style={{ margin: '0.5rem 0 0 0', fontSize: '0.9em' }}>
                                Signature counter anomaly detected on {new Date(credential.suspiciousActivityDetectedAt).toLocaleString()}
                              </p>
                              <p style={{ margin: '0.5rem 0 0 0', fontSize: '0.9em' }}>
                                This may indicate a cloned credential. Please review and consider revoking this credential.
                              </p>
                            </div>
                          ) : (
                            <p style={{ color: '#4caf50' }}>✅ No security issues detected</p>
                          )}

                          <h4 style={{ marginTop: '1rem', marginBottom: '0.75rem', color: '#646cff' }}>Credential Information</h4>
                          <p><strong>User Handle:</strong> {credential.userHandle}</p>
                          <p style={{ wordBreak: 'break-all' }}>
                            <strong>Full Credential ID:</strong> {credential.credentialId}
                          </p>
                        </div>
                      )}
                    </div>

                    <div style={{ display: 'flex', gap: '0.5rem', marginLeft: '1rem' }}>
                      <button
                        onClick={() => toggleDetails(credential.id)}
                        className="btn-primary"
                        style={{ 
                          padding: '0.5rem',
                          display: 'flex',
                          alignItems: 'center',
                          gap: '0.5rem'
                        }}
                      >
                        {showDetails[credential.id] ? <EyeOff size={16} /> : <Eye size={16} />}
                        {showDetails[credential.id] ? 'Hide' : 'Details'}
                      </button>
                      <button
                        onClick={() => deleteCredential(credential.credentialId, credential.username)}
                        className="btn-danger"
                        style={{ padding: '0.5rem' }}
                      >
                        <Trash2 size={16} />
                      </button>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          ))}
        </div>
      )}
    </div>
  )
}

export default Credentials