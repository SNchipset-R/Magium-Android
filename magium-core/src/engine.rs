use crate::lzstring;
use crate::model::*;
use crate::parser::parse_magium_chapter;
use base64::Engine as _;
use chrono::Utc;
use flate2::read::ZlibDecoder;
use std::collections::{BTreeMap, HashMap, HashSet};
use std::fs;
use std::io::Read;
use std::path::{Path, PathBuf};

static EMBEDDED_BUNDLE: &[u8] = include_bytes!(concat!(env!("OUT_DIR"), "/magium_data.bin"));

const STAT_VARS: &[&str] = &[
    "v_strength",
    "v_toughness",
    "v_agility",
    "v_reflexes",
    "v_hearing",
    "v_perception",
    "v_ancient_languages",
    "v_combat_technique",
    "v_premonition",
    "v_bluff",
    "v_magical_sense",
    "v_aura_hardening",
    "v_magical_power",
    "v_magical_knowledge",
];

const SAVE_SLOT_COUNT: usize = 50;

pub struct LocaleBundle {
    pub scenes: HashMap<String, Scene>,
    pub ui: BTreeMap<String, String>,
    /// book (1..=3) -> chapter key ("b1ch1") -> achievements list
    pub achievements: BTreeMap<u32, BTreeMap<String, Vec<AchievementDef>>>,
}

pub struct MagiumEngine {
    pub locales_meta: BTreeMap<String, String>,
    pub bundles: HashMap<String, LocaleBundle>,
    pub store: PersistedStore,
    pub storage_path: Option<PathBuf>,
    /// Track which scene's `setVariables` have already been applied to avoid double-applying on reload
    applied_scene_seq: u64,
    last_applied_seq: u64,
    pending_toasts: Vec<AchievementToast>,
}

impl MagiumEngine {
    pub fn load_embedded(storage_path: Option<PathBuf>) -> Result<Self, String> {
        let mut decoder = ZlibDecoder::new(EMBEDDED_BUNDLE);
        let mut raw_json = Vec::new();
        decoder
            .read_to_end(&mut raw_json)
            .map_err(|e| format!("Failed decompressing embedded Magium data: {e}"))?;

        let files: BTreeMap<String, String> = serde_json::from_slice(&raw_json)
            .map_err(|e| format!("Failed parsing embedded data bundle: {e}"))?;

        let locales_str = files
            .get("locales.json")
            .ok_or_else(|| "Missing locales.json in data bundle".to_string())?;
        let locales_meta: BTreeMap<String, String> = serde_json::from_str(locales_str)
            .map_err(|e| format!("Failed parsing locales.json: {e}"))?;

        let mut bundles = HashMap::new();

        for locale in locales_meta.keys() {
            let prefix = format!("{locale}/");
            let mut scenes = HashMap::new();
            let mut ui = BTreeMap::new();
            let mut achievements: BTreeMap<u32, BTreeMap<String, Vec<AchievementDef>>> =
                BTreeMap::new();

            for (path, text) in &files {
                if !path.starts_with(&prefix) {
                    continue;
                }
                let filename = &path[prefix.len()..];
                if filename.ends_with(".magium") {
                    let chapter_scenes = parse_magium_chapter(text);
                    scenes.extend(chapter_scenes);
                } else if filename == "ui.json" {
                    ui = serde_json::from_str(text)
                        .map_err(|e| format!("Failed parsing {path}: {e}"))?;
                } else if filename.starts_with("achievements") && filename.ends_with(".json") {
                    let num_str = &filename["achievements".len()..filename.len() - ".json".len()];
                    if let Ok(book_num) = num_str.parse::<u32>() {
                        let book_ach: BTreeMap<String, Vec<AchievementDef>> =
                            serde_json::from_str(text)
                                .map_err(|e| format!("Failed parsing {path}: {e}"))?;
                        achievements.insert(book_num, book_ach);
                    }
                }
            }

            if locale == "en" {
                ui.entry("navStory".to_string()).or_insert_with(|| "Story".to_string());
                ui.entry("navStats".to_string()).or_insert_with(|| "Stats".to_string());
                ui.entry("navSaves".to_string()).or_insert_with(|| "Saves".to_string());
                ui.entry("navTrophies".to_string()).or_insert_with(|| "Trophies".to_string());
                ui.entry("navMenu".to_string()).or_insert_with(|| "Menu".to_string());
            } else if locale == "fr" {
                ui.entry("navStory".to_string()).or_insert_with(|| "Histoire".to_string());
                ui.entry("navStats".to_string()).or_insert_with(|| "Stats".to_string());
                ui.entry("navSaves".to_string()).or_insert_with(|| "Saves".to_string());
                ui.entry("navTrophies".to_string()).or_insert_with(|| "Succès".to_string());
                ui.entry("navMenu".to_string()).or_insert_with(|| "Menu".to_string());
            }

            bundles.insert(
                locale.clone(),
                LocaleBundle {
                    scenes,
                    ui,
                    achievements,
                },
            );
        }

        let mut store = if let Some(ref p) = storage_path {
            Self::read_store_from_disk(p).unwrap_or_default()
        } else {
            PersistedStore::default()
        };

        Self::ensure_default_vars(&mut store.current_state);

        let mut engine = Self {
            locales_meta,
            bundles,
            store,
            storage_path,
            applied_scene_seq: 1,
            last_applied_seq: 0,
            pending_toasts: Vec::new(),
        };

        // Enter current scene cleanly (applying entry effects only if brand new state)
        if !engine.store.current_state.contains_key("_magium_scene_entered") {
            engine.apply_current_scene_entry();
        } else {
            engine.last_applied_seq = engine.applied_scene_seq;
        }
        engine.persist();
        Ok(engine)
    }

    fn read_store_from_disk(path: &Path) -> Option<PersistedStore> {
        let text = fs::read_to_string(path).ok()?;
        serde_json::from_str(&text).ok()
    }

    pub fn persist(&self) {
        if let Some(ref path) = self.storage_path {
            if let Some(parent) = path.parent() {
                let _ = fs::create_dir_all(parent);
            }
            if let Ok(json) = serde_json::to_string_pretty(&self.store) {
                let tmp = path.with_extension("json.tmp");
                if fs::write(&tmp, &json).is_ok() {
                    let _ = fs::rename(&tmp, path);
                }
            }
        }
    }

    fn ensure_default_vars(state: &mut VarMap) {
        if !state.contains_key("v_current_scene") {
            state.insert(
                "v_current_scene".to_string(),
                serde_json::Value::String("Ch1-Intro1".to_string()),
            );
        }
        if !state.contains_key("v_max_stat") {
            state.insert("v_max_stat".to_string(), serde_json::json!(3));
        }
    }

    fn active_ui_bundle(&self) -> &LocaleBundle {
        self.bundles
            .get(&self.store.settings.locale)
            .or_else(|| self.bundles.get("en"))
            .expect("English locale bundle must exist")
    }

    fn active_story_bundle(&self) -> &LocaleBundle {
        self.bundles
            .get(&self.store.settings.locale)
            .filter(|b| !b.scenes.is_empty())
            .or_else(|| self.bundles.get("en"))
            .expect("English locale bundle must exist")
    }

    fn active_achievements_bundle(&self) -> &LocaleBundle {
        self.bundles
            .get(&self.store.settings.locale)
            .filter(|b| !b.achievements.is_empty())
            .or_else(|| self.bundles.get("en"))
            .expect("English locale bundle must exist")
    }

    fn current_scene_id(&self) -> String {
        self.store
            .current_state
            .get("v_current_scene")
            .and_then(|v| v.as_str())
            .filter(|s| !s.is_empty())
            .unwrap_or("Ch1-Intro1")
            .to_string()
    }

    fn combined_vars(&self) -> VarMap {
        let mut merged = self.store.current_state.clone();
        for (k, v) in &self.store.achievements {
            merged.insert(k.clone(), v.clone());
        }
        merged
    }

    pub fn get_var_i64(vars: &VarMap, key: &str) -> i64 {
        match vars.get(key) {
            Some(serde_json::Value::Number(n)) => n.as_i64().unwrap_or(0),
            Some(serde_json::Value::String(s)) => s.trim().parse::<i64>().unwrap_or(0),
            Some(serde_json::Value::Bool(b)) => i64::from(*b),
            _ => 0,
        }
    }

    fn store_variable(&mut self, key: &str, raw_val: &str) {
        if key.starts_with("v_ac_") {
            let cur = Self::get_var_i64(&self.store.achievements, key);
            if cur != 2 {
                Self::store_item(&mut self.store.achievements, key, raw_val);
            }
        } else {
            Self::store_item(&mut self.store.current_state, key, raw_val);
        }
    }

    fn store_item(target: &mut VarMap, key: &str, raw_val: &str) {
        let val = raw_val.trim();
        if let Some(add_str) = val.strip_prefix('+') {
            if let Ok(delta) = add_str.parse::<i64>() {
                let cur = Self::get_var_i64(target, key);
                target.insert(key.to_string(), serde_json::json!(cur + delta));
            }
        } else if let Some(sub_str) = val.strip_prefix('-') {
            if let Ok(delta) = sub_str.parse::<i64>() {
                let cur = Self::get_var_i64(target, key);
                target.insert(key.to_string(), serde_json::json!(cur - delta));
            }
        } else if let Ok(num) = val.parse::<i64>() {
            target.insert(key.to_string(), serde_json::json!(num));
        } else {
            target.insert(
                key.to_string(),
                serde_json::Value::String(val.to_string()),
            );
        }

        // Original magium-dev rule: 5 consolation triggers unlock "Consolation prize"
        if key == "v_ac_b3_ch9_consolation" && Self::get_var_i64(target, key) == 5 {
            target.insert("v_ac_b3_ch9_prize".to_string(), serde_json::json!(1));
        }
    }

