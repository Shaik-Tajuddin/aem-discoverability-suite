# WKND `/content/wknd/us/en` — Markdown servlet regression

Date: 2026-12-01  
Source tree: `/content/wknd/us/en` (33 `cq:Page` nodes)  
Method: harvest authored tokens (title/text/teaser/CF/image) → fetch `{path}.md` → substring match  

## Summary

| Verdict | Count | Notes |
|---|---:|---|
| **PASS** | 29 | Content tokens present in `.md` |
| **SKIP_DISABLED** | 4 | `/errors` (+ 404/500/sign-in) left opted out |
| **FAIL** | 0 | — |

Markdown was **enabled** on 29 non-error pages for this run (`discoverabilityMarkdownEnabled=true`). Only `about-us` and `faqs` had it beforehand.

## Fixes applied during this regression

1. **Teaser** — read `jcr:description`; honor `titleFromPage` / `descriptionFromPage` via first action `link` / `linkURL`.
2. **Content Fragment** — honor `elementNames` (tab panels); emit adventure fields (`itinerary`, `gearList`, `activity`, …); preserve HTML paragraph breaks (`richTextToMarkdown`).
3. **Title** — empty Title component inherits page title → `# About Us` in body.
4. **Tabs** — horizontal nested ASCII (equal-height columns); panel bodies once inside the diagram (no walk re-extract); CF from DAM `elementNames`; images as `![][imageN]`; border width / no `pre-wrap` wrap (~≤120 cols).
5. **Carousel** — slide outline with `![][imageN]` for image slides; teaser bodies still walked; image slides not duplicated.

## Coverage by area

| Area | Pages | Result |
|---|---|---|
| Home `/en` | 1 | PASS — carousel/teaser titles + image refs |
| About Us | 1 | PASS — titles, text, 7 XF contributors + images |
| Adventures index | 1 | PASS |
| Adventure details | 16 | PASS — CF description/itinerary/gear + metadata + images; tabs on mont-blanc |
| FAQs | 1 | PASS — accordion panels |
| Magazine index + articles | 8 | PASS — article body, images, XF bylines |
| Members-only | 3 | PASS |
| Errors | 4 | SKIP (not enabled) |

## Spot-checks

| URL | Expect |
|---|---|
| `/content/wknd/us/en.md` | Carousel outline; teaser titles; `![][imageN]` defs |
| `/content/wknd/us/en/about-us.md` | Page title H1; XF contributor images as refs |
| `/content/wknd/us/en/adventures/ski-touring-mont-blanc.md` | `Tabs (3)` horizontal ASCII; Overview / Itinerary (Day 1–5) / What to Bring once each; carousel + tab images as `![][imageN]`; aligned box borders |
| `/content/wknd/us/en/adventures/bali-surf-camp.md` | CF fields + images |
| `/content/wknd/us/en/faqs.md` | Accordion panels |

## Known soft notes

- CF **element** `title` can differ from the page title (e.g. CF `Overnight Colorado Rock Climbing` vs page `Colorado Rock Climbing`). The multi-CF component preview/`text` and the page Title use the page title; that H1 is what appears on the site and in `.md`. Treated as soft-ok when the page title is present.
- XF paths are soft-checked (content inlined; path string may not appear).
- Image `alt` text is optional (refs use `![][imageN]`; tabs may also show `alt: "…"` under the ref).
- Tab CF images are listed under the CF block (not interleaved between Day paragraphs).
- View `.md` in a wide enough viewport so `pre-wrap` does not wrap the Tabs diagram.

## Re-run

```bash
# optional: enable markdown on tree (skip /errors)
# then:
python wknd_md_regression.py
```
