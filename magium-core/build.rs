use flate2::write::ZlibEncoder;
use flate2::Compression;
use std::collections::BTreeMap;
use std::env;
use std::fs;
use std::io::Write;
use std::path::{Path, PathBuf};

fn collect_files(root: &Path, dir: &Path, out: &mut BTreeMap<String, String>) {
    let mut entries: Vec<PathBuf> = fs::read_dir(dir)
        .expect("Failed to read data directory")
        .map(|e| e.unwrap().path())
        .collect();
    entries.sort();

    for path in entries {
        if path.is_dir() {
            collect_files(root, &path, out);
        } else {
            let rel = path
                .strip_prefix(root)
                .unwrap()
                .to_string_lossy()
                .replace('\\', "/");
            if rel.ends_with(".magium") || rel.ends_with(".json") {
                let text = fs::read_to_string(&path)
                    .unwrap_or_else(|e| panic!("Failed reading {}: {}", path.display(), e));
                out.insert(rel, text);
            }
        }
    }
}

fn main() {
    let manifest_dir = PathBuf::from(env::var("CARGO_MANIFEST_DIR").unwrap());
    let data_dir = manifest_dir
        .parent()
        .unwrap()
        .join("upstream-magium-dev")
        .join("data");
    let extra_locales_dir = manifest_dir.join("locales");

    println!("cargo:rerun-if-changed={}", data_dir.display());
    println!("cargo:rerun-if-changed={}", extra_locales_dir.display());

    let mut files = BTreeMap::new();
    collect_files(&data_dir, &data_dir, &mut files);
    assert!(
        files.len() >= 110,
        "Expected >= 110 data files (108 chapters + ui/achievements/locales), got {}",
        files.len()
    );

    // Inject all 18 additional bundled UI translations alongside native en & fr (20 languages total!)
    let extra_langs: &[(&str, &str)] = &[
        ("ar", "العربية"),
        ("hi", "हिन्दी"),
        ("ta", "தமிழ்"),
        ("te", "తెలుగు"),
        ("bn", "বাংলা"),
        ("mr", "मराठी"),
        ("ur", "اردو"),
        ("es", "Español"),
        ("de", "Deutsch"),
        ("pt", "Português"),
        ("ru", "Русский"),
        ("tr", "Türkçe"),
        ("id", "Bahasa Indonesia"),
        ("it", "Italiano"),
        ("ja", "日本語"),
        ("ko", "한국어"),
        ("zh", "中文"),
        ("pl", "Polski"),
    ];

    for &(lang, _) in extra_langs {
        let p = extra_locales_dir.join(format!("{lang}_ui.json"));
        let text = fs::read_to_string(&p)
            .unwrap_or_else(|e| panic!("Failed reading {}: {}", p.display(), e));
        files.insert(format!("{lang}/ui.json"), text);
    }

    // Register all 20 supported languages in locales.json
    let mut locales_map: BTreeMap<String, String> = BTreeMap::new();
    locales_map.insert("en".to_string(), "English".to_string());
    locales_map.insert("fr".to_string(), "Français (Native)".to_string());
    for &(code, label) in extra_langs {
        locales_map.insert(code.to_string(), label.to_string());
    }
    files.insert(
        "locales.json".to_string(),
        serde_json::to_string(&locales_map).expect("Failed serializing locales.json"),
    );

    let json_bytes = serde_json::to_vec(&files).expect("Failed serializing data bundle");
    let mut encoder = ZlibEncoder::new(Vec::new(), Compression::best());
    encoder.write_all(&json_bytes).unwrap();
    let compressed = encoder.finish().unwrap();

    let out_dir = PathBuf::from(env::var("OUT_DIR").unwrap());
    fs::write(out_dir.join("magium_data.bin"), &compressed).unwrap();
}
