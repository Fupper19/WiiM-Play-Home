// SPDX-License-Identifier: GPL-3.0-or-later
import Foundation

struct TVRelease: Decodable {
    static let project = "Fupper19/WiiM-Play-Home"
    struct Asset: Decodable {
        let name: String
        let browser_download_url: String
        let size: Int
    }
    let tag_name: String
    let draft: Bool
    let prerelease: Bool
    let assets: [Asset]
    var page: String { "https://github.com/\(Self.project)/releases/tag/\(tag_name)" }
    static func rank(_ tag: String) -> [Int]? {
        guard tag.range(of: #"^tvos-[0-9]{1,4}\.[0-9]{1,4}(\.[0-9]{1,4})?(-beta[0-9]{0,3})?$"#,options:.regularExpression) != nil else { return nil }
        let parts = tag.dropFirst(5).split(separator:"-")
        var v = parts[0].split(separator:".").compactMap { Int($0) }
        if v.count == 2 { v.append(0) }
        v.append(parts.count == 1 ? 1000 : Int(parts[1].dropFirst(4)) ?? 1)
        return v
    }
    static func latest(_ data: Data, current: String, beta: Bool) throws -> TVRelease? {
        guard var high = rank("tvos-"+current+(beta ? "-beta" : "")) else { throw URLError(.cannotParseResponse) }
        var best: TVRelease?
        for r in try JSONDecoder().decode([TVRelease].self,from:data) {
            guard !r.draft, beta || (!r.prerelease && !r.tag_name.contains("-beta")),
                  let v = rank(r.tag_name), high.lexicographicallyPrecedes(v) else { continue }
            let prefix = "home-audio-player-"+r.tag_name
            guard r.assets.contains(where:{ a in
                (a.name.lowercased() == prefix+"-unsigned.ipa" || a.name.lowercased() == prefix+".ipa") && a.size > 0 &&
                a.browser_download_url == "https://github.com/\(project)/releases/download/\(r.tag_name)/\(a.name)"
            }) else { continue }
            high = v
            best = r
        }
        return best
    }
}
