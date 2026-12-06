# Backlog

Standing decisions, known bugs and deferred work. Format: `- [area] file: what, and the suggested fix`.
Paths are relative to `app/src/main/java/com/weberbox/pifire/`. Verify an entry against the code
before acting on it, and delete it once it's done.

## Decisions
- (2026-10-22) `BaseViewModel` keeps Compose `State` for `viewState` (same as the reference
  project), not `StateFlow`.
- (2026-10-22) "The reference project" is a separate app whose patterns we copy; its location is
  in `CLAUDE.local.md` (not committed).
- (2026-10-22) Settings stays one feature with `screen/<group>/` sub-folders.
- (2026-10-25) The default pellet profile in `PelletsData` ("Generic", "Alder", "Generic Alder")
  mirrors PiFire's built-in profile and is replaced by server data, so it stays untranslated. The
  recipe print HTML `<title>` isn't shown (the print job uses the file name).
- (2026-10-25) `HomeScreen` is the app shell around the pager, so its layout stays inline; pager
  pages and the setup steps have no Scaffold of their own.
- (2026-10-25) Repos share `core/repo/ServerDataSync` (fetch/cache/listen) and
  `core/network/httpRequest` (HTTP errors). `SettingsRepoImpl` keeps one forwarding method per
  server setting: ViewModels may only call repos, and each is a one-line `transformResult(...)`.
- (2026-10-25) `PickerWheel` reads the scroll offset only in layout (row height) and draw (text
  scale, color): text is drawn at the selected size and scaled down.
- (2026-10-25) No foreground service for local alerts: cooks run 12-16 hours, so it would be
  killed (Android 15 caps `dataSync` at 6 h/day) and an open socket drains the battery. Local
  alerts arrive only while the app is open; missed ones are shown from the events list on open.
  Users who need alerts with no internet keep PiFire's other notifiers (Apprise).
- (2026-10-25) The restructure is done (steps 1-8, see git history). Exceptions to the layout
  rules are listed with reasons in `ArchitectureTest`.

## Open
- [ui] Messages over sheets and dialogs (`OverlayMessageHost` in `BottomSheet`, `EventAlertDialog`
  and the required-update dialog): verify on a device that a message raised with a sheet or
  dialog open shows above it, and moves back to the screen when the sheet closes. A new dialog or
  sheet built outside those components needs its own `OverlayMessageHost`.
