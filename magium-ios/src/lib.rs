use magium_core::{lan_sync, LanSyncHandle, LanSyncStatus, MagiumEngine, UserSettings};
use serde::Serialize;
use std::collections::BTreeMap;
use std::ffi::{CStr, CString};
use std::os::raw::c_char;
use std::path::PathBuf;
use std::sync::{Mutex, OnceLock};

static ENGINE: OnceLock<Mutex<MagiumEngine>> = OnceLock::new();
static LAN_SERVER: OnceLock<Mutex<Option<LanSyncHandle>>> = OnceLock::new();

#[derive(Serialize)]
struct FfiResult<T: Serialize> {
    ok: bool,
    data: Option<T>,
    error: Option<String>,
    navigate_to: Option<String>,
}

fn to_c_string(s: String) -> *mut c_char {
    CString::new(s)
        .unwrap_or_else(|_| CString::new("{\"ok\":false,\"error\":\"null byte in json\"}").unwrap())
        .into_raw()
}

fn ok_json<T: Serialize>(data: T, navigate_to: Option<String>) -> *mut c_char {
    let s = serde_json::to_string(&FfiResult {
        ok: true,
        data: Some(data),
        error: None,
        navigate_to,
    })
    .unwrap_or_else(|e| format!("{{\"ok\":false,\"error\":\"{e}\"}}"));
    to_c_string(s)
}

fn err_json(msg: impl Into<String>) -> *mut c_char {
    let s = serde_json::to_string(&FfiResult::<serde_json::Value> {
        ok: false,
        data: None,
        error: Some(msg.into()),
        navigate_to: None,
    })
    .unwrap_or_else(|_| "{\"ok\":false,\"error\":\"serialization error\"}".to_string());
    to_c_string(s)
}

unsafe fn from_c_str(ptr: *const c_char) -> Result<String, String> {
    if ptr.is_null() {
        return Err("Null string pointer".to_string());
    }
    CStr::from_ptr(ptr)
        .to_str()
        .map(|s| s.to_string())
        .map_err(|e| format!("Invalid UTF-8: {e}"))
}

fn with_engine<F>(f: F) -> *mut c_char
where
    F: FnOnce(&mut MagiumEngine) -> *mut c_char,
{
    let Some(lock) = ENGINE.get() else {
        return err_json("Engine not initialized");
    };
    match lock.lock() {
        Ok(mut guard) => f(&mut guard),
        Err(_) => err_json("Engine mutex poisoned"),
    }
}

fn lan_slot() -> &'static Mutex<Option<LanSyncHandle>> {
    LAN_SERVER.get_or_init(|| Mutex::new(None))
}

fn refresh_lan_export_cache(eng: &MagiumEngine) {
    if let Ok(guard) = lan_slot().lock() {
        if let Some(ref handle) = *guard {
            if let Ok(payload) = eng.export_all() {
                handle.update_export_payload(payload);
            }
        }
    }
}

#[no_mangle]
pub unsafe extern "C" fn magium_free_string(ptr: *mut c_char) {
    if !ptr.is_null() {
        let _ = CString::from_raw(ptr);
    }
}

#[no_mangle]
pub unsafe extern "C" fn magium_init(storage_dir: *const c_char) -> *mut c_char {
    let dir_str = match from_c_str(storage_dir) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    let storage_path = PathBuf::from(dir_str).join("magium_store.json");

    if ENGINE.get().is_none() {
        match MagiumEngine::load_embedded(Some(storage_path)) {
            Ok(engine) => {
                let _ = ENGINE.set(Mutex::new(engine));
            }
            Err(e) => return err_json(e),
        }
    }

    with_engine(|eng| ok_json(eng.build_full_snapshot(false), None))
}

#[no_mangle]
pub extern "C" fn magium_get_snapshot(triggered_stats_open: i32) -> *mut c_char {
    with_engine(|eng| ok_json(eng.build_full_snapshot(triggered_stats_open != 0), None))
}

