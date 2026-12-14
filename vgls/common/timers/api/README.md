# `:vgls:common:timers:api`

> The app-owned seam for scaling real-time UI timers.

`TimerScale` turns a wall-clock delay in milliseconds (or a `Duration`) into the delay the app
actually waits. Production binds `TimerScale.Identity` (1.0), so behaviour is unchanged. The UI-spec
harness binds a scaled implementation so the same specs can run with compressed timers and expose
timing races a slow CI runner would hit.

## Contents

- `TimerScale`: `scale(millis)` and `scale(duration)`; `TimerScale.Identity` for production,
  `TimerScale.of(factor)` for a scaled instance (a positive delay stays at least 1 ms).
- `LocalTimerScale`: the `CompositionLocal` composables read for timers they own (the Sheet resize
  debounce); defaults to `TimerScale.Identity`.

## Timers routed through it

- The viewer's bars-hide, Turn-button hide, and play-history record delays.
- Search's debounce, history-record delay and debug delay (`SearchTimings` and the debug flow).
- The Sheet's resize debounce.
- The Setlist upkeep's retry delay.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** Compose runtime (for `staticCompositionLocalOf`).
- **Tests:** `TimerScaleTest` pins identity, factor scaling, positive-delay flooring and validation.
