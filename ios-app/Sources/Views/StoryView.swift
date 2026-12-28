import SwiftUI

struct StoryView: View {
    @EnvironmentObject var store: MagiumStore
    @Environment(\.horizontalSizeClass) private var hSizeClass
    @State private var showHistory = false
    @State private var showTypographyPopover = false

    private var readingMaxWidth: CGFloat {
        let widthMode = store.snapshot?.settings.reading_width ?? "balanced"
        if hSizeClass == .compact { return .infinity }
        switch widthMode {
        case "narrow": return 620
        case "wide": return 960
        default: return 760
        }
    }

    var body: some View {
        let pal = store.palette
        guard let snap = store.snapshot else {
            return AnyView(ProgressView().tint(pal.gold))
        }
        let settings = snap.settings
        let baseFontSize = CGFloat(18.0 * settings.font_scale)
        let lineSpacing = CGFloat(8.0 * settings.line_height_scale)
        let paraSpacing = CGFloat(16.0 * settings.paragraph_spacing)

        return AnyView(
            VStack(spacing: 0) {
                // Sleek iPad Top Reading Header Bar
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(snap.scene.header)
                            .font(MagiumThemes.storyFont(family: "serif", size: hSizeClass == .regular ? 18 : 15, weight: .bold))
                            .foregroundColor(pal.gold)
                            .lineLimit(1)
                        if store.isTranslating {
                            Text("Translating…")
                                .font(.caption2)
                                .foregroundColor(pal.textSecondary)
                        }
                    }

                    Spacer()

                    // Quick Action Pill Bar (Undo / Quick Save / Quick Load / Narrator / Aa / History)
                    HStack(spacing: 8) {
                        headerIconButton("arrow.uturn.backward", label: "Undo", enabled: snap.scene.can_undo, pal: pal) {
                            store.undoChoice()
                        }
                        .keyboardShortcut("z", modifiers: .command)

                        headerIconButton("bolt.fill", label: "Quick Save", enabled: true, pal: pal) {
                            store.quickSave()
                        }
                        .keyboardShortcut("s", modifiers: .command)

                        headerIconButton("arrow.clockwise", label: "Quick Load", enabled: snap.scene.has_quick_save, pal: pal) {
                            store.quickLoad()
                        }
                        .keyboardShortcut("l", modifiers: .command)

                        headerIconButton(
                            store.narrator.isSpeaking ? (store.narrator.isPaused ? "play.fill" : "pause.fill") : "speaker.wave.2.fill",
                            label: "Narrator",
                            enabled: true,
                            highlighted: store.narrator.isSpeaking,
                            pal: pal
                        ) {
                            if store.narrator.isSpeaking {
                                store.narrator.togglePause()
                            } else {
                                store.narrator.speak(paragraphs: store.displayParagraphs, locale: settings.locale)
                            }
                        }

                        if store.narrator.isSpeaking {
                            headerIconButton("stop.fill", label: "Stop", enabled: true, pal: pal) {
                                store.narrator.stop()
                            }
                        }

                        headerIconButton("textformat.size", label: "Aa", enabled: true, pal: pal) {
                            showTypographyPopover.toggle()
                        }
                        .popover(isPresented: $showTypographyPopover) {
                            QuickReadingPopover()
                                .environmentObject(store)
                                .frame(width: 320)
                        }

                        headerIconButton("clock.arrow.circlepath", label: "History", enabled: !snap.history.isEmpty, pal: pal) {
                            showHistory = true
                        }
                    }
                }
                .padding(.horizontal, hSizeClass == .regular ? 28 : 16)
                .padding(.vertical, 12)
                .background(pal.surface.opacity(0.95))
                .overlay(Rectangle().fill(pal.border).frame(height: 1), alignment: .bottom)

                // Main Scrollable Book Page
                ScrollViewReader { proxy in
                    ScrollView {
                        VStack(alignment: .leading, spacing: paraSpacing) {
                            Color.clear.frame(height: 1).id("TOP_ANCHOR")

                            // Checkpoint banner
                            if snap.scene.checkpoint_reached && !snap.scene.checkpoint_banner.isEmpty {
                                HStack(spacing: 10) {
                                    Image(systemName: "bookmark.fill")
                                        .foregroundColor(pal.gold)
                                    Text(snap.scene.checkpoint_banner)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(pal.gold)
                                }
                                .padding(14)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(pal.goldSoft)
                                .overlay(RoundedRectangle(cornerRadius: 14).stroke(pal.borderAccent, lineWidth: 1))
                                .clipShape(RoundedRectangle(cornerRadius: 14))
                            }

                            // Stat Check Result Banners
                            ForEach(snap.scene.stat_checks) { check in
                                HStack(spacing: 10) {
                                    Image(systemName: check.success ? "checkmark.seal.fill" : "xmark.octagon.fill")
                                        .foregroundColor(check.success ? pal.success : pal.failure)
                                    Text(check.text)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(check.success ? pal.success : pal.failure)
                                }
                                .padding(14)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(check.success ? pal.successContainer : pal.failureContainer)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 14)
                                        .stroke((check.success ? pal.success : pal.failure).opacity(0.45), lineWidth: 1)
                                )
                                .clipShape(RoundedRectangle(cornerRadius: 14))
                            }

                            // Story Paragraphs
                            ForEach(Array(store.displayParagraphs.enumerated()), id: \.offset) { idx, para in
                                if idx == 0 && settings.drop_cap && para.count > 4 {
                                    dropCapParagraph(para, fontSize: baseFontSize, lineSpacing: lineSpacing, family: settings.font_family, pal: pal)
                                } else {
                                    Text(para)
                                        .font(MagiumThemes.storyFont(family: settings.font_family, size: baseFontSize))
                                        .foregroundColor(pal.textPrimary)
                                        .lineSpacing(lineSpacing)
                                        .fixedSize(horizontal: false, vertical: true)
                                        .textSelection(.enabled)
                                }
                            }

                            // Available Points Callout Banner
                            if snap.scene.available_points > 0 {
                                Button {
                                    store.activeTab = .stats
                                } label: {
                                    HStack(spacing: 10) {
                                        Image(systemName: "sparkles")
                                            .foregroundColor(pal.gold)
                                        Text("\(snap.scene.available_points) Stat Point\(snap.scene.available_points == 1 ? "" : "s") Ready to Spend")
                                            .font(.subheadline.weight(.bold))
                                            .foregroundColor(pal.gold)
                                        Spacer()
                                        Image(systemName: "chevron.right")
                                            .foregroundColor(pal.gold)
                                    }
                                    .padding(14)
                                    .background(pal.goldSoft)
                                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(pal.borderAccent, lineWidth: 1))
                                    .clipShape(RoundedRectangle(cornerRadius: 14))
                                }
                                .buttonStyle(.plain)
                                .padding(.top, 4)
                            }

                            // Divider before Choices
                            Rectangle()
                                .fill(pal.border)
                                .frame(height: 1)
                                .padding(.vertical, 8)

                            // Story Choices (with iPad Hardware Keyboard 1..9 shortcuts!)
                            VStack(spacing: 12) {
                                ForEach(Array(snap.scene.choices.enumerated()), id: \.element.id) { idx, choice in
                                    let text = idx < store.displayChoices.count ? store.displayChoices[idx] : choice.text
                                    let isSpecial = choice.special != nil
                                    choiceButton(
                                        number: idx + 1,
                                        text: text,
                                        isSpecial: isSpecial,
                                        fontSize: max(15, baseFontSize - 1),
                                        family: settings.font_family,
                                        pal: pal
                                    ) {
                                        store.choose(choice.index)
                                    }
                                    .modifier(NumberShortcutModifier(number: idx + 1))
                                }
                            }
                            .padding(.bottom, 110)
                        }
                        .padding(.horizontal, hSizeClass == .regular ? 36 : 18)
                        .padding(.top, 22)
                        .frame(maxWidth: readingMaxWidth)
                        .frame(maxWidth: .infinity)
                    }
                    .onChange(of: store.sceneScrollTrigger) { _ in
                        withAnimation(.easeOut(duration: 0.25)) {
                            proxy.scrollTo("TOP_ANCHOR", anchor: .top)
                        }
                    }
                }
            }
            .background(pal.background)
            .sheet(isPresented: $showHistory) {
                HistorySheetView()
                    .environmentObject(store)
            }
        )
    }

    private func dropCapParagraph(_ para: String, fontSize: CGFloat, lineSpacing: CGFloat, family: String, pal: MagiumPalette) -> some View {
        let first = String(para.prefix(1))
        let rest = String(para.dropFirst())
        return (
            Text(first)
                .font(MagiumThemes.storyFont(family: "serif", size: fontSize * 1.9, weight: .bold))
                .foregroundColor(pal.gold)
            + Text(rest)
                .font(MagiumThemes.storyFont(family: family, size: fontSize))
                .foregroundColor(pal.textPrimary)
        )
        .lineSpacing(lineSpacing)
        .fixedSize(horizontal: false, vertical: true)
        .textSelection(.enabled)
    }

    private func choiceButton(
        number: Int,
        text: String,
        isSpecial: Bool,
        fontSize: CGFloat,
        family: String,
        pal: MagiumPalette,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(alignment: .top, spacing: 14) {
                Text("\(number)")
                    .font(.caption.weight(.bold))
                    .foregroundColor(isSpecial ? pal.background : pal.gold)
                    .frame(width: 26, height: 26)
                    .background(isSpecial ? pal.gold : pal.goldSoft)
                    .clipShape(Circle())
                    .padding(.top, 1)

                Text(text)
                    .font(MagiumThemes.storyFont(family: family, size: fontSize, weight: .medium))
                    .foregroundColor(pal.textPrimary)
                    .multilineTextAlignment(.leading)
                    .fixedSize(horizontal: false, vertical: true)

                Spacer(minLength: 4)

                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundColor(pal.gold.opacity(0.75))
                    .padding(.top, 5)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(isSpecial ? pal.surfaceElevated : pal.surface)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(isSpecial ? pal.gold.opacity(0.65) : pal.border, lineWidth: isSpecial ? 1.5 : 1)
            )
            .clipShape(RoundedRectangle(cornerRadius: 16))
        }
        .buttonStyle(.plain)
    }

    private func headerIconButton(
        _ systemName: String,
        label: String,
        enabled: Bool,
        highlighted: Bool = false,
        pal: MagiumPalette,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Image(systemName: systemName)
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(highlighted ? pal.background : (enabled ? pal.gold : pal.textSecondary.opacity(0.35)))
                .frame(width: 36, height: 36)
                .background(highlighted ? pal.gold : pal.surfaceElevated)
                .overlay(Circle().stroke(pal.border, lineWidth: 1))
                .clipShape(Circle())
        }
        .disabled(!enabled)
        .accessibilityLabel(label)
    }
}

