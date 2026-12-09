from playwright.sync_api import sync_playwright, expect
import json
with sync_playwright() as p:
    browser = p.chromium.launch()
    page = browser.new_page(viewport={"width": 390, "height": 844})
    errors = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    page.goto("http://127.0.0.1:8765/")
    expect(page.locator("#catalogue .card")).to_have_count(26)
    page.locator("#q").fill("Interstellar")
    expect(page.locator("#catalogue .card")).to_have_count(1)
    page.locator("#catalogue").get_by_role("button", name="+ Watchlist").click()
    expect(page.locator("#saved .card")).to_have_count(1)
    page.locator("#catalogue").get_by_role("button", name="Details").click()
    expect(page.locator("#detail")).to_be_visible()
    page.get_by_label("Viewing status").select_option("Watched")
    page.get_by_label("Your rating").select_option("5")
    page.get_by_label("Private review / viewing note").fill("Synthetic test review")
    page.get_by_role("button", name="Save to my journal").click()
    expect(page.locator("#stats")).to_contain_text("2.8")
    page.reload()
    expect(page.locator("#saved .card")).to_have_count(1)
    page.locator("#matchmood").select_option("feel-good")
    page.locator("#matchbtn").click()
    expect(page.locator("#matches .card").first).to_contain_text("Matches your mood")
    page.route("https://api.tvmaze.com/search/shows?*", lambda route: route.fulfill(status=200, content_type="application/json", headers={"Access-Control-Allow-Origin":"*"}, body=json.dumps([{"show":{"id":47014,"name":"Panchayat","premiered":"2020-04-03","language":"Hindi","genres":["Drama"],"averageRuntime":36,"summary":"<b>Test</b> summary","url":"https://www.tvmaze.com/shows/47014/panchayat","image":None}}])))
    page.locator("#tvq").fill("Panchayat")
    page.locator("#tvform button").click()
    expect(page.locator("#tvresults .card")).to_have_count(1)
    expect(page.locator("#tvresults")).to_contain_text("Panchayat")
    assert not errors, errors
    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"), "Mobile layout overflow"
    browser.close()
