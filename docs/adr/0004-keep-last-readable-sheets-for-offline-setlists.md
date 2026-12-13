# Keep the last readable Sheets for offline Setlists

A musician who downloads a **Setlist** for a performance should not lose readable **Sheets** just
because the catalog changed. Today, catalog refresh and the offline downloader can delete cached
PDFs before their replacements are ready. For Songs kept offline by a Setlist, retain the last
readable version of each Sheet until its replacement is available and readable. A failed or
cancelled replacement must leave the previous version usable.

## Considered options

- **Use the existing delete-before-download policy.** Simpler, but a refresh or interrupted
  download can make a previously prepared Setlist unreadable offline.
- **Keep a separate copy per Setlist.** Isolates Setlist upkeep from the shared store, but wastes
  storage and repeats downloads when Setlists overlap. Instead, share the PDFs and track which
  Setlists need them independently of ordinary Offline marks.

## Consequences

- Reuse the existing offline logic for all available parts and alternates. Maintain the current
  membership while the app is open and online. Repeated Songs and overlapping Setlists share the
  same files. Stopping upkeep or deleting a Setlist ends its request to keep those files, without
  deleting the files or affecting any other request.
- Readiness reflects readable files, not just a download request. If every entry is resolved and
  readable offline but a newer version is pending, report **Available offline · update pending**.
  An **Unknown Song** blocks readiness even if an old file still exists.
- A retained Sheet must remain readable with its own pagination even if the new catalog version
  changes the filename or Page count.
