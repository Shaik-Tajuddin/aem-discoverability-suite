# Enablement, install, upgrade, uninstall (AEM 6.5.17+)

## Install

1. Build: `mvn clean install`
2. Deploy `all` package to Author (and Publish, or replicate):  
   `aem-discoverability-suite.all-*.zip`
3. Confirm OSGi bundle `aem-discoverability-suite.core` is Active.
4. Confirm repoinit created `discoverability-service` (no product access groups in v1).
5. **All features default off** until CA Config enablement under the project.

Dispatcher ZIP (`dispatcher` module) is reference-only — merge snippets; see `dispatcher/snippets/ENABLEMENT.md`.

## Configure (before public traffic)

1. Ensure the site root has `sling:configRef` / `cq:conf` (that path becomes the project root).
2. Configure AEM **Externalizer** publish domains (absolute public URLs come from Externalizer only — never Host, no CA public-domain field).
3. Enable features in their own CA configs (`RobotsConfig` / `SitemapConfig` / `MarkdownConfig` / `LlmsConfig` / optional `JsonLdConfig`). Authoring guides: [`docs/features/`](features/).
4. For Markdown: set CA **Enabled**, include `/apps/discoverability/dialogs/page-properties-tab` on the site page dialog, then set **Markdown Export = Enabled** on each page (see [`docs/features/markdown/README.md`](features/markdown/README.md)).
5. Merge Dispatcher filters/rewrites/invalidate; prefer `/enableTTL`. Scope `.md` allows to the project path.
6. Publish CA Config + sample pages; smoke public routes.

## Upgrade

1. Install newer `all` package over the previous version.
2. Review CHANGELOG for config field additions (defaults remain fail-closed / off).
3. Re-smoke one URL per enabled output; check generation events in Publish logs.

## Uninstall

1. Disable features in CA Config and publish.
2. Uninstall the `all` package (and module packages if installed separately).
3. Remove customer Dispatcher merges for suite routes if no longer needed.
4. Optional: delete leftover CA Config nodes under `/conf/...` for the project.
5. Bundle and servlets should be gone; no suite content is required under `/content` for clean uninstall.

## Coverage target

- JaCoCo report on `core` (`mvn -pl core test` → `core/target/site/jacoco`).
- v1 target: **≥ 40%** line coverage on `core` unit tests; raise over time — do not weaken fail-closed tests to inflate %.

## Error behavior (guide §6)

| Condition | Behavior |
|---|---|
| Unknown project / feature off / page Markdown not enabled | 404 + `Cache-Control: no-store` |
| Invalid / missing public domain | Fail closed (no resolve) |
| Output over byte/time limit | Controlled error (empty → 404); **no truncated success body** |
| Unsupported Markdown component | Skip + diagnostic |
| Invalid JSON-LD node | Omit node; HTML still renders |
| Markdown success (any run mode) | `Cache-Control: public, max-age=` from CA `cacheMaxAgeSeconds` |
| Missing Externalizer publish origin | All suite features fail closed (404) when any feature is on |
| JSON-LD Organization logo / image hosts | Absolute URLs must match Externalizer origin host (CDN hosts need same-origin or future allowlist) |
| Robots path rules containing `:` | Rejected by sanitize (use path-only Allow/Disallow) |
| Discovery `walkFromResource` | Counts every resource toward the 50k visit cap — prefer `cq:Page` roots |