    pub fn eval_condition(cond: &Condition, vars: &VarMap) -> bool {
        match cond {
            Condition::AlwaysTrue => true,
            Condition::Compare {
                var_name,
                op,
                value,
            } => {
                let lhs = Self::get_var_i64(vars, var_name);
                match op {
                    CondOp::Gt => lhs > *value,
                    CondOp::Lt => lhs < *value,
                    CondOp::Ge => lhs >= *value,
                    CondOp::Le => lhs <= *value,
                    CondOp::Eq => lhs == *value,
                    CondOp::Ne => lhs != *value,
                }
            }
        }
    }

    pub fn eval_conditions(conds: &Option<ConditionDnf>, vars: &VarMap) -> bool {
        match conds {
            None => true,
            Some(dnf) => dnf
                .iter()
                .any(|and_group| and_group.iter().all(|c| Self::eval_condition(c, vars))),
        }
    }

    /// Parses `(book, chapter)` from scene ID such as `Ch1-Intro1` or `B2-Ch07a-Intro`.
    pub fn parse_book_chapter(scene_id: &str) -> (u32, u32) {
        let mut book = 1u32;
        let rest = if let Some(after_b) = scene_id.strip_prefix('B') {
            if let Some(dash) = after_b.find("-Ch") {
                if let Ok(b) = after_b[..dash].parse::<u32>() {
                    book = b;
                }
                &after_b[dash + 3..]
            } else {
                scene_id
            }
        } else if let Some(after_ch) = scene_id.strip_prefix("Ch") {
            after_ch
        } else {
            return (1, 1);
        };

        let digits: String = rest.chars().take_while(|c| c.is_ascii_digit()).collect();
        let chapter = digits.parse::<u32>().unwrap_or(1);
        (book, chapter)
    }

    fn format_header(&self, scene_id: &str) -> String {
        let (book, chapter) = Self::parse_book_chapter(scene_id);
        let tpl = self
            .active_ui_bundle()
            .ui
            .get("mainHeaderTemplate")
            .cloned()
            .unwrap_or_else(|| "Book <%= book %> - Chapter <%= chapter %>".to_string());
        tpl.replace("&nbsp;", " ")
            .replace("<%= book %>", &book.to_string())
            .replace("<%= chapter %>", &chapter.to_string())
    }

    fn var_to_stat_ui_key(var_name: &str) -> String {
        let stat_name = match var_name {
            "v_agility" => "Speed".to_string(),
            "v_perception" => "Observation".to_string(),
            other => other
                .strip_prefix("v_")
                .unwrap_or(other)
                .split('_')
                .map(|part| {
                    let mut chars = part.chars();
                    match chars.next() {
                        None => String::new(),
                        Some(f) => f.to_uppercase().collect::<String>() + chars.as_str(),
                    }
                })
                .collect::<String>(),
        };
        format!("stats{stat_name}Text")
    }

    fn compute_stat_checks(
        &self,
        scene: &Scene,
        vars: &VarMap,
    ) -> Vec<StatCheckBanner> {
        // Original rule: B3-Ch04a-Introduction2 checks stats silently for Average Joe
        if scene.id == "B3-Ch04a-Introduction2" {
            return Vec::new();
        }

        let ui = &self.active_ui_bundle().ui;
        let mut raw_checks: Vec<(String, i64, bool, bool)> = Vec::new();
        let mut seen: HashSet<(String, i64, bool, bool)> = HashSet::new();

        let all_cond_opts = scene
            .set_variables
            .iter()
            .map(|s| &s.conditions)
            .chain(scene.paragraphs.iter().map(|p| &p.conditions))
            .chain(scene.choices.iter().map(|c| &c.conditions));

        for cond_opt in all_cond_opts {
            let Some(dnf) = cond_opt else { continue };
            for and_group in dnf {
                if !and_group.iter().all(|c| Self::eval_condition(c, vars)) {
                    continue;
                }
                for cond in and_group {
                    let Condition::Compare {
                        var_name,
                        op,
                        value,
                    } = cond
                    else {
                        continue;
                    };

                    // Special Book 3 Ch1 stat device locked check
                    if var_name == "v_b3_ch1_unlock" && *op == CondOp::Eq && *value == 2 {
                        let key = ("v_b3_ch1_unlock".to_string(), 2, false, true);
                        if seen.insert(key.clone()) {
                            raw_checks.push(key);
                        }
                        continue;
                    }

                    if !STAT_VARS.contains(&var_name.as_str()) {
                        continue;
                    }

                    let (success, display_val) = match op {
                        CondOp::Lt => (false, *value),
                        CondOp::Eq if *value == 0 => (false, 1),
                        CondOp::Ge => (true, *value),
                        CondOp::Eq => (true, *value),
                        CondOp::Gt => (true, *value + 1),
                        CondOp::Le => (false, *value + 1),
                        CondOp::Ne => continue,
                    };

                    let ui_key = Self::var_to_stat_ui_key(var_name);
                    let label = ui.get(&ui_key).cloned().unwrap_or_else(|| var_name.clone());
                    let key = (label, display_val, success, false);
                    if seen.insert(key.clone()) {
                        raw_checks.push(key);
                    }
                }
            }
        }

        // If stat device is locked, hide all other stat checks
        let has_locked = raw_checks.iter().any(|(_, _, _, locked)| *locked);
        if has_locked {
            if scene.id == "B3-Ch01a-Crossbow" {
                return Vec::new();
            }
            let locked_txt = ui
                .get("mainStatDeviceLockedText")
                .cloned()
                .unwrap_or_else(|| "[ Stat device locked - check failed ]".to_string());
            return vec![StatCheckBanner {
                text: locked_txt,
                success: false,
                device_locked: true,
            }];
        }

        let ok_tpl = ui
            .get("mainStatSuccessTemplate")
            .cloned()
            .unwrap_or_else(|| "[ <%= variable %> check successful - level <%= value %> ]".to_string());
        let fail_tpl = ui
            .get("mainStatFailedTemplate")
            .cloned()
            .unwrap_or_else(|| "[ <%= variable %> check failed - level <%= value %> ]".to_string());

        raw_checks
            .into_iter()
            .map(|(label, val, success, _)| {
                let tpl = if success { &ok_tpl } else { &fail_tpl };
                let text = tpl
                    .replace("<%= variable %>", &label)
                    .replace("<%= value %>", &val.to_string())
                    .trim()
                    .to_string();
                StatCheckBanner {
                    text,
                    success,
                    device_locked: false,
                }
            })
            .collect()
    }

    fn apply_current_scene_entry(&mut self) {
        if self.last_applied_seq == self.applied_scene_seq {
            return;
        }
        let scene_id = self.current_scene_id();
        let scene_opt = self.active_story_bundle().scenes.get(&scene_id).cloned();
        let Some(scene) = scene_opt else {
            self.last_applied_seq = self.applied_scene_seq;
            return;
        };

        // 1. Evaluate & apply scene `set(...)` commands
        let vars_before = self.combined_vars();
        let to_apply: Vec<(String, String)> = scene
            .set_variables
            .iter()
            .filter(|sv| Self::eval_conditions(&sv.conditions, &vars_before))
            .map(|sv| (sv.name.clone(), sv.value.clone()))
            .collect();

        for (name, val) in to_apply {
            self.store_variable(&name, &val);
        }

        // 2. Collect any newly triggered achievements (`== 1`) and mark them shown (`2`)
        let mut toasts = Vec::new();
        let mut vars_after = self.combined_vars();

        for ach in &scene.achievements {
            if Self::get_var_i64(&vars_after, &ach.variable) == 1 {
                toasts.push(AchievementToast {
                    title: self
                        .active_ui_bundle()
                        .ui
                        .get("mainAchievementUnlockedText")
                        .cloned()
                        .unwrap_or_else(|| "ACHIEVEMENT UNLOCKED".to_string()),
                    caption: ach.text.clone(),
                    variable: ach.variable.clone(),
                });
                self.store_variable(&ach.variable, "2");
            }
        }

        // Global Consolation prize check
        vars_after = self.combined_vars();
        if Self::get_var_i64(&vars_after, "v_ac_b3_ch9_prize") == 1 {
            toasts.push(AchievementToast {
                title: self
                    .active_ui_bundle()
                    .ui
                    .get("mainAchievementUnlockedText")
                    .cloned()
                    .unwrap_or_else(|| "ACHIEVEMENT UNLOCKED".to_string()),
                caption: "Consolation prize".to_string(),
                variable: "v_ac_b3_ch9_prize".to_string(),
            });
            self.store_variable("v_ac_b3_ch9_prize", "2");
        }

        self.pending_toasts.extend(toasts);
        self.store
            .current_state
            .insert("_magium_scene_entered".to_string(), serde_json::json!(1));
        self.last_applied_seq = self.applied_scene_seq;
    }

