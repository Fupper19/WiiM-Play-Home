// SPDX-License-Identifier: GPL-3.0-or-later
import Foundation

enum RadioArt {
    static func key(_ s:String) -> String {
        String(s.folding(options:[.caseInsensitive,.diacriticInsensitive],locale:Locale(identifier:"da_DK")).filter { $0.isLetter || $0.isNumber }).lowercased()
    }
    static func fetch(_ url:URL) async throws -> Any {
        let request = URLRequest(url:url,cachePolicy:.reloadIgnoringLocalCacheData,timeoutInterval:8)
        let (data,response) = try await URLSession.shared.data(for:request)
        guard (response as? HTTPURLResponse)?.statusCode == 200,data.count < 3_000_000 else { throw URLError(.badServerResponse) }
        return try JSONSerialization.jsonObject(with:data)
    }
    static func search(_ artist:String,_ title:String) async -> URL? {
        let a = key(artist), t = key(title)
        guard !a.isEmpty,!t.isEmpty,artist.count+title.count<240 else { return nil }
        var c = URLComponents(string:"https://itunes.apple.com/search?country=DK&entity=song&limit=12")!
        c.queryItems = (c.queryItems ?? []) + [URLQueryItem(name:"term",value:artist+" "+title)]
        guard let url = c.url,let page = try? await fetch(url) as? [String:Any],let rows = page["results"] as? [[String:Any]] else { return nil }
        for r in rows {
            let artistKey = key(r["artistName"] as? String ?? "")
            let titleKey = key(r["trackName"] as? String ?? "")
            guard (artistKey == a || (a.count>=4 && artistKey.hasPrefix(a))), (titleKey == t || (t.count>=5 && titleKey.hasPrefix(t))),
                  let raw = r["artworkUrl100"] as? String,let image = URL(string:raw.replacingOccurrences(of:"100x100bb",with:"600x600bb")),
                  image.scheme == "https", image.host?.hasSuffix(".mzstatic.com") == true else { continue }
            return image
        }
        return nil
    }
    static let root = "https://api.dr.dk/radio/v5"
    static func channel(_ station:String) async -> String? {
        let ids = ["DR P1":"1da351264f87b462d","DR P2":"2da351264f87b4633","DR P3":"2da351264f87b4634","DR P4 København":"3da351264f87b4651","DR P6 Beat":"2da351264f87b463e","DR P8 Jazz":"1da351264f87b4631"]
        if let id = ids[station] { return "urn:dr:radio:channel:5fa156d"+id }
        guard let data = try? await fetch(URL(string:root+"/channels")!) else { return nil }
        let rows = data as? [[String:Any]] ?? (data as? [String:Any])?["items"] as? [[String:Any]] ?? []
        let all = rows + rows.flatMap { $0["districts"] as? [[String:Any]] ?? [] }
        for r in all {
            let slug = key(r["slug"] as? String ?? "")
            if [key(station), key(String(station.dropFirst(3)))].contains(slug), let id = r["id"] as? String, id.hasPrefix("urn:dr:radio:channel:") { return id }
        }
        return nil
    }
    static func live(_ id:String) async throws -> (String,String)? {
        guard let url = URL(string:root+"/indexpoints/live/"+id),
              let data = try await fetch(url) as? [String:Any],let rows = data["items"] as? [[String:Any]] else { throw URLError(.cannotParseResponse) }
        let iso = ISO8601DateFormatter(), fractional = ISO8601DateFormatter()
        fractional.formatOptions = [.withInternetDateTime,.withFractionalSeconds]
        let now = Date().addingTimeInterval(-7)
        var found: (String,String)?
        var latest = Date.distantPast
        for row in rows {
            guard row["type"] as? String == "Track",let title = row["title"] as? String, !title.isEmpty,
                  let time = row["playedTime"] as? String, let start = iso.date(from:time) ?? fractional.date(from:time),
                  let length = row["durationMilliseconds"] as? Double, start <= now, start > latest, now.timeIntervalSince(start) < length/1000 else { continue }
            var artist = row["description"] as? String ?? ""
            if artist.isEmpty || row["classical"] as? Bool == true,let roles = row["roles"] as? [[String:Any]] {
                for role in roles where ["artist","hovedkunstner","composer","komponist"].contains((role["role"] as? String ?? "").lowercased()) {
                    if let name = role["name"] as? String { artist = name; break }
                }
            }
            if !artist.isEmpty { found = (title,artist); latest = start }
        }
        return found
    }
}
