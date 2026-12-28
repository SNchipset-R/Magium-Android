import Foundation

struct FfiEnvelope<T: Decodable>: Decodable {
    let ok: Bool
    let data: T?
    let error: String?
    let navigate_to: String?
}

struct UserSettings: Codable, Equatable {
    var locale: String
    var theme: String
    var font_scale: Float
    var line_height_scale: Float
    var stats_intro_seen: Bool
    var font_family: String
    var reading_width: String
    var justify_text: Bool
    var drop_cap: Bool
    var haptics_enabled: Bool
    var keep_screen_on: Bool
    var auto_translate_story: Bool
    var eye_filter_enabled: Bool
    var eye_filter_strength: Float
    var eye_filter_preset: String
    var magnifier_enabled: Bool
    var magnifier_zoom: Float
    var magnifier_size: String
    var magnifier_delay_ms: Int
    var battery_saver_mode: Bool
    var paragraph_spacing: Float
    var choice_style: String
}

struct StatCheckBanner: Codable, Identifiable, Equatable {
    var id: String { "\(text)-\(success)-\(device_locked)" }
    let text: String
    let success: Bool
    let device_locked: Bool
}

struct ChoiceView: Codable, Identifiable, Equatable {
    var id: Int { index }
    let index: Int
    let text: String
    let target: String
    let special: String?
}

struct AchievementToast: Codable, Identifiable, Equatable {
    var id: String { variable }
    let title: String
    let caption: String
    let variable: String
}

struct SceneViewDTO: Codable, Equatable {
    let id: String
    let book: Int
    let chapter: Int
    let header: String
    let checkpoint_reached: Bool
    let checkpoint_banner: String
    let stat_checks: [StatCheckBanner]
    let paragraphs: [String]
    let choices: [ChoiceView]
    let unlocked_achievements: [AchievementToast]
    let available_points: Int
    let has_checkpoint: Bool
    let has_quick_save: Bool
    let can_undo: Bool
}

struct StatEntryView: Codable, Identifiable, Equatable {
    var id: String { key }
    let key: String
    let label: String
    let value: Int
    let max_value: Int
    let category: String
    let spendable: Bool
}

struct StatsViewDTO: Codable, Equatable {
    let available_points: Int
    let max_stat: Int
    let stats: [StatEntryView]
    let show_aura_stats: Bool
    let show_magic_stats: Bool
    let maximized_easter_egg: Bool
    let stats_intro_seen: Bool
    let intro_text: String
    let example_fail: String
    let example_success: String
    let unlocked_achievements: [AchievementToast]
}

struct SaveSlotSummary: Codable, Identifiable, Equatable {
    var id: Int { index }
    let index: Int
    let key: String
    let occupied: Bool
    let name: String
    let date: String
    let scene_header: String
}

struct AchievementItemView: Codable, Identifiable, Equatable {
    var id: String { variable }
    let title: String
    let caption: String
    let variable: String
    let unlocked: Bool
}

struct ChapterAchievementsView: Codable, Identifiable, Equatable {
    var id: Int { chapter_num }
    let chapter_num: Int
    let chapter_label: String
    let unlocked_count: Int
    let total_count: Int
    let items: [AchievementItemView]
}

struct BookAchievementsView: Codable, Identifiable, Equatable {
    var id: Int { book_num }
    let book_num: Int
    let book_label: String
    let unlocked_count: Int
    let total_count: Int
    let chapters: [ChapterAchievementsView]
}

struct LocaleOption: Codable, Identifiable, Equatable {
    var id: String { code }
    let code: String
    let name: String
}

struct HistoryEntry: Codable, Identifiable, Equatable {
    var id: String { "\(scene_id)-\(choice_text.prefix(16))" }
    let scene_id: String
    let header: String
    let choice_text: String
    let excerpt: String
}

struct FullUiSnapshot: Codable, Equatable {
    let scene: SceneViewDTO
    let stats: StatsViewDTO
    let saves: [SaveSlotSummary]
    let achievements_books: [BookAchievementsView]
    let total_achievements_unlocked: Int
    let total_achievements_count: Int
    let settings: UserSettings
    let locales: [LocaleOption]
    let ui: [String: String]
    let history: [HistoryEntry]
}

struct LanSyncStatus: Codable, Equatable {
    let running: Bool
    let ip: String
    let port: Int
    let pin: String
    let url: String
    let device_name: String
    let last_event: String
    let received_payload_pending: Bool

    static let off = LanSyncStatus(
        running: false, ip: "", port: 0, pin: "", url: "",
        device_name: "", last_event: "Off", received_payload_pending: false
    )
}

struct DiscoveredPeer: Codable, Identifiable, Equatable {
    var id: String { "\(ip):\(port)" }
    let device_name: String
    let ip: String
    let port: Int
}
