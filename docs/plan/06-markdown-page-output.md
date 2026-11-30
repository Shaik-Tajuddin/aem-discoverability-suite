# Markdown Page Output

**Feature area:** GEO / content representation  
**Audience:** Content authors, content architects, AEM developers  
**Generation:** On-demand, Publish-side  
**Status:** Phase 6 implemented (2026-11-27) — see `tasks/plan.md` / CHANGELOG

## 1. Purpose

The Markdown output provides a clean, text-oriented representation of an eligible AEM page. It is generated from explicitly supported AEM components using the selected Component Extractor SPI.

The feature does not dump JCR properties or attempt to serialize every component. It converts approved content structures to readable Markdown.

The exact endpoint mapping is not yet fixed. An illustrative route is a `.md` representation of a public page, such as `/about-us.md`. The implementation design must decide the mapping without creating collisions with existing routes.

## 2. Architecture

```text
Request for page Markdown
        |
Resolve project and page
        |
Shared eligibility check
        |
Discover page component resources
        |
For each component:
  choose registered extractor
  extract supported fields
  resolve references safely
        |
Markdown renderer
        |
Apply depth/node/reference/output limits
        |
text/markdown response + cache headers
```

### 2.1 Component Extractor SPI

Each extractor should conceptually provide:

- A method to declare whether it supports a component resource type.
- A deterministic selection priority or unique matching rule.
- An extraction method receiving the component and Markdown context.
- A Markdown result or a safe skip result.
- Diagnostics for unsupported or malformed content.

Selection must be deterministic. Ambiguous extractors must not be selected unpredictably.

### 2.2 Initial built-in extractor candidates

- Title
- Text
- Image
- List
- Teaser
- Accordion
- Table
- Content Fragment
- Experience Fragment

The exact AEM resource types and component property mappings must be confirmed against the target site's component library.

## 3. Author guide: prepare a page for Markdown

Authors do not manually maintain the generated `.md` output. Site CA Markdown must be enabled with a public domain, and each page must set **Markdown Export = Enabled** (see [`docs/features/markdown/README.md`](../features/markdown/README.md)).

1. Build the page using supported, semantic components.
2. Use one clear main page title and meaningful subheadings.
3. Use Text components for explanatory content rather than embedding important text in images.
4. Use descriptive link text that makes sense outside its visual context.
5. Add meaningful image alternative text where authors still maintain it in AEM (generated Markdown uses reference-style images without inline alt).
6. Use List and Table components for genuinely structured information.
7. Keep accordions and tabs understandable when read in a linear text format.
8. Use Content Fragments/Experience Fragments only when the referenced content is public and intended for reuse.
9. Review page language, canonical URL, and public status.
10. Optionally enable **Enable Metadata in Markdown** for the ASCII Title/Description table.
11. Publish and validate the Markdown response.

### Authoring example

**Preferred component structure**

```text
Page
├── Title: About Us
├── Text: Introductory summary
├── Image: Team photograph (descriptive alt text)
├── Title: Our Mission
├── Text: Mission statement
├── List: Our principles
└── Teaser: Learn more
```

This is easier to represent than a page where critical information is embedded only in decorative layouts or custom scripts.

## 4. Extractor behavior

| Component | Expected Markdown behavior |
|---|---|
| Title | Heading with appropriate level; empty Title falls back to page title |
| Text | Plain text paragraphs (HTML → Markdown with paragraph breaks) |
| Image | Reference-style `![][imageN]`; URL listed at end of page |
| List | Ordered/unordered Markdown list |
| Teaser | Image from `fileReference` (same ref style), heading, summary, `linkURL` CTA |
| Accordion | Heading and body content in readable sequence |
| Table | Markdown table when structure is suitable |
| Content Fragment | Explicitly approved fields / `elementNames` only; paragraph breaks preserved |
| Experience Fragment | Traverse approved child components within depth limits |
| Tabs | Horizontal nested ASCII (equal-height columns); panel bodies once inside the diagram; nested images as `![][imageN]` |
| Carousel | Compact ASCII slide outline; image slides as `![][imageN]`; teaser slide bodies still walked |

Unsupported components should be skipped with diagnostics. The system must never serialize all JCR properties as a fallback.

## 5. Example output

```markdown
---
title: About Us
canonical_url: "https://www.example.com/about-us"
language: en
last_updated: 2026-11-30
---

## Our Mission

Our mission is to make reliable information and services easier to use.

![][image0]

[Contact our team](https://www.example.com/contact)

[image0]: https://www.example.com/content/dam/site/team.jpg
```

See [`docs/features/markdown/README.md`](../features/markdown/README.md) for YAML fields, optional ASCII metadata table, DAM override, and page opt-in.

## 6. Best practices

- Use semantic components with clear content meaning.
- Maintain a logical heading hierarchy.
- Keep important information as text.
- Provide descriptive link text and useful image alt text.
- Avoid empty headings and duplicate page titles.
- Avoid conveying essential meaning only through color, image, or icon.
- Keep tables simple; use a prose/list alternative for complex nested tables.
- Ensure reusable fragments are approved for public output.
- Do not assume that hidden accordion content should be omitted; the final extractor policy must define how authored page content is represented.
- Keep extracted content consistent with what users can access on the page.
- Do not add hidden text solely for machine consumers.

## 7. Limits and security

Proposed bounded controls:

- Maximum traversal depth.
- Maximum component/node count.
- Maximum reference depth.
- Maximum output size.
- Maximum generation time.
- Project-root and anonymous-access checks.

The actual values are to be benchmarked and configured. Broken or inaccessible references are skipped and recorded; internal AEM repository paths must not leak.

## 8. Enablement guide

### Configuration owner

1. Enable Markdown for the project and set **public domain**.
2. Set traversal and output limits.
3. Confirm the approved component extractor set.
4. Include the Markdown Export page-properties tab on the site page dialog.
5. Confirm the public Markdown URL mapping.
6. Publish configuration.
7. Validate output on Publish through Dispatcher/CDN.
8. Review generated output for representative templates before broad enablement.

### Author

Use supported components and follow the author checklist above. Enable **Markdown Export** on each page; optionally enable the ASCII metadata table. DAM override replaces generated output with a DAM file.

## 9. Validation and troubleshooting

- [ ] Response has a Markdown content type.
- [ ] YAML front matter includes `title`, `canonical_url`, `language`, `last_updated`.
- [ ] Images use `![][imageN]` with definitions at the end (not inline `![](url)` or `file:` inside Tabs/Carousel ASCII).
- [ ] Tabs diagram is horizontal, equal-height, and does not duplicate panel CF text below the diagram.
- [ ] Carousel image slides appear as `![][imageN]` in the outline (not duplicated by the walk).
- [ ] Unsupported components are skipped safely.
- [ ] No raw JCR properties or internal paths are present.
- [ ] References are public and within allowed boundaries.
- [ ] Output is within limits.
- [ ] Output matches the published page's visible meaning.

| Symptom | Check |
|---|---|
| Component missing | Extractor registered for the actual resource type? |
| Duplicate content | Nested Experience Fragment traversal/duplicate policy |
| Link points to AEM internal path | CanonicalUrlService / DomainPolicy |
| Markdown 404 | CA enabled + publicDomain, page Markdown Export Enabled, eligibility |
| Images still inline | Bundle with reference-style rewrite deployed? |
| Generation too slow | Component count, references, recursion, output limits |

## 10. References

- [llms.txt website convention proposal](https://llmstxt.org/)
- [Google Search Essentials — helpful content and crawlable links](https://developers.google.com/search/docs/essentials)
