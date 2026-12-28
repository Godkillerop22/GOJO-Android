# gojo-bridge

Connect to the GOJO Android app at `http://127.0.0.1:8765/mcp`. Copy the Bearer token from GOJO Settings into AntiGem's protected plugin configuration; never commit or share the generated token. The app binds only to `127.0.0.1` and currently exposes these implemented tools:

- `gojo_status`: report actual local bridge/recognition state.
- `gojo_read_screen`: read a sanitized local Accessibility tree; sensitive-looking screen text is blocked.
- `gojo_open_app`: launch an installed app by visible label.
- `gojo_open_url`: open an HTTPS URL in Android's default handler.
- `gojo_browser_search`: open a browser search.
- `gojo_youtube_play`: open YouTube search results; it does not play or tap results automatically.
- `gojo_press_back`, `gojo_press_home`: request supported Android navigation.
- `gojo_stop`: report that no autonomous operation is running.

The app must be running; Android may stop the non-foreground service. No tap/type/swipe, image capture/OCR, downloads, speech synthesis, or automatic task planner is exposed. Sensitive credential/payment commands are blocked by GOJO's local gate. Do not send PINs, passwords, OTPs, CVVs, or financial information.
