import SwiftUI

@main
struct MagiumApp: App {
    @StateObject private var store = MagiumStore()

    var body: some Scene {
        WindowGroup {
            MagiumRootView()
                .environmentObject(store)
        }
    }
}

struct MagiumRootView: View {
    @EnvironmentObject var store: MagiumStore
    @Environment(\.horizontalSizeClass) private var hSizeClass
    @State private var dockExpanded: Bool = true

    var body: some View {
        let pal = store.palette
        let settings = store.snapshot?.settings

        ZStack {
            // Main Screen Content
            Group {
                switch store.activeTab {
                case .story: StoryView()
                case .stats: StatsView()
                case .saves: SavesView()
                case .crossSave: CrossSaveView()
                case .achievements: AchievementsView()
                case .settings: SettingsView()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(pal.background)

            // Collapsible Floating Arcane Dock at Bottom
            VStack {
                Spacer()
                HStack {
                    Spacer()
                    floatingDock(pal: pal)
                    Spacer()
                }
                .padding(.bottom, hSizeClass == .regular ? 20 : 12)
                .padding(.horizontal, 16)
            }

            // Toast Notification Pill
            if let msg = store.toastMessage {
                VStack {
                    HStack(spacing: 10) {
                        Image(systemName: store.isErrorToast ? "exclamationmark.triangle.fill" : "sparkles")
                            .foregroundColor(store.isErrorToast ? pal.failure : pal.gold)
                        Text(msg)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(pal.textPrimary)
                            .multilineTextAlignment(.center)
                    }
                    .padding(.horizontal, 20)
                    .padding(.vertical, 12)
                    .background(pal.surfaceElevated.opacity(0.96))
                    .overlay(Capsule().stroke(store.isErrorToast ? pal.failure : pal.borderAccent, lineWidth: 1.5))
                    .clipShape(Capsule())
                    .shadow(color: .black.opacity(0.35), radius: 14, y: 6)
                    .padding(.top, 64)
                    Spacer()
                }
                .transition(.move(edge: .top).combined(with: .opacity))
                .animation(.spring(response: 0.32, dampingFraction: 0.8), value: store.toastMessage)
            }

            // Eye Protection Warm Overlay (non-interactive!)
            if let s = settings, s.eye_filter_enabled {
                MagiumThemes.eyeFilterColor(preset: s.eye_filter_preset, strength: s.eye_filter_strength)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
            }
        }
        .preferredColorScheme(pal.isDark ? .dark : .light)
    }

    private func floatingDock(pal: MagiumPalette) -> some View {
        HStack(spacing: dockExpanded ? (hSizeClass == .regular ? 8 : 4) : 0) {
            if dockExpanded {
                ForEach(MagiumTab.allCases) { tab in
                    let isSelected = store.activeTab == tab
                    let ptsBadge = (tab == .stats) ? (store.snapshot?.scene.available_points ?? 0) : 0
                    let syncDot = (tab == .crossSave) && (store.lanStatus.running || store.lanStatus.received_payload_pending)
                    Button {
                        withAnimation(.spring(response: 0.28, dampingFraction: 0.82)) {
                            store.activeTab = tab
                        }
                    } label: {
                        HStack(spacing: 6) {
                            ZStack(alignment: .topTrailing) {
                                Image(systemName: tab.icon)
                                    .font(.system(size: hSizeClass == .regular ? 16 : 15, weight: .semibold))
                                if ptsBadge > 0 {
                                    Circle()
                                        .fill(pal.gold)
                                        .frame(width: 8, height: 8)
                                        .offset(x: 4, y: -3)
                                } else if syncDot {
                                    Circle()
                                        .fill(pal.success)
                                        .frame(width: 8, height: 8)
                                        .offset(x: 4, y: -3)
                                }
                            }
                            if hSizeClass == .regular || isSelected {
                                Text(tab.title)
                                    .font(.caption.weight(.bold))
                                    .lineLimit(1)
                            }
                        }
                        .foregroundColor(isSelected ? pal.background : pal.textPrimary)
                        .padding(.horizontal, hSizeClass == .regular ? 14 : 11)
                        .padding(.vertical, 10)
                        .background(isSelected ? pal.gold : Color.clear)
                        .clipShape(Capsule())
                    }
                    .buttonStyle(.plain)
                }
            }

            // Collapse / Expand Arcane Orb Toggle
            Button {
                withAnimation(.spring(response: 0.34, dampingFraction: 0.78)) {
                    dockExpanded.toggle()
                }
            } label: {
                Image(systemName: dockExpanded ? "chevron.down.circle.fill" : "sparkles")
                    .font(.system(size: 18, weight: .bold))
                    .foregroundColor(pal.gold)
                    .frame(width: 40, height: 40)
                    .background(pal.goldSoft)
                    .clipShape(Circle())
            }
            .buttonStyle(.plain)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 7)
        .background(pal.surfaceElevated.opacity(0.94))
        .overlay(Capsule().stroke(pal.borderAccent, lineWidth: 1.2))
        .clipShape(Capsule())
        .shadow(color: .black.opacity(0.40), radius: 18, y: 8)
    }
}