    pub fn choose(&mut self, choice_index: usize) -> Result<Option<String>, String> {
        let scene_id = self.current_scene_id();
        let vars = self.combined_vars();
        let scene = self
            .active_story_bundle()
            .scenes
            .get(&scene_id)
            .cloned()
            .ok_or_else(|| format!("Scene not found: {scene_id}"))?;

        let visible_choices: Vec<Choice> = scene
            .choices
            .iter()
            .filter(|c| Self::eval_conditions(&c.conditions, &vars))
            .cloned()
            .collect();

        let choice = visible_choices
            .get(choice_index)
            .ok_or_else(|| format!("Choice index {choice_index} out of bounds"))?;

        // Snapshot state for 1-tap Undo before mutating variables
        if !matches!(choice.special.as_deref(), Some("stats") | Some("saves") | Some("restart") | Some("checkpoint_load")) {
            let mut snap_state = self.store.current_state.clone();
            snap_state.remove("_magium_scene_entered");
            self.store.undo_stack.push(snap_state);
            if self.store.undo_stack.len() > 10 {
                let excess = self.store.undo_stack.len() - 10;
                self.store.undo_stack.drain(0..excess);
            }
        }

        // Record concise reading history before advancing
        if !matches!(choice.special.as_deref(), Some("stats") | Some("saves") | Some("restart") | Some("checkpoint_load")) {
            let excerpt = scene
                .paragraphs
                .iter()
                .filter(|p| Self::eval_conditions(&p.conditions, &vars))
                .map(|p| p.text.trim())
                .find(|t| !t.is_empty())
                .map(|t| {
                    let single = t.split_whitespace().collect::<Vec<_>>().join(" ");
                    if single.chars().count() > 160 {
                        format!("{}…", single.chars().take(160).collect::<String>())
                    } else {
                        single
                    }
                })
                .unwrap_or_default();
            let header = self.format_header(&scene_id);
            self.store.history.push(HistoryEntry {
                scene_id: scene_id.clone(),
                header,
                choice_text: choice.text.clone(),
                excerpt,
            });
            if self.store.history.len() > 30 {
                let excess = self.store.history.len() - 30;
                self.store.history.drain(0..excess);
            }
        }

        // Apply choice variable mutations first (matches `onClick="setResponseVariables(...)"`)
        for (k, v) in &choice.set_variables {
            self.store_variable(k, v);
        }

        // Handle special actions
        match choice.special.as_deref() {
            Some("stats") => {
                self.persist();
                return Ok(Some("stats".to_string()));
            }
            Some("saves") => {
                self.persist();
                return Ok(Some("saves".to_string()));
            }
            Some("checkpoint_save") => {
                self.save_checkpoint();
            }
            Some("checkpoint_load") => {
                self.load_checkpoint();
                return Ok(Some("story".to_string()));
            }
            Some("restart") => {
                self.new_game();
                return Ok(Some("story".to_string()));
            }
            _ => {}
        }

        // Ensure v_current_scene moves to choice.target if not already set in set_variables
        if !choice.set_variables.contains_key("v_current_scene") && !choice.target.is_empty() {
            self.store_variable("v_current_scene", &choice.target);
        }

        self.applied_scene_seq += 1;
        self.apply_current_scene_entry();
        self.persist();
        Ok(Some("story".to_string()))
    }

    pub fn build_scene_view(&mut self) -> SceneView {
        let scene_id = self.current_scene_id();
        let (book, chapter) = Self::parse_book_chapter(&scene_id);
        let header = self.format_header(&scene_id);
        let vars = self.combined_vars();
        let story_bundle = self.active_story_bundle();
        let ui_bundle = self.active_ui_bundle();

        let scene = story_bundle
            .scenes
            .get(&scene_id)
            .or_else(|| story_bundle.scenes.get("Ch1-Intro1"))
            .expect("Ch1-Intro1 must exist");

        let stat_checks = self.compute_stat_checks(scene, &vars);

        let visible_choices: Vec<&Choice> = scene
            .choices
            .iter()
            .filter(|c| Self::eval_conditions(&c.conditions, &vars))
            .collect();

        let checkpoint_reached = visible_choices
            .iter()
            .any(|c| c.set_variables.get("v_checkpoint_rich").map(|s| s.as_str()) == Some("0"));

        let mut paragraphs: Vec<String> = Vec::new();
        for p in &scene.paragraphs {
            if !Self::eval_conditions(&p.conditions, &vars) {
                continue;
            }
            // Split raw block on blank lines into clean literary paragraphs
            for chunk in p.text.split("\n\n") {
                let cleaned = chunk
                    .lines()
                    .map(|l| l.trim())
                    .filter(|l| !l.is_empty())
                    .collect::<Vec<_>>()
                    .join("\n");
                if !cleaned.is_empty() {
                    paragraphs.push(cleaned);
                }
            }
        }

        let choices = visible_choices
            .iter()
            .enumerate()
            .map(|(index, c)| ChoiceView {
                index,
                text: c.text.clone(),
                target: c.target.clone(),
                special: c.special.clone(),
            })
            .collect();

        let resolved_scene_id = scene.id.clone();
        let checkpoint_banner = ui_bundle
            .ui
            .get("mainCheckpointReachedText")
            .cloned()
            .unwrap_or_else(|| "[ Checkpoint reached: Game saved. ]".to_string());

        let unlocked_achievements = std::mem::take(&mut self.pending_toasts);

        SceneView {
            id: resolved_scene_id,
            book,
            chapter,
            header,
            checkpoint_reached,
            checkpoint_banner,
            stat_checks,
            paragraphs,
            choices,
            unlocked_achievements,
            available_points: Self::get_var_i64(&self.store.current_state, "v_available_points"),
            has_checkpoint: self.store.checkpoint.is_some(),
            has_quick_save: self.store.quick_save.is_some(),
            can_undo: !self.store.undo_stack.is_empty(),
        }
    }

    pub fn open_stats_and_build_view(&mut self, triggered_open: bool) -> StatsView {
        let scene_id = self.current_scene_id();
        let (book, chapter) = Self::parse_book_chapter(&scene_id);
        let vars = self.combined_vars();
        let ui = self.active_ui_bundle().ui.clone();

        let maximized_easter_egg = scene_id == "Ch6-Eiden-vs-dragon"
            && Self::get_var_i64(&vars, "v_maximized_stats_used") == 1;

        let mut unlocked_achievements = Vec::new();
        if triggered_open
            && maximized_easter_egg
            && Self::get_var_i64(&vars, "v_ac_ch6_immersion") == 0
        {
            self.store_variable("v_ac_ch6_immersion", "2");
            self.persist();
            unlocked_achievements.push(AchievementToast {
                title: ui
                    .get("mainAchievementUnlockedText")
                    .cloned()
                    .unwrap_or_else(|| "ACHIEVEMENT UNLOCKED".to_string()),
                caption: "Full immersion".to_string(),
                variable: "v_ac_ch6_immersion".to_string(),
            });
        }

        let max_stat = Self::get_var_i64(&self.store.current_state, "v_max_stat").max(3);
        let available_points = Self::get_var_i64(&self.store.current_state, "v_available_points");
        let show_aura_stats = book == 3 && chapter >= 4;
        let b3_magic = Self::get_var_i64(&self.store.current_state, "v_b3_ch11_magic");
        let show_magic_stats = b3_magic > 0;

        let ui_label = |k: &str, fallback: &str| {
            ui.get(k).cloned().unwrap_or_else(|| fallback.to_string())
        };

        let mut stats = Vec::new();
        if show_magic_stats {
            stats.push(StatEntryView {
                key: "magical_power".to_string(),
                label: ui_label("statsMagicalPowerText", "Magical power"),
                value: b3_magic,
                max_value: b3_magic,
                category: "magic".to_string(),
                spendable: false,
            });
            stats.push(StatEntryView {
                key: "magical_knowledge".to_string(),
                label: ui_label("statsMagicalKnowledgeText", "Magical knowledge"),
                value: b3_magic,
                max_value: b3_magic,
                category: "magic".to_string(),
                spendable: false,
            });
        }

        let base_defs: &[(&str, &str, &str, &str)] = &[
            ("strength", "statsStrengthText", "Strength", "physical"),
            ("agility", "statsSpeedText", "Speed", "physical"),
            ("toughness", "statsToughnessText", "Toughness", "physical"),
            ("reflexes", "statsReflexesText", "Reflexes", "physical"),
            ("hearing", "statsHearingText", "Hearing", "senses"),
            ("perception", "statsObservationText", "Observation", "senses"),
            (
                "ancient_languages",
                "statsAncientLanguagesText",
                "Ancient languages",
                "knowledge",
            ),
            (
                "combat_technique",
                "statsCombatTechniqueText",
                "Combat technique",
                "knowledge",
            ),
            ("premonition", "statsPremonitionText", "Premonition", "senses"),
        ];

        for &(key, ui_k, fb, cat) in base_defs {
            let var_k = format!("v_{key}");
            stats.push(StatEntryView {
                key: key.to_string(),
                label: ui_label(ui_k, fb),
                value: Self::get_var_i64(&self.store.current_state, &var_k),
                max_value: max_stat,
                category: cat.to_string(),
                spendable: true,
            });
        }

        if show_aura_stats {
            let aura_defs: &[(&str, &str, &str)] = &[
                ("bluff", "statsBluffText", "Bluff (aura concealment)"),
                ("magical_sense", "statsMagicalSenseText", "Magical sense"),
                ("aura_hardening", "statsAuraHardeningText", "Aura hardening"),
            ];
            for &(key, ui_k, fb) in aura_defs {
                let var_k = format!("v_{key}");
                stats.push(StatEntryView {
                    key: key.to_string(),
                    label: ui_label(ui_k, fb),
                    value: Self::get_var_i64(&self.store.current_state, &var_k),
                    max_value: max_stat,
                    category: "aura".to_string(),
                    spendable: true,
                });
            }
        }

        let intro_raw = ui_label("statsIntroductionText", "");
        let intro_text = intro_raw
            .replace("<br/>", "\n")
            .replace("<br>", "\n")
            .trim()
            .to_string();

        let fail_tpl = ui_label(
            "mainStatFailedTemplate",
            "[ <%= variable %> check failed - level <%= value %> ]",
        );
        let ok_tpl = ui_label(
            "mainStatSuccessTemplate",
            "[ <%= variable %> check successful - level <%= value %> ]",
        );

        let example_fail = fail_tpl
            .replace(
                "<%= variable %>",
                &ui_label("statsAncientLanguagesText", "Ancient languages"),
            )
            .replace("<%= value %>", "3");
        let example_success = ok_tpl
            .replace(
                "<%= variable %>",
                &ui_label("statsCombatTechniqueText", "Combat technique"),
            )
            .replace("<%= value %>", "2");

        StatsView {
            available_points,
            max_stat,
            stats,
            show_aura_stats,
            show_magic_stats,
            maximized_easter_egg,
            stats_intro_seen: self.store.settings.stats_intro_seen,
            intro_text,
            example_fail,
            example_success,
            unlocked_achievements,
        }
    }

