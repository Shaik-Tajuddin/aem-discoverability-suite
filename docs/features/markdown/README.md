# Page Markdown

Renders an eligible page as Markdown via the `.md` extension. Off by default at site and page level.

## Authoring

### Site (CA Config)

1. Open the CA Config Editor for the site context.
2. Edit **Discoverability Markdown**.
3. Set:
   - **Enabled** = true (requires working Externalizer publish domain — otherwise fail-closed 404)
   - Optional: timeout, max output bytes, component depth/count/references, cache max-age (publish/CDN)
4. Save and publish config.

### Page (page properties → **Markdown Export**)

Pages are **opt-in**. Site Markdown alone is not enough.

| Field | Property | Effect |
|---|---|---|
| Markdown Export (Enabled/Disabled) | `discoverabilityMarkdownEnabled` | Required for Markdown output |
| Markdown Override File | `discoverabilityMarkdownDamOverride` | Readable DAM file served **verbatim** instead of generated Markdown (invalid/missing path → 404). Skips YAML, ASCII metadata, and image rewriting |
| Exclude Components | `discoverabilityMarkdownExcludeComponents` | Content-tree style labels `Type: preview` (e.g. `Title: About Us`, preview ≤40 chars). Value is relative path under `jcr:content`; node name and `components/<name>` still match |
| Enable Metadata in Markdown | `discoverabilityMarkdownIncludeMetadata` | On: ASCII Title/Description table after the default YAML front matter. Off: YAML front matter only |
| Preview Markdown | (UI) | Opens `{page}.md` in a new tab — **save first** (shown when export is Enabled) |

Shared eligibility still applies (`discoverabilityExclude`, noindex, redirect, CUG, publish, canonical via Externalizer origin).

#### Include the tab in the site page dialog

Each customer project must include the Discoverability fragment on its **page** component dialog so **Markdown Export** appears in page properties. Use a Resource Merger sibling under `tabs/items` (do not overlay Core’s built-in tabs).

Fragment path: `/apps/discoverability/dialogs/page-properties-tab`.

**WKND reference** — `ui.apps/.../apps/wknd/components/page/_cq_dialog/.content.xml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<jcr:root xmlns:sling="http://sling.apache.org/jcr/sling/1.0" xmlns:jcr="http://www.jcp.org/jcr/1.0"
    xmlns:nt="http://www.jcp.org/jcr/nt/1.0" xmlns:cq="http://www.day.com/jcr/cq/1.0"
    jcr:primaryType="nt:unstructured"
    jcr:title="Page"
    sling:resourceType="cq/gui/components/authoring/dialog">
    <content jcr:primaryType="nt:unstructured">
        <items jcr:primaryType="nt:unstructured">
            <tabs jcr:primaryType="nt:unstructured">
                <items jcr:primaryType="nt:unstructured">
                    <markdown
                        jcr:primaryType="nt:unstructured"
                        jcr:title="Markdown Export"
                        sling:resourceType="granite/ui/components/coral/foundation/include"
                        path="/apps/discoverability/dialogs/page-properties-tab"/>
                </items>
            </tabs>
        </items>
    </content>
</jcr:root>
```

Copy the same `<markdown …/>` node into your project’s `apps/<site>/components/page/_cq_dialog/.content.xml` under `content/items/tabs/items` (adjust `apps/wknd` → your app path). Without this include, the Markdown Export tab will not show in page properties.

### Preview on Author

```
http://localhost:4502/content/<site>/.../<page>.md
```

Example: `/content/wknd/us/en/about-us.md`.

Success responses use `Cache-Control: public, max-age=…` from CA `cacheMaxAgeSeconds` (author and publish). Errors / feature-off stay `no-store`.

### Public URL

Dispatcher short-path rewrite: `/{relative}.md` → `/content/{project}/.../{relative}.md`.  
Reference filters allow `/content/*/*.md` through six path segments; deeper trees (or `/content/<site>.md`) need a project-scoped regex.

## Generated output shape

Auto-generated Markdown (no DAM override) always starts with YAML front matter:

```markdown
---
title: About Us
canonical_url: "https://www.wknd.site/us/en/about-us"
language: en-US
last_updated: 2026-11-30
---
```

- `canonical_url` comes from `CanonicalUrlService` (page `cq:canonicalUrl` override or mapped public URL).
- `language` from the page locale; `last_updated` from page last modified (`yyyy-MM-dd`, UTC).

When **Enable Metadata in Markdown** is on, an ASCII Title/Description table follows the YAML:

