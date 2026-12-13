import SwiftUI
import UIKit

// MARK: - Lucide Vector Stroke Icons (Moderation & Appeal Suite)

private enum TelefamIosModLucideKind {
    case back
    case close
    case chevronRight
    case chevronDown
    case shieldAlert
    case shieldCheck
    case banCircle
    case usersHidden
    case dollarCircle
    case calendar
    case heartFilled
    case fileShield
    case infoCircle
    case home
    case phone
    case camera
    case refresh
    case check
    case flash
    case flipCamera
    case faceGuide
    case idCard
}

private struct TelefamIosModLucideIcon: View {
    let kind: TelefamIosModLucideKind
    let color: Color
    var size: CGFloat = 20

    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let s = min(w, h)
            let sw = max(1.6, s * 0.088)
            let style = StrokeStyle(lineWidth: sw, lineCap: .round, lineJoin: .round)

            switch kind {
            case .back:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.62, y: h * 0.22))
                p.addLine(to: CGPoint(x: w * 0.34, y: h * 0.50))
                p.addLine(to: CGPoint(x: w * 0.62, y: h * 0.78))
                ctx.stroke(p, with: .color(color), style: style)

            case .close:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.26, y: h * 0.26))
                p.addLine(to: CGPoint(x: w * 0.74, y: h * 0.74))
                p.move(to: CGPoint(x: w * 0.74, y: h * 0.26))
                p.addLine(to: CGPoint(x: w * 0.26, y: h * 0.74))
                ctx.stroke(p, with: .color(color), style: style)

            case .chevronRight:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.38, y: h * 0.25))
                p.addLine(to: CGPoint(x: w * 0.64, y: h * 0.50))
                p.addLine(to: CGPoint(x: w * 0.38, y: h * 0.75))
                ctx.stroke(p, with: .color(color), style: style)

            case .chevronDown:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.25, y: h * 0.38))
                p.addLine(to: CGPoint(x: w * 0.50, y: h * 0.64))
                p.addLine(to: CGPoint(x: w * 0.75, y: h * 0.38))
                ctx.stroke(p, with: .color(color), style: style)

            case .shieldAlert, .shieldCheck:
                var shield = Path()
                shield.move(to: CGPoint(x: w * 0.50, y: h * 0.10))
                shield.addLine(to: CGPoint(x: w * 0.84, y: h * 0.24))
                shield.addQuadCurve(to: CGPoint(x: w * 0.50, y: h * 0.90), control: CGPoint(x: w * 0.84, y: h * 0.66))
                shield.addQuadCurve(to: CGPoint(x: w * 0.16, y: h * 0.24), control: CGPoint(x: w * 0.16, y: h * 0.66))
                shield.closeSubpath()
                ctx.stroke(shield, with: .color(color), style: style)

                if kind == .shieldAlert {
                    var line = Path()
                    line.move(to: CGPoint(x: w * 0.50, y: h * 0.36))
                    line.addLine(to: CGPoint(x: w * 0.50, y: h * 0.56))
                    ctx.stroke(line, with: .color(color), style: style)
                    ctx.fill(
                        Circle().path(in: CGRect(x: w * 0.46, y: h * 0.64, width: w * 0.08, height: w * 0.08)),
                        with: .color(color)
                    )
                } else {
                    var chk = Path()
                    chk.move(to: CGPoint(x: w * 0.35, y: h * 0.51))
                    chk.addLine(to: CGPoint(x: w * 0.46, y: h * 0.63))
                    chk.addLine(to: CGPoint(x: w * 0.67, y: h * 0.40))
                    ctx.stroke(chk, with: .color(color), style: style)
                }

            case .banCircle:
                ctx.stroke(Circle().path(in: CGRect(x: w * 0.15, y: h * 0.15, width: w * 0.70, height: h * 0.70)), with: .color(color), style: style)
                var slash = Path()
                slash.move(to: CGPoint(x: w * 0.26, y: h * 0.26))
                slash.addLine(to: CGPoint(x: w * 0.74, y: h * 0.74))
                ctx.stroke(slash, with: .color(color), style: style)

            case .usersHidden:
                ctx.stroke(Circle().path(in: CGRect(x: w * 0.20, y: h * 0.22, width: w * 0.28, height: w * 0.28)), with: .color(color), style: style)
                ctx.stroke(Circle().path(in: CGRect(x: w * 0.52, y: h * 0.26, width: w * 0.24, height: w * 0.24)), with: .color(color), style: style)
                var arc = Path()
                arc.move(to: CGPoint(x: w * 0.14, y: h * 0.78))
                arc.addQuadCurve(to: CGPoint(x: w * 0.58, y: h * 0.78), control: CGPoint(x: w * 0.36, y: h * 0.56))
                ctx.stroke(arc, with: .color(color), style: style)
                var arc2 = Path()
                arc2.move(to: CGPoint(x: w * 0.56, y: h * 0.76))
                arc2.addQuadCurve(to: CGPoint(x: w * 0.86, y: h * 0.76), control: CGPoint(x: w * 0.72, y: h * 0.58))
                ctx.stroke(arc2, with: .color(color), style: style)

            case .dollarCircle:
                ctx.stroke(Circle().path(in: CGRect(x: w * 0.14, y: h * 0.14, width: w * 0.72, height: h * 0.72)), with: .color(color), style: style)
                var v = Path()
                v.move(to: CGPoint(x: w * 0.50, y: h * 0.26))
                v.addLine(to: CGPoint(x: w * 0.50, y: h * 0.74))
                v.move(to: CGPoint(x: w * 0.60, y: h * 0.36))
                v.addQuadCurve(to: CGPoint(x: w * 0.42, y: h * 0.44), control: CGPoint(x: w * 0.46, y: h * 0.31))
                v.addQuadCurve(to: CGPoint(x: w * 0.60, y: h * 0.58), control: CGPoint(x: w * 0.62, y: h * 0.48))
                v.addQuadCurve(to: CGPoint(x: w * 0.40, y: h * 0.64), control: CGPoint(x: w * 0.52, y: h * 0.70))
                ctx.stroke(v, with: .color(color), style: style)

            case .calendar:
                let rect = CGRect(x: w * 0.16, y: h * 0.22, width: w * 0.68, height: h * 0.62)
                ctx.stroke(RoundedRectangle(cornerRadius: s * 0.12).path(in: rect), with: .color(color), style: style)
                var p = Path()
                p.move(to: CGPoint(x: w * 0.34, y: h * 0.14))
                p.addLine(to: CGPoint(x: w * 0.34, y: h * 0.28))
                p.move(to: CGPoint(x: w * 0.66, y: h * 0.14))
                p.addLine(to: CGPoint(x: w * 0.66, y: h * 0.28))
                p.move(to: CGPoint(x: w * 0.16, y: h * 0.42))
                p.addLine(to: CGPoint(x: w * 0.84, y: h * 0.42))
                ctx.stroke(p, with: .color(color), style: style)

            case .heartFilled:
                var hPath = Path()
                hPath.move(to: CGPoint(x: w * 0.50, y: h * 0.82))
                hPath.addCurve(to: CGPoint(x: w * 0.14, y: h * 0.38), control1: CGPoint(x: w * 0.26, y: h * 0.68), control2: CGPoint(x: w * 0.14, y: h * 0.54))
                hPath.addCurve(to: CGPoint(x: w * 0.50, y: h * 0.30), control1: CGPoint(x: w * 0.14, y: h * 0.20), control2: CGPoint(x: w * 0.40, y: h * 0.18))
                hPath.addCurve(to: CGPoint(x: w * 0.86, y: h * 0.38), control1: CGPoint(x: w * 0.60, y: h * 0.18), control2: CGPoint(x: w * 0.86, y: h * 0.20))
                hPath.addCurve(to: CGPoint(x: w * 0.50, y: h * 0.82), control1: CGPoint(x: w * 0.86, y: h * 0.54), control2: CGPoint(x: w * 0.74, y: h * 0.68))
                hPath.closeSubpath()
                ctx.fill(hPath, with: .color(color))

            case .fileShield:
                let doc = CGRect(x: w * 0.18, y: h * 0.14, width: w * 0.50, height: h * 0.70)
                ctx.stroke(RoundedRectangle(cornerRadius: s * 0.10).path(in: doc), with: .color(color), style: style)
                var lines = Path()
                lines.move(to: CGPoint(x: w * 0.28, y: h * 0.34))
                lines.addLine(to: CGPoint(x: w * 0.56, y: h * 0.34))
                lines.move(to: CGPoint(x: w * 0.28, y: h * 0.50))
                lines.addLine(to: CGPoint(x: w * 0.52, y: h * 0.50))
                lines.move(to: CGPoint(x: w * 0.28, y: h * 0.66))
                lines.addLine(to: CGPoint(x: w * 0.44, y: h * 0.66))
                ctx.stroke(lines, with: .color(color), style: style)
                var mini = Path()
                mini.move(to: CGPoint(x: w * 0.72, y: h * 0.46))
                mini.addLine(to: CGPoint(x: w * 0.88, y: h * 0.53))
                mini.addQuadCurve(to: CGPoint(x: w * 0.72, y: h * 0.84), control: CGPoint(x: w * 0.88, y: h * 0.74))
                mini.addQuadCurve(to: CGPoint(x: w * 0.56, y: h * 0.53), control: CGPoint(x: w * 0.56, y: h * 0.74))
                mini.closeSubpath()
                ctx.fill(mini, with: .color(color))

            case .infoCircle:
                ctx.stroke(Circle().path(in: CGRect(x: w * 0.14, y: h * 0.14, width: w * 0.72, height: h * 0.72)), with: .color(color), style: style)
                ctx.fill(Circle().path(in: CGRect(x: w * 0.46, y: h * 0.30, width: w * 0.08, height: w * 0.08)), with: .color(color))
                var stem = Path()
                stem.move(to: CGPoint(x: w * 0.50, y: h * 0.46))
                stem.addLine(to: CGPoint(x: w * 0.50, y: h * 0.68))
                ctx.stroke(stem, with: .color(color), style: style)

            case .home:
                var p = Path()
                p.move(to: CGPoint(x: w * 0.16, y: h * 0.46))
                p.addLine(to: CGPoint(x: w * 0.50, y: h * 0.16))
                p.addLine(to: CGPoint(x: w * 0.84, y: h * 0.46))
                p.move(to: CGPoint(x: w * 0.24, y: h * 0.42))
                p.addLine(to: CGPoint(x: w * 0.24, y: h * 0.82))
                p.addLine(to: CGPoint(x: w * 0.76, y: h * 0.82))
                p.addLine(to: CGPoint(x: w * 0.76, y: h * 0.42))
                ctx.stroke(p, with: .color(color), style: style)

            case .phone:
                let rect = CGRect(x: w * 0.28, y: h * 0.14, width: w * 0.44, height: h * 0.72)
                ctx.stroke(RoundedRectangle(cornerRadius: s * 0.12).path(in: rect), with: .color(color), style: style)
                ctx.fill(Circle().path(in: CGRect(x: w * 0.46, y: h * 0.70, width: w * 0.08, height: w * 0.08)), with: .color(color))

            case .camera:
                let rect = CGRect(x: w * 0.14, y: h * 0.28, width: w * 0.72, height: h * 0.52)
                ctx.stroke(RoundedRectangle(cornerRadius: s * 0.12).path(in: rect), with: .color(color), style: style)
                ctx.stroke(Circle().path(in: CGRect(x: w * 0.36, y: h * 0.40, width: w * 0.28, height: w * 0.28)), with: .color(color), style: style)

            case .refresh, .flipCamera:
                var arc = Path()
                arc.addArc(center: CGPoint(x: w * 0.50, y: h * 0.50), radius: s * 0.32, startAngle: .degrees(35), endAngle: .degrees(320), clockwise: false)
                ctx.stroke(arc, with: .color(color), style: style)
                var tip = Path()
                tip.move(to: CGPoint(x: w * 0.72, y: h * 0.22))
                tip.addLine(to: CGPoint(x: w * 0.78, y: h * 0.36))
                tip.addLine(to: CGPoint(x: w * 0.62, y: h * 0.36))
                ctx.stroke(tip, with: .color(color), style: style)

            case .check:
                var chk = Path()
                chk.move(to: CGPoint(x: w * 0.24, y: h * 0.52))
                chk.addLine(to: CGPoint(x: w * 0.43, y: h * 0.71))
                chk.addLine(to: CGPoint(x: w * 0.78, y: h * 0.32))
                ctx.stroke(chk, with: .color(color), style: style)

            case .flash:
                var bolt = Path()
                bolt.move(to: CGPoint(x: w * 0.56, y: h * 0.14))
                bolt.addLine(to: CGPoint(x: w * 0.28, y: h * 0.54))
                bolt.addLine(to: CGPoint(x: w * 0.48, y: h * 0.54))
                bolt.addLine(to: CGPoint(x: w * 0.42, y: h * 0.86))
                bolt.addLine(to: CGPoint(x: w * 0.74, y: h * 0.46))
                bolt.addLine(to: CGPoint(x: w * 0.52, y: h * 0.46))
                bolt.closeSubpath()
                ctx.stroke(bolt, with: .color(color), style: style)

            case .faceGuide:
                var b = Path()
                b.move(to: CGPoint(x: w * 0.14, y: h * 0.28))
                b.addLine(to: CGPoint(x: w * 0.14, y: h * 0.14))
                b.addLine(to: CGPoint(x: w * 0.28, y: h * 0.14))
                b.move(to: CGPoint(x: w * 0.72, y: h * 0.14))
                b.addLine(to: CGPoint(x: w * 0.86, y: h * 0.14))
                b.addLine(to: CGPoint(x: w * 0.86, y: h * 0.28))
                b.move(to: CGPoint(x: w * 0.14, y: h * 0.72))
                b.addLine(to: CGPoint(x: w * 0.14, y: h * 0.86))
                b.addLine(to: CGPoint(x: w * 0.28, y: h * 0.86))
                b.move(to: CGPoint(x: w * 0.72, y: h * 0.86))
                b.addLine(to: CGPoint(x: w * 0.86, y: h * 0.86))
                b.addLine(to: CGPoint(x: w * 0.86, y: h * 0.72))
                ctx.stroke(b, with: .color(color.opacity(0.42)), style: style)
                ctx.stroke(Ellipse().path(in: CGRect(x: w * 0.30, y: h * 0.24, width: w * 0.40, height: h * 0.50)), with: .color(color), style: style)
                var smile = Path()
                smile.move(to: CGPoint(x: w * 0.42, y: h * 0.56))
                smile.addQuadCurve(to: CGPoint(x: w * 0.58, y: h * 0.56), control: CGPoint(x: w * 0.50, y: h * 0.64))
                ctx.stroke(smile, with: .color(color), style: style)

            case .idCard:
                let rect = CGRect(x: w * 0.12, y: h * 0.24, width: w * 0.76, height: h * 0.52)
                ctx.stroke(RoundedRectangle(cornerRadius: s * 0.10).path(in: rect), with: .color(color), style: style)
                ctx.stroke(Circle().path(in: CGRect(x: w * 0.22, y: h * 0.38, width: w * 0.18, height: w * 0.18)), with: .color(color), style: style)
                var l = Path()
                l.move(to: CGPoint(x: w * 0.50, y: h * 0.42))
                l.addLine(to: CGPoint(x: w * 0.76, y: h * 0.42))
                l.move(to: CGPoint(x: w * 0.50, y: h * 0.58))
                l.addLine(to: CGPoint(x: w * 0.72, y: h * 0.58))
                ctx.stroke(l, with: .color(color), style: style)
            }
        }
        .frame(width: size, height: size)
    }
}