    pub fn apply_stat_allocations(&mut self, deltas: &BTreeMap<String, i64>) -> Result<(), String> {
        let max_stat = Self::get_var_i64(&self.store.current_state, "v_max_stat").max(3);
        let mut available = Self::get_var_i64(&self.store.current_state, "v_available_points");

        let mut total_spent = 0i64;
        for (stat_key, &delta) in deltas {
            if delta <= 0 {
                continue;
            }
            let var_name = format!("v_{stat_key}");
            if !STAT_VARS.contains(&var_name.as_str()) {
                return Err(format!("Unknown stat: {stat_key}"));
            }
            let current = Self::get_var_i64(&self.store.current_state, &var_name);
            if current + delta > max_stat {
                return Err(format!("Stat {stat_key} exceeds max {max_stat}"));
            }
            total_spent += delta;
        }

        if total_spent > available {
            return Err("Not enough available points".to_string());
        }

        for (stat_key, &delta) in deltas {
            if delta <= 0 {
                continue;
            }
            let var_name = format!("v_{stat_key}");
            let current = Self::get_var_i64(&self.store.current_state, &var_name);
            self.store
                .current_state
                .insert(var_name, serde_json::json!(current + delta));
        }

        available -= total_spent;
        self.store
            .current_state
            .insert("v_available_points".to_string(), serde_json::json!(available));
        self.persist();
        Ok(())
    }


    fn parse_legacy_ini_save(raw: &str) -> Option<VarMap> {
        let mut map = VarMap::new();
        for line in raw.lines() {
            let trimmed = line.trim();
            if trimmed.is_empty() || trimmed.starts_with('[') || trimmed.starts_with('#') || trimmed.starts_with(';') {
                continue;
            }
            let Some((raw_k, raw_v)) = trimmed.split_once('=') else {
                continue;
            };
            let k = raw_k.trim();
            let v = raw_v.trim();
            if k.is_empty() {
                continue;
            }
            let mapped_key = match k {
                "available_point" | "available_points" => "v_available_points".to_string(),
                "available_point_aux" => continue,
                "max_stat" => "v_max_stat".to_string(),
                "current_scene" => "v_current_scene".to_string(),
                "strength" => "v_strength".to_string(),
                "speed" | "agility" => "v_agility".to_string(),
                "toughness" => "v_toughness".to_string(),
                "reflexes" => "v_reflexes".to_string(),
                "hearing" => "v_hearing".to_string(),
                "observation" | "perception" => "v_perception".to_string(),
                "ancient_languages" => "v_ancient_languages".to_string(),
                "combat_technique" => "v_combat_technique".to_string(),
                "premonition" => "v_premonition".to_string(),
                "bluff" => "v_bluff".to_string(),
                "magical_sense" => "v_magical_sense".to_string(),
                "aura_hardening" => "v_aura_hardening".to_string(),
                other if other.starts_with("v_") => other.to_string(),
                other => format!("v_{other}"),
            };
            if let Ok(num) = v.parse::<i64>() {
                map.insert(mapped_key, serde_json::json!(num));
            } else {
                map.insert(mapped_key, serde_json::Value::String(v.to_string()));
            }
        }
        if map.is_empty() {
            None
        } else {
            Self::ensure_default_vars(&mut map);
            Some(map)
        }
    }

