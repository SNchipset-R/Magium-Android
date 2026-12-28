import AVFoundation
import CoreImage.CIFilterBuiltins
import SwiftUI
import UIKit

enum MagiumTab: String, CaseIterable, Identifiable {
    case story
    case stats
    case saves
    case crossSave
    case achievements
    case settings

    var id: String { rawValue }

    var title: String {
        switch self {
        case .story: return "Story"
        case .stats: return "Stats"
        case .saves: return "Saves"
        case .crossSave: return "Cross-Save"
        case .achievements: return "Trophies"
        case .settings: return "Settings"
        }
    }

    var icon: String {
        switch self {
        case .story: return "book.fill"
        case .stats: return "sparkles"
        case .saves: return "tray.full.fill"
        case .crossSave: return "wifi"
        case .achievements: return "trophy.fill"
        case .settings: return "slider.horizontal.3"
        }
    }
}

final class MagiumNarrator: NSObject, ObservableObject, AVSpeechSynthesizerDelegate {
    private let synth = AVSpeechSynthesizer()
    @Published var isSpeaking: Bool = false
    @Published var isPaused: Bool = false
    @Published var rate: Float = 0.50

    override init() {
        super.init()
        synth.delegate = self
    }

    func speak(paragraphs: [String], locale: String) {
        stop()
        let text = paragraphs.joined(separator: "\n\n")
        guard !text.isEmpty else { return }
        let utterance = AVSpeechUtterance(string: text)
        utterance.rate = rate
        utterance.voice = AVSpeechSynthesisVoice(language: voiceLang(for: locale))
        isSpeaking = true
        isPaused = false
        synth.speak(utterance)
    }

    func togglePause() {
        if synth.isPaused {
            synth.continueSpeaking()
            isPaused = false
        } else if synth.isSpeaking {
            synth.pauseSpeaking(at: .word)
            isPaused = true
        }
    }

    func stop() {
        if synth.isSpeaking || synth.isPaused {
            synth.stopSpeaking(at: .immediate)
        }
        isSpeaking = false
        isPaused = false
    }

    private func voiceLang(for code: String) -> String {
        switch code {
        case "fr": return "fr-FR"
        case "ar": return "ar-SA"
        case "es": return "es-ES"
        case "de": return "de-DE"
        case "pt": return "pt-BR"
        case "ru": return "ru-RU"
        case "tr": return "tr-TR"
        case "id": return "id-ID"
        case "it": return "it-IT"
        case "ja": return "ja-JP"
        case "ko": return "ko-KR"
        case "zh": return "zh-CN"
        case "pl": return "pl-PL"
        case "hi": return "hi-IN"
        case "ta": return "ta-IN"
        case "te": return "te-IN"
        case "bn": return "bn-IN"
        case "mr": return "mr-IN"
        case "ur": return "ur-PK"
        default: return "en-US"
        }
    }

    func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        DispatchQueue.main.async {
            self.isSpeaking = false
            self.isPaused = false
        }
    }

    func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didCancel utterance: AVSpeechUtterance) {
        DispatchQueue.main.async {
            self.isSpeaking = false
            self.isPaused = false
        }
    }
}

actor MagiumTranslator {
    private var cache: [String: String] = [:]
    private let cacheURL: URL
    private let protectedNames = [
        "Barry", "Daren", "Kate", "Hadrik", "Flower", "Illuna", "Rose",
        "Eiden", "Arraka", "Leila", "Melindra", "Cutthroat Dave", "Tyrath",
        "Varathia", "Magium", "Lessathi", "Banshee", "Stillwater"
    ]

    init(storageDir: URL) {
        self.cacheURL = storageDir.appendingPathComponent("translation_cache.json")
        if let data = try? Data(contentsOf: cacheURL),
           let decoded = try? JSONDecoder().decode([String: String].self, from: data) {
            self.cache = decoded
        }
    }

    func translateBatch(_ texts: [String], to targetLang: String) async -> [String] {
        if targetLang == "en" || targetLang == "fr" || texts.isEmpty {
            return texts
        }
        var results = Array(repeating: "", count: texts.count)
        var missingIndices: [Int] = []
        for (i, text) in texts.enumerated() {
            let key = "\(targetLang)::\(text)"
            if let hit = cache[key] {
                results[i] = hit
            } else {
                missingIndices.append(i)
            }
        }
        guard !missingIndices.isEmpty else { return results }

        await withTaskGroup(of: (Int, String).self) { group in
            for idx in missingIndices {
                let raw = texts[idx]
                group.addTask {
                    let translated = await self.translateSingle(raw, to: targetLang)
                    return (idx, translated)
                }
            }
            for await (idx, translated) in group {
                results[idx] = translated
                cache["\(targetLang)::\(texts[idx])"] = translated
            }
        }
        saveCache()
        return results
    }

    private func translateSingle(_ text: String, to lang: String) async -> String {
        guard !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return text }
        var masked = text
        var tokens: [(String, String)] = []
        for (i, name) in protectedNames.enumerated() {
            if masked.contains(name) {
                let token = "XMAG\(i)X"
                masked = masked.replacingOccurrences(of: name, with: token)
                tokens.append((token, name))
            }
        }
        guard let encoded = masked.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed),
              let url = URL(string: "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=\(lang)&dt=t&q=\(encoded)") else {
            return text
        }
        do {
            let (data, _) = try await URLSession.shared.data(from: url)
            if let root = try JSONSerialization.jsonObject(with: data) as? [Any],
               let sentences = root.first as? [Any] {
                var out = ""
                for item in sentences {
                    if let pair = item as? [Any], let seg = pair.first as? String {
                        out += seg
                    }
                }
                for (token, name) in tokens {
                    out = out.replacingOccurrences(of: token, with: name)
                }
                return out.isEmpty ? text : out
            }
        } catch {
            return text
        }
        return text
    }

    private func saveCache() {
        if let data = try? JSONEncoder().encode(cache) {
            try? data.write(to: cacheURL, options: .atomic)
        }
    }
}

@MainActor
final class MagiumStore: ObservableObject {
    @Published var snapshot: FullUiSnapshot?
    @Published var activeTab: MagiumTab = .story
    @Published var toastMessage: String?
    @Published var isErrorToast: Bool = false
    @Published var sceneScrollTrigger: UUID = UUID()

    // Translated display cache for current scene
    @Published var displayParagraphs: [String] = []
    @Published var displayChoices: [String] = []
    @Published var isTranslating: Bool = false

    // Wi-Fi Cross-Save state
    @Published var lanStatus: LanSyncStatus = .off
    @Published var discoveredPeers: [DiscoveredPeer] = []
    @Published var isScanningPeers: Bool = false
    @Published var isSyncBusy: Bool = false

    let narrator = MagiumNarrator()
    private var translator: MagiumTranslator
    private var lanPollTimer: Timer?
    private var toastTask: Task<Void, Never>?
    private let decoder = JSONDecoder()

    var palette: MagiumPalette {
        MagiumThemes.palette(for: snapshot?.settings.theme ?? "obsidian-grimoire")
    }

    init() {
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        self.translator = MagiumTranslator(storageDir: docs)
        let dirPath = docs.path
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi {
            dirPath.withCString { magium_init($0) }
        }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    private func callFfi<T: Decodable>(_ block: () -> UnsafeMutablePointer<CChar>?) -> FfiEnvelope<T>? {
        guard let ptr = block() else { return nil }
        defer { magium_free_string(ptr) }
        let jsonStr = String(cString: ptr)
        guard let data = jsonStr.data(using: .utf8) else { return nil }
        return try? decoder.decode(FfiEnvelope<T>.self, from: data)
    }

    private func applySnapshot(_ snap: FullUiSnapshot, scrollToTop: Bool) {
        let sceneChanged = snapshot?.scene.id != snap.scene.id
        let localeChanged = snapshot?.settings.locale != snap.settings.locale
            || snapshot?.settings.auto_translate_story != snap.settings.auto_translate_story
        self.snapshot = snap
        UIApplication.shared.isIdleTimerDisabled = snap.settings.keep_screen_on

        if sceneChanged || localeChanged || displayParagraphs.isEmpty {
            displayParagraphs = snap.scene.paragraphs
            displayChoices = snap.scene.choices.map(\.text)
            if sceneChanged {
                narrator.stop()
            }
            refreshTranslation(for: snap)
        }
        if scrollToTop || sceneChanged {
            sceneScrollTrigger = UUID()
        }
        if let ach = snap.scene.unlocked_achievements.first {
            showToast("Achievement Unlocked: \(ach.title)", isError: false)
        }
    }

    private func refreshTranslation(for snap: FullUiSnapshot) {
        let lang = snap.settings.locale
        guard snap.settings.auto_translate_story, lang != "en", lang != "fr" else {
            isTranslating = false
            return
        }
        let targetSceneId = snap.scene.id
        let paras = snap.scene.paragraphs
        let choices = snap.scene.choices.map(\.text)
        isTranslating = true
        Task {
            async let tParas = translator.translateBatch(paras, to: lang)
            async let tChoices = translator.translateBatch(choices, to: lang)
            let (pOut, cOut) = await (tParas, tChoices)
            if self.snapshot?.scene.id == targetSceneId && self.snapshot?.settings.locale == lang {
                self.displayParagraphs = pOut
                self.displayChoices = cOut
                self.isTranslating = false
            }
        }
    }

    func showToast(_ message: String, isError: Bool = false) {
        toastTask?.cancel()
        toastMessage = message
        isErrorToast = isError
        if snapshot?.settings.haptics_enabled ?? true {
            let gen = UINotificationFeedbackGenerator()
            gen.notificationOccurred(isError ? .error : .success)
        }
        toastTask = Task {
            try? await Task.sleep(nanoseconds: 3_000_000_000)
            if !Task.isCancelled {
                self.toastMessage = nil
            }
        }
    }

    private func lightHaptic() {
        if snapshot?.settings.haptics_enabled ?? true {
            UIImpactFeedbackGenerator(style: .light).impactOccurred()
        }
    }

    // ==================== GAME ACTIONS ====================

    func choose(_ index: Int) {
        lightHaptic()
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_choose(Int32(index)) }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
            if res?.navigate_to == "stats" {
                activeTab = .stats
            }
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    func applyStats(_ deltas: [String: Int]) {
        guard let data = try? JSONEncoder().encode(deltas),
              let str = String(data: data, encoding: .utf8) else { return }
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi {
            str.withCString { magium_apply_stats($0) }
        }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: false)
            showToast("Stats upgraded!")
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    func markStatsIntroSeen() {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_mark_stats_intro_seen() }
        if let snap = res?.data { applySnapshot(snap, scrollToTop: false) }
    }

