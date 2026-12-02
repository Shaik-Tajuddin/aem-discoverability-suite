# robots.txt

Generates a project-scoped `robots.txt` from CA Config. Off by default.

## Authoring

1. Open the CA Config Editor under your site context (page with `sling:configRef` / `cq:conf` in an ancestor).
2. Edit **Discoverability Robots**.
3. Set:
   - **Enabled** = true
   - Optional: user-agents, allow/disallow rules, manual sitemap URLs, cache max-age
4. Save. Publish the `/conf/...` config for Publish.

Public origin for `Sitemap:` lines comes from AEM **Externalizer** (publish link for the project root). When sitemap is also enabled and no manual sitemap URLs validate, AUTO emits `{origin}/sitemap.xml`. Non-prod crawl policy is operator-owned via Disallow rules (no EnvironmentPolicy).

### Preview on Author

```
http://localhost:4502/content/<site>.robots.txt
```

Example: `/content/wknd.robots.txt` or any page under the context, e.g. `/content/wknd/us/en.robots.txt` (resolved via the page’s CA context).

### Public URL

Dispatcher maps `/robots.txt` → `{projectRoot}.robots.txt` (see `dispatcher` rewrites).

## Example output

```text
User-agent: *
Allow: /
Disallow: /internal/
Sitemap: https://www.example.com/sitemap.xml
```

Minimal default (enabled, no extra rules):

```text
User-agent: *

```

## Notes

- Feature off or missing/invalid Externalizer origin (when any feature is on) → **404** + `Cache-Control: no-store`.
- Success: `text/plain`, configurable `Cache-Control` (default max-age 1200).
- Code: `core/.../seo/robots/`.
