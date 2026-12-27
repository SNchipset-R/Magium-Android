#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

use directories::ProjectDirs;
use eframe::egui;
use magium_core::{MagiumEngine, UserSettings};
use std::collections::BTreeMap;
use std::path::PathBuf;

static ICON_PNG: &[u8] = include_bytes!("../../assets/magium_icon_512.png");

#[derive(PartialEq, Eq, Clone, Copy)]
enum Tab {
    Story,
    Stats,
    Saves,
    Achievements,
    Settings,
    Menu,
}

struct DesktopPalette {
    id: &'static str,
    name: &'static str,
    dark: bool,
    bg: egui::Color32,
    surface: egui::Color32,
    text: egui::Color32,
    muted: egui::Color32,
    accent: egui::Color32,
}

const PALETTES: &[DesktopPalette] = &[
    DesktopPalette {
        id: "obsidian-grimoire",
        name: "Obsidian Grimoire",
        dark: true,
        bg: egui::Color32::from_rgb(12, 14, 20),
        surface: egui::Color32::from_rgb(24, 28, 40),
        text: egui::Color32::from_rgb(240, 233, 218),
        muted: egui::Color32::from_rgb(167, 160, 148),
        accent: egui::Color32::from_rgb(226, 180, 90),
    },
    DesktopPalette {
        id: "original-dark",
        name: "Arcane Vortex",
        dark: true,
        bg: egui::Color32::from_rgb(10, 17, 26),
        surface: egui::Color32::from_rgb(20, 32, 48),
        text: egui::Color32::from_rgb(234, 244, 255),
        muted: egui::Color32::from_rgb(147, 174, 203),
        accent: egui::Color32::from_rgb(56, 189, 248),
    },
    DesktopPalette {
        id: "varathia-parchment",
        name: "Varathia Parchment",
        dark: false,
        bg: egui::Color32::from_rgb(245, 237, 224),
        surface: egui::Color32::from_rgb(253, 248, 238),
        text: egui::Color32::from_rgb(36, 27, 18),
        muted: egui::Color32::from_rgb(107, 91, 74),
        accent: egui::Color32::from_rgb(159, 104, 24),
    },
    DesktopPalette {
        id: "emerald-spire",
        name: "Emerald Spire",
        dark: true,
        bg: egui::Color32::from_rgb(8, 19, 16),
        surface: egui::Color32::from_rgb(18, 36, 30),
        text: egui::Color32::from_rgb(231, 240, 234),
        muted: egui::Color32::from_rgb(148, 176, 164),
        accent: egui::Color32::from_rgb(100, 216, 176),
    },
    DesktopPalette {
        id: "crimson-dragon",
        name: "Crimson Dragon",
        dark: true,
        bg: egui::Color32::from_rgb(20, 11, 13),
        surface: egui::Color32::from_rgb(34, 18, 22),
        text: egui::Color32::from_rgb(247, 233, 230),
        muted: egui::Color32::from_rgb(196, 155, 160),
        accent: egui::Color32::from_rgb(244, 114, 106),
    },
    DesktopPalette {
        id: "midnight-oled",
        name: "Midnight OLED",
        dark: true,
        bg: egui::Color32::from_rgb(0, 0, 0),
        surface: egui::Color32::from_rgb(16, 18, 24),
        text: egui::Color32::from_rgb(236, 230, 218),
        muted: egui::Color32::from_rgb(150, 146, 138),
        accent: egui::Color32::from_rgb(228, 184, 94),
    },
];

fn palette_for(id: &str) -> &'static DesktopPalette {
    PALETTES.iter().find(|p| p.id == id).unwrap_or(&PALETTES[0])
}

struct MagiumDesktopApp {
    engine: MagiumEngine,
    tab: Tab,
    pending_stats: BTreeMap<String, i64>,
    import_buf: String,
    status_msg: Option<String>,
    selected_book_ach: usize,
    save_page: usize,
    scroll_reset: bool,
}

