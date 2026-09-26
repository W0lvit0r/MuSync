mod commands;

use commands::music::gather_local_music_files;

pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_fs::init())
        .plugin(tauri_plugin_store::Builder::default().build())
        .plugin(tauri_plugin_http::init())
        .plugin(tauri_plugin_opener::init())
        .invoke_handler(tauri::generate_handler![
            gather_local_music_files
        ])
        .run(tauri::generate_context!())
        .expect("error while running tauri application");
}
