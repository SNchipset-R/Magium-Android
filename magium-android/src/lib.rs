use jni::objects::{JClass, JString};
use jni::sys::{jint, jstring};
use jni::JNIEnv;
use magium_core::{MagiumEngine, UserSettings};
use serde::Serialize;
use std::collections::BTreeMap;
use std::path::PathBuf;
use std::sync::{Mutex, OnceLock};

static ENGINE: OnceLock<Mutex<MagiumEngine>> = OnceLock::new();

#[derive(Serialize)]
struct JniResult<T: Serialize> {
    ok: bool,
    data: Option<T>,
    error: Option<String>,
    navigate_to: Option<String>,
}

fn to_jstring(env: &mut JNIEnv, json: String) -> jstring {
    env.new_string(json)
        .expect("Failed allocating JNI string")
        .into_raw()
}

fn ok_json<T: Serialize>(data: T, navigate_to: Option<String>) -> String {
    serde_json::to_string(&JniResult {
        ok: true,
        data: Some(data),
        error: None,
        navigate_to,
    })
    .unwrap_or_else(|e| format!("{{\"ok\":false,\"error\":\"{e}\"}}"))
}

fn err_json(msg: impl Into<String>) -> String {
    serde_json::to_string(&JniResult::<serde_json::Value> {
        ok: false,
        data: None,
        error: Some(msg.into()),
        navigate_to: None,
    })
    .unwrap_or_else(|_| "{\"ok\":false,\"error\":\"serialization error\"}".to_string())
}

fn get_string(env: &mut JNIEnv, s: JString) -> Result<String, String> {
    env.get_string(&s)
        .map(|js| js.into())
        .map_err(|e| format!("JNI string error: {e}"))
}