    /// Auto-detects Export All, Single Save Slot, Achievements, JSON, or Legacy INI save text.
    pub fn import_smart(&mut self, slot: usize, raw: &str) -> Result<String, String> {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            return Err("Empty save input".to_string());
        }
        // 1. Try Export All first (has currentState / saves / achievements map)
        if let Some(decompressed) = lzstring::decompress_from_base64(trimmed) {
            if let Ok(items) = serde_json::from_str::<BTreeMap<String, String>>(&decompressed) {
                if items.contains_key("currentState") || items.keys().any(|k| k.starts_with("save")) {
                    self.import_all(trimmed)?;
                    return Ok("Restored full Magium backup (all saves & achievements)".to_string());
                }
            }
        }
        // 2. Try single save / achievements JSON or LZ-String
        if let Ok(map) = Self::decode_magium_save_object(trimmed) {
            if !map.is_empty() && map.keys().all(|k| k.starts_with("v_ac_")) {
                for (k, v) in map {
                    self.store.achievements.insert(k, v);
                }
                self.persist();
                return Ok("Imported achievements backup".to_string());
            }
            self.import_slot(slot, trimmed)?;
            return Ok(format!("Imported save into Slot {slot}"));
        }
        // 3. Try Legacy Clickteam INI / key=value text format
        if let Some(mut map) = Self::parse_legacy_ini_save(trimmed) {
            let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
            let ach_keys: Vec<String> = map.keys().filter(|k| k.starts_with("v_ac_")).cloned().collect();
            for k in ach_keys {
                if let Some(v) = map.remove(&k) {
                    self.store.achievements.entry(k).or_insert(v);
                }
            }
            let key = format!("save{slot}");
            self.store.saves.insert(
                key,
                SaveSlotRecord {
                    name: format!("Imported Legacy Save — {now}"),
                    date: now,
                    state: map,
                },
            );
            self.persist();
            return Ok(format!("Imported legacy save file into Slot {slot}"));
        }
        Err("Unrecognized save format. Supported: Magium Export All, Slot Save, Achievements, JSON, or Legacy INI.".to_string())
    }

    pub fn mark_stats_intro_seen(&mut self) {
        self.store.settings.stats_intro_seen = true;
        self.persist();
    }

    pub fn activate_cheat_mode(&mut self) {
        self.store
            .current_state
            .insert("v_available_points".to_string(), serde_json::json!(50));
        self.persist();
    }

    pub fn new_game(&mut self) {
        self.store.current_state.clear();
        self.store.history.clear();
        self.store.undo_stack.clear();
        Self::ensure_default_vars(&mut self.store.current_state);
        self.applied_scene_seq += 1;
        self.apply_current_scene_entry();
        self.persist();
    }

    pub fn undo_choice(&mut self) -> Result<(), String> {
        let Some(prev) = self.store.undo_stack.pop() else {
            return Err("Nothing to undo".to_string());
        };
        self.store.current_state = prev;
        Self::ensure_default_vars(&mut self.store.current_state);
        self.store
            .current_state
            .insert("_magium_scene_entered".to_string(), serde_json::json!(1));
        self.last_applied_seq = self.applied_scene_seq;
        let _ = self.store.history.pop();
        self.persist();
        Ok(())
    }

    pub fn jump_to_book(&mut self, book: u32, rose_saved: bool) -> Result<(), String> {
        match book {
            1 => {
                self.new_game();
                Ok(())
            }
            2 => {
                self.store.current_state.clear();
                self.store.history.clear();
                self.store.undo_stack.clear();
                self.store.current_state.insert("v_current_scene".to_string(), serde_json::json!("B2-Ch01a-Intro"));
                self.store.current_state.insert("v_max_stat".to_string(), serde_json::json!(4));
                self.store.current_state.insert("v_available_points".to_string(), serde_json::json!(25));
                self.store.current_state.insert("v_ch11_saved_rose".to_string(), serde_json::json!(if rose_saved { 1 } else { 0 }));
                self.applied_scene_seq += 1;
                self.apply_current_scene_entry();
                self.persist();
                Ok(())
            }
            3 => {
                self.store.current_state.clear();
                self.store.history.clear();
                self.store.undo_stack.clear();
                self.store.current_state.insert("v_current_scene".to_string(), serde_json::json!("B3-Ch01a-Intro"));
                self.store.current_state.insert("v_max_stat".to_string(), serde_json::json!(4));
                self.store.current_state.insert("v_available_points".to_string(), serde_json::json!(35));
                self.store.current_state.insert("v_ch11_saved_rose".to_string(), serde_json::json!(if rose_saved { 1 } else { 0 }));
                self.applied_scene_seq += 1;
                self.apply_current_scene_entry();
                self.persist();
                Ok(())
            }
            _ => Err(format!("Unsupported book number: {book}")),
        }
    }

    pub fn quick_save(&mut self) {
        let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
        let header = self.format_header(&self.current_scene_id());
        let mut state = self.store.current_state.clone();
        state.remove("_magium_scene_entered");
        self.store.quick_save = Some(SaveSlotRecord {
            name: format!("Quick Save — {header}"),
            date: now,
            state,
        });
        self.persist();
    }

    pub fn quick_load(&mut self) -> Result<(), String> {
        let Some(qs) = self.store.quick_save.clone() else {
            return Err("No quick save available yet".to_string());
        };
        self.store.current_state = qs.state;
        self.store.history.clear();
        Self::ensure_default_vars(&mut self.store.current_state);
        self.store
            .current_state
            .insert("_magium_scene_entered".to_string(), serde_json::json!(1));
        self.last_applied_seq = self.applied_scene_seq;
        self.persist();
        Ok(())
    }


    fn parse_legacy_ini_save(raw: &str) -> Option<VarMap> {
        let mut map = VarMap::new();
        for line in raw.lines() {
            let trimmed = line.trim();
            if trimmed.is_empty() || trimmed.starts_with('[') || trimmed.starts_with('#') || trimmed.starts_with(';') {
                continue;
            }
            let Some((raw_k, raw_v)) = trimmed.split_once('=') else {
                continue;
            };
            let k = raw_k.trim();
            let v = raw_v.trim();
            if k.is_empty() {
                continue;
            }
            let mapped_key = match k {
                "available_point" | "available_points" => "v_available_points".to_string(),
                "available_point_aux" => continue,
                "max_stat" => "v_max_stat".to_string(),
                "current_scene" => "v_current_scene".to_string(),
                "strength" => "v_strength".to_string(),
                "speed" | "agility" => "v_agility".to_string(),
                "toughness" => "v_toughness".to_string(),
                "reflexes" => "v_reflexes".to_string(),
                "hearing" => "v_hearing".to_string(),
                "observation" | "perception" => "v_perception".to_string(),
                "ancient_languages" => "v_ancient_languages".to_string(),
                "combat_technique" => "v_combat_technique".to_string(),
                "premonition" => "v_premonition".to_string(),
                "bluff" => "v_bluff".to_string(),
                "magical_sense" => "v_magical_sense".to_string(),
                "aura_hardening" => "v_aura_hardening".to_string(),
                other if other.starts_with("v_") => other.to_string(),
                other => format!("v_{other}"),
            };
            if let Ok(num) = v.parse::<i64>() {
                map.insert(mapped_key, serde_json::json!(num));
            } else {
                map.insert(mapped_key, serde_json::Value::String(v.to_string()));
            }
        }
        if map.is_empty() {
            None
        } else {
            Self::ensure_default_vars(&mut map);
            Some(map)
        }
    }

    /// Auto-detects Export All, Single Save Slot, Achievements, JSON, or Legacy INI save text.
    pub fn import_smart(&mut self, slot: usize, raw: &str) -> Result<String, String> {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            return Err("Empty save input".to_string());
        }
        // 1. Try Export All first (has currentState / saves / achievements map)
        if let Some(decompressed) = lzstring::decompress_from_base64(trimmed) {
            if let Ok(items) = serde_json::from_str::<BTreeMap<String, String>>(&decompressed) {
                if items.contains_key("currentState") || items.keys().any(|k| k.starts_with("save")) {
                    self.import_all(trimmed)?;
                    return Ok("Restored full Magium backup (all saves & achievements)".to_string());
                }
            }
        }
        // 2. Try single save / achievements JSON or LZ-String
        if let Ok(map) = Self::decode_magium_save_object(trimmed) {
            if !map.is_empty() && map.keys().all(|k| k.starts_with("v_ac_")) {
                for (k, v) in map {
                    self.store.achievements.insert(k, v);
                }
                self.persist();
                return Ok("Imported achievements backup".to_string());
            }
            self.import_slot(slot, trimmed)?;
            return Ok(format!("Imported save into Slot {slot}"));
        }
        // 3. Try Legacy Clickteam INI / key=value text format
        if let Some(mut map) = Self::parse_legacy_ini_save(trimmed) {
            let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
            let ach_keys: Vec<String> = map.keys().filter(|k| k.starts_with("v_ac_")).cloned().collect();
            for k in ach_keys {
                if let Some(v) = map.remove(&k) {
                    self.store.achievements.entry(k).or_insert(v);
                }
            }
            let key = format!("save{slot}");
            self.store.saves.insert(
                key,
                SaveSlotRecord {
                    name: format!("Imported Legacy Save — {now}"),
                    date: now,
                    state: map,
                },
            );
            self.persist();
            return Ok(format!("Imported legacy save file into Slot {slot}"));
        }
        Err("Unrecognized save format. Supported: Magium Export All, Slot Save, Achievements, JSON, or Legacy INI.".to_string())
    }

    pub fn save_checkpoint(&mut self) {
        let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
        let header = self.format_header(&self.current_scene_id());
        let mut state = self.store.current_state.clone();
        state.remove("_magium_scene_entered");
        self.store.checkpoint = Some(SaveSlotRecord {
            name: format!("Checkpoint — {header}"),
            date: now,
            state,
        });
        self.persist();
    }

    pub fn load_checkpoint(&mut self) {
        if let Some(cp) = self.store.checkpoint.clone() {
            self.store.current_state = cp.state;
            Self::ensure_default_vars(&mut self.store.current_state);
            self.store
                .current_state
                .insert("_magium_scene_entered".to_string(), serde_json::json!(1));
            self.last_applied_seq = self.applied_scene_seq;
            self.persist();
        }
    }

    pub fn save_slot(&mut self, slot: usize) {
        let key = format!("save{slot}");
        let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
        let header = self.format_header(&self.current_scene_id());
        let mut state = self.store.current_state.clone();
        state.remove("_magium_scene_entered");
        let name = format!("{header} — {now}");
        self.store
            .saves
            .insert(key, SaveSlotRecord { name, date: now, state });
        self.persist();
    }

    pub fn load_slot(&mut self, slot: usize) -> Result<(), String> {
        let key = format!("save{slot}");
        let rec = self
            .store
            .saves
            .get(&key)
            .cloned()
            .ok_or_else(|| format!("Save slot {slot} is empty"))?;
        self.store.current_state = rec.state;
        Self::ensure_default_vars(&mut self.store.current_state);
        self.store
            .current_state
            .insert("_magium_scene_entered".to_string(), serde_json::json!(1));
        self.last_applied_seq = self.applied_scene_seq;
        self.persist();
        Ok(())
    }


    fn parse_legacy_ini_save(raw: &str) -> Option<VarMap> {
        let mut map = VarMap::new();
        for line in raw.lines() {
            let trimmed = line.trim();
            if trimmed.is_empty() || trimmed.starts_with('[') || trimmed.starts_with('#') || trimmed.starts_with(';') {
                continue;
            }
            let Some((raw_k, raw_v)) = trimmed.split_once('=') else {
                continue;
            };
            let k = raw_k.trim();
            let v = raw_v.trim();
            if k.is_empty() {
                continue;
            }
            let mapped_key = match k {
                "available_point" | "available_points" => "v_available_points".to_string(),
                "available_point_aux" => continue,
                "max_stat" => "v_max_stat".to_string(),
                "current_scene" => "v_current_scene".to_string(),
                "strength" => "v_strength".to_string(),
                "speed" | "agility" => "v_agility".to_string(),
                "toughness" => "v_toughness".to_string(),
                "reflexes" => "v_reflexes".to_string(),
                "hearing" => "v_hearing".to_string(),
                "observation" | "perception" => "v_perception".to_string(),
                "ancient_languages" => "v_ancient_languages".to_string(),
                "combat_technique" => "v_combat_technique".to_string(),
                "premonition" => "v_premonition".to_string(),
                "bluff" => "v_bluff".to_string(),
                "magical_sense" => "v_magical_sense".to_string(),
                "aura_hardening" => "v_aura_hardening".to_string(),
                other if other.starts_with("v_") => other.to_string(),
                other => format!("v_{other}"),
            };
            if let Ok(num) = v.parse::<i64>() {
                map.insert(mapped_key, serde_json::json!(num));
            } else {
                map.insert(mapped_key, serde_json::Value::String(v.to_string()));
            }
        }
        if map.is_empty() {
            None
        } else {
            Self::ensure_default_vars(&mut map);
            Some(map)
        }
    }

    /// Auto-detects Export All, Single Save Slot, Achievements, JSON, or Legacy INI save text.
    pub fn import_smart(&mut self, slot: usize, raw: &str) -> Result<String, String> {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            return Err("Empty save input".to_string());
        }
        // 1. Try Export All first (has currentState / saves / achievements map)
        if let Some(decompressed) = lzstring::decompress_from_base64(trimmed) {
            if let Ok(items) = serde_json::from_str::<BTreeMap<String, String>>(&decompressed) {
                if items.contains_key("currentState") || items.keys().any(|k| k.starts_with("save")) {
                    self.import_all(trimmed)?;
                    return Ok("Restored full Magium backup (all saves & achievements)".to_string());
                }
            }
        }
        // 2. Try single save / achievements JSON or LZ-String
        if let Ok(map) = Self::decode_magium_save_object(trimmed) {
            if !map.is_empty() && map.keys().all(|k| k.starts_with("v_ac_")) {
                for (k, v) in map {
                    self.store.achievements.insert(k, v);
                }
                self.persist();
                return Ok("Imported achievements backup".to_string());
            }
            self.import_slot(slot, trimmed)?;
            return Ok(format!("Imported save into Slot {slot}"));
        }
        // 3. Try Legacy Clickteam INI / key=value text format
        if let Some(mut map) = Self::parse_legacy_ini_save(trimmed) {
            let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
            let ach_keys: Vec<String> = map.keys().filter(|k| k.starts_with("v_ac_")).cloned().collect();
            for k in ach_keys {
                if let Some(v) = map.remove(&k) {
                    self.store.achievements.entry(k).or_insert(v);
                }
            }
            let key = format!("save{slot}");
            self.store.saves.insert(
                key,
                SaveSlotRecord {
                    name: format!("Imported Legacy Save — {now}"),
                    date: now,
                    state: map,
                },
            );
            self.persist();
            return Ok(format!("Imported legacy save file into Slot {slot}"));
        }
        Err("Unrecognized save format. Supported: Magium Export All, Slot Save, Achievements, JSON, or Legacy INI.".to_string())
    }

    pub fn rename_slot(&mut self, slot: usize, new_name: String) -> Result<(), String> {
        let key = format!("save{slot}");
        let rec = self
            .store
            .saves
            .get_mut(&key)
            .ok_or_else(|| format!("Save slot {slot} is empty"))?;
        let trimmed = new_name.trim();
        if !trimmed.is_empty() {
            rec.name = trimmed.to_string();
        }
        self.persist();
        Ok(())
    }


    fn parse_legacy_ini_save(raw: &str) -> Option<VarMap> {
        let mut map = VarMap::new();
        for line in raw.lines() {
            let trimmed = line.trim();
            if trimmed.is_empty() || trimmed.starts_with('[') || trimmed.starts_with('#') || trimmed.starts_with(';') {
                continue;
            }
            let Some((raw_k, raw_v)) = trimmed.split_once('=') else {
                continue;
            };
            let k = raw_k.trim();
            let v = raw_v.trim();
            if k.is_empty() {
                continue;
            }
            let mapped_key = match k {
                "available_point" | "available_points" => "v_available_points".to_string(),
                "available_point_aux" => continue,
                "max_stat" => "v_max_stat".to_string(),
                "current_scene" => "v_current_scene".to_string(),
                "strength" => "v_strength".to_string(),
                "speed" | "agility" => "v_agility".to_string(),
                "toughness" => "v_toughness".to_string(),
                "reflexes" => "v_reflexes".to_string(),
                "hearing" => "v_hearing".to_string(),
                "observation" | "perception" => "v_perception".to_string(),
                "ancient_languages" => "v_ancient_languages".to_string(),
                "combat_technique" => "v_combat_technique".to_string(),
                "premonition" => "v_premonition".to_string(),
                "bluff" => "v_bluff".to_string(),
                "magical_sense" => "v_magical_sense".to_string(),
                "aura_hardening" => "v_aura_hardening".to_string(),
                other if other.starts_with("v_") => other.to_string(),
                other => format!("v_{other}"),
            };
            if let Ok(num) = v.parse::<i64>() {
                map.insert(mapped_key, serde_json::json!(num));
            } else {
                map.insert(mapped_key, serde_json::Value::String(v.to_string()));
            }
        }
        if map.is_empty() {
            None
        } else {
            Self::ensure_default_vars(&mut map);
            Some(map)
        }
    }

    /// Auto-detects Export All, Single Save Slot, Achievements, JSON, or Legacy INI save text.
    pub fn import_smart(&mut self, slot: usize, raw: &str) -> Result<String, String> {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            return Err("Empty save input".to_string());
        }
        // 1. Try Export All first (has currentState / saves / achievements map)
        if let Some(decompressed) = lzstring::decompress_from_base64(trimmed) {
            if let Ok(items) = serde_json::from_str::<BTreeMap<String, String>>(&decompressed) {
                if items.contains_key("currentState") || items.keys().any(|k| k.starts_with("save")) {
                    self.import_all(trimmed)?;
                    return Ok("Restored full Magium backup (all saves & achievements)".to_string());
                }
            }
        }
        // 2. Try single save / achievements JSON or LZ-String
        if let Ok(map) = Self::decode_magium_save_object(trimmed) {
            if !map.is_empty() && map.keys().all(|k| k.starts_with("v_ac_")) {
                for (k, v) in map {
                    self.store.achievements.insert(k, v);
                }
                self.persist();
                return Ok("Imported achievements backup".to_string());
            }
            self.import_slot(slot, trimmed)?;
            return Ok(format!("Imported save into Slot {slot}"));
        }
        // 3. Try Legacy Clickteam INI / key=value text format
        if let Some(mut map) = Self::parse_legacy_ini_save(trimmed) {
            let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
            let ach_keys: Vec<String> = map.keys().filter(|k| k.starts_with("v_ac_")).cloned().collect();
            for k in ach_keys {
                if let Some(v) = map.remove(&k) {
                    self.store.achievements.entry(k).or_insert(v);
                }
            }
            let key = format!("save{slot}");
            self.store.saves.insert(
                key,
                SaveSlotRecord {
                    name: format!("Imported Legacy Save — {now}"),
                    date: now,
                    state: map,
                },
            );
            self.persist();
            return Ok(format!("Imported legacy save file into Slot {slot}"));
        }
        Err("Unrecognized save format. Supported: Magium Export All, Slot Save, Achievements, JSON, or Legacy INI.".to_string())
    }

    pub fn delete_slot(&mut self, slot: usize) {
        let key = format!("save{slot}");
        self.store.saves.remove(&key);
        self.persist();
    }

    /* ==================== 100% magium-dev Compatible Save Import / Export ==================== */

    fn decode_magium_save_object(encoded: &str) -> Result<VarMap, String> {
        let trimmed = encoded.trim();
        if let Some(decompressed) = lzstring::decompress_from_base64(trimmed) {
            if let Ok(map) = serde_json::from_str::<VarMap>(&decompressed) {
                return Ok(map);
            }
        }
        // Fallback: plain Base64 JSON (matching magium-dev `atob(save_string)`)
        if let Ok(bytes) = base64::engine::general_purpose::STANDARD.decode(trimmed) {
            if let Ok(txt) = String::from_utf8(bytes) {
                if let Ok(map) = serde_json::from_str::<VarMap>(&txt) {
                    return Ok(map);
                }
            }
        }
        // Fallback: raw JSON
        if let Ok(map) = serde_json::from_str::<VarMap>(trimmed) {
            return Ok(map);
        }
        Err("The given string is not a valid Magium save!".to_string())
    }

    pub fn export_slot(&self, slot: usize) -> Result<String, String> {
        let key = format!("save{slot}");
        let rec = self
            .store
            .saves
            .get(&key)
            .ok_or_else(|| format!("Save slot {slot} is empty"))?;
        let mut obj = rec.state.clone();
        obj.insert("name".to_string(), serde_json::Value::String(rec.name.clone()));
        obj.insert("date".to_string(), serde_json::Value::String(rec.date.clone()));
        let json = serde_json::to_string(&obj).map_err(|e| e.to_string())?;
        Ok(lzstring::compress_to_base64(&json))
    }

    pub fn import_slot(&mut self, slot: usize, encoded: &str) -> Result<(), String> {
        let mut map = Self::decode_magium_save_object(encoded)?;
        let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
        let date = map
            .remove("date")
            .and_then(|v| v.as_str().map(String::from))
            .unwrap_or_else(|| now.clone());
        let name = map
            .remove("name")
            .and_then(|v| v.as_str().map(String::from))
            .unwrap_or_else(|| date.clone());

        // Migrate any embedded achievements to global achievements store (like magium-dev 0.9.4+)
        let ach_keys: Vec<String> = map
            .keys()
            .filter(|k| k.starts_with("v_ac_"))
            .cloned()
            .collect();
        for k in ach_keys {
            if let Some(v) = map.remove(&k) {
                self.store.achievements.entry(k).or_insert(v);
            }
        }

        let key = format!("save{slot}");
        self.store.saves.insert(
            key,
            SaveSlotRecord {
                name,
                date,
                state: map,
            },
        );
        self.persist();
        Ok(())
    }


    fn parse_legacy_ini_save(raw: &str) -> Option<VarMap> {
        let mut map = VarMap::new();
        for line in raw.lines() {
            let trimmed = line.trim();
            if trimmed.is_empty() || trimmed.starts_with('[') || trimmed.starts_with('#') || trimmed.starts_with(';') {
                continue;
            }
            let Some((raw_k, raw_v)) = trimmed.split_once('=') else {
                continue;
            };
            let k = raw_k.trim();
            let v = raw_v.trim();
            if k.is_empty() {
                continue;
            }
            let mapped_key = match k {
                "available_point" | "available_points" => "v_available_points".to_string(),
                "available_point_aux" => continue,
                "max_stat" => "v_max_stat".to_string(),
                "current_scene" => "v_current_scene".to_string(),
                "strength" => "v_strength".to_string(),
                "speed" | "agility" => "v_agility".to_string(),
                "toughness" => "v_toughness".to_string(),
                "reflexes" => "v_reflexes".to_string(),
                "hearing" => "v_hearing".to_string(),
                "observation" | "perception" => "v_perception".to_string(),
                "ancient_languages" => "v_ancient_languages".to_string(),
                "combat_technique" => "v_combat_technique".to_string(),
                "premonition" => "v_premonition".to_string(),
                "bluff" => "v_bluff".to_string(),
                "magical_sense" => "v_magical_sense".to_string(),
                "aura_hardening" => "v_aura_hardening".to_string(),
                other if other.starts_with("v_") => other.to_string(),
                other => format!("v_{other}"),
            };
            if let Ok(num) = v.parse::<i64>() {
                map.insert(mapped_key, serde_json::json!(num));
            } else {
                map.insert(mapped_key, serde_json::Value::String(v.to_string()));
            }
        }
        if map.is_empty() {
            None
        } else {
            Self::ensure_default_vars(&mut map);
            Some(map)
        }
    }

    /// Auto-detects Export All, Single Save Slot, Achievements, JSON, or Legacy INI save text.
    pub fn import_smart(&mut self, slot: usize, raw: &str) -> Result<String, String> {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            return Err("Empty save input".to_string());
        }
        // 1. Try Export All first (has currentState / saves / achievements map)
        if let Some(decompressed) = lzstring::decompress_from_base64(trimmed) {
            if let Ok(items) = serde_json::from_str::<BTreeMap<String, String>>(&decompressed) {
                if items.contains_key("currentState") || items.keys().any(|k| k.starts_with("save")) {
                    self.import_all(trimmed)?;
                    return Ok("Restored full Magium backup (all saves & achievements)".to_string());
                }
            }
        }
        // 2. Try single save / achievements JSON or LZ-String
        if let Ok(map) = Self::decode_magium_save_object(trimmed) {
            if !map.is_empty() && map.keys().all(|k| k.starts_with("v_ac_")) {
                for (k, v) in map {
                    self.store.achievements.insert(k, v);
                }
                self.persist();
                return Ok("Imported achievements backup".to_string());
            }
            self.import_slot(slot, trimmed)?;
            return Ok(format!("Imported save into Slot {slot}"));
        }
        // 3. Try Legacy Clickteam INI / key=value text format
        if let Some(mut map) = Self::parse_legacy_ini_save(trimmed) {
            let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
            let ach_keys: Vec<String> = map.keys().filter(|k| k.starts_with("v_ac_")).cloned().collect();
            for k in ach_keys {
                if let Some(v) = map.remove(&k) {
                    self.store.achievements.entry(k).or_insert(v);
                }
            }
            let key = format!("save{slot}");
            self.store.saves.insert(
                key,
                SaveSlotRecord {
                    name: format!("Imported Legacy Save — {now}"),
                    date: now,
                    state: map,
                },
            );
            self.persist();
            return Ok(format!("Imported legacy save file into Slot {slot}"));
        }
        Err("Unrecognized save format. Supported: Magium Export All, Slot Save, Achievements, JSON, or Legacy INI.".to_string())
    }

    pub fn export_achievements(&self) -> Result<String, String> {
        let json = serde_json::to_string(&self.store.achievements).map_err(|e| e.to_string())?;
        Ok(lzstring::compress_to_base64(&json))
    }

    pub fn import_achievements(&mut self, encoded: &str) -> Result<(), String> {
        let map = Self::decode_magium_save_object(encoded)?;
        self.store.achievements = map;
        self.persist();
        Ok(())
    }


    fn parse_legacy_ini_save(raw: &str) -> Option<VarMap> {
        let mut map = VarMap::new();
        for line in raw.lines() {
            let trimmed = line.trim();
            if trimmed.is_empty() || trimmed.starts_with('[') || trimmed.starts_with('#') || trimmed.starts_with(';') {
                continue;
            }
            let Some((raw_k, raw_v)) = trimmed.split_once('=') else {
                continue;
            };
            let k = raw_k.trim();
            let v = raw_v.trim();
            if k.is_empty() {
                continue;
            }
            let mapped_key = match k {
                "available_point" | "available_points" => "v_available_points".to_string(),
                "available_point_aux" => continue,
                "max_stat" => "v_max_stat".to_string(),
                "current_scene" => "v_current_scene".to_string(),
                "strength" => "v_strength".to_string(),
                "speed" | "agility" => "v_agility".to_string(),
                "toughness" => "v_toughness".to_string(),
                "reflexes" => "v_reflexes".to_string(),
                "hearing" => "v_hearing".to_string(),
                "observation" | "perception" => "v_perception".to_string(),
                "ancient_languages" => "v_ancient_languages".to_string(),
                "combat_technique" => "v_combat_technique".to_string(),
                "premonition" => "v_premonition".to_string(),
                "bluff" => "v_bluff".to_string(),
                "magical_sense" => "v_magical_sense".to_string(),
                "aura_hardening" => "v_aura_hardening".to_string(),
                other if other.starts_with("v_") => other.to_string(),
                other => format!("v_{other}"),
            };
            if let Ok(num) = v.parse::<i64>() {
                map.insert(mapped_key, serde_json::json!(num));
            } else {
                map.insert(mapped_key, serde_json::Value::String(v.to_string()));
            }
        }
        if map.is_empty() {
            None
        } else {
            Self::ensure_default_vars(&mut map);
            Some(map)
        }
    }

    /// Auto-detects Export All, Single Save Slot, Achievements, JSON, or Legacy INI save text.
    pub fn import_smart(&mut self, slot: usize, raw: &str) -> Result<String, String> {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            return Err("Empty save input".to_string());
        }
        // 1. Try Export All first (has currentState / saves / achievements map)
        if let Some(decompressed) = lzstring::decompress_from_base64(trimmed) {
            if let Ok(items) = serde_json::from_str::<BTreeMap<String, String>>(&decompressed) {
                if items.contains_key("currentState") || items.keys().any(|k| k.starts_with("save")) {
                    self.import_all(trimmed)?;
                    return Ok("Restored full Magium backup (all saves & achievements)".to_string());
                }
            }
        }
        // 2. Try single save / achievements JSON or LZ-String
        if let Ok(map) = Self::decode_magium_save_object(trimmed) {
            if !map.is_empty() && map.keys().all(|k| k.starts_with("v_ac_")) {
                for (k, v) in map {
                    self.store.achievements.insert(k, v);
                }
                self.persist();
                return Ok("Imported achievements backup".to_string());
            }
            self.import_slot(slot, trimmed)?;
            return Ok(format!("Imported save into Slot {slot}"));
        }
        // 3. Try Legacy Clickteam INI / key=value text format
        if let Some(mut map) = Self::parse_legacy_ini_save(trimmed) {
            let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
            let ach_keys: Vec<String> = map.keys().filter(|k| k.starts_with("v_ac_")).cloned().collect();
            for k in ach_keys {
                if let Some(v) = map.remove(&k) {
                    self.store.achievements.entry(k).or_insert(v);
                }
            }
            let key = format!("save{slot}");
            self.store.saves.insert(
                key,
                SaveSlotRecord {
                    name: format!("Imported Legacy Save — {now}"),
                    date: now,
                    state: map,
                },
            );
            self.persist();
            return Ok(format!("Imported legacy save file into Slot {slot}"));
        }
        Err("Unrecognized save format. Supported: Magium Export All, Slot Save, Achievements, JSON, or Legacy INI.".to_string())
    }

    pub fn export_all(&self) -> Result<String, String> {
        let mut local_storage: BTreeMap<String, String> = BTreeMap::new();
        let mut cur = self.store.current_state.clone();
        cur.remove("_magium_scene_entered");
        local_storage.insert(
            "currentState".to_string(),
            lzstring::compress_to_base64(&serde_json::to_string(&cur).unwrap()),
        );
        local_storage.insert(
            "achievements".to_string(),
            lzstring::compress_to_base64(&serde_json::to_string(&self.store.achievements).unwrap()),
        );
        if let Some(ref cp) = self.store.checkpoint {
            let mut obj = cp.state.clone();
            obj.insert("name".to_string(), serde_json::Value::String(cp.name.clone()));
            obj.insert("date".to_string(), serde_json::Value::String(cp.date.clone()));
            local_storage.insert(
                "checkpoint".to_string(),
                lzstring::compress_to_base64(&serde_json::to_string(&obj).unwrap()),
            );
        }
        for (k, rec) in &self.store.saves {
            let mut obj = rec.state.clone();
            obj.insert("name".to_string(), serde_json::Value::String(rec.name.clone()));
            obj.insert("date".to_string(), serde_json::Value::String(rec.date.clone()));
            local_storage.insert(
                k.clone(),
                lzstring::compress_to_base64(&serde_json::to_string(&obj).unwrap()),
            );
        }
        let json = serde_json::to_string(&local_storage).map_err(|e| e.to_string())?;
        Ok(lzstring::compress_to_base64(&json))
    }

    pub fn import_all(&mut self, encoded: &str) -> Result<(), String> {
        let trimmed = encoded.trim();
        let decompressed = lzstring::decompress_from_base64(trimmed)
            .ok_or_else(|| "The given string is not a valid Export All save!".to_string())?;
        let items: BTreeMap<String, String> = serde_json::from_str(&decompressed)
            .map_err(|_| "The given string is not a valid Export All save!".to_string())?;

        self.store.saves.clear();
        self.store.checkpoint = None;

        for (k, v) in items {
            if k == "currentState" {
                if let Ok(mut map) = Self::decode_magium_save_object(&v) {
                    Self::ensure_default_vars(&mut map);
                    map.insert("_magium_scene_entered".to_string(), serde_json::json!(1));
                    self.store.current_state = map;
                }
            } else if k == "achievements" {
                if let Ok(map) = Self::decode_magium_save_object(&v) {
                    self.store.achievements = map;
                }
            } else if k == "checkpoint" {
                if let Ok(mut map) = Self::decode_magium_save_object(&v) {
                    let date = map
                        .remove("date")
                        .and_then(|x| x.as_str().map(String::from))
                        .unwrap_or_default();
                    let name = map
                        .remove("name")
                        .and_then(|x| x.as_str().map(String::from))
                        .unwrap_or_else(|| "Checkpoint".to_string());
                    self.store.checkpoint = Some(SaveSlotRecord {
                        name,
                        date,
                        state: map,
                    });
                }
            } else if let Some(slot_str) = k.strip_prefix("save") {
                if let Ok(slot_idx) = slot_str.parse::<usize>() {
                    let _ = self.import_slot(slot_idx, &v);
                }
            }
        }
        self.persist();
        Ok(())
    }

    fn parse_legacy_ini_save(raw: &str) -> Option<VarMap> {
        let mut map = VarMap::new();
        for line in raw.lines() {
            let trimmed = line.trim();
            if trimmed.is_empty() || trimmed.starts_with('[') || trimmed.starts_with('#') || trimmed.starts_with(';') {
                continue;
            }
            let Some((raw_k, raw_v)) = trimmed.split_once('=') else {
                continue;
            };
            let k = raw_k.trim();
            let v = raw_v.trim();
            if k.is_empty() {
                continue;
            }
            let mapped_key = match k {
                "available_point" | "available_points" => "v_available_points".to_string(),
                "available_point_aux" => continue,
                "max_stat" => "v_max_stat".to_string(),
                "current_scene" => "v_current_scene".to_string(),
                "strength" => "v_strength".to_string(),
                "speed" | "agility" => "v_agility".to_string(),
                "toughness" => "v_toughness".to_string(),
                "reflexes" => "v_reflexes".to_string(),
                "hearing" => "v_hearing".to_string(),
                "observation" | "perception" => "v_perception".to_string(),
                "ancient_languages" => "v_ancient_languages".to_string(),
                "combat_technique" => "v_combat_technique".to_string(),
                "premonition" => "v_premonition".to_string(),
                "bluff" => "v_bluff".to_string(),
                "magical_sense" => "v_magical_sense".to_string(),
                "aura_hardening" => "v_aura_hardening".to_string(),
                other if other.starts_with("v_") => other.to_string(),
                other => format!("v_{other}"),
            };
            if let Ok(num) = v.parse::<i64>() {
                map.insert(mapped_key, serde_json::json!(num));
            } else {
                map.insert(mapped_key, serde_json::Value::String(v.to_string()));
            }
        }
        if map.is_empty() {
            None
        } else {
            Self::ensure_default_vars(&mut map);
            Some(map)
        }
    }

    /// Auto-detects Export All, Single Save Slot, Achievements, JSON, or Legacy INI save text.
    pub fn import_smart(&mut self, slot: usize, raw: &str) -> Result<String, String> {
        let trimmed = raw.trim();
        if trimmed.is_empty() {
            return Err("Empty save input".to_string());
        }
        // 1. Try Export All first (has currentState / saves / achievements map)
        if let Some(decompressed) = lzstring::decompress_from_base64(trimmed) {
            if let Ok(items) = serde_json::from_str::<BTreeMap<String, String>>(&decompressed) {
                if items.contains_key("currentState") || items.keys().any(|k| k.starts_with("save")) {
                    self.import_all(trimmed)?;
                    return Ok("Restored full Magium backup (all saves & achievements)".to_string());
                }
            }
        }
        // 2. Try single save / achievements JSON or LZ-String
        if let Ok(map) = Self::decode_magium_save_object(trimmed) {
            if !map.is_empty() && map.keys().all(|k| k.starts_with("v_ac_")) {
                for (k, v) in map {
                    self.store.achievements.insert(k, v);
                }
                self.persist();
                return Ok("Imported achievements backup".to_string());
            }
            self.import_slot(slot, trimmed)?;
            return Ok(format!("Imported save into Slot {slot}"));
        }
        // 3. Try Legacy Clickteam INI / key=value text format
        if let Some(mut map) = Self::parse_legacy_ini_save(trimmed) {
            let now = Utc::now().format("%a, %d %b %Y %H:%M UTC").to_string();
            let ach_keys: Vec<String> = map.keys().filter(|k| k.starts_with("v_ac_")).cloned().collect();
            for k in ach_keys {
                if let Some(v) = map.remove(&k) {
                    self.store.achievements.entry(k).or_insert(v);
                }
            }
            let key = format!("save{slot}");
            self.store.saves.insert(
                key,
                SaveSlotRecord {
                    name: format!("Imported Legacy Save — {now}"),
                    date: now,
                    state: map,
                },
            );
            self.persist();
            return Ok(format!("Imported legacy save file into Slot {slot}"));
        }
        Err("Unrecognized save format. Supported: Magium Export All, Slot Save, Achievements, JSON, or Legacy INI.".to_string())
    }

    pub fn update_settings(&mut self, settings: UserSettings) {
        let valid_font = match settings.font_family.as_str() {
            "serif" | "sans" | "mono" => settings.font_family,
            _ => "serif".to_string(),
        };
        let valid_width = match settings.reading_width.as_str() {
            "compact" | "balanced" | "wide" => settings.reading_width,
            _ => "balanced".to_string(),
        };
        self.store.settings = UserSettings {
            locale: if self.bundles.contains_key(&settings.locale) {
                settings.locale
            } else {
                "en".to_string()
            },
            theme: settings.theme,
            font_scale: settings.font_scale.clamp(0.75, 1.50),
            line_height_scale: settings.line_height_scale.clamp(0.85, 1.45),
            stats_intro_seen: settings.stats_intro_seen,
            font_family: valid_font,
            reading_width: valid_width,
            justify_text: settings.justify_text,
            drop_cap: settings.drop_cap,
            haptics_enabled: settings.haptics_enabled,
            keep_screen_on: settings.keep_screen_on,
            auto_translate_story: settings.auto_translate_story,
        };
        self.persist();
    }

    pub fn build_saves_summary(&self) -> Vec<SaveSlotSummary> {
        (0..SAVE_SLOT_COUNT)
            .map(|i| {
                let key = format!("save{i}");
                if let Some(rec) = self.store.saves.get(&key) {
                    let scene_id = rec
                        .state
                        .get("v_current_scene")
                        .and_then(|v| v.as_str())
                        .unwrap_or("Ch1-Intro1");
                    SaveSlotSummary {
                        index: i,
                        key,
                        occupied: true,
                        name: rec.name.clone(),
                        date: rec.date.clone(),
                        scene_header: self.format_header(scene_id),
                    }
                } else {
                    SaveSlotSummary {
                        index: i,
                        key,
                        occupied: false,
                        name: String::new(),
                        date: String::new(),
                        scene_header: String::new(),
                    }
                }
            })
            .collect()
    }

    pub fn build_achievements_view(&self) -> (Vec<BookAchievementsView>, usize, usize) {
        let ui_bundle = self.active_ui_bundle();
        let ach_bundle = self.active_achievements_bundle();
        let book_tpl = ui_bundle
            .ui
            .get("achievementsMenuBookTemplate")
            .cloned()
            .unwrap_or_else(|| "Book <%= num %>".to_string());
        let ch_tpl = ui_bundle
            .ui
            .get("achievementsMenuChapterTemplate")
            .cloned()
            .unwrap_or_else(|| "Chapter <%= num %>".to_string());

        let mut books = Vec::new();
        let mut grand_unlocked = 0usize;
        let mut grand_total = 0usize;

        for (&book_num, chapters_map) in &ach_bundle.achievements {
            let mut ch_entries: Vec<(u32, &Vec<AchievementDef>)> = chapters_map
                .iter()
                .filter_map(|(ch_key, defs)| {
                    let ch_num_str = ch_key.split("ch").nth(1)?;
                    let ch_num = ch_num_str.parse::<u32>().ok()?;
                    Some((ch_num, defs))
                })
                .collect();
            ch_entries.sort_by_key(|(num, _)| *num);

            let mut chapters = Vec::new();
            let mut book_unlocked = 0usize;
            let mut book_total = 0usize;

            for (ch_num, defs) in ch_entries {
                let mut ch_unlocked = 0usize;
                let mut items = Vec::new();
                for def in defs {
                    let unlocked = Self::get_var_i64(&self.store.achievements, &def.variable) >= 1;
                    if unlocked {
                        ch_unlocked += 1;
                    }
                    items.push(AchievementItemView {
                        title: def.title.clone(),
                        caption: def.caption.clone(),
                        variable: def.variable.clone(),
                        unlocked,
                    });
                }
                let ch_total = items.len();
                book_unlocked += ch_unlocked;
                book_total += ch_total;
                chapters.push(ChapterAchievementsView {
                    chapter_num: ch_num,
                    chapter_label: ch_tpl.replace("<%= num %>", &ch_num.to_string()),
                    unlocked_count: ch_unlocked,
                    total_count: ch_total,
                    items,
                });
            }

            grand_unlocked += book_unlocked;
            grand_total += book_total;
            books.push(BookAchievementsView {
                book_num,
                book_label: book_tpl.replace("<%= num %>", &book_num.to_string()),
                unlocked_count: book_unlocked,
                total_count: book_total,
                chapters,
            });
        }

        (books, grand_unlocked, grand_total)
    }

    pub fn build_full_snapshot(&mut self, triggered_stats_open: bool) -> FullUiSnapshot {
        let scene = self.build_scene_view();
        let stats = self.open_stats_and_build_view(triggered_stats_open);
        let saves = self.build_saves_summary();
        let (achievements_books, total_achievements_unlocked, total_achievements_count) =
            self.build_achievements_view();
        let locales = self
            .locales_meta
            .iter()
            .map(|(code, name)| LocaleOption {
                code: code.clone(),
                name: name.clone(),
            })
            .collect();
        let ui = self.active_ui_bundle().ui.clone();
        let history = self.store.history.clone();

        FullUiSnapshot {
            scene,
            stats,
            saves,
            achievements_books,
            total_achievements_unlocked,
            total_achievements_count,
            settings: self.store.settings.clone(),
            locales,
            ui,
            history,
        }
    }
}