#[no_mangle]
pub extern "C" fn magium_choose(choice_index: i32) -> *mut c_char {
    with_engine(|eng| match eng.choose(choice_index.max(0) as usize) {
        Ok(nav) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), nav)
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_apply_stats(deltas_json: *const c_char) -> *mut c_char {
    let raw = match from_c_str(deltas_json) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    let deltas: BTreeMap<String, i64> = match serde_json::from_str(&raw) {
        Ok(m) => m,
        Err(e) => return err_json(format!("Invalid deltas JSON: {e}")),
    };
    with_engine(|eng| match eng.apply_stat_allocations(&deltas) {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), None)
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub extern "C" fn magium_mark_stats_intro_seen() -> *mut c_char {
    with_engine(|eng| {
        eng.mark_stats_intro_seen();
        ok_json(eng.build_full_snapshot(false), None)
    })
}

#[no_mangle]
pub extern "C" fn magium_new_game() -> *mut c_char {
    with_engine(|eng| {
        eng.new_game();
        refresh_lan_export_cache(eng);
        ok_json(eng.build_full_snapshot(false), Some("story".to_string()))
    })
}

#[no_mangle]
pub extern "C" fn magium_load_checkpoint() -> *mut c_char {
    with_engine(|eng| {
        eng.load_checkpoint();
        refresh_lan_export_cache(eng);
        ok_json(eng.build_full_snapshot(false), Some("story".to_string()))
    })
}

#[no_mangle]
pub extern "C" fn magium_quick_save() -> *mut c_char {
    with_engine(|eng| {
        eng.quick_save();
        refresh_lan_export_cache(eng);
        ok_json(eng.build_full_snapshot(false), None)
    })
}

#[no_mangle]
pub extern "C" fn magium_quick_load() -> *mut c_char {
    with_engine(|eng| match eng.quick_load() {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), Some("story".to_string()))
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub extern "C" fn magium_undo_choice() -> *mut c_char {
    with_engine(|eng| match eng.undo_choice() {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), Some("story".to_string()))
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub extern "C" fn magium_save_slot(slot: i32) -> *mut c_char {
    with_engine(|eng| {
        eng.save_slot(slot.max(0) as usize);
        refresh_lan_export_cache(eng);
        ok_json(eng.build_full_snapshot(false), None)
    })
}

#[no_mangle]
pub extern "C" fn magium_load_slot(slot: i32) -> *mut c_char {
    with_engine(|eng| match eng.load_slot(slot.max(0) as usize) {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), Some("story".to_string()))
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_rename_slot(slot: i32, name: *const c_char) -> *mut c_char {
    let new_name = match from_c_str(name) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    with_engine(|eng| match eng.rename_slot(slot.max(0) as usize, new_name) {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), None)
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub extern "C" fn magium_delete_slot(slot: i32) -> *mut c_char {
    with_engine(|eng| {
        eng.delete_slot(slot.max(0) as usize);
        refresh_lan_export_cache(eng);
        ok_json(eng.build_full_snapshot(false), None)
    })
}

#[no_mangle]
pub extern "C" fn magium_export_slot(slot: i32) -> *mut c_char {
    with_engine(|eng| match eng.export_slot(slot.max(0) as usize) {
        Ok(s) => ok_json(s, None),
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_import_slot(slot: i32, encoded: *const c_char) -> *mut c_char {
    let raw = match from_c_str(encoded) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    with_engine(|eng| match eng.import_slot(slot.max(0) as usize, &raw) {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), None)
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub extern "C" fn magium_export_achievements() -> *mut c_char {
    with_engine(|eng| match eng.export_achievements() {
        Ok(s) => ok_json(s, None),
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_import_achievements(encoded: *const c_char) -> *mut c_char {
    let raw = match from_c_str(encoded) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    with_engine(|eng| match eng.import_achievements(&raw) {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), None)
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub extern "C" fn magium_export_all() -> *mut c_char {
    with_engine(|eng| match eng.export_all() {
        Ok(s) => ok_json(s, None),
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_import_all(encoded: *const c_char) -> *mut c_char {
    let raw = match from_c_str(encoded) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    with_engine(|eng| match eng.import_all(&raw) {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), None)
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_import_smart(slot: i32, raw_ptr: *const c_char) -> *mut c_char {
    let raw = match from_c_str(raw_ptr) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    with_engine(|eng| match eng.import_smart(slot.max(0) as usize, &raw) {
        Ok(msg) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), Some(msg))
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_update_settings(settings_json: *const c_char) -> *mut c_char {
    let raw = match from_c_str(settings_json) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    let settings: UserSettings = match serde_json::from_str(&raw) {
        Ok(s) => s,
        Err(e) => return err_json(format!("Invalid settings JSON: {e}")),
    };
    with_engine(|eng| {
        eng.update_settings(settings);
        refresh_lan_export_cache(eng);
        ok_json(eng.build_full_snapshot(false), None)
    })
}

#[no_mangle]
pub extern "C" fn magium_activate_cheat_mode() -> *mut c_char {
    with_engine(|eng| {
        eng.activate_cheat_mode();
        ok_json(eng.build_full_snapshot(false), None)
    })
}

#[no_mangle]
pub extern "C" fn magium_jump_to_book(book: i32, rose_saved: i32) -> *mut c_char {
    with_engine(|eng| match eng.jump_to_book(book.max(1) as u32, rose_saved != 0) {
        Ok(()) => {
            refresh_lan_export_cache(eng);
            ok_json(eng.build_full_snapshot(false), Some("story".to_string()))
        }
        Err(e) => err_json(e),
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_get_scene_prefetch_texts(scene_id: *const c_char) -> *mut c_char {
    let id = match from_c_str(scene_id) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    with_engine(|eng| ok_json(eng.get_scene_prefetch_texts(&id), None))
}

// ==================== LOCAL WI-FI CROSS-SAVE FFI ====================

#[no_mangle]
pub unsafe extern "C" fn magium_lan_start(device_name: *const c_char) -> *mut c_char {
    let name = from_c_str(device_name).unwrap_or_else(|_| "Magium iPad".to_string());
    let payload = {
        let Some(lock) = ENGINE.get() else {
            return err_json("Engine not initialized");
        };
        match lock.lock() {
            Ok(eng) => match eng.export_all() {
                Ok(p) => p,
                Err(e) => return err_json(e),
            },
            Err(_) => return err_json("Engine mutex poisoned"),
        }
    };

    let Ok(mut slot) = lan_slot().lock() else {
        return err_json("LAN lock poisoned");
    };
    if let Some(old) = slot.take() {
        old.stop();
    }
    match LanSyncHandle::start(name, payload) {
        Ok(handle) => {
            let st = handle.status();
            *slot = Some(handle);
            ok_json(st, None)
        }
        Err(e) => err_json(e),
    }
}

#[no_mangle]
pub extern "C" fn magium_lan_stop() -> *mut c_char {
    if let Ok(mut slot) = lan_slot().lock() {
        if let Some(old) = slot.take() {
            old.stop();
        }
    }
    ok_json(
        LanSyncStatus {
            running: false,
            ip: String::new(),
            port: 0,
            pin: String::new(),
            url: String::new(),
            device_name: String::new(),
            last_event: "Stopped".to_string(),
            received_payload_pending: false,
        },
        None,
    )
}

#[no_mangle]
pub extern "C" fn magium_lan_status() -> *mut c_char {
    if let Ok(slot) = lan_slot().lock() {
        if let Some(ref handle) = *slot {
            return ok_json(handle.status(), None);
        }
    }
    ok_json(
        LanSyncStatus {
            running: false,
            ip: String::new(),
            port: 0,
            pin: String::new(),
            url: String::new(),
            device_name: String::new(),
            last_event: "Off".to_string(),
            received_payload_pending: false,
        },
        None,
    )
}

#[no_mangle]
pub extern "C" fn magium_lan_apply_received() -> *mut c_char {
    let payload = {
        let Ok(slot) = lan_slot().lock() else {
            return err_json("LAN lock poisoned");
        };
        let Some(ref handle) = *slot else {
            return err_json("Wi-Fi sync server is not running");
        };
        match handle.take_received_payload() {
            Some(p) => p,
            None => return err_json("No incoming save data waiting"),
        }
    };
    with_engine(|eng| {
        if eng.import_all(&payload).is_ok() {
            refresh_lan_export_cache(eng);
            return ok_json(
                eng.build_full_snapshot(false),
                Some("Imported full cross-save bundle over Wi-Fi!".to_string()),
            );
        }
        match eng.import_smart(0, &payload) {
            Ok(msg) => {
                refresh_lan_export_cache(eng);
                ok_json(eng.build_full_snapshot(false), Some(msg))
            }
            Err(e) => err_json(e),
        }
    })
}

#[no_mangle]
pub extern "C" fn magium_lan_discover(timeout_ms: i32) -> *mut c_char {
    let peers = lan_sync::discover_lan_peers(timeout_ms.max(300) as u64);
    ok_json(peers, None)
}

#[no_mangle]
pub unsafe extern "C" fn magium_lan_pull(
    host: *const c_char,
    port: i32,
    pin: *const c_char,
) -> *mut c_char {
    let host_s = match from_c_str(host) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    let pin_s = match from_c_str(pin) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    let payload = match lan_sync::pull_save_from_peer(&host_s, port.max(1) as u16, &pin_s) {
        Ok(p) => p,
        Err(e) => return err_json(e),
    };
    with_engine(|eng| {
        if eng.import_all(&payload).is_ok() {
            refresh_lan_export_cache(eng);
            return ok_json(
                eng.build_full_snapshot(false),
                Some("Synced all saves from remote device over Wi-Fi!".to_string()),
            );
        }
        match eng.import_smart(0, &payload) {
            Ok(msg) => {
                refresh_lan_export_cache(eng);
                ok_json(eng.build_full_snapshot(false), Some(msg))
            }
            Err(e) => err_json(e),
        }
    })
}

#[no_mangle]
pub unsafe extern "C" fn magium_lan_push(
    host: *const c_char,
    port: i32,
    pin: *const c_char,
) -> *mut c_char {
    let host_s = match from_c_str(host) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    let pin_s = match from_c_str(pin) {
        Ok(s) => s,
        Err(e) => return err_json(e),
    };
    let payload = {
        let Some(lock) = ENGINE.get() else {
            return err_json("Engine not initialized");
        };
        match lock.lock() {
            Ok(eng) => match eng.export_all() {
                Ok(p) => p,
                Err(e) => return err_json(e),
            },
            Err(_) => return err_json("Engine mutex poisoned"),
        }
    };
    match lan_sync::push_save_to_peer(&host_s, port.max(1) as u16, &pin_s, &payload) {
        Ok(msg) => ok_json(msg, None),
        Err(e) => err_json(e),
    }
}