impl MagiumDesktopApp {
    fn new() -> Self {
        let storage_path: Option<PathBuf> = ProjectDirs::from("com", "SNchipset", "Magium")
            .map(|d| d.data_dir().join("magium_store.json"));
        let engine = MagiumEngine::load_embedded(storage_path)
            .expect("Failed initializing Magium core engine");
        Self {
            engine,
            tab: Tab::Story,
            pending_stats: BTreeMap::new(),
            import_buf: String::new(),
            status_msg: None,
            selected_book_ach: 0,
            save_page: 0,
            scroll_reset: false,
        }
    }
}

impl eframe::App for MagiumDesktopApp {
    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        let settings: UserSettings = self.engine.store.settings.clone();
        let pal = palette_for(&settings.theme);

        let mut visuals = if pal.dark {
            egui::Visuals::dark()
        } else {
            egui::Visuals::light()
        };
        visuals.panel_fill = pal.bg;
        visuals.window_fill = pal.surface;
        visuals.widgets.noninteractive.bg_fill = pal.surface;
        visuals.widgets.inactive.bg_fill = pal.surface;
        visuals.widgets.hovered.bg_fill = pal.surface.linear_multiply(1.15);
        visuals.override_text_color = Some(pal.text);
        ctx.set_visuals(visuals);

        let snap = self.engine.build_full_snapshot(self.tab == Tab::Stats);

