# `:vgls:common:network:api`

> The VGLS and vgm-metadata service contracts, their wire models, the Ktor offline fail-fast plugin
> and the Android startup network-status wrapper shared by the app graphs.

## Contents

- `VglsApi`: the VGLS digest endpoints (`getDigest`, `getLastUpdateTime`).
- `VgmMetadataApi`: the vgm-metadata catalog mappings, with `CatalogResult` and
  `DisabledVgmMetadataApi` when no server is configured.
- `SheetDownloadApi`: the raw Sheet download response (`downloadFile`).
- `offlineFailFastPlugin`: the Ktor client plugin that rejects a request with
  `NetworkUnavailableException` when the network status does not allow API requests.
- `StartupOptimisticNetworkStatusProvider`: wraps a platform `NetworkStatusProvider` whose status can
  be briefly `OFFLINE` at startup. If the delegate starts `OFFLINE`, it reports optimistic `ONLINE`
  for a grace period, then mirrors the delegate (including every later transition). While that
  grace reports `ONLINE` for a really offline device, requests are attempted and can fail with I/O
  errors; a Sheet retention background update that fails then keeps its normal bounded failure
  backoff, after which the app reads `OFFLINE` and background updates wait again.
- `model`: serializable payloads for the API responses.

## Module facts

- **Plugins:** `sage.kmp` + `kotlin.serialization`; **Targets:** Android + JVM; **Source sets:**
  `commonMain` only.
- **Dependencies:** Ktor client core is `api` because the API interfaces expose its types; the
  Ktor content-negotiation/JSON plugins, kotlinx-serialization-json and coroutines core are
  implementation details. SAGE's `:common:connectivity` is `api` because `NetworkStatusProvider`
  and `StartupOptimisticNetworkStatusProvider` expose its `NetworkStatus` types. The production
  implementations live in `:vgls:common:network:real`.

## Tests

None of its own: `StartupOptimisticNetworkStatusProviderTest` lives in `:apps:jvm`, and the app
graphs and `offlineFailFastPlugin` are exercised by the repository, downloader and UI spec tests.