// MARK: - Custom 3D Graphics (Shields & Fresh Start Phone)

private struct TelefamIos3DShieldHero: View {
    enum Variant {
        case suspended
        case restored
        case underReview
    }
    let variant: Variant

    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let cx = w * 0.50
            let cy = h * 0.48

            let tint: Color = switch variant {
            case .suspended: Color(red: 0.85, green: 0.08, blue: 0.10)
            case .restored: Color(red: 0.11, green: 0.56, blue: 0.28)
            case .underReview: Color(red: 0.85, green: 0.47, blue: 0.02)
            }
            let darkTint: Color = switch variant {
            case .suspended: Color(red: 0.58, green: 0.03, blue: 0.05)
            case .restored: Color(red: 0.07, green: 0.36, blue: 0.17)
            case .underReview: Color(red: 0.62, green: 0.29, blue: 0.02)
            }

            // Soft 3D halo
            ctx.fill(
                Circle().path(in: CGRect(x: cx - w * 0.36, y: cy - w * 0.36, width: w * 0.72, height: w * 0.72)),
                with: .color(tint.opacity(0.08))
            )

            // Sparkle dots & plus/cross accents
            let dots: [(CGFloat, CGFloat, CGFloat)] = [
                (0.14, 0.28, 0.65), (0.84, 0.24, 0.75), (0.18, 0.70, 0.50), (0.82, 0.72, 0.55)
            ]
            for (dx, dy, op) in dots {
                ctx.fill(Circle().path(in: CGRect(x: w * dx - 2.5, y: h * dy - 2.5, width: 5, height: 5)), with: .color(tint.opacity(op)))
            }

            // 3D beveled shield shape
            var shield = Path()
            shield.move(to: CGPoint(x: cx, y: h * 0.16))
            shield.addLine(to: CGPoint(x: w * 0.72, y: h * 0.26))
            shield.addQuadCurve(to: CGPoint(x: cx, y: h * 0.79), control: CGPoint(x: w * 0.73, y: h * 0.60))
            shield.addQuadCurve(to: CGPoint(x: w * 0.28, y: h * 0.26), control: CGPoint(x: w * 0.27, y: h * 0.60))
            shield.closeSubpath()

