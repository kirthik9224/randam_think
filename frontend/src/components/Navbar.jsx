import React, { useState, useEffect } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import authService from '../services/authService';
import coinWalletService from '../services/coinWalletService';
import sounds from '../utils/soundEffects';
import backgroundMusic from '../utils/backgroundMusic';

const Navbar = ({ darkMode, toggleDarkMode, soundEnabled, toggleSound }) => {
  const navigate = useNavigate();
  const location = useLocation();
  const currentUser = authService.getCurrentUser();
  const isRegisteredUser = Boolean(currentUser && !currentUser.isGuest);

  const [showHowToPlayModal, setShowHowToPlayModal] = useState(false);
  const [showSettingsModal, setShowSettingsModal] = useState(false);
  const [bgmEnabled, setBgmEnabled] = useState(() => backgroundMusic.enabled);
  const [coins, setCoins] = useState(() => currentUser?.virtualCoins ?? 1000);
  const [menuOpen, setMenuOpen] = useState(false);

  const handleToggleBgm = () => {
    sounds.playClick();
    const next = backgroundMusic.toggle();
    setBgmEnabled(next);
  };

  useEffect(() => {
    const handleWalletUpdate = (e) => {
      if (e?.detail?.coins !== undefined) {
        setCoins(e.detail.coins);
      }
    };
    window.addEventListener('rtg-wallet-updated', handleWalletUpdate);

    if (isRegisteredUser) {
      coinWalletService.getWallet()
        .then((data) => {
          if (data?.virtualCoins !== undefined) {
            setCoins(data.virtualCoins);
          }
        })
        .catch(() => {});
    }

    return () => {
      window.removeEventListener('rtg-wallet-updated', handleWalletUpdate);
    };
  }, [isRegisteredUser]);

  const handleLogout = async () => {
    sounds.playClick();
    await authService.logout();
    setMenuOpen(false);
    navigate('/');
    window.location.reload();
  };

  const isActive = (path) => (location.pathname === path ? 'active' : '');

  return (
    <>
      <nav className="navbar navbar-expand-lg navbar-dark rtg-navbar">
        <div className="container">
          <Link className="navbar-brand d-flex align-items-center gap-2 fw-bold" to="/">
            <span
              className="d-inline-flex align-items-center justify-content-center rounded-3"
              style={{
                width: 36,
                height: 36,
                background: 'linear-gradient(135deg, #38bdf8, #8b5cf6)',
                boxShadow: '0 4px 14px rgba(56, 189, 248, 0.35)',
              }}
            >
              <i className="bi bi-cpu-fill text-white"></i>
            </span>
            <span className="text-white">
              RANDOM <span className="text-gradient-gold">THINKING</span>
            </span>
          </Link>

          <button
            className="navbar-toggler border-0"
            type="button"
            onClick={() => setMenuOpen((prev) => !prev)}
            aria-label="Toggle navigation"
          >
            <span className="navbar-toggler-icon"></span>
          </button>

          <div className={`collapse navbar-collapse ${menuOpen ? 'show' : ''}`}>
            <ul className="navbar-nav me-auto mb-2 mb-lg-0 gap-1 ms-lg-3">
              <li className="nav-item">
                <Link className={`nav-link rtg-nav-link ${isActive('/')}`} to="/" onClick={() => setMenuOpen(false)}>
                  Home
                </Link>
              </li>
              <li className="nav-item">
                <Link className={`nav-link rtg-nav-link ${isActive('/game')}`} to="/game" onClick={() => setMenuOpen(false)}>
                  Free Play
                </Link>
              </li>
              <li className="nav-item">
                <Link className={`nav-link rtg-nav-link premium-link ${isActive('/premium')}`} to="/premium" onClick={() => setMenuOpen(false)}>
                  <i className="bi bi-gem me-1"></i>Premium Arena
                </Link>
              </li>
              <li className="nav-item">
                <Link className={`nav-link rtg-nav-link ${isActive('/multiplayer')}`} to="/multiplayer" onClick={() => setMenuOpen(false)}>
                  Multiplayer
                </Link>
              </li>
              <li className="nav-item">
                <Link className={`nav-link rtg-nav-link ${isActive('/leaderboard')}`} to="/leaderboard" onClick={() => setMenuOpen(false)}>
                  Leaderboard
                </Link>
              </li>
              <li className="nav-item">
                <button
                  type="button"
                  className="nav-link rtg-nav-link btn btn-link text-start"
                  onClick={() => {
                    sounds.playClick();
                    setShowHowToPlayModal(true);
                    setMenuOpen(false);
                  }}
                >
                  How to Play
                </button>
              </li>
            </ul>

            <div className="d-flex align-items-center gap-2 flex-wrap">
              <button
                type="button"
                className="btn btn-sm btn-gaming-outline py-1 px-2"
                onClick={() => {
                  sounds.playClick();
                  toggleSound();
                }}
                title={soundEnabled ? 'Mute Sound FX' : 'Enable Sound FX'}
              >
                <i className={`bi ${soundEnabled ? 'bi-volume-up-fill text-info' : 'bi-volume-mute-fill text-secondary'}`}></i>
              </button>

              <button
                type="button"
                className="btn btn-sm btn-gaming-outline py-1 px-2"
                onClick={() => {
                  sounds.playClick();
                  setShowSettingsModal(true);
                }}
                title="Settings"
              >
                <i className="bi bi-gear-fill"></i>
              </button>

              {isRegisteredUser ? (
                <>
                  <Link
                    to="/wallet"
                    className="btn btn-sm btn-gaming-outline py-1 px-3 d-flex align-items-center gap-1"
                    onClick={() => setMenuOpen(false)}
                  >
                    <i className="bi bi-coin text-warning"></i>
                    <span className="fw-bold text-warning">{coins}</span>
                  </Link>
                  <Link
                    to="/history"
                    className={`nav-link rtg-nav-link ${isActive('/history')}`}
                    onClick={() => setMenuOpen(false)}
                  >
                    Match History
                  </Link>
                  <Link
                    to="/profile"
                    className={`nav-link rtg-nav-link ${isActive('/profile')}`}
                    onClick={() => setMenuOpen(false)}
                  >
                    <i className="bi bi-person-circle me-1"></i>
                    {currentUser.username}
                  </Link>
                  {currentUser.role === 'ADMIN' && (
                    <Link
                      to="/admin"
                      className={`nav-link rtg-nav-link text-warning ${isActive('/admin')}`}
                      onClick={() => setMenuOpen(false)}
                    >
                      Admin
                    </Link>
                  )}
                  <button
                    type="button"
                    className="btn btn-sm btn-outline-danger rounded-3 px-3"
                    onClick={handleLogout}
                  >
                    Logout
                  </button>
                </>
              ) : (
                <>
                  <Link
                    to="/login"
                    className="btn btn-sm btn-gaming-outline px-3"
                    onClick={() => setMenuOpen(false)}
                  >
                    Login
                  </Link>
                  <Link
                    to="/register"
                    className="btn btn-sm btn-gaming-primary px-3"
                    onClick={() => setMenuOpen(false)}
                  >
                    Sign Up
                  </Link>
                </>
              )}
            </div>
          </div>
        </div>
      </nav>

      {/* How to Play Modal */}
      {showHowToPlayModal && (
        <div className="modal show d-block" style={{ backgroundColor: 'rgba(0,0,0,0.75)' }} tabIndex="-1">
          <div className="modal-dialog modal-dialog-centered modal-lg">
            <div className="modal-content gaming-card text-white border-info">
              <div className="modal-header border-secondary">
                <h5 className="modal-title fw-bold">
                  <i className="bi bi-controller text-info me-2"></i>How to Play Random Thinking Game
                </h5>
                <button type="button" className="btn-close btn-close-white" onClick={() => setShowHowToPlayModal(false)}></button>
              </div>
              <div className="modal-body">
                <div className="row g-3">
                  <div className="col-md-6">
                    <div className="p-3 rounded-3 bg-dark bg-opacity-50 border border-secondary h-100">
                      <h6 className="text-info fw-bold">1. Free Solo Mode</h6>
                      <p className="small text-secondary mb-0">
                        Jump straight in without an account! Choose Easy, Medium, Hard, or Expert, use smart higher/lower hints, and beat your personal best time.
                      </p>
                    </div>
                  </div>
                  <div className="col-md-6">
                    <div className="p-3 rounded-3 bg-dark bg-opacity-50 border border-warning h-100">
                      <h6 className="text-warning fw-bold">2. Secret Number Duel (Premium 1v1)</h6>
                      <p className="small text-secondary mb-0">
                        14 alternating rounds! Each player sets and locks 7 secret numbers. Guess your opponent&apos;s secret within the allocated chances to earn 1 point per round.
                      </p>
                    </div>
                  </div>
                </div>
              </div>
              <div className="modal-footer border-secondary">
                <button type="button" className="btn btn-gaming-primary" onClick={() => setShowHowToPlayModal(false)}>
                  Got It
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Settings Modal */}
      {showSettingsModal && (
        <div className="modal show d-block" style={{ backgroundColor: 'rgba(0,0,0,0.75)' }} tabIndex="-1">
          <div className="modal-dialog modal-dialog-centered">
            <div className="modal-content gaming-card text-white">
              <div className="modal-header border-secondary">
                <h5 className="modal-title fw-bold">Platform Settings</h5>
                <button type="button" className="btn-close btn-close-white" onClick={() => setShowSettingsModal(false)}></button>
              </div>
              <div className="modal-body d-flex flex-column gap-3">
                <div className="d-flex justify-content-between align-items-center">
                  <span>Dark Gaming Theme</span>
                  <button className="btn btn-sm btn-gaming-outline" onClick={toggleDarkMode}>
                    {darkMode ? 'Dark (Active)' : 'Light'}
                  </button>
                </div>
                <div className="d-flex justify-content-between align-items-center">
                  <span>Sound Effects</span>
                  <button className="btn btn-sm btn-gaming-outline" onClick={toggleSound}>
                    {soundEnabled ? 'On' : 'Muted'}
                  </button>
                </div>
                <div className="d-flex justify-content-between align-items-center">
                  <span>Background Music</span>
                  <button className="btn btn-sm btn-gaming-outline" onClick={handleToggleBgm}>
                    {bgmEnabled ? 'Playing' : 'Off'}
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}
    </>
  );
};

export default Navbar;
