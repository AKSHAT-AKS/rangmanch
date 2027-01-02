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
    # Native dialog dismissal must work from the keyboard and restore focus.
    details_button = page.locator("#catalogue").get_by_role("button", name="Details")
    details_button.click()
    expect(page.locator("#detail")).to_be_visible()
    page.keyboard.press("Escape")
    expect(page.locator("#detail")).not_to_be_visible()
    expect(details_button).to_be_focused()
    # The explicit close control must provide the same focus-restoration behaviour.
    details_button.click()
    expect(page.locator("#detail")).to_be_visible()
    page.locator("#close").click()
    expect(page.locator("#detail")).not_to_be_visible()
    expect(details_button).to_be_focused()
    details_button.click()
    expect(page.locator("#detail")).to_be_visible()
    page.get_by_label("Viewing status").select_option("Watched")
    page.get_by_label("Your rating").select_option("5")
    page.get_by_label("Private review / viewing note").fill("Synthetic test review")
    page.get_by_role("button", name="Save to my journal").click()
    expect(page.locator("#stats")).to_contain_text("2.8")
    # Quick actions must not silently replace journal status or metadata.
    for status in ("Watched", "Watching"):
        page.locator("#catalogue").get_by_role("button", name=status, exact=True).click()
        expect(page.locator("#detail")).to_be_visible()
        expect(page.get_by_label("Viewing status")).to_have_value(status)
        expect(page.get_by_label("Your rating")).to_have_value("5")
        expect(page.get_by_label("Private review / viewing note")).to_have_value("Synthetic test review")
        page.locator("#close").click()
        expect(page.locator("#catalogue").get_by_role("button", name=status, exact=True)).to_be_visible()
        if status == "Watched":
            expect(page.locator("#stats")).to_contain_text("2.8")
            page.locator("#catalogue").get_by_role("button", name="Details").click()
            page.get_by_label("Viewing status").select_option("Watching")
            page.get_by_role("button", name="Save to my journal").click()
    page.locator("#catalogue").get_by_role("button", name="Watching", exact=True).click()
    page.get_by_label("Viewing status").select_option("Watched")
    page.get_by_role("button", name="Save to my journal").click()
    page.reload()
    expect(page.locator("#saved .card")).to_have_count(1)
    # Collections are persistent sets, not duplicate journal entries.
    page.locator("#collectionname").fill("Synthetic weekend")
    page.get_by_role("button", name="Create collection").click()
    expect(page.locator("#collections")).to_contain_text("Synthetic weekend (0)")
    page.locator("#q").fill("Interstellar")
    for _ in range(2):
        page.locator("#catalogue").get_by_role("button", name="Details").click()
        page.get_by_label("Add to collection").select_option("Synthetic weekend")
        page.get_by_role("button", name="Add to collection", exact=True).click()
        expect(page.locator("#detail")).not_to_be_visible()
        expect(page.locator("#collections")).to_contain_text("Synthetic weekend (1)")
    page.reload()
    expect(page.locator("#collections")).to_contain_text("Synthetic weekend (1)")
    with page.expect_download() as download:
        page.locator("#export").click()
    exported = json.loads(download.value.path().read_text(encoding="utf-8"))
    assert len(exported["collections"]["Synthetic weekend"]) == 1
    entry = exported["library"][exported["collections"]["Synthetic weekend"][0]]
    assert entry["status"] == "Watched" and entry["rating"] == 5
    assert entry["review"] == "Synthetic test review"
    page.once("dialog", lambda dialog: dialog.dismiss())
    page.locator("#collections").get_by_role("button", name="Delete").click()
    expect(page.locator("#collections")).to_contain_text("Synthetic weekend (1)")
    page.once("dialog", lambda dialog: dialog.accept())
    page.locator("#collections").get_by_role("button", name="Delete").click()
    expect(page.locator("#collections")).not_to_contain_text("Synthetic weekend")
    expect(page.locator("#saved .card")).to_have_count(1)
    page.locator("#matchmood").select_option("feel-good")
    page.locator("#matchbtn").click()
    expect(page.locator("#matches .card").first).to_contain_text("Matches your mood")
    page.route("https://api.tvmaze.com/search/shows?*", lambda route: route.fulfill(status=200, content_type="application/json", headers={"Access-Control-Allow-Origin":"*"}, body=json.dumps([{"show":{"id":47014,"name":"Panchayat","premiered":"2020-04-03","language":"Hindi","genres":["Drama"],"averageRuntime":36,"summary":"<b>Test</b> summary","url":"https://www.tvmaze.com/shows/47014/panchayat","image":None}}])))
    page.locator("#tvq").fill("Panchayat")
    page.locator("#tvform button").click()
    expect(page.locator("#tvresults .card")).to_have_count(1)
    expect(page.locator("#tvresults").get_by_text("Panchayat")).to_be_visible()
    # A failed follow-up search must not leave results from the previous query visible.
    page.route("**/search/shows?q=Offline*", lambda route: route.fulfill(status=503, body="temporarily unavailable"))
    page.locator("#tvq").fill("Offline")
    page.locator("#tvform button").click()
    expect(page.locator("#tvmsg")).to_contain_text("Search unavailable")
    expect(page.locator("#tvresults")).to_contain_text("Search failed. Try again later.")
    expect(page.locator("#tvresults .card")).to_have_count(0)
    # A successful empty response must also replace prior results with an empty state.
    page.route("**/search/shows?q=Nothing*", lambda route: route.fulfill(status=200, content_type="application/json", body="[]"))
    page.locator("#tvq").fill("Nothing")
    page.locator("#tvform button").click()
    expect(page.locator("#tvmsg")).to_contain_text("0 results")
    expect(page.locator("#tvresults")).to_contain_text("No matching titles.")
    expect(page.locator("#tvresults .card")).to_have_count(0)
    assert not errors, errors
    assert page.evaluate("document.documentElement.scrollWidth <= innerWidth + 1"), "Mobile layout overflow"
    browser.close()
