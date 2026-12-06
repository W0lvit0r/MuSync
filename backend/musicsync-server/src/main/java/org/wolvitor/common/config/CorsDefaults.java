package org.wolvitor.common.config;

/** Origins of the MuSync clients, used for HTTP CORS and the WebSocket endpoint. */
public final class CorsDefaults {

    /**
     * Tauri 2 desktop webview (macOS/Linux use tauri://localhost, Windows uses
     * http(s)://tauri.localhost) and the Vite dev server.
     */
    public static final String ORIGINS =
            "tauri://localhost,http://tauri.localhost,https://tauri.localhost,http://localhost:1420";

    private CorsDefaults() {
    }
}
