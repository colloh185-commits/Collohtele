import SwiftUI

struct TelefamIosPhotoGalleryPayload: Identifiable, Equatable {
    let id = UUID()
    let urls: [String]
    let initialIndex: Int
}

struct TelefamIosPhotoGalleryView: View {
    let payload: TelefamIosPhotoGalleryPayload
    @ObservedObject var store: TelefamIosFeedStore
    @Environment(\.dismiss) private var dismiss
    @State private var currentIndex: Int = 0

    var body: some View {
        ZStack(alignment: .top) {
            Color.black.ignoresSafeArea()

            TabView(selection: $currentIndex) {
                ForEach(Array(payload.urls.enumerated()), id: \.offset) { idx, rawUrl in
                    TelefamIosZoomableGalleryPage(
                        urlString: store.authorizedURLString(rawUrl),
                        bearerToken: store.bearerToken,
                        deviceFingerprint: store.deviceFingerprint
                    )
                    .tag(idx)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            .ignoresSafeArea()

            HStack {
                Button {
                    dismiss()
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 16, weight: .bold))
                        .foregroundColor(.white)
                        .frame(width: 44, height: 44)
                        .background(Color.black.opacity(0.54))
                        .clipShape(Circle())
                }
                .accessibilityLabel("Close")

                Spacer()

                if payload.urls.count > 1 {
                    Text("\(currentIndex + 1) / \(payload.urls.count)")
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundColor(.white)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 7)
                        .background(Color.black.opacity(0.54))
                        .clipShape(Capsule())
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 12)
        }
        .onAppear {
            currentIndex = min(max(0, payload.initialIndex), max(0, payload.urls.count - 1))
        }
    }
}

private struct TelefamIosZoomableGalleryPage: View {
    let urlString: String
    let bearerToken: String
    let deviceFingerprint: String

    @State private var scale: CGFloat = 1.0
    @State private var lastScale: CGFloat = 1.0
    @State private var offset: CGSize = .zero
    @State private var lastOffset: CGSize = .zero

    var body: some View {
        GeometryReader { geo in
            let imageContent = TelefamIosRemoteImage(
                urlString: urlString,
                bearerToken: bearerToken,
                deviceFingerprint: deviceFingerprint,
                fallbackInitials: "",
                contentMode: .fit
            )
            .frame(width: geo.size.width, height: geo.size.height)
            .scaleEffect(scale)
            .offset(offset)
            .contentShape(Rectangle())
            .onTapGesture(count: 2) {
                withAnimation(.spring(response: 0.25, dampingFraction: 0.85)) {
                    if scale > 1.05 {
                        scale = 1.0
                        lastScale = 1.0
                        offset = .zero
                        lastOffset = .zero
                    } else {
                        scale = 2.5
                        lastScale = 2.5
                    }
                }
            }
            .gesture(
                MagnificationGesture()
                    .onChanged { value in
                        let next = lastScale * value
                        scale = min(max(next, 1.0), 4.0)
                    }
                    .onEnded { _ in
                        lastScale = scale
                        if scale <= 1.02 {
                            withAnimation(.easeOut(duration: 0.18)) {
                                scale = 1.0
                                lastScale = 1.0
                                offset = .zero
                                lastOffset = .zero
                            }
                        }
                    }
            )

            if scale > 1.02 {
                imageContent.gesture(
                    DragGesture()
                        .onChanged { val in
                            let maxX = (geo.size.width * (scale - 1.0)) / 2.0
                            let maxY = (geo.size.height * (scale - 1.0)) / 2.0
                            let nx = min(maxX, max(-maxX, lastOffset.width + val.translation.width))
                            let ny = min(maxY, max(-maxY, lastOffset.height + val.translation.height))
                            offset = CGSize(width: nx, height: ny)
                        }
                        .onEnded { _ in
                            lastOffset = offset
                        }
                )
            } else {
                imageContent
            }
        }
    }
}