            ctx.fill(
                shield,
                with: .linearGradient(
                    Gradient(colors: [tint.opacity(0.95), tint, darkTint]),
                    startPoint: CGPoint(x: cx, y: h * 0.16),
                    endPoint: CGPoint(x: cx, y: h * 0.80)
                )
            )
            ctx.stroke(shield, with: .color(Color.white.opacity(0.28)), lineWidth: 1.5)

            // Center emblem
            switch variant {
            case .suspended:
                var shackle = Path()
                shackle.addArc(center: CGPoint(x: cx, y: h * 0.43), radius: w * 0.055, startAngle: .degrees(180), endAngle: .degrees(0), clockwise: false)
                ctx.stroke(shackle, with: .color(.white), style: StrokeStyle(lineWidth: 4, lineCap: .round))
                let lockBody = CGRect(x: cx - w * 0.075, y: h * 0.44, width: w * 0.15, height: h * 0.14)
                ctx.fill(RoundedRectangle(cornerRadius: 5).path(in: lockBody), with: .color(.white))
                ctx.fill(Circle().path(in: CGRect(x: cx - 3, y: h * 0.495, width: 6, height: 6)), with: .color(tint))
            case .restored:
                var chk = Path()
                chk.move(to: CGPoint(x: w * 0.40, y: h * 0.48))
                chk.addLine(to: CGPoint(x: w * 0.47, y: h * 0.56))
                chk.addLine(to: CGPoint(x: w * 0.61, y: h * 0.40))
                ctx.stroke(chk, with: .color(.white), style: StrokeStyle(lineWidth: 5.5, lineCap: .round, lineJoin: .round))
            case .underReview:
                ctx.stroke(Circle().path(in: CGRect(x: cx - w * 0.08, y: h * 0.39, width: w * 0.16, height: w * 0.16)), with: .color(.white), lineWidth: 4)
                var hands = Path()
                hands.move(to: CGPoint(x: cx, y: h * 0.42))
                hands.addLine(to: CGPoint(x: cx, y: h * 0.47))
                hands.addLine(to: CGPoint(x: cx + w * 0.04, y: h * 0.50))
                ctx.stroke(hands, with: .color(.white), style: StrokeStyle(lineWidth: 3.5, lineCap: .round))
            }

            // Bottom-right 3D circular badge
            let badgeRect = CGRect(x: w * 0.59, y: h * 0.62, width: w * 0.19, height: w * 0.19)
            ctx.fill(Circle().path(in: badgeRect.insetBy(dx: -3, dy: -3)), with: .color(.white))
            ctx.fill(Circle().path(in: badgeRect), with: .color(tint))
            if variant == .suspended {
                var dash = Path()
                dash.move(to: CGPoint(x: badgeRect.minX + badgeRect.width * 0.28, y: badgeRect.midY))
                dash.addLine(to: CGPoint(x: badgeRect.maxX - badgeRect.width * 0.28, y: badgeRect.midY))
                ctx.stroke(dash, with: .color(.white), style: StrokeStyle(lineWidth: 3.5, lineCap: .round))
            } else {
                var mini = Path()
                mini.move(to: CGPoint(x: badgeRect.minX + badgeRect.width * 0.26, y: badgeRect.midY))
                mini.addLine(to: CGPoint(x: badgeRect.midX, y: badgeRect.maxY - badgeRect.height * 0.28))
                mini.addLine(to: CGPoint(x: badgeRect.maxX - badgeRect.width * 0.24, y: badgeRect.minY + badgeRect.height * 0.30))
                ctx.stroke(mini, with: .color(.white), style: StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round))
            }
        }
        .frame(width: 148, height: 148)
    }
}

private struct TelefamIos3DFreshStartPhone: View {
    var body: some View {
        Canvas { ctx, sz in
            let w = sz.width
            let h = sz.height
            let green = Color(red: 0.11, green: 0.56, blue: 0.28)
            let phoneRect = CGRect(x: w * 0.24, y: h * 0.10, width: w * 0.44, height: h * 0.80)
            ctx.fill(RoundedRectangle(cornerRadius: 10).path(in: phoneRect), with: .color(.white))
            ctx.stroke(RoundedRectangle(cornerRadius: 10).path(in: phoneRect), with: .color(green), lineWidth: 2.2)

            // Red Telefam center dot
            let logoRect = CGRect(x: phoneRect.midX - 9, y: phoneRect.midY - 9, width: 18, height: 18)
            ctx.fill(Circle().path(in: logoRect), with: .color(TelefamPalette.crimson))

            // Green check badge on bottom-right
            let chkRect = CGRect(x: w * 0.56, y: h * 0.58, width: 22, height: 22)
            ctx.fill(Circle().path(in: chkRect), with: .color(green))
            var chk = Path()
            chk.move(to: CGPoint(x: chkRect.minX + 6, y: chkRect.midY))
            chk.addLine(to: CGPoint(x: chkRect.midX - 1, y: chkRect.maxY - 6))
            chk.addLine(to: CGPoint(x: chkRect.maxX - 5, y: chkRect.minY + 6))
            ctx.stroke(chk, with: .color(.white), style: StrokeStyle(lineWidth: 2.2, lineCap: .round, lineJoin: .round))
        }
        .frame(width: 84, height: 84)
    }
}

// MARK: - Moderation Host Screen