- [ui] `core/ui/components/PickerWheel`: verify the scaled-text look on a device.
- [push] FCM deprecated `getToken`/`onNewToken` (firebase-messaging 25.1.0, June 2026) in favor of
  Firebase Installation ID registration (`register()`, `onRegistered`, opt-in manifest flag; the
  token APIs throw once it's on). The token APIs still work. Moving means the relay sends to an
  `fid` target instead of `token`, and registration stores the FID: plan it as an app + relay
  change, with relay support first so older apps keep working.
- [push] Relay push on v2 servers works end to end (2026-10-25: a real low pellet alert from
  the dev PiFire reached the phone). Still to check: sound per channel, token refresh. Not done:
  a phone-wide "turn off app push" that calls `DELETE /v1/register` (not in `RelayApi` yet);
  per-grill removal is the App Push screen. Registration stays lazy so installs that never use
  relay push cost no KV write. App push is opted into per server (setup page or the App Push
  screen's "Alerts on This Phone" switch, stored in `PushRegistration.serverChoices`); servers
  without a choice follow the old OneSignal consent. Declining removes this phone from that
  server only and never turns off the server-wide `mobile_push` switch, which other phones use.
- [release] `push_remote_config.py` holds back a raised `minVersionCode` while app versions before
  3.4.4 (which block before Play offers the update) are still unblocked. Once the published
  `minVersionCode` is at least 3040400 the guard no longer triggers; then remove it,
  `PLAY_AWARE_VERSION_CODE` and the `--allow-min-raise` path (and `remote-config.yml` if unused).
- [build] Kotlin stays on 2.4.x: Hilt 2.61's `hiltJavaCompile` fails on Kotlin 2.5.0 class
  metadata ("maximum supported version is 2.4.0"). Move to 2.5 once a Dagger release supports it.

## v2 API and push plan (PiFire + app)
Replaces OneSignal v1 push (details in `docs/PUSH.md`) and the Socket.IO transport. PiFire is
built in full on a fork branch and submitted as one PR; only this app uses `socket_io.py`.
- Contract: `docs/V2_API.md` (2026-10-25: same actions and payloads as Socket.IO over HTTP + SSE,
  so the app swaps transport and repos stay unchanged).
- PiFire side: a new self-contained blueprint (`blueprints/mobile/v2/`, mounted at `/mobile/v2`)
  with HTTP endpoints + one SSE stream (snapshot on connect, then changes, plus alert events),
  an `{ok, code, data}` envelope with error codes, a `hello` endpoint (api version +
  capabilities), origin checks, and its own store for push keys (never in the settings payload).
  Outside the blueprint: register it in `app.py` and one call from the notification dispatch
  path. Keep `gunicorn -k eventlet -w 1` (SSE needs it; installs may not get a new
  `webapp.conf`). The existing `/api` stays untouched. Keep the OneSignal provider until v1 EOL.
- App side: v2 `*ApiImpl`s (Retrofit + OkHttp SSE) behind a `hello` probe (404 -> Socket.IO)
  and a Remote Config switch in `feature_support_config` (off until the PiFire PR merges);
  repos/ViewModels unchanged. New push via the relay (structured alert data, text built from
  string resources, `alert_id` dedupe); OneSignal kept for Socket.IO servers. Check the server
  version over HTTP on every connect, not via the socket: old apps read it from `get_app_data`
  and fall back to the cached version, so they never see an unsupported-server prompt on a
  socket-less server.
- Relay (Cloudflare Worker): in `relay/` (TypeScript), 1.0.0 deployed 2026-10-25; FCM auth
  checked live, first push delivered to a device. It's the app's own backend (sends through the app's Firebase project, payload is
  a contract with this app), not something we package for others to host.
  - Versioning is for our own tracking: `RELAY_VERSION` bumped on deploy and returned by
    `/v1/health`, plus a `Relay` section in commit messages. No tags or GitHub releases (keeps it
    clear of the app's release flow). Deploy by hand with `npm run deploy`; a workflow filtered to
    `relay/**` only if that gets tedious.
  - App reads the relay URL from `local.properties` as `BuildConfig.*`, with an empty fallback in
    `local.defaults.properties` (empty turns relay push off), so our deployment's URL stays out of
    the repo. Self-builders need their own Firebase project, `google-services.json`, relay deploy
    and URL; `relay/README.md` covers the relay part.
- Order:
  1. ~~Relay live.~~ Done 2026-10-25.
  2. App release, tested against the fork branch, v2 switched off.
  3. `app_update_config` entry for that release as FLEXIBLE.
  4. Once the rollout and Sentry look clean, force it (reaches every 3.x app, independent of the
     server): IMMEDIATE on that release's entry in the frozen v1 `app_update_config` (apps before
     3.4.2), and `minVersionCode` in `app_update_config_v2`.
  5. PiFire PR.
  6. After merge: v2 on in Remote Config, and `maxServerInfo` set to the last Socket.IO PiFire on
     the v1 `server_support_config` entries for apps before 3.4.0. Apps reading
     `server_support_config_v2` (3.4.2+) all speak v2, so its rules need no cap.
- Open:
  - Check the version distribution (Play Console) before forcing.
  - Word the forced-update message so 3.0.0-3.3.1 Play users (in-app update crash, fixed in
    3030200) know to update from the Play Store.
  - Remove `socket_io.py` in the PR only if the forced update has been live a few weeks;
    otherwise keep it one more PiFire release.
  - Fork / modified-install detection: forks and locally edited servers cause errors we don't
    support, and their version strings usually match upstream. PiFire already reads the git
    remote (`updater.get_remote_url()`), but shows it only on the HTML `/update` page; no socket
    or API call returns it. Add to `hello`: `remote` as `owner/repo` derived on the server (a raw
    origin URL can hold a token; never send or log it), `branch` (so upstream dev branches aren't
    flagged), and a local-changes flag (`git status --porcelain` non-empty or commits ahead of
    origin, which catches an upstream clone edited on the Pi). App side: compare to
    `nebhead/PiFire`, tag Sentry events (known-upstream true/false) and filter or drop the rest,
    and show an "unrecognized server build, unsupported" notice without blocking. Missing fields
    (older servers) mean unknown, not fork. Not proof (origin can be set to upstream), just a
    signal.
- Upstream, separate from the PR: the web UI's recipe delete (`blueprints/recipes/routes.py`)
  passes the client's file name to `os.system(f'rm ...')` (shell injection from anything on the
  LAN). The PR fixes the mobile copy only (`_recipe_path` in `app_data.py`).
- Upstream (fold into the PR): Socket.IO uses `cors_allowed_origins="*"` with no auth, so any web
  page can call `post_app_data` (reboot, shutdown, factory reset); `settings_data` returns
  notifier credentials; a second client gets no snapshot on connect; `app.py` creates
  `SocketIO(app)` twice. Removing the socket fixes the first and third.
