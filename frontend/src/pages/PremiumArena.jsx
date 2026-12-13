import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import api from '../services/api';
import authService from '../services/authService';

const loadRazorpayScript = () => {
  return new Promise((resolve) => {
    if (window.Razorpay) {
      resolve(true);
      return;
    }
    const script = document.createElement('script');
    script.src = 'https://checkout.razorpay.com/v1/checkout.js';
    script.onload = () => resolve(true);
    script.onerror = () => resolve(false);
    document.body.appendChild(script);
  });
};

const PremiumArena = () => {
  const navigate = useNavigate();
  const currentUser = authService.getCurrentUser();
  const isRegistered = Boolean(currentUser && !currentUser.isGuest);

  const [plans, setPlans] = useState([]);
  const [selectedPlan, setSelectedPlan] = useState('MONTHLY');
  const [entitlement, setEntitlement] = useState(null);
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [purchasing, setPurchasing] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const refreshAccountData = async () => {
    if (!isRegistered) return;
    try {
      const [entRes, histRes] = await Promise.all([
        api.get('/payments/entitlement'),
        api.get('/payments/history'),
      ]);
      setEntitlement(entRes.data?.data || null);
      setHistory(histRes.data?.data || []);
    } catch {
      setEntitlement(null);
    }
  };

  useEffect(() => {
    Promise.all([
      api.get('/payments/plans').then((res) => setPlans(res.data?.data || [])).catch(() => setPlans([])),
      refreshAccountData(),
    ]).finally(() => setLoading(false));
  }, [isRegistered]);

  const handleUnlockPremium = async () => {
    if (!isRegistered) {
      navigate('/login');
      return;
    }
    setPurchasing(true);
    setError('');
    setMessage('');
    try {
      const scriptLoaded = await loadRazorpayScript();
      if (!scriptLoaded) {
        throw new Error('Failed to load Razorpay Checkout SDK.');
      }

      const orderRes = await api.post('/payments/create-order', { planCode: selectedPlan });
      const order = orderRes.data?.data;
      if (!order?.razorpayOrderId || !order?.razorpayKeyId) {
        throw new Error('Invalid order response from server.');
      }

      const rzp = new window.Razorpay({
        key: order.razorpayKeyId,
        amount: order.amountInPaise,
        currency: order.currency,
        name: 'Random Thinking Game',
        description: order.description || 'Premium Arena Pass',
        order_id: order.razorpayOrderId,
        handler: async (response) => {
          try {
            const verifyRes = await api.post('/payments/verify', {
              razorpayOrderId: response.razorpay_order_id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature,
            });
            setEntitlement(verifyRes.data?.data);
            setMessage('Payment verified! Premium Arena unlocked.');
            await refreshAccountData();
          } catch (verifyErr) {
            setError(verifyErr.message || 'Payment verification failed on server.');
          } finally {
            setPurchasing(false);
          }
        },
        modal: {
          ondismiss: () => {
            setPurchasing(false);
            setError('Payment cancelled by user.');
          },
        },
      });

      rzp.on('payment.failed', (resp) => {
        setPurchasing(false);
        setError(resp?.error?.description || 'Payment failed.');
      });

      rzp.open();
    } catch (err) {
      setError(err.message || 'Payment initialization failed');
      setPurchasing(false);
    }
  };

  const hasAccess = Boolean(entitlement?.active);

  return (
    <div className="container py-5">
      <div className="text-center mb-5">
        <span className="badge bg-warning bg-opacity-10 text-warning border border-warning px-3 py-2 mb-3">
          <i className="bi bi-gem me-1"></i> PREMIUM ARENA
        </span>
        <h1 className="display-5 fw-bold text-white">Competitive Deduction Arena</h1>
        <p className="text-secondary mx-auto" style={{ maxWidth: 640 }}>
          Unlock 14-round 1v1 Secret Number Duels with verified Razorpay Test Mode plans.
        </p>
      </div>

      {!isRegistered && (
        <div className="gaming-card p-4 text-center mb-4 border-warning">
          <h4 className="text-white fw-bold mb-2">Registered Account Required</h4>
          <p className="text-secondary mb-3">
            Guests can play Free Solo Mode anytime, but Premium Arena requires a registered account.
          </p>
          <div className="d-flex justify-content-center gap-3">
            <Link to="/login" className="btn btn-gaming-outline">Login</Link>
            <Link to="/register" className="btn btn-gaming-primary">Sign Up</Link>
          </div>
        </div>
      )}

      {message && <div className="alert alert-success">{message}</div>}
      {error && <div className="alert alert-danger">{error}</div>}

      <div className="row g-4 mb-4">
        <div className="col-lg-7">
          <div className="gaming-card gaming-card-gold p-4 h-100">
            <h3 className="fw-bold text-white mb-3">Select Premium Plan</h3>
            <div className="row g-3 mb-4">
              {plans.map((p) => (
                <div className="col-md-4" key={p.planCode}>
                  <div
                    role="button"
                    onClick={() => setSelectedPlan(p.planCode)}
                    className={`p-3 rounded-3 border h-100 ${
                      selectedPlan === p.planCode ? 'border-warning bg-warning bg-opacity-10' : 'border-secondary bg-dark bg-opacity-50'
                    }`}
                  >
                    <div className="fw-bold text-white">{p.name}</div>
                    <div className="fs-4 fw-bold text-warning">₹{(p.amountInPaise / 100).toFixed(0)}</div>
                    <div className="small text-secondary">{p.durationDays} days</div>
                  </div>
                </div>
              ))}
            </div>

            {hasAccess ? (
              <Link to="/premium/secret-number-duel" className="btn btn-gaming-gold btn-lg w-100">
                <i className="bi bi-play-circle-fill me-2"></i>Launch Secret Number Duel
              </Link>
            ) : (
              <button
                type="button"
                className="btn btn-gaming-gold btn-lg w-100"
                onClick={handleUnlockPremium}
                disabled={purchasing || loading || plans.length === 0}
              >
                {purchasing ? 'Processing...' : 'Buy Premium (Razorpay Test Mode)'}
              </button>
            )}
          </div>
        </div>

        <div className="col-lg-5">
          <div className="gaming-card p-4 h-100">
            <h4 className="fw-bold text-white mb-3">Entitlement Status</h4>
            {loading ? (
              <p className="text-secondary">Checking entitlement...</p>
            ) : hasAccess ? (
              <div className="p-3 rounded-3 bg-success bg-opacity-10 border border-success">
                <div className="fw-bold text-success mb-1">
                  <i className="bi bi-check-circle-fill me-2"></i>Active Premium Pass
                </div>
                <div className="small text-secondary">Plan: {entitlement.planCode}</div>
                {entitlement.expiresAt && (
                  <div className="small text-secondary">Expires: {new Date(entitlement.expiresAt).toLocaleDateString()}</div>
                )}
              </div>
            ) : (
              <div className="p-3 rounded-3 bg-dark bg-opacity-50 border border-secondary">
                <div className="fw-bold text-warning mb-1">Free Tier</div>
                <div className="small text-secondary">Select a plan and complete Razorpay verification to unlock.</div>
              </div>
            )}
          </div>
        </div>
      </div>

      {isRegistered && history.length > 0 && (
        <div className="gaming-card p-4">
          <h5 className="fw-bold text-white mb-3">Payment History</h5>
          <div className="table-responsive">
            <table className="table table-dark table-sm align-middle mb-0 bg-transparent">
              <thead>
                <tr className="text-secondary small">
                  <th>Order ID</th>
                  <th>Plan</th>
                  <th>Amount</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                {history.map((tx) => (
                  <tr key={tx.internalTxId || tx.razorpayOrderId}>
                    <td className="small">{tx.razorpayOrderId}</td>
                    <td>{tx.planCode}</td>
                    <td>₹{(tx.amountInPaise / 100).toFixed(2)}</td>
                    <td>
                      <span className={`badge ${tx.status === 'PAID' ? 'bg-success' : tx.status === 'FAILED' ? 'bg-danger' : 'bg-secondary'}`}>
                        {tx.status}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};

export default PremiumArena;