struct TelefamIosModerationHostView: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject var sessionStore: TelefamIosSessionStore
    @ObservedObject var moderationStore: TelefamIosModerationStore
    @Binding var themeMode: TelefamThemeMode

    @StateObject private var settingsStore: TelefamIosSettingsStore
    @State private var settingsSheetDest: TelefamSettingsDestination? = nil

    init(
        sessionStore: TelefamIosSessionStore,
        moderationStore: TelefamIosModerationStore,
        themeMode: Binding<TelefamThemeMode>
    ) {
        self.sessionStore = sessionStore
        self.moderationStore = moderationStore
        self._themeMode = themeMode
        let baseURL = sessionStore.serverURL ?? URL(string: "https://telefam.company")!
        _settingsStore = StateObject(
            wrappedValue: TelefamIosSettingsStore(
                baseURL: baseURL,
                userIdProvider: { sessionStore.userId },
                tokenProvider: { sessionStore.sessionToken },
                deviceFingerprint: sessionStore.deviceFingerprint
            )
        )
    }

    var body: some View {
        Group {
            if let snap = moderationStore.snapshot {
                contentView(for: snap)
            } else {
                ProgressView()
                    .tint(TelefamPalette.crimson)
            }
        }
        .fullScreenCover(item: $settingsSheetDest) { dest in
            TelefamIosSettingsView(
                sessionStore: sessionStore,
                settingsStore: settingsStore,
                themeMode: $themeMode,
                displayName: sessionStore.fullName,
                username: sessionStore.username,
                avatarUrl: "",
                authorizedAvatarUrl: "",
                profileShareUrl: "",
                initialDestination: dest
            )
            .preferredColorScheme(themeMode.preferredColorScheme)
        }
        .preferredColorScheme(themeMode.preferredColorScheme)
    }

    @ViewBuilder
    private func contentView(for snap: TelefamIosModerationSnapshot) -> some View {
        switch moderationStore.appealStep {
        case .phoneVerify:
            TelefamIosAppealPhoneScreen(sessionStore: sessionStore, moderationStore: moderationStore)
        case .livenessIntro:
            TelefamIosLivenessIntroScreen(sessionStore: sessionStore, moderationStore: moderationStore)
        case .livenessCamera:
            TelefamIosLivenessCameraScreen(sessionStore: sessionStore, moderationStore: moderationStore)
        case .livenessComplete:
            TelefamIosLivenessCompleteScreen(moderationStore: moderationStore)
        case .docSelect:
            TelefamIosDocSelectScreen(moderationStore: moderationStore)
        case .docCamera:
            TelefamIosDocScannerScreen(sessionStore: sessionStore, moderationStore: moderationStore)
        case .submitting:
            submittingScreen
        case .underReview:
            underReviewScreen(snap: snap)
        case .none:
            if snap.showRestoredWelcome || snap.status == .restored {
                accountRestoredScreen(snap: snap)
            } else if snap.status == .underReview {
                underReviewScreen(snap: snap)
            } else if snap.status == .permanentlyDisabled {
                accountDisabledScreen(snap: snap)
            } else {
                accountSuspendedScreen(snap: snap)
            }
        }
    }

    // MARK: - Top Brand Header

    private func moderationHeader(rightIcon: TelefamIosModLucideKind, rightColor: Color, onBack: @escaping () -> Void) -> some View {
        HStack {
            Button(action: onBack) {
                TelefamIosModLucideIcon(kind: .back, color: TelefamPalette.crimson, size: 22)
                    .frame(width: 48, height: 48)
            }
            Spacer()
            HStack(spacing: 8) {
                TelefamIosPaperPlaneLogo(size: 30, inverted: false)
                Text("Telefam")
                    .font(.system(size: 23, weight: .heavy))
                    .italic()
                    .foregroundColor(TelefamPalette.crimson)
            }
            Spacer()
            TelefamIosModLucideIcon(kind: rightIcon, color: rightColor, size: 24)
                .frame(width: 48, height: 48)
        }
        .padding(.horizontal, 12)
        .padding(.top, 4)
    }

    private func profileIdentityCard(isRestored: Bool, isDisabled: Bool = false) -> some View {
        let name = sessionStore.fullName.isEmpty ? "Telefam Account" : sessionStore.fullName
        let handle = sessionStore.username.isEmpty ? "member" : sessionStore.username
        let initials = String(name.prefix(1)).uppercased()
        let green = Color(red: 0.08, green: 0.50, blue: 0.24)
        let cardBg = TelefamPalette.surface(colorScheme)
        let border = TelefamPalette.border(colorScheme)

        return HStack(spacing: 12) {
            Circle()
                .fill(TelefamPalette.surfaceVariant(colorScheme))
                .frame(width: 52, height: 52)
                .overlay(
                    Text(initials.isEmpty ? "T" : initials)
                        .font(.system(size: 19, weight: .bold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                )

            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 5) {
                    Text(name)
                        .font(.system(size: 15.5, weight: .bold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        .lineLimit(1)
                    TelefamIosModLucideIcon(
                        kind: isRestored ? .shieldCheck : .shieldAlert,
                        color: isRestored ? Color(red: 0.15, green: 0.39, blue: 0.92) : TelefamPalette.crimson,
                        size: 16
                    )
                }
                Text("@\(handle)")
                    .font(.system(size: 13))
                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
                    .lineLimit(1)
            }

            Spacer()

            Rectangle()
                .fill(border)
                .frame(width: 1, height: 38)
                .padding(.horizontal, 6)

            VStack(spacing: 4) {
                Text(isRestored ? "Account Status" : "Status")
                    .font(.system(size: 11.5))
                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
                Text(isRestored ? "Restored" : (isDisabled ? "Disabled" : "Suspended"))
                    .font(.system(size: 12, weight: .bold))
                    .foregroundColor(isRestored ? green : TelefamPalette.crimson)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 5)
                    .background(isRestored ? green.opacity(0.14) : TelefamPalette.crimson.opacity(0.13))
                    .clipShape(Capsule())
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 14)
        .background(cardBg)
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
        .clipShape(RoundedRectangle(cornerRadius: 16))
    }

    // MARK: - Suspended Screen

    private func accountSuspendedScreen(snap: TelefamIosModerationSnapshot) -> some View {
        let bg = colorScheme == .dark ? TelefamPalette.background(colorScheme) : Color(red: 0.988, green: 0.988, blue: 0.992)
        let cardBg = TelefamPalette.surface(colorScheme)
        let border = TelefamPalette.border(colorScheme)

        return ScrollView {
            VStack(spacing: 0) {
                moderationHeader(rightIcon: .shieldAlert, rightColor: TelefamPalette.crimson) {
                    Task { await sessionStore.logout(allDevices: false) }
                }

                VStack(spacing: 0) {
                    TelefamIos3DShieldHero(variant: .suspended)

                    Text("Your Account is ")
                        .font(.system(size: 25, weight: .bold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    + Text("Suspended")
                        .font(.system(size: 25, weight: .bold))
                        .foregroundColor(TelefamPalette.crimson)

                    Text("Your account has been suspended because it violates our Community Guidelines. You can no longer access most features on Telefam.")
                        .font(.system(size: 13.5))
                        .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 8)
                        .padding(.top, 8)

                    Spacer().frame(height: 18)

                    profileIdentityCard(isRestored: false)

                    if !snap.lastRejectionReason.isEmpty && snap.canRetryFinal {
                        Spacer().frame(height: 12)
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Previous appeal declined")
                                .font(.system(size: 13.5, weight: .bold))
                                .foregroundColor(TelefamPalette.crimson)
                            Text(snap.lastRejectionReason)
                                .font(.system(size: 12.5))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Text("You have 1 final appeal attempt remaining.")
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundColor(TelefamPalette.crimson)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(14)
                        .background(TelefamPalette.blush(colorScheme))
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(TelefamPalette.crimson.opacity(0.35), lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    }

                    Spacer().frame(height: 12)

                    // Date & Reason split card
                    HStack(spacing: 12) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 10).fill(TelefamPalette.blush(colorScheme)).frame(width: 40, height: 40)
                            TelefamIosModLucideIcon(kind: .calendar, color: TelefamPalette.crimson, size: 20)
                        }
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Suspended on")
                                .font(.system(size: 12.5, weight: .semibold))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Text(formatTimestamp(snap.suspendedAtMs))
                                .font(.system(size: 12))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)

                        Rectangle().fill(border).frame(width: 1, height: 40)

                        VStack(alignment: .leading, spacing: 2) {
                            Text("Reason")
                                .font(.system(size: 12.5, weight: .semibold))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Text(snap.primaryReason.isEmpty ? "Violation of Community Guidelines" : snap.primaryReason)
                                .font(.system(size: 12))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                                .lineLimit(2)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    .padding(14)
                    .background(TelefamPalette.blush(colorScheme).opacity(0.55))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(TelefamPalette.crimson.opacity(0.20), lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 16))

                    if !snap.violationSummary.isEmpty {
                        Spacer().frame(height: 10)
                        VStack(spacing: 8) {
                            Button {
                                withAnimation { moderationStore.showViolationDetails.toggle() }
                            } label: {
                                HStack {
                                    Text("Why your account was suspended (\(snap.violationSummary.count))")
                                        .font(.system(size: 13.5, weight: .semibold))
                                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                                    Spacer()
                                    TelefamIosModLucideIcon(
                                        kind: moderationStore.showViolationDetails ? .chevronDown : .chevronRight,
                                        color: TelefamPalette.textMuted(colorScheme),
                                        size: 18
                                    )
                                }
                            }
                            .buttonStyle(.plain)

                            if moderationStore.showViolationDetails {
                                VStack(spacing: 8) {
                                    ForEach(snap.violationSummary) { v in
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text(v.reason)
                                                .font(.system(size: 12.5, weight: .medium))
                                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                                            Text(formatTimestamp(v.createdAtMs))
                                                .font(.system(size: 11))
                                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                                        }
                                        .frame(maxWidth: .infinity, alignment: .leading)
                                        .padding(10)
                                        .background(TelefamPalette.surfaceVariant(colorScheme))
                                        .clipShape(RoundedRectangle(cornerRadius: 10))
                                    }
                                }
                            }
                        }
                        .padding(14)
                        .background(cardBg)
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                    }

                    Spacer().frame(height: 12)

                    // What this means card
                    VStack(alignment: .leading, spacing: 14) {
                        Text("What this means")
                            .font(.system(size: 15.5, weight: .bold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        whatMeansRow(kind: .banCircle, title: "Your account is restricted", body: "You can't post, chat, or use most features.")
                        whatMeansRow(kind: .usersHidden, title: "Your profile is not visible", body: "Other users can't see your profile or content.")
                        whatMeansRow(kind: .dollarCircle, title: "Earnings are on hold", body: "Any ongoing earnings or transactions are paused.")
                        whatMeansRow(kind: .shieldCheck, title: "This action helps keep Telefam safe", body: "We take violations seriously to protect our community.")
                    }
                    .padding(16)
                    .background(cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 16))

                    Spacer().frame(height: 12)

                    // Submit Appeal card
                    HStack(spacing: 12) {
                        ZStack {
                            Circle().fill(TelefamPalette.blush(colorScheme)).frame(width: 40, height: 40)
                            TelefamIosModLucideIcon(kind: .shieldCheck, color: TelefamPalette.crimson, size: 20)
                        }
                        VStack(alignment: .leading, spacing: 2) {
                            Text(snap.canRetryFinal ? "Try one final time" : "You can appeal this decision")
                                .font(.system(size: 14, weight: .bold))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Text("If you believe this was a mistake, you can submit an appeal and our team will review your case.")
                                .font(.system(size: 12))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        }
                        if snap.canAppeal {
                            Button {
                                moderationStore.beginAppeal(sessionStore: sessionStore)
                            } label: {
                                Text(snap.canRetryFinal ? "Try Again" : "Submit Appeal")
                                    .font(.system(size: 12.5, weight: .bold))
                                    .foregroundColor(TelefamPalette.crimson)
                                    .padding(.horizontal, 12)
                                    .frame(minHeight: 38)
                                    .overlay(RoundedRectangle(cornerRadius: 10).stroke(TelefamPalette.crimson, lineWidth: 1.2))
                            }
                        }
                    }
                    .padding(14)
                    .background(TelefamPalette.blush(colorScheme).opacity(0.55))
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(TelefamPalette.crimson.opacity(0.20), lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 16))

                    Spacer().frame(height: 12)

                    // Need help card
                    Button {
                        settingsSheetDest = .helpSupport
                    } label: {
                        HStack(spacing: 12) {
                            ZStack {
                                Circle().fill(TelefamPalette.blush(colorScheme)).frame(width: 40, height: 40)
                                TelefamIosModLucideIcon(kind: .infoCircle, color: TelefamPalette.crimson, size: 20)
                            }
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Need help?")
                                    .font(.system(size: 14, weight: .bold))
                                    .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                                Text("If you have any questions, please contact our support team.")
                                    .font(.system(size: 12))
                                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
                            }
                            Spacer()
                            TelefamIosModLucideIcon(kind: .chevronRight, color: TelefamPalette.textMuted(colorScheme), size: 18)
                        }
                        .padding(14)
                        .background(cardBg)
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                    }
                    .buttonStyle(.plain)

                    Spacer().frame(height: 28)
                }
                .padding(.horizontal, 18)
                .frame(maxWidth: 560)
            }
        }
        .background(bg.ignoresSafeArea())
    }

    private func whatMeansRow(kind: TelefamIosModLucideKind, title: String, body: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            ZStack {
                Circle().fill(TelefamPalette.blush(colorScheme)).frame(width: 38, height: 38)
                TelefamIosModLucideIcon(kind: kind, color: TelefamPalette.crimson, size: 19)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 13.5, weight: .bold))
                    .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                Text(body)
                    .font(.system(size: 12))
                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
            }
        }
    }

    // MARK: - Account Restored Welcome Screen

    private func accountRestoredScreen(snap: TelefamIosModerationSnapshot) -> some View {
        let green = Color(red: 0.08, green: 0.50, blue: 0.24)
        let bg = colorScheme == .dark ? TelefamPalette.background(colorScheme) : Color(red: 0.988, green: 0.988, blue: 0.992)
        let cardBg = TelefamPalette.surface(colorScheme)
        let border = TelefamPalette.border(colorScheme)

        return ScrollView {
            VStack(spacing: 0) {
                moderationHeader(rightIcon: .shieldCheck, rightColor: TelefamPalette.crimson) {
                    Task { await moderationStore.acknowledgeRestored(sessionStore: sessionStore) }
                }

                VStack(spacing: 0) {
                    TelefamIos3DShieldHero(variant: .restored)

                    Text("Your Account is ")
                        .font(.system(size: 25, weight: .bold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    + Text("Restored!")
                        .font(.system(size: 25, weight: .bold))
                        .foregroundColor(green)

                    Text("We're sorry for the inconvenience. Your account has been reviewed and restored successfully. Thank you for your patience and understanding.")
                        .font(.system(size: 13.5))
                        .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 8)
                        .padding(.top, 8)

                    Spacer().frame(height: 18)

                    profileIdentityCard(isRestored: true)

                    Spacer().frame(height: 12)

                    // We Apologize card
                    HStack(alignment: .top, spacing: 12) {
                        ZStack {
                            Circle().fill(TelefamPalette.blush(colorScheme)).frame(width: 40, height: 40)
                            TelefamIosModLucideIcon(kind: .heartFilled, color: TelefamPalette.crimson, size: 20)
                        }
                        VStack(alignment: .leading, spacing: 4) {
                            Text("We Apologize")
                                .font(.system(size: 15, weight: .bold))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Text("We understand how important your account is to you. We're truly sorry for any trouble this may have caused. Our team is committed to making your experience better and safer.")
                                .font(.system(size: 12.5))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(16)
                    .background(cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 16))

                    Spacer().frame(height: 12)

                    // A Fresh Start card
                    HStack(spacing: 12) {
                        ZStack {
                            Circle().fill(green.opacity(0.14)).frame(width: 40, height: 40)
                            TelefamIosModLucideIcon(kind: .shieldCheck, color: green, size: 20)
                        }
                        VStack(alignment: .leading, spacing: 4) {
                            Text("A Fresh Start")
                                .font(.system(size: 15, weight: .bold))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Text("Your account is now fully restored. You can continue using all features on Telefam.")
                                .font(.system(size: 12.5))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        }
                        Spacer()
                        TelefamIos3DFreshStartPhone()
                    }
                    .padding(16)
                    .background(cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 16))

                    Spacer().frame(height: 12)

                    // Read Terms card
                    HStack(spacing: 12) {
                        ZStack {
                            Circle().fill(TelefamPalette.blush(colorScheme)).frame(width: 40, height: 40)
                            TelefamIosModLucideIcon(kind: .fileShield, color: TelefamPalette.crimson, size: 20)
                        }
                        VStack(alignment: .leading, spacing: 4) {
                            Text("Read the Terms to Avoid Issues")
                                .font(.system(size: 14, weight: .bold))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Text("To keep your account safe, please take a moment to review our Community Guidelines and Terms of Service. This will help you avoid any further suspension or permanent ban.")
                                .font(.system(size: 12))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        }
                        Button {
                            settingsSheetDest = .termsPolicies
                        } label: {
                            Text("Read Terms")
                                .font(.system(size: 12.5, weight: .bold))
                                .foregroundColor(TelefamPalette.crimson)
                                .padding(.horizontal, 12)
                                .frame(minHeight: 38)
                                .overlay(RoundedRectangle(cornerRadius: 10).stroke(TelefamPalette.crimson, lineWidth: 1.2))
                        }
                    }
                    .padding(16)
                    .background(cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 16))

                    Spacer().frame(height: 12)

                    HStack(spacing: 12) {
                        TelefamIosModLucideIcon(kind: .infoCircle, color: TelefamPalette.crimson, size: 20)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Thank you for being part of Telefam.")
                                .font(.system(size: 13.5, weight: .bold))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Text("Let's work together to keep our community safe and positive.")
                                .font(.system(size: 12))
                                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        }
                        Spacer()
                    }
                    .padding(14)
                    .background(TelefamPalette.blush(colorScheme).opacity(0.65))
                    .clipShape(RoundedRectangle(cornerRadius: 14))

                    Spacer().frame(height: 18)

                    Button {
                        Task { await moderationStore.acknowledgeRestored(sessionStore: sessionStore) }
                    } label: {
                        HStack(spacing: 10) {
                            if moderationStore.isAcknowledgingRestore {
                                ProgressView().tint(.white)
                            } else {
                                TelefamIosModLucideIcon(kind: .home, color: .white, size: 20)
                            }
                            Text("Return to Account")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundColor(.white)
                        }
                        .frame(maxWidth: .infinity, minHeight: 54)
                        .background(TelefamPalette.crimson)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    }
                    .disabled(moderationStore.isAcknowledgingRestore)

                    Spacer().frame(height: 28)
                }
                .padding(.horizontal, 18)
                .frame(maxWidth: 560)
            }
        }
        .background(bg.ignoresSafeArea())
    }

    // MARK: - Under Review Screen

    private func underReviewScreen(snap: TelefamIosModerationSnapshot) -> some View {
        let amber = Color(red: 0.85, green: 0.47, blue: 0.02)
        let cardBg = TelefamPalette.surface(colorScheme)
        let border = TelefamPalette.border(colorScheme)

        return ScrollView {
            VStack(spacing: 16) {
                moderationHeader(rightIcon: .shieldCheck, rightColor: amber) {
                    Task { await sessionStore.logout(allDevices: false) }
                }

                TelefamIos3DShieldHero(variant: .underReview)

                Text("Appeal Under Review")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(TelefamPalette.textPrimary(colorScheme))

                Text("Your identity verification and appeal are queued for safety review.")
                    .font(.system(size: 13.5))
                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
                    .multilineTextAlignment(.center)

                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Status")
                            .font(.system(size: 12))
                            .foregroundColor(TelefamPalette.textMuted(colorScheme))
                        Spacer()
                        Text("Under Review")
                            .font(.system(size: 12, weight: .bold))
                            .foregroundColor(amber)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 4)
                            .background(amber.opacity(0.14))
                            .clipShape(Capsule())
                    }
                    Text("Submitted: \(formatTimestamp(snap.appealSubmittedAtMs))")
                        .font(.system(size: 12.5))
                        .foregroundColor(TelefamPalette.textMuted(colorScheme))
                }
                .padding(16)
                .background(cardBg)
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
                .clipShape(RoundedRectangle(cornerRadius: 16))

                Button {
                    Task { await moderationStore.syncStatus(sessionStore: sessionStore) }
                } label: {
                    HStack(spacing: 8) {
                        if moderationStore.isSyncing {
                            ProgressView().tint(.white)
                        } else {
                            TelefamIosModLucideIcon(kind: .refresh, color: .white, size: 18)
                        }
                        Text("Check Status")
                            .font(.system(size: 15.5, weight: .bold))
                            .foregroundColor(.white)
                    }
                    .frame(maxWidth: .infinity, minHeight: 50)
                    .background(TelefamPalette.crimson)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }

                Button {
                    settingsSheetDest = .helpSupport
                } label: {
                    Text("Contact Support")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(border, lineWidth: 1))
                }

                Button("Log out") {
                    Task { await sessionStore.logout(allDevices: false) }
                }
                .foregroundColor(TelefamPalette.crimson)
                .font(.system(size: 14.5, weight: .semibold))
                .padding(.top, 4)
            }
            .padding(.horizontal, 18)
            .frame(maxWidth: 520)
        }
        .background(TelefamPalette.background(colorScheme).ignoresSafeArea())
    }

    // MARK: - Disabled Screen

    private func accountDisabledScreen(snap: TelefamIosModerationSnapshot) -> some View {
        let cardBg = TelefamPalette.surface(colorScheme)
        let border = TelefamPalette.border(colorScheme)

        return ScrollView {
            VStack(spacing: 16) {
                moderationHeader(rightIcon: .shieldAlert, rightColor: TelefamPalette.crimson) {
                    Task { await sessionStore.logout(allDevices: false) }
                }

                TelefamIos3DShieldHero(variant: .suspended)

                Text("Account Disabled")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(TelefamPalette.crimson)

                Text("This account has been permanently disabled after exhausting appeal reviews.")
                    .font(.system(size: 13.5))
                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
                    .multilineTextAlignment(.center)

                profileIdentityCard(isRestored: false, isDisabled: true)

                VStack(alignment: .leading, spacing: 6) {
                    Text("Reason")
                        .font(.system(size: 12.5, weight: .semibold))
                        .foregroundColor(TelefamPalette.crimson)
                    Text(snap.lastRejectionReason.isEmpty ? (snap.primaryReason.isEmpty ? "Severe or repeated Community Guidelines violations" : snap.primaryReason) : snap.lastRejectionReason)
                        .font(.system(size: 13.5))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
                .background(cardBg)
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(border, lineWidth: 1))
                .clipShape(RoundedRectangle(cornerRadius: 16))

                Button {
                    settingsSheetDest = .helpSupport
                } label: {
                    Text("Contact Support")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        .frame(maxWidth: .infinity, minHeight: 50)
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(border, lineWidth: 1))
                }

                Button {
                    settingsSheetDest = .termsPolicies
                } label: {
                    Text("Read Terms")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        .frame(maxWidth: .infinity, minHeight: 50)
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(border, lineWidth: 1))
                }

                Button("Log out") {
                    Task { await sessionStore.logout(allDevices: false) }
                }
                .foregroundColor(TelefamPalette.crimson)
                .font(.system(size: 15, weight: .bold))
                .frame(minHeight: 48)
            }
            .padding(.horizontal, 18)
            .frame(maxWidth: 520)
        }
        .background(TelefamPalette.background(colorScheme).ignoresSafeArea())
    }

    // MARK: - Submitting Screen

    private var submittingScreen: some View {
        VStack(spacing: 18) {
            ProgressView()
                .scaleEffect(1.4)
                .tint(TelefamPalette.crimson)
            Text("Submitting...")
                .font(.system(size: 20, weight: .bold))
                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
            Text("Securing and transmitting your appeal verification.")
                .font(.system(size: 13.5))
                .foregroundColor(TelefamPalette.textMuted(colorScheme))
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(TelefamPalette.background(colorScheme).ignoresSafeArea())
    }

    private func formatTimestamp(_ ms: Int64) -> String {
        guard ms > 0 else { return "Recently" }
        let df = DateFormatter()
        df.dateStyle = .medium
        df.timeStyle = .short
        return df.string(from: Date(timeIntervalSince1970: Double(ms) / 1000.0))
    }
}