        egui::TopBottomPanel::top("header")
            .frame(egui::Frame::none().fill(pal.surface).inner_margin(egui::Margin::symmetric(18.0, 10.0)))
            .show(ctx, |ui| {
                ui.horizontal(|ui| {
                    ui.vertical(|ui| {
                        ui.label(
                            egui::RichText::new("Magium")
                                .size(22.0)
                                .strong()
                                .color(pal.accent),
                        );
                        ui.label(
                            egui::RichText::new(&snap.scene.header)
                                .size(12.5)
                                .color(pal.muted),
                        );
                    });

                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        if ui.selectable_label(self.tab == Tab::Menu, "Menu").clicked() {
                            self.tab = Tab::Menu;
                        }
                        if ui.selectable_label(self.tab == Tab::Settings, "Settings").clicked() {
                            self.tab = Tab::Settings;
                        }
                        if ui.selectable_label(self.tab == Tab::Achievements, "Trophies").clicked() {
                            self.tab = Tab::Achievements;
                        }
                        if ui.selectable_label(self.tab == Tab::Saves, "Saves").clicked() {
                            self.tab = Tab::Saves;
                        }
                        let pts_label = if snap.scene.available_points > 0 {
                            format!("Stats (+{})", snap.scene.available_points)
                        } else {
                            "Stats".to_string()
                        };
                        if ui.selectable_label(self.tab == Tab::Stats, pts_label).clicked() {
                            self.tab = Tab::Stats;
                        }
                        if ui.selectable_label(self.tab == Tab::Story, "Story").clicked() {
                            self.tab = Tab::Story;
                        }
                        if snap.scene.can_undo && ui.button("Undo").clicked() {
                            let _ = self.engine.undo_choice();
                            self.scroll_reset = true;
                        }
                        if ui.button("Quick Save").clicked() {
                            self.engine.quick_save();
                            self.status_msg = Some("Quick Save updated!".into());
                        }
                    });
                });
            });

        if let Some(msg) = self.status_msg.clone() {
            egui::TopBottomPanel::bottom("status")
                .frame(egui::Frame::none().fill(pal.surface).inner_margin(8.0))
                .show(ctx, |ui| {
                    ui.horizontal(|ui| {
                        ui.label(egui::RichText::new(msg).color(pal.accent));
                        if ui.small_button("Dismiss").clicked() {
                            self.status_msg = None;
                        }
                    });
                });
        }

        egui::CentralPanel::default().show(ctx, |ui| {
            let max_w = 780.0_f32.min(ui.available_width() - 24.0).max(320.0);
            ui.vertical_centered(|ui| {
                ui.set_max_width(max_w);
                let mut scroll = egui::ScrollArea::vertical().auto_shrink([false, false]);
                if self.scroll_reset {
                    scroll = scroll.vertical_scroll_offset(0.0);
                    self.scroll_reset = false;
                }
                scroll.show(ui, |ui| {
                    ui.add_space(12.0);
                    match self.tab {
                        Tab::Story => {
                            if snap.scene.checkpoint_reached {
                                ui.colored_label(pal.accent, &snap.scene.checkpoint_banner);
                                ui.add_space(6.0);
                            }
                            for sc in &snap.scene.stat_checks {
                                let c = if sc.success {
                                    egui::Color32::from_rgb(76, 214, 158)
                                } else {
                                    egui::Color32::from_rgb(242, 109, 125)
                                };
                                ui.colored_label(c, &sc.text);
                            }
                            if !snap.scene.stat_checks.is_empty() {
                                ui.add_space(8.0);
                            }

                            let font_px = 17.0 * settings.font_scale;
                            for p in &snap.scene.paragraphs {
                                ui.label(egui::RichText::new(p).size(font_px).color(pal.text));
                                ui.add_space(12.0 * settings.paragraph_spacing);
                            }

                            ui.separator();
                            ui.add_space(10.0);
                            for ch in &snap.scene.choices {
                                let btn = egui::Button::new(
                                    egui::RichText::new(format!("◆  {}", ch.text))
                                        .size(15.5 * settings.font_scale.clamp(0.85, 1.3))
                                        .color(pal.text),
                                )
                                .fill(pal.surface)
                                .min_size(egui::vec2(max_w, 42.0));
                                if ui.add(btn).clicked() {
                                    match self.engine.choose(ch.index) {
                                        Ok(Some(nav)) if nav == "stats" => self.tab = Tab::Stats,
                                        Ok(Some(nav)) if nav == "saves" => self.tab = Tab::Saves,
                                        Ok(_) => self.scroll_reset = true,
                                        Err(e) => self.status_msg = Some(e),
                                    }
                                }
                                ui.add_space(6.0);
                            }
                        }
                        Tab::Stats => {
                            let spent: i64 = self.pending_stats.values().sum();
                            let avail = (snap.stats.available_points - spent).max(0);
                            ui.heading(
                                egui::RichText::new(format!(
                                    "Stat Device — Available Points: {} (Max {})",
                                    avail, snap.stats.max_stat
                                ))
                                .color(pal.accent),
                            );
                            ui.add_space(10.0);
                            for st in &snap.stats.stats {
                                let pend = *self.pending_stats.get(&st.key).unwrap_or(&0);
                                let eff = st.value + pend;
                                ui.horizontal(|ui| {
                                    ui.label(
                                        egui::RichText::new(format!(
                                            "{}: {} / {}",
                                            st.label, eff, st.max_value
                                        ))
                                        .size(16.0),
                                    );
                                    if st.spendable {
                                        if pend > 0 && ui.button("-").clicked() {
                                            if pend <= 1 {
                                                self.pending_stats.remove(&st.key);
                                            } else {
                                                self.pending_stats.insert(st.key.clone(), pend - 1);
                                            }
                                        }
                                        if avail > 0 && eff < st.max_value && ui.button("+").clicked() {
                                            self.pending_stats.insert(st.key.clone(), pend + 1);
                                        }
                                    }
                                });
                                ui.add_space(4.0);
                            }
                            if spent > 0 {
                                ui.add_space(10.0);
                                ui.horizontal(|ui| {
                                    if ui.button(format!("Confirm (+{})", spent)).clicked() {
                                        let _ = self.engine.apply_stat_allocations(&self.pending_stats);
                                        self.pending_stats.clear();
                                        self.status_msg = Some("Stats updated!".into());
                                    }
                                    if ui.button("Cancel").clicked() {
                                        self.pending_stats.clear();
                                    }
                                });
                            }
                        }
                        Tab::Saves => {
                            ui.heading(egui::RichText::new("Saves & Transfer").color(pal.accent));
                            ui.horizontal(|ui| {
                                if ui.button("Quick Load").clicked() {
                                    if self.engine.quick_load().is_ok() {
                                        self.tab = Tab::Story;
                                        self.scroll_reset = true;
                                    }
                                }
                                if snap.scene.has_checkpoint && ui.button("Load Checkpoint").clicked() {
                                    self.engine.load_checkpoint();
                                    self.tab = Tab::Story;
                                    self.scroll_reset = true;
                                }
                                if ui.button("Copy Export All").clicked() {
                                    if let Ok(code) = self.engine.export_all() {
                                        ui.output_mut(|o| o.copied_text = code);
                                        self.status_msg = Some("Export All copied to clipboard!".into());
                                    }
                                }
                            });
                            ui.add_space(8.0);
                            ui.label("Paste Magium Save / Export All / Legacy INI:");
                            ui.text_edit_singleline(&mut self.import_buf);
                            if ui.button("Smart Import").clicked() && !self.import_buf.trim().is_empty() {
                                match self.engine.import_smart(0, &self.import_buf) {
                                    Ok(m) => {
                                        self.import_buf.clear();
                                        self.status_msg = Some(m);
                                    }
                                    Err(e) => self.status_msg = Some(e),
                                }
                            }
                            ui.separator();
                            ui.horizontal(|ui| {
                                for pg in 0..5 {
                                    if ui
                                        .selectable_label(self.save_page == pg, format!("{}-{}", pg * 10, pg * 10 + 9))
                                        .clicked()
                                    {
                                        self.save_page = pg;
                                    }
                                }
                            });
                            for slot in snap.saves.iter().skip(self.save_page * 10).take(10) {
                                ui.horizontal(|ui| {
                                    let title = if slot.occupied { &slot.name } else { "Empty Slot" };
                                    ui.label(format!("Slot {}: {}", slot.index, title));
                                    if ui.small_button("Save").clicked() {
                                        self.engine.save_slot(slot.index);
                                        self.status_msg = Some(format!("Saved Slot {}", slot.index));
                                    }
                                    if slot.occupied && ui.small_button("Load").clicked() {
                                        let _ = self.engine.load_slot(slot.index);
                                        self.tab = Tab::Story;
                                        self.scroll_reset = true;
                                    }
                                });
                            }
                        }
                        Tab::Achievements => {
                            ui.heading(
                                egui::RichText::new(format!(
                                    "Achievements ({} / {})",
                                    snap.total_achievements_unlocked, snap.total_achievements_count
                                ))
                                .color(pal.accent),
                            );
                            ui.horizontal(|ui| {
                                for (i, b) in snap.achievements_books.iter().enumerate() {
                                    if ui
                                        .selectable_label(self.selected_book_ach == i, &b.book_label)
                                        .clicked()
                                    {
                                        self.selected_book_ach = i;
                                    }
                                }
                            });
                            if let Some(book) = snap.achievements_books.get(self.selected_book_ach) {
                                for ch in &book.chapters {
                                    ui.collapsing(
                                        format!("{} ({}/{})", ch.chapter_label, ch.unlocked_count, ch.total_count),
                                        |ui| {
                                            for item in &ch.items {
                                                let mark = if item.unlocked { "★" } else { "○" };
                                                ui.label(format!("{} {} — {}", mark, item.title, item.caption));
                                            }
                                        },
                                    );
                                }
                            }
                        }
                        Tab::Settings => {
                            let mut s = settings.clone();
                            let mut changed = false;
                            ui.heading(egui::RichText::new("Settings").color(pal.accent));
                            ui.label("Theme:");
                            ui.horizontal_wrapped(|ui| {
                                for p in PALETTES {
                                    if ui.selectable_label(s.theme == p.id, p.name).clicked() {
                                        s.theme = p.id.to_string();
                                        changed = true;
                                    }
                                }
                            });
                            ui.add_space(8.0);
                            if ui.add(egui::Slider::new(&mut s.font_scale, 0.75..=1.50).text("Font Size")).changed() {
                                changed = true;
                            }
                            if ui.add(egui::Slider::new(&mut s.paragraph_spacing, 0.7..=1.6).text("Paragraph Spacing")).changed() {
                                changed = true;
                            }
                            ui.separator();
                            ui.heading(egui::RichText::new("Eye Protection Filter").color(pal.accent));
                            if ui.checkbox(&mut s.eye_filter_enabled, "Enable Warm Eye Filter").changed() {
                                changed = true;
                            }
                            if s.eye_filter_enabled {
                                if ui.add(egui::Slider::new(&mut s.eye_filter_strength, 0.05..=0.55).text("Filter Strength")).changed() {
                                    changed = true;
                                }
                            }
                            ui.separator();
                            ui.label("Language (Native EN & FR chapters bundled):");
                            ui.horizontal_wrapped(|ui| {
                                for loc in &snap.locales {
                                    if ui.selectable_label(s.locale == loc.code, &loc.name).clicked() {
                                        s.locale = loc.code.clone();
                                        changed = true;
                                    }
                                }
                            });
                            if changed {
                                self.engine.update_settings(s);
                            }
                        }
                        Tab::Menu => {
                            ui.heading(egui::RichText::new("MAGIUM — By SNchipset").color(pal.accent));
                            ui.label("Desktop Edition (Linux & Windows) — Complete Books 1, 2 & 3");
                            ui.add_space(10.0);
                            if ui.button("New Game (Book 1)").clicked() {
                                self.engine.new_game();
                                self.tab = Tab::Story;
                                self.scroll_reset = true;
                            }
                            if ui.button("Jump to Book 2 (25 pts)").clicked() {
                                let _ = self.engine.jump_to_book(2, true);
                                self.tab = Tab::Story;
                                self.scroll_reset = true;
                            }
                            if ui.button("Jump to Book 3 (35 pts)").clicked() {
                                let _ = self.engine.jump_to_book(3, true);
                                self.tab = Tab::Story;
                                self.scroll_reset = true;
                            }
                            if ui.button("Activate Cheat Mode (+50 pts)").clicked() {
                                self.engine.activate_cheat_mode();
                                self.status_msg = Some("Cheat mode activated: 50 stat points!".into());
                            }
                        }
                    }
                    ui.add_space(28.0);
                });
            });
        });

        // Warm Eye Protection Filter overlay across entire viewport (click-through!)
        if settings.eye_filter_enabled {
            let alpha = (settings.eye_filter_strength.clamp(0.05, 0.65) * 180.0) as u8;
            let tint = egui::Color32::from_rgba_unmultiplied(255, 168, 60, alpha);
            let painter = ctx.layer_painter(egui::LayerId::new(
                egui::Order::Foreground,
                egui::Id::new("eye_filter"),
            ));
            painter.rect_filled(ctx.screen_rect(), 0.0, tint);
        }
    }
}

fn load_icon() -> egui::IconData {
    let img = image::load_from_memory(ICON_PNG)
        .expect("Failed decoding embedded icon")
        .into_rgba8();
    let (w, h) = img.dimensions();
    egui::IconData {
        rgba: img.into_raw(),
        width: w,
        height: h,
    }
}

fn main() -> eframe::Result<()> {
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default()
            .with_inner_size([960.0, 720.0])
            .with_min_inner_size([520.0, 480.0])
            .with_title("Magium — By SNchipset")
            .with_icon(load_icon()),
        ..Default::default()
    };
    eframe::run_native(
        "Magium",
        options,
        Box::new(|_cc| Ok(Box::new(MagiumDesktopApp::new()))),
    )
}
