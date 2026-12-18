# SunShare frontend

## Run locally

Start the Spring Boot backend from the workspace root:

```powershell
.\mvnw.cmd spring-boot:run
```

In another terminal:

```powershell
Set-Location .\frontend
npm install
npm run dev
```

Open `http://localhost:5173`. The frontend uses `http://localhost:8080/api` by default.

If port 8080 is already occupied, start the backend in a terminal from the workspace root on port 8081:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
```

Then set the API URL in the terminal that runs Vite:

```powershell
Set-Location .\frontend
$env:VITE_API_URL = "http://localhost:8081/api"
npm run dev
```

The common sign-in page serves all roles. Public registration creates a
PROSUMER account. A signed-in MEMBER can create another MEMBER account, and a
COORDINATOR can create another COORDINATOR account, from **Profile & accounts**.
That page also lets a user update their name/email and change their password
after confirming their current password. The role itself cannot be changed
there.

The Prosumer Overview displays estimated daily production for the next seven
days, combined across installations owned by the signed-in user. Estimates use
Open-Meteo radiation, installation capacity, and a 0.75 system performance
ratio. If live weather data cannot be retrieved or the location is not
recognized, the backend supplies a clearly separated typical-weather estimate
instead of showing a forecast error.

## Group installations and demonstration analytics

The Group installations section uses the existing database installation and
`installation_members` relationship. Owners can search for registered users, add participants to shared
installations, stage participant additions/removals, and save those membership
changes explicitly. Owners can delete installations that
have no dependent readings; existing reading history is preserved. Members can
browse all shared installations and see aggregate approved totals and participant
names. Individual readings and reading history remain limited to the
authenticated record owner; backend authorization enforces this separation.

Group analytics is a separate, clearly labeled synthetic demonstration view.
It reads the CSV resources under `src/main/resources/data/` and does not combine
those values with database readings. Aggregate approved totals only include
APPROVED rows; pending counts and summaries remain separate from approved
production/consumption charts. Synthetic analytics are available to Members;
Energy Activity defaults to the demo source for Members, the signed-in user's
live readings for Prosumers, and approved community totals for Coordinators.
Prosumer accounts cannot access community-wide or synthetic analytics APIs.
Prosumer solar outlook shows only production estimates, while Member dashboards
can view historical CSV weather/solar trends.

Coordinator navigation focuses on reading review and community date-range
reports; it does not include group-installation management, notifications,
solar forecasts, or carbon-impact panels.

Carbon estimates use the configured regional emission factor when available;
otherwise the backend uses its approximate default of 0.82 kg CO₂/kWh.

The private participant CSV identities do not have a supplied mapping to
database user IDs. As a privacy safeguard, participant-private demo readings
are disabled by default. Once a trusted mapping has been verified, configure
the backend environment variable `SUNSHARE_DEMO_PRIVATE_USER_MAPPINGS` as
comma-separated `databaseUserId=USR-###` entries before starting Spring Boot.
For example, `1=USR-001` illustrates the format only; do not use it unless it
matches a verified account. The backend also checks the synthetic installation
metadata membership before returning a mapped user's private rows. The
`/api/demo-analytics/installations/{installationId}/me` endpoint derives the
requested participant from the authenticated JWT and accepts no user ID from
the frontend.

## Live Energy Monitoring

The **Live Energy Monitoring** workspace is a virtual smart meter and is
explicitly labelled **SIMULATED DATA**. It does not create or approve
`EnergyReading` records. Current values refresh every two seconds; installation
history is saved separately in `virtual_meter_snapshots` at five-minute
intervals. The snapshot table is added by Hibernate schema update without
changing existing readings.

Meter access is installation-scoped: Prosumer and Member accounts can read
installations they own or participate in, while Coordinators receive
installation-wide aggregate monitoring. The current response exposes
`myConsumption*` values only for the authenticated owner/participant. Snapshot
history and coordinator responses contain aggregate values only; no
participant-specific device details are returned. The existing model associates
devices with users rather than installations, so each installation aggregate is
calculated from the owner and participants of that installation. Consumption
includes a small user-specific household base load and time-of-day activity
profile, so current demand remains visible even when no device is scheduled to
run; registered devices add their estimated usage on top. The current load has
a small simulated fluctuation between samples. If a participant has no
registered devices, the user-specific fallback demo profile is labelled.

Open-Meteo current conditions and daily radiation drive weather-based
simulations. Weather is cached for five minutes per location. If the service is
unavailable, the meter uses a labelled fallback model. Solar production remains
zero outside daylight hours; daytime output includes a small simulated
short-term fluctuation. Power, energy, voltage, current, and power factor are
estimates; battery state is omitted because the current Installation model has
no battery configuration. No physical meter or ESP32 integration is claimed.

The API is under `/api/virtual-meter`:

- `GET /my-installations`
- `GET /installation/{id}/current`
- `GET /installation/{id}/history?hours=24` (1–168 hours)
- `GET /installation/{id}/daily-summary?date=YYYY-MM-DD`
- `GET /installation/{id}/monthly-summary?year=YYYY&month=MM`
- `GET /coordinator/summary` (Coordinator only)

The refresh and snapshot periods can be configured with
`SUNSHARE_VIRTUAL_METER_UPDATE_INTERVAL_MS` and
`SUNSHARE_VIRTUAL_METER_SNAPSHOT_INTERVAL_MS`. Weather cache periods can be
configured with `SUNSHARE_VIRTUAL_METER_WEATHER_CACHE_TTL_MS` and
`SUNSHARE_VIRTUAL_METER_FALLBACK_CACHE_TTL_MS`.