// MARK: - Appeal Step 1: Phone SMS Verification + Country Picker

private struct TelefamIosAppealPhoneScreen: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject var sessionStore: TelefamIosSessionStore
    @ObservedObject var moderationStore: TelefamIosModerationStore
    @State private var showCountrySheet: Bool = false

    var body: some View {
        let border = TelefamPalette.border(colorScheme)
        let cardBg = TelefamPalette.surface(colorScheme)

        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                HStack(spacing: 8) {
                    Button { moderationStore.navigateAppealBack() } label: {
                        TelefamIosModLucideIcon(kind: .back, color: TelefamPalette.textPrimary(colorScheme), size: 22)
                            .frame(width: 48, height: 48)
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Phone Verification")
                            .font(.system(size: 20, weight: .bold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        Text("Step 1 of 3")
                            .font(.system(size: 12.5))
                            .foregroundColor(TelefamPalette.textMuted(colorScheme))
                    }
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("Country")
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    Button {
                        moderationStore.countrySearchQuery = ""
                        showCountrySheet = true
                    } label: {
                        HStack {
                            Text(moderationStore.selectedCountry.flag)
                                .font(.system(size: 20))
                            Text(moderationStore.selectedCountry.name)
                                .font(.system(size: 15, weight: .medium))
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Spacer()
                            Text(moderationStore.selectedCountry.dialCode)
                                .font(.system(size: 14.5, weight: .bold))
                                .foregroundColor(TelefamPalette.crimson)
                            TelefamIosModLucideIcon(kind: .chevronDown, color: TelefamPalette.textMuted(colorScheme), size: 16)
                        }
                        .padding(.horizontal, 14)
                        .frame(minHeight: 50)
                        .background(cardBg)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(border, lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                    }
                    .buttonStyle(.plain)
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("Phone Number")
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    HStack(spacing: 10) {
                        Text(moderationStore.selectedCountry.dialCode)
                            .font(.system(size: 15, weight: .bold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        Divider().frame(height: 24)
                        TextField("712345678", text: $moderationStore.phoneDigits)
                            .keyboardType(.phonePad)
                            .font(.system(size: 15.5))
                    }
                    .padding(.horizontal, 14)
                    .frame(minHeight: 50)
                    .background(cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 12).stroke(border, lineWidth: 1))
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }

                Button {
                    Task { await moderationStore.requestPhoneOtp(sessionStore: sessionStore) }
                } label: {
                    HStack {
                        if moderationStore.isSendingPhoneOtp {
                            ProgressView().tint(.white)
                        }
                        Text(
                            moderationStore.phoneCooldownSec > 0
                                ? "Resend SMS in \(moderationStore.phoneCooldownSec)s"
                                : (moderationStore.phoneOtpSent ? "Resend SMS Code" : "Send SMS Code")
                        )
                        .font(.system(size: 15.5, weight: .bold))
                        .foregroundColor(.white)
                    }
                    .frame(maxWidth: .infinity, minHeight: 52)
                    .background((moderationStore.phoneCooldownSec > 0 || moderationStore.isSendingPhoneOtp) ? TelefamPalette.crimson.opacity(0.5) : TelefamPalette.crimson)
                    .clipShape(RoundedRectangle(cornerRadius: 14))
                }
                .disabled(moderationStore.isSendingPhoneOtp || moderationStore.phoneCooldownSec > 0)

                if moderationStore.phoneOtpSent {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Enter 6-digit SMS Code")
                            .font(.system(size: 13.5, weight: .semibold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        TextField("000000", text: $moderationStore.phoneOtpCode)
                            .keyboardType(.numberPad)
                            .font(.system(size: 18, weight: .bold))
                            .padding(.horizontal, 14)
                            .frame(minHeight: 50)
                            .background(cardBg)
                            .overlay(RoundedRectangle(cornerRadius: 12).stroke(border, lineWidth: 1))
                            .clipShape(RoundedRectangle(cornerRadius: 12))

                        Button {
                            Task { await moderationStore.verifyPhoneOtp(sessionStore: sessionStore) }
                        } label: {
                            HStack {
                                if moderationStore.isVerifyingPhoneOtp { ProgressView().tint(.white) }
                                Text("Verify & Continue")
                                    .font(.system(size: 15.5, weight: .bold))
                                    .foregroundColor(.white)
                            }
                            .frame(maxWidth: .infinity, minHeight: 52)
                            .background(TelefamPalette.crimson)
                            .clipShape(RoundedRectangle(cornerRadius: 14))
                        }
                        .disabled(moderationStore.isVerifyingPhoneOtp)
                    }
                }

                if let err = moderationStore.errorMessage, !err.isEmpty {
                    Text(err)
                        .font(.system(size: 13, weight: .medium))
                        .foregroundColor(TelefamPalette.crimson)
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(TelefamPalette.blush(colorScheme))
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
            }
            .padding(20)
            .frame(maxWidth: 520)
        }
        .background(TelefamPalette.background(colorScheme).ignoresSafeArea())
        .sheet(isPresented: $showCountrySheet) {
            countryPickerSheet
        }
    }

    private var countryPickerSheet: some View {
        let q = moderationStore.countrySearchQuery.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let filtered = TelefamIosCountryCatalog.all.filter {
            q.isEmpty || $0.name.lowercased().contains(q) || $0.dialCode.contains(q) || $0.isoCode.lowercased().contains(q)
        }
        return NavigationStack {
            VStack(spacing: 0) {
                TextField("Search country or dial code", text: $moderationStore.countrySearchQuery)
                    .padding(12)
                    .background(TelefamPalette.surfaceVariant(colorScheme))
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                    .padding()

                List(filtered) { item in
                    Button {
                        moderationStore.selectedCountry = item
                        showCountrySheet = false
                    } label: {
                        HStack {
                            Text(item.flag).font(.system(size: 20))
                            Text(item.name)
                                .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                            Spacer()
                            Text(item.dialCode)
                                .font(.system(size: 14, weight: .bold))
                                .foregroundColor(TelefamPalette.crimson)
                        }
                        .frame(minHeight: 44)
                    }
                }
                .listStyle(.plain)
            }
            .navigationTitle("Select Country")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { showCountrySheet = false }
                }
            }
        }
    }
}

// MARK: - Appeal Step 2: Live Selfie Liveness (Intro -> Camera -> Complete)

private struct TelefamIosLivenessIntroScreen: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject var sessionStore: TelefamIosSessionStore
    @ObservedObject var moderationStore: TelefamIosModerationStore

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button { moderationStore.navigateAppealBack() } label: {
                    TelefamIosModLucideIcon(kind: .back, color: Color(red: 0.25, green: 0.36, blue: 0.85), size: 22)
                        .frame(width: 48, height: 48)
                }
                Spacer()
            }
            .padding(.horizontal, 12)

            Spacer()

            VStack(spacing: 18) {
                TelefamIosModLucideIcon(kind: .faceGuide, color: TelefamPalette.textPrimary(colorScheme), size: 88)

                Text("Record a video")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(TelefamPalette.textPrimary(colorScheme))

                Text("This is to verify that you're a real person")
                    .font(.system(size: 14))
                    .foregroundColor(TelefamPalette.textMuted(colorScheme))

                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 8) {
                        Circle().fill(Color(red: 0.25, green: 0.36, blue: 0.85)).frame(width: 6, height: 6)
                        Text("First, position your face in the frame")
                            .font(.system(size: 14))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    }
                    HStack(spacing: 8) {
                        Circle().fill(Color(red: 0.25, green: 0.36, blue: 0.85)).frame(width: 6, height: 6)
                        Text("Then, follow the head movement prompts slowly")
                            .font(.system(size: 14))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    }
                }
                .padding(.top, 4)

                if let err = moderationStore.errorMessage, !err.isEmpty {
                    Text(err)
                        .font(.system(size: 13))
                        .foregroundColor(TelefamPalette.crimson)
                }
            }
            .padding(.horizontal, 28)

            Spacer()

            VStack(spacing: 14) {
                HStack(spacing: 10) {
                    TelefamIosModLucideIcon(kind: .infoCircle, color: TelefamPalette.textMuted(colorScheme), size: 18)
                    Text("Please be mindful that we'll capture live face checks for verification only.")
                        .font(.system(size: 12))
                        .foregroundColor(TelefamPalette.textMuted(colorScheme))
                }
                .padding(.horizontal, 12)

                Button {
                    Task { await moderationStore.startLivenessChallenge(sessionStore: sessionStore) }
                } label: {
                    HStack {
                        if moderationStore.isStartingLiveness { ProgressView().tint(.white) }
                        Text("I'm ready")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundColor(.white)
                    }
                    .frame(maxWidth: .infinity, minHeight: 52)
                    .background(Color(red: 0.25, green: 0.36, blue: 0.85))
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .disabled(moderationStore.isStartingLiveness)

                Text("TELEFAM  |  Real Identity")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
            }
            .padding(20)
            .frame(maxWidth: 460)
        }
        .background(TelefamPalette.background(colorScheme).ignoresSafeArea())
    }
}

