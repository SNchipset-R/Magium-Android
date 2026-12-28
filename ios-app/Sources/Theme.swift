import SwiftUI

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

struct MagiumPalette: Identifiable {
    let id: String
    let displayName: String
    let subtitle: String
    let isDark: Bool
    let background: Color
    let backgroundAccent: Color
    let surface: Color
    let surfaceElevated: Color
    let border: Color
    let borderAccent: Color
    let textPrimary: Color
    let textSecondary: Color
    let gold: Color
    let goldSoft: Color
    let success: Color
    let successContainer: Color
    let failure: Color
    let failureContainer: Color
    let aura: Color
    let auraContainer: Color
    let magicGold: Color
    let magicContainer: Color
}

enum MagiumThemes {
    static let all: [MagiumPalette] = [
        MagiumPalette(
            id: "obsidian-grimoire", displayName: "Obsidian Grimoire", subtitle: "Deep obsidian & burnished gold", isDark: true,
            background: Color(hex: 0x0C0E14), backgroundAccent: Color(hex: 0x131724),
            surface: Color(hex: 0x151822), surfaceElevated: Color(hex: 0x1D2231),
            border: Color(hex: 0x2B3144), borderAccent: Color(hex: 0xDFB15B, alpha: 0.42),
            textPrimary: Color(hex: 0xF0E9DA), textSecondary: Color(hex: 0xA7A094),
            gold: Color(hex: 0xE2B45A), goldSoft: Color(hex: 0xE2B45A, alpha: 0.16),
            success: Color(hex: 0x4CD69E), successContainer: Color(hex: 0x4CD69E, alpha: 0.14),
            failure: Color(hex: 0xF26D7D), failureContainer: Color(hex: 0xF26D7D, alpha: 0.15),
            aura: Color(hex: 0xB58CFF), auraContainer: Color(hex: 0xB58CFF, alpha: 0.15),
            magicGold: Color(hex: 0xFFD875), magicContainer: Color(hex: 0xFFD875, alpha: 0.16)
        ),
        MagiumPalette(
            id: "original-dark", displayName: "Arcane Vortex", subtitle: "Magium cyan glow & deep slate", isDark: true,
            background: Color(hex: 0x0A111A), backgroundAccent: Color(hex: 0x0F1B2B),
            surface: Color(hex: 0x111C2A), surfaceElevated: Color(hex: 0x17263A),
            border: Color(hex: 0x233952), borderAccent: Color(hex: 0x38BDF8, alpha: 0.45),
            textPrimary: Color(hex: 0xEAF4FF), textSecondary: Color(hex: 0x93AECB),
            gold: Color(hex: 0x38BDF8), goldSoft: Color(hex: 0x38BDF8, alpha: 0.15),
            success: Color(hex: 0x34D399), successContainer: Color(hex: 0x34D399, alpha: 0.14),
            failure: Color(hex: 0xFB7185), failureContainer: Color(hex: 0xFB7185, alpha: 0.15),
            aura: Color(hex: 0xC084FC), auraContainer: Color(hex: 0xC084FC, alpha: 0.15),
            magicGold: Color(hex: 0xFBBF24), magicContainer: Color(hex: 0xFBBF24, alpha: 0.16)
        ),
        MagiumPalette(
            id: "varathia-parchment", displayName: "Varathia Parchment", subtitle: "Warm vellum & sepia ink", isDark: false,
            background: Color(hex: 0xF5EDE0), backgroundAccent: Color(hex: 0xECE0CB),
            surface: Color(hex: 0xFDF8EE), surfaceElevated: Color(hex: 0xFFFFFF),
            border: Color(hex: 0xDCCCAE), borderAccent: Color(hex: 0xA56E1E, alpha: 0.50),
            textPrimary: Color(hex: 0x241B12), textSecondary: Color(hex: 0x6B5B4A),
            gold: Color(hex: 0x9F6818), goldSoft: Color(hex: 0x9F6818, alpha: 0.14),
            success: Color(hex: 0x197A4E), successContainer: Color(hex: 0x197A4E, alpha: 0.12),
            failure: Color(hex: 0xB92E42), failureContainer: Color(hex: 0xB92E42, alpha: 0.12),
            aura: Color(hex: 0x6B42C4), auraContainer: Color(hex: 0x6B42C4, alpha: 0.12),
            magicGold: Color(hex: 0xB3760E), magicContainer: Color(hex: 0xB3760E, alpha: 0.14)
        ),
        MagiumPalette(
            id: "original-light", displayName: "Classic Daylight", subtitle: "Crisp paper & arcane blue", isDark: false,
            background: Color(hex: 0xF7F9FC), backgroundAccent: Color(hex: 0xEDF2F8),
            surface: Color(hex: 0xFFFFFF), surfaceElevated: Color(hex: 0xF2F6FC),
            border: Color(hex: 0xD4DFEE), borderAccent: Color(hex: 0x1D6AE5, alpha: 0.50),
            textPrimary: Color(hex: 0x131926), textSecondary: Color(hex: 0x56637A),
            gold: Color(hex: 0x1D6AE5), goldSoft: Color(hex: 0x1D6AE5, alpha: 0.12),
            success: Color(hex: 0x15803D), successContainer: Color(hex: 0x15803D, alpha: 0.12),
            failure: Color(hex: 0xDC2626), failureContainer: Color(hex: 0xDC2626, alpha: 0.12),
            aura: Color(hex: 0x7C3AED), auraContainer: Color(hex: 0x7C3AED, alpha: 0.12),
            magicGold: Color(hex: 0xD97706), magicContainer: Color(hex: 0xD97706, alpha: 0.14)
        ),
        MagiumPalette(
            id: "emerald-spire", displayName: "Emerald Spire", subtitle: "Varathian forest & jade", isDark: true,
            background: Color(hex: 0x081310), backgroundAccent: Color(hex: 0x0F221C),
            surface: Color(hex: 0x10201B), surfaceElevated: Color(hex: 0x172E27),
            border: Color(hex: 0x25453B), borderAccent: Color(hex: 0x5CD6AC, alpha: 0.42),
            textPrimary: Color(hex: 0xE7F0EA), textSecondary: Color(hex: 0x94B0A4),
            gold: Color(hex: 0x64D8B0), goldSoft: Color(hex: 0x64D8B0, alpha: 0.15),
            success: Color(hex: 0x5CE69F), successContainer: Color(hex: 0x5CE69F, alpha: 0.14),
            failure: Color(hex: 0xF07178), failureContainer: Color(hex: 0xF07178, alpha: 0.15),
            aura: Color(hex: 0xA799FF), auraContainer: Color(hex: 0xA799FF, alpha: 0.15),
            magicGold: Color(hex: 0xF0C96A), magicContainer: Color(hex: 0xF0C96A, alpha: 0.16)
        ),
        MagiumPalette(
            id: "crimson-dragon", displayName: "Crimson Dragon", subtitle: "Tyrath's embers & ruby ash", isDark: true,
            background: Color(hex: 0x140B0D), backgroundAccent: Color(hex: 0x221115),
            surface: Color(hex: 0x1D1014), surfaceElevated: Color(hex: 0x2A161C),
            border: Color(hex: 0x47252E), borderAccent: Color(hex: 0xF4726A, alpha: 0.45),
            textPrimary: Color(hex: 0xF7E9E6), textSecondary: Color(hex: 0xC49BA0),
            gold: Color(hex: 0xF4726A), goldSoft: Color(hex: 0xF4726A, alpha: 0.16),
            success: Color(hex: 0x4ADE80), successContainer: Color(hex: 0x4ADE80, alpha: 0.14),
            failure: Color(hex: 0xFF5C77), failureContainer: Color(hex: 0xFF5C77, alpha: 0.16),
            aura: Color(hex: 0xE879F9), auraContainer: Color(hex: 0xE879F9, alpha: 0.15),
            magicGold: Color(hex: 0xFACC15), magicContainer: Color(hex: 0xFACC15, alpha: 0.16)
        ),
        MagiumPalette(
            id: "royal-sapphire", displayName: "Royal Sapphire", subtitle: "Starlit indigo & silver", isDark: true,
            background: Color(hex: 0x0B1024), backgroundAccent: Color(hex: 0x121B3D),
            surface: Color(hex: 0x141D3B), surfaceElevated: Color(hex: 0x1C274E),
            border: Color(hex: 0x2E3D70), borderAccent: Color(hex: 0x7AA2F7, alpha: 0.45),
            textPrimary: Color(hex: 0xE8EEFF), textSecondary: Color(hex: 0x99A9D6),
            gold: Color(hex: 0x7AA2F7), goldSoft: Color(hex: 0x7AA2F7, alpha: 0.16),
            success: Color(hex: 0x73DACA), successContainer: Color(hex: 0x73DACA, alpha: 0.14),
            failure: Color(hex: 0xF7768E), failureContainer: Color(hex: 0xF7768E, alpha: 0.15),
            aura: Color(hex: 0xBB9AF7), auraContainer: Color(hex: 0xBB9AF7, alpha: 0.15),
            magicGold: Color(hex: 0xE0AF68), magicContainer: Color(hex: 0xE0AF68, alpha: 0.16)
        ),
        MagiumPalette(
            id: "catppuccin-latte", displayName: "Catppuccin Latte", subtitle: "Soft daylight cream & mauve", isDark: false,
            background: Color(hex: 0xEFF1F5), backgroundAccent: Color(hex: 0xE6E9EF),
            surface: Color(hex: 0xF8F9FC), surfaceElevated: Color(hex: 0xFFFFFF),
            border: Color(hex: 0xCCD0DA), borderAccent: Color(hex: 0x8839EF, alpha: 0.48),
            textPrimary: Color(hex: 0x4C4F69), textSecondary: Color(hex: 0x6C6F85),
            gold: Color(hex: 0x8839EF), goldSoft: Color(hex: 0x8839EF, alpha: 0.13),
            success: Color(hex: 0x40A02B), successContainer: Color(hex: 0x40A02B, alpha: 0.12),
            failure: Color(hex: 0xD20F39), failureContainer: Color(hex: 0xD20F39, alpha: 0.12),
            aura: Color(hex: 0x1E66F5), auraContainer: Color(hex: 0x1E66F5, alpha: 0.12),
            magicGold: Color(hex: 0xDF8E1D), magicContainer: Color(hex: 0xDF8E1D, alpha: 0.14)
        ),
        MagiumPalette(
            id: "catppuccin-mocha", displayName: "Catppuccin Mocha", subtitle: "Cozy lavender twilight", isDark: true,
            background: Color(hex: 0x1E1E2E), backgroundAccent: Color(hex: 0x242437),
            surface: Color(hex: 0x27273C), surfaceElevated: Color(hex: 0x313244),
            border: Color(hex: 0x45475A), borderAccent: Color(hex: 0xCBA6F7, alpha: 0.45),
            textPrimary: Color(hex: 0xCDD6F4), textSecondary: Color(hex: 0xA6ADC8),
            gold: Color(hex: 0xCBA6F7), goldSoft: Color(hex: 0xCBA6F7, alpha: 0.15),
            success: Color(hex: 0xA6E3A1), successContainer: Color(hex: 0xA6E3A1, alpha: 0.14),
            failure: Color(hex: 0xF38BA8), failureContainer: Color(hex: 0xF38BA8, alpha: 0.15),
            aura: Color(hex: 0x89B4FA), auraContainer: Color(hex: 0x89B4FA, alpha: 0.15),
            magicGold: Color(hex: 0xF9E2AF), magicContainer: Color(hex: 0xF9E2AF, alpha: 0.16)
        ),
        MagiumPalette(
            id: "midnight-oled", displayName: "Midnight OLED", subtitle: "Pure pitch-black AMOLED", isDark: true,
            background: Color(hex: 0x000000), backgroundAccent: Color(hex: 0x06070A),
            surface: Color(hex: 0x0C0E14), surfaceElevated: Color(hex: 0x141822),
            border: Color(hex: 0x242834), borderAccent: Color(hex: 0xE4B85E, alpha: 0.42),
            textPrimary: Color(hex: 0xECE6DA), textSecondary: Color(hex: 0x96928A),
            gold: Color(hex: 0xE4B85E), goldSoft: Color(hex: 0xE4B85E, alpha: 0.15),
            success: Color(hex: 0x4DD9A0), successContainer: Color(hex: 0x4DD9A0, alpha: 0.14),
            failure: Color(hex: 0xF46B7D), failureContainer: Color(hex: 0xF46B7D, alpha: 0.15),
            aura: Color(hex: 0xBB94FF), auraContainer: Color(hex: 0xBB94FF, alpha: 0.15),
            magicGold: Color(hex: 0xFFD875), magicContainer: Color(hex: 0xFFD875, alpha: 0.16)
        ),
    ]

