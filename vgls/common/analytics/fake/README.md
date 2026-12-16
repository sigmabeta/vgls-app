# `:vgls:common:analytics:fake`

> The no-op and recording implementations of `VglsAnalytics`, plus the no-op Metro binding used when
> Firebase is not built in or the benchmark variant is measured.

## Contents

- `NoopVglsAnalytics`: does nothing for every `Analytics` and `VglsAnalytics` call.
- `NoopVglsAnalyticsModule`: a Metro `@ContributesTo(AppScope::class)` binding container that provides
  `NoopVglsAnalytics` as `VglsAnalytics` and as SAGE's `Analytics`.
- `RecordingVglsAnalytics`: records screen views, actions, events, errors, auto-refreshes and the typed
  `CustomEvent`s (game/composer/song/random views and Setlist events) for tests.

The desktop app, Android builds without `google-services.json`, the benchmark variant, the UI-spec
harness and unit tests depend on this module instead of a real analytics backend.

## Module facts

- **Plugins:** `sage.kmp` + `metro`; **Targets:** Android + JVM; **Source sets:** `commonMain`
  (implementations), `jvmSharedMain` (`src/main/java`: the Metro binding container) and `commonTest`.
- **Dependencies:** `:vgls:common:analytics:api` (`api`); SAGE's `:common:di` in `jvmSharedMain`.
- **Tests:** `RecordingVglsAnalyticsTest` pins that every custom call is recorded in order and that
  SAGE's base analytics calls are recorded too.
