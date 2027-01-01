// SPDX-License-Identifier: GPL-3.0-or-later
import SwiftUI
import CoreImage
import UIKit

@MainActor final class TVUpdates: ObservableObject {
    @Published var release: TVRelease?
    @Published var result = ""
    @Published var checking = false
    private var lastAttempt = Date.distantPast
    let version = Bundle.main.object(forInfoDictionaryKey:"CFBundleShortVersionString") as? String ?? "1.5"
    func check(_ manual: Bool = false) async {
        let defaults = UserDefaults.standard
        let now = Date()
        guard !checking else { return }
        if !manual {
            guard defaults.object(forKey:"autoUpdateTV") as? Bool ?? true,
                  now.timeIntervalSince(lastAttempt) > 1800 else { return }
            if let d = defaults.object(forKey:"lastTVCheck") as? Date, now >= d, now.timeIntervalSince(d) < 86400 { return }
        }
        lastAttempt = now
        checking = true
        defer { checking = false }
        do {
            let url = URL(string:"https://api.github.com/repos/\(TVRelease.project)/releases?per_page=100")!
            var req = URLRequest(url:url,cachePolicy:.reloadIgnoringLocalCacheData,timeoutInterval:12)
            req.setValue("HomeAudioPlayer-tvOS/"+version,forHTTPHeaderField:"User-Agent")
            let (data,response) = try await URLSession.shared.data(for:req)
            guard (response as? HTTPURLResponse)?.statusCode == 200, data.count < 8_000_000 else { throw URLError(.badServerResponse) }
            release = try TVRelease.latest(data,current:version,beta:true)
            result = release == nil ? "Du har den nyeste version" : "Ny version klar"
            if release == nil { defaults.set(now,forKey:"lastTVCheck") }
            else { defaults.removeObject(forKey:"lastTVCheck") }
        } catch { result = "Kunne ikke kontakte GitHub" }
    }
}

struct UpdateCard: View {
    let release: TVRelease
    let language: String
    @Environment(\.dismiss) var dismiss
    var body: some View {
        VStack(spacing:26) {
            Text("Home Audio Player · "+release.tag_name).font(.title2.bold())
            if let qr = Self.qr(release.page) {
                Image(uiImage:qr).interpolation(.none).resizable().frame(width:340,height:340)
                    .padding(32).background(.white,in:RoundedRectangle(cornerRadius:20))
            }
            Text(TVStrings.translate("Scan med din iPhone. Hent IPA-filen og installér via Sideloadly eller KodiTVBox.",language))
                .multilineTextAlignment(.center).frame(maxWidth:1050)
            Text(release.page).font(.caption2)
            Button(TVStrings.translate("Luk",language)) { dismiss() }
        }
    }
    static func qr(_ text:String) -> UIImage? {
        guard let filter = CIFilter(name:"CIQRCodeGenerator") else { return nil }
        filter.setValue(Data(text.utf8),forKey:"inputMessage")
        filter.setValue("M",forKey:"inputCorrectionLevel")
        guard let ci = filter.outputImage, let image = CIContext().createCGImage(ci,from:ci.extent) else { return nil }
        return UIImage(cgImage:image)
    }
}