    static func palette(for id: String) -> MagiumPalette {
        all.first(where: { $0.id == id }) ?? all[0]
    }

    static func storyFont(family: String, size: CGFloat, weight: Font.Weight = .regular) -> Font {
        switch family {
        case "book":
            return .custom("Georgia", size: size).weight(weight)
        case "sans", "humanist":
            return .system(size: size, weight: weight, design: .default)
        case "condensed":
            return .custom("AvenirNextCondensed-Regular", size: size + 1).weight(weight)
        case "rounded":
            return .system(size: size, weight: weight, design: .rounded)
        case "typewriter", "mono":
            return .system(size: size - 1, weight: weight, design: .monospaced)
        default:
            return .system(size: size, weight: weight, design: .serif)
        }
    }

    static func eyeFilterColor(preset: String, strength: Float) -> Color {
        let a = Double(min(max(strength, 0.05), 0.65))
        switch preset {
        case "warm":
            return Color(hex: 0xFF9838, alpha: a * 0.65)
        case "sepia":
            return Color(hex: 0xC48B45, alpha: a * 0.65)
        case "rose":
            return Color(hex: 0xFF8898, alpha: a * 0.55)
        case "night-dim":
            return Color(hex: 0x0A0806, alpha: a * 0.85)
        default:
            return Color(hex: 0xFFA834, alpha: a * 0.60)
        }
    }
}
