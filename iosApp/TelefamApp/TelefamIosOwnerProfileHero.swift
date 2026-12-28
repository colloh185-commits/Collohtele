import SwiftUI

private struct IosDustParticle: Identifiable {
    let id: Int
    let startX: CGFloat
    let startY: CGFloat
    let driftX: CGFloat
    let driftY: CGFloat
    let size: CGFloat
    let delay: CGFloat
    let spinPhase: CGFloat
    let color: Color
}

/// Animated procedural scenic default hero: ocean waves, layered mountains, pine trees,
/// and a slowly rising sun. Renders a crisp static frame when `reducedMotion` is enabled.
struct TelefamIosScenicSunriseOceanView: View {
    let reducedMotion: Bool

    var body: some View {
        if reducedMotion {
            Canvas { context, size in
                drawScene(context: &context, size: size, sunProgress: 0.62, wavePhase: 0)
            }
        } else {
            TimelineView(.animation) { timeline in
                let t = timeline.date.timeIntervalSinceReferenceDate
                let sunCycle = (sin(t * 0.14) + 1.0) * 0.5
                let sunProgress = 0.14 + sunCycle * 0.72
                let wavePhase = t * 0.85
                Canvas { context, size in
                    drawScene(context: &context, size: size, sunProgress: sunProgress, wavePhase: wavePhase)
                }
            }
        }
    }

