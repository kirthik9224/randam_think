import React, { useEffect, useState, useRef } from 'react';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import api from '../services/api';
import authService from '../services/authService';

const SecretNumberDuel = () => {
  const currentUser = authService.getCurrentUser();
  const [match, setMatch] = useState(null);
  const [openMatches, setOpenMatches] = useState([]);
  const [minNumber, setMinNumber] = useState(1);
  const [maxNumber, setMaxNumber] = useState(100);
  const [difficulty, setDifficulty] = useState('MEDIUM');
  const [joinCode, setJoinCode] = useState('');
  const [secretInput, setSecretInput] = useState('');
  const [guessInput, setGuessInput] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [entryFee, setEntryFee] = useState(50);
  const [coinBalance, setCoinBalance] = useState(null);
  const stompRef = useRef(null);

  const loadOpenMatches = async () => {
    try {
      const res = await api.get('/duel/open');
      setOpenMatches(res.data?.data || []);
    } catch {
      setOpenMatches([]);
    }
  };

  useEffect(() => {
    loadOpenMatches();
    api.get('/duel/entry-fee').then((r) => setEntryFee(r.data?.data?.entryCoinCost ?? 50)).catch(() => {});
    api.get('/coin-wallet/balance').then((r) => setCoinBalance(r.data?.data?.balance ?? 0)).catch(() => {});
    return () => {
      if (stompRef.current) {
        stompRef.current.deactivate();
      }
    };
  }, []);

  const subscribeToMatch = (matchCode) => {
    if (stompRef.current) {
      stompRef.current.deactivate();
    }
    const client = new Client({
      webSocketFactory: () => new SockJS('http://localhost:8080/ws-multiplayer'),
      connectHeaders: currentUser?.token ? { Authorization: `Bearer ${currentUser.token}` } : {},
      reconnectDelay: 3000,
      onConnect: () => {
        client.subscribe(`/topic/duel/${matchCode}`, (msg) => {
          const updated = JSON.parse(msg.body);
          setMatch(updated);
        });
      },
    });
    client.activate();
    stompRef.current = client;
  };

  const handleCreate = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const res = await api.post('/duel/create', {
        player1Id: currentUser.id,
        minNumber: Number(minNumber),
        maxNumber: Number(maxNumber),
        difficulty,
      });
      const created = res.data?.data;
      setMatch(created);
      subscribeToMatch(created.matchCode);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to create duel match');
    } finally {
      setLoading(false);
    }
  };

  const handleJoin = async (code) => {
    setError('');
    setLoading(true);
    try {
      const res = await api.post(`/duel/${code}/join`, {
        player2Id: currentUser.id,
      });
      const joined = res.data?.data;
      setMatch(joined);
      subscribeToMatch(joined.matchCode);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to join duel match');
    } finally {
      setLoading(false);
    }
  };

  const handleLockSecret = async (e) => {
    e.preventDefault();
    setError('');
    try {
      const res = await api.post(`/duel/${match.matchCode}/lock-secret`, {
        playerId: currentUser.id,
        secretNumber: Number(secretInput),
      });
      setMatch(res.data?.data);
      setSecretInput('');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to lock secret');
    }
  };

  const handleSubmitGuess = async (e) => {
    e.preventDefault();
    setError('');
    try {
      const res = await api.post(`/duel/${match.matchCode}/guess`, {
        playerId: currentUser.id,
        guessValue: Number(guessInput),
      });
      setMatch(res.data?.data);
      setGuessInput('');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to submit guess');
    }
  };

  const currentRoundObj = match?.rounds?.find((r) => r.roundNumber === match.currentRound);
  const isSetter = currentRoundObj?.setterId === currentUser?.id;
  const isGuesser = currentRoundObj?.guesserId === currentUser?.id;

  return (
    <div className="container py-5">
      <div className="d-flex justify-content-between align-items-center mb-4 flex-wrap gap-2">
        <div>
          <span className="badge bg-warning text-dark fw-bold mb-1">PREMIUM 1v1 • ENTRY: {entryFee} COINS</span>
          <h1 className="fw-bold text-white mb-0">Secret Number Duel</h1>
        </div>
        <div className="d-flex align-items-center gap-2">
          {coinBalance !== null && (
            <a href="/wallet" className="badge bg-dark border border-warning text-warning px-3 py-2 text-decoration-none">
              <i className="bi bi-coin me-1"></i>{coinBalance} Coins {coinBalance < entryFee ? '(Recharge)' : ''}
            </a>
          )}
          {match && (
            <span className="badge bg-info bg-opacity-10 text-info border border-info px-3 py-2 fs-6">
              Code: {match.matchCode}
            </span>
          )}
        </div>
      </div>

      {error && <div className="alert alert-danger">{error}</div>}

      {!match ? (
        <div className="row g-4">
          <div className="col-lg-6">
            <div className="gaming-card gaming-card-gold p-4 h-100">
              <h4 className="fw-bold text-white mb-3">Create 14-Round Duel</h4>
              <form onSubmit={handleCreate} className="d-flex flex-column gap-3">
                <div className="row g-2">
                  <div className="col-6">
                    <label className="form-label text-secondary small">Min Number</label>
                    <input type="number" className="form-control" value={minNumber} onChange={(e) => setMinNumber(e.target.value)} required />
                  </div>
                  <div className="col-6">
                    <label className="form-label text-secondary small">Max Number</label>
                    <input type="number" className="form-control" value={maxNumber} onChange={(e) => setMaxNumber(e.target.value)} required />
                  </div>
                </div>
                <div>
                  <label className="form-label text-secondary small">Difficulty (Chances Allocation)</label>
                  <select className="form-select" value={difficulty} onChange={(e) => setDifficulty(e.target.value)}>
                    <option value="EASY">Easy (5 Chances)</option>
                    <option value="MEDIUM">Medium (7 Chances)</option>
                    <option value="HARD">Hard (9 Chances)</option>
                    <option value="EXPERT">Expert (11 Chances)</option>
                  </select>
                </div>
                <button type="submit" className="btn btn-gaming-gold" disabled={loading}>
                  {loading ? 'Creating...' : 'Create Duel Match'}
                </button>
              </form>
            </div>
          </div>

          <div className="col-lg-6">
            <div className="gaming-card p-4 h-100">
              <h4 className="fw-bold text-white mb-3">Join Open Duel</h4>
              <div className="input-group mb-3">
                <input
                  type="text"
                  className="form-control"
                  placeholder="Enter Match Code (e.g. DUEL-A1B2C3)"
                  value={joinCode}
                  onChange={(e) => setJoinCode(e.target.value.toUpperCase())}
                />
                <button className="btn btn-gaming-primary" type="button" onClick={() => handleJoin(joinCode)} disabled={!joinCode || loading}>
                  Join
                </button>
              </div>
              <div className="d-flex justify-content-between align-items-center mb-2">
                <span className="text-secondary small">Open Matches</span>
                <button className="btn btn-sm btn-gaming-outline" onClick={loadOpenMatches}>Refresh</button>
              </div>
              {openMatches.length === 0 ? (
                <p className="text-secondary small mb-0">No open matches right now. Create one!</p>
              ) : (
                <div className="d-flex flex-column gap-2">
                  {openMatches.map((m) => (
                    <div key={m.matchCode} className="p-2 rounded-3 bg-dark bg-opacity-50 border border-secondary d-flex justify-content-between align-items-center">
                      <div>
                        <div className="fw-bold text-white small">{m.matchCode} • {m.player1Username}</div>
                        <div className="text-secondary" style={{ fontSize: '0.75rem' }}>
                          Range: {m.minNumber}–{m.maxNumber} • {m.difficulty}
                        </div>
                      </div>
                      <button className="btn btn-sm btn-gaming-primary" onClick={() => handleJoin(m.matchCode)}>Join</button>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      ) : (
        <div className="row g-4">
          <div className="col-lg-8">
            <div className="gaming-card p-4 mb-4">
              <div className="d-flex justify-content-between align-items-center mb-3">
                <h4 className="fw-bold text-white mb-0">
                  Round {match.currentRound} / {match.totalRounds}
                </h4>
                <span className="badge bg-primary">{match.status}</span>
              </div>

              {match.status === 'WAITING' && (
                <div className="alert alert-info mb-0">
                  Waiting for Player 2 to join using code <strong>{match.matchCode}</strong>...
                </div>
              )}

              {match.status === 'IN_PROGRESS' && currentRoundObj && (
                <div>
                  <p className="text-secondary">
                    Range: <strong className="text-white">{match.minNumber} – {match.maxNumber}</strong> •
                    Setter: <strong className="text-warning">{currentRoundObj.setterUsername}</strong> •
                    Guesser: <strong className="text-info">{currentRoundObj.guesserUsername}</strong>
                  </p>

                  {currentRoundObj.status === 'AWAITING_SECRET' && (
                    isSetter ? (
                      <form onSubmit={handleLockSecret} className="d-flex gap-2 mt-3">
                        <input
                          type="number"
                          className="form-control"
                          min={match.minNumber}
                          max={match.maxNumber}
                          placeholder={`Enter secret (${match.minNumber}-${match.maxNumber})`}
                          value={secretInput}
                          onChange={(e) => setSecretInput(e.target.value)}
                          required
                        />
                        <button type="submit" className="btn btn-gaming-gold">Lock Secret</button>
                      </form>
                    ) : (
                      <div className="alert alert-secondary mb-0">
                        Waiting for <strong>{currentRoundObj.setterUsername}</strong> to lock their secret number...
                      </div>
                    )
                  )}

                  {currentRoundObj.status === 'GUESSING' && (
                    <div>
                      <div className="mb-3 text-info fw-semibold">
                        Chances Used: {currentRoundObj.attemptsUsed} / {currentRoundObj.chancesAllowed}
                      </div>
                      {isGuesser ? (
                        <form onSubmit={handleSubmitGuess} className="d-flex gap-2 mb-3">
                          <input
                            type="number"
                            className="form-control"
                            min={match.minNumber}
                            max={match.maxNumber}
                            placeholder="Enter your guess"
                            value={guessInput}
                            onChange={(e) => setGuessInput(e.target.value)}
                            required
                          />
                          <button type="submit" className="btn btn-gaming-primary">Submit Guess</button>
                        </form>
                      ) : (
                        <div className="alert alert-secondary">
                          Your secret is locked! Watching <strong>{currentRoundObj.guesserUsername}</strong> guess...
                        </div>
                      )}
                      {currentRoundObj.guesses?.length > 0 && (
                        <div className="d-flex flex-wrap gap-2 mt-2">
                          {currentRoundObj.guesses.map((g) => (
                            <span key={g.attemptNumber} className="badge bg-dark border border-secondary p-2">
                              #{g.attemptNumber}: {g.guessValue} ({g.hint})
                            </span>
                          ))}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              )}

              {match.status === 'COMPLETED' && (
                <div className="p-4 rounded-3 bg-success bg-opacity-10 border border-success text-center">
                  <h3 className="fw-bold text-warning mb-2">
                    {match.draw
                      ? 'Match Ended in a Draw!'
                      : `Winner: ${match.winnerId === match.player1Id ? match.player1Username : match.player2Username}!`}
                  </h3>
                  <p className="text-white mb-0">
                    Final Score: {match.player1Username} ({match.player1Score}) — {match.player2Username} ({match.player2Score})
                  </p>
                </div>
              )}
            </div>
          </div>

          <div className="col-lg-4">
            <div className="gaming-card p-4">
              <h5 className="fw-bold text-white mb-3">Live Scoreboard</h5>
              <div className="d-flex justify-content-between mb-2">
                <span className="text-info fw-semibold">{match.player1Username}</span>
                <span className="fw-bold text-white">{match.player1Score} pts</span>
              </div>
              <div className="d-flex justify-content-between mb-3">
                <span className="text-warning fw-semibold">{match.player2Username || 'Waiting...'}</span>
                <span className="fw-bold text-white">{match.player2Score} pts</span>
              </div>
              <hr className="border-secondary" />
              <h6 className="text-secondary small mb-2">Completed Rounds</h6>
              <div className="d-flex flex-column gap-1" style={{ maxHeight: 260, overflowY: 'auto' }}>
                {match.rounds?.filter((r) => r.status === 'COMPLETED').map((r) => (
                  <div key={r.roundNumber} className="small d-flex justify-content-between text-secondary">
                    <span>R{r.roundNumber} ({r.guesserUsername})</span>
                    <span className={r.guesserWon ? 'text-success' : 'text-danger'}>
                      {r.guesserWon ? `+1 pt` : '0 pts'} (Secret: {r.revealedSecret})
                    </span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default SecretNumberDuel;
