"""AI-assisted Chromium DOM regression; synthetic HTTP responses, not live Spring.
Run: python -m pip install playwright
     python -m playwright install chromium
     python tests/account_browser.py
"""
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread

from playwright.sync_api import sync_playwright, expect


def main():
    static = Path(__file__).resolve().parents[1] / "src/main/resources/static"
    server = ThreadingHTTPServer(("127.0.0.1", 0),
                                 partial(SimpleHTTPRequestHandler, directory=str(static)))
    worker = Thread(target=server.serve_forever, daemon=True)
    worker.start()
    try:
        with sync_playwright() as p:
            browser = p.chromium.launch()
            try:
                page = browser.new_page()
                origin = f"http://127.0.0.1:{server.server_port}"
                state = {"fail": False, "expired": False, "ids": [17]}
                def identity(route):
                    if state["expired"]:
                        route.fulfill(status=401, body="")
                    else:
                        route.fulfill(json={"username": "synthetic"})
                page.route("**/account/me", identity)
                def membership(route):
                    if state["fail"]:
                        route.fulfill(status=503, body="")
                    else:
                        route.fulfill(json=state["ids"])
                page.route("**/account/watchlist", membership)
                page.goto(origin + "/account-preview.html")
                status = page.locator("#status")
                details = page.locator("#details")
                entries = page.locator("#membership li")
                refresh = page.locator("#refresh")
                expect(details).to_be_hidden()
                refresh.click()
                expect(status).to_have_text("Signed in.")
                expect(entries).to_have_text(["17"])
                state["fail"] = True
                refresh.click()
                expect(status).to_contain_text("Session unconfirmed")
                expect(details).to_be_hidden()
                expect(entries).to_have_count(0)
                expect(page.locator("#logout")).to_be_disabled()
                state.update(fail=False, ids=[29])
                refresh.click()
                expect(status).to_have_text("Signed in.")
                expect(entries).to_have_text(["29"])
                expect(page.locator("#logout")).to_be_enabled()
                # Exercise the lifecycle handlers in Chromium without claiming BFCache use.
                page.evaluate("window.dispatchEvent(new PageTransitionEvent('pagehide', {persisted: true}))")
                expect(details).to_be_hidden()
                expect(entries).to_have_count(0)
                expect(refresh).to_be_disabled()
                expect(page.locator("#logout")).to_be_disabled()
                expect(page.locator("#login button")).to_be_disabled()
                state["ids"] = [41]
                page.evaluate("window.dispatchEvent(new PageTransitionEvent('pageshow', {persisted: true}))")
                expect(status).to_have_text("Signed in.")
                expect(entries).to_have_text(["41"])
                expect(refresh).to_be_enabled()
                # Expiration must clear a previously visible authenticated snapshot.
                state["expired"] = True
                refresh.click()
                expect(status).to_have_text("Not signed in.")
                expect(details).to_be_hidden()
                expect(entries).to_have_count(0)
                expect(page.locator("#logout")).to_be_disabled()
                expect(page.locator("#login button")).to_be_enabled()
            finally:
                browser.close()
    finally:
        server.shutdown()
        server.server_close()
        worker.join()


if __name__ == "__main__":
    main()