    private func drawScene(
        context: inout GraphicsContext,
        size: CGSize,
        sunProgress: Double,
        wavePhase: Double
    ) {
        let w = size.width
        let h = size.height
        let horizonY = h * 0.64

        // Dynamic sky gradient warming with the rising sun
        let skyTop = lerpColor(Color(hex: 0x1F1642), Color(hex: 0x3E3576), t: sunProgress)
        let skyMid = lerpColor(Color(hex: 0x8C2F66), Color(hex: 0xD95B43), t: sunProgress)
        let skyLow = lerpColor(Color(hex: 0xFF8F3F), Color(hex: 0xFFD86F), t: sunProgress)
        context.fill(
            Path(CGRect(origin: .zero, size: size)),
            with: .linearGradient(
                Gradient(stops: [
                    .init(color: skyTop, location: 0.0),
                    .init(color: skyMid, location: 0.42),
                    .init(color: skyLow, location: 0.74),
                    .init(color: Color(hex: 0xFFEC9E), location: 1.0),
                ]),
                startPoint: .zero,
                endPoint: CGPoint(x: 0, y: horizonY + h * 0.08)
            )
        )

        // Drifting warm clouds
        let cloudDrift = sin(wavePhase * 0.25) * w * 0.03
        context.fill(
            Path(ellipseIn: CGRect(x: w * 0.08 + cloudDrift, y: h * 0.22, width: w * 0.36, height: h * 0.12)),
            with: .color(Color(hex: 0xFFB580).opacity(0.24))
        )
        context.fill(
            Path(ellipseIn: CGRect(x: w * 0.52 - cloudDrift, y: h * 0.18, width: w * 0.38, height: h * 0.13)),
            with: .color(Color(hex: 0xF37D91).opacity(0.22))
        )

        // Slowly rising sun with atmospheric glow and subtle rays
        let sunCenter = CGPoint(x: w * 0.36, y: horizonY + h * 0.07 - sunProgress * h * 0.23)
        let sunRadius = w * 0.068
        context.fill(
            Path(ellipseIn: CGRect(
                x: sunCenter.x - sunRadius * 4.2,
                y: sunCenter.y - sunRadius * 4.2,
                width: sunRadius * 8.4,
                height: sunRadius * 8.4
            )),
            with: .radialGradient(
                Gradient(colors: [
                    Color(hex: 0xFFF7C2).opacity(0.90),
                    Color(hex: 0xFFAE33).opacity(0.42),
                    .clear,
                ]),
                center: sunCenter,
                startRadius: 0,
                endRadius: sunRadius * 4.2
            )
        )

        for i in 0..<12 {
            let angle = (Double(i) / 12.0) * .pi * 2.0 + wavePhase * 0.06
            var ray = Path()
            ray.move(to: sunCenter)
            ray.addLine(to: CGPoint(
                x: sunCenter.x + cos(angle) * sunRadius * 4.0,
                y: sunCenter.y + sin(angle) * sunRadius * 4.0
            ))
            context.stroke(ray, with: .color(Color(hex: 0xFFE58A).opacity(0.16 + 0.12 * sunProgress)), lineWidth: 2)
        }

        context.fill(
            Path(ellipseIn: CGRect(
                x: sunCenter.x - sunRadius,
                y: sunCenter.y - sunRadius,
                width: sunRadius * 2,
                height: sunRadius * 2
            )),
            with: .color(Color(hex: 0xFFFBE0))
        )

        // Distant mountain ridge
        var farMtn = Path()
        farMtn.move(to: CGPoint(x: 0, y: horizonY))
        farMtn.addLine(to: CGPoint(x: w * 0.12, y: horizonY - h * 0.10))
        farMtn.addLine(to: CGPoint(x: w * 0.28, y: horizonY - h * 0.03))
        farMtn.addLine(to: CGPoint(x: w * 0.50, y: horizonY - h * 0.14))
        farMtn.addLine(to: CGPoint(x: w * 0.72, y: horizonY - h * 0.29))
        farMtn.addLine(to: CGPoint(x: w * 0.86, y: horizonY - h * 0.22))
        farMtn.addLine(to: CGPoint(x: w, y: horizonY - h * 0.15))
        farMtn.addLine(to: CGPoint(x: w, y: horizonY + 4))
        farMtn.addLine(to: CGPoint(x: 0, y: horizonY + 4))
        farMtn.closeSubpath()
        context.fill(
            farMtn,
            with: .linearGradient(
                Gradient(colors: [Color(hex: 0x4A3D85), Color(hex: 0x28204F)]),
                startPoint: CGPoint(x: 0, y: horizonY - h * 0.30),
                endPoint: CGPoint(x: 0, y: horizonY)
            )
        )

        // Snow highlight ridge facing sunrise
        var snow = Path()
        snow.move(to: CGPoint(x: w * 0.72, y: horizonY - h * 0.29))
        snow.addLine(to: CGPoint(x: w * 0.62, y: horizonY - h * 0.19))
        snow.addLine(to: CGPoint(x: w * 0.69, y: horizonY - h * 0.17))
        snow.addLine(to: CGPoint(x: w * 0.76, y: horizonY - h * 0.23))
        snow.closeSubpath()
        context.fill(snow, with: .color(Color(hex: 0xFFA57A).opacity(0.28 + 0.16 * sunProgress)))

        // Closer mountain range
        var nearMtn = Path()
        nearMtn.move(to: CGPoint(x: 0, y: horizonY + 2))
        nearMtn.addLine(to: CGPoint(x: w * 0.10, y: horizonY - h * 0.08))
        nearMtn.addLine(to: CGPoint(x: w * 0.24, y: horizonY - h * 0.01))
        nearMtn.addLine(to: CGPoint(x: w * 0.54, y: horizonY - h * 0.05))
        nearMtn.addLine(to: CGPoint(x: w * 0.66, y: horizonY - h * 0.15))
        nearMtn.addLine(to: CGPoint(x: w * 0.83, y: horizonY - h * 0.12))
        nearMtn.addLine(to: CGPoint(x: w, y: horizonY - h * 0.08))
        nearMtn.addLine(to: CGPoint(x: w, y: horizonY + 4))
        nearMtn.closeSubpath()
        context.fill(nearMtn, with: .color(Color(hex: 0x1E2240)))

        // Ocean water with sun reflection and gentle ripples
        context.fill(
            Path(CGRect(x: 0, y: horizonY, width: w, height: h - horizonY)),
            with: .linearGradient(
                Gradient(colors: [
                    lerpColor(Color(hex: 0x512D6D), Color(hex: 0xB34C6C), t: sunProgress * 0.85),
                    Color(hex: 0x282655),
                    Color(hex: 0x10152B),
                ]),
                startPoint: CGPoint(x: 0, y: horizonY),
                endPoint: CGPoint(x: 0, y: h)
            )
        )

        for i in 0..<12 {
            let t = Double(i) / 12.0
            let y = horizonY + t * (h - horizonY) * 0.92 + 4
            let ripple = sin(wavePhase + Double(i) * 0.9) * (6 + t * 10)
            let bandW = w * (0.14 + t * 0.26)
            var line = Path()
            line.move(to: CGPoint(x: sunCenter.x - bandW * 0.5 + ripple, y: y))
            line.addLine(to: CGPoint(x: sunCenter.x + bandW * 0.5 + ripple, y: y))
            let alpha = (0.62 - t * 0.42) * (0.6 + 0.4 * sunProgress)
            context.stroke(
                line,
                with: .color(lerpColor(Color(hex: 0xFFD873), Color(hex: 0xFF7F50), t: t).opacity(alpha)),
                lineWidth: 2.2 + t * 2.5
            )
        }

        for row in 0..<4 {
            let wy = horizonY + (h - horizonY) * (0.18 + Double(row) * 0.20)
            var wave = Path()
            wave.move(to: CGPoint(x: 0, y: wy))
            let steps = 14
            for s in 1...steps {
                let x = (Double(s) / Double(steps)) * w
                let dy = sin(wavePhase + Double(s) * 0.85 + Double(row) * 1.4) * (2.2 + Double(row) * 1.0)
                wave.addLine(to: CGPoint(x: x, y: wy + dy))
            }
            context.stroke(wave, with: .color(.white.opacity(0.08 + Double(row) * 0.015)), lineWidth: 1.4)
        }

        // Pine trees framing left & right edges
        let trees: [(CGFloat, CGFloat)] = [
            (0.02, 0.36), (0.07, 0.44), (0.13, 0.30), (0.19, 0.22),
            (0.97, 0.40), (0.91, 0.34), (0.85, 0.26), (0.78, 0.18),
        ]
        let treeColor = Color(hex: 0x0C1712)
        for (cxFrac, heightFrac) in trees {
            let cx = w * cxFrac
            let baseY = h * 0.86
            let treeH = h * heightFrac
            for tier in 0..<3 {
                let tierTop = baseY - treeH * CGFloat(0.52 + Double(tier) * 0.24)
                let tierBottom = baseY - treeH * CGFloat(Double(tier) * 0.22)
                let halfW = w * CGFloat(0.046 - Double(tier) * 0.010)
                var pine = Path()
                pine.move(to: CGPoint(x: cx, y: tierTop))
                pine.addLine(to: CGPoint(x: cx - halfW, y: tierBottom))
                pine.addLine(to: CGPoint(x: cx + halfW, y: tierBottom))
                pine.closeSubpath()
                context.fill(pine, with: .color(treeColor))
            }
        }
    }