```markdown
+-------------------------------------------------------------------------------------------------+
| Metadata                                                                                        |
+--------------------+----------------------------------------------------------------------------+
| Title              | About Us                                                                   |
+--------------------+----------------------------------------------------------------------------+
| Description        | WKND is a collective of outdoors, music, crafts, adventure sports, and     |
|                    | travel enthusiasts that want to share our experiences, connections, and    |
|                    | expertise with the world.                                                  |
+--------------------+----------------------------------------------------------------------------+
```

### Tabs (horizontal ASCII)

**Tabs** emit a **horizontal** nested ASCII diagram (N panels side-by-side). Full panel bodies live **once** inside the columns — the page walk does **not** re-extract tab children (avoids duplicate CF text).

| Behavior | Detail |
|---|---|
| Layout | Equal-height columns; nested boxes for Text / Content Fragment / Image / Teaser |
| Visibility | Tab 1 marked `(visible by default)`; others `(hidden until clicked)` |
| Content Fragment | Loads `elementNames` from the DAM fragment (paragraph breaks preserved). Emphasis markers stripped inside the ASCII cells |
| Images | `![][imageN]` (+ optional `alt: "…"`); defs at page end — never raw `file:` paths inside the diagram |
| Width | Kept ~≤120 columns so browser `pre-wrap` does not wrap lines (wrap shatters borders) |
| Borders | Box title / content / bottom rows share the same width; all tab bottoms align on one row |

```markdown
┌────────────────────────────────────────────────────────────────────────────────────┐
│ Tabs (3)                                                                           │
│ ────────────────────────────────────────────────────────────────────────────────── │
│ ┌─ Tab 1: Overview ──────────┐  ┌─ Tab 2: Itinerary ─────────┐  ┌─ Tab 3: Gear ─┐ │
│ │ (visible by default)       │  │ (hidden until clicked)     │  │ (hidden…)     │ │
│ │ ┌─ Content Fragment ─────┐ │  │ ┌─ Content Fragment ─────┐ │  │ ┌─ Content ─┐ │ │
│ │ │ Overview body…         │ │  │ │ Day 1 … Day 5 …        │ │  │ │ Gear list…│ │ │
│ │ └────────────────────────┘ │  │ └────────────────────────┘ │  │ └───────────┘ │ │
│ │ ┌─ Image ────────────────┐ │  │ ┌─ Image ────────────────┐ │  │               │ │
│ │ │ ![][image0]            │ │  │ │ ![][image1]            │ │  │               │ │
│ │ └────────────────────────┘ │  │ └────────────────────────┘ │  │               │ │
│ └────────────────────────────┘  └────────────────────────────┘  └───────────────┘ │
└────────────────────────────────────────────────────────────────────────────────────┘
```

Spot-check: `/content/wknd/us/en/adventures/ski-touring-mont-blanc.md`.

### Carousel

**Carousel** emits a compact ASCII slide outline. Image slides use `![][imageN]` in the outline (those images are not re-emitted while walking children). Teaser slides still walk for title / description / CTA / image refs.

```markdown
+-------- Carousel ---------+
| WKND Adventures
| San Diego Surf Spots
| ![][image0]
+---------------------------+
```

### Images (page-wide)

```markdown
![][image0]

…

[image0]: https://www.wknd.site/content/dam/wknd-shared/en/contributors/alex-iby-343837.jpg
```

- Image components and Teaser `fileReference` emit `![][imageN]`.
- Any leftover inline `![](https://…)` is rewritten to the same form.
- Same URL reuses the same id; definitions are listed at the **end** of the page.
- Experience Fragment nested images go through the same extractors.

### Other components

| Component | Behavior |
|---|---|
| Title | Heading; empty Title falls back to page title |
| Text | Rich text → Markdown paragraphs |
| Teaser | `jcr:description` / page-linked title; image ref; CTA link |
| Content Fragment | Honors `elementNames`; adventure fields (`description`, `itinerary`, `gearList`, …); HTML paragraph breaks preserved outside ASCII tabs |
| Experience Fragment | Walks variation; nested Tabs own their diagram (no child re-walk) |

DAM override pages return the asset bytes as-is (no YAML / ASCII table / image rewrite).

## Notes

- **Breaking:** pages that previously rendered with only site Markdown enabled must set **Markdown Export = Enabled**.
- Unsupported components are skipped (not fatal).
- Over size/time limit → **404** (no truncated body).
- Feature off / page not opted in / ineligible / missing Externalizer origin / bad DAM override → **404** `no-store`.
- Code: `core/.../geo/markdown/` (`AsciiTabsDiagram`, `TabsExtractor`, `CarouselExtractor`, …).
- WKND tree regression: [`wknd-us-en-regression.md`](wknd-us-en-regression.md).
