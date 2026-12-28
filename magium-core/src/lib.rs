pub mod engine;
pub mod lan_sync;
pub mod lzstring;
pub mod model;
pub mod parser;

pub use engine::MagiumEngine;
pub use lan_sync::{DiscoveredPeer, LanSyncHandle, LanSyncStatus};
pub use model::*;

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::BTreeMap;

    #[test]
    fn loads_all_chapters_and_validates_every_target_en_and_fr() {
        let engine = MagiumEngine::load_embedded(None).expect("Failed to load embedded Magium data");
        assert_eq!(engine.bundles.len(), 20, "Expected 20 bundled locales");
        for code in [
            "en", "fr", "ar", "hi", "ta", "te", "bn", "mr", "ur",
            "es", "de", "pt", "ru", "tr", "id", "it", "ja", "ko", "zh", "pl",
        ] {
            assert!(engine.bundles.contains_key(code), "Missing locale {code}");
            assert!(
                !engine.bundles[code].ui.is_empty(),
                "Empty ui.json for locale {code}"
            );
        }

        // Verify Book 1 -> Book 2 and Book 2 -> Book 3 skip warning/paywall credits directly!
        for locale in ["en", "fr"] {
            let bundle = &engine.bundles[locale];
            assert_eq!(bundle.scenes["Ch11b-Ending"].choices[0].target, "B2-Ch01a-Intro");
            assert_eq!(bundle.scenes["B2-Ch11c-Ending"].choices[0].target, "B3-Ch01a-Intro");
            assert!(bundle.scenes.len() > 1500);
            assert!(!engine.get_scene_prefetch_texts("Ch1-Intro2").is_empty());
        }
    }

    #[test]
    fn settings_partial_json_defaults_and_multilang_quicksave_history() {
        // Regression test: partial settings JSON must never fail with "missing field"
        let partial: UserSettings =
            serde_json::from_str(r#"{"theme":"crimson-dragon"}"#).expect("partial settings should deserialize");
        assert_eq!(partial.theme, "crimson-dragon");
        assert_eq!(partial.locale, "en");
        assert_eq!(partial.font_family, "serif");
        assert!(partial.drop_cap);

        let mut engine = MagiumEngine::load_embedded(None).unwrap();
        let mut ar_settings = partial;
        ar_settings.locale = "ar".to_string();
        engine.update_settings(ar_settings);
        let snap = engine.build_full_snapshot(false);
        assert_eq!(snap.settings.locale, "ar");
        assert!(snap.scene.header.contains("الكتاب"));
        assert!(!snap.scene.paragraphs.is_empty());

        // Quick save + advance + history + quick load
        engine.quick_save();
        engine.choose(0).unwrap();
        let snap2 = engine.build_full_snapshot(false);
        assert_eq!(snap2.scene.id, "Ch1-Intro2");
        assert!(snap2.scene.has_quick_save);
        assert_eq!(snap2.history.len(), 1);

        engine.quick_load().unwrap();
        let snap3 = engine.build_full_snapshot(false);
        assert_eq!(snap3.scene.id, "Ch1-Intro1");
    }

    #[test]
    fn undo_choice_smart_import_and_book_jump() {
        let mut engine = MagiumEngine::load_embedded(None).unwrap();
        assert!(!engine.build_scene_view().can_undo);
        engine.choose(0).unwrap();
        assert_eq!(engine.build_scene_view().id, "Ch1-Intro2");
        assert!(engine.build_scene_view().can_undo);
        engine.undo_choice().unwrap();
        assert_eq!(engine.build_scene_view().id, "Ch1-Intro1");

        // Legacy INI import
        let legacy = "available_point=12\nstrength=3\nagility=2\ncurrent_scene=B2-Ch01a-Intro\n";
        let msg = engine.import_smart(4, legacy).unwrap();
        assert!(msg.contains("Slot 4"));
        engine.load_slot(4).unwrap();
        assert_eq!(engine.build_scene_view().id, "B2-Ch01a-Intro");
        assert_eq!(MagiumEngine::get_var_i64(&engine.store.current_state, "v_strength"), 3);

        // Book 3 quick jump
        engine.jump_to_book(3, true).unwrap();
        let s3 = engine.build_scene_view();
        assert_eq!(s3.book, 3);
        assert_eq!(s3.chapter, 1);
        assert_eq!(s3.available_points, 35);
    }

    #[test]
    fn plays_opening_scenes_and_unlocks_achievement() {
        let mut engine = MagiumEngine::load_embedded(None).unwrap();
        let s1 = engine.build_scene_view();
        assert_eq!(s1.id, "Ch1-Intro1");
        assert_eq!(s1.book, 1);
        assert_eq!(s1.chapter, 1);
        assert_eq!(s1.choices.len(), 3);

        // Choose "Excited"
        engine.choose(0).unwrap();
        let s2 = engine.build_scene_view();
        assert_eq!(s2.id, "Ch1-Intro2");
        assert!(s2.paragraphs[0].contains("excited about this whole thing"));
        assert_eq!(s2.choices.len(), 3);
        // Verify quoted dialogue choice parsed intact
        assert!(s2.choices[2].text.contains("I see no reason to show myself to you."));

        // Choose "Show myself" -> triggers "Who are you calling a coward?" achievement
        engine.choose(1).unwrap();
        let s3 = engine.build_scene_view();
        assert_eq!(s3.id, "Ch1-Cutthroat Dave");
        assert_eq!(s3.unlocked_achievements.len(), 1);
        assert_eq!(
            s3.unlocked_achievements[0].caption,
            "Who are you calling a coward?"
        );
    }

    #[test]
    fn eiden_vs_dragon_easter_egg_and_book3_stat_unlocks() {
        let mut engine = MagiumEngine::load_embedded(None).unwrap();
        engine
            .store
            .current_state
            .insert("v_current_scene".into(), serde_json::json!("Ch6-Eiden-vs-dragon"));
        engine
            .store
            .current_state
            .insert("v_maximized_stats_used".into(), serde_json::json!(1));

        let stats = engine.open_stats_and_build_view(true);
        assert!(stats.maximized_easter_egg);
        assert_eq!(stats.unlocked_achievements.len(), 1);
        assert_eq!(stats.unlocked_achievements[0].caption, "Full immersion");

        // Opening again must not re-toast
        let stats2 = engine.open_stats_and_build_view(true);
        assert!(stats2.unlocked_achievements.is_empty());

        // Book 3 Ch 4 unlocks aura stats
        engine
            .store
            .current_state
            .insert("v_current_scene".into(), serde_json::json!("B3-Ch04a-Introduction2"));
        let b3_stats = engine.open_stats_and_build_view(false);
        assert!(b3_stats.show_aura_stats);
        assert!(b3_stats.stats.iter().any(|s| s.key == "aura_hardening"));
        // Average Joe silent stat-check scene must show 0 stat checks
        let b3_scene = engine.build_scene_view();
        assert!(b3_scene.stat_checks.is_empty());
    }

    #[test]
    fn lzstring_roundtrip_and_save_export_import() {
        let sample = r#"{"v_current_scene":"Ch1-Cutthroat Dave","v_strength":3,"name":"Barry's Run — Épée"}"#;
        let compressed = lzstring::compress_to_base64(sample);
        let decompressed = lzstring::decompress_from_base64(&compressed).unwrap();
        assert_eq!(decompressed, sample);

        let mut engine = MagiumEngine::load_embedded(None).unwrap();
        engine.activate_cheat_mode();
        let mut deltas = BTreeMap::new();
        deltas.insert("strength".to_string(), 3);
        engine.apply_stat_allocations(&deltas).unwrap();
        engine.save_slot(0);

        let exported = engine.export_slot(0).unwrap();
        engine.import_slot(1, &exported).unwrap();
        engine.new_game();
        assert_eq!(
            MagiumEngine::get_var_i64(&engine.store.current_state, "v_strength"),
            0
        );
        engine.load_slot(1).unwrap();
        assert_eq!(
            MagiumEngine::get_var_i64(&engine.store.current_state, "v_strength"),
            3
        );
    }
}