private struct TelefamIosLivenessCameraScreen: View {
    @ObservedObject var sessionStore: TelefamIosSessionStore
    @ObservedObject var moderationStore: TelefamIosModerationStore

    @State private var stepProgress: Double = 0
    @State private var liveHint: String = "Position your face inside the oval"

    var body: some View {
        let darkSlate = Color(red: 0.137, green: 0.149, blue: 0.184)
        let activeStep = moderationStore.activeLivenessStep
        let completedCount = moderationStore.livenessSteps.filter(\.completed).count
        let total = max(1, moderationStore.livenessSteps.count)
        let overallProgress = (Double(completedCount) + stepProgress) / Double(total)

        ZStack {
            darkSlate.ignoresSafeArea()

            VStack {
                HStack {
                    Button { moderationStore.navigateAppealBack() } label: {
                        TelefamIosModLucideIcon(kind: .back, color: Color(red: 0.36, green: 0.48, blue: 0.96), size: 24)
                            .frame(width: 48, height: 48)
                    }
                    Spacer()
                    Text("Step \(min(moderationStore.currentLivenessStepIndex + 1, total)) of \(total)")
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundColor(.white.opacity(0.85))
                        .padding(.trailing, 16)
                }

                Spacer()

                ZStack {
                    if let step = activeStep {
                        TelefamIosLivenessCameraView(
                            targetPose: step.pose,
                            minHoldMs: step.minHoldMs,
                            minYawDeg: step.minYawDeg,
                            minPitchDeg: step.minPitchDeg,
                            isUploading: moderationStore.isUploadingLivenessStep,
                            onLiveStatus: { prog, msg in
                                stepProgress = prog
                                liveHint = msg
                            },
                            onPoseCaptured: { faceCount, yaw, pitch, roll, holdMs, delta, bright, jpeg in
                                Task {
                                    await moderationStore.submitLivenessStepFrame(
                                        faceCount: faceCount,
                                        yawDeg: yaw,
                                        pitchDeg: pitch,
                                        rollDeg: roll,
                                        holdMs: holdMs,
                                        motionDeltaDeg: delta,
                                        brightness: bright,
                                        jpegData: jpeg,
                                        sessionStore: sessionStore
                                    )
                                }
                            }
                        )
                        .frame(width: 248, height: 328)
                        .clipShape(Ellipse())
                    }

                    // Animated circular/oval green ring
                    Ellipse()
                        .stroke(Color.white.opacity(0.32), lineWidth: 5)
                        .frame(width: 256, height: 336)

                    Ellipse()
                        .trim(from: 0, to: min(1.0, max(0.05, overallProgress)))
                        .stroke(Color(red: 0.13, green: 0.77, blue: 0.37), style: StrokeStyle(lineWidth: 6, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                        .frame(width: 256, height: 336)

                    if moderationStore.isUploadingLivenessStep {
                        ProgressView().tint(.white)
                    }
                }

                Spacer().frame(height: 28)

                Text(activeStep?.pose.promptText ?? "Hold steady")
                    .font(.system(size: 19, weight: .bold))
                    .foregroundColor(.white)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 24)

                Text(moderationStore.errorMessage ?? liveHint)
                    .font(.system(size: 13.5))
                    .foregroundColor(moderationStore.errorMessage != nil ? Color(red: 1.0, green: 0.54, blue: 0.54) : .white.opacity(0.75))
                    .padding(.top, 6)

                Spacer()

                Text("TELEFAM  |  Real Identity")
                    .font(.system(size: 11.5, weight: .semibold))
                    .foregroundColor(.white.opacity(0.55))
                    .padding(.bottom, 20)
            }
        }
    }
}

private struct TelefamIosLivenessCompleteScreen: View {
    @ObservedObject var moderationStore: TelefamIosModerationStore

