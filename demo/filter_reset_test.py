from playwright.sync_api import sync_playwright, expect

with sync_playwright() as p:
    browser = p.chromium.launch()
    page = browser.new_page(viewport={"width": 390, "height": 844})
    page.goto("http://127.0.0.1:8765/")
    catalogue = page.locator("#catalogue .card")

    expect(catalogue).to_have_count(26)
    page.locator("#q").fill("Interstellar")
    expect(catalogue).to_have_count(1)

    page.locator("#clear").click()
    expect(page.locator("#q")).to_have_value("")
    expect(catalogue).to_have_count(26)
    expect(page.locator("#count")).to_contain_text("26 titles")

    # Clearing a query with zero matches must also restore the full catalogue.
    page.locator("#q").fill("no-title-matches-this-query")
    expect(catalogue).to_have_count(0)
    expect(page.locator("#count")).to_contain_text("0 titles")
    page.locator("#clear").click()
    expect(page.locator("#q")).to_have_value("")
    expect(catalogue).to_have_count(26)
    expect(page.locator("#count")).to_contain_text("26 titles")

    # Clear must reset every filter control, not only the search query.
    page.locator("#kind").select_option("Movie")
    page.locator("#genre").select_option("Drama")
    page.locator("#language").select_option("Hindi")
    page.locator("#mood").select_option("inspiring")
    page.locator("#max").select_option("120")
    page.locator("#clear").click()
    for control in ("q", "kind", "genre", "language", "mood", "max"):
        expect(page.locator(f"#{control}")).to_have_value("")
    expect(catalogue).to_have_count(26)
    expect(page.locator("#count")).to_contain_text("26 titles")

    # The reset action must remain usable without a pointer.
    page.locator("#q").fill("Interstellar")
    expect(catalogue).to_have_count(1)
    page.locator("#clear").focus()
    page.keyboard.press("Enter")
    expect(page.locator("#q")).to_have_value("")
    expect(catalogue).to_have_count(26)

    browser.close()
