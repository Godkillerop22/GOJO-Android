# gojo-bridge

Connect to the GOJO Android app's MCP server at `http://127.0.0.1:8765/mcp`. Copy the Bearer token from GOJO Settings into AntiGem's protected plugin configuration; do not commit or share the generated token. The server binds only to `127.0.0.1` and currently exposes:

- `gojo_status`: report bridge status.
- `gojo_read_screen`: read a sanitized accessibility tree, if the user enabled the Android service. Sensitive-looking screens are blocked locally.

The app must be running; Android may stop its background service. This plugin does not offer screen tapping, text entry, downloads, or remote vision. Do not use it to request or transmit device credentials or financial information.
