import React, { useState } from 'react'
import { toast } from 'react-toastify'
import { RotateCcw, AlertTriangle } from 'lucide-react'

function DeviceManager() {
  const [isResetting, setIsResetting] = useState(false)

  const handleReset = async () => {
    if (!confirm('Are you sure you want to reset all credentials? This will delete ALL credentials from the server.')) {
      return
    }

    setIsResetting(true)
    try {
      const response = await fetch('/api/devices/titan-key-001/reset', {
        method: 'POST',
      });

      if (!response.ok) {
        const error = await response.json();
        throw new Error(error.error || 'Failed to reset credentials');
      }

      toast.success('All server-side credentials have been deleted.');
    } catch (error) {
      toast.error(`Failed to reset credentials: ${error.message}`);
    } finally {
      setIsResetting(false);
    }
  }

  return (
    <div className="device-manager">
      <div className="card" style={{ maxWidth: '600px', margin: '0 auto' }}>
        <div style={{ textAlign: 'center', marginBottom: '2rem' }}>
          <RotateCcw size={48} color="#f44336" />
          <h1>Reset All Credentials</h1>
          <p>This action will delete all registered credentials from the server.</p>
        </div>

        <div style={{ 
          background: 'rgba(255, 193, 7, 0.1)',
          border: '1px solid rgba(255, 193, 7, 0.3)',
          borderRadius: '8px',
          padding: '1.5rem',
          marginBottom: '2rem'
        }}>
          <h4 style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', margin: '0 0 1rem 0' }}>
            <AlertTriangle size={20} color="#ffc107" />
            Important Information
          </h4>
          <ul style={{ textAlign: 'left', margin: 0, paddingLeft: '1.5rem' }}>
            <li>This action is irreversible.</li>
            <li>This only deletes credentials from the server database.</li>
            <li>You will need to manually remove credentials from your browser's virtual authenticator or physical security key.</li>
          </ul>
        </div>

        <button
          onClick={handleReset}
          className="btn-danger"
          disabled={isResetting}
          style={{ width: '100%', padding: '1rem' }}
        >
          {isResetting ? 'Resetting...' : 'Reset All Server Credentials'}
        </button>
      </div>
    </div>
  )
}

export default DeviceManager