private struct NumberShortcutModifier: ViewModifier {
    let number: Int
    func body(content: Content) -> some View {
        if number >= 1 && number <= 9, let scalar = UnicodeScalar("\(number)") {
            content.keyboardShortcut(KeyEquivalent(Character(scalar)), modifiers: [])
        } else {
            content
        }
    }
}

struct QuickReadingPopover: View {
    @EnvironmentObject var store: MagiumStore

    var body: some View {
        let pal = store.palette
        guard let s = store.snapshot?.settings else { return AnyView(EmptyView()) }
        return AnyView(
            VStack(alignment: .leading, spacing: 14) {
                Text("Quick Reading Comfort")
                    .font(.headline)
                    .foregroundColor(pal.gold)

                VStack(alignment: .leading, spacing: 4) {
                    Text("Font Size: \(Int(s.font_scale * 100))%")
                        .font(.caption).foregroundColor(pal.textSecondary)
                    Slider(
                        value: Binding(
                            get: { Double(s.font_scale) },
                            set: { v in store.updateSettings { $0.font_scale = Float(v) } }
                        ),
                        in: 0.8...1.6,
                        step: 0.05
                    )
                    .tint(pal.gold)
                }

                Toggle(isOn: Binding(
                    get: { s.eye_filter_enabled },
                    set: { v in store.updateSettings { $0.eye_filter_enabled = v } }
                )) {
                    Label("Eye Protection Filter", systemImage: "sun.max.fill")
                        .foregroundColor(pal.textPrimary)
                }
                .tint(pal.gold)

                if s.eye_filter_enabled {
                    Slider(
                        value: Binding(
                            get: { Double(s.eye_filter_strength) },
                            set: { v in store.updateSettings { $0.eye_filter_strength = Float(v) } }
                        ),
                        in: 0.1...0.6,
                        step: 0.05
                    )
                    .tint(pal.gold)
                }

                Picker("Width", selection: Binding(
                    get: { s.reading_width },
                    set: { v in store.updateSettings { $0.reading_width = v } }
                )) {
                    Text("Narrow").tag("narrow")
                    Text("Balanced").tag("balanced")
                    Text("Wide").tag("wide")
                }
                .pickerStyle(.segmented)
            }
            .padding(18)
            .background(pal.surface)
        )
    }
}

struct HistorySheetView: View {
    @EnvironmentObject var store: MagiumStore
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let pal = store.palette
        let entries = store.snapshot?.history.reversed() ?? []
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 12) {
                    ForEach(Array(entries)) { item in
                        VStack(alignment: .leading, spacing: 6) {
                            Text(item.header)
                                .font(.caption.weight(.bold))
                                .foregroundColor(pal.gold)
                            Text("Chose: \(item.choice_text)")
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(pal.textPrimary)
                            Text(item.excerpt)
                                .font(.caption)
                                .foregroundColor(pal.textSecondary)
                                .lineLimit(3)
                        }
                        .padding(14)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(pal.surface)
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(pal.border, lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    }
                }
                .padding(20)
            }
            .background(pal.background)
            .navigationTitle("Choice History")
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                        .foregroundColor(pal.gold)
                }
            }
        }
    }
}
