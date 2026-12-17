# `:features:all:di`

> The aggregator that puts every feature's ViewModel on the app's compile classpath for Metro.

## Contents

There is no code here. The Android convention plugin's `metro` graph only aggregates
`@ContributesIntoMap` ViewModels from a module's **direct** compile classpath, so both app graphs
depend on this module to collect the ViewModels. Its `api` dependencies expose:

- every feature `real` module (home, browse, search, games list/detail, composers list/detail,
  favorites, setlists, menu, offline content/updates, parts, songs list/detail, difficulty list/values,
  tags list/songs/values, updates, viewer);
- `:vgls:android:activity:real`, `:vgls:common:offline:real`, `:vgls:common:nav:api`,
  `:vgls:common:notif:api` and SAGE's list module.

`apps/android`, `apps/jvm` and the screenshot/preview module include it (or the same modules
directly) so the generated ViewModel factories contain every screen.

## Module facts

- **Plugins:** `sage.android` + `sage.di`; **Target:** Android-only library module that is safe to
  depend on from the JVM because all its dependencies are multiplatform; **Source set:** `src/main`
  (empty besides the build file).
- **Dependencies:** `api` on all feature `real` modules and the modules listed above.
- **Tests:** none in this module.
