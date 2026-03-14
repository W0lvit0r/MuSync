use serde::Serialize;
use std::{fs, path::PathBuf, fs::File};
use tauri::{AppHandle, Manager};

use symphonia::core::io::MediaSourceStream;
use symphonia::core::probe::Hint;
use symphonia::core::meta::StandardTagKey;
use symphonia::default::get_probe;

#[derive(Serialize)]
pub struct MinimalLocalMusicFile {
    pub name: String,
    pub artist: String,
}

#[tauri::command]
pub fn gather_local_music_files(
    app: AppHandle,
) -> Result<Vec<MinimalLocalMusicFile>, String> {
    let app_data_dir = app
        .path()
        .app_data_dir()
        .map_err(|e| e.to_string())?;

    let music_dir = app_data_dir.join("local").join("music");

    let mut result = Vec::new();

    for entry in fs::read_dir(&music_dir).map_err(|e| e.to_string())? {
        let entry = match entry {
            Ok(e) => e,
            Err(_) => continue,
        };

        let path: PathBuf = entry.path();

        if path.extension().and_then(|e| e.to_str()) != Some("ogg") {
            continue;
        }

        let name = path
            .file_stem()
            .and_then(|s| s.to_str())
            .unwrap_or("Unknown")
            .to_string();

        let artist = read_artist_with_symphonia(&path)
            .unwrap_or_else(|| "Unknown Artist".to_string());

        result.push(MinimalLocalMusicFile { name, artist });
    }

    Ok(result)
}


fn read_artist_with_symphonia(path: &PathBuf) -> Option<String> {
    let file = File::open(path).ok()?;
    let mss = MediaSourceStream::new(Box::new(file), Default::default());

    let mut hint = Hint::new();
    hint.with_extension("ogg");

    let mut probed = get_probe()
        .format(
            &hint,
            mss,
            &Default::default(),
            &Default::default(),
        )
        .ok()?;

    let metadata = probed.format.metadata();

    let current = metadata.current()?;

    for tag in current.tags() {
        if tag.std_key == Some(StandardTagKey::Artist) {
            return Some(tag.value.to_string());
        }
    }

    None
}