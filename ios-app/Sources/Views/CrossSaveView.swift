import SwiftUI
import UniformTypeIdentifiers

struct MagiumSaveDocument: Transferable {
    let content: String

    static var transferRepresentation: some TransferRepresentation {
        DataRepresentation(exportedContentType: .plainText) { doc in
            Data(doc.content.utf8)
        }
    }
}

struct CrossSaveView: View {
    @EnvironmentObject var store: MagiumStore
    @Environment(\.horizontalSizeClass) private var hSizeClass

    @State private var remoteHost: String = ""
    @State private var remotePort: String = "19472"
    @State private var remotePin: String = ""
    @State private var pasteCode: String = ""
    @State private var showFileImporter = false
    @State private var shareFileURL: URL?

    var body: some View {
        let pal = store.palette
        let isWide = hSizeClass == .regular

        ScrollView {
            VStack(alignment: .leading, spacing: 22) {
                // Header
                VStack(alignment: .leading, spacing: 6) {
                    Text("Cross-Save (Wi-Fi & File)")
                        .font(.title.weight(.bold))
                        .foregroundColor(pal.textPrimary)
                    Text("Sync all 10 slots, quick save, and achievements between your iPad, Android phone, and PC — zero accounts required.")
                        .font(.subheadline)
                        .foregroundColor(pal.textSecondary)
                }

                // Incoming Wi-Fi Save Banner (appears instantly when Android/Browser sends a save!)
                if store.lanStatus.received_payload_pending {
                    HStack(spacing: 14) {
                        Image(systemName: "arrow.down.circle.fill")
                            .font(.title2)
                            .foregroundColor(pal.success)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Incoming Saves Received Over Wi-Fi!")
                                .font(.headline)
                                .foregroundColor(pal.success)
                            Text(store.lanStatus.last_event)
                                .font(.caption)
                                .foregroundColor(pal.textSecondary)
                        }
                        Spacer()
                        Button("Apply Now") {
                            store.applyReceivedLanSaves()
                        }
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(pal.background)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 10)
                        .background(pal.success)
                        .clipShape(Capsule())
                    }
                    .padding(16)
                    .background(pal.successContainer)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(pal.success, lineWidth: 1.5))
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                }

                // Top Row: Wi-Fi Host Server + Wi-Fi Peer Client (side-by-side on iPad!)
                if isWide {
                    HStack(alignment: .top, spacing: 18) {
                        wifiHostCard(pal: pal)
                        wifiClientCard(pal: pal)
                    }
                } else {
                    wifiHostCard(pal: pal)
                    wifiClientCard(pal: pal)
                }

