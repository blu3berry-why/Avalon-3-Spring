# Game-state stream (SSE)

Board decision #39: **SSE for game state, actions stay HTTP.** The stream replaces client
polling of `GET /game/{lobbyCode}`. Every action (`start`, `select`, `vote`, `adventureVote`,
`assassin`, `join`, `leave`) is still a plain HTTP call, and its response is unchanged. Clients
that still poll keep working.

## Endpoint

```
GET /game/{lobbyCode}/stream
Accept: text/event-stream
Authorization: Bearer <jwt>          # validated by the ForwardAuth gateway
```

The gateway injects `Avalon-Header-Logged-In-User-Username`, the same as on every other endpoint.
The client never sets it. Lobby codes are case-insensitive.

| Status | When |
|---|---|
| `200`, `Content-Type: text/event-stream` | stream open |
| `400` | identity header missing (gateway not in front) |
| `404`, empty body | unknown lobby (no stream is opened) |

Note: `openapi.json` lists a `Message` body for the 404. The real response body is empty. The
stream is not meant to go through the kmpgen client. Use an SSE client, e.g. Ktor client SSE.

## Events

### `state`

```
event:state
data:{"started":true,"winner":"NOT_DECIDED","scores":["GOOD","UNDECIDED",...],"currentRound":2,"isAdventure":false,"currentAdventure":1,"king":"alice","failCounter":0,"selectedForAdventure":[],"playersName":["alice","bob",...],"assassinHasGuessed":false,"playerSelectNum":3}

```

- **Payload = the body of `GET /game/{lobbyCode}`** (`Info` in `openapi.json`), as one JSON line.
- Sent **once immediately on connect** (the current state), then **after every
  state-changing action** on that game: start, play again (start on a finished game), team pick,
  team vote, quest vote, assassin guess, join, leave. A rejected action (4xx) sends nothing.
- Each event is a full snapshot, not a diff. Replace your state with it.
- Two quick actions can produce two events that both carry the latest state. This is harmless,
  because the events are idempotent snapshots.

### Per-player views

Each subscriber's events are built for that subscriber (keyed by the identity header), through
the same code path as the GET. One player's view is never sent to another. Today `Info` carries no
role knowledge, so all players in a game receive the same document.

**Your own role and who you see are not in the stream.** Fetch them from
`GET /game/{lobbyCode}/character`:

- once when the game starts (`started` flips to `true`),
- again after play again: a `state` event where `started` is `true`, `currentRound` is `1` and the
  scores are all `UNDECIDED` after a finished game (`winner` was not `NOT_DECIDED`). Roles are
  re-dealt then.

### Heartbeat

```
:heartbeat

```

An SSE comment every 15 s. SSE clients ignore it. It keeps proxies from closing an idle stream
and lets the server detect dead clients. A connection with no bytes for well over 15 s is
dead. Reconnect.

## Lifetime and reconnect

- The server closes a stream after **30 minutes**. It also closes on error, or when the client
  goes away.
- **On any disconnect, reconnect, and treat the first `state` event as the full state.** It is
  sent on every connect. No `id:` / `Last-Event-ID` replay exists, so do not rely on it. Use a
  short backoff (e.g. 1 s, 2 s, 5 s, capped).
- If reconnecting keeps failing, fall back to polling `GET /game/{lobbyCode}`. It is unchanged.
- After an action, the client can wait for the next `state` event instead of re-fetching.

## Server notes

- Subscribers live in memory in one avalon-spring pod (`GameStateStream`). Running more than
  one pod needs a cross-pod broadcast first.
- Spring MVC `SseEmitter`, not WebFlux.
- Proxies must not buffer `text/event-stream`, and their idle timeout must exceed 15 s. The
  Traefik forwardAuth path on k3s has not been checked yet.
