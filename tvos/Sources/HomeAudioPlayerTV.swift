// SPDX-License-Identifier: GPL-3.0-or-later
import SwiftUI
import AVFoundation
import CryptoKit
import Security
import Darwin
import UIKit

private func localIP(_ ip: String) -> Bool {
    let parts = ip.split(separator: ".", omittingEmptySubsequences: false)
    let n = parts.compactMap { Int($0) }
    guard parts.count == 4, n.count == 4,
          zip(parts, n).allSatisfy({ String($0.0) == String($0.1) && (0...255).contains($0.1) }) else { return false }
    return n[0] == 10 || (n[0] == 192 && n[1] == 168) ||
        (n[0] == 172 && (16...31).contains(n[1])) || (n[0] == 169 && n[1] == 254)
}
private struct Endpoint: Equatable {
    let ip: String
    let scheme: String
    let port: Int?
}
private final class LocalTrust: NSObject, URLSessionDelegate, URLSessionTaskDelegate {
    let endpoint: Endpoint
    let pairing: Bool
    init(_ endpoint: Endpoint, pairing: Bool) { self.endpoint = endpoint; self.pairing = pairing }
    func urlSession(_ session: URLSession, didReceive challenge: URLAuthenticationChallenge,
                    completionHandler: @escaping (URLSession.AuthChallengeDisposition, URLCredential?) -> Void) {
        let p = challenge.protectionSpace
        guard p.authenticationMethod == NSURLAuthenticationMethodServerTrust else {
            completionHandler(.performDefaultHandling, nil); return
        }
        guard p.host == endpoint.ip, localIP(p.host), let trust = p.serverTrust,
              let cert = SecTrustGetCertificateAtIndex(trust, 0) else {
            completionHandler(.cancelAuthenticationChallenge, nil); return
        }
        let hash = SHA256.hash(data: SecCertificateCopyData(cert) as Data).map { String(format: "%02x", $0) }.joined()
        let key = "wiim.cert.\(endpoint.ip).\(p.port)"
        let saved = UserDefaults.standard.string(forKey: key)
        if saved == hash || (saved == nil && pairing) {
            if saved == nil { UserDefaults.standard.set(hash, forKey: key) }
            completionHandler(.useCredential, URLCredential(trust: trust))
        } else { completionHandler(.cancelAuthenticationChallenge, nil) }
    }
    func urlSession(_ session: URLSession, task: URLSessionTask,
                    willPerformHTTPRedirection response: HTTPURLResponse, newRequest request: URLRequest,
                    completionHandler: @escaping (URLRequest?) -> Void) { completionHandler(nil) }
}
private func command(_ e: Endpoint, _ cmd: String, pairing: Bool = false) async throws -> String {
    guard localIP(e.ip) else { throw URLError(.badURL) }
    var c = URLComponents()
    c.scheme = e.scheme; c.host = e.ip; c.port = e.port; c.path = "/httpapi.asp"
    c.percentEncodedQuery = "command=" + (cmd.addingPercentEncoding(withAllowedCharacters: .alphanumerics) ?? "")
    guard let url = c.url else { throw URLError(.badURL) }
    let config = URLSessionConfiguration.ephemeral
    config.timeoutIntervalForRequest = 3; config.timeoutIntervalForResource = 5
    config.connectionProxyDictionary = [:]
    let session = URLSession(configuration: config, delegate: LocalTrust(e, pairing: pairing), delegateQueue: nil)
    defer { session.finishTasksAndInvalidate() }
    let (data, response) = try await session.data(from: url)
    guard let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode),
          data.count <= 131072, let result = String(data: data, encoding: .utf8) else { throw URLError(.badServerResponse) }
    return result.trimmingCharacters(in: .whitespacesAndNewlines)
}
private func json(_ text: String) -> [String: Any] {
    (try? JSONSerialization.jsonObject(with: Data(text.utf8))) as? [String: Any] ?? [:]
}
private func str(_ j: [String: Any], _ key: String) -> String {
    if let value = j[key] as? String { return value }
    if let value = j[key] as? NSNumber { return value.stringValue }
    return ""
}
private func decodeTitle(_ raw: String) -> String {
    guard raw.count >= 2, raw.count % 2 == 0, raw.allSatisfy({ $0.isHexDigit }) else { return raw }
    var bytes = Data(); var i = raw.startIndex
    while i < raw.endIndex {
        let end = raw.index(i, offsetBy: 2)
        guard let b = UInt8(raw[i..<end], radix: 16) else { return raw }
        bytes.append(b); i = end
    }
    return String(data: bytes, encoding: .utf8) ?? raw
}
private struct DiscoveredDevice: Identifiable, Sendable {
    let ip: String
    var location: String?
    var name: String
    var id: String { ip }
}
private final class DeviceDescription: NSObject, XMLParserDelegate {
    var friendlyName = ""
    var modelName = ""
    private var field = ""
    private var value = ""
    func parser(_ parser: XMLParser, didStartElement elementName: String, namespaceURI: String?, qualifiedName qName: String?, attributes attributeDict: [String : String] = [:]) {
        let local = elementName.split(separator: ":").last.map(String.init) ?? elementName
        if local == "friendlyName" || local == "modelName" { field = local; value = "" }
    }
    func parser(_ parser: XMLParser, foundCharacters string: String) {
        if !field.isEmpty && value.count < 512 { value += string }
    }
    func parser(_ parser: XMLParser, didEndElement elementName: String, namespaceURI: String?, qualifiedName qName: String?) {
        let local = elementName.split(separator: ":").last.map(String.init) ?? elementName
        guard !field.isEmpty, local == field else { return }
        let name = String(value.trimmingCharacters(in: .whitespacesAndNewlines).prefix(100))
        if field == "friendlyName", friendlyName.isEmpty { friendlyName = name }
        if field == "modelName", modelName.isEmpty { modelName = name }
        field = ""; value = ""
    }
}
private func resolveName(_ device: DiscoveredDevice) async -> DiscoveredDevice {
    var result = device
    // Prefer the device's UPnP name. Only contact the local IP that sent SSDP.
    if let location = device.location, let url = URL(string: location),
       url.host == device.ip, localIP(device.ip), let scheme = url.scheme?.lowercased(),
       ["http", "https"].contains(scheme), url.user == nil, url.password == nil {
        let endpoint = Endpoint(ip: device.ip, scheme: scheme, port: url.port)
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForRequest = 2; config.timeoutIntervalForResource = 3
        config.connectionProxyDictionary = [:]
        let session = URLSession(configuration: config, delegate: LocalTrust(endpoint, pairing: false), delegateQueue: nil)
        defer { session.finishTasksAndInvalidate() }
        if let (data, response) = try? await session.data(from: url),
           let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode), data.count <= 131072 {
            let description = DeviceDescription()
            let parser = XMLParser(data: data)
            parser.shouldResolveExternalEntities = false
            parser.delegate = description
            if parser.parse() {
                result.name = description.friendlyName.isEmpty ? description.modelName : description.friendlyName
                if !result.name.isEmpty { return result }
            }
        }
    }
    // Try the status API without enrolling new TLS certificates during discovery.
    for endpoint in [Endpoint(ip: device.ip, scheme: "https", port: nil),
                     Endpoint(ip: device.ip, scheme: "http", port: nil),
                     Endpoint(ip: device.ip, scheme: "https", port: 4443)] {
        for cmd in ["getStatusEx", "getStatus"] {
            guard let reply = try? await command(endpoint, cmd) else { break }
            let j = json(reply)
            let name = ["DeviceName", "deviceName", "name"].map { str(j, $0).trimmingCharacters(in: .whitespacesAndNewlines) }.first { !$0.isEmpty }
            if let name = name { result.name = String(name.prefix(100)); return result }
        }
    }
    return result
}
private func discover() -> [DiscoveredDevice] {
    let fd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
    guard fd >= 0 else { return [] }
    defer { Darwin.close(fd) }
    var timeout = timeval(tv_sec: 0, tv_usec: 250000)
    _ = withUnsafePointer(to: &timeout) { setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, $0, socklen_t(MemoryLayout<timeval>.size)) }
    var target = sockaddr_in()
    target.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
    target.sin_family = sa_family_t(AF_INET); target.sin_port = UInt16(1900).bigEndian
    _ = "239.255.255.250".withCString { inet_pton(AF_INET, $0, &target.sin_addr) }
    let message = Array("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n".utf8)
    _ = message.withUnsafeBytes { bytes in
        withUnsafePointer(to: &target) { p in
            p.withMemoryRebound(to: sockaddr.self, capacity: 1) { sendto(fd, bytes.baseAddress, bytes.count, 0, $0, socklen_t(MemoryLayout<sockaddr_in>.size)) }
        }
    }
    var found: [String: DiscoveredDevice] = [:]
    let deadline = Date().addingTimeInterval(4)
    while Date() < deadline {
        var sender = sockaddr_in()
        var len = socklen_t(MemoryLayout<sockaddr_in>.size)
        var buffer = [UInt8](repeating: 0, count: 8192)
        let count = buffer.withUnsafeMutableBytes { bytes in
            withUnsafeMutablePointer(to: &sender) { p in
                p.withMemoryRebound(to: sockaddr.self, capacity: 1) { recvfrom(fd, bytes.baseAddress, bytes.count, 0, $0, &len) }
            }
        }
        guard count > 0 else { continue }
        let raw = String(decoding: buffer.prefix(count), as: UTF8.self)
        let response = raw.lowercased()
        guard response.hasPrefix("http/1."), response.contains("mediarenderer") || response.contains("wiim") || response.contains("linkplay") else { continue }
        var host = [CChar](repeating: 0, count: Int(INET_ADDRSTRLEN))
        _ = inet_ntop(AF_INET, &sender.sin_addr, &host, socklen_t(INET_ADDRSTRLEN))
        let ip = String(cString: host)
        if localIP(ip) {
            let location = raw.components(separatedBy: "\r\n").compactMap { line -> String? in
                guard let colon = line.firstIndex(of: ":"), line[..<colon].lowercased() == "location" else { return nil }
                return String(line[line.index(after: colon)...]).trimmingCharacters(in: .whitespacesAndNewlines)
            }.first
            if found[ip] == nil || found[ip]?.location == nil {
                found[ip] = DiscoveredDevice(ip: ip, location: location, name: "")
            }
        }
    }
    return found.values.sorted { $0.ip < $1.ip }
}
private struct Station: Identifiable {
    let name: String; let url: URL
    var id: String { name }
    var logo: String? {
        let names = ["DR P1":"drp1","DR P2":"drp2","DR P3":"drp3","DR P4 Syd":"drp4","DR P4 København":"drp4","DR P5":"drp5","DR P6 Beat":"drp6","DR P8 Jazz":"drp8","RADIO IIII":"radioiiii","Radio Als":"radioals","NOVA":"nova","Radio 100":"radio100","Radio Soft":"radiosoft","Pop FM":"popfm","myROCK":"myrock","Classic Rock":"classicrock","Classic FM":"classicfm","Skala FM":"skalafm","Julekanalen":"julekanalen","Deutschlandfunk":"deutschlandfunk","1LIVE":"wdr1live","WDR 3":"wdr3","WDR 4":"wdr4","WDR 5":"wdr5","COSMO":"cosmo","France Inter":"franceinter","franceinfo":"franceinfo","France Musique":"francemusique","France Culture":"franceculture","FIP":"fip","Mouv'":"mouv","NPO Radio 1":"nporadio1","NPO Radio 2":"nporadio2","Radio Swiss Pop":"radioswisspop","Radio Swiss Jazz":"radioswissjazz","Radio Swiss Classic":"radioswissclassic"]
        return names[name]
    }
    static let all: [Station] = {
        guard let file = Bundle.main.url(forResource: "radio", withExtension: "txt"),
              let text = try? String(contentsOf: file, encoding: .utf8) else { return [] }
        return text.split(whereSeparator: \.isNewline).compactMap { line in
            let parts = line.split(separator: "|", maxSplits: 1)
            guard parts.count == 2, let url = URL(string: String(parts[1])), url.scheme == "https", url.host != nil else { return nil }
            return Station(name: String(parts[0]), url: url)
        }
    }()
}
@MainActor private final class Player: ObservableObject {
    @Published var output = "Apple TV"
    @Published var ip = UserDefaults.standard.string(forKey: "wiim.lastIP") ?? ""
    @Published var candidates: [DiscoveredDevice] = []
    @Published var status = "Vælg en radiostation eller find din WiiM"
    @Published var title = "Home Audio Player"
    @Published var volume = 0
    @Published var scanning = false
    @Published var busy = false
    @Published var favoriteOnly = false
    @Published var favorites = Set(UserDefaults.standard.stringArray(forKey: "radio.favorites") ?? [])
    private var endpoint: Endpoint?
    private var av: AVPlayer?
    private var current: Station?
    func scan() {
        guard !scanning else { return }; scanning = true; status = "Søger på lokalnettet …"
        Task {
            let result = await Task.detached(priority: .userInitiated) { discover() }.value
            candidates = result
            status = result.isEmpty ? "Ingen enheder fundet. Indtast WiiM's IP-adresse manuelt." : "Henter enhedsnavne …"
            // Resolve in small batches; show IPs immediately while names arrive.
            for start in stride(from: 0, to: result.count, by: 6) {
                let batch = Array(result[start..<min(start + 6, result.count)])
                await withTaskGroup(of: DiscoveredDevice.self) { group in
                    for device in batch { group.addTask { await resolveName(device) } }
                    for await device in group {
                        if let index = candidates.firstIndex(where: { $0.ip == device.ip }),
                           candidates[index].name.isEmpty {
                            candidates[index] = device
                        }
                    }
                }
            }
            scanning = false
            if !busy && endpoint == nil && !result.isEmpty { status = "Vælg en enhed for at oprette forbindelse." }
        }
    }
    func connect(_ address: String) {
        guard !busy else { return }
        guard localIP(address) else { status = "Indtast en lokal IPv4-adresse."; return }
        busy = true; status = "Forbinder til \(address) …"
        Task {
            defer { busy = false }
            for e in [Endpoint(ip: address, scheme: "https", port: nil), Endpoint(ip: address, scheme: "https", port: 4443), Endpoint(ip: address, scheme: "http", port: nil)] {
                for cmd in ["getStatusEx", "getStatus"] {
                    guard let reply = try? await command(e, cmd, pairing: true) else { break }
                    let j = json(reply)
                    let name = ["DeviceName", "deviceName", "name"].map { str(j, $0).trimmingCharacters(in: .whitespacesAndNewlines) }.first { !$0.isEmpty } ?? ""
                    let model = (["project","project_build_name","brand","hardware"].map { str(j,$0) }.joined(separator:" ") + " " + name).lowercased()
                    let id = str(j,"uuid") + str(j,"UUID")
                    let compatible = (model.contains("wiim") || model.contains("linkplay") || model.contains("muzo")) && (!id.isEmpty || j["firmware"] != nil || j["project"] != nil)
                    guard compatible || (!id.isEmpty && j["firmware"] != nil && !name.isEmpty && j["project"] != nil) else { continue }
                    av?.pause(); av = nil; current = nil; endpoint = e; ip = address
                    let discoveredName = candidates.first(where: { $0.ip == address })?.name ?? ""
                    output = !name.isEmpty ? name : (!discoveredName.isEmpty ? discoveredName : "WiiM \(address)")
                    if let index = candidates.firstIndex(where: { $0.ip == address }) {
                        candidates[index].name = output
                    }
                    UserDefaults.standard.set(address, forKey: "wiim.lastIP")
                    status = "Forbundet"; title = output
                    return
                }
            }
            status = "Ingen kompatibel WiiM fundet på \(address)."
        }
    }
    func useTV() {
        guard !busy else { return }
        endpoint = nil; current = nil; output = "Apple TV"; status = "Lydudgang: Apple TV"; title = "Home Audio Player"
    }
    func remote(_ cmd: String, station: Station? = nil) {
        guard let e = endpoint, !busy else { return }
        busy = true
        Task {
            defer { busy = false }
            do {
                let r = try await command(e, cmd)
                guard r.uppercased() == "OK" || str(json(r),"status").uppercased() == "OK" else { status = "WiiM afviste kommandoen"; return }
                if let station = station { current = station; title = station.name }
                status = "Kommando sendt"
            } catch { status = "WiiM svarer ikke" }
        }
    }
    func play(_ s: Station) {
        guard !busy else { return }
        if endpoint != nil { remote("setPlayerCmd:play:" + s.url.absoluteString, station: s); return }
        av?.pause()
        try? AVAudioSession.sharedInstance().setCategory(.playback)
        try? AVAudioSession.sharedInstance().setActive(true)
        av = AVPlayer(url: s.url); av?.play(); current = s; title = s.name; status = "Starter radio …"
    }
    func toggle() {
        if endpoint != nil { remote("setPlayerCmd:onepause"); return }
        guard let av = av else { return }
        if av.timeControlStatus == .paused { av.play() } else { av.pause() }
    }
    func stop() {
        if endpoint != nil { remote("setPlayerCmd:stop"); return }
        av?.pause(); av = nil; status = "Stoppet"
    }
    func changeVolume(_ delta: Int) {
        guard endpoint != nil else { status = "Brug fjernbetjeningens lydstyrkeknapper til Apple TV"; return }
        remote("setPlayerCmd:vol:\(max(0,min(100,volume + delta)))")
    }
    func poll() async {
        if let e = endpoint, !busy {
            guard let reply = try? await command(e,"getPlayerStatus"), endpoint == e, !busy else { return }
            let j = json(reply)
            if let v = Int(str(j,"vol")) { volume = max(0,min(100,v)) }
            let t = decodeTitle(str(j,"Title"))
            if !t.isEmpty { title = t }
            let state = str(j,"status")
            if !state.isEmpty { status = ["play":"Afspiller","playing":"Afspiller","pause":"Pause","stop":"Stoppet"][state] ?? state }
        } else if let av = av {
            if av.currentItem?.status == .failed { status = "Radiostream kunne ikke afspilles" }
            else if av.timeControlStatus == .playing { status = "Afspiller" }
            else if av.timeControlStatus == .paused { status = "Pause" }
            else { status = "Indlæser …" }
        }
    }
    func favorite() {
        guard let s = current else { return }
        if favorites.contains(s.name) { favorites.remove(s.name) } else { favorites.insert(s.name) }
        UserDefaults.standard.set(favorites.sorted(), forKey: "radio.favorites")
    }
}
@main struct HomeAudioPlayerTV: App {
    var body: some Scene { WindowGroup { HomeView() } }
}
private struct HomeView: View {
    @StateObject private var player = Player()
    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Home Audio Player").font(.largeTitle.bold())
                    Text("Unofficial controller for WiiM devices").font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                VStack(alignment: .trailing) {
                    Text(player.output).font(.headline)
                    Text(player.status).font(.caption).lineLimit(2)
                }
            }
            HStack(spacing: 18) {
                Button("Find WiiM") { player.scan() }.disabled(player.scanning || player.busy)
                Button("Apple TV") { player.useTV() }.disabled(player.busy)
                TextField("WiiM IP-adresse", text: $player.ip).frame(width: 350)
                Button("Forbind") { player.connect(player.ip.trimmingCharacters(in: .whitespacesAndNewlines)) }.disabled(player.busy)
            }
            if !player.candidates.isEmpty {
                ScrollView(.horizontal) {
                    HStack(spacing: 24) {
                        ForEach(player.candidates) { device in
                            Button { player.connect(device.ip) } label: {
                                VStack(alignment: .leading, spacing: 5) {
                                    Text(device.name.isEmpty ? "Medieafspiller" : device.name).font(.headline)
                                    Text(device.ip).font(.caption).foregroundStyle(.secondary)
                                }.padding(8)
                            }.disabled(player.busy)
                        }
                    }.padding(12)
                }
            }
            HStack(spacing: 22) {
                VStack(alignment: .leading, spacing: 8) {
                    Text(player.title).font(.title2.bold()).lineLimit(2)
                    Text("WiiM lydstyrke: \(player.volume)%").font(.caption)
                }.frame(maxWidth: 450, alignment: .leading)
                Button("Afspil / pause") { player.toggle() }.disabled(player.busy)
                Button("Stop") { player.stop() }.disabled(player.busy)
                Button("−") { player.changeVolume(-5) }.disabled(player.busy)
                Button("+") { player.changeVolume(5) }.disabled(player.busy)
                Button("★") { player.favorite() }
            }
            HStack {
                Text("Internetradio").font(.title3.bold())
                Spacer()
                Button(player.favoriteOnly ? "Vis alle" : "Vis favoritter") { player.favoriteOnly.toggle() }
            }
            ScrollView {
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 20), count: 5), spacing: 20) {
                    ForEach(Station.all.filter { !player.favoriteOnly || player.favorites.contains($0.name) }) { s in
                        Button { player.play(s) } label: {
                            VStack(spacing: 12) {
                                if let name = s.logo, let image = UIImage(named: name) {
                                    Image(uiImage: image).resizable().scaledToFit().frame(width: 140, height: 72)
                                } else {
                                    Image(systemName: "radio").font(.system(size: 48)).frame(height: 72)
                                }
                                Text((player.favorites.contains(s.name) ? "★ " : "") + s.name)
                                    .font(.caption).lineLimit(2).frame(maxWidth: .infinity)
                            }.frame(height: 138)
                        }.disabled(player.busy)
                    }
                }.padding(12)
            }
            Text("Udviklet af HDUUS i samarbejde med ChatGPT · tvOS 1.0.1 Beta").font(.caption2).foregroundStyle(.secondary)
        }.padding(45)
        .task {
            while !Task.isCancelled {
                await player.poll()
                try? await Task.sleep(nanoseconds: 3_000_000_000)
            }
        }
    }
}