                // Offline Save Code & .magium File Transfer (100% compatible with Android & Desktop!)
                offlineTransferCard(pal: pal)
            }
            .padding(isWide ? 32 : 18)
            .padding(.bottom, 100)
            .frame(maxWidth: 1020)
            .frame(maxWidth: .infinity)
        }
        .background(pal.background)
        .fileImporter(
            isPresented: $showFileImporter,
            allowedContentTypes: [.plainText, .json, .data],
            allowsMultipleSelection: false
        ) { result in
            switch result {
            case .success(let urls):
                guard let url = urls.first else { return }
                let access = url.startAccessingSecurityScopedResource()
                defer { if access { url.stopAccessingSecurityScopedResource() } }
                if let text = try? String(contentsOf: url, encoding: .utf8) {
                    store.importSmart(text)
                } else {
                    store.showToast("Could not read save file", isError: true)
                }
            case .failure(let err):
                store.showToast(err.localizedDescription, isError: true)
            }
        }
    }

    // ==================== 1. HOST WI-FI SERVER CARD ====================
    private func wifiHostCard(pal: MagiumPalette) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Label("Share from this Device", systemImage: "dot.radiowaves.left.and.right")
                    .font(.headline)
                    .foregroundColor(pal.gold)
                Spacer()
                if store.lanStatus.running {
                    Text("LIVE")
                        .font(.caption2.weight(.bold))
                        .foregroundColor(pal.background)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(pal.success)
                        .clipShape(Capsule())
                }
            }

            Text("Start a local Wi-Fi sync server on this iPad. Scan the QR code or open the link in Chrome on your Android phone (or another Magium device) to send or receive saves instantly.")
                .font(.caption)
                .foregroundColor(pal.textSecondary)

            if store.lanStatus.running {
                HStack(spacing: 16) {
                    if let qr = store.makeQRCode(for: store.lanStatus.url) {
                        Image(uiImage: qr)
                            .interpolation(.none)
                            .resizable()
                            .frame(width: 112, height: 112)
                            .padding(8)
                            .background(Color.white)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("OPEN ON ANDROID / PC")
                                .font(.caption2.weight(.bold))
                                .foregroundColor(pal.textSecondary)
                            Text(store.lanStatus.url)
                                .font(.subheadline.monospaced().weight(.bold))
                                .foregroundColor(pal.textPrimary)
                                .textSelection(.enabled)
                        }

                        VStack(alignment: .leading, spacing: 2) {
                            Text("4-DIGIT PIN")
                                .font(.caption2.weight(.bold))
                                .foregroundColor(pal.textSecondary)
                            Text(store.lanStatus.pin)
                                .font(.system(size: 28, weight: .bold, design: .monospaced))
                                .foregroundColor(pal.gold)
                        }

                        Text(store.lanStatus.last_event)
                            .font(.caption)
                            .foregroundColor(pal.success)
                    }
                }
                .padding(12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(pal.surfaceElevated)
                .clipShape(RoundedRectangle(cornerRadius: 14))

                Button("Stop Wi-Fi Server") {
                    store.stopLanServer()
                }
                .font(.subheadline.weight(.bold))
                .foregroundColor(pal.failure)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
                .background(pal.failureContainer)
                .overlay(Capsule().stroke(pal.failure.opacity(0.45), lineWidth: 1))
                .clipShape(Capsule())
            } else {
                Button {
                    store.startLanServer()
                } label: {
                    Label("Start Wi-Fi Sync Server", systemImage: "wifi")
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(pal.background)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(pal.gold)
                        .clipShape(Capsule())
                }
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(pal.surface)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(pal.border, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    // ==================== 2. CONNECT TO REMOTE DEVICE CARD ====================
    private func wifiClientCard(pal: MagiumPalette) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Label("Connect to Device", systemImage: "laptopcomputer.and.iphone")
                    .font(.headline)
                    .foregroundColor(pal.gold)
                Spacer()
                Button {
                    store.scanForLanPeers()
                } label: {
                    if store.isScanningPeers {
                        ProgressView().tint(pal.gold)
                    } else {
                        Label("Scan Wi-Fi", systemImage: "magnifyingglass")
                            .font(.caption.weight(.bold))
                            .foregroundColor(pal.gold)
                    }
                }
            }

            if !store.discoveredPeers.isEmpty {
                VStack(spacing: 8) {
                    ForEach(store.discoveredPeers) { peer in
                        Button {
                            remoteHost = peer.ip
                            remotePort = "\(peer.port)"
                        } label: {
                            HStack {
                                Image(systemName: "wifi.circle.fill")
                                    .foregroundColor(pal.success)
                                VStack(alignment: .leading) {
                                    Text(peer.device_name)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundColor(pal.textPrimary)
                                    Text("\(peer.ip):\(peer.port)")
                                        .font(.caption.monospaced())
                                        .foregroundColor(pal.textSecondary)
                                }
                                Spacer()
                                Text("Select")
                                    .font(.caption.weight(.bold))
                                    .foregroundColor(pal.gold)
                            }
                            .padding(10)
                            .background(pal.surfaceElevated)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }

            HStack(spacing: 10) {
                TextField("Device IP (e.g. 192.168.1.42)", text: $remoteHost)
                    .keyboardType(.decimalPad)
                    .padding(12)
                    .background(pal.background)
                    .foregroundColor(pal.textPrimary)
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(pal.border, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 12))

                TextField("Port", text: $remotePort)
                    .keyboardType(.numberPad)
                    .frame(width: 82)
                    .padding(12)
                    .background(pal.background)
                    .foregroundColor(pal.textPrimary)
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(pal.border, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 12))
            }

            TextField("4-Digit PIN from other device", text: $remotePin)
                .keyboardType(.numberPad)
                .padding(12)
                .background(pal.background)
                .foregroundColor(pal.textPrimary)
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(pal.border, lineWidth: 1))
                .clipShape(RoundedRectangle(cornerRadius: 12))

            HStack(spacing: 10) {
                Button {
                    let port = Int(remotePort) ?? 19472
                    store.pullFromLanPeer(host: remoteHost, port: port, pin: remotePin)
                } label: {
                    Label("Pull Saves", systemImage: "arrow.down.doc.fill")
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(pal.background)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(pal.gold)
                        .clipShape(Capsule())
                }
                .disabled(remoteHost.isEmpty || remotePin.isEmpty || store.isSyncBusy)

                Button {
                    let port = Int(remotePort) ?? 19472
                    store.pushToLanPeer(host: remoteHost, port: port, pin: remotePin)
                } label: {
                    Label("Push Saves", systemImage: "arrow.up.doc.fill")
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(pal.textPrimary)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(pal.surfaceElevated)
                        .overlay(Capsule().stroke(pal.border, lineWidth: 1))
                        .clipShape(Capsule())
                }
                .disabled(remoteHost.isEmpty || remotePin.isEmpty || store.isSyncBusy)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(pal.surface)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(pal.border, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }

    // ==================== 3. OFFLINE SAVE CODE & .MAGIUM FILE TRANSFER ====================
    private func offlineTransferCard(pal: MagiumPalette) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            Label("Save Code & File Transfer (AirDrop / Files / Clipboard)", systemImage: "doc.badge.arrow.up.fill")
                .font(.headline)
                .foregroundColor(pal.gold)

            Text("100% compatible with Magium Android, Linux, Windows, and legacy INI saves. Export a full bundle or paste/open any save file.")
                .font(.caption)
                .foregroundColor(pal.textSecondary)

            HStack(spacing: 12) {
                Button {
                    if let code = store.exportAllCode() {
                        UIPasteboard.general.string = code
                        store.showToast("Copied full cross-save code to clipboard!")
                    }
                } label: {
                    Label("Copy Save Code", systemImage: "doc.on.doc.fill")
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(pal.background)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(pal.gold)
                        .clipShape(Capsule())
                }

                if let exportStr = store.exportAllCode() {
                    ShareLink(
                        item: MagiumSaveDocument(content: exportStr),
                        preview: SharePreview("Magium-CrossSave.magium.txt")
                    ) {
                        Label("Share File", systemImage: "square.and.arrow.up")
                            .font(.subheadline.weight(.bold))
                            .foregroundColor(pal.textPrimary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(pal.surfaceElevated)
                            .overlay(Capsule().stroke(pal.border, lineWidth: 1))
                            .clipShape(Capsule())
                    }
                }

                Button {
                    showFileImporter = true
                } label: {
                    Label("Open File", systemImage: "folder.fill")
                        .font(.subheadline.weight(.bold))
                        .foregroundColor(pal.textPrimary)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(pal.surfaceElevated)
                        .overlay(Capsule().stroke(pal.border, lineWidth: 1))
                        .clipShape(Capsule())
                }
            }

            TextEditor(text: $pasteCode)
                .frame(height: 92)
                .padding(8)
                .scrollContentBackground(.hidden)
                .background(pal.background)
                .foregroundColor(pal.textPrimary)
                .font(.caption.monospaced())
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(pal.border, lineWidth: 1))
                .clipShape(RoundedRectangle(cornerRadius: 12))

            HStack(spacing: 12) {
                Button("Paste Clipboard") {
                    if let clip = UIPasteboard.general.string {
                        pasteCode = clip
                    }
                }
                .font(.subheadline.weight(.semibold))
                .foregroundColor(pal.textPrimary)
                .padding(.horizontal, 18)
                .padding(.vertical, 10)
                .background(pal.surfaceElevated)
                .overlay(Capsule().stroke(pal.border, lineWidth: 1))
                .clipShape(Capsule())

                Button("Import Save Code") {
                    store.importSmart(pasteCode)
                    pasteCode = ""
                }
                .font(.subheadline.weight(.bold))
                .foregroundColor(pal.background)
                .padding(.horizontal, 22)
                .padding(.vertical, 10)
                .background(pal.gold)
                .clipShape(Capsule())
                .disabled(pasteCode.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
        }
        .padding(18)
        .background(pal.surface)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(pal.border, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 18))
    }
}
