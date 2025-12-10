import React, { useState } from 'react'
import { toast } from 'react-toastify'
import { UserPlus, Key } from 'lucide-react'

function Registration() {
  const [formData, setFormData] = useState({
    username: '',
    displayName: '',
    requireResidentKey: false
  })
  const [isRegistering, setIsRegistering] = useState(false)
  const [registrationSession, setRegistrationSession] = useState(null)

  const handleInputChange = (e) => {
    const { name, value, type, checked } = e.target
    setFormData(prev => ({
      ...prev,
      [name]: type === 'checkbox' ? checked : value
    }))
  }

  const startRegistration = async (e) => {
    e.preventDefault()
    
    if (!formData.username || !formData.displayName) {
      toast.error('Please fill in all required fields')
      return
    }

    setIsRegistering(true)

    try {
      // Start registration ceremony
      const response = await fetch('/api/webauthn/register/begin', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json'
        },
        body: JSON.stringify(formData)
      })

      if (!response.ok) {
        const error = await response.json()
        throw new Error(error.error || 'Registration failed')
      }

      const { publicKey, sessionId } = await response.json()
      setRegistrationSession({ sessionId, publicKey })

      console.log('Original publicKey from server:', publicKey)

      toast.info('👆 Touch your security key to complete registration', {
        autoClose: false
      })

      // Convert base64url strings to ArrayBuffers
      const convertedPublicKey = convertPublicKeyOptions(publicKey)

      console.log('Converted publicKey for WebAuthn:', convertedPublicKey)
      console.log('About to call navigator.credentials.create()...')

      // Start WebAuthn ceremony
      const credential = await navigator.credentials.create({
        publicKey: convertedPublicKey
      })

      console.log('Credential created successfully:', credential)

      if (!credential) {
        throw new Error('Failed to create credential')
      }

      // Complete registration
      await finishRegistration(sessionId, credential)

    } catch (error) {
      console.error('Registration error:', error)
      if (error.name === 'NotAllowedError') {
        toast.error('Registration was cancelled or timed out')
      } else if (error.name === 'SecurityError') {
        toast.error('Security error: Make sure you are using HTTPS')
      } else if (error.name === 'NotSupportedError') {
        toast.error('WebAuthn is not supported in this browser')
      } else {
        toast.error(`Registration failed: ${error.message}`)
      }
    } finally {
      setIsRegistering(false)
      setRegistrationSession(null)
      toast.dismiss()
    }
  }

  const finishRegistration = async (sessionId, credential) => {
    const credentialJson = JSON.stringify({
      id: credential.id,
      rawId: arrayBufferToBase64url(credential.rawId),
      type: credential.type,
      response: {
        attestationObject: arrayBufferToBase64url(credential.response.attestationObject),
        clientDataJSON: arrayBufferToBase64url(credential.response.clientDataJSON)
      },
      clientExtensionResults: credential.getClientExtensionResults() || {}
    })

    const response = await fetch('/api/webauthn/register/finish', {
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
      throw new Error(error.error || 'Registration completion failed')
    }

    const result = await response.json()
    
    if (result.success) {
      toast.success(`Registration successful!`)
      
      // Reset form
      setFormData({
        username: '',
        displayName: '',
        requireResidentKey: false
      })
    } else {
      throw new Error('Registration failed on server')
    }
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

  const base64urlToArrayBuffer = (base64url) => {
    // Convert base64url to base64
    const base64 = base64url.replace(/-/g, '+').replace(/_/g, '/')
    const paddedBase64 = base64.padEnd(base64.length + (4 - base64.length % 4) % 4, '=')

    // Decode base64 to binary string
    const binaryString = atob(paddedBase64)

    // Convert binary string to ArrayBuffer
    const bytes = new Uint8Array(binaryString.length)
    for (let i = 0; i < binaryString.length; i++) {
      bytes[i] = binaryString.charCodeAt(i)
    }
    return bytes.buffer
  }

  const convertPublicKeyOptions = (publicKey) => {
    const converted = {
      ...publicKey,
      challenge: base64urlToArrayBuffer(publicKey.challenge),
      user: {
        ...publicKey.user,
        id: base64urlToArrayBuffer(publicKey.user.id)
      },
      excludeCredentials: publicKey.excludeCredentials?.map(cred => {
        const convertedCred = {
          ...cred,
          id: base64urlToArrayBuffer(cred.id)
        }
        // Remove or convert transports if it's null or invalid
        if (!convertedCred.transports || convertedCred.transports === null || !Array.isArray(convertedCred.transports)) {
          delete convertedCred.transports
        }
        return convertedCred
      })
    }

    // Clean up authenticatorSelection - remove null values
    if (converted.authenticatorSelection) {
      Object.keys(converted.authenticatorSelection).forEach(key => {
        if (converted.authenticatorSelection[key] === null) {
          delete converted.authenticatorSelection[key]
        }
      })
    }

    // Remove problematic extensions
    if (converted.extensions) {
      // Remove all null/undefined extension values
      Object.keys(converted.extensions).forEach(key => {
        if (converted.extensions[key] === null || converted.extensions[key] === undefined) {
          delete converted.extensions[key]
        }
      })
      // Remove empty extensions object
      if (Object.keys(converted.extensions).length === 0) {
        delete converted.extensions
      }
    }

    // Remove null timeout
    if (converted.timeout === null) {
      delete converted.timeout
    }

    return converted
  }

  return (
    <div className="registration">
      <div className="card" style={{ maxWidth: '600px', margin: '0 auto' }}>
        <div style={{ textAlign: 'center', marginBottom: '2rem' }}>
          <UserPlus size={48} color="#646cff" />
          <h1>Register New Credential</h1>
          <p>Create a new FIDO2 credential for passwordless authentication</p>
        </div>

        <form onSubmit={startRegistration}>
          <div className="form-group">
            <label htmlFor="username">Username *</label>
            <input
              id="username"
              name="username"
              type="text"
              value={formData.username}
              onChange={handleInputChange}
              placeholder="Enter username"
              required
              disabled={isRegistering}
            />
          </div>

          <div className="form-group">
            <label htmlFor="displayName">Display Name *</label>
            <input
              id="displayName"
              name="displayName"
              type="text"
              value={formData.displayName}
              onChange={handleInputChange}
              placeholder="Enter display name"
              required
              disabled={isRegistering}
            />
          </div>

          <div className="form-group">
            <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
              <input
                name="requireResidentKey"
                type="checkbox"
                checked={formData.requireResidentKey}
                onChange={handleInputChange}
                disabled={isRegistering}
                style={{ width: 'auto' }}
              />
              <span>Require Resident Key (Discoverable Credential)</span>
            </label>
            <p style={{ fontSize: '0.9em', opacity: 0.7, marginTop: '0.5rem' }}>
              Resident keys are stored on the device and can be used for passwordless login without providing a username.
            </p>
          </div>

          <div style={{ marginTop: '2rem' }}>
            <button
              type="submit"
              className="btn-primary"
              disabled={isRegistering}
              style={{ width: '100%', padding: '1rem' }}
            >
              {isRegistering ? (
                <>
                  <span style={{ marginRight: '0.5rem' }}>⏳</span>
                  Registering... Touch your security key
                </>
              ) : (
                <>
                  <Key size={20} style={{ marginRight: '0.5rem', display: 'inline' }} />
                  Register Credential
                </>
              )}
            </button>
          </div>
        </form>

        {registrationSession && (
          <div className="card" style={{ 
            marginTop: '2rem', 
            background: 'rgba(255, 193, 7, 0.1)',
            border: '1px solid rgba(255, 193, 7, 0.3)'
          }}>
            <h4>Registration in Progress</h4>
            <p>👆 Please touch your security key to complete the registration process.</p>
            <p style={{ fontSize: '0.9em', opacity: 0.8 }}>
              Session ID: {registrationSession.sessionId.substring(0, 8)}...
            </p>
          </div>
        )}
      </div>
    </div>
  )
}

export default Registration