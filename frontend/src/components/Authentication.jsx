import React, { useState } from 'react'
import { toast } from 'react-toastify'
import { LogIn, CheckCircle } from 'lucide-react'

function Authentication() {
  const [formData, setFormData] = useState({
    username: '',
    requireUserVerification: false
  })
  const [isAuthenticating, setIsAuthenticating] = useState(false)
  const [authenticationSession, setAuthenticationSession] = useState(null)
  const [authResult, setAuthResult] = useState(null)

  const handleInputChange = (e) => {
    const { name, value, type, checked } = e.target
    setFormData(prev => ({
      ...prev,
      [name]: type === 'checkbox' ? checked : value
    }))
  }

  const startAuthentication = async (e) => {
    e.preventDefault()

    setIsAuthenticating(true)
    setAuthResult(null)

    try {
      // Start authentication ceremony
      const response = await fetch('/api/webauthn/authenticate/begin', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json'
        },
        body: JSON.stringify(formData)
      })

      if (!response.ok) {
        const error = await response.json()
        throw new Error(error.error || 'Authentication failed')
      }

      const { publicKey, sessionId } = await response.json()
      setAuthenticationSession({ sessionId, publicKey })

      console.log('Original publicKey from server:', publicKey)

      toast.info('👆 Touch your security key to authenticate', {
        autoClose: false
      })

      // Convert publicKey options
      const convertedPublicKey = {
        ...publicKey,
        challenge: base64UrlToArrayBuffer(publicKey.challenge),
        allowCredentials: publicKey.allowCredentials?.map(cred => {
          const converted = {
            ...cred,
            id: base64UrlToArrayBuffer(cred.id)
          }
          // Remove or convert transports if it's null or invalid
          if (!converted.transports || converted.transports === null || !Array.isArray(converted.transports)) {
            delete converted.transports
          }
          return converted
        }) || []
      }

      // Clean up - remove null values
      if (convertedPublicKey.timeout === null) {
        delete convertedPublicKey.timeout
      }
      if (convertedPublicKey.userVerification === null) {
        delete convertedPublicKey.userVerification
      }

      // Remove problematic extensions (same as Registration)
      if (convertedPublicKey.extensions) {
        Object.keys(convertedPublicKey.extensions).forEach(key => {
          if (convertedPublicKey.extensions[key] === null || convertedPublicKey.extensions[key] === undefined) {
            delete convertedPublicKey.extensions[key]
          }
        })
        if (Object.keys(convertedPublicKey.extensions).length === 0) {
          delete convertedPublicKey.extensions
        }
      }

      console.log('Converted publicKey for WebAuthn:', convertedPublicKey)

      // Start WebAuthn ceremony
      const credential = await navigator.credentials.get({
        publicKey: convertedPublicKey
      })

      console.log('Credential received:', credential)

      // Check authenticatorData flags to verify UV
      const authenticatorData = new Uint8Array(credential.response.authenticatorData)
      const flags = authenticatorData[32] // Flags byte is at position 32
      const userVerified = (flags & 0x04) !== 0  // UV bit is 0x04
      const userPresent = (flags & 0x01) !== 0   // UP bit is 0x01
      console.log('Authenticator flags:', {
        userPresent: userPresent,
        userVerified: userVerified,
        flagsByte: '0x' + flags.toString(16)
      })

      if (!credential) {
        throw new Error('Failed to get credential')
      }

      // Complete authentication
      await finishAuthentication(sessionId, credential)

    } catch (error) {
      console.error('Authentication error:', error)
      if (error.name === 'NotAllowedError') {
        toast.error('Authentication was cancelled or timed out')
      } else if (error.name === 'SecurityError') {
        toast.error('Security error: Make sure you are using HTTPS')
      } else if (error.name === 'NotSupportedError') {
        toast.error('WebAuthn is not supported in this browser')
      } else {
        toast.error(`Authentication failed: ${error.message}`)
      }
    } finally {
      setIsAuthenticating(false)
      setAuthenticationSession(null)
      toast.dismiss()
    }
  }

  const finishAuthentication = async (sessionId, credential) => {
    const credentialJson = JSON.stringify({
      id: credential.id,
      rawId: arrayBufferToBase64url(credential.rawId),
      type: credential.type,
      response: {
        authenticatorData: arrayBufferToBase64url(credential.response.authenticatorData),
        clientDataJSON: arrayBufferToBase64url(credential.response.clientDataJSON),
        signature: arrayBufferToBase64url(credential.response.signature),
        userHandle: credential.response.userHandle ? arrayBufferToBase64url(credential.response.userHandle) : null
      },
      clientExtensionResults: credential.getClientExtensionResults() || {}
    })

    const response = await fetch('/api/webauthn/authenticate/finish', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        sessionId,
        credential: credentialJson
      })
    })

    if (!response.ok) {
      const error = await response.json()
      throw new Error(error.error || 'Authentication completion failed')
    }

    const result = await response.json()
    
    if (result.success) {
      setAuthResult(result)
      toast.success(`Authentication successful! Welcome back, ${result.username}`)
    } else {
      throw new Error('Authentication failed on server')
    }
  }

  const base64UrlToArrayBuffer = (base64url) => {
    const base64 = base64url.replace(/-/g, '+').replace(/_/g, '/')
    const padded = base64.padEnd(base64.length + (4 - base64.length % 4) % 4, '=')
    const binary = atob(padded)
    const buffer = new ArrayBuffer(binary.length)
    const view = new Uint8Array(buffer)
    for (let i = 0; i < binary.length; i++) {
      view[i] = binary.charCodeAt(i)
    }
    return buffer
  }

  const arrayBufferToBase64url = (buffer) => {
    const bytes = new Uint8Array(buffer)
    let binary = ''
    for (let i = 0; i < bytes.byteLength; i++) {
      binary += String.fromCharCode(bytes[i])
    }
    // Convert to base64 then to base64url (replace chars and remove padding)
    return btoa(binary)
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=/g, '')
  }

  return (
    <div className="authentication">
      <div className="card" style={{ maxWidth: '600px', margin: '0 auto' }}>
        <div style={{ textAlign: 'center', marginBottom: '2rem' }}>
          <LogIn size={48} color="#646cff" />
          <h1>Test Authentication</h1>
          <p>Authenticate using your FIDO2 security key</p>
        </div>

        {/* Authentication Result */}
        {authResult && (
          <div className="card" style={{ 
            marginBottom: '2rem',
            background: 'rgba(76, 175, 80, 0.1)',
            border: '1px solid rgba(76, 175, 80, 0.3)'
          }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
              <CheckCircle size={32} color="#4caf50" />
              <div>
                <h3 style={{ margin: '0', color: '#4caf50' }}>Authentication Successful!</h3>
                <p style={{ margin: '0.5rem 0' }}>Welcome back, <strong>{authResult.username}</strong></p>
                <p style={{ fontSize: '0.9em', opacity: 0.8, margin: '0' }}>
                  User Handle: {authResult.userHandle?.substring(0, 16)}...
                </p>
              </div>
            </div>
          </div>
        )}

        <form onSubmit={startAuthentication}>
          <div className="form-group">
            <label htmlFor="username">Username (optional)</label>
            <input
              id="username"
              name="username"
              type="text"
              value={formData.username}
              onChange={handleInputChange}
              placeholder="Leave empty for discoverable credentials"
              disabled={isAuthenticating}
            />
            <p style={{ fontSize: '0.9em', opacity: 0.7, marginTop: '0.5rem' }}>
              Leave empty to use discoverable credentials (if supported by your device).
            </p>
          </div>

          <div className="form-group">
            <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <input
                name="requireUserVerification"
                type="checkbox"
                checked={formData.requireUserVerification}
                onChange={handleInputChange}
                disabled={isAuthenticating}
                style={{ width: 'auto' }}
              />
              <span>Require User Verification</span>
            </label>
            <p style={{ fontSize: '0.9em', opacity: 0.7, marginTop: '0.5rem' }}>
              Requires PIN or biometric verification on the security key.
            </p>
          </div>

          <div style={{ marginTop: '2rem' }}>
            <button
              type="submit"
              className="btn-primary"
              disabled={isAuthenticating}
              style={{ width: '100%', padding: '1rem' }}
            >
              {isAuthenticating ? (
                <>
                  <span style={{ marginRight: '0.5rem' }}>⏳</span>
                  Authenticating... Touch your security key
                </>
              ) : (
                <>
                  <LogIn size={20} style={{ marginRight: '0.5rem', display: 'inline' }} />
                  Authenticate
                </>
              )}
            </button>
          </div>
        </form>

        {authenticationSession && (
          <div className="card" style={{ 
            marginTop: '2rem', 
            background: 'rgba(255, 193, 7, 0.1)',
            border: '1px solid rgba(255, 193, 7, 0.3)'
          }}>
            <h4>Authentication in Progress</h4>
            <p>👆 Please touch your security key to complete the authentication process.</p>
            <p style={{ fontSize: '0.9em', opacity: 0.8 }}>
              Session ID: {authenticationSession.sessionId.substring(0, 8)}...
            </p>
          </div>
        )}

        <div className="card" style={{ marginTop: '2rem' }}>
          <h4>Authentication Methods</h4>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: '1rem' }}>
            <div style={{ padding: '1rem', background: 'rgba(255, 255, 255, 0.05)', borderRadius: '8px' }}>
              <h5>🔑 With Username</h5>
              <p style={{ fontSize: '0.9em', opacity: 0.8 }}>
                Traditional approach requiring username input
              </p>
            </div>
            <div style={{ padding: '1rem', background: 'rgba(255, 255, 255, 0.05)', borderRadius: '8px' }}>
              <h5>🔍 Discoverable</h5>
              <p style={{ fontSize: '0.9em', opacity: 0.8 }}>
                Passwordless login using resident keys
              </p>
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}

export default Authentication