import SwiftUI

struct SettingsView: View {
    @EnvironmentObject var store: MagiumStore
    @Environment(\.horizontalSizeClass) private var hSizeClass
    @State private var confirmNewGame = false
    @State private var secretTaps = 0

    var body: some View {
        let pal = store.palette
        guard let snap = store.snapshot else {
            return AnyView(ProgressView().tint(pal.gold))
        }
        let s = snap.settings
        let themeCols = hSizeClass == .regular
            ? [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())]
            : [GridItem(.flexible()), GridItem(.flexible())]

        return AnyView(
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    Text("Settings & Appearance")
                        .font(.title.weight(.bold))
                        .foregroundColor(pal.textPrimary)

                    // 1. 10 Magium Themes
                    sectionCard("Theme (10 Presets)", icon: "paintpalette.fill", pal: pal) {
                        LazyVGrid(columns: themeCols, spacing: 10) {
                            ForEach(MagiumThemes.all) { t in
                                let selected = s.theme == t.id
                                Button {
                                    store.updateSettings { $0.theme = t.id }
                                } label: {
                                    VStack(alignment: .leading, spacing: 6) {
                                        HStack(spacing: 6) {
                                            Circle().fill(t.background).frame(width: 16, height: 16)
                                                .overlay(Circle().stroke(t.border, lineWidth: 1))
                                            Circle().fill(t.gold).frame(width: 16, height: 16)
                                            Spacer()
                                            if selected {
                                                Image(systemName: "checkmark.circle.fill")
                                                    .foregroundColor(t.gold)
                                                    .font(.caption)
                                            }
                                        }
                                        Text(t.displayName)
                                            .font(.caption.weight(.bold))
                                            .foregroundColor(t.textPrimary)
                                            .lineLimit(1)
                                    }
                                    .padding(10)
                                    .background(t.surface)
                                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(selected ? t.gold : t.border, lineWidth: selected ? 2 : 1))
                                    .clipShape(RoundedRectangle(cornerRadius: 12))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }

                    // 2. Language & Auto-Translation
                    sectionCard("Language (20 Languages)", icon: "globe", pal: pal) {
                        Picker("Language", selection: Binding(
                            get: { s.locale },
                            set: { v in store.updateSettings { $0.locale = v } }
                        )) {
                            ForEach(snap.locales) { loc in
                                Text(loc.name).tag(loc.code)
                            }
                        }
                        .pickerStyle(.menu)
                        .tint(pal.gold)

                        Toggle("Auto-Translate Story & Choices", isOn: Binding(
                            get: { s.auto_translate_story },
                            set: { v in store.updateSettings { $0.auto_translate_story = v } }
                        ))
                        .tint(pal.gold)
                        .foregroundColor(pal.textPrimary)
                    }

                    // 3. Typography & iPad Reading Layout
                    sectionCard("Typography & iPad Reading", icon: "textformat", pal: pal) {
                        Picker("Font Family", selection: Binding(
                            get: { s.font_family },
                            set: { v in store.updateSettings { $0.font_family = v } }
                        )) {
                            Text("Classic Serif").tag("serif")
                            Text("Book Serif").tag("book")
                            Text("Modern Sans").tag("sans")
                            Text("Clean Round").tag("rounded")
                            Text("Condensed").tag("condensed")
                            Text("Typewriter").tag("typewriter")
                        }
                        .pickerStyle(.segmented)

                        sliderRow("Font Size: \(Int(s.font_scale * 100))%", value: Binding(
                            get: { Double(s.font_scale) },
                            set: { v in store.updateSettings { $0.font_scale = Float(v) } }
                        ), range: 0.8...1.6, pal: pal)

                        sliderRow("Line Spacing: \(Int(s.line_height_scale * 100))%", value: Binding(
                            get: { Double(s.line_height_scale) },
                            set: { v in store.updateSettings { $0.line_height_scale = Float(v) } }
                        ), range: 0.8...1.5, pal: pal)

                        sliderRow("Paragraph Gap: \(Int(s.paragraph_spacing * 100))%", value: Binding(
                            get: { Double(s.paragraph_spacing) },
                            set: { v in store.updateSettings { $0.paragraph_spacing = Float(v) } }
                        ), range: 0.7...1.6, pal: pal)

                        Picker("iPad Column Width", selection: Binding(
                            get: { s.reading_width },
                            set: { v in store.updateSettings { $0.reading_width = v } }
                        )) {
                            Text("Narrow").tag("narrow")
                            Text("Balanced").tag("balanced")
                            Text("Wide").tag("wide")
                        }
                        .pickerStyle(.segmented)

                        Toggle("Drop Cap First Letter", isOn: Binding(
                            get: { s.drop_cap },
                            set: { v in store.updateSettings { $0.drop_cap = v } }
                        ))
                        .tint(pal.gold)
                        .foregroundColor(pal.textPrimary)

                        Toggle("Keep Screen Awake", isOn: Binding(
                            get: { s.keep_screen_on },
                            set: { v in store.updateSettings { $0.keep_screen_on = v } }
                        ))
                        .tint(pal.gold)
                        .foregroundColor(pal.textPrimary)

                        Toggle("Haptic Feedback", isOn: Binding(
                            get: { s.haptics_enabled },
                            set: { v in store.updateSettings { $0.haptics_enabled = v } }
                        ))
                        .tint(pal.gold)
                        .foregroundColor(pal.textPrimary)
                    }

                    // 4. Eye Protection Filter
                    sectionCard("Eye Protection Filter", icon: "sun.max.fill", pal: pal) {
                        Toggle("Enable Warm Blue-Light Filter", isOn: Binding(
                            get: { s.eye_filter_enabled },
                            set: { v in store.updateSettings { $0.eye_filter_enabled = v } }
                        ))
                        .tint(pal.gold)
                        .foregroundColor(pal.textPrimary)

                        if s.eye_filter_enabled {
                            Picker("Preset", selection: Binding(
                                get: { s.eye_filter_preset },
                                set: { v in store.updateSettings { $0.eye_filter_preset = v } }
                            )) {
                                Text("Amber").tag("amber")
                                Text("Warm").tag("warm")
                                Text("Sepia").tag("sepia")
                                Text("Night Dim").tag("night-dim")
                            }
                            .pickerStyle(.segmented)

                            sliderRow("Filter Strength: \(Int(s.eye_filter_strength * 100))%", value: Binding(
                                get: { Double(s.eye_filter_strength) },
                                set: { v in store.updateSettings { $0.eye_filter_strength = Float(v) } }
                            ), range: 0.1...0.6, pal: pal)
                        }
                    }

                    // 5. Adventure Management & About
                    sectionCard("Adventure & About", icon: "wand.and.stars", pal: pal) {
                        Button(role: .destructive) {
                            confirmNewGame = true
                        } label: {
                            Label("Start New Game (Book 1, Chapter 1)", systemImage: "arrow.counterclockwise")
                                .font(.subheadline.weight(.bold))
                                .foregroundColor(pal.failure)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(pal.failureContainer)
                                .clipShape(Capsule())
                        }

                        VStack(alignment: .leading, spacing: 4) {
                            Text("Magium iPad & iOS Edition v2.4.0 — By SNchipset")
                                .font(.caption.weight(.bold))
                                .foregroundColor(pal.gold)
                            Text("In Memory of Cristian Mihailescu. Powered by magium-core (Rust) + Native SwiftUI.")
                                .font(.caption)
                                .foregroundColor(pal.textSecondary)
                        }
                        .padding(.top, 6)
                        .onTapGesture {
                            secretTaps += 1
                            if secretTaps >= 7 {
                                secretTaps = 0
                                store.activateCheatMode()
                            }
                        }
                    }
                }
                .padding(hSizeClass == .regular ? 32 : 18)
                .padding(.bottom, 100)
                .frame(maxWidth: 960)
                .frame(maxWidth: .infinity)
            }
            .background(pal.background)
            .alert("Start New Game?", isPresented: $confirmNewGame) {
                Button("New Game", role: .destructive) { store.newGame() }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Your saved slots and achievements remain safe, but your current unsaved progress will reset to Book 1, Chapter 1.")
            }
        )
    }

    private func sectionCard<Content: View>(
        _ title: String,
        icon: String,
        pal: MagiumPalette,
        @ViewBuilder content: () -> Content
    ) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            Label(title, systemImage: icon)
                .font(.headline)
                .foregroundColor(pal.gold)
            content()
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(pal.surface)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(pal.border, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    private func sliderRow(_ label: String, value: Binding<Double>, range: ClosedRange<Double>, pal: MagiumPalette) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label)
                .font(.caption)
                .foregroundColor(pal.textSecondary)
            Slider(value: value, in: range, step: 0.05)
                .tint(pal.gold)
        }
    }
}
