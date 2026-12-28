#ifndef MAGIUM_IOS_H
#define MAGIUM_IOS_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// Every function returns a heap-allocated UTF-8 JSON string that MUST be freed with magium_free_string().
void magium_free_string(char *ptr);

char *magium_init(const char *storage_dir);
char *magium_get_snapshot(int32_t triggered_stats_open);
char *magium_choose(int32_t choice_index);
char *magium_apply_stats(const char *deltas_json);
char *magium_mark_stats_intro_seen(void);
char *magium_new_game(void);
char *magium_load_checkpoint(void);
char *magium_quick_save(void);
char *magium_quick_load(void);
char *magium_undo_choice(void);
char *magium_save_slot(int32_t slot);
char *magium_load_slot(int32_t slot);
char *magium_rename_slot(int32_t slot, const char *name);
char *magium_delete_slot(int32_t slot);
char *magium_export_slot(int32_t slot);
char *magium_import_slot(int32_t slot, const char *encoded);
char *magium_export_achievements(void);
char *magium_import_achievements(const char *encoded);
char *magium_export_all(void);
char *magium_import_all(const char *encoded);
char *magium_import_smart(int32_t slot, const char *raw);
char *magium_update_settings(const char *settings_json);
char *magium_activate_cheat_mode(void);
char *magium_jump_to_book(int32_t book, int32_t rose_saved);
char *magium_get_scene_prefetch_texts(const char *scene_id);

// Local Wi-Fi Cross-Save (Zero accounts — works between iPad, Android, Linux & Windows!)
char *magium_lan_start(const char *device_name);
char *magium_lan_stop(void);
char *magium_lan_status(void);
char *magium_lan_apply_received(void);
char *magium_lan_discover(int32_t timeout_ms);
char *magium_lan_pull(const char *host, int32_t port, const char *pin);
char *magium_lan_push(const char *host, int32_t port, const char *pin);

#ifdef __cplusplus
}
#endif

#endif /* MAGIUM_IOS_H */
