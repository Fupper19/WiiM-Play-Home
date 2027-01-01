// SPDX-License-Identifier: GPL-3.0-or-later
import Foundation

enum RadioArt {
    static func key(_ s:String) -> String {
        String(s.folding(options:[.caseInsensitive,.diacriticInsensitive],locale:Locale(identifier:"da_DK")).filter { $0.isLetter || $0.isNumber }).lowercased()
    }
    static func value(_ data:[String:Any],_ keys:[String]) -> String {
        for key in keys {
            for (k,v) in data where k.trimmingCharacters(in:.whitespacesAndNewlines).caseInsensitiveCompare(key) == .orderedSame {
                if let s = v as? String {
                    let t = s.trimmingCharacters(in:.whitespacesAndNewlines)
                    if !t.isEmpty && t.lowercased() != "null" { return t }
                }
            }
        }
        return ""
    }
    static func metadata(_ data:[String:Any]) -> [String:Any] {
        for (k,v) in data where k.trimmingCharacters(in:.whitespacesAndNewlines).lowercased() == "metadata" {
            if let m = v as? [String:Any] { return m }
        }
        return data
    }
    static func cover(_ data:[String:Any],host:String) -> URL? {
        var raw = value(data,["albumArtURL","albumArtURI","artUrl","coverUrl","picurl","artwork","cover","art_url","albumArt"])
        raw = raw.replacingOccurrences(of:"&amp;",with:"&")
        if raw.hasPrefix("/") && !raw.hasPrefix("//") { raw = "http://"+host+raw }
        guard var c = URLComponents(string:raw),let h = c.host,c.user == nil,c.password == nil else { return nil }
        if c.scheme == "http" && h != host { c.scheme = "https" }
        guard c.scheme == "https" || (c.scheme == "http" && h == host) else { return nil }
        return c.url
    }
    static func pair(_ station:String,_ raw:String,_ artist:String) -> (String,String) {
        let cleaned = raw.replacingOccurrences(of:"(?i)^(nu spiller vi|nu spilles|lige nu(?: på (?:DR )?P[1-8])?|now playing)\\s*:\\s*",with:"",options:.regularExpression).trimmingCharacters(in:.whitespacesAndNewlines)
        var parts = cleaned.replacingOccurrences(of:"\\s+[-–—]\\s+|\\s*\\|\\s*",with:"\u{001F}",options:.regularExpression).components(separatedBy:"\u{001F}").map{$0.trimmingCharacters(in:.whitespacesAndNewlines)}
        let stationKey = key(station)
        while parts.count > 1 && key(parts.first ?? "") == stationKey { parts.removeFirst() }
        while parts.count > 1 && key(parts.last ?? "") == stationKey { parts.removeLast() }
        if !artist.isEmpty { return (parts.joined(separator:" - "),artist) }
        if parts.count >= 2 { return (parts.dropFirst().joined(separator:" - "),parts[0]) }
        if station.hasPrefix("DR "),let split = cleaned.range(of:" med ",options:.caseInsensitive) {
            return (String(cleaned[..<split.lowerBound]),String(cleaned[split.upperBound...]))
        }
        return (cleaned,artist)
    }
    static func fetch(_ url:URL) async throws -> Any {
        var request = URLRequest(url:url,cachePolicy:.reloadIgnoringLocalCacheData,timeoutInterval:8)
        request.setValue("HomeAudioPlayer-tvOS/1.5.1 (https://github.com/Fupper19/WiiM-Play-Home)",forHTTPHeaderField:"User-Agent")
        let (data,response) = try await URLSession.shared.data(for:request)
        guard (response as? HTTPURLResponse)?.statusCode == 200,data.count < 3_000_000 else { throw URLError(.badServerResponse) }
        return try JSONSerialization.jsonObject(with:data)
    }
    static func search(_ artist:String,_ title:String) async -> URL? {
        let a = key(artist), t = key(title)
        guard !a.isEmpty,!t.isEmpty,artist.count+title.count<240 else { return nil }
        var c = URLComponents(string:"https://itunes.apple.com/search?country=DK&entity=song&limit=12")!
        c.queryItems = (c.queryItems ?? []) + [URLQueryItem(name:"term",value:artist+" "+title)]
        var results: [[String:Any]] = []
        if let url = c.url,let page = try? await fetch(url) as? [String:Any] { results = page["results"] as? [[String:Any]] ?? [] }
        for r in results {
            let artistKey = key(r["artistName"] as? String ?? "")
            let titleKey = key(r["trackName"] as? String ?? "")
            let direct = (artistKey == a || (a.count>=4 && artistKey.hasPrefix(a))) && (titleKey == t || (t.count>=5 && titleKey.hasPrefix(t)))
            let reversed = artistKey == t && titleKey == a
            guard direct || reversed,
                  let raw = r["artworkUrl100"] as? String,let image = URL(string:raw.replacingOccurrences(of:"100x100bb",with:"600x600bb")),
                  image.scheme == "https", image.host?.hasSuffix(".mzstatic.com") == true else { continue }
            return image
        }
        // Exact-match MusicBrainz fallback, following Google TV's artwork lookup.
        for pair in [(artist,title),(title,artist)] {
            if Task.isCancelled { return nil }
            var mb = URLComponents(string:"https://musicbrainz.org/ws/2/recording")!
            mb.queryItems = [URLQueryItem(name:"fmt",value:"json"),URLQueryItem(name:"limit",value:"5"),
                             URLQueryItem(name:"query",value:"recording:\""+pair.1.replacingOccurrences(of:"\"",with:"")+"\" AND artist:\""+pair.0.replacingOccurrences(of:"\"",with:"")+"\"")]
            guard let u = mb.url,let page = try? await fetch(u) as? [String:Any],let rows = page["recordings"] as? [[String:Any]] else { continue }
            for row in rows {
                guard key(row["title"] as? String ?? "") == key(pair.1),
                      let credit = (row["artist-credit"] as? [[String:Any]])?.first,
                      key(credit["name"] as? String ?? "") == key(pair.0),
                      let release = (row["releases"] as? [[String:Any]])?.first,
                      let id = release["id"] as? String,UUID(uuidString:id) != nil else { continue }
                return URL(string:"https://coverartarchive.org/release/"+id+"/front-500")
            }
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