    private func lerpColor(_ a: Color, _ b: Color, t: Double) -> Color {
        let clamped = max(0, min(1, t))
        let ua = UIColor(a)
        let ub = UIColor(b)
        var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 0
        var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 0
        ua.getRed(&r1, green: &g1, blue: &b1, alpha: &a1)
        ub.getRed(&r2, green: &g2, blue: &b2, alpha: &a2)
        return Color(
            red: Double(r1 + (r2 - r1) * clamped),
            green: Double(g1 + (g2 - g1) * clamped),
            blue: Double(b1 + (b2 - b1) * clamped),
            opacity: Double(a1 + (a2 - a1) * clamped)
        )
    }
}

/// Cycles uploaded hero photos with a dust-disintegration particle transition
/// (or a gentle fade when `reducedMotion` is enabled).
struct TelefamIosDustBackgroundView: View {
    let backgrounds: [TelefamIosProfileBackgroundItem]
    let feedStore: TelefamIosFeedStore
    let sessionStore: TelefamIosSessionStore
    let reducedMotion: Bool

    @State private var currentIndex: Int = 0
    @State private var outgoingIndex: Int? = nil
    @State private var dustProgress: CGFloat = 1.0
    private let cycleTimer = Timer.publish(every: 5.0, on: .main, in: .common).autoconnect()

    private let particles: [IosDustParticle] = {
        let palette: [Color] = [
            Color(hex: 0xFFD699), Color(hex: 0xF3B391), Color(hex: 0xE58F65),
            Color(hex: 0xD9C6B0), Color(hex: 0xF8E8D4), Color(hex: 0x9FB4C7),
        ]
        return (0..<180).map { idx in
            let seedA = CGFloat((idx * 73 + 19) % 1000) / 1000.0
            let seedB = CGFloat((idx * 137 + 41) % 1000) / 1000.0
            let seedC = CGFloat((idx * 199 + 7) % 1000) / 1000.0
            return IosDustParticle(
                id: idx,
                startX: seedA,
                startY: seedB,
                driftX: (seedC - 0.35) * 0.36,
                driftY: -0.14 - seedB * 0.28,
                size: 2.0 + seedC * 4.4,
                delay: seedA * 0.34,
                spinPhase: seedC * 6.28,
                color: palette[idx % palette.count]
            )
        }
    }()

    var body: some View {
        let safeIdx = backgrounds.isEmpty ? 0 : (currentIndex % backgrounds.count)
        let activeItem = backgrounds[safeIdx]
        ZStack {
            // Incoming photo emerging cleanly
            TelefamIosRemoteImage(
                urlString: feedStore.authorizedURLString(activeItem.url),
                bearerToken: sessionStore.sessionToken,
                deviceFingerprint: sessionStore.deviceFingerprint,
                fallbackInitials: ""
            )
            .scaledToFill()
            .scaleEffect(!reducedMotion && outgoingIndex != nil ? (1.04 - dustProgress * 0.04) : 1.0)
            .opacity(outgoingIndex != nil ? Double(0.35 + dustProgress * 0.65) : 1.0)

            // Outgoing photo disintegrating into drifting dust
            if let outIdx = outgoingIndex, outIdx < backgrounds.count, dustProgress < 0.99 {
                TelefamIosRemoteImage(
                    urlString: feedStore.authorizedURLString(backgrounds[outIdx].url),
                    bearerToken: sessionStore.sessionToken,
                    deviceFingerprint: sessionStore.deviceFingerprint,
                    fallbackInitials: ""
                )
                .scaledToFill()
                .offset(x: reducedMotion ? 0 : dustProgress * 18)
                .opacity(Double(max(0, 1.0 - dustProgress * 1.45)))

                if !reducedMotion {
                    Canvas { context, size in
                        let w = size.width
                        let h = size.height
                        for p in particles {
                            let local = max(0, min(1, (dustProgress - p.delay) / (1.0 - p.delay)))
                            if local <= 0 || local >= 1 { continue }
                            let ease = local * (2.0 - local)
                            let px = (p.startX + p.driftX * ease) * w + sin(ease * 5.0 + p.spinPhase) * 8.0
                            let py = (p.startY + p.driftY * ease) * h
                            let r = max(1.0, p.size * (1.0 - ease * 0.72))
                            let alpha = Double((1.0 - ease) * (local < 0.15 ? local / 0.15 : 1.0) * 0.88)
                            context.fill(
                                Path(ellipseIn: CGRect(x: px - r, y: py - r, width: r * 2, height: r * 2)),
                                with: .color(p.color.opacity(alpha))
                            )
                        }
                    }
                    .allowsHitTesting(false)
                }
            }
        }
        .clipped()
        .onReceive(cycleTimer) { _ in
            guard backgrounds.count > 1 else { return }
            outgoingIndex = currentIndex % backgrounds.count
            currentIndex = (currentIndex + 1) % backgrounds.count
            dustProgress = 0
            withAnimation(.easeInOut(duration: reducedMotion ? 0.45 : 1.2)) {
                dustProgress = 1.0
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + (reducedMotion ? 0.5 : 1.25)) {
                outgoingIndex = nil
            }
        }
    }
}

