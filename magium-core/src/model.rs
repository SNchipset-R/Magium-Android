use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum CondOp {
    Gt,
    Lt,
    Ge,
    Le,
    Eq,
    Ne,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Condition {
    AlwaysTrue,
    Compare {
        var_name: String,
        op: CondOp,
        value: i64,
    },
}

/// DNF condition: outer Vec is OR, inner Vec is AND.
pub type ConditionDnf = Vec<Vec<Condition>>;

#[derive(Debug, Clone)]
pub struct SetVar {
    pub name: String,
    pub value: String,
    pub conditions: Option<ConditionDnf>,
}

#[derive(Debug, Clone)]
pub struct SceneAchievement {
    pub text: String,
    pub variable: String,
}

#[derive(Debug, Clone)]
pub struct Paragraph {
    pub text: String,
    pub conditions: Option<ConditionDnf>,
}

#[derive(Debug, Clone)]
pub struct Choice {
    pub text: String,
    pub target: String,
    pub set_variables: BTreeMap<String, String>,
    pub special: Option<String>,
    pub conditions: Option<ConditionDnf>,
}

#[derive(Debug, Clone)]
pub struct Scene {
    pub id: String,
    pub paragraphs: Vec<Paragraph>,
    pub set_variables: Vec<SetVar>,
    pub choices: Vec<Choice>,
    pub achievements: Vec<SceneAchievement>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AchievementDef {
    pub title: String,
    pub caption: String,
    pub chapter: String,
    pub variable: String,
}

/// Persisted variable map (compatible with magium-dev localStorage JSON values: string or int).
pub type VarMap = BTreeMap<String, serde_json::Value>;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SaveSlotRecord {
    pub name: String,
    pub date: String,
    pub state: VarMap,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(default)]
pub struct UserSettings {
    pub locale: String,
    pub theme: String,
    pub font_scale: f32,
    pub line_height_scale: f32,
    pub stats_intro_seen: bool,
    pub font_family: String,
    pub reading_width: String,
    pub justify_text: bool,
    pub drop_cap: bool,
    pub haptics_enabled: bool,
    pub keep_screen_on: bool,
    pub auto_translate_story: bool,
    // Eye Protection Filter
    pub eye_filter_enabled: bool,
    pub eye_filter_strength: f32,
    pub eye_filter_preset: String,
    // Magnifying Pill
    pub magnifier_enabled: bool,
    pub magnifier_zoom: f32,
    pub magnifier_size: String,
    pub magnifier_delay_ms: i32,
    // Battery & Extra Customization
    pub battery_saver_mode: bool,
    pub paragraph_spacing: f32,
    pub choice_style: String,
}

impl Default for UserSettings {
    fn default() -> Self {
        Self {
            locale: "en".to_string(),
            theme: "obsidian-grimoire".to_string(),
            font_scale: 1.0,
            line_height_scale: 1.0,
            stats_intro_seen: false,
            font_family: "serif".to_string(),
            reading_width: "balanced".to_string(),
            justify_text: false,
            drop_cap: true,
            haptics_enabled: true,
            keep_screen_on: false,
            auto_translate_story: true,
            eye_filter_enabled: false,
            eye_filter_strength: 0.25,
            eye_filter_preset: "amber".to_string(),
            magnifier_enabled: true,
            magnifier_zoom: 1.8,
            magnifier_size: "medium".to_string(),
            magnifier_delay_ms: 450,
            battery_saver_mode: false,
            paragraph_spacing: 1.0,
            choice_style: "pillar".to_string(),
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct HistoryEntry {
    pub scene_id: String,
    pub header: String,
    pub choice_text: String,
    pub excerpt: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(default)]
pub struct PersistedStore {
    pub current_state: VarMap,
    pub checkpoint: Option<SaveSlotRecord>,
    pub quick_save: Option<SaveSlotRecord>,
    pub saves: BTreeMap<String, SaveSlotRecord>,
    pub achievements: VarMap,
    pub settings: UserSettings,
    pub history: Vec<HistoryEntry>,
    pub undo_stack: Vec<VarMap>,
}

/* ==================== UI DTOs sent over JNI to Android ==================== */

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct StatCheckBanner {
    pub text: String,
    pub success: bool,
    pub device_locked: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ChoiceView {
    pub index: usize,
    pub text: String,
    pub target: String,
    pub special: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AchievementToast {
    pub title: String,
    pub caption: String,
    pub variable: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SceneView {
    pub id: String,
    pub book: u32,
    pub chapter: u32,
    pub header: String,
    pub checkpoint_reached: bool,
    pub checkpoint_banner: String,
    pub stat_checks: Vec<StatCheckBanner>,
    pub paragraphs: Vec<String>,
    pub choices: Vec<ChoiceView>,
    pub unlocked_achievements: Vec<AchievementToast>,
    pub available_points: i64,
    pub has_checkpoint: bool,
    pub has_quick_save: bool,
    pub can_undo: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct StatEntryView {
    pub key: String,
    pub label: String,
    pub value: i64,
    pub max_value: i64,
    pub category: String, // "physical", "senses", "knowledge", "aura", "magic"
    pub spendable: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct StatsView {
    pub available_points: i64,
    pub max_stat: i64,
    pub stats: Vec<StatEntryView>,
    pub show_aura_stats: bool,
    pub show_magic_stats: bool,
    pub maximized_easter_egg: bool,
    pub stats_intro_seen: bool,
    pub intro_text: String,
    pub example_fail: String,
    pub example_success: String,
    pub unlocked_achievements: Vec<AchievementToast>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SaveSlotSummary {
    pub index: usize,
    pub key: String,
    pub occupied: bool,
    pub name: String,
    pub date: String,
    pub scene_header: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AchievementItemView {
    pub title: String,
    pub caption: String,
    pub variable: String,
    pub unlocked: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ChapterAchievementsView {
    pub chapter_num: u32,
    pub chapter_label: String,
    pub unlocked_count: usize,
    pub total_count: usize,
    pub items: Vec<AchievementItemView>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BookAchievementsView {
    pub book_num: u32,
    pub book_label: String,
    pub unlocked_count: usize,
    pub total_count: usize,
    pub chapters: Vec<ChapterAchievementsView>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct LocaleOption {
    pub code: String,
    pub name: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FullUiSnapshot {
    pub scene: SceneView,
    pub stats: StatsView,
    pub saves: Vec<SaveSlotSummary>,
    pub achievements_books: Vec<BookAchievementsView>,
    pub total_achievements_unlocked: usize,
    pub total_achievements_count: usize,
    pub settings: UserSettings,
    pub locales: Vec<LocaleOption>,
    pub ui: BTreeMap<String, String>,
    pub history: Vec<HistoryEntry>,
}
