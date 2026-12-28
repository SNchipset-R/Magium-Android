import SwiftUI

struct StatsView: View {
    @EnvironmentObject var store: MagiumStore
    @Environment(\.horizontalSizeClass) private var hSizeClass
    @State private var pendingDeltas: [String: Int] = [:]

    private var totalStaged: Int {
        pendingDeltas.values.reduce(0, +)
    }

    var body: some View {
        let pal = store.palette
        guard let stats = store.snapshot?.stats else {
            return AnyView(ProgressView().tint(pal.gold))
        }
        let remaining = max(0, stats.available_points - totalStaged)
        let columns = hSizeClass == .regular
            ? [GridItem(.flexible(), spacing: 16), GridItem(.flexible(), spacing: 16)]
            : [GridItem(.flexible())]

        return AnyView(
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    // Header Banner
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Stat Device")
                                .font(.title.weight(.bold))
                                .foregroundColor(pal.textPrimary)
                            Text("Allocate points to unlock physical, sensory, and arcane checks")
                                .font(.subheadline)
                                .foregroundColor(pal.textSecondary)
                        }
                        Spacer()
                        VStack(spacing: 2) {
                            Text("\(remaining)")
                                .font(.system(size: 30, weight: .bold, design: .rounded))
                                .foregroundColor(pal.gold)
                            Text("POINTS")
                                .font(.caption2.weight(.bold))
                                .foregroundColor(pal.textSecondary)
                        }
                        .padding(.horizontal, 20)
                        .padding(.vertical, 10)
                        .background(pal.goldSoft)
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(pal.borderAccent, lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                    }

                    // First-time Stat Device explanation card
                    if !stats.stats_intro_seen && !stats.intro_text.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            Text(stats.intro_text)
                                .font(.subheadline)
                                .foregroundColor(pal.textPrimary)
                            Button("Got It") {
                                store.markStatsIntroSeen()
                            }
                            .font(.subheadline.weight(.bold))
                            .foregroundColor(pal.background)
                            .padding(.horizontal, 18)
                            .padding(.vertical, 8)
                            .background(pal.gold)
                            .clipShape(Capsule())
                        }
                        .padding(16)
                        .background(pal.surface)
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(pal.borderAccent, lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                    }

                    // Stat Cards Grid (2 columns on iPad!)
                    LazyVGrid(columns: columns, spacing: 14) {
                        ForEach(stats.stats) { entry in
                            let staged = pendingDeltas[entry.key] ?? 0
                            let displayVal = entry.value + staged
                            let accent = colorForCategory(entry.category, pal: pal)
                            VStack(alignment: .leading, spacing: 12) {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(entry.label)
                                            .font(.headline)
                                            .foregroundColor(pal.textPrimary)
                                        Text(entry.category.capitalized)
                                            .font(.caption)
                                            .foregroundColor(accent)
                                    }
                                    Spacer()
                                    Text("\(displayVal) / \(entry.max_value)")
                                        .font(.title3.weight(.bold))
                                        .foregroundColor(staged > 0 ? pal.gold : pal.textPrimary)
                                }

                                // Progress pips
                                HStack(spacing: 6) {
                                    ForEach(0..<max(1, entry.max_value), id: \.self) { pip in
                                        Capsule()
                                            .fill(pip < entry.value ? accent : (pip < displayVal ? pal.gold : pal.border))
                                            .frame(height: 8)
                                    }
                                }

                                if entry.spendable {
                                    HStack(spacing: 12) {
                                        Spacer()
                                        Button {
                                            if staged > 0 {
                                                pendingDeltas[entry.key] = staged - 1
                                                if pendingDeltas[entry.key] == 0 { pendingDeltas.removeValue(forKey: entry.key) }
                                            }
                                        } label: {
                                            Image(systemName: "minus")
                                                .font(.subheadline.weight(.bold))
                                                .frame(width: 36, height: 32)
                                                .background(pal.surfaceElevated)
                                                .foregroundColor(staged > 0 ? pal.textPrimary : pal.textSecondary.opacity(0.3))
                                                .clipShape(Capsule())
                                        }
                                        .disabled(staged <= 0)

                                        Button {
                                            if remaining > 0 && displayVal < entry.max_value {
                                                pendingDeltas[entry.key] = staged + 1
                                            }
                                        } label: {
                                            Image(systemName: "plus")
                                                .font(.subheadline.weight(.bold))
                                                .frame(width: 44, height: 32)
                                                .background(remaining > 0 && displayVal < entry.max_value ? pal.gold : pal.surfaceElevated)
                                                .foregroundColor(remaining > 0 && displayVal < entry.max_value ? pal.background : pal.textSecondary.opacity(0.3))
                                                .clipShape(Capsule())
                                        }
                                        .disabled(remaining <= 0 || displayVal >= entry.max_value)
                                    }
                                }
                            }
                            .padding(16)
                            .background(pal.surface)
                            .overlay(
                                RoundedRectangle(cornerRadius: 16)
                                    .stroke(staged > 0 ? pal.gold : pal.border, lineWidth: staged > 0 ? 1.5 : 1)
                            )
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                        }
                    }

                    // Apply / Cancel Bar
                    if totalStaged > 0 {
                        HStack(spacing: 14) {
                            Button("Reset") {
                                pendingDeltas.removeAll()
                            }
                            .font(.headline)
                            .foregroundColor(pal.textPrimary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(pal.surfaceElevated)
                            .overlay(Capsule().stroke(pal.border, lineWidth: 1))
                            .clipShape(Capsule())

                            Button("Confirm +\(totalStaged) Point\(totalStaged == 1 ? "" : "s")") {
                                let toApply = pendingDeltas
                                pendingDeltas.removeAll()
                                store.applyStats(toApply)
                            }
                            .font(.headline)
                            .foregroundColor(pal.background)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(pal.gold)
                            .clipShape(Capsule())
                        }
                    }
                }
                .padding(hSizeClass == .regular ? 32 : 18)
                .padding(.bottom, 100)
                .frame(maxWidth: 960)
                .frame(maxWidth: .infinity)
            }
            .background(pal.background)
        )
    }

    private func colorForCategory(_ cat: String, pal: MagiumPalette) -> Color {
        switch cat {
        case "aura": return pal.aura
        case "magic": return pal.magicGold
        default: return pal.gold
        }
    }
}