/// Complete redesigned Owner Profile header matching the uploaded reference screenshot.
struct TelefamIosOwnerProfileHeader: View {
    @Environment(\.colorScheme) private var colorScheme

    let profile: TelefamIosUserProfile
    let activeOwnerTab: TelefamIosOwnerProfileTab
    let reducedMotion: Bool
    let feedStore: TelefamIosFeedStore
    let sessionStore: TelefamIosSessionStore
    let onOpenEditProfile: () -> Void
    let onOpenBackgrounds: () -> Void
    let onOpenSettings: () -> Void
    var onOpenMenu: () -> Void = {}
    let onShareProfile: () -> Void
    let onOpenConnections: (_ isFollowers: Bool) -> Void
    let onSelectTab: (TelefamIosOwnerProfileTab) -> Void

    private var pageBg: Color {
        colorScheme == .dark ? Color(hex: 0x0A0B0E) : .white
    }

    private var primaryText: Color {
        colorScheme == .dark ? .white : Color(hex: 0x111318)
    }

    private var secondaryText: Color {
        colorScheme == .dark ? Color(hex: 0x9CA3AF) : Color(hex: 0x6B7280)
    }

    private var pillSurface: Color {
        colorScheme == .dark ? Color(hex: 0x171A21) : .white
    }

    private var pillBorder: Color {
        colorScheme == .dark ? Color(hex: 0x2B303A) : Color(hex: 0xE5E7EB)
    }

    private var crimson: Color { TelefamPalette.crimson }