    var body: some View {
        let darkSlate = Color(red: 0.137, green: 0.149, blue: 0.184)
        let green = Color(red: 0.13, green: 0.77, blue: 0.37)

        VStack {
            Spacer()

            ZStack {
                Ellipse()
                    .fill(Color.white.opacity(0.08))
                    .frame(width: 230, height: 300)
                Ellipse()
                    .stroke(green, lineWidth: 6)
                    .frame(width: 238, height: 308)
                Circle()
                    .fill(green)
                    .frame(width: 68, height: 68)
                    .overlay(TelefamIosModLucideIcon(kind: .check, color: .white, size: 32))
            }

            Spacer().frame(height: 28)

            Text("Recording complete")
                .font(.system(size: 20, weight: .bold))
                .foregroundColor(.white)

            Spacer().frame(height: 20)

            Button {
                moderationStore.appealStep = .docSelect
            } label: {
                Text("Continue")
                    .font(.system(size: 15.5, weight: .bold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 36)
                    .frame(minHeight: 48)
                    .background(green)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
            }

            Spacer()

            Text("TELEFAM  |  Real Identity")
                .font(.system(size: 11.5, weight: .semibold))
                .foregroundColor(.white.opacity(0.55))
                .padding(.bottom, 20)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(darkSlate.ignoresSafeArea())
    }
}

// MARK: - Appeal Step 3: Document Selection & Scanner

private struct TelefamIosDocSelectScreen: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject var moderationStore: TelefamIosModerationStore

    var body: some View {
        let cardBg = TelefamPalette.surface(colorScheme)
        let border = TelefamPalette.border(colorScheme)
        let deepTeal = Color(red: 0.05, green: 0.24, blue: 0.21)

        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 8) {
                    Button { moderationStore.navigateAppealBack() } label: {
                        TelefamIosModLucideIcon(kind: .back, color: TelefamPalette.textPrimary(colorScheme), size: 22)
                            .frame(width: 48, height: 48)
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Identity Verification")
                            .font(.system(size: 20, weight: .bold))
                            .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                        Text("Step 3 of 3")
                            .font(.system(size: 12.5))
                            .foregroundColor(TelefamPalette.textMuted(colorScheme))
                    }
                }

                ForEach(TelefamIosIdentityDocChoice.allCases) { choice in
                    let selected = moderationStore.selectedDocType == choice
                    Button {
                        moderationStore.selectedDocType = choice
                    } label: {
                        HStack(spacing: 12) {
                            TelefamIosModLucideIcon(kind: .idCard, color: selected ? deepTeal : TelefamPalette.textMuted(colorScheme), size: 24)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(choice.title)
                                    .font(.system(size: 15.5, weight: .semibold))
                                    .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                                Text(choice.requiresBackSide ? "Front and back required" : "Photo page required")
                                    .font(.system(size: 12))
                                    .foregroundColor(TelefamPalette.textMuted(colorScheme))
                            }
                            Spacer()
                            if selected {
                                TelefamIosModLucideIcon(kind: .check, color: deepTeal, size: 20)
                            }
                        }
                        .padding(14)
                        .background(selected ? deepTeal.opacity(0.08) : cardBg)
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(selected ? deepTeal : border, lineWidth: selected ? 1.8 : 1))
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    }
                    .buttonStyle(.plain)
                }

