import React, { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import authService from '../services/authService';
import leaderboardService from '../services/leaderboardService';
import sounds from '../utils/soundEffects';
import { getLevelProgression, getLevelConfig } from '../utils/levelProgression';

const Home = () => {
  const navigate = useNavigate();
  const currentUser = authService.getCurrentUser();
  const isRegistered = Boolean(currentUser && !currentUser.isGuest);
  const progress = getLevelProgression();
  const activeLevelCfg = getLevelConfig(progress.unlockedLevel);

  const [topPlayers, setTopPlayers] = useState([]);

  useEffect(() => {
    leaderboardService
      .getLeaderboard('ALL')
      .then((res) => {
        const list = Array.isArray(res) ? res : res?.data || [];
        setTopPlayers(list.slice(0, 5));
      })
      .catch(() => {
        setTopPlayers([]);
      });
  }, []);

  const handlePlayFree = async () => {
    sounds.playClick();
    if (!currentUser) {
      await authService.loginAsGuest('Guest Player');
    }
    navigate('/game', {
      state: {
        level: activeLevelCfg.level,
        difficulty:
          activeLevelCfg.level <= 2
            ? 'EASY'
            : activeLevelCfg.level <= 5
            ? 'MEDIUM'
            : activeLevelCfg.level <= 10
            ? 'HARD'
            : 'EXPERT',
        minNumber: activeLevelCfg.min,
        maxNumber: activeLevelCfg.max,
        attemptsAllowed: activeLevelCfg.attempts,
        mode: 'CLASSIC',
        playerMode: 'SOLO',
      },
    });
  };

  return (
    <div className="pb-5">
      {/* 1. HERO SECTION */}
      <section className="py-5 position-relative overflow-hidden">
        <div className="container py-lg-5">
          <div className="row align-items-center g-5">
            <div className="col-lg-7">
              <span className="badge rounded-pill px-3 py-2 mb-3 border border-info text-info bg-info bg-opacity-10">
                <i className="bi bi-lightning-charge-fill me-1"></i>
                NEXT-GEN DEDUCTION GAMING PLATFORM
              </span>
              <h1 className="display-3 fw-black text-white mb-3">
                Think Faster. <span className="text-gradient-blue">Outsmart Rivals.</span>{' '}
                <span className="text-gradient-gold">Win the Arena.</span>
              </h1>
              <p className="lead text-secondary mb-4" style={{ maxWidth: '600px' }}>
                Master solo number deduction for free, or step into the <strong>Premium Arena</strong> for
                14-round <strong>Secret Number Duels</strong> with zero-leak backend security and real-time WebSocket action.
              </p>
              <div className="d-flex flex-wrap gap-3">
                <button type="button" className="btn btn-gaming-primary btn-lg" onClick={handlePlayFree}>
                  <i className="bi bi-play-fill me-2"></i>Play Free Now
                </button>
                <Link to="/premium" className="btn btn-gaming-gold btn-lg" onClick={() => sounds.playClick()}>
                  <i className="bi bi-gem me-2"></i>Enter Premium Arena
                </Link>
                {!isRegistered && (
                  <Link to="/register" className="btn btn-gaming-outline btn-lg" onClick={() => sounds.playClick()}>
                    Create Account
                  </Link>
                )}
              </div>
              <div className="d-flex flex-wrap gap-4 mt-4 pt-2 text-secondary small">
                <span><i className="bi bi-check-circle-fill text-info me-1"></i> Instant Guest Play</span>
                <span><i className="bi bi-shield-lock-fill text-warning me-1"></i> Zero-Cheat Backend</span>
                <span><i className="bi bi-broadcast text-success me-1"></i> Live 1v1 WebSockets</span>
              </div>
            </div>

            <div className="col-lg-5">
              <div className="gaming-card gaming-card-gold p-4 p-md-5 text-center rtg-float">
                <div className="d-inline-flex align-items-center justify-content-center rounded-circle mb-3"
                  style={{
                    width: 84,
                    height: 84,
                    background: 'linear-gradient(135deg, rgba(251,191,36,0.2), rgba(56,189,248,0.2))',
                    border: '2px solid rgba(251,191,36,0.5)',
                  }}>
                  <i className="bi bi-trophy-fill text-warning fs-1"></i>
                </div>
                <h3 className="fw-bold text-white mb-2">Secret Number Duel</h3>
                <p className="text-secondary small mb-4">
                  14 alternating rounds • 7 locked secrets each • Custom min/max range • 1 point per correct deduction
                </p>
                <div className="row g-2 text-start">
                  <div className="col-6">
                    <div className="p-3 rounded-3 bg-dark bg-opacity-50 border border-secondary">
                      <div className="text-info fw-bold fs-4">14</div>
                      <div className="text-secondary small">Total Rounds</div>
                    </div>
                  </div>
                  <div className="col-6">
                    <div className="p-3 rounded-3 bg-dark bg-opacity-50 border border-secondary">
                      <div className="text-warning fw-bold fs-4">1v1</div>
                      <div className="text-secondary small">Live Duel</div>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 2. PLAY FREE NOW SECTION */}
      <section className="py-5">
        <div className="container">
          <div className="gaming-card p-4 p-lg-5">
            <div className="row align-items-center g-4">
              <div className="col-lg-8">
                <span className="badge bg-info bg-opacity-10 text-info border border-info mb-2">FREE MODE • NO LOGIN REQUIRED</span>
                <h2 className="fw-bold text-white mb-2">Play Solo &amp; Daily Challenges Instantly</h2>
                <p className="text-secondary mb-0">
                  Jump straight into Easy (1–50), Medium (1–100), Hard (1–500), or Expert (1–1000) modes.
                  Earn virtual coins, track your streak, and climb the solo level map without creating an account.
                </p>
              </div>
              <div className="col-lg-4 text-lg-end">
                <button type="button" className="btn btn-gaming-primary btn-lg w-100 w-lg-auto" onClick={handlePlayFree}>
                  Launch Free Game <i className="bi bi-arrow-right ms-2"></i>
                </button>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 3. PREMIUM ARENA & 4. SECRET NUMBER DUEL INTRO */}
      <section className="py-4">
        <div className="container">
          <div className="row g-4">
            <div className="col-lg-6">
              <div className="gaming-card gaming-card-gold p-4 h-100 d-flex flex-column justify-content-between">
                <div>
                  <span className="badge bg-warning bg-opacity-10 text-warning border border-warning mb-2">
                    <i className="bi bi-gem me-1"></i> PREMIUM ARENA
                  </span>
                  <h3 className="fw-bold text-white mb-3">Competitive Arena Access</h3>
                  <p className="text-secondary">
                    Unlock the Premium Arena with a verified account and Razorpay entitlement. Compete in
                    1v1 Secret Number Duels, track lifetime duel statistics, and review round-by-round match history.
                  </p>
                </div>
                <div className="mt-3">
                  <Link to="/premium" className="btn btn-gaming-gold" onClick={() => sounds.playClick()}>
                    Explore Premium Arena
                  </Link>
                </div>
              </div>
            </div>

            <div className="col-lg-6">
              <div className="gaming-card p-4 h-100 d-flex flex-column justify-content-between">
                <div>
                  <span className="badge bg-primary bg-opacity-10 text-info border border-info mb-2">
                    <i className="bi bi-shield-check me-1"></i> SECRET NUMBER DUEL
                  </span>
                  <h3 className="fw-bold text-white mb-3">14-Round Mind Game</h3>
                  <p className="text-secondary">
                    Player 1 locks a secret number; Player 2 guesses within allocated chances. Then roles swap!
                    Secrets are never exposed to the client before reveal, and all scoring is verified on the backend.
                  </p>
                </div>
                <div className="mt-3">
                  <Link to="/premium/secret-number-duel" className="btn btn-gaming-outline" onClick={() => sounds.playClick()}>
                    Enter Secret Number Duel
                  </Link>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 5. MULTIPLAYER FEATURES & 6. LEADERBOARD PREVIEW */}
      <section className="py-5">
        <div className="container">
          <div className="row g-4">
            <div className="col-lg-5">
              <div className="gaming-card p-4 h-100">
                <h3 className="fw-bold text-white mb-3">
                  <i className="bi bi-people-fill text-info me-2"></i>Multiplayer Hub
                </h3>
                <ul className="list-unstyled text-secondary d-flex flex-column gap-3 mb-4">
                  <li><i className="bi bi-lightning-fill text-warning me-2"></i>Real-time STOMP WebSocket rooms</li>
                  <li><i className="bi bi-sliders text-info me-2"></i>Custom range &amp; difficulty presets</li>
                  <li><i className="bi bi-bar-chart-fill text-success me-2"></i>Live scoreboard &amp; turn synchronization</li>
                </ul>
                <Link to="/multiplayer" className="btn btn-gaming-primary w-100" onClick={() => sounds.playClick()}>
                  Open Multiplayer Lobby
                </Link>
              </div>
            </div>

            <div className="col-lg-7">
              <div className="gaming-card p-4 h-100">
                <div className="d-flex justify-content-between align-items-center mb-3">
                  <h3 className="fw-bold text-white mb-0">
                    <i className="bi bi-award-fill text-warning me-2"></i>Hall of Fame Preview
                  </h3>
                  <Link to="/leaderboard" className="btn btn-sm btn-gaming-outline">
                    View Full Leaderboard
                  </Link>
                </div>
                {topPlayers.length === 0 ? (
                  <p className="text-secondary mb-0">Play a match to claim the #1 spot on the leaderboard!</p>
                ) : (
                  <div className="table-responsive">
                    <table className="table table-dark table-hover align-middle mb-0 bg-transparent">
                      <thead>
                        <tr className="text-secondary small">
                          <th>#</th>
                          <th>Player</th>
                          <th>Score</th>
                          <th>Difficulty</th>
                        </tr>
                      </thead>
                      <tbody>
                        {topPlayers.map((entry, idx) => (
                          <tr key={entry.id || idx}>
                            <td className="fw-bold text-warning">#{idx + 1}</td>
                            <td className="fw-semibold text-white">{entry.username || entry.playerName || 'Player'}</td>
                            <td className="text-info fw-bold">{entry.score ?? entry.highScore ?? 0}</td>
                            <td><span className="badge bg-secondary">{entry.difficulty || 'ALL'}</span></td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 7. GAME INSTRUCTIONS */}
      <section id="how-to-play" className="py-4">
        <div className="container">
          <div className="text-center mb-4">
            <h2 className="fw-bold text-white">How to Play</h2>
            <p className="text-secondary">Master the arena in three simple steps</p>
          </div>
          <div className="row g-4">
            <div className="col-md-4">
              <div className="gaming-card p-4 text-center h-100">
                <div className="fs-2 text-info fw-bold mb-2">01</div>
                <h5 className="fw-bold text-white">Choose Your Mode</h5>
                <p className="text-secondary small mb-0">
                  Play Free Solo immediately as a guest, or sign in to enter Multiplayer and the Premium Arena.
                </p>
              </div>
            </div>
            <div className="col-md-4">
              <div className="gaming-card p-4 text-center h-100">
                <div className="fs-2 text-warning fw-bold mb-2">02</div>
                <h5 className="fw-bold text-white">Lock &amp; Deduce</h5>
                <p className="text-secondary small mb-0">
                  Use binary search and smart higher/lower hints to narrow down the secret number before chances run out.
                </p>
              </div>
            </div>
            <div className="col-md-4">
              <div className="gaming-card p-4 text-center h-100">
                <div className="fs-2 text-success fw-bold mb-2">03</div>
                <h5 className="fw-bold text-white">Climb the Ranks</h5>
                <p className="text-secondary small mb-0">
                  Earn points, unlock achievements, and dominate the 14-round Secret Number Duel leaderboard.
                </p>
              </div>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
};

export default Home;
