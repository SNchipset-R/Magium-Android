import SwiftUI

struct SavesView: View {
    @EnvironmentObject var store: MagiumStore
    @Environment(\.horizontalSizeClass) private var hSizeClass
    @State private var renamingSlot: SaveSlotSummary?
    @State private var renameText: String = ""
    @State private var showBookJump = false
    @State private var roseSaved = true

    var body: some View {
        let pal = store.palette
        guard let snap = store.snapshot else {
            return AnyView(ProgressView().tint(pal.gold))
        }
        let columns = hSizeClass == .regular
            ? [GridItem(.flexible(), spacing: 14), GridItem(.flexible(), spacing: 14)]
            : [GridItem(.flexible())]

        return AnyView(
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Save Grimoire")
                                .font(.title.weight(.bold))
                                .foregroundColor(pal.textPrimary)
                            Text("Manage quick saves, checkpoints, and 10 permanent slots")
                                .font(.subheadline)
                                .foregroundColor(pal.textSecondary)
                        }
                        Spacer()
                        Button {
                            store.activeTab = .crossSave
                        } label: {
                            Label("Cross-Save", systemImage: "wifi")
                                .font(.subheadline.weight(.bold))
                                .foregroundColor(pal.background)
                                .padding(.horizontal, 16)
                                .padding(.vertical, 10)
                                .background(pal.gold)
                                .clipShape(Capsule())
                        }
                    }

                    // Quick Action Strip
                    HStack(spacing: 12) {
                        quickActionCard("Quick Save", icon: "bolt.fill", enabled: true, pal: pal) {
                            store.quickSave()
                        }
                        quickActionCard("Quick Load", icon: "arrow.clockwise", enabled: snap.scene.has_quick_save, pal: pal) {
                            store.quickLoad()
                        }
                        quickActionCard("Checkpoint", icon: "bookmark.fill", enabled: snap.scene.has_checkpoint, pal: pal) {
                            store.loadCheckpoint()
                        }
                        quickActionCard("Book Jump", icon: "books.vertical.fill", enabled: true, pal: pal) {
                            showBookJump = true
                        }
                    }

                    // 10 Permanent Save Slots (2-column grid on iPad!)
                    LazyVGrid(columns: columns, spacing: 14) {
                        ForEach(snap.saves) { slot in
                            VStack(alignment: .leading, spacing: 10) {
                                HStack {
                                    Text("Slot \(slot.index + 1)")
                                        .font(.caption.weight(.bold))
                                        .foregroundColor(pal.gold)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 4)
                                        .background(pal.goldSoft)
                                        .clipShape(Capsule())
                                    if slot.occupied {
                                        Text(slot.name)
                                            .font(.headline)
                                            .foregroundColor(pal.textPrimary)
                                            .lineLimit(1)
                                    } else {
                                        Text("Empty Slot")
                                            .font(.subheadline)
                                            .foregroundColor(pal.textSecondary)
                                    }
                                    Spacer()
                                    if slot.occupied {
                                        Button {
                                            renamingSlot = slot
                                            renameText = slot.name
                                        } label: {
                                            Image(systemName: "pencil")
                                                .foregroundColor(pal.textSecondary)
                                        }
                                        Button(role: .destructive) {
                                            store.deleteSlot(slot.index)
                                        } label: {
                                            Image(systemName: "trash")
                                                .foregroundColor(pal.failure)
                                        }
                                    }
                                }

                                if slot.occupied {
                                    Text(slot.scene_header)
                                        .font(.subheadline)
                                        .foregroundColor(pal.textPrimary)
                                        .lineLimit(1)
                                    Text(slot.date)
                                        .font(.caption)
                                        .foregroundColor(pal.textSecondary)
                                }

                                HStack(spacing: 10) {
                                    Button("Save Here") {
                                        store.saveSlot(slot.index)
                                    }
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(pal.background)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 9)
                                    .background(pal.gold)
                                    .clipShape(Capsule())

                                    if slot.occupied {
                                        Button("Load") {
                                            store.loadSlot(slot.index)
                                        }
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(pal.textPrimary)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 9)
                                        .background(pal.surfaceElevated)
                                        .overlay(Capsule().stroke(pal.border, lineWidth: 1))
                                        .clipShape(Capsule())

                                        Button {
                                            if let code = store.exportSlotCode(slot.index) {
                                                UIPasteboard.general.string = code
                                                store.showToast("Copied Slot \(slot.index + 1) save code")
                                            }
                                        } label: {
                                            Image(systemName: "doc.on.doc")
                                                .foregroundColor(pal.gold)
                                                .frame(width: 38, height: 34)
                                                .background(pal.surfaceElevated)
                                                .clipShape(Capsule())
                                        }
                                    }
                                }
                            }
                            .padding(16)
                            .background(pal.surface)
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(slot.occupied ? pal.borderAccent : pal.border, lineWidth: 1))
                            .clipShape(RoundedRectangle(cornerRadius: 16))
                        }
                    }
                }
                .padding(hSizeClass == .regular ? 32 : 18)
                .padding(.bottom, 100)
                .frame(maxWidth: 980)
                .frame(maxWidth: .infinity)
            }
            .background(pal.background)
            .alert("Rename Save Slot", isPresented: Binding(
                get: { renamingSlot != nil },
                set: { if !$0 { renamingSlot = nil } }
            )) {
                TextField("Slot Name", text: $renameText)
                Button("Save") {
                    if let slot = renamingSlot {
                        store.renameSlot(slot.index, name: renameText)
                    }
                    renamingSlot = nil
                }
                Button("Cancel", role: .cancel) { renamingSlot = nil }
            }
            .sheet(isPresented: $showBookJump) {
                NavigationStack {
                    VStack(spacing: 16) {
                        Toggle("Rose Survived Book 1", isOn: $roseSaved)
                            .tint(pal.gold)
                            .padding()
                            .background(pal.surface)
                            .clipShape(RoundedRectangle(cornerRadius: 14))

                        ForEach([1, 2, 3], id: \.self) { book in
                            Button {
                                showBookJump = false
                                store.jumpToBook(book, roseSaved: roseSaved)
                            } label: {
                                HStack {
                                    Text("Jump to Book \(book), Chapter 1")
                                        .font(.headline)
                                        .foregroundColor(pal.textPrimary)
                                    Spacer()
                                    Image(systemName: "arrow.right.circle.fill")
                                        .foregroundColor(pal.gold)
                                }
                                .padding(18)
                                .background(pal.surface)
                                .overlay(RoundedRectangle(cornerRadius: 14).stroke(pal.border, lineWidth: 1))
                                .clipShape(RoundedRectangle(cornerRadius: 14))
                            }
                            .buttonStyle(.plain)
                        }
                        Spacer()
                    }
                    .padding(24)
                    .background(pal.background)
                    .navigationTitle("Quick Book Jump")
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Close") { showBookJump = false }
                                .foregroundColor(pal.gold)
                        }
                    }
                }
                .presentationDetents([.medium])
            }
        )
    }

    private func quickActionCard(_ title: String, icon: String, enabled: Bool, pal: MagiumPalette, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 6) {
                Image(systemName: icon)
                    .font(.title3)
                    .foregroundColor(enabled ? pal.gold : pal.textSecondary.opacity(0.35))
                Text(title)
                    .font(.caption.weight(.semibold))
                    .foregroundColor(enabled ? pal.textPrimary : pal.textSecondary.opacity(0.45))
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
            .background(pal.surface)
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(pal.border, lineWidth: 1))
            .clipShape(RoundedRectangle(cornerRadius: 14))
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }
}