                VStack(alignment: .leading, spacing: 6) {
                    Text("Explanation (optional)")
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundColor(TelefamPalette.textPrimary(colorScheme))
                    TextEditor(text: $moderationStore.docExplanation)
                        .frame(minHeight: 84, maxHeight: 110)
                        .padding(8)
                        .background(cardBg)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(border, lineWidth: 1))
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }

                Button {
                    moderationStore.scanningBackSide = false
                    moderationStore.appealStep = .docCamera
                } label: {
                    Text("Continue")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity, minHeight: 52)
                        .background(deepTeal)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                }
            }
            .padding(20)
            .frame(maxWidth: 520)
        }
        .background(TelefamPalette.background(colorScheme).ignoresSafeArea())
    }
}

private struct TelefamIosDocScannerScreen: View {
    @Environment(\.colorScheme) private var colorScheme
    @ObservedObject var sessionStore: TelefamIosSessionStore
    @ObservedObject var moderationStore: TelefamIosModerationStore
    @State private var captureTrigger: Int = 0

    var body: some View {
        let deepTeal = Color(red: 0.05, green: 0.24, blue: 0.21)
        let brightMint = Color(red: 0.06, green: 0.84, blue: 0.63)
        let activeBytes = moderationStore.scanningBackSide ? moderationStore.backDocData : moderationStore.frontDocData
        let previewImage = activeBytes.flatMap { UIImage(data: $0) }
        let sideWord = moderationStore.scanningBackSide ? "back" : "front"

        VStack(spacing: 0) {
            HStack {
                Button { moderationStore.navigateAppealBack() } label: {
                    TelefamIosModLucideIcon(kind: .back, color: TelefamPalette.textPrimary(colorScheme), size: 22)
                        .frame(width: 48, height: 48)
                }
                Spacer()
                Button { moderationStore.appealStep = .docSelect } label: {
                    TelefamIosModLucideIcon(kind: .close, color: TelefamPalette.textPrimary(colorScheme), size: 22)
                        .frame(width: 48, height: 48)
                }
            }
            .padding(.horizontal, 12)

            Text("Verify your Identity")
                .font(.system(size: 23, weight: .bold))
                .foregroundColor(colorScheme == .dark ? .white : Color(red: 0.07, green: 0.16, blue: 0.29))
                .padding(.top, 4)

            Text("Scan the \(sideWord) side of your \(moderationStore.selectedDocType.shortLabel)")
                .font(.system(size: 13.5))
                .foregroundColor(TelefamPalette.textMuted(colorScheme))
                .padding(.top, 4)

            Spacer().frame(height: 22)

            // ID Card Viewfinder with corner brackets
            ZStack {
                if let uiImg = previewImage {
                    Image(uiImage: uiImg)
                        .resizable()
                        .aspectRatio(contentMode: .fill)
                        .frame(height: 220)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                } else {
                    TelefamIosDocScannerView(
                        useFrontCamera: moderationStore.useFrontDocCamera,
                        isFlashEnabled: moderationStore.isFlashEnabled,
                        captureTrigger: captureTrigger,
                        onCapturedJpeg: { data in
                            moderationStore.onCapturedDocumentSide(data)
                        },
                        onError: { msg in
                            moderationStore.errorMessage = msg
                        }
                    )
                    .frame(height: 220)
                    .clipShape(RoundedRectangle(cornerRadius: 12))
                }

                // Corner brackets overlay
                Canvas { ctx, sz in
                    let len: CGFloat = 24
                    let stroke = StrokeStyle(lineWidth: 3.5, lineCap: .square)
                    let bracketColor = colorScheme == .dark ? Color.white : Color.black
                    var p = Path()
                    p.move(to: CGPoint(x: 2, y: len))
                    p.addLine(to: CGPoint(x: 2, y: 2))
                    p.addLine(to: CGPoint(x: len, y: 2))

                    p.move(to: CGPoint(x: sz.width - len, y: 2))
                    p.addLine(to: CGPoint(x: sz.width - 2, y: 2))
                    p.addLine(to: CGPoint(x: sz.width - 2, y: len))

                    p.move(to: CGPoint(x: 2, y: sz.height - len))
                    p.addLine(to: CGPoint(x: 2, y: sz.height - 2))
                    p.addLine(to: CGPoint(x: len, y: sz.height - 2))

                    p.move(to: CGPoint(x: sz.width - len, y: sz.height - 2))
                    p.addLine(to: CGPoint(x: sz.width - 2, y: sz.height - 2))
                    p.addLine(to: CGPoint(x: sz.width - 2, y: sz.height - len))
                    ctx.stroke(p, with: .color(bracketColor), style: stroke)
                }
                .frame(height: 228)
            }
            .padding(.horizontal, 22)

            Text(moderationStore.errorMessage ?? "Make sure the whole ID is visible!")
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(TelefamPalette.crimson)
                .padding(.top, 12)

            Spacer()

            // Flash + Shutter + Flip Camera
            HStack(spacing: 42) {
                Button { moderationStore.isFlashEnabled.toggle() } label: {
                    TelefamIosModLucideIcon(
                        kind: .flash,
                        color: moderationStore.isFlashEnabled ? brightMint : TelefamPalette.textPrimary(colorScheme),
                        size: 24
                    )
                    .frame(width: 48, height: 48)
                }

                Button {
                    if previewImage == nil {
                        captureTrigger += 1
                    }
                } label: {
                    Circle()
                        .fill(brightMint)
                        .frame(width: 66, height: 66)
                        .overlay(Circle().stroke(deepTeal, lineWidth: 5))
                }
                .disabled(previewImage != nil)

                Button { moderationStore.useFrontDocCamera.toggle() } label: {
                    TelefamIosModLucideIcon(kind: .flipCamera, color: TelefamPalette.textPrimary(colorScheme), size: 24)
                        .frame(width: 48, height: 48)
                }
            }

            Spacer().frame(height: 22)

            // Try again / Send bottom buttons
            HStack(spacing: 14) {
                Button {
                    moderationStore.retakeDocumentSide()
                } label: {
                    Text("Try again")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(previewImage != nil ? Color.gray : Color.gray.opacity(0.45))
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                .disabled(previewImage == nil)

                Button {
                    Task { await moderationStore.confirmDocumentSide(sessionStore: sessionStore) }
                } label: {
                    Text(moderationStore.selectedDocType.requiresBackSide && !moderationStore.scanningBackSide ? "Next (Back)" : "Send")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(previewImage != nil ? deepTeal : deepTeal.opacity(0.4))
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                }
                .disabled(previewImage == nil)
            }
            .padding(.horizontal, 22)
            .padding(.bottom, 22)
        }
        .background(TelefamPalette.background(colorScheme).ignoresSafeArea())
    }
}
