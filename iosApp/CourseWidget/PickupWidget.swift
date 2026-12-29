import SwiftUI
import WidgetKit

// MARK: - Timeline

struct PickupWidgetEntry: TimelineEntry {
    let date: Date
}

struct PickupWidgetProvider: TimelineProvider {
    func placeholder(in context: Context) -> PickupWidgetEntry {
        PickupWidgetEntry(date: Date())
    }

    func getSnapshot(in context: Context, completion: @escaping (PickupWidgetEntry) -> Void) {
        completion(PickupWidgetEntry(date: Date()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<PickupWidgetEntry>) -> Void) {
        completion(Timeline(entries: [PickupWidgetEntry(date: Date())], policy: .never))
    }
}

// MARK: - Widget Definition

struct NexioPickupWidget: Widget {
    static let kind = "NexioPickupWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: Self.kind, provider: PickupWidgetProvider()) { entry in
            PickupWidgetView(entry: entry)
        }
        .configurationDisplayName("快递取件")
        .description("一键打开菜鸟、淘宝、拼多多取件身份码与待取列表。")
        .supportedFamilies([.systemSmall, .systemMedium])
        .contentMarginsDisabled()
        .containerBackgroundRemovable(true)
    }
}

// MARK: - Items & Palette (aligned with DesktopCourseWidgets)

private struct PickupWidgetItem: Identifiable {
    let id: String
    let mark: String
    let shortLabel: String
    let lightHex: UInt32
    let darkHex: UInt32

    var url: URL {
        URL(string: "nexioschedule://pickup/\(id)")!
    }
}

private enum PickupWidgetItems {
    static let primary: [PickupWidgetItem] = [
        PickupWidgetItem(id: "cainiao", mark: "菜", shortLabel: "菜鸟码", lightHex: 0x1677FF, darkHex: 0x4DA3FF),
        PickupWidgetItem(id: "taobao", mark: "淘", shortLabel: "淘宝码", lightHex: 0xFF5000, darkHex: 0xFF7A3D),
        PickupWidgetItem(id: "pinduoduo", mark: "拼", shortLabel: "拼多多码", lightHex: 0xE02E24, darkHex: 0xFF5C52),
    ]

    static let pending: [PickupWidgetItem] = [
        PickupWidgetItem(id: "taobao_pending", mark: "淘", shortLabel: "淘宝待取", lightHex: 0xFF5000, darkHex: 0xFF7A3D),
        PickupWidgetItem(id: "pinduoduo_pending", mark: "拼", shortLabel: "拼多多待取", lightHex: 0xE02E24, darkHex: 0xFF5C52),
    ]
}

private struct PickupWidgetPalette {
    let colorScheme: ColorScheme
    let renderingMode: WidgetRenderingMode
    let showsBackground: Bool

    var isMonochrome: Bool { renderingMode != .fullColor || !showsBackground }
    var primary: Color { isMonochrome ? .primary : pickupColor(colorScheme == .dark ? 0xEEEEEE : 0x1A1A1A) }
    var secondary: Color { isMonochrome ? Color.primary.opacity(0.75) : primary.opacity(0.55) }
    var header: Color { isMonochrome ? .primary : primary.opacity(0.60) }
    var background: Color { pickupColor(colorScheme == .dark ? 0x1A1A1A : 0xF7F7F7) }
    var cardBackground: Color {
        if isMonochrome { return Color.primary.opacity(0.06) }
        return pickupColor(colorScheme == .dark ? 0x262626 : 0xFFFFFF)
    }

    func accent(for item: PickupWidgetItem) -> Color {
        if isMonochrome { return .primary }
        return pickupColor(colorScheme == .dark ? item.darkHex : item.lightHex)
    }

    func badgeFill(for item: PickupWidgetItem) -> Color {
        if isMonochrome { return Color.primary.opacity(0.14) }
        return accent(for: item).opacity(colorScheme == .dark ? 0.22 : 0.14)
    }
}

