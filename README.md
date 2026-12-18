# SunShare

SunShare is a full-stack clean-energy community platform built with Spring Boot and React. It supports role-based accounts, solar installations, shared community readings, reading review workflows, solar forecasts, carbon estimates, demonstration analytics, and virtual live-meter monitoring.

## Technology

- Backend: Java 17, Spring Boot 4.2, Spring Security, Spring Data JPA
- Database: MySQL
- Frontend: React 18, Vite 6
- UI and charts: Lucide React and Recharts
- Build tools: Maven Wrapper and npm

## Features

- Public registration for `PROSUMER` accounts
- Member and coordinator account creation
- Profile updates and password changes
- Solar installation and participant management
- Energy-reading submission, review, approval, and rejection
- Role-specific dashboards and community reports
- Open-Meteo-based solar forecasts and weather estimates
- Carbon-impact estimates
- Synthetic CSV-based demonstration analytics
- Simulated live energy monitoring

## Live monitoring

**Live Energy Monitoring** is explicitly a virtual smart-meter simulation. It uses weather-based software estimates and does not submit or approve physical `EnergyReading` records.

- Current values refresh approximately every two seconds.
- Snapshot history is stored separately in `virtual_meter_snapshots`.
- Coordinators receive installation-wide aggregate readings.
- Prosumer and Member access is restricted to installations they own or participate in.

## Prerequisites

- Java 17 or newer
- Maven Wrapper included in the repository
- Node.js and npm
- A running MySQL server

## Database configuration

Create a MySQL database and configure it with environment variables or `src/main/resources/application.properties`.

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/sunshare_db
spring.datasource.username=YOUR_MYSQL_USERNAME
spring.datasource.password=YOUR_MYSQL_PASSWORD
spring.jpa.hibernate.ddl-auto=update
```

Do not commit real database credentials.

## Run the application

Start the backend from the project root:

```powershell
.\mvnw.cmd spring-boot:run
```

The backend runs at `http://127.0.0.1:8080` by default.

In another terminal, start the frontend:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://127.0.0.1:5173`.

## Frontend API configuration

The frontend uses `http://127.0.0.1:8080/api` by default. To use another backend URL:

```powershell
$env:VITE_API_URL = "http://127.0.0.1:8081/api"
npm run dev
```

If port 8080 is occupied, start the backend on another port:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
```

## Accounts and roles

The sign-in page supports all roles:

- `PROSUMER`: public registration, installations, submitted readings, devices, and personal forecasts
- `MEMBER`: shared installations and member analytics
- `COORDINATOR`: reading review, community reports, emissions configuration, notifications, and system monitoring

Accounts can be created and managed from the application's Profile and accounts area according to role permissions.

## Demonstration analytics

Demonstration analytics are synthetic and loaded from CSV resources in `src/main/resources/data/`. These values are separate from database energy readings.

Private participant demo readings are disabled by default. If explicitly enabled, configure verified database-user-to-synthetic-user mappings:

```powershell
$env:SUNSHARE_DEMO_PRIVATE_USER_MAPPINGS = "1=USR-001"
.\mvnw.cmd spring-boot:run
```

Only use mappings that correspond to verified application accounts.

## Virtual meter configuration

The following environment variables configure virtual-meter behavior:

| Variable | Default |
|---|---:|
| `SUNSHARE_VIRTUAL_METER_UPDATE_INTERVAL_MS` | `5000` |
| `SUNSHARE_VIRTUAL_METER_SNAPSHOT_INTERVAL_MS` | `300000` |
| `SUNSHARE_VIRTUAL_METER_WEATHER_CACHE_TTL_MS` | `300000` |
| `SUNSHARE_VIRTUAL_METER_FALLBACK_CACHE_TTL_MS` | `60000` |
| `SUNSHARE_DEMO_PRIVATE_USER_MAPPINGS` | empty |

## Virtual meter API

- `GET /api/virtual-meter/my-installations`
- `GET /api/virtual-meter/installation/{id}/current`
- `GET /api/virtual-meter/installation/{id}/history?hours=24`
- `GET /api/virtual-meter/installation/{id}/daily-summary?date=YYYY-MM-DD`
- `GET /api/virtual-meter/installation/{id}/monthly-summary?year=YYYY&month=MM`
- `GET /api/virtual-meter/coordinator/summary`

## Tests

Run the backend test suite:

```powershell
.\mvnw.cmd test
```

Build the frontend:

```powershell
cd frontend
npm run build
```

## Project structure

```text
src/main/java/com/sample/sunshare/  Backend application code
src/main/resources/                 Configuration and demonstration data
frontend/src/                       React application
frontend/src/pages/                 Role-specific pages
frontend/src/components/            Reusable frontend components
src/test/java/com/sample/sunshare/  Backend tests
```