    var body: some View {
        let heroHeight: CGFloat = 236
        VStack(alignment: .leading, spacing: 0) {
            ZStack(alignment: .bottom) {
                // Hero Banner
                ZStack {
                    if profile.backgrounds.isEmpty {
                        TelefamIosScenicSunriseOceanView(reducedMotion: reducedMotion)
                    } else {
                        TelefamIosDustBackgroundView(
                            backgrounds: profile.backgrounds,
                            feedStore: feedStore,
                            sessionStore: sessionStore,
                            reducedMotion: reducedMotion
                        )
                    }

                    // Flowing crimson top wave ribbon
                    VStack {
                        Canvas { context, size in
                            let w = size.width
                            let h = size.height
                            var back = Path()
                            back.move(to: .zero)
                            back.addLine(to: CGPoint(x: w, y: 0))
                            back.addLine(to: CGPoint(x: w, y: h * 0.56))
                            back.addCurve(
                                to: CGPoint(x: w * 0.42, y: h * 0.62),
                                control1: CGPoint(x: w * 0.78, y: h * 0.92),
                                control2: CGPoint(x: w * 0.62, y: h * 0.25)
                            )
                            back.addCurve(
                                to: CGPoint(x: 0, y: h * 0.74),
                                control1: CGPoint(x: w * 0.24, y: h * 0.96),
                                control2: CGPoint(x: w * 0.12, y: h * 0.44)
                            )
                            back.closeSubpath()
                            context.fill(back, with: .color(crimson.opacity(0.85)))

                            var front = Path()
                            front.move(to: .zero)
                            front.addLine(to: CGPoint(x: w, y: 0))
                            front.addLine(to: CGPoint(x: w, y: h * 0.40))
                            front.addCurve(
                                to: CGPoint(x: w * 0.34, y: h * 0.50),
                                control1: CGPoint(x: w * 0.80, y: h * 0.82),
                                control2: CGPoint(x: w * 0.56, y: h * 0.14)
                            )
                            front.addCurve(
                                to: CGPoint(x: 0, y: h * 0.58),
                                control1: CGPoint(x: w * 0.16, y: h * 0.78),
                                control2: CGPoint(x: w * 0.06, y: h * 0.46)
                            )
                            front.closeSubpath()
                            context.fill(front, with: .color(crimson))
                        }
                        .frame(height: 64)
                        Spacer()
                    }

                    // Curved bottom scoop transitioning to page surface
                    VStack {
                        Spacer()
                        Canvas { context, size in
                            let w = size.width
                            let h = size.height
                            var scoop = Path()
                            scoop.move(to: CGPoint(x: 0, y: h * 0.42))
                            scoop.addCurve(
                                to: CGPoint(x: w, y: h * 0.44),
                                control1: CGPoint(x: w * 0.26, y: h * 0.04),
                                control2: CGPoint(x: w * 0.54, y: h * 0.98)
                            )
                            scoop.addLine(to: CGPoint(x: w, y: h))
                            scoop.addLine(to: CGPoint(x: 0, y: h))
                            scoop.closeSubpath()
                            context.fill(scoop, with: .color(pageBg))
                        }
                        .frame(height: 64)
                    }

                    // Top-right 3-dash menu button
                    VStack {
                        HStack {
                            Spacer()
                            Button(action: onOpenMenu) {
                                Image(systemName: "line.3.horizontal")
                                    .font(.system(size: 18, weight: .bold))
                                    .foregroundColor(.white)
                                    .frame(width: 40, height: 40)
                                    .background(Color.black.opacity(0.45))
                                    .clipShape(Circle())
                            }
                            .buttonStyle(.plain)
                            .frame(minWidth: 48, minHeight: 48)
                            .accessibilityLabel("Menu")
                            .padding(.trailing, 12)
                            .padding(.top, 10)
                        }
                        Spacer()
                    }

                    // Bottom-right "Change Background" dark translucent pill
                    VStack {
                        Spacer()
                        HStack {
                            Spacer()
                            Button(action: onOpenBackgrounds) {
                                HStack(spacing: 7) {
                                    Image(systemName: "camera")
                                        .font(.system(size: 16, weight: .semibold))
                                        .foregroundColor(.white)
                                    Text("Change\nBackground")
                                        .font(.system(size: 10.5, weight: .semibold))
                                        .foregroundColor(.white)
                                        .multilineTextAlignment(.leading)
                                        .lineSpacing(1)
                                }
                                .padding(.horizontal, 12)
                                .padding(.vertical, 7)
                                .background(Color.black.opacity(0.60))
                                .clipShape(RoundedRectangle(cornerRadius: 22))
                            }
                            .buttonStyle(.plain)
                            .padding(.trailing, 14)
                            .padding(.bottom, 34)
                        }
                    }
                }
                .frame(height: heroHeight)
                .frame(maxWidth: .infinity)
                .padding(.bottom, 48)

                // Overlapping avatar + camera badge and Edit Profile / Settings pills
                HStack(alignment: .bottom) {
                    ZStack(alignment: .bottomTrailing) {
                        Button(action: onOpenEditProfile) {
                            ZStack {
                                Circle().fill(pageBg)
                                Group {
                                    if !profile.avatarUrl.isEmpty {
                                        TelefamIosRemoteImage(
                                            urlString: feedStore.authorizedURLString(profile.avatarUrl),
                                            bearerToken: sessionStore.sessionToken,
                                            deviceFingerprint: sessionStore.deviceFingerprint,
                                            fallbackInitials: String((profile.fullName.isEmpty ? profile.username : profile.fullName).prefix(1)).uppercased()
                                        )
                                    } else {
                                        Circle()
                                            .fill(colorScheme == .dark ? Color(hex: 0x232732) : Color(hex: 0xEFF1F5))
                                            .overlay(
                                                Text(String((profile.fullName.isEmpty ? profile.username : profile.fullName).prefix(1)).uppercased())
                                                    .font(.system(size: 34, weight: .heavy))
                                                    .foregroundColor(primaryText)
                                            )
                                    }
                                }
                                .clipShape(Circle())
                                .padding(4)
                            }
                            .frame(width: 106, height: 106)
                        }
                        .buttonStyle(.plain)

                        Button(action: onOpenEditProfile) {
                            Image(systemName: "camera")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(primaryText)
                                .frame(width: 34, height: 34)
                                .background(pillSurface)
                                .clipShape(Circle())
                                .overlay(Circle().stroke(pillBorder, lineWidth: 1))
                                .shadow(color: .black.opacity(0.12), radius: 3, y: 1)
                        }
                        .buttonStyle(.plain)
                        .frame(minWidth: 44, minHeight: 44)
                        .offset(x: 4, y: 2)
                    }
                    .padding(.leading, 16)

                    Spacer()

                    HStack(spacing: 8) {
                        Button(action: onOpenEditProfile) {
                            HStack(spacing: 6) {
                                Image(systemName: "pencil")
                                    .font(.system(size: 13, weight: .semibold))
                                Text("Edit Profile")
                                    .font(.system(size: 13, weight: .semibold))
                                    .lineLimit(1)
                            }
                            .foregroundColor(primaryText)
                            .padding(.horizontal, 14)
                            .frame(minHeight: 40)
                            .background(pillSurface)
                            .clipShape(Capsule())
                            .overlay(Capsule().stroke(pillBorder, lineWidth: 1))
                        }
                        .buttonStyle(.plain)

                        Button(action: onOpenSettings) {
                            HStack(spacing: 6) {
                                Image(systemName: "gearshape")
                                    .font(.system(size: 13, weight: .semibold))
                                Text("Settings")
                                    .font(.system(size: 13, weight: .semibold))
                                    .lineLimit(1)
                            }
                            .foregroundColor(primaryText)
                            .padding(.horizontal, 14)
                            .frame(minHeight: 40)
                            .background(pillSurface)
                            .clipShape(Capsule())
                            .overlay(Capsule().stroke(pillBorder, lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.trailing, 16)
                    .padding(.bottom, 10)
                }
            }

            // Identity block: NO verification badge
            VStack(alignment: .leading, spacing: 2) {
                Text(profile.fullName.isEmpty ? "@\(profile.username.isEmpty ? profile.userId : profile.username)" : profile.fullName)
                    .font(.system(size: 22, weight: .heavy))
                    .foregroundColor(primaryText)
                    .lineLimit(1)

                Text("@\(profile.username.isEmpty ? profile.userId : profile.username)")
                    .font(.system(size: 14.5, weight: .medium))
                    .foregroundColor(secondaryText)
                    .lineLimit(1)

                if !profile.bio.isEmpty {
                    HStack(alignment: .top, spacing: 6) {
                        Text("\u{201C}")
                            .font(.system(size: 20, weight: .black))
                            .foregroundColor(primaryText)
                            .offset(y: -2)
                        Text(profile.bio)
                            .font(.system(size: 14))
                            .foregroundColor(primaryText.opacity(0.90))
                            .lineLimit(3)
                    }
                    .padding(.top, 6)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 6)

            // Stats & Share Profile row
            HStack(spacing: 0) {
                Button { onOpenConnections(true) } label: {
                    VStack(spacing: 1) {
                        Text(formatTelefamProfileMetricCount(profile.followersCount))
                            .font(.system(size: 18, weight: .heavy))
                            .foregroundColor(primaryText)
                        Text("Followers")
                            .font(.system(size: 12.5))
                            .foregroundColor(secondaryText)
                    }
                    .frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.plain)

                Rectangle()
                    .fill(pillBorder)
                    .frame(width: 1, height: 32)

                Button { onOpenConnections(false) } label: {
                    VStack(spacing: 1) {
                        Text(formatTelefamProfileMetricCount(profile.followingCount))
                            .font(.system(size: 18, weight: .heavy))
                            .foregroundColor(primaryText)
                        Text("Following")
                            .font(.system(size: 12.5))
                            .foregroundColor(secondaryText)
                    }
                    .frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.plain)

                Spacer(minLength: 10)

                Button(action: onShareProfile) {
                    HStack(spacing: 7) {
                        Image(systemName: "square.and.arrow.up")
                            .font(.system(size: 15, weight: .bold))
                        Text("Share Profile")
                            .font(.system(size: 14, weight: .bold))
                            .lineLimit(1)
                    }
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 46)
                    .background(crimson)
                    .clipShape(Capsule())
                }
                .buttonStyle(.plain)
                .frame(maxWidth: 168)
            }
            .padding(.horizontal, 16)
            .padding(.top, 12)

            // Filter tab pills: Posts | Reposts | Locked | Saved
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    let orderedTabs: [(TelefamIosOwnerProfileTab, String)] = [
                        (.posts, "square.grid.2x2"),
                        (.reposts, "arrow.2.squarepath"),
                        (.locked, "lock"),
                        (.saved, "bookmark"),
                    ]
                    ForEach(orderedTabs, id: \.0.id) { tab, iconName in
                        let selected = tab == activeOwnerTab
                        Button { onSelectTab(tab) } label: {
                            HStack(spacing: 6) {
                                Image(systemName: iconName)
                                    .font(.system(size: 14, weight: .semibold))
                                Text(tab.label)
                                    .font(.system(size: 13.5, weight: selected ? .bold : .semibold))
                                    .lineLimit(1)
                            }
                            .foregroundColor(selected ? .white : primaryText)
                            .padding(.horizontal, 14)
                            .frame(minHeight: 40)
                            .background(selected ? crimson : pillSurface)
                            .clipShape(Capsule())
                            .overlay(
                                Capsule().stroke(selected ? Color.clear : pillBorder, lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
            }
            .padding(.top, 14)
            .padding(.bottom, 10)
        }
        .background(pageBg)
    }
}

/// Complete redesigned Other User Profile header matching the uploaded reference screenshot:
/// full-bleed animated sunrise/ocean/mountain/trees canvas (or dust-disintegration photo switcher),
/// top-left translucent Back button & top-right overflow Menu button (no crimson wave ribbon),
/// curved bottom scoop, overlapping avatar with Name & @handle beside it, centered bio,
/// Followers | Following | Likes stats, rounded Follow / Message / Subscribe pills, and Posts / Reposts tabs.
struct TelefamIosVisitorProfileHeader<MenuContent: View>: View {
    @Environment(\.colorScheme) private var colorScheme

    let profile: TelefamIosUserProfile
    let activeTab: TelefamIosOwnerProfileTab
    let reducedMotion: Bool
    let feedStore: TelefamIosFeedStore
    let sessionStore: TelefamIosSessionStore
    let onBack: () -> Void
    let onToggleFollow: () -> Void
    let onMessageClick: () -> Void
    let onSubscribeClick: () -> Void
    let onOpenConnections: (_ isFollowers: Bool) -> Void
    let onSelectTab: (TelefamIosOwnerProfileTab) -> Void
    @ViewBuilder let moreMenu: () -> MenuContent

    private var pageBg: Color {
        colorScheme == .dark ? Color(hex: 0x0A0B0E) : .white
    }

    private var primaryText: Color {
        colorScheme == .dark ? .white : Color(hex: 0x111318)
    }

    private var secondaryText: Color {
        colorScheme == .dark ? Color(hex: 0x9CA3AF) : Color(hex: 0x6B7280)
    }

    private var pillSurface: Color {
        colorScheme == .dark ? Color(hex: 0x171A21) : .white
    }

    private var pillBorder: Color {
        colorScheme == .dark ? Color(hex: 0x2B303A) : Color(hex: 0xE5E7EB)
    }

    private var accentCrimson: Color {
        colorScheme == .dark ? TelefamPalette.crimsonBright : TelefamPalette.crimson
    }

    var body: some View {
        let heroHeight: CGFloat = 232
        let rel = profile.relationship
        let isFilledFollow = rel == .follow || rel == .followBack
        let followTitle: String = {
            switch rel {
            case .follow: return "Follow"
            case .following: return "Following"
            case .followBack: return "Follow Back"
            case .friends: return "Friends"
            }
        }()

        VStack(alignment: .leading, spacing: 0) {
            ZStack(alignment: .bottomLeading) {
                ZStack {
                    if profile.backgrounds.isEmpty {
                        TelefamIosScenicSunriseOceanView(reducedMotion: reducedMotion)
                    } else {
                        TelefamIosDustBackgroundView(
                            backgrounds: profile.backgrounds,
                            feedStore: feedStore,
                            sessionStore: sessionStore,
                            reducedMotion: reducedMotion
                        )
                    }

                    VStack {
                        LinearGradient(
                            colors: [Color.black.opacity(0.28), .clear],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                        .frame(height: 92)
                        Spacer()
                    }

                    VStack {
                        Spacer()
                        Canvas { context, size in
                            let w = size.width
                            let h = size.height
                            var scoop = Path()
                            scoop.move(to: CGPoint(x: 0, y: h * 0.44))
                            scoop.addCurve(
                                to: CGPoint(x: w, y: h * 0.46),
                                control1: CGPoint(x: w * 0.28, y: h * 0.06),
                                control2: CGPoint(x: w * 0.56, y: h * 0.94)
                            )
                            scoop.addLine(to: CGPoint(x: w, y: h))
                            scoop.addLine(to: CGPoint(x: 0, y: h))
                            scoop.closeSubpath()
                            context.fill(scoop, with: .color(pageBg))
                        }
                        .frame(height: 64)
                    }

                    // Top-left Back & top-right Overflow More translucent circular controls
                    VStack {
                        HStack {
                            Button(action: onBack) {
                                Image(systemName: "chevron.left")
                                    .font(.system(size: 16, weight: .bold))
                                    .foregroundColor(.white)
                                    .frame(width: 40, height: 40)
                                    .background(Color.black.opacity(0.56))
                                    .clipShape(Circle())
                            }
                            .buttonStyle(.plain)
                            .frame(minWidth: 44, minHeight: 44)

                            Spacer()

                            moreMenu()
                                .frame(width: 40, height: 40)
                                .background(Color.black.opacity(0.56))
                                .clipShape(Circle())
                                .frame(minWidth: 44, minHeight: 44)
                        }
                        .padding(.horizontal, 14)
                        .padding(.top, 10)
                        Spacer()
                    }
                }
                .frame(height: heroHeight)
                .frame(maxWidth: .infinity)
                .padding(.bottom, 56)

                HStack(alignment: .bottom, spacing: 12) {
                    ZStack {
                        Circle().fill(pageBg).shadow(color: .black.opacity(0.14), radius: 5, y: 2)
                        Group {
                            if !profile.avatarUrl.isEmpty {
                                TelefamIosRemoteImage(
                                    urlString: feedStore.authorizedURLString(profile.avatarUrl),
                                    bearerToken: sessionStore.sessionToken,
                                    deviceFingerprint: sessionStore.deviceFingerprint,
                                    fallbackInitials: String((profile.fullName.isEmpty ? profile.username : profile.fullName).prefix(1)).uppercased()
                                )
                            } else {
                                Circle()
                                    .fill(colorScheme == .dark ? Color(hex: 0x232732) : Color(hex: 0xEFF1F5))
                                    .overlay(
                                        Text(String((profile.fullName.isEmpty ? profile.username : profile.fullName).prefix(1)).uppercased())
                                            .font(.system(size: 34, weight: .heavy))
                                            .foregroundColor(primaryText)
                                    )
                            }
                        }
                        .clipShape(Circle())
                        .padding(4)
                    }
                    .frame(width: 112, height: 112)

                    VStack(alignment: .leading, spacing: 2) {
                        Text(profile.fullName.isEmpty ? "@\(profile.username.isEmpty ? profile.userId : profile.username)" : profile.fullName)
                            .font(.system(size: 22, weight: .heavy))
                            .foregroundColor(primaryText)
                            .lineLimit(1)
                        Text("@\(profile.username.isEmpty ? profile.userId : profile.username)")
                            .font(.system(size: 14.5, weight: .medium))
                            .foregroundColor(secondaryText)
                            .lineLimit(1)
                    }
                    .padding(.bottom, 14)

                    Spacer(minLength: 0)
                }
                .padding(.horizontal, 16)
            }

            if !profile.bio.isEmpty {
                Text(profile.bio)
                    .font(.system(size: 14))
                    .foregroundColor(primaryText.opacity(0.92))
                    .multilineTextAlignment(.center)
                    .lineLimit(3)
                    .frame(maxWidth: .infinity)
                    .padding(.horizontal, 24)
                    .padding(.top, 10)
            }

            // Stats row: Followers | Following | Likes
            HStack(spacing: 0) {
                Button { onOpenConnections(true) } label: {
                    VStack(spacing: 1) {
                        Text(formatTelefamProfileMetricCount(profile.followersCount))
                            .font(.system(size: 18, weight: .heavy))
                            .foregroundColor(primaryText)
                        Text("Followers")
                            .font(.system(size: 12.5))
                            .foregroundColor(secondaryText)
                    }
                    .frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.plain)

                Rectangle().fill(pillBorder).frame(width: 1, height: 30)

                Button { onOpenConnections(false) } label: {
                    VStack(spacing: 1) {
                        Text(formatTelefamProfileMetricCount(profile.followingCount))
                            .font(.system(size: 18, weight: .heavy))
                            .foregroundColor(primaryText)
                        Text("Following")
                            .font(.system(size: 12.5))
                            .foregroundColor(secondaryText)
                    }
                    .frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.plain)

                Rectangle().fill(pillBorder).frame(width: 1, height: 30)

                VStack(spacing: 1) {
                    Text(formatTelefamProfileMetricCount(profile.likesCount))
                        .font(.system(size: 18, weight: .heavy))
                        .foregroundColor(primaryText)
                    Text("Likes")
                        .font(.system(size: 12.5))
                        .foregroundColor(secondaryText)
                }
                .frame(maxWidth: .infinity, minHeight: 44)
            }
            .padding(.horizontal, 20)
            .padding(.top, 14)

            // Action pills: Follow | Message | Subscribe
            HStack(spacing: 8) {
                Button(action: onToggleFollow) {
                    HStack(spacing: 6) {
                        Image(systemName: isFilledFollow ? "person.badge.plus" : "checkmark")
                            .font(.system(size: 14, weight: .bold))
                        Text(followTitle)
                            .font(.system(size: 13, weight: .bold))
                            .lineLimit(1)
                    }
                    .foregroundColor(isFilledFollow ? .white : (rel == .friends ? accentCrimson : primaryText))
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
                    .background(isFilledFollow ? accentCrimson : (rel == .friends ? TelefamPalette.blush(colorScheme) : pillSurface))
                    .clipShape(Capsule())
                    .overlay(
                        Capsule().stroke(isFilledFollow ? Color.clear : pillBorder, lineWidth: 1)
                    )
                }
                .buttonStyle(.plain)

                Button(action: onMessageClick) {
                    HStack(spacing: 6) {
                        Image(systemName: "bubble.left")
                            .font(.system(size: 14, weight: .semibold))
                        Text("Message")
                            .font(.system(size: 13, weight: .bold))
                            .lineLimit(1)
                    }
                    .foregroundColor(primaryText)
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
                    .background(pillSurface)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(pillBorder, lineWidth: 1))
                }
                .buttonStyle(.plain)

                Button(action: onSubscribeClick) {
                    HStack(spacing: 5) {
                        Image(systemName: "crown")
                            .font(.system(size: 14, weight: .bold))
                        Text("Subscribe")
                            .font(.system(size: 13, weight: .bold))
                            .lineLimit(1)
                    }
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity)
                    .frame(height: 44)
                    .background(accentCrimson)
                    .clipShape(Capsule())
                }
                .buttonStyle(.plain)
            }
            .padding(.horizontal, 16)
            .padding(.top, 14)

            // Tab pills: Posts | Reposts
            let activeVisitorTab: TelefamIosOwnerProfileTab = activeTab == .reposts ? .reposts : .posts
            HStack(spacing: 8) {
                ForEach([
                    (TelefamIosOwnerProfileTab.posts, "square.grid.2x2"),
                    (TelefamIosOwnerProfileTab.reposts, "arrow.2.squarepath"),
                ], id: \.0.id) { tab, iconName in
                    let selected = tab == activeVisitorTab
                    Button { onSelectTab(tab) } label: {
                        HStack(spacing: 6) {
                            Image(systemName: iconName)
                                .font(.system(size: 14, weight: .semibold))
                            Text(tab.label)
                                .font(.system(size: 13.5, weight: selected ? .bold : .semibold))
                                .lineLimit(1)
                        }
                        .foregroundColor(selected ? .white : primaryText)
                        .padding(.horizontal, 18)
                        .frame(minHeight: 40)
                        .background(selected ? accentCrimson : pillSurface)
                        .clipShape(Capsule())
                        .overlay(
                            Capsule().stroke(selected ? Color.clear : pillBorder, lineWidth: 1)
                        )
                    }
                    .buttonStyle(.plain)
                }
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 14)
            .padding(.bottom, 10)
        }
        .background(pageBg)
    }
}