fn with_engine<F>(f: F) -> String
where
    F: FnOnce(&mut MagiumEngine) -> String,
{
    let Some(lock) = ENGINE.get() else {
        return err_json("Engine not initialized");
    };
    match lock.lock() {
        Ok(mut guard) => f(&mut guard),
        Err(_) => err_json("Engine mutex poisoned"),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeInit(
    mut env: JNIEnv,
    _class: JClass,
    storage_dir: JString,
) -> jstring {
    let dir_str = match get_string(&mut env, storage_dir) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let storage_path = PathBuf::from(dir_str).join("magium_store.json");

    if ENGINE.get().is_none() {
        match MagiumEngine::load_embedded(Some(storage_path)) {
            Ok(engine) => {
                let _ = ENGINE.set(Mutex::new(engine));
            }
            Err(e) => return to_jstring(&mut env, err_json(e)),
        }
    }

    let out = with_engine(|eng| ok_json(eng.build_full_snapshot(false), None));
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeGetSnapshot(
    mut env: JNIEnv,
    _class: JClass,
    triggered_stats_open: jint,
) -> jstring {
    let out = with_engine(|eng| ok_json(eng.build_full_snapshot(triggered_stats_open != 0), None));
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeChoose(
    mut env: JNIEnv,
    _class: JClass,
    choice_index: jint,
) -> jstring {
    let out = with_engine(|eng| match eng.choose(choice_index.max(0) as usize) {
        Ok(nav) => ok_json(eng.build_full_snapshot(false), nav),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeApplyStats(
    mut env: JNIEnv,
    _class: JClass,
    deltas_json: JString,
) -> jstring {
    let raw = match get_string(&mut env, deltas_json) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let deltas: BTreeMap<String, i64> = match serde_json::from_str(&raw) {
        Ok(m) => m,
        Err(e) => return to_jstring(&mut env, err_json(format!("Invalid deltas JSON: {e}"))),
    };
    let out = with_engine(|eng| match eng.apply_stat_allocations(&deltas) {
        Ok(()) => ok_json(eng.build_full_snapshot(false), None),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeMarkStatsIntroSeen(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| {
        eng.mark_stats_intro_seen();
        ok_json(eng.build_full_snapshot(false), None)
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeNewGame(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| {
        eng.new_game();
        ok_json(eng.build_full_snapshot(false), Some("story".to_string()))
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeLoadCheckpoint(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| {
        eng.load_checkpoint();
        ok_json(eng.build_full_snapshot(false), Some("story".to_string()))
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeQuickSave(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| {
        eng.quick_save();
        ok_json(eng.build_full_snapshot(false), None)
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeQuickLoad(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| match eng.quick_load() {
        Ok(()) => ok_json(eng.build_full_snapshot(false), Some("story".to_string())),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeSaveSlot(
    mut env: JNIEnv,
    _class: JClass,
    slot: jint,
) -> jstring {
    let out = with_engine(|eng| {
        eng.save_slot(slot.max(0) as usize);
        ok_json(eng.build_full_snapshot(false), None)
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeLoadSlot(
    mut env: JNIEnv,
    _class: JClass,
    slot: jint,
) -> jstring {
    let out = with_engine(|eng| match eng.load_slot(slot.max(0) as usize) {
        Ok(()) => ok_json(eng.build_full_snapshot(false), Some("story".to_string())),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeRenameSlot(
    mut env: JNIEnv,
    _class: JClass,
    slot: jint,
    name: JString,
) -> jstring {
    let new_name = match get_string(&mut env, name) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let out = with_engine(|eng| match eng.rename_slot(slot.max(0) as usize, new_name) {
        Ok(()) => ok_json(eng.build_full_snapshot(false), None),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeDeleteSlot(
    mut env: JNIEnv,
    _class: JClass,
    slot: jint,
) -> jstring {
    let out = with_engine(|eng| {
        eng.delete_slot(slot.max(0) as usize);
        ok_json(eng.build_full_snapshot(false), None)
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeExportSlot(
    mut env: JNIEnv,
    _class: JClass,
    slot: jint,
) -> jstring {
    let out = with_engine(|eng| match eng.export_slot(slot.max(0) as usize) {
        Ok(s) => ok_json(s, None),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeImportSlot(
    mut env: JNIEnv,
    _class: JClass,
    slot: jint,
    encoded: JString,
) -> jstring {
    let raw = match get_string(&mut env, encoded) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let out = with_engine(|eng| match eng.import_slot(slot.max(0) as usize, &raw) {
        Ok(()) => ok_json(eng.build_full_snapshot(false), None),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeExportAchievements(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| match eng.export_achievements() {
        Ok(s) => ok_json(s, None),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeImportAchievements(
    mut env: JNIEnv,
    _class: JClass,
    encoded: JString,
) -> jstring {
    let raw = match get_string(&mut env, encoded) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let out = with_engine(|eng| match eng.import_achievements(&raw) {
        Ok(()) => ok_json(eng.build_full_snapshot(false), None),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeExportAll(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| match eng.export_all() {
        Ok(s) => ok_json(s, None),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeImportAll(
    mut env: JNIEnv,
    _class: JClass,
    encoded: JString,
) -> jstring {
    let raw = match get_string(&mut env, encoded) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let out = with_engine(|eng| match eng.import_all(&raw) {
        Ok(()) => ok_json(eng.build_full_snapshot(false), None),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeUpdateSettings(
    mut env: JNIEnv,
    _class: JClass,
    settings_json: JString,
) -> jstring {
    let raw = match get_string(&mut env, settings_json) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let settings: UserSettings = match serde_json::from_str(&raw) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(format!("Invalid settings JSON: {e}"))),
    };
    let out = with_engine(|eng| {
        eng.update_settings(settings);
        ok_json(eng.build_full_snapshot(false), None)
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeActivateCheatMode(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| {
        eng.activate_cheat_mode();
        ok_json(eng.build_full_snapshot(false), None)
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeUndoChoice(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let out = with_engine(|eng| match eng.undo_choice() {
        Ok(()) => ok_json(eng.build_full_snapshot(false), Some("story".to_string())),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeImportSmart(
    mut env: JNIEnv,
    _class: JClass,
    slot: jint,
    raw: JString,
) -> jstring {
    let text = match get_string(&mut env, raw) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let out = with_engine(|eng| match eng.import_smart(slot.max(0) as usize, &text) {
        Ok(msg) => ok_json(eng.build_full_snapshot(false), Some(msg)),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeJumpToBook(
    mut env: JNIEnv,
    _class: JClass,
    book: jint,
    rose_saved: jint,
) -> jstring {
    let out = with_engine(|eng| match eng.jump_to_book(book.max(1) as u32, rose_saved != 0) {
        Ok(()) => ok_json(eng.build_full_snapshot(false), Some("story".to_string())),
        Err(e) => err_json(e),
    });
    to_jstring(&mut env, out)
}

#[no_mangle]
pub extern "system" fn Java_com_magium_rust_MagiumBridge_nativeGetScenePrefetchTexts(
    mut env: JNIEnv,
    _class: JClass,
    scene_id: JString,
) -> jstring {
    let id = match get_string(&mut env, scene_id) {
        Ok(s) => s,
        Err(e) => return to_jstring(&mut env, err_json(e)),
    };
    let out = with_engine(|eng| ok_json(eng.get_scene_prefetch_texts(&id), None));
    to_jstring(&mut env, out)
}
