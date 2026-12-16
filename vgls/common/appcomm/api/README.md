# `:vgls:common:appcomm:api`

> VGLS's typed application actions and events, extending SAGE's action/event vocabulary.

## Contents

- `VglsAction`: `RefreshDbClicked`, `DbSeeWhatsNewClicked`, `AppSeeWhatsNewClicked`, `PageClicked`,
  `PageZoomedOutMax`, `PageZoomedIn`, all `SageAction`s.
- `VglsEvent`: `RefreshDb`, `SearchYoutubeClicked(query)`, `IgdbLinkClicked`, `WebsiteLinkClicked`,
  `PrivacyLinkClicked`, `OpenUrl(url)`, `RestartApp`, all `SageEvent`s.

Features send these through SAGE's `EventDispatcher`; `NavViewModel` handles them and the persisted
notification action serializer in `:vgls:common:appcomm:real` maps the ones stored in notifications.

## Module facts

- **Plugin:** `sage.kmp`; **Targets:** Android + JVM; **Source set:** `commonMain`.
- **Dependencies:** SAGE's `:common:appcomm` (`api`).
- **Tests:** none in this module; notification action persistence is covered in
  `:vgls:common:notif:api` and the UI specs.