    func undoChoice() {
        lightHaptic()
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_undo_choice() }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
            showToast("Undid last choice")
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    func quickSave() {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_quick_save() }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: false)
            showToast("Quick Saved")
        }
    }

    func quickLoad() {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_quick_load() }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
            activeTab = .story
            showToast("Loaded Quick Save")
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    func loadCheckpoint() {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_load_checkpoint() }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
            activeTab = .story
            showToast("Loaded Checkpoint")
        }
    }

    func newGame() {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_new_game() }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
            activeTab = .story
            showToast("Started New Adventure")
        }
    }

    func jumpToBook(_ book: Int, roseSaved: Bool) {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi {
            magium_jump_to_book(Int32(book), roseSaved ? 1 : 0)
        }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
            activeTab = .story
            showToast("Jumped to Book \(book)")
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    func saveSlot(_ slot: Int) {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_save_slot(Int32(slot)) }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: false)
            showToast("Saved to Slot \(slot + 1)")
        }
    }

    func loadSlot(_ slot: Int) {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_load_slot(Int32(slot)) }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
            activeTab = .story
            showToast("Loaded Slot \(slot + 1)")
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    func renameSlot(_ slot: Int, name: String) {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi {
            name.withCString { magium_rename_slot(Int32(slot), $0) }
        }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: false)
            showToast("Renamed Slot \(slot + 1)")
        }
    }

    func deleteSlot(_ slot: Int) {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_delete_slot(Int32(slot)) }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: false)
            showToast("Cleared Slot \(slot + 1)")
        }
    }

    func exportAllCode() -> String? {
        let res: FfiEnvelope<String>? = callFfi { magium_export_all() }
        if let code = res?.data { return code }
        if let err = res?.error { showToast(err, isError: true) }
        return nil
    }

    func exportSlotCode(_ slot: Int) -> String? {
        let res: FfiEnvelope<String>? = callFfi { magium_export_slot(Int32(slot)) }
        return res?.data
    }

    func importSmart(_ raw: String, targetSlot: Int = 0) {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            showToast("Paste a save code or select a .magium file first", isError: true)
            return
        }
        // Try full cross-save bundle first; fall back to smart slot/INI import
        let allRes: FfiEnvelope<FullUiSnapshot>? = callFfi {
            trimmed.withCString { magium_import_all($0) }
        }
        if let snap = allRes?.data {
            applySnapshot(snap, scrollToTop: true)
            showToast("Imported full cross-save bundle (all slots & achievements)!")
            return
        }
        let smartRes: FfiEnvelope<FullUiSnapshot>? = callFfi {
            trimmed.withCString { magium_import_smart(Int32(targetSlot), $0) }
        }
        if let snap = smartRes?.data {
            applySnapshot(snap, scrollToTop: false)
            showToast(smartRes?.navigate_to ?? "Save imported successfully!")
        } else {
            showToast(smartRes?.error ?? "Unrecognized save format", isError: true)
        }
    }

    func updateSettings(_ mutate: (inout UserSettings) -> Void) {
        guard var current = snapshot?.settings else { return }
        mutate(&current)
        guard let data = try? JSONEncoder().encode(current),
              let str = String(data: data, encoding: .utf8) else { return }
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi {
            str.withCString { magium_update_settings($0) }
        }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: false)
        }
    }

    func activateCheatMode() {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_activate_cheat_mode() }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: false)
            showToast("Arcane Cheat Mode Activated!")
        }
    }

    // ==================== WI-FI CROSS-SAVE ====================

    func startLanServer() {
        let name = UIDevice.current.name
        let res: FfiEnvelope<LanSyncStatus>? = callFfi {
            name.withCString { magium_lan_start($0) }
        }
        if let st = res?.data {
            lanStatus = st
            startLanPolling()
            showToast("Wi-Fi Cross-Save Active at \(st.url)")
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    func stopLanServer() {
        lanPollTimer?.invalidate()
        lanPollTimer = nil
        let res: FfiEnvelope<LanSyncStatus>? = callFfi { magium_lan_stop() }
        lanStatus = res?.data ?? .off
    }

    private func startLanPolling() {
        lanPollTimer?.invalidate()
        lanPollTimer = Timer.scheduledTimer(withTimeInterval: 1.0, repeats: true) { [weak self] _ in
            Task { @MainActor in
                self?.refreshLanStatus()
            }
        }
    }

    func refreshLanStatus() {
        let res: FfiEnvelope<LanSyncStatus>? = callFfi { magium_lan_status() }
        if let st = res?.data {
            lanStatus = st
        }
    }

    func applyReceivedLanSaves() {
        let res: FfiEnvelope<FullUiSnapshot>? = callFfi { magium_lan_apply_received() }
        if let snap = res?.data {
            applySnapshot(snap, scrollToTop: true)
            refreshLanStatus()
            showToast(res?.navigate_to ?? "Applied saves received over Wi-Fi!")
        } else if let err = res?.error {
            showToast(err, isError: true)
        }
    }

    func scanForLanPeers() {
        guard !isScanningPeers else { return }
        isScanningPeers = true
        Task.detached(priority: .userInitiated) {
            let ptr = magium_lan_discover(1400)
            var found: [DiscoveredPeer] = []
            if let p = ptr {
                let s = String(cString: p)
                magium_free_string(p)
                if let d = s.data(using: .utf8),
                   let env = try? JSONDecoder().decode(FfiEnvelope<[DiscoveredPeer]>.self, from: d),
                   let list = env.data {
                    found = list
                }
            }
            await MainActor.run {
                self.discoveredPeers = found
                self.isScanningPeers = false
                if found.isEmpty {
                    self.showToast("No other Magium Wi-Fi servers found yet — enter IP manually or start server on the other device.", isError: false)
                }
            }
        }
    }

    func pullFromLanPeer(host: String, port: Int, pin: String) {
        guard !isSyncBusy else { return }
        isSyncBusy = true
        Task.detached(priority: .userInitiated) {
            let ptr: UnsafeMutablePointer<CChar>? = host.withCString { h in
                pin.withCString { p in magium_lan_pull(h, Int32(port), p) }
            }
            var decoded: FfiEnvelope<FullUiSnapshot>?
            if let p = ptr {
                let s = String(cString: p)
                magium_free_string(p)
                if let d = s.data(using: .utf8) {
                    decoded = try? JSONDecoder().decode(FfiEnvelope<FullUiSnapshot>.self, from: d)
                }
            }
            await MainActor.run {
                self.isSyncBusy = false
                if let snap = decoded?.data {
                    self.applySnapshot(snap, scrollToTop: true)
                    self.showToast(decoded?.navigate_to ?? "Pulled saves over Wi-Fi!")
                } else {
                    self.showToast(decoded?.error ?? "Wi-Fi pull failed", isError: true)
                }
            }
        }
    }

    func pushToLanPeer(host: String, port: Int, pin: String) {
        guard !isSyncBusy else { return }
        isSyncBusy = true
        Task.detached(priority: .userInitiated) {
            let ptr: UnsafeMutablePointer<CChar>? = host.withCString { h in
                pin.withCString { p in magium_lan_push(h, Int32(port), p) }
            }
            var decoded: FfiEnvelope<String>?
            if let p = ptr {
                let s = String(cString: p)
                magium_free_string(p)
                if let d = s.data(using: .utf8) {
                    decoded = try? JSONDecoder().decode(FfiEnvelope<String>.self, from: d)
                }
            }
            await MainActor.run {
                self.isSyncBusy = false
                if let msg = decoded?.data {
                    self.showToast(msg)
                } else {
                    self.showToast(decoded?.error ?? "Wi-Fi push failed", isError: true)
                }
            }
        }
    }

    func makeQRCode(for string: String) -> UIImage? {
        let context = CIContext()
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(string.utf8)
        filter.correctionLevel = "M"
        guard let output = filter.outputImage else { return nil }
        let scaled = output.transformed(by: CGAffineTransform(scaleX: 8, y: 8))
        guard let cgImage = context.createCGImage(scaled, from: scaled.extent) else { return nil }
        return UIImage(cgImage: cgImage)
    }
}
