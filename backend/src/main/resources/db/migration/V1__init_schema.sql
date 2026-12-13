CREATE TABLE IF NOT EXISTS players (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at DATETIME(6) NOT NULL,
    virtual_coins BIGINT NOT NULL DEFAULT 1000,
    consecutive_wins INT NOT NULL DEFAULT 0,
    last_daily_login_date DATE NULL,
    last_daily_challenge_date DATE NULL,
    unlocked_items VARCHAR(1000) NULL DEFAULT 'theme_default,avatar_default',
    highest_unlocked_level INT NOT NULL DEFAULT 1,
    current_solo_level INT NOT NULL DEFAULT 1,
    solo_xp BIGINT NOT NULL DEFAULT 0,
    solo_stars INT NOT NULL DEFAULT 0,
    milestone_badges VARCHAR(2000) NULL DEFAULT 'BEGINNER_INITIATE',
    PRIMARY KEY (id),
    CONSTRAINT uk_players_username UNIQUE (username),
    CONSTRAINT uk_players_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coin_packages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    package_code VARCHAR(40) NOT NULL,
    name VARCHAR(100) NOT NULL,
    price_in_paise BIGINT NOT NULL,
    coin_amount BIGINT NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    active BIT(1) NOT NULL DEFAULT b'1',
    PRIMARY KEY (id),
    CONSTRAINT uk_coin_packages_code UNIQUE (package_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS game_wallets (
    id BIGINT NOT NULL AUTO_INCREMENT,
    player_id BIGINT NOT NULL,
    balance BIGINT NOT NULL DEFAULT 0,
    version BIGINT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_wallet_player UNIQUE (player_id),
    CONSTRAINT fk_game_wallets_player FOREIGN KEY (player_id) REFERENCES players (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS wallet_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    wallet_id BIGINT NOT NULL,
    type VARCHAR(30) NOT NULL,
    amount BIGINT NOT NULL,
    balance_after BIGINT NOT NULL,
    reference_id VARCHAR(120) NULL,
    description VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_wallet_tx_wallet (wallet_id),
    CONSTRAINT fk_wallet_tx_wallet FOREIGN KEY (wallet_id) REFERENCES game_wallets (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coin_payment_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    player_id BIGINT NOT NULL,
    package_code VARCHAR(40) NOT NULL,
    razorpay_order_id VARCHAR(100) NOT NULL,
    razorpay_payment_id VARCHAR(100) NULL,
    razorpay_signature VARCHAR(255) NULL,
    amount_in_paise BIGINT NOT NULL,
    coin_amount BIGINT NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    created_at DATETIME(6) NOT NULL,
    verified_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_coin_payment_order_id UNIQUE (razorpay_order_id),
    CONSTRAINT uk_coin_payment_payment_id UNIQUE (razorpay_payment_id),
    CONSTRAINT fk_coin_payment_player FOREIGN KEY (player_id) REFERENCES players (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS match_coin_entries (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_reference VARCHAR(100) NOT NULL,
    player_id BIGINT NOT NULL,
    coins_spent BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DEDUCTED',
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_match_player_entry UNIQUE (match_reference, player_id),
    CONSTRAINT fk_match_coin_entry_player FOREIGN KEY (player_id) REFERENCES players (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coin_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    player_id BIGINT NOT NULL,
    username VARCHAR(50) NOT NULL,
    amount BIGINT NOT NULL,
    transaction_type VARCHAR(40) NOT NULL,
    description VARCHAR(255) NOT NULL,
    balance_after BIGINT NOT NULL,
    room_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_coin_tx_player (player_id),
    CONSTRAINT fk_coin_tx_player FOREIGN KEY (player_id) REFERENCES players (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS games (
    id BIGINT NOT NULL AUTO_INCREMENT,
    player_id BIGINT NULL,
    player_name VARCHAR(50) NULL,
    difficulty VARCHAR(20) NOT NULL,
    game_mode VARCHAR(30) NOT NULL DEFAULT 'SOLO',
    player_mode VARCHAR(30) NOT NULL DEFAULT 'STANDARD',
    level INT NULL,
    min_number BIGINT NOT NULL,
    max_number BIGINT NOT NULL,
    secret_number BIGINT NOT NULL,
    attempts_allowed INT NOT NULL,
    attempts_used INT NOT NULL DEFAULT 0,
    clues_used INT NOT NULL DEFAULT 0,
    emp_freeze_used BIT(1) NOT NULL DEFAULT b'0',
    oracle_used BIT(1) NOT NULL DEFAULT b'0',
    shield_used BIT(1) NOT NULL DEFAULT b'0',
    slice50_used BIT(1) NOT NULL DEFAULT b'0',
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    score INT NOT NULL DEFAULT 0,
    started_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_games_player (player_id),
    CONSTRAINT fk_games_player FOREIGN KEY (player_id) REFERENCES players (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS guesses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    game_id BIGINT NOT NULL,
    guess_number BIGINT NOT NULL,
    attempt_number INT NOT NULL,
    result VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_guesses_game (game_id),
    CONSTRAINT fk_guesses_game FOREIGN KEY (game_id) REFERENCES games (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS multiplayer_rooms (
    id BIGINT NOT NULL AUTO_INCREMENT,
    room_code VARCHAR(12) NOT NULL,
    room_name VARCHAR(100) NULL,
    host_player_id BIGINT NOT NULL,
    host_username VARCHAR(100) NOT NULL,
    match_type VARCHAR(30) NOT NULL DEFAULT 'FRIENDS',
    status VARCHAR(30) NOT NULL DEFAULT 'WAITING',
    min_number BIGINT NOT NULL DEFAULT 1,
    max_number BIGINT NOT NULL DEFAULT 100,
    attempts_per_round INT NOT NULL DEFAULT 7,
    max_players INT NOT NULL DEFAULT 4,
    current_turn_player_id BIGINT NULL,
    current_turn_username VARCHAR(100) NULL,
    current_turn_index INT NOT NULL DEFAULT 0,
    current_round_number INT NOT NULL DEFAULT 1,
    total_rounds INT NOT NULL DEFAULT 10,
    secret_number BIGINT NOT NULL,
    turn_time_limit_seconds INT NOT NULL DEFAULT 45,
    turn_deadline DATETIME(6) NULL,
    difficulty_label VARCHAR(50) NULL DEFAULT 'WARM UP',
    reward_multiplier DOUBLE NOT NULL DEFAULT 1.0,
    round_status VARCHAR(30) NOT NULL DEFAULT 'IN_PROGRESS',
    round_winner_id BIGINT NULL,
    round_winner_name VARCHAR(100) NULL,
    round_winning_team VARCHAR(30) NULL,
    team_red_score INT NOT NULL DEFAULT 0,
    team_blue_score INT NOT NULL DEFAULT 0,
    team_red_name VARCHAR(50) NULL DEFAULT 'Team Red',
    team_blue_name VARCHAR(50) NULL DEFAULT 'Team Blue',
    stake_amount BIGINT NOT NULL DEFAULT 0,
    total_prize_pool BIGINT NOT NULL DEFAULT 0,
    match_winner_id BIGINT NULL,
    match_winner_name VARCHAR(100) NULL,
    match_winning_team VARCHAR(30) NULL,
    current_round_clue VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_multiplayer_rooms_code UNIQUE (room_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS room_players (
    id BIGINT NOT NULL AUTO_INCREMENT,
    room_id BIGINT NOT NULL,
    player_id BIGINT NOT NULL,
    username VARCHAR(100) NOT NULL,
    team VARCHAR(20) NULL DEFAULT 'SOLO',
    avatar_color VARCHAR(30) NULL DEFAULT '#38bdf8',
    is_host BIT(1) NOT NULL DEFAULT b'0',
    is_ready BIT(1) NOT NULL DEFAULT b'0',
    score INT NOT NULL DEFAULT 0,
    rounds_won INT NOT NULL DEFAULT 0,
    attempts_remaining INT NOT NULL DEFAULT 7,
    connection_status VARCHAR(20) NOT NULL DEFAULT 'CONNECTED',
    turn_order INT NOT NULL DEFAULT 0,
    joined_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_room_players_room (room_id),
    CONSTRAINT fk_room_players_room FOREIGN KEY (room_id) REFERENCES multiplayer_rooms (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS multiplayer_guesses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    room_id BIGINT NOT NULL,
    player_id BIGINT NOT NULL,
    username VARCHAR(100) NOT NULL,
    round_number INT NOT NULL,
    guess_number BIGINT NOT NULL,
    attempt_number INT NOT NULL,
    result VARCHAR(20) NOT NULL,
    extra_clue VARCHAR(255) NULL,
    message VARCHAR(255) NULL,
    team VARCHAR(10) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_mp_guesses_room (room_id),
    CONSTRAINT fk_mp_guesses_room FOREIGN KEY (room_id) REFERENCES multiplayer_rooms (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS payment_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    player_id BIGINT NOT NULL,
    plan_code VARCHAR(30) NOT NULL,
    razorpay_order_id VARCHAR(100) NOT NULL,
    razorpay_payment_id VARCHAR(100) NULL,
    razorpay_signature VARCHAR(255) NULL,
    amount_in_paise BIGINT NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    internal_tx_id VARCHAR(64) NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    webhook_processed BIT(1) NOT NULL DEFAULT b'0',
    webhook_event_id VARCHAR(100) NULL,
    failure_reason VARCHAR(255) NULL,
    verified_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_payment_tx_order_id UNIQUE (razorpay_order_id),
    CONSTRAINT uk_payment_tx_internal_tx_id UNIQUE (internal_tx_id),
    CONSTRAINT uk_payment_tx_webhook_event UNIQUE (webhook_event_id),
    CONSTRAINT fk_payment_tx_player FOREIGN KEY (player_id) REFERENCES players (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS premium_entitlements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    player_id BIGINT NOT NULL,
    plan_code VARCHAR(60) NOT NULL DEFAULT 'PREMIUM_ARENA_PASS',
    active BIT(1) NOT NULL DEFAULT b'1',
    granted_at DATETIME(6) NOT NULL,
    payment_transaction_id BIGINT NULL,
    expires_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_entitlements_player (player_id),
    CONSTRAINT fk_entitlements_player FOREIGN KEY (player_id) REFERENCES players (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS premium_matches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_code VARCHAR(16) NOT NULL,
    player1_id BIGINT NOT NULL,
    player2_id BIGINT NULL,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    min_number INT NOT NULL DEFAULT 1,
    max_number INT NOT NULL DEFAULT 100,
    chances_per_round INT NOT NULL DEFAULT 7,
    total_rounds INT NOT NULL DEFAULT 3,
    current_round INT NOT NULL DEFAULT 1,
    player1_score INT NOT NULL DEFAULT 0,
    player2_score INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'WAITING',
    winner_id BIGINT NULL,
    is_draw BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_premium_matches_code UNIQUE (match_code),
    CONSTRAINT fk_premium_matches_p1 FOREIGN KEY (player1_id) REFERENCES players (id),
    CONSTRAINT fk_premium_matches_p2 FOREIGN KEY (player2_id) REFERENCES players (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS secret_number_rounds (
    id BIGINT NOT NULL AUTO_INCREMENT,
    match_id BIGINT NOT NULL,
    round_number INT NOT NULL,
    setter_id BIGINT NOT NULL,
    guesser_id BIGINT NOT NULL,
    secret_number INT NULL,
    secret_locked BIT(1) NOT NULL DEFAULT b'0',
    chances_allowed INT NOT NULL,
    attempts_used INT NOT NULL DEFAULT 0,
    guesser_won BIT(1) NOT NULL DEFAULT b'0',
    points_awarded INT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'AWAITING_SECRET',
    locked_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_snr_match (match_id),
    CONSTRAINT fk_snr_match FOREIGN KEY (match_id) REFERENCES premium_matches (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS secret_number_guesses (
    id BIGINT NOT NULL AUTO_INCREMENT,
    round_id BIGINT NOT NULL,
    player_id BIGINT NOT NULL,
    guess_value INT NOT NULL,
    attempt_number INT NOT NULL,
    hint VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_sng_round (round_id),
    CONSTRAINT fk_sng_round FOREIGN KEY (round_id) REFERENCES secret_number_rounds (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
