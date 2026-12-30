"""AI-assisted live browser smoke test; no intercepted or mocked HTTP.
Run against a disposable local account-http server with a provisioned synthetic
account. Never point this test at production. Requires Playwright and Chromium.
Set RANGMANCH_TEST_USERNAME and RANGMANCH_TEST_PASSWORD in the environment.
"""
import argparse
import os
from urllib.parse import urlsplit

from playwright.sync_api import expect, sync_playwright


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--origin", required=True)
    args = parser.parse_args()
    url = urlsplit(args.origin)
    if (url.scheme != "http" or url.hostname != "127.0.0.1"
            or not url.port or url.username or url.password
            or url.path not in ("", "/") or url.query or url.fragment):
        parser.error("Use an explicit local http://127.0.0.1:PORT origin")
    username = os.environ["RANGMANCH_TEST_USERNAME"]
    password = os.environ["RANGMANCH_TEST_PASSWORD"]
    origin = f"http://127.0.0.1:{url.port}"
    with sync_playwright() as p:
        browser = p.chromium.launch()
        try:
            with browser.new_context() as authenticated, browser.new_context() as anonymous:
                page = authenticated.new_page()
                outsider = anonymous.new_page()
                for tab in (page, outsider):
                    tab.goto(origin + "/account-preview.html")
                    tab.locator("#refresh").click()
                    expect(tab.locator("#status")).to_have_text("Not signed in.")
                page.locator('input[name="username"]').fill(username)
                page.locator('input[name="password"]').fill(password)
                page.locator("#login button").click()
                expect(page.locator("#status")).to_have_text("Signed in.")
                expect(page.locator("#details")).to_be_visible()
                expect(page.locator('input[name="password"]')).to_have_value("")
                outsider.locator("#refresh").click()
                expect(outsider.locator("#status")).to_have_text("Not signed in.")
                expect(outsider.locator("#details")).to_be_hidden()
                page.reload()
                page.locator("#refresh").click()
                expect(page.locator("#status")).to_have_text("Signed in.")
                page.locator("#logout").click()
                expect(page.locator("#status")).to_have_text("Not signed in.")
                expect(page.locator("#details")).to_be_hidden()
                expect(page.locator("#membership li")).to_have_count(0)
                page.reload()
                page.locator("#refresh").click()
                expect(page.locator("#status")).to_have_text("Not signed in.")
        finally:
            browser.close()


if __name__ == "__main__":
    main()
