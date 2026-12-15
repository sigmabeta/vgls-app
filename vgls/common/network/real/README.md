# `:vgls:common:network:real`

> The production network implementations backed by Ktor, plus the startup network-status wrapper
> used by the app graphs.

## Contents

- `VglsApiImpl`: Ktor-backed `VglsApi` for the VGLS digest endpoints.
- `VgmMetadataApiImpl`: Ktor-backed `VgmMetadataApi` for the vgm-metadata catalog mappings,
  returning `CatalogResult.NotModified` on a 304 response.
- `SheetDownloadApiImpl`: Ktor-backed `SheetDownloadApi` returning the raw Sheet download response.
- `StartupOptimisticNetworkStatusProvider`: wraps a platform `NetworkStatusProvider` whose status
  can be briefly `OFFLINE` at startup. If the delegate starts `OFFLINE`, it reports optimistic
  `ONLINE` for a grace period (default 1 second), then mirrors the delegate including every later
  transition. If the delegate starts non-offline, or reports anything other than `OFFLINE` during
  the grace, it mirrors that state and every later change at once. While the grace reports `ONLINE`
  for a really offline device, requests are attempted and can fail with I/O errors; a Sheet
  retention background update that fails then keeps its normal bounded failure backoff, after which
  the app reads `OFFLINE` and background updates wait again. The class implements SAGE's
  `NetworkStatusProvider`, and the Android non-benchmark graph binds it as that interface; the
  benchmark variant keeps its fake and the desktop app keeps its own provider.

## Module facts

- **Plugins:** `sage.kmp` + `kotlin.serialization`; **Targets:** Android + JVM; **Source sets:**
  `commonMain` (common platform code: `VgmMetadataApiImpl` and the startup provider),
  `jvmSharedMain` (the `java.*`-using Ktor implementations), and `jvmTest` (the provider test).
- **Dependencies:** `:vgls:common:network:api` (`api`); Ktor client core, content-negotiation and
  kotlinx-serialization-json as implementation details. `commonMain` depends on SAGE's
  `:common:connectivity` and kotlinx coroutines core for `StartupOptimisticNetworkStatusProvider`;
  `jvmSharedMain` inherits those and adds the Ktor content-negotiation/serialization plugins.
- **Used by:** `:apps:android` and `:apps:jvm`, which wire the implementations in their DI graphs.

## Tests

`StartupOptimisticNetworkStatusProviderTest` in `jvmTest` pins the grace period, mirroring of real
`ONLINE`/`OFFLINE` transitions, the timeout-to-subscribe race, non-offline startup states, and
delegating `checkApiAvailability`. Run it with
`:vgls:common:network:real:jvmTest`. The API contracts are otherwise exercised by the repository,
downloader and UI spec tests.