private func pickupColor(_ hex: UInt32) -> Color {
    Color(
        .sRGB,
        red: Double((hex >> 16) & 0xFF) / 255.0,
        green: Double((hex >> 8) & 0xFF) / 255.0,
        blue: Double(hex & 0xFF) / 255.0,
        opacity: 1.0
    )
}

// MARK: - Views

struct PickupWidgetView: View {
    let entry: PickupWidgetEntry
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.widgetRenderingMode) private var renderingMode
    @Environment(\.showsWidgetContainerBackground) private var showsBackground

    private var palette: PickupWidgetPalette {
        PickupWidgetPalette(
            colorScheme: colorScheme,
            renderingMode: renderingMode,
            showsBackground: showsBackground
        )
    }

    var body: some View {
        Group {
            if family == .systemSmall {
                smallLayout
            } else {
                mediumLayout
            }
        }
        .padding(.horizontal, 11)
        .padding(.vertical, 11)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .containerBackground(for: .widget) { palette.background }
    }

    private var headerBar: some View {
        HStack(spacing: 5) {
            Image(systemName: "shippingbox.fill")
                .font(.system(size: 13, weight: .semibold))
                .widgetAccentable()
                .accessibilityHidden(true)
            Text("快递取件")
                .lineLimit(1)
            Spacer(minLength: 3)
            if family != .systemSmall {
                Text("身份码 · 待取")
                    .font(.system(size: 11, weight: .medium))
                    .foregroundStyle(palette.secondary)
                    .lineLimit(1)
            }
        }
        .font(.system(size: 14, weight: .bold))
        .foregroundStyle(palette.header)
        .padding(.horizontal, 4)
    }

    private var smallLayout: some View {
        VStack(spacing: 6) {
            headerBar
            ForEach(PickupWidgetItems.primary) { item in
                Link(destination: item.url) {
                    HStack(spacing: 8) {
                        Text(item.mark)
                            .font(.system(size: 12, weight: .bold))
                            .foregroundStyle(palette.accent(for: item))
                            .widgetAccentable()
                            .frame(width: 22, height: 22)
                            .background(palette.badgeFill(for: item), in: RoundedRectangle(cornerRadius: 6, style: .continuous))
                        Text(item.shortLabel)
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(palette.primary)
                            .lineLimit(1)
                        Spacer(minLength: 0)
                        Image(systemName: "chevron.right")
                            .font(.system(size: 10, weight: .semibold))
                            .foregroundStyle(palette.secondary)
                    }
                    .padding(.horizontal, 9)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .background(palette.cardBackground, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                }
            }
        }
        .widgetURL(PickupWidgetItems.primary[0].url)
    }

    private var mediumLayout: some View {
        VStack(spacing: 8) {
            headerBar
            HStack(spacing: 8) {
                ForEach(PickupWidgetItems.primary) { item in
                    Link(destination: item.url) {
                        VStack(spacing: 5) {
                            Text(item.mark)
                                .font(.system(size: 16, weight: .bold))
                                .foregroundStyle(palette.accent(for: item))
                                .widgetAccentable()
                                .frame(width: 30, height: 30)
                                .background(palette.badgeFill(for: item), in: RoundedRectangle(cornerRadius: 9, style: .continuous))
                            Text(item.shortLabel)
                                .font(.system(size: 13, weight: .medium))
                                .foregroundStyle(palette.primary)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                        }
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                        .background(palette.cardBackground, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
            }
            HStack(spacing: 8) {
                ForEach(PickupWidgetItems.pending) { item in
                    Link(destination: item.url) {
                        HStack(spacing: 6) {
                            Circle()
                                .fill(palette.accent(for: item))
                                .frame(width: 6, height: 6)
                                .widgetAccentable()
                            Text(item.shortLabel)
                                .font(.system(size: 12, weight: .medium))
                                .foregroundStyle(palette.primary)
                                .lineLimit(1)
                                .minimumScaleFactor(0.85)
                            Spacer(minLength: 0)
                            Image(systemName: "arrow.up.right")
                                .font(.system(size: 10, weight: .semibold))
                                .foregroundStyle(palette.secondary)
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .frame(maxWidth: .infinity)
                        .background(palette.cardBackground, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }
                }
            }
        }
    }
}
