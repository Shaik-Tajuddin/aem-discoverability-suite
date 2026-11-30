# WKND `/content/wknd/us/en` — Markdown servlet regression

Date: 2026-12-01 (re-run after develop remediation)  
Source tree: `/content/wknd/us/en` (33 `cq:Page` nodes)  
Method: harvest authored tokens (title/text/teaser/CF/image) → fetch `{path}.md` → substring match  
Bundle: `aem-discoverability-suite.core` Active `1.0.0.SNAPSHOT` on author `:4502`

## Summary

| Verdict | Count | Notes |
|---|---:|---|
| **PASS** | 29 | Content tokens present in `.md` |
| **SKIP_DISABLED** | 4 | `/errors` (+ 404/500/sign-in) left opted out |
| **FAIL** | 0 | — |

Markdown Export enabled on 29 non-error pages (`discoverabilityMarkdownEnabled=true`).

## Fixes applied during this re-run

1. **Carousel titled image slides** — panel title + `![][imageN]` (fileReference on the panel was previously dropped when `cq:panelTitle` was set).
2. Cleared leftover page excludes on `ski-touring-mont-blanc` (had excluded Share title / metadata CF / sharing from an earlier dialog test).
3. Harvester soft-match for rich-text bold/`nbsp`/`@` spacing and IPA lead tokens (false FAIL on faqs / magazine / western-australia).

## Coverage by area

| Area | Pages | Result |
|---|---|---|
| Home `/en` | 1 | PASS — carousel/teaser titles + image refs |
| About Us | 1 | PASS — titles, text, XF contributors + images |
| Adventures index | 1 | PASS |
| Adventure details | 16 | PASS — CF fields + tabs/carousel; mont-blanc Share + metadata restored |
| FAQs | 1 | PASS — accordion panels |
| Magazine index + articles | 8 | PASS |
| Members-only | 3 | PASS |
| Errors | 4 | SKIP (not enabled) |

## Spot-checks

| URL | Expect |
|---|---|
| `/content/wknd/us/en.md` | Carousel outline; teaser titles; `![][imageN]` defs |
| `/content/wknd/us/en/about-us.md` | Page title H1; XF contributor images as refs |
| `/content/wknd/us/en/adventures/ski-touring-mont-blanc.md` | `Tabs (3)` ASCII; Share this Adventure; carousel + tab images |
| `/content/wknd/us/en/adventures/napa-wine-tasting.md` | Titled carousel slides include image refs (`adobestock-280313729` / `239751461`) |
| `/content/wknd/us/en/adventures/bali-surf-camp.md` | CF fields + images |
| `/content/wknd/us/en/faqs.md` | Accordion panels |

## Known soft notes

- CF **element** `title` can differ from the page title; soft-ok when page title is present.
- XF paths are soft-checked (content inlined; path string may not appear).
- Image `alt` text is optional.
- Rich-text bold / IPA / contact-line spacing may soft-match on lead words.
- View `.md` in a wide enough viewport so `pre-wrap` does not wrap the Tabs diagram.

## Re-run

```bash
# deploy core bundle to author, then:
python wknd_md_regression.py
```

Script lives outside the repo for now (`%TEMP%\wknd_md_regression.py`); JSON report: `%TEMP%\wknd_md_regression.json`.
