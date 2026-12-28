import SwiftUI

struct AchievementsView: View {
    @EnvironmentObject var store: MagiumStore
    @Environment(\.horizontalSizeClass) private var hSizeClass
    @State private var selectedBook: Int = 1

    var body: some View {
        let pal = store.palette
        guard let snap = store.snapshot else {
            return AnyView(ProgressView().tint(pal.gold))
        }
        let books = snap.achievements_books
        let currentBook = books.first(where: { $0.book_num == selectedBook }) ?? books.first
        let columns = hSizeClass == .regular
            ? [GridItem(.flexible(), spacing: 14), GridItem(.flexible(), spacing: 14)]
            : [GridItem(.flexible())]
        let pct = snap.total_achievements_count > 0
            ? Double(snap.total_achievements_unlocked) / Double(snap.total_achievements_count)
            : 0.0

        return AnyView(
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    HStack {
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Achievements")
                                .font(.title.weight(.bold))
                                .foregroundColor(pal.textPrimary)
                            Text("\(snap.total_achievements_unlocked) / \(snap.total_achievements_count) Unlocked across Books 1–3")
                                .font(.subheadline)
                                .foregroundColor(pal.textSecondary)
                        }
                        Spacer()
                        Text("\(Int(pct * 100))%")
                            .font(.title2.weight(.bold))
                            .foregroundColor(pal.gold)
                    }

                    ProgressView(value: pct)
                        .tint(pal.gold)

                    Picker("Book", selection: $selectedBook) {
                        ForEach(books) { book in
                            Text("\(book.book_label) (\(book.unlocked_count)/\(book.total_count))")
                                .tag(book.book_num)
                        }
                    }
                    .pickerStyle(.segmented)

                    if let book = currentBook {
                        ForEach(book.chapters) { chapter in
                            VStack(alignment: .leading, spacing: 12) {
                                HStack {
                                    Text(chapter.chapter_label)
                                        .font(.headline)
                                        .foregroundColor(pal.gold)
                                    Spacer()
                                    Text("\(chapter.unlocked_count)/\(chapter.total_count)")
                                        .font(.caption.weight(.bold))
                                        .foregroundColor(pal.textSecondary)
                                }

                                LazyVGrid(columns: columns, spacing: 12) {
                                    ForEach(chapter.items) { item in
                                        HStack(alignment: .top, spacing: 12) {
                                            Image(systemName: item.unlocked ? "trophy.fill" : "lock.fill")
                                                .font(.title3)
                                                .foregroundColor(item.unlocked ? pal.gold : pal.textSecondary.opacity(0.4))
                                                .frame(width: 30)
                                            VStack(alignment: .leading, spacing: 4) {
                                                Text(item.title)
                                                    .font(.subheadline.weight(.bold))
                                                    .foregroundColor(item.unlocked ? pal.textPrimary : pal.textSecondary)
                                                Text(item.caption)
                                                    .font(.caption)
                                                    .foregroundColor(pal.textSecondary)
                                                    .fixedSize(horizontal: false, vertical: true)
                                            }
                                            Spacer(minLength: 0)
                                        }
                                        .padding(14)
                                        .background(item.unlocked ? pal.surfaceElevated : pal.surface)
                                        .overlay(
                                            RoundedRectangle(cornerRadius: 14)
                                                .stroke(item.unlocked ? pal.borderAccent : pal.border, lineWidth: 1)
                                        )
                                        .clipShape(RoundedRectangle(cornerRadius: 14))
                                    }
                                }
                            }
                        }
                    }
                }
                .padding(hSizeClass == .regular ? 32 : 18)
                .padding(.bottom, 100)
                .frame(maxWidth: 980)
                .frame(maxWidth: .infinity)
            }
            .background(pal.background)
        )
    }
}
