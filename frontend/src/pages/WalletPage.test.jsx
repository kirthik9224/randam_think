import React from 'react';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import '@testing-library/jest-dom/vitest';
import WalletPage from './WalletPage';
import api from '../services/api';
import authService from '../services/authService';

vi.mock('../services/api', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
  },
}));

vi.mock('../services/authService', () => ({
  default: {
    getCurrentUser: vi.fn(),
  },
}));

describe('WalletPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    authService.getCurrentUser.mockReturnValue({ id: 1, username: 'tester', isGuest: false });
    api.get.mockImplementation((url) => {
      if (url === '/coin-wallet/packages') {
        return Promise.resolve({
          data: { data: [{ packageCode: 'PACK_1000', coinAmount: 1000, priceInPaise: 10000 }] },
        });
      }
      if (url === '/coin-wallet/balance') {
        return Promise.resolve({ data: { data: { balance: 250 } } });
      }
      if (url === '/coin-wallet/transactions') {
        return Promise.resolve({
          data: {
            data: [
              { id: 1, type: 'CREDIT', amount: 250, balanceAfter: 250, description: 'Initial', createdAt: new Date().toISOString() },
            ],
          },
        });
      }
      return Promise.resolve({ data: { data: null } });
    });
  });

  it('loads wallet balance, packages, and transaction history', async () => {
    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText(/250 Coins/i)).toBeInTheDocument();
      expect(screen.getByText('1,000')).toBeInTheDocument();
      expect(screen.getByText('Initial')).toBeInTheDocument();
    });
  });

  it('handles missing Razorpay credentials / order error gracefully', async () => {
    window.Razorpay = vi.fn();
    api.post.mockRejectedValueOnce(new Error('Razorpay is not configured on the server.'));

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    const addBtn = await screen.findByRole('button', { name: /Add Coins/i });
    fireEvent.click(addBtn);

    await waitFor(() => {
      expect(screen.getByText(/Razorpay is not configured on the server/i)).toBeInTheDocument();
    });
  });

  it('handles successful mocked Razorpay checkout and refreshes balance', async () => {
    let capturedOptions;
    window.Razorpay = class {
      constructor(opts) {
        capturedOptions = opts;
        this.opts = opts;
      }
      on() {}
      open() {
        this.opts.handler({
          razorpay_order_id: 'order_123',
          razorpay_payment_id: 'pay_123',
          razorpay_signature: 'sig_123',
        });
      }
    };

    api.post.mockImplementation((url) => {
      if (url === '/coin-wallet/create-order') {
        return Promise.resolve({
          data: {
            data: {
              razorpayOrderId: 'order_123',
              amountInPaise: 10000,
              coinAmount: 1000,
              currency: 'INR',
              packageCode: 'PACK_1000',
              razorpayKeyId: 'rzp_test_mock',
            },
          },
        });
      }
      if (url === '/coin-wallet/verify-payment') {
        return Promise.resolve({ data: { data: { balance: 1250 } } });
      }
      return Promise.resolve({ data: {} });
    });

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    const addBtn = await screen.findByRole('button', { name: /Add Coins/i });
    fireEvent.click(addBtn);

    await waitFor(() => {
      expect(capturedOptions).toBeDefined();
      expect(screen.getByText(/Credited 1000 Game Coins!/i)).toBeInTheDocument();
    });
  });

  it('displays API error state when wallet loading fails', async () => {
    api.get.mockRejectedValueOnce(new Error('Network error'));

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText(/Network error/i)).toBeInTheDocument();
    });
  });

  it('handles failed Razorpay checkout without showing success', async () => {
    window.Razorpay = class {
      constructor(opts) {
        this.opts = opts;
        this.handlers = {};
      }
      on(evt, cb) {
        this.handlers[evt] = cb;
      }
      open() {
        this.handlers['payment.failed']?.({ error: { description: 'Card declined' } });
      }
    };

    api.post.mockResolvedValueOnce({
      data: {
        data: {
          razorpayOrderId: 'order_fail',
          amountInPaise: 10000,
          coinAmount: 1000,
          currency: 'INR',
          packageCode: 'PACK_1000',
          razorpayKeyId: 'rzp_test_mock',
        },
      },
    });

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    fireEvent.click(await screen.findByRole('button', { name: /Add Coins/i }));

    await waitFor(() => {
      expect(screen.getByText(/Card declined/i)).toBeInTheDocument();
      expect(screen.queryByText(/Credited/i)).not.toBeInTheDocument();
    });
  });

  it('handles cancelled Razorpay checkout without showing success', async () => {
    window.Razorpay = class {
      constructor(opts) {
        this.opts = opts;
      }
      on() {}
      open() {
        this.opts.modal.ondismiss();
      }
    };

    api.post.mockResolvedValueOnce({
      data: {
        data: {
          razorpayOrderId: 'order_cancel',
          amountInPaise: 10000,
          coinAmount: 1000,
          currency: 'INR',
          packageCode: 'PACK_1000',
          razorpayKeyId: 'rzp_test_mock',
        },
      },
    });

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    fireEvent.click(await screen.findByRole('button', { name: /Add Coins/i }));

    await waitFor(() => {
      expect(screen.getByText(/Payment cancelled/i)).toBeInTheDocument();
      expect(screen.queryByText(/Credited/i)).not.toBeInTheDocument();
    });
  });

  it('shows loading indicator while packages are loading', () => {
    api.get.mockImplementation(() => new Promise(() => {}));
    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );
    expect(screen.getByText(/Loading packages.../i)).toBeInTheDocument();
  });

  it('handles transaction history API failure gracefully', async () => {
    api.get.mockImplementation((url) => {
      if (url === '/coin-wallet/packages') {
        return Promise.resolve({ data: { data: [] } });
      }
      if (url === '/coin-wallet/balance') {
        return Promise.resolve({ data: { data: { balance: 100 } } });
      }
      if (url === '/coin-wallet/transactions') {
        return Promise.reject(new Error('History service unavailable'));
      }
      return Promise.resolve({ data: { data: null } });
    });

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(screen.getByText(/History service unavailable/i)).toBeInTheDocument();
    });
  });

  it('disables Add Coins button while payment is processing to prevent duplicate checkout', async () => {
    api.post.mockImplementation(() => new Promise(() => {}));

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    const addBtn = await screen.findByRole('button', { name: /Add Coins/i });
    fireEvent.click(addBtn);

    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Processing.../i })).toBeDisabled();
    });
  });

  it('updates displayed wallet balance and transaction history after successful payment', async () => {
    let currentBalance = 250;
    api.get.mockImplementation((url) => {
      if (url === '/coin-wallet/packages') {
        return Promise.resolve({
          data: { data: [{ packageCode: 'PACK_1000', coinAmount: 1000, priceInPaise: 10000 }] },
        });
      }
      if (url === '/coin-wallet/balance') {
        return Promise.resolve({ data: { data: { balance: currentBalance } } });
      }
      if (url === '/coin-wallet/transactions') {
        return Promise.resolve({
          data: {
            data: [
              { id: 2, type: 'CREDIT', amount: 1000, balanceAfter: currentBalance, description: 'Purchased PACK_1000', createdAt: new Date().toISOString() },
            ],
          },
        });
      }
      return Promise.resolve({ data: { data: null } });
    });

    window.Razorpay = class {
      constructor(opts) { this.opts = opts; }
      on() {}
      open() {
        currentBalance = 1250;
        this.opts.handler({
          razorpay_order_id: 'order_ref_1',
          razorpay_payment_id: 'pay_ref_1',
          razorpay_signature: 'sig_ref_1',
        });
      }
    };

    api.post.mockImplementation((url) => {
      if (url === '/coin-wallet/create-order') {
        return Promise.resolve({
          data: { data: { razorpayOrderId: 'order_ref_1', amountInPaise: 10000, coinAmount: 1000, currency: 'INR', packageCode: 'PACK_1000', razorpayKeyId: 'rzp_test_mock' } },
        });
      }
      if (url === '/coin-wallet/verify-payment') {
        return Promise.resolve({ data: { data: { balance: 1250 } } });
      }
      return Promise.resolve({ data: {} });
    });

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    fireEvent.click(await screen.findByRole('button', { name: /Add Coins/i }));

    await waitFor(() => {
      expect(screen.getByText(/1,250 Coins/i)).toBeInTheDocument();
      expect(screen.getByText(/Purchased PACK_1000/i)).toBeInTheDocument();
    });
  });

  it('ignores duplicate Razorpay success callbacks for the same payment ID', async () => {
    let capturedHandler;
    window.Razorpay = class {
      constructor(opts) {
        capturedHandler = opts.handler;
      }
      on() {}
      open() {}
    };

    api.post.mockImplementation((url) => {
      if (url === '/coin-wallet/create-order') {
        return Promise.resolve({
          data: { data: { razorpayOrderId: 'order_dup_1', amountInPaise: 10000, coinAmount: 1000, currency: 'INR', packageCode: 'PACK_1000', razorpayKeyId: 'rzp_test_mock' } },
        });
      }
      if (url === '/coin-wallet/verify-payment') {
        return Promise.resolve({ data: { data: { balance: 1250 } } });
      }
      return Promise.resolve({ data: {} });
    });

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    fireEvent.click(await screen.findByRole('button', { name: /Add Coins/i }));

    await waitFor(() => expect(capturedHandler).toBeDefined());

    await capturedHandler({
      razorpay_order_id: 'order_dup_1',
      razorpay_payment_id: 'pay_dup_1',
      razorpay_signature: 'sig_dup_1',
    });
    await capturedHandler({
      razorpay_order_id: 'order_dup_1',
      razorpay_payment_id: 'pay_dup_1',
      razorpay_signature: 'sig_dup_1',
    });

    const verifyCalls = api.post.mock.calls.filter((c) => c[0] === '/coin-wallet/verify-payment');
    expect(verifyCalls).toHaveLength(1);
    await waitFor(() => {
      expect(screen.getAllByText(/Credited 1000 Game Coins!/i)).toHaveLength(1);
    });
    // 1 initial load + 1 refresh after verification = 2 total calls
    expect(api.get.mock.calls.filter((c) => c[0] === '/coin-wallet/balance')).toHaveLength(2);
    expect(api.get.mock.calls.filter((c) => c[0] === '/coin-wallet/transactions')).toHaveLength(2);
  });

  it('allows two different payment IDs to be verified independently', async () => {
    let capturedHandler;
    window.Razorpay = class {
      constructor(opts) {
        capturedHandler = opts.handler;
      }
      on() {}
      open() {}
    };

    api.post.mockImplementation((url) => {
      if (url === '/coin-wallet/create-order') {
        return Promise.resolve({
          data: { data: { razorpayOrderId: 'order_ind', amountInPaise: 10000, coinAmount: 1000, currency: 'INR', packageCode: 'PACK_1000', razorpayKeyId: 'rzp_test_mock' } },
        });
      }
      if (url === '/coin-wallet/verify-payment') {
        return Promise.resolve({ data: { data: { balance: 1250 } } });
      }
      return Promise.resolve({ data: {} });
    });

    render(
      <MemoryRouter>
        <WalletPage />
      </MemoryRouter>
    );

    fireEvent.click(await screen.findByRole('button', { name: /Add Coins/i }));
    await waitFor(() => expect(capturedHandler).toBeDefined());

    await capturedHandler({ razorpay_order_id: 'order_1', razorpay_payment_id: 'pay_A', razorpay_signature: 'sig_A' });
    await capturedHandler({ razorpay_order_id: 'order_2', razorpay_payment_id: 'pay_B', razorpay_signature: 'sig_B' });

    const verifyCalls = api.post.mock.calls.filter((c) => c[0] === '/coin-wallet/verify-payment');
    expect(verifyCalls).toHaveLength(2);
    expect(verifyCalls[0][1].razorpayPaymentId).toBe('pay_A');
    expect(verifyCalls[1][1].razorpayPaymentId).toBe('pay_B');
  });
});
