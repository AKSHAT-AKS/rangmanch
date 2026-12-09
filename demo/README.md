# Rangmanch — cinematic discovery demo

Live: https://rangmanch-aks.vercel.app

This static frontend is independent of the original Java/Spring Boot application. It includes 26 curated Indian and international films, original CSS cover art, filters for language/genre/mood/runtime, an explainable preference-based ranking algorithm, personal watchlists and viewing statistics, private reviews, collections, JSON export and local browser persistence. TVmaze integration uses its public search and episode endpoints; TVmaze data is attributed and subject to CC BY-SA (https://www.tvmaze.com/api). The TV network/service field is not verified current OTT availability. Films are manually curated; no copyrighted movie posters copied from competitors. No account or shared community database, no streaming, no fake engagement metrics. Reviews stay local. No sensitive information should be entered.

Run `python -m http.server 8765 --directory demo` from repository root. In a separate terminal, install playwright==1.51.0 and Chromium (`python -m playwright install chromium`), then run `python demo/smoke_test.py`. The TV endpoint is mocked in the browser smoke test to make it deterministic. The actual TVmaze API was separately checked. Java CI covers the original Java application, not the static frontend; browser CI is separate.

Design benchmark: Moctale discovery, title pages, tracking and collections. Next milestones: authenticated Spring Boot REST API, per-user database records, public review moderation, licensed movie metadata, reliable region-specific OTT availability, release calendar, and a larger recommendation evaluation set.
