# RANDOM THINKING GAME 🎯

A modern full-stack web application built with **React.js**, **Bootstrap 5**, **Spring Boot**, **Spring Data JPA**, **Hibernate**, and **MySQL 8**.

---

## 🌟 Key Features

1. **User Authentication & Authorization**:
   - Secure player registration & login with **BCrypt** password encryption.
   - Role-Based Access Control (**USER** and **ADMIN**).
   - Session & state persistence with protected routes.

2. **Intuitive Game Modes**:
   - **Easy**: Range `1 – 50`, `10` Attempts (`1x` Score Multiplier)
   - **Medium**: Range `1 – 100`, `7` Attempts (`2x` Score Multiplier)
   - **Hard**: Range `1 – 500`, `5` Attempts (`4x` Score Multiplier)
   - **Expert**: Range `1 – 1000`, `3` Attempts (`8x` Score Multiplier)

3. **Real-Time Gameplay & Interactive Engine**:
   - **Zero-Cheat Backend Secret Number Generation** — Secret numbers are strictly protected and never leaked to the client.
   - Smart hints: `TOO_LOW` (⬆️ "Try a higher number!") and `TOO_HIGH` (⬇️ "Try a lower number!").
   - Dynamic Range narrowing bar & midpoint binary-search helper.
   - Built-in Web Audio API sound effects (cues for hints, victory fanfare, game over buzz).
   - Visual Attempt counters, progress bar, live stopwatch timer (`mm:ss`).
   - Confetti particle celebration on victory!

4. **Scoring System**:
   - High score calculation accounting for base difficulty points, attempt penalties, and time penalties.
   - Streaks, total career score, and win percentage tracking.

5. **Global Hall of Fame (Leaderboards)**:
   - Filter rankings by difficulty level or search by player username.
   - Top 3 Podium showcase with gold, silver, and bronze badges.

6. **Player Profile & Detailed History**:
   - Lifetime game logs with step-by-step guess inspection modal.
   - Account settings with username, email, and password updates.

7. **Admin Dashboard**:
   - Overview metrics: Total registered players, games played, victories, overall win rate.
   - Difficulty distribution breakdown.
   - Player and Game management (view & delete entries).

8. **Theme & Audio Settings**:
   - Dark mode / Light mode theme switcher with smooth CSS transitions.
   - Sound FX toggle.

---

## 🏗️ Technology Stack

- **Frontend**: React 19, Vite, Bootstrap 5, Bootstrap Icons, React Router 7, Axios, Canvas Confetti.
- **Backend**: Java 21/25, Spring Boot 3.4.3, Spring Web MVC, Spring Data JPA, Hibernate, Spring Security Crypto (BCrypt), Maven.
- **Database**: MySQL 8.0 (`random_thinking_game`).

---

## 🚀 Getting Started

### 1. Database Setup

Ensure MySQL 8 is running and create the database:
```sql
CREATE DATABASE IF NOT EXISTS random_thinking_game CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Update `backend/src/main/resources/application.properties` with your database credentials if needed:
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/random_thinking_game?useSSL=false&serverTimezone=Asia/Kolkata&allowPublicKeyRetrieval=true&characterEncoding=UTF-8
spring.datasource.username=root
spring.datasource.password=<your-local-mysql-password>
```

---

### 2. Backend Setup (Spring Boot)

Navigate to the `backend` directory and start the server:
```bash
cd backend
mvn spring-boot:run
```
The REST API will be available at `http://localhost:8080`.

---

### 3. Frontend Setup (React.js + Bootstrap 5)

Navigate to the `frontend` directory, install dependencies and start the Vite dev server:
```bash
cd frontend
npm install
npm run dev
```
The application will be accessible in your browser at `http://localhost:5173`.

---

## 🔑 Default Demo Credentials (LOCAL DEVELOPMENT ONLY)

> **Warning:** These demo accounts are seeded **only in local development** (`!prod`). Never use demo credentials in production.

| Role | Username | Email | Password |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin` | `admin@randomthinkinggame.com` | `admin123` |
| **Player** | `NumberMaster` | `player1@example.com` | `password123` |

You can also register any new account directly via the **Register** page!

---

## 📡 REST API Endpoints

### Authentication
- `POST /api/auth/register` — Register new player
- `POST /api/auth/login` — Authenticate user
- `POST /api/auth/logout` — End user session

### Game Management
- `POST /api/games/start` — Start a new game session
- `POST /api/games/{gameId}/guess` — Submit number guess
- `GET /api/games/{gameId}` — Retrieve game details (secret number hidden)
- `POST /api/games/{gameId}/restart` — Restart game with same difficulty
- `GET /api/games/player/{playerId}` — Retrieve player game logs
- `GET /api/games/{gameId}/result` — Retrieve game completion results

### Leaderboard
- `GET /api/leaderboard?difficulty={EASY|MEDIUM|HARD|EXPERT}&limit={50}` — Get filtered leaderboard
- `GET /api/leaderboard/top` — Get top 10 players

### Player Profile
- `GET /api/players/{id}` — Get player career profile & metrics
- `PUT /api/players/{id}` — Update player credentials

### Admin
- `GET /api/admin/dashboard` — System statistics & activity breakdown
- `GET /api/admin/players` — List all players
- `GET /api/admin/games` — List all game records
- `DELETE /api/admin/players/{id}` — Delete player record
- `DELETE /api/admin/games/{id}` — Delete game record
