# `:vgls:common:network:api`

> The VGLS and vgm-metadata service contracts, their wire models and the Ktor offline fail-fast
> plugin shared by the app graphs.

## Contents

- `VglsApi`: the VGLS digest endpoints (`getDigest`, `getLastUpdateTime`).
- `VgmMetadataApi`: the vgm-metadata catalog mappings, with `CatalogResult` and
  `DisabledVgmMetadataApi` when no server is configured.
- `SheetDownloadApi`: the raw Sheet download response (`downloadFile`).
- `offlineFailFastPlugin`: the Ktor client plugin that rejects a request with
  `NetworkUnavailableException` when the network status does not allow API requests.
- `model`: serializable payloads for the API responses.

## Module facts

- **Plugins:** `sage.kmp` + `kotlin.serialization`; **Targets:** Android + JVM; **Source sets:**
  `commonMain` only.
- **Dependencies:** Ktor client core is `api` because the API interfaces expose its types; the
  Ktor content-negotiation/JSON plugins, kotlinx-serialization-json and SAGE's
  `:common:connectivity` are implementation details. Because `offlineFailFastPlugin`'s public
  signature takes `NetworkStatusProvider`, any module calling it must declare SAGE's
  `:common:connectivity` itself. The production implementations live in
  `:vgls:common:network:real`, including the startup network-status wrapper
  `StartupOptimisticNetworkStatusProvider`. `offlineFailFastPlugin` remains here.

## Tests

None of its own: the app graphs and `offlineFailFastPlugin` are exercised by the repository,
downloader and UI spec tests.
