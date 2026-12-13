import React, { useEffect, useState, useRef } from 'react';
import { Link } from 'react-router-dom';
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

const WalletPage = () => {
  const currentUser = authService.getCurrentUser();
  const isRegistered = Boolean(currentUser && !currentUser.isGuest);

  const [balance, setBalance] = useState(0);
  const [packages, setPackages] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [purchasing, setPurchasing] = useState(false);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const handledPaymentIdsRef = useRef(new Set());

  const loadWalletData = async () => {
    try {
      const pkgRes = await api.get('/coin-wallet/packages');
      setPackages(pkgRes.data?.data || []);
      if (isRegistered) {
        const [balRes, txRes] = await Promise.all([
          api.get('/coin-wallet/balance'),
          api.get('/coin-wallet/transactions'),
        ]);
        const bal = balRes.data?.data?.balance ?? 0;
        setBalance(bal);
        setTransactions(txRes.data?.data || []);
        window.dispatchEvent(new CustomEvent('rtg-wallet-updated', { detail: { coins: bal } }));
      }
    } catch (err) {
      setError(err.message || 'Failed to load wallet data');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadWalletData();
  }, [isRegistered]);

  const handleBuyPackage = async (packageCode) => {
    if (!isRegistered) return;
    setPurchasing(true);
    setError('');
    setMessage('');
    try {
      const loaded = await loadRazorpayScript();
      if (!loaded) throw new Error('Failed to load Razorpay Checkout SDK.');

      const orderRes = await api.post('/coin-wallet/create-order', { packageCode });
      const order = orderRes.data?.data;
      if (!order?.razorpayOrderId || !order?.razorpayKeyId) {
        throw new Error('Invalid order response from server.');
      }

      const rzp = new window.Razorpay({
        key: order.razorpayKeyId,
        amount: order.amountInPaise,
        currency: order.currency,
        name: 'Random Thinking Game',
        description: `${order.coinAmount} Game Coins (${order.packageCode})`,
        order_id: order.razorpayOrderId,
        handler: async (response) => {
          if (handledPaymentIdsRef.current.has(response.razorpay_payment_id)) {
            return;
          }
          handledPaymentIdsRef.current.add(response.razorpay_payment_id);
          try {
            const verifyRes = await api.post('/coin-wallet/verify-payment', {
              razorpayOrderId: response.razorpay_order_id,
              razorpayPaymentId: response.razorpay_payment_id,
              razorpaySignature: response.razorpay_signature,
            });
            const newBal = verifyRes.data?.data?.balance ?? balance;
            setBalance(newBal);
            setMessage(`Credited ${order.coinAmount} Game Coins!`);
            await loadWalletData();
          } catch (vErr) {
            setError(vErr.message || 'Payment verification failed.');
          } finally {
            setPurchasing(false);
          }
        },
        modal: {
          ondismiss: () => {
            setPurchasing(false);
            setError('Payment cancelled.');
          },
        },
      });
      rzp.on('payment.failed', (resp) => {
        setPurchasing(false);
        setError(resp?.error?.description || 'Payment failed.');
      });
      rzp.open();
    } catch (err) {
      setError(err.message || 'Could not start coin purchase.');
      setPurchasing(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <div>
          <span className="badge bg-warning text-dark fw-bold mb-1">GAME COIN WALLET</span>
          <h1 className="fw-bold text-white mb-0">Wallet &amp; Recharge</h1>
        </div>
        <div className="gaming-card gaming-card-gold px-4 py-3 text-end">
          <div className="small text-secondary">Available Balance</div>
          <div className="fs-3 fw-bold text-warning">
            <i className="bi bi-coin me-2"></i>{balance.toLocaleString()} Coins
          </div>
        </div>
      </div>

      {!isRegistered && (
        <div className="gaming-card p-4 text-center mb-4 border-warning">
          <h4 className="text-white fw-bold">Login Required</h4>
          <p className="text-secondary mb-3">Guests cannot purchase or maintain a persistent Game Coin wallet.</p>
          <Link to="/login" className="btn btn-gaming-primary">Login to Recharge</Link>
        </div>
      )}

      {message && <div className="alert alert-success">{message}</div>}
      {error && <div className="alert alert-danger">{error}</div>}

      <div className="gaming-card p-4 mb-4">
        <h4 className="fw-bold text-white mb-3">Recharge Packages (₹1 = 10 Game Coins)</h4>
        {loading ? (
          <p className="text-secondary">Loading packages...</p>
        ) : (
          <div className="row g-3">
            {packages.map((pkg) => (
              <div className="col-md-4 col-lg-2-4" key={pkg.packageCode}>
                <div className="gaming-card gaming-card-gold p-3 h-100 d-flex flex-column justify-content-between text-center">
                  <div>
                    <div className="fw-bold text-warning fs-4">{pkg.coinAmount.toLocaleString()}</div>
                    <div className="small text-secondary mb-2">Game Coins</div>
                    <div className="fw-semibold text-white mb-3">₹{(pkg.priceInPaise / 100).toFixed(0)}</div>
                  </div>
                  <button
                    type="button"
                    className="btn btn-gaming-gold btn-sm w-100"
                    disabled={!isRegistered || purchasing}
                    onClick={() => handleBuyPackage(pkg.packageCode)}
                  >
                    {purchasing ? 'Processing...' : 'Add Coins'}
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {isRegistered && (
        <div className="gaming-card p-4">
          <h4 className="fw-bold text-white mb-3">Transaction History</h4>
          {transactions.length === 0 ? (
            <p className="text-secondary mb-0">No wallet transactions yet.</p>
          ) : (
            <div className="table-responsive">
              <table className="table table-dark table-sm align-middle mb-0 bg-transparent">
                <thead>
                  <tr className="text-secondary small">
                    <th>Type</th>
                    <th>Amount</th>
                    <th>Balance After</th>
                    <th>Description</th>
                    <th>Date</th>
                  </tr>
                </thead>
                <tbody>
                  {transactions.map((tx) => (
                    <tr key={tx.id}>
                      <td>
                        <span className={`badge ${tx.type === 'CREDIT' || tx.type === 'REFUND' ? 'bg-success' : 'bg-danger'}`}>
                          {tx.type}
                        </span>
                      </td>
                      <td className={tx.type === 'CREDIT' || tx.type === 'REFUND' ? 'text-success fw-bold' : 'text-danger fw-bold'}>
                        {tx.type === 'CREDIT' || tx.type === 'REFUND' ? '+' : '-'}{tx.amount}
                      </td>
                      <td className="text-white">{tx.balanceAfter}</td>
                      <td className="text-secondary small">{tx.description}</td>
                      <td className="text-secondary small">{new Date(tx.createdAt).toLocaleString()}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default WalletPage;
