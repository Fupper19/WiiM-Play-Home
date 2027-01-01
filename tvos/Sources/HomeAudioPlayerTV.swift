// SPDX-License-Identifier: GPL-3.0-or-later
import SwiftUI
import AVFoundation
import MediaToolbox
import AudioToolbox
import AMSMB2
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
private func discover(mediaServers: Bool = false) -> [DiscoveredDevice] {
    let fd = Darwin.socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)
    guard fd >= 0 else { return [] }
    defer { Darwin.close(fd) }
    var timeout = timeval(tv_sec: 0, tv_usec: 250000)
    _ = withUnsafePointer(to: &timeout) { setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, $0, socklen_t(MemoryLayout<timeval>.size)) }
    var target = sockaddr_in()
    target.sin_len = UInt8(MemoryLayout<sockaddr_in>.size)
    target.sin_family = sa_family_t(AF_INET); target.sin_port = UInt16(1900).bigEndian
    _ = "239.255.255.250".withCString { inet_pton(AF_INET, $0, &target.sin_addr) }
    func sendQueries() {
        for type in (mediaServers ? ["urn:schemas-upnp-org:device:MediaServer:1","urn:schemas-upnp-org:service:ContentDirectory:1","ssdp:all"] : ["urn:schemas-upnp-org:device:MediaRenderer:1","ssdp:all","urn:schemas-upnp-org:service:AVTransport:1"]) {
    let message = Array("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: \(type)\r\n\r\n".utf8)
    _ = message.withUnsafeBytes { bytes in
        withUnsafePointer(to: &target) { p in
            p.withMemoryRebound(to: sockaddr.self, capacity: 1) { sendto(fd, bytes.baseAddress, bytes.count, 0, $0, socklen_t(MemoryLayout<sockaddr_in>.size)) }
        }
    }

        }
    }
    var found: [String: DiscoveredDevice] = [:]
    let deadline = Date().addingTimeInterval(8)
    var next = Date.distantPast
    while Date() < deadline {
        if Date() >= next { sendQueries(); next = Date().addingTimeInterval(2) }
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
        guard response.hasPrefix("http/1."), mediaServers ? (response.contains("mediaserver") || response.contains("contentdirectory")) : (response.contains("mediarenderer") || response.contains("avtransport") || response.contains("wiim") || response.contains("linkplay")) else { continue }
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
@MainActor private final class BonjourFinder: NSObject, NetServiceBrowserDelegate, NetServiceDelegate {
    private var browsers: [NetServiceBrowser] = []
    private var services: [NetService] = []
    private var report: ((DiscoveredDevice) -> Void)?
    func start(types: [String] = ["_airplay._tcp.", "_raop._tcp.", "_linkplay._tcp.", "_wiim._tcp."], _ report: @escaping (DiscoveredDevice) -> Void) {
        self.report = report
        for type in types {
            let b = NetServiceBrowser(); b.delegate = self; browsers.append(b)
            b.searchForServices(ofType: type, inDomain: "local.")
        }
    }
    func stop() {
        browsers.forEach { $0.stop(); $0.delegate = nil }
        services.forEach { $0.stop(); $0.delegate = nil }
        browsers.removeAll(); services.removeAll(); report = nil
    }
    func netServiceBrowser(_ browser: NetServiceBrowser, didFind service: NetService, moreComing: Bool) {
        guard services.count < 64 else { return }
        services.append(service); service.delegate = self; service.resolve(withTimeout: 5)
    }
    func netServiceDidResolveAddress(_ sender: NetService) {
        for data in sender.addresses ?? [] {
            guard data.count >= MemoryLayout<sockaddr_in>.size else { continue }
            var addr = sockaddr_in()
            _ = withUnsafeMutableBytes(of: &addr) { data.copyBytes(to: $0) }
            guard Int32(addr.sin_family) == AF_INET else { continue }
            var host = [CChar](repeating: 0, count: Int(INET_ADDRSTRLEN))
            _ = inet_ntop(AF_INET, &addr.sin_addr, &host, socklen_t(INET_ADDRSTRLEN))
            let ip = String(cString: host)
            guard localIP(ip) else { continue }
            let name = sender.name.replacingOccurrences(of: "^[0-9A-Fa-f]{12}@", with: "", options: .regularExpression)
            report?(DiscoveredDevice(ip:ip,location:nil,name:name))
        }
    }
}
private struct RoomMember: Identifiable {
    let ip: String
    let name: String
    var volume: Int
    var id: String { ip }
}
private struct DirectoryStation: Decodable {
    let name: String
    let url_resolved: String
}
private func accepted(_ reply: String) -> Bool {
    reply.uppercased() == "OK" || str(json(reply), "status").uppercased() == "OK"
}
private struct MediaServer: Identifiable {
    let name: String
    let ip: String
    let control: URL
    let service: String
    var id: String { control.absoluteString }
}
private struct MediaEntry: Identifiable {
    let id: String
    let name: String
    let folder: Bool
    var url: URL?
    var artist = ""
    var cover: URL?
}
private final class XMLFields: NSObject, XMLParserDelegate {
    var values: [String:String] = [:]
    private var stack: [String] = []
    private var text = ""
    var services: [[String:String]] = []
    private var currentService: [String:String]?
    func parser(_ parser:XMLParser,didStartElement elementName:String,namespaceURI:String?,qualifiedName:String?,attributes:[String:String]) {
        let n = elementName.components(separatedBy:":").last ?? elementName
        stack.append(n); text = ""
        if n == "service" { currentService = [:] }
    }
    func parser(_ parser:XMLParser,foundCharacters string:String) { if text.count < 2_000_000 { text += string } }
    func parser(_ parser:XMLParser,didEndElement elementName:String,namespaceURI:String?,qualifiedName:String?) {
        let n = elementName.components(separatedBy:":").last ?? elementName
        let v = text.trimmingCharacters(in:.whitespacesAndNewlines)
        if !v.isEmpty {
            if currentService != nil { currentService?[n] = v }
            else if values[n] == nil { values[n] = v }
        }
        if n == "service", let service = currentService { services.append(service); currentService = nil }
        if !stack.isEmpty { stack.removeLast() }; text = ""
    }
    func read(_ data:Data) -> Bool { let p = XMLParser(data:data); p.delegate = self; p.shouldResolveExternalEntities = false; return p.parse() }
}
private final class DIDLReader: NSObject, XMLParserDelegate {
    let base: URL
    var entries: [MediaEntry] = []
    private var current: MediaEntry?
    private var klass = ""
    private var audioResource = false
    private var text = ""
    init(base:URL) { self.base = base }
    func parser(_ parser:XMLParser,didStartElement elementName:String,namespaceURI:String?,qualifiedName:String?,attributes:[String:String]) {
        let n = elementName.components(separatedBy:":").last ?? elementName
        text = ""
        if n == "container" || n == "item" {
            current = MediaEntry(id:attributes["id"] ?? UUID().uuidString,name:"",folder:n == "container"); klass = ""
        }
        if n == "res" { audioResource = (attributes["protocolInfo"] ?? "").lowercased().contains(":audio/") }
    }
    func parser(_ parser:XMLParser,foundCharacters string:String) { if text.count < 8192 { text += string } }
    func parser(_ parser:XMLParser,didEndElement elementName:String,namespaceURI:String?,qualifiedName:String?) {
        let n = elementName.components(separatedBy:":").last ?? elementName
        let v = text.trimmingCharacters(in:.whitespacesAndNewlines)
        if n == "title", let item = current { current = MediaEntry(id:item.id,name:v,folder:item.folder,url:item.url,artist:item.artist,cover:item.cover) }
        if n == "artist" || n == "creator" { if current?.artist.isEmpty == true { current?.artist = v } }
        if n == "class" { klass = v }
        if n == "albumArtURI", let url = mediaURL(v,relativeTo:base), url.host == base.host { current?.cover = url }
        if n == "res", current?.url == nil, let url = mediaURL(v,relativeTo:base), url.host == base.host,
           audioResource || ["mp3","m4a","flac","aac","wav","aiff","ogg","opus","alac"].contains(url.pathExtension.lowercased()) { current?.url = url }
        if n == "item" || n == "container" {
            if let item = current, item.folder || (item.url != nil && (klass.isEmpty || klass.contains("audioItem"))) { entries.append(item) }
            current = nil
        }
        text = ""
    }
    func read(_ value:String) -> Bool { let p = XMLParser(data:Data(value.utf8)); p.delegate = self; p.shouldResolveExternalEntities = false; return p.parse() }
}
private final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session:URLSession,task:URLSessionTask,willPerformHTTPRedirection response:HTTPURLResponse,newRequest request:URLRequest,completionHandler:@escaping(URLRequest?)->Void) { completionHandler(nil) }
}
private func lanRequest(_ req:URLRequest) async throws -> Data {
    guard let host = req.url?.host, localIP(host) else { throw URLError(.badURL) }
    let config = URLSessionConfiguration.ephemeral
    config.timeoutIntervalForRequest = 7; config.timeoutIntervalForResource = 10
    config.connectionProxyDictionary = [:]
    let session = URLSession(configuration:config,delegate:NoRedirect(),delegateQueue:nil)
    defer { session.finishTasksAndInvalidate() }
    let (data,response) = try await session.data(for:req)
    guard let http = response as? HTTPURLResponse,(200..<300).contains(http.statusCode), data.count <= 4_000_000 else { throw URLError(.badServerResponse) }
    return data
}
private func serverFrom(_ d:DiscoveredDevice) async -> MediaServer? {
    guard let location = d.location,let url = mediaURL(location),url.host == d.ip else { return nil }
    guard let data = try? await lanRequest(URLRequest(url:url)) else { return nil }
    let fields = XMLFields(); guard fields.read(data) else { return nil }
    for service in fields.services {
        let type = service["serviceType"] ?? ""
        guard type.hasPrefix("urn:schemas-upnp-org:service:ContentDirectory:"), let path = service["controlURL"],
              let control = mediaURL(path,relativeTo:url),control.host == d.ip else { continue }
        return MediaServer(name:fields.values["friendlyName"] ?? d.ip,ip:d.ip,control:control,service:type)
    }
    return nil
}
private func xmlEscape(_ s:String) -> String {
    s.replacingOccurrences(of:"&",with:"&amp;").replacingOccurrences(of:"<",with:"&lt;").replacingOccurrences(of:">",with:"&gt;").replacingOccurrences(of:"\"",with:"&quot;").replacingOccurrences(of:"'",with:"&apos;")
}
private func browseServer(_ server:MediaServer,_ id:String,_ offset:Int) async throws -> ([MediaEntry],Int,Int) {
    var req = URLRequest(url:server.control)
    req.httpMethod = "POST"
    req.setValue("text/xml; charset=utf-8",forHTTPHeaderField:"Content-Type")
    req.setValue("\""+server.service+"#Browse\"",forHTTPHeaderField:"SOAPACTION")
    let body = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:Browse xmlns:u=\""+xmlEscape(server.service)+"\"><ObjectID>"+xmlEscape(id)+"</ObjectID><BrowseFlag>BrowseDirectChildren</BrowseFlag><Filter>*</Filter><StartingIndex>\(offset)</StartingIndex><RequestedCount>150</RequestedCount><SortCriteria></SortCriteria></u:Browse></s:Body></s:Envelope>"
    req.httpBody = Data(body.utf8)
    let data = try await lanRequest(req), fields = XMLFields()
    guard fields.read(data),let value = fields.values["Result"] else { throw URLError(.cannotParseResponse) }
    let didl = DIDLReader(base:server.control); guard didl.read(value) else { throw URLError(.cannotParseResponse) }
    let count = max(0,Int(fields.values["NumberReturned"] ?? "") ?? didl.entries.count)
    let total = max(count,Int(fields.values["TotalMatches"] ?? "") ?? count)
    return (didl.entries,count,total)
}
private struct TVRenderer: Equatable {
    let name:String
    let ip:String
    let av:MediaServer
    let audio:MediaServer?
    static func ==(a:TVRenderer,b:TVRenderer) -> Bool { a.av.control == b.av.control }
    static func find(_ d:DiscoveredDevice) async -> TVRenderer? {
        guard let loc = d.location,let base = mediaURL(loc),base.host == d.ip,
              let data = try? await lanRequest(URLRequest(url:base)) else { return nil }
        let fields = XMLFields()
        guard fields.read(data) else { return nil }
        func service(_ kind:String) -> MediaServer? {
            for s in fields.services {
                guard let type = s["serviceType"], type.hasPrefix("urn:schemas-upnp-org:service:"+kind+":"),
                      Int(type.split(separator:":").last ?? "") != nil,
                      let path = s["controlURL"],let url = mediaURL(path,relativeTo:base),url.host == d.ip else { continue }
                return MediaServer(name:fields.values["friendlyName"] ?? d.ip,ip:d.ip,control:url,service:type)
            }
            return nil
        }
        guard let av = service("AVTransport") else { return nil }
        return TVRenderer(name:av.name,ip:d.ip,av:av,audio:service("RenderingControl"))
    }
    @discardableResult func send(_ action:String,_ args:String = "",volume:Bool = false) async throws -> [String:String] {
        let target:MediaServer
        if volume {
            guard let audio = audio else { throw URLError(.unsupportedURL) }
            target = audio
        } else { target = av }
        var req = URLRequest(url:target.control)
        req.httpMethod = "POST"
        req.setValue("text/xml; charset=\"utf-8\"",forHTTPHeaderField:"Content-Type")
        req.setValue("\"\(target.service)#\(action)\"",forHTTPHeaderField:"SOAPACTION")
        let body = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:\(action) xmlns:u=\"\(xmlEscape(target.service))\"><InstanceID>0</InstanceID>\(args)</u:\(action)></s:Body></s:Envelope>"
        req.httpBody = Data(body.utf8)
        let data = try await lanRequest(req)
        let fields = XMLFields()
        guard fields.read(data), fields.values["errorCode"] == nil else { throw URLError(.badServerResponse) }
        return fields.values
    }
    func play(_ url:URL,_ title:String,_ artist:String,_ art:URL?) async throws {
        guard mediaURL(url.absoluteString) != nil else { throw URLError(.badURL) }
        let uri = xmlEscape(url.absoluteString)
        let image = art.map { "<upnp:albumArtURI>"+xmlEscape($0.absoluteString)+"</upnp:albumArtURI>" } ?? ""
        let mime = ["flac":"audio/flac","m4a":"audio/mp4","wav":"audio/wav","aac":"audio/aac","m3u8":"application/vnd.apple.mpegurl"][url.pathExtension.lowercased()] ?? "audio/mpeg"
        let meta = "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\"><item id=\"1\" parentID=\"0\" restricted=\"1\"><dc:title>\(xmlEscape(title))</dc:title><upnp:artist>\(xmlEscape(artist))</upnp:artist>\(image)<upnp:class>object.item.audioItem.musicTrack</upnp:class><res protocolInfo=\"http-get:*:\(mime):*\">\(uri)</res></item></DIDL-Lite>"
        let arg = "<CurrentURI>\(uri)</CurrentURI>"
        do { try await send("SetAVTransportURI",arg+"<CurrentURIMetaData>\(xmlEscape(meta))</CurrentURIMetaData>") }
        catch { try await send("SetAVTransportURI",arg+"<CurrentURIMetaData></CurrentURIMetaData>") }
        try await send("Play","<Speed>1</Speed>")
    }
    func seek(_ seconds:Double) async throws {
        let n = Int(seconds)
        let time = String(format:"%02d:%02d:%02d",n/3600,(n/60)%60,n%60)
        try await send("Seek","<Unit>REL_TIME</Unit><Target>\(time)</Target>")
    }
    static func seconds(_ time:String?) -> Double {
        guard let s = time else { return 0 }
        let parts = s.split(separator:":").compactMap{ Double($0) }
        guard parts.count == 3 else { return 0 }
        let n = parts[0]*3600+parts[1]*60+parts[2]
        return n.isFinite && n >= 0 && n < 8640000 ? n : 0
    }
}
private struct SMBEntry: Identifiable {
    let name: String
    let path: String
    let folder: Bool
    let size: Int64
    var id: String { path }
}
@MainActor private final class NetworkMusic: ObservableObject {
    @Published var servers: [MediaServer] = []
    @Published var smbHosts: [DiscoveredDevice] = []
    @Published var entries: [MediaEntry] = []
    @Published var shares: [String] = []
    @Published var files: [SMBEntry] = []
    @Published var busy = false
    @Published var message = ""
    @Published var selected: MediaServer?
    @Published var smbShare = ""
    @Published var folderName = ""
    @Published var canLoadMore = false
    private var folders: [(id:String,name:String)] = []
    private var offset = 0
    private var smbFolders: [String] = []
    private let finder = BonjourFinder()
    private var smb: SMB2Manager?
    var smbConnected: Bool { smb != nil }
    var canBack: Bool { folders.count > 1 || smbFolders.count > 1 }
    func scan() {
        guard !busy else { return }; busy = true; message = "Søger efter musikservere …"
        servers = []; smbHosts = []
        finder.stop()
        finder.start(types:["_smb._tcp."]) { [weak self] d in
            guard let self = self,!self.smbHosts.contains(where:{$0.ip == d.ip}) else { return }
            self.smbHosts.append(d)
        }
        Task {
            let found = await Task.detached(priority:.userInitiated) { discover(mediaServers:true) }.value
            await withTaskGroup(of:MediaServer?.self) { group in
                for d in found.prefix(32) { group.addTask { await serverFrom(d) } }
                for await server in group { if let server = server, !servers.contains(where:{$0.id == server.id}) { servers.append(server) } }
            }
            finder.stop(); busy = false; message = "\(servers.count) DLNA · \(smbHosts.count) SMB"
        }
    }
    func select(_ server:MediaServer) {
        guard !busy else { return }; smb = nil; smbShare = ""; smbFolders = []; files = []; shares = []
        selected = server; folders = [("0",server.name)]; loadFolder()
    }
    func open(_ item:MediaEntry) { guard item.folder,!busy else { return }; folders.append((item.id,item.name)); loadFolder() }
    func back() {
        guard !busy else { return }
        if selected != nil, folders.count > 1 { folders.removeLast(); loadFolder() }
        else if smbFolders.count > 1 { smbFolders.removeLast(); loadSMB() }
    }
    func loadFolder(append:Bool = false) {
        guard !busy,let server = selected,let folder = folders.last else { return }
        busy = true; folderName = folder.name
        if !append { offset = 0; entries = []; canLoadMore = false }
        Task {
            defer { busy = false }
            do {
                let (items,count,total) = try await browseServer(server,folder.id,offset)
                let ids = Set(entries.map(\.id)); entries += items.filter{!ids.contains($0.id)}
                offset += count; canLoadMore = count > 0 && offset < total
                message = entries.isEmpty ? "Ingen musik eller mapper" : "\(entries.count) elementer"
            } catch { message = "Mappen kunne ikke åbnes" }
        }
    }
    func login(_ host:String,_ user:String,_ password:String) {
        guard !busy else { return }
        let h = host.trimmingCharacters(in:.whitespacesAndNewlines)
        guard localIP(h) || h.hasSuffix(".local"), h.range(of:"^[A-Za-z0-9.-]+$",options:.regularExpression) != nil,
              let url = URL(string:"smb://"+h), let client = SMB2Manager(url:url,credential:URLCredential(user:user.isEmpty ? "guest":user,password:password,persistence:.none)) else { message = "Brug lokal IP eller .local-værtsnavn"; return }
        client.timeout = 10; busy = true; selected = nil; entries = []; folders = []; smbShare = ""; files = []; shares = []
        Task {
            defer { busy = false }
            do { shares = try await client.listShares().map(\.name); smb = client; message = "\(shares.count) delte mapper" }
            catch { smb = nil; message = "SMB-forbindelse afvist eller utilgængelig" }
        }
    }
    func selectShare(_ share:String) {
        guard !busy,let client = smb,!share.isEmpty,!share.contains("/"),!share.contains("\\") else { return }
        busy = true
        Task {
            do {
                if !smbShare.isEmpty { try? await client.disconnectShare() }
                try await client.connectShare(name:share); smbShare = share; smbFolders = ["/"]; busy = false; loadSMB()
            } catch { busy = false; message = "Delt mappe kunne ikke åbnes" }
        }
    }
    func openSMB(_ entry:SMBEntry) { guard entry.folder,!busy else { return }; smbFolders.append(entry.path); loadSMB() }
    func loadSMB() {
        guard !busy,let client = smb,let path = smbFolders.last else { return }
        busy = true; folderName = smbShare+path; files = []
        Task {
            defer { busy = false }
            do {
                let rows = try await client.contentsOfDirectory(atPath:path)
                files = rows.compactMap { row -> SMBEntry? in
                    guard let name = row[.nameKey] as? String,!name.isEmpty,name != ".",name != "..",!name.contains("/"),!name.contains("\\") else { return nil }
                    let type = row[.fileResourceTypeKey] as? URLFileResourceType
                    let folder = type == .directory
                    guard folder || (type == .regular && ["mp3","m4a","flac","aac","wav","aiff","alac","ogg","opus"].contains((name as NSString).pathExtension.lowercased())) else { return nil }
                    let full = path.hasSuffix("/") ? path+name : path+"/"+name
                    let size = (row[.fileSizeKey] as? NSNumber)?.int64Value ?? 0
                    return SMBEntry(name:name,path:full,folder:folder,size:size)
                }.sorted { if $0.folder != $1.folder { return $0.folder }; return $0.name.localizedStandardCompare($1.name) == .orderedAscending }
                message = "\(files.count) elementer"
            } catch { message = "SMB-mappen kunne ikke åbnes" }
        }
    }
    func download(_ entry:SMBEntry,play:@escaping(URL)->Void) {
        guard !busy,let client = smb,!entry.folder,entry.size > 0,entry.size <= 150_000_000 else { message = "SMB-fil skal være under 150 MB"; return }
        busy = true; message = "Henter musik …"
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("homeaudio-"+UUID().uuidString).appendingPathExtension((entry.name as NSString).pathExtension)
        Task {
            defer { busy = false }
            do {
                try await client.downloadItem(atPath:entry.path,to:url,progress:{ bytes,total in bytes <= 150_000_000 && total <= 150_000_000 })
                let size = (try FileManager.default.attributesOfItem(atPath:url.path)[.size] as? NSNumber)?.int64Value ?? 0
                guard size == entry.size else { throw URLError(.cannotDecodeContentData) }
                message = ""; play(url)
            } catch { try? FileManager.default.removeItem(at:url); message = "Musikfil kunne ikke hentes" }
        }
    }
}
private struct MusicTrack: Identifiable, Codable, Equatable {
    var id = UUID()
    let name: String
    let url: URL
    var artist: String? = nil
    var art: URL? = nil
}
private struct MusicList: Identifiable, Codable {
    var id = UUID()
    let name: String
    let tracks: [MusicTrack]
}
private struct EQBand: Identifiable, Equatable {
    let name: String
    let frequency: Int
    var value: Double
    var id: String { name }
}
private let eqPlugin = "http://moddevices.com/plugins/caps/Eq10HP"
private func readBands(_ e: Endpoint) async throws -> (String,[EQBand]) {
    let j = json(try await command(e,"EQGetLV2BandEx:"+eqPlugin))
    guard str(j,"status").uppercased() == "OK", str(j,"pluginURI") == eqPlugin,
          str(j,"channelMode") == "Stereo", !str(j,"source_name").isEmpty,
          let raw = j["EQBand"] as? [[String:Any]] else { throw URLError(.badServerResponse) }
    var seen = Set<String>()
    let allowed = [31,63,125,250,500,1000,2000,4000,8000,16000]
    let bands = raw.compactMap { row -> EQBand? in
        let n = str(row,"param_name").lowercased()
        guard n.hasPrefix("band"), seen.insert(n).inserted, let value = Double(str(row,"value")), value.isFinite, abs(value) <= 12.01 else { return nil }
        let number = n.dropFirst(4).replacingOccurrences(of:"khz",with:"").replacingOccurrences(of:"hz",with:"")
        guard let f = Double(number), f.isFinite, f > 0, f <= 16000 else { return nil }
        let hz = f * (n.hasSuffix("khz") ? 1000 : 1)
        guard hz <= 16000, allowed.contains(Int(hz)) else { return nil }
        return EQBand(name:str(row,"param_name"),frequency:Int(hz),value:value)
    }.sorted { $0.frequency < $1.frequency }
    guard !bands.isEmpty else { throw URLError(.badServerResponse) }
    return (str(j,"source_name"),bands)
}
private func mediaURL(_ raw:String, relativeTo base:URL? = nil) -> URL? {
    guard let url = URL(string:raw.trimmingCharacters(in:.whitespacesAndNewlines),relativeTo:base)?.absoluteURL,
          ["http","https"].contains(url.scheme?.lowercased() ?? ""), let host = url.host, !host.isEmpty,
          url.user == nil, url.password == nil else { return nil }
    return url
}
private func parseM3U(_ text:String,base:URL) -> [MusicTrack] {
    var result: [MusicTrack] = []
    var pending = ""
    if text.contains("#EXT-X-") { return [MusicTrack(name:base.deletingPathExtension().lastPathComponent,url:base)] }
    for raw in text.components(separatedBy:.newlines) {
        let line = raw.trimmingCharacters(in:.whitespacesAndNewlines)
        if line.hasPrefix("#EXTINF:"), let comma = line.firstIndex(of:",") { pending = String(line[line.index(after:comma)...]); continue }
        if line.isEmpty || line.hasPrefix("#") { continue }
        if let url = mediaURL(line,relativeTo:base) {
            let name = pending.isEmpty ? url.deletingPathExtension().lastPathComponent : pending
            result.append(MusicTrack(name:String(name.prefix(160)),url:url))
        }
        pending = ""
        if result.count >= 500 { break }
    }
    return result
}
private final class AudioMeter {
    private let lock = NSLock()
    private var sample = MeterReadout()
    private var stamp = Date.distantPast
    var format = AudioStreamBasicDescription()
    func consume(_ buffers: UnsafeMutablePointer<AudioBufferList>,frames:Int) {
        guard format.mFormatID == kAudioFormatLinearPCM,
              format.mFormatFlags & kAudioFormatFlagIsFloat != 0,format.mBitsPerChannel == 32,frames > 0,
              frames >= 24,lock.try() else { return }
        defer { lock.unlock() }
        var energy: Float = 0, peak: Float = 0
        var lanes = 0
        for buffer in UnsafeMutableAudioBufferListPointer(buffers) {
            guard let raw = buffer.mData else { continue }
            let channels = max(1,Int(buffer.mNumberChannels))
            let count = min(Int(buffer.mDataByteSize)/4,frames*channels)
            guard count >= 24 else { continue }
            let samples = raw.assumingMemoryBound(to:Float.self)
            for i in 0..<24 {
                let lo = i*count/24, hi = (i+1)*count/24
                var block:Float = 0
                for j in lo..<hi {
                    let v = samples[j]
                    if v.isFinite { block += v*v; peak = max(peak,abs(v)) }
                }
                energy += block
                let level = min(1,sqrt(block/Float(hi-lo))*3)
                sample.bins[i] = max(level,sample.bins[i]*(lanes == 0 ? 0.62 : 1))
            }
            lanes += count
        }
        guard lanes>0 else { return }
        let dt = Float(frames)/max(1,Float(format.mSampleRate))
        let rms = sqrt(energy/Float(lanes))
        sample.rms += (rms-sample.rms)*(1-exp(-dt/0.1))
        sample.peak = max(peak,sample.peak*exp(-dt/0.33))
        stamp = Date()
    }
    func snapshot() -> MeterReadout? {
        lock.lock(); defer { lock.unlock() }
        return Date().timeIntervalSince(stamp) < 0.8 ? sample : nil
    }
}
@MainActor private func attachMeter(_ meter:AudioMeter,to item:AVPlayerItem) async {
    guard let track = try? await item.asset.loadTracks(withMediaType:.audio).first else { return }
    let retained = Unmanaged.passRetained(meter)
    var callbacks = MTAudioProcessingTapCallbacks(
        version:kMTAudioProcessingTapCallbacksVersion_0,
        clientInfo:retained.toOpaque(),
        init:{ _,info,storage in storage.pointee = info },
        finalize:{ tap in Unmanaged<AudioMeter>.fromOpaque(MTAudioProcessingTapGetStorage(tap)).release() },
        prepare:{ tap,_,format in Unmanaged<AudioMeter>.fromOpaque(MTAudioProcessingTapGetStorage(tap)).takeUnretainedValue().format = format.pointee },
        unprepare:{ _ in },
        process:{ tap,frames,_,buffer,framesOut,flagsOut in
            let status = MTAudioProcessingTapGetSourceAudio(tap,frames,buffer,flagsOut,nil,framesOut)
            if status == noErr { Unmanaged<AudioMeter>.fromOpaque(MTAudioProcessingTapGetStorage(tap)).takeUnretainedValue().consume(buffer,frames:Int(framesOut.pointee)) }
        })
    var tap: Unmanaged<MTAudioProcessingTap>?
    let result = MTAudioProcessingTapCreate(kCFAllocatorDefault,&callbacks,kMTAudioProcessingTapCreationFlag_PreEffects,&tap)
    guard result == noErr,let tap = tap else { retained.release(); return }
    let parameters = AVMutableAudioMixInputParameters(track:track)
    parameters.audioTapProcessor = tap.takeRetainedValue()
    let mix = AVMutableAudioMix(); mix.inputParameters = [parameters]
    item.audioMix = mix
}
private final class RadioMetadata: NSObject, AVPlayerItemMetadataOutputPushDelegate {
    let report: (String,String) -> Void
    init(_ report:@escaping(String,String)->Void) { self.report = report }
    func metadataOutput(_ output:AVPlayerItemMetadataOutput,didOutputTimedMetadataGroups groups:[AVTimedMetadataGroup],from track:AVPlayerItemTrack?) {
        var title = "",artist = ""
        for item in groups.flatMap(\.items) {
            let key = (item.identifier?.rawValue ?? "")+" "+String(describing:item.key ?? "" as NSString)
            let lower = key.lowercased()
            let value = item.stringValue?.trimmingCharacters(in:.whitespacesAndNewlines) ?? ""
            if lower.contains("artist") || lower.contains("tpe1") { artist = value }
            if lower.contains("title") || lower.contains("tit2") || lower.contains("streamtitle") { title = value }
        }
        if !title.isEmpty || !artist.isEmpty { report(title,artist) }
    }
}
private struct Station: Identifiable {
    let name: String; let url: URL
    var id: String { name }
    var logo: String? {
        let names = ["DR P1":"drp1","DR P2":"drp2","DR P3":"drp3","DR P4 Syd":"drp4","DR P4 København":"drp4","DR P5":"drp5","DR P6 Beat":"drp6","DR P8 Jazz":"drp8","RADIO IIII":"radioiiii","Radio Als":"radioals","NOVA":"nova","Radio 100":"radio100","Radio Soft":"radiosoft","Pop FM":"popfm","myROCK":"myrock","Classic Rock":"classicrock","Classic FM":"classicfm","Skala FM":"skalafm","Julekanalen":"julekanalen","Deutschlandfunk":"deutschlandfunk","1LIVE":"wdr1live","WDR 3":"wdr3","WDR 4":"wdr4","WDR 5":"wdr5","COSMO":"cosmo","France Inter":"franceinter","franceinfo":"franceinfo","France Musique":"francemusique","France Culture":"franceculture","FIP":"fip","Mouv'":"mouv","NPO Radio 1":"nporadio1","NPO Radio 2":"nporadio2","Radio Swiss Pop":"radioswisspop","Radio Swiss Jazz":"radioswissjazz","Radio Swiss Classic":"radioswissclassic"]
        let soma = ["SomaFM Groove Salad":"somagroovesalad","SomaFM Drone Zone":"somadronezone","SomaFM Secret Agent":"somasecretagent","SomaFM Groove Salad Classic":"somagsclassic","SomaFM Space Station":"somaspacestation","SomaFM Lush":"somalush"]
        return names[name] ?? soma[name]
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
    var currentStation: Station? { current }
    var connected: Bool { endpoint != nil }
    @Published var artist = ""
    @Published var cover: UIImage?
    @Published var waveMeter = AudioMeter()
    @Published var radioSong = ""
    @Published var radioArtist = ""
    @Published var mirrorEnabled = UserDefaults.standard.object(forKey:"tv.mirrorAudio") as? Bool ?? true
    private var mirror: AVPlayer?
    private var metadataDelegate: RadioMetadata?
    private var audioTask: Task<Void,Never>?
    private var temporaryMusic: URL?
    private var radioTask: Task<Void,Never>?
    private var searchTask: Task<Void,Never>?
    private var songID = ""
    private var artRetry = Date.distantPast
    private var onlineCover = false
    private var pendingArt: URL?
    private var drExpiry = Date.distantPast
    private var sequence: [MusicTrack] = []
    private var sequenceIndex: Int?
    @Published var shuffle = UserDefaults.standard.bool(forKey:"music.shuffle")
    @Published var repeatMode = UserDefaults.standard.integer(forKey:"music.repeat")
    @Published var quality = ""
    @Published var inputSource = ""
    @Published var balance: Int?
    func toggleShuffle() { shuffle.toggle(); UserDefaults.standard.set(shuffle,forKey:"music.shuffle") }
    func cycleRepeat() { repeatMode = (repeatMode+1)%3; UserDefaults.standard.set(repeatMode,forKey:"music.repeat") }
    private var radioNavigation:[Station] {
        let list = allStations + directory.filter{ d in !allStations.contains(where:{$0.url == d.url || $0.name == d.name}) }
        if let s = current,!list.contains(where:{$0.url == s.url}) { return list+[s] }
        return list
    }
    var previousAvailable: Bool {
        if current != nil { return radioNavigation.count > 1 }
        if let n = sequenceIndex ?? queueIndex { return n > 0 || repeatMode == 1 || (shuffle && (sequenceIndex != nil ? sequence.count : queue.count)>1) }
        return connected && queueTrack == nil
    }
    var nextAvailable: Bool {
        if current != nil { return radioNavigation.count > 1 }
        if let n = sequenceIndex { return n+1 < sequence.count || repeatMode == 1 || (shuffle && sequence.count>1) }
        if let n = queueIndex { return n+1 < queue.count || repeatMode == 1 || (shuffle && queue.count>1) }
        return connected && queueTrack == nil
    }
    var audible: Bool {
        if let av = av { return av.rate > 0 && av.currentItem?.status != .failed }
        return lastRemoteState == "play" || lastRemoteState == "playing" || mirror?.rate == 1
    }
    private func searchArt(_ performer:String,_ song:String, fallback:URL? = nil) {
        let key = RadioArt.key(performer)+"|"+RadioArt.key(song)
        let changed = key != songID
        if changed {
            songID = key; searchTask?.cancel(); artTask?.cancel()
            artRetry = .distantPast; onlineCover = false; pendingArt = nil
            if current != nil || remoteOutput { lastArtURL = ""; cover = nil }
        }
        if let url = fallback { pendingArt = url; if cover == nil && !onlineCover { updateArtwork(url) } }
        guard !performer.isEmpty,!song.isEmpty, UserDefaults.standard.object(forKey:"tv.lookup") as? Bool ?? true else { return }
        guard changed || (!onlineCover && Date().timeIntervalSince(artRetry)>60) else { return }
        artRetry = Date(); searchTask?.cancel()
        searchTask = Task {
            try? await Task.sleep(nanoseconds:500_000_000)
            guard !Task.isCancelled,let url = await RadioArt.search(performer,song),
                  !Task.isCancelled,songID == key,let image = await Self.readCover(url),!Task.isCancelled,songID == key else { return }
            // Radio track artwork must win over a station image from WiiM.
            artTask?.cancel(); lastArtURL = url.absoluteString; cover = image; onlineCover = true
        }
    }
    private func startDR(_ station:Station) {
        radioTask?.cancel()
        guard station.name.hasPrefix("DR ") else { return }
        radioTask = Task { [weak self] in
            guard let id = await RadioArt.channel(station.name) else { return }
            while !Task.isCancelled, self?.current?.id == station.id {
                do {
                    let pair = try await RadioArt.live(id)
                    guard !Task.isCancelled, let p = self, p.current?.id == station.id else { return }
                    if let (title,artist) = pair {
                        p.drExpiry = Date().addingTimeInterval(22)
                        p.radioSong = title; p.radioArtist = artist
                        p.searchArt(artist,title)
                    } else if p.drExpiry != .distantPast {
                        p.drExpiry = .distantPast
                        p.radioSong = ""; p.radioArtist = ""
                        p.searchArt("","")
                    }
                } catch { }
                try? await Task.sleep(nanoseconds:12_000_000_000)
            }
        }
    }
    func stopAnalysis() {
        audioTask?.cancel(); audioTask = nil; mirror?.pause(); mirror = nil; metadataDelegate = nil
        waveMeter = AudioMeter(); radioSong = ""; radioArtist = ""
    }
    func analyze(_ item:AVPlayerItem,radio:Bool) {
        let meter = waveMeter
        if radio {
            let delegate = RadioMetadata { [weak self] title,artist in
                Task { @MainActor in
                    guard let self = self,self.waveMeter === meter else { return }
                    self.updateRadio(title,artist)
                }
            }
            metadataDelegate = delegate
            let output = AVPlayerItemMetadataOutput(identifiers:nil)
            output.setDelegate(delegate,queue:.main); item.add(output)
        }
        audioTask?.cancel()
        audioTask = Task { await attachMeter(meter,to:item) }
    }
    func updateRadio(_ rawTitle:String,_ rawArtist:String) {
        guard let station = current, Date() > drExpiry else { return }
        let t = rawTitle.trimmingCharacters(in:.whitespacesAndNewlines)
        let a = rawArtist.trimmingCharacters(in:.whitespacesAndNewlines)
        if !t.isEmpty,RadioArt.key(t) != RadioArt.key(station.name) {
            let pair = RadioArt.pair(station.name,t,a)
            if !pair.0.isEmpty { radioSong = pair.0 }
            if !pair.1.isEmpty { radioArtist = pair.1 }
            else if t != radioSong { radioArtist = "" }
        } else if !a.isEmpty { radioArtist = a }
        searchArt(radioArtist,radioSong)
    }
    func startMirror(_ s:Station) {
        guard mirrorEnabled else { return }
        let item = AVPlayerItem(url:s.url)
        mirror = AVPlayer(playerItem:item); mirror?.isMuted = true
        analyze(item,radio:true); mirror?.play()
    }
    func setMirror(_ enabled:Bool) {
        mirrorEnabled = enabled; UserDefaults.standard.set(enabled,forKey:"tv.mirrorAudio")
        if remoteOutput {
            let artist = radioArtist, song = radioSong
            stopAnalysis(); radioSong = song; radioArtist = artist
            if enabled,let s = current,audible { startMirror(s) }
        }
    }
    func playSMBFile(_ url:URL,name:String) {
        if remoteOutput { useTV(resume:false) }
        playMusic(MusicTrack(name:name,url:url))
        temporaryMusic = url
    }
    func playNetwork(_ item:MediaEntry, entries:[MediaEntry]) {
        let playable = entries.filter{ !$0.folder && $0.url != nil }
        guard let i = playable.firstIndex(where:{$0.id == item.id}) else { return }
        let list = playable.compactMap { e in e.url.map { MusicTrack(name:e.name,url:$0,artist:e.artist,art:e.cover) } }
        playList(list,i)
    }
    func playList(_ tracks:[MusicTrack],_ index:Int) {
        guard tracks.indices.contains(index), !busy else { return }
        playMusic(tracks[index])
        sequence = tracks; sequenceIndex = index
    }
    private func showTrack(_ track:MusicTrack,_ index:Int?) {
        current = nil; queueTrack = track; queueIndex = index; title = track.name; artist = track.artist ?? ""
        if let art = track.art { updateArtwork(art) }
        else { searchArt(artist,title) }
    }
    @Published var bands: [EQBand] = []
    @Published var library: [MusicTrack] = []
    @Published var queue: [MusicTrack] = []
    @Published var playlists: [MusicList] = []
    @Published var queueIndex: Int?
    @Published var musicBusy = false
    @Published var groupLevel = 0
    @Published var elapsed = 0.0
    @Published var total = 0.0
    private var eqSource = ""
    private var originalBands: [EQBand] = []
    private var queueTrack: MusicTrack?
    private var endObserver: NSObjectProtocol?
    private var lastRemoteState = ""
    private var lastMeta = Date.distantPast
    private var lastArtURL = ""
    private var artTask: Task<Void,Never>?
    private var failures = 0
    private var lastRetry = Date.distantPast
    func start() {
        let known = UserDefaults.standard.string(forKey:"wiim.lastIP") ?? ""
        if localIP(known), UserDefaults.standard.bool(forKey:"wiim.autoReconnect") { connect(known) }
        scan()
    }
    private func restoreMusic() {
        let d = JSONDecoder(), u = UserDefaults.standard
        library = (u.data(forKey:"music.library").flatMap { try? d.decode([MusicTrack].self,from:$0) }) ?? []
        queue = (u.data(forKey:"music.queue").flatMap { try? d.decode([MusicTrack].self,from:$0) }) ?? []
        playlists = (u.data(forKey:"music.playlists").flatMap { try? d.decode([MusicList].self,from:$0) }) ?? []
    }
    private func saveMusic() {
        let e = JSONEncoder(), u = UserDefaults.standard
        if let data = try? e.encode(library) { u.set(data,forKey:"music.library") }
        if let data = try? e.encode(queue) { u.set(data,forKey:"music.queue") }
        if let data = try? e.encode(playlists) { u.set(data,forKey:"music.playlists") }
    }
    func addTrack(_ name:String,_ raw:String) {
        guard let url = mediaURL(raw), library.count < 1500 else { status = "Ugyldigt musiklink"; return }
        guard !library.contains(where:{$0.url == url}) else { return }
        let label = name.trimmingCharacters(in:.whitespacesAndNewlines)
        library.append(MusicTrack(name:label.isEmpty ? url.deletingPathExtension().lastPathComponent : String(label.prefix(160)),url:url)); saveMusic()
    }
    func importMusic(_ raw:String) {
        guard !musicBusy, let url = mediaURL(raw) else { status = "Ugyldigt M3U-link"; return }
        musicBusy = true
        Task {
            defer { musicBusy = false }
            do {
                var req = URLRequest(url:url); req.timeoutInterval = 12
                let (data,response) = try await URLSession.shared.data(for:req)
                guard let http = response as? HTTPURLResponse,(200..<300).contains(http.statusCode), data.count < 1_000_000, let text = String(data:data,encoding:.utf8) else { throw URLError(.badServerResponse) }
                let tracks = parseM3U(text,base:response.url ?? url)
                guard !tracks.isEmpty else { throw URLError(.cannotParseResponse) }
                var existing = Set(library.map(\.url))
                for track in tracks where library.count < 1500 { if existing.insert(track.url).inserted { library.append(track) } }
                saveMusic(); status = "\(tracks.count) musiklinks hentet"
            } catch { status = "M3U kunne ikke hentes" }
        }
    }
    func enqueue(_ track:MusicTrack) {
        guard queue.count < 500 else { return }
        var copy = track; copy.id = UUID(); queue.append(copy); saveMusic()
    }
    func removeLibrary(_ id:UUID) { library.removeAll{$0.id == id}; saveMusic() }
    func removeQueue(_ id:UUID) {
        guard let i = queue.firstIndex(where:{$0.id == id}) else { return }
        if let playing = queueIndex {
            if i == playing { queueIndex = nil }
            else if i < playing { queueIndex = playing - 1 }
        }
        queue.remove(at:i); saveMusic()
    }
    func moveQueue(_ id:UUID,_ delta:Int) {
        guard let i = queue.firstIndex(where:{$0.id == id}),queue.indices.contains(i+delta) else { return }
        let active = queueIndex.flatMap { queue.indices.contains($0) ? queue[$0].id : nil }
        queue.swapAt(i,i+delta); queueIndex = active.flatMap { id in queue.firstIndex(where:{$0.id == id}) }; saveMusic()
    }
    func savePlaylist(_ raw:String) {
        let name = raw.trimmingCharacters(in:.whitespacesAndNewlines)
        guard !name.isEmpty,!queue.isEmpty,playlists.count < 50 else { return }
        playlists.append(MusicList(name:String(name.prefix(80)),tracks:queue)); saveMusic()
    }
    func loadPlaylist(_ list:MusicList) { queueIndex = nil; queue = list.tracks; saveMusic() }
    func deletePlaylist(_ id:UUID) { playlists.removeAll{$0.id == id}; saveMusic() }
    func clearQueue() { queueIndex = nil; queue = []; saveMusic() }
    private func resetCover() { artTask?.cancel(); artTask = nil; cover = nil; lastArtURL = ""; lastMeta = .distantPast; elapsed = 0; total = 0 }
    private func clearTrack() {
        changing = UUID(); searchTask?.cancel(); radioTask?.cancel(); songID = ""; artRetry = .distantPast; onlineCover = false; pendingArt = nil; drExpiry = .distantPast
        sequence = []; sequenceIndex = nil; quality = ""; inputSource = ""
        stopAnalysis(); if let url = temporaryMusic { av?.pause(); av = nil; try? FileManager.default.removeItem(at:url); temporaryMusic = nil }
        if let observer = endObserver { NotificationCenter.default.removeObserver(observer); endObserver = nil }
        queueTrack = nil; queueIndex = nil; lastRemoteState = ""; resetCover()
    }
    func playMusic(_ track:MusicTrack,index:Int? = nil) {
        guard !busy else { return }
        clearTrack()
        if let r = renderer { renderPlay(r,track:track,index:index); return }
        if let e = endpoint {
            busy = true
            Task {
                defer { busy = false }
                do {
                    guard accepted(try await command(e,"setPlayerCmd:play:"+track.url.absoluteString)) else { throw URLError(.badServerResponse) }
                    showTrack(track,index); lastRemoteState = "play"; status = "Starter musik …"
                } catch { status = "WiiM afviste musiklinket" }
            }
        } else {
            av?.pause(); showTrack(track,index)
            try? AVAudioSession.sharedInstance().setCategory(.playback)
            try? AVAudioSession.sharedInstance().setActive(true)
            let item = AVPlayerItem(url:track.url)
            av = AVPlayer(playerItem:item)
            analyze(item,radio:false)
            endObserver = NotificationCenter.default.addObserver(forName:.AVPlayerItemDidPlayToEndTime,object:item,queue:.main) { [weak self] _ in
                Task { @MainActor in
                    guard let self = self,self.queueTrack?.id == track.id,self.av?.currentItem === item else { return }
                    self.advance(1,automatic:true)
                }
            }
            av?.play(); status = "Starter musik …"
            let asset = AVURLAsset(url:track.url)
            let token = waveMeter
            Task {
                let info = (try? await asset.load(.commonMetadata)) ?? []
                for item in info {
                    if Task.isCancelled || queueTrack?.id != track.id { return }
                    if item.commonKey == .commonKeyArtwork, let data = try? await item.load(.dataValue), data.count < 5_000_000, waveMeter === token, let image = UIImage(data:data) {
                        artTask?.cancel(); cover = image
                    }
                    if item.commonKey == .commonKeyArtist, let value = try? await item.load(.stringValue), waveMeter === token, !value.isEmpty { artist = value }
                    if item.commonKey == .commonKeyTitle, let value = try? await item.load(.stringValue), waveMeter === token, !value.isEmpty { title = value }
                }
                if waveMeter === token, cover == nil, track.art == nil { searchArt(artist,title) }
            }
        }
    }
    func advance(_ direction:Int,automatic:Bool = false) {
        guard !busy else { return }
        if let station = current {
            guard !automatic else { return }
            let stations = radioNavigation
            if let index = stations.firstIndex(where:{$0.url == station.url}),let next = TVParity.radioIndex(index,stations.count,direction) { play(stations[next]) }
            return
        }
        if automatic,repeatMode == 2,let track = queueTrack {
            if let av = av { av.seek(to:.zero); av.play(); return }
            if let index = sequenceIndex { playList(sequence,index) }
            else { playMusic(track,index:queueIndex) }
            return
        }
        if let index = sequenceIndex {
            let count = sequence.count
            let next = shuffle && count>1 && direction>0 ? (index+Int.random(in:1..<count))%count : TVParity.musicIndex(index,count,direction,repeatAll:repeatMode == 1)
            if let n = next { playList(sequence,n) } else if direction>0 { status = "Kø afsluttet" }
            return
        }
        if let index = queueIndex {
            let count = queue.count
            let next = shuffle && count>1 && direction>0 ? (index+Int.random(in:1..<count))%count : TVParity.musicIndex(index,count,direction,repeatAll:repeatMode == 1)
            if let n = next { playMusic(queue[n],index:n) }
            else if direction>0 { queueIndex = nil; queueTrack = nil; status = "Kø afsluttet" }
        } else if !automatic && connected && queueTrack == nil { remote(direction > 0 ? "setPlayerCmd:next" : "setPlayerCmd:prev") }
    }
    func seek(_ delta:Double) {
        guard total > 0, !busy else { return }
        let target = max(0,min(total,elapsed+delta))
        if renderer != nil { renderAction("Seek",seek:target); return }
        if connected { remote("setPlayerCmd:seek:\(Int(target))") }
        else { av?.seek(to:CMTime(seconds:target,preferredTimescale:600)) }
    }
    private static func readCover(_ url:URL) async -> UIImage? {
        var req = URLRequest(url:url); req.timeoutInterval = 10
        req.setValue("HomeAudioPlayer-tvOS/1.6",forHTTPHeaderField:"User-Agent")
        let config = URLSessionConfiguration.ephemeral
        config.timeoutIntervalForResource = 12
        let session = URLSession(configuration:config)
        defer { session.finishTasksAndInvalidate() }
        guard let (data,response) = try? await session.data(for:req),
              let http = response as? HTTPURLResponse,(200..<300).contains(http.statusCode), data.count < 8_000_000 else { return nil }
        return UIImage(data:data)
    }
    private func updateArtwork(_ url:URL) {
        guard !onlineCover,url.absoluteString != lastArtURL else { return }
        lastArtURL = url.absoluteString; artTask?.cancel()
        let token = lastArtURL
        artTask = Task {
            let image = await Self.readCover(url)
            guard !Task.isCancelled,lastArtURL == token,!onlineCover else { return }
            if let image = image { cover = image }
            else { lastArtURL = "" }
        }
    }
    func loadGraphicEQ() {
        guard let e = endpoint,!busy,!loadingSound else { return }; busy = true
        Task {
            defer { busy = false }
            do { let (source,values) = try await readBands(e); eqSource = source; bands = values; originalBands = values }
            catch { bands = []; originalBands = []; status = "Grafisk EQ understøttes ikke på denne lydkilde" }
        }
    }
    func adjustBand(_ id:String,_ delta:Double) {
        guard let i = bands.firstIndex(where:{$0.id == id}),!busy else { return }
        bands[i].value = max(-12,min(12,bands[i].value+delta))
    }
    func adjustTone(_ bass:Bool,_ delta:Double) {
        for b in bands where (bass ? b.frequency <= 125 : b.frequency >= 4000) { adjustBand(b.id,delta) }
    }
    func applyGraphicEQ() {
        guard let e = endpoint,!busy,!bands.isEmpty else { return }
        let desired = bands, old = originalBands, source = eqSource
        busy = true
        Task {
            defer { busy = false }
            do {
                let (actualSource,actual) = try await readBands(e)
                guard actualSource == source, actual == old else { throw URLError(.cannotParseResponse) }
                let changes = desired.filter { band in old.first(where:{$0.id == band.id})?.value != band.value }
                if changes.isEmpty { return }
                let payload: [String:Any] = ["pluginURI":eqPlugin,"channelMode":"Stereo","source_name":source,"EQBand":changes.map{["param_name":$0.name,"value":$0.value]}]
                let data = try JSONSerialization.data(withJSONObject:payload,options:[.withoutEscapingSlashes])
                guard let text = String(data:data,encoding:.utf8), accepted(try await command(e,"EQSetLV2SourceBand:"+text)) else { throw URLError(.badServerResponse) }
                let (verifiedSource,verified) = try await readBands(e)
                guard verifiedSource == source, desired.allSatisfy({d in verified.contains(where:{$0.id == d.id && abs($0.value-d.value)<0.11})}) else { throw URLError(.badServerResponse) }
                originalBands = verified; bands = verified; status = "Grafisk EQ gemt"
            } catch { status = "EQ ændring ikke bekræftet. Hent bånd igen."; bands = []; originalBands = [] }
        }
    }
    func groupVolume(_ delta:Int) {
        guard let e = endpoint,!busy,rooms.count > 1 else { return }
        let target = max(0,min(100,groupLevel+delta)), members = rooms
        busy = true
        Task {
            defer { busy = false }
            var failed = 0
            for member in members {
                let cmd = member.ip == e.ip ? "setPlayerCmd:vol:\(target)" : "multiroom:SlaveVolume:\(member.ip):\(target)"
                if let response = try? await command(e,cmd), accepted(response) {
                    if let i = rooms.firstIndex(where:{$0.ip == member.ip}) { rooms[i].volume = target }
                    if member.ip == e.ip { volume = target }
                } else { failed += 1 }
            }
            groupLevel = max(0,rooms.map(\.volume).max() ?? target)
            status = failed == 0 ? "Gruppelydstyrke opdateret" : "\(failed) rum afviste lydstyrken"
        }
    }
    @Published var presets: [String] = []
    @Published var soundMessage = ""
    @Published var roomMessage = ""
    @Published var deviceDetails = ""
    @Published var loadingSound = false
    @Published var loadingRooms = false
    @Published var rooms: [RoomMember] = []
    @Published var custom: [Station] = []
    @Published var directory: [Station] = []
    @Published var directoryBusy = false
    @Published var timerDeadline: Date?
    @Published var mutedAudio = false
    private var uuid = ""
    private let finder = BonjourFinder()
    private var sleepTask: Task<Void,Never>?
    init() {
        let saved = UserDefaults.standard.array(forKey:"radio.custom") as? [[String:String]] ?? []
        restoreMusic()
        custom = saved.compactMap { row in
            guard let n = row["name"], let u = row["url"], let url = URL(string:u) else { return nil }
            return Station(name:n,url:url)
        }
    }
    var allStations: [Station] { Station.all + custom }
    func addCandidate(_ d: DiscoveredDevice) {
        if let i = candidates.firstIndex(where: { $0.ip == d.ip }) {
            if candidates[i].name.isEmpty && !d.name.isEmpty { candidates[i].name = d.name }
            if candidates[i].location == nil { candidates[i].location = d.location }
        } else if candidates.count < 64 { candidates.append(d) }
    }
    func addStation(_ name:String,_ address:String) {
        let n = name.trimmingCharacters(in:.whitespacesAndNewlines)
        guard !n.isEmpty, n.count <= 100, let url = URL(string:address), ["http","https"].contains(url.scheme ?? ""), url.host != nil, url.user == nil, url.password == nil, !allStations.contains(where:{$0.name == n || $0.url == url}) else { status = "Ugyldigt eller eksisterende radiolink"; return }
        custom.append(Station(name:n,url:url)); saveCustom()
    }
    func removeStation(_ station:Station) {
        custom.removeAll { $0.name == station.name }; favorites.remove(station.name)
        UserDefaults.standard.set(favorites.sorted(),forKey:"radio.favorites"); saveCustom()
    }
    private func saveCustom() {
        UserDefaults.standard.set(custom.map { ["name":$0.name,"url":$0.url.absoluteString] },forKey:"radio.custom")
    }
    func searchDirectory(_ query:String) {
        guard !directoryBusy, !query.isEmpty else { return }
        directoryBusy = true
        Task {
            defer { directoryBusy = false }
            var c = URLComponents(string:"https://de1.api.radio-browser.info/json/stations/search")!
            c.queryItems = [URLQueryItem(name:"name",value:query),URLQueryItem(name:"hidebroken",value:"true"),URLQueryItem(name:"limit",value:"50")]
            do {
                var request = URLRequest(url:c.url!); request.timeoutInterval = 10
                request.setValue("HomeAudioPlayer-tvOS/1.5",forHTTPHeaderField:"User-Agent")
                let (data,response) = try await URLSession.shared.data(for:request)
                guard let http = response as? HTTPURLResponse, http.statusCode == 200, data.count < 2_000_000 else { throw URLError(.badServerResponse) }
                var seen = Set<String>()
                directory = try JSONDecoder().decode([DirectoryStation].self,from:data).compactMap { row in
                    guard let url = URL(string:row.url_resolved), ["http","https"].contains(url.scheme ?? ""), url.host != nil, url.user == nil, url.password == nil, seen.insert(row.name).inserted else { return nil }
                    return Station(name:row.name,url:url)
                }
            } catch { status = "Radio Browser kunne ikke kontaktes" }
        }
    }
    func setTimer(_ minutes:Int) {
        sleepTask?.cancel(); sleepTask = nil
        if let e = endpoint, !busy {
            busy = true
            Task {
                defer { busy = false }
                if let reply = try? await command(e,"setShutdown:\(minutes*60)"), accepted(reply) {
                    timerDeadline = minutes > 0 ? Date().addingTimeInterval(Double(minutes*60)) : nil
                } else { status = "WiiM afviste timeren" }
            }
        } else if !connected {
            timerDeadline = minutes > 0 ? Date().addingTimeInterval(Double(minutes*60)) : nil
            guard minutes > 0 else { return }
            sleepTask = Task {
                do { try await Task.sleep(nanoseconds:UInt64(minutes)*60_000_000_000) } catch { return }
                if !Task.isCancelled { self.stop(); self.timerDeadline = nil }
            }
        }
    }
    private func fetchPresets(_ e:Endpoint) async throws -> [String] {
        let t = try await command(e,"EQGetList")
        let data = try JSONSerialization.jsonObject(with:Data(t.utf8))
        var list = data as? [String] ?? []
        if let j = data as? [String:Any] {
            for key in ["EQList","eq_list","list","presets","preset_list"] { if let v = j[key] as? [String] { list = v; break } }
        }
        return Array(Set(list.filter{!$0.isEmpty && $0.count < 100})).sorted()
    }
    func renameDevice(_ raw:String) {
        let name = raw.trimmingCharacters(in:.whitespacesAndNewlines)
        guard let e = endpoint,!busy,TVParity.validName(name) else { soundMessage = "Ugyldigt navn eller ingen WiiM"; return }
        busy = true
        Task {
            defer { busy = false }
            guard let reply = try? await command(e,"setDeviceName:"+name),accepted(reply) else { soundMessage = "Navn afvist"; return }
            for _ in 0..<3 {
                try? await Task.sleep(nanoseconds:500_000_000)
                guard endpoint == e else { return }
                if let raw = try? await command(e,"getStatusEx"),
                   RadioArt.value(json(raw),["DeviceName","name"]) == name {
                    output = name
                    if let index = candidates.firstIndex(where:{$0.ip == e.ip}) { candidates[index].name = name }
                    UserDefaults.standard.set(name,forKey:"wiim.lastName"); soundMessage = "Navn gemt"; return
                }
            }
            soundMessage = "Navneændring ikke bekræftet"
        }
    }
    func setBalance(_ value:Int) {
        guard let e = endpoint,!busy,balance != nil else { return }
        let target = max(-100,min(100,value)); busy = true
        Task {
            defer { busy = false }
            guard let reply = try? await command(e,"setChannelBalance:"+String(Double(target)/100)),accepted(reply),
                  let raw = try? await command(e,"getChannelBalance"),let verified = TVParity.balance(raw),endpoint == e else { soundMessage = "Balance ikke bekræftet"; return }
            balance = verified; soundMessage = abs(verified-target)<=1 ? "Balance gemt" : "Balance ikke bekræftet"
        }
    }
    func removeRoom(_ room:RoomMember) {
        guard let e = endpoint,e.ip != room.ip,localIP(room.ip),!busy,rooms.contains(where:{$0.ip == room.ip}) else { return }
        busy = true
        Task {
            let reply = try? await command(e,"multiroom:SlaveKickout:"+room.ip)
            busy = false
            guard endpoint == e else { return }
            if let reply = reply,accepted(reply) { getRooms() } else { roomMessage = "WiiM afviste at fjerne rummet" }
        }
    }
    func refreshSound() {
        guard let e = endpoint else { soundMessage = "Vælg først en WiiM"; return }
        guard !loadingSound else { return }
        guard !busy else { soundMessage = "WiiM arbejder. Prøv igen."; return }
        loadingSound = true; soundMessage = "Henter lyd og enhedsindstillinger …"
        Task {
            defer { loadingSound = false }
            var messages:[String] = []
            if let raw = try? await command(e,"getStatusEx"),endpoint == e {
                let j = json(raw)
                let model = ["model","hardware","project"].map{str(j,$0)}.first{!$0.isEmpty} ?? ""
                let fw = str(j,"firmware")
                deviceDetails = [output,e.ip,model,fw.isEmpty ? "" : "Firmware "+fw].filter{!$0.isEmpty}.joined(separator:" · ")
            }
            if let raw = try? await command(e,"getPlayerStatus"),endpoint == e {
                let j = json(raw)
                if let v = Int(str(j,"vol")) { volume = max(0,min(100,v)) }
                mutedAudio = str(j,"mute") == "1"
                messages.append("Lydstyrke hentet")
            } else { messages.append("Enhedsstatus ikke tilgængelig") }
            if let options = try? await fetchPresets(e),endpoint == e {
                presets = options
                messages.append(options.isEmpty ? "Ingen EQ-profiler" : "\(options.count) EQ-profiler")
            } else { messages.append("EQ-profiler ikke tilgængelige") }
            if let (source,values) = try? await readBands(e),endpoint == e {
                eqSource = source; bands = values; originalBands = values
                messages.append("\(values.count) EQ-bånd")
            } else { messages.append("Grafisk EQ ikke tilgængelig") }
            let rawBalance = try? await command(e,"getChannelBalance")
            guard endpoint == e else { return }
            balance = rawBalance.flatMap{TVParity.balance($0)}
            soundMessage = messages.joined(separator:" · ")
        }
    }
    func getEQ() {
        guard let e = endpoint, !busy, !loadingSound else { return }; busy = true
        Task {
            defer { busy = false }
            do {
                let t = try await command(e,"EQGetList")
                let data = try JSONSerialization.jsonObject(with:Data(t.utf8))
                var list = data as? [String] ?? []
                if let j = data as? [String:Any] {
                    for key in ["EQList","eq_list","list","presets","preset_list"] { if let v = j[key] as? [String] { list = v; break } }
                }
                presets = Array(Set(list.filter { !$0.isEmpty && $0.count < 100 })).sorted()
                if presets.isEmpty { status = "Ingen EQ-profiler oplyst af WiiM" }
            } catch { status = "EQ kunne ikke hentes" }
        }
    }
    func applyEQ(_ preset:String?) {
        guard let e = endpoint, !busy else { return }; busy = true
        Task {
            defer { busy = false }
            do {
                if let p = preset { guard accepted(try await command(e,"EQLoad:"+p)) else { throw URLError(.badServerResponse) } }
                guard accepted(try await command(e,preset == nil ? "EQOff" : "EQOn")) else { throw URLError(.badServerResponse) }
                status = "EQ opdateret"
            } catch { status = "WiiM afviste EQ" }
        }
    }
    func getRooms() {
        guard let e = endpoint else { roomMessage = "Vælg først en WiiM"; return }
        guard !loadingRooms else { return }
        guard !busy else { roomMessage = "WiiM arbejder. Prøv igen."; return }
        loadingRooms = true; roomMessage = "Henter rum …"
        Task {
            defer { loadingRooms = false }
            let playerReply = try? await command(e,"getPlayerStatus")
            let groupReply = try? await command(e,"multiroom:getSlaveList")
            guard endpoint == e else { return }
            let actualVolume = playerReply.flatMap{Int(str(json($0),"vol"))}.map{max(0,min(100,$0))} ?? volume
            volume = actualVolume
            var result = [RoomMember(ip:e.ip,name:output,volume:actualVolume)]
            let j = json(groupReply ?? "")
            let list = j["slave_list"] as? [[String:Any]]
            var seen = Set([e.ip])
            for m in list ?? [] {
                let a = str(m,"ip"); guard localIP(a),seen.insert(a).inserted else { continue }
                let n = str(m,"name")
                let v = Int(str(m,"volume")) ?? Int(str(m,"vol")) ?? -1
                result.append(RoomMember(ip:a,name:n.isEmpty ? a : n,volume:(0...100).contains(v) ? v : -1))
            }
            rooms = result
            groupLevel = max(0,rooms.map(\.volume).max() ?? volume)
            if let _ = list { roomMessage = result.count == 1 ? "WiiM er tilsluttet. Ingen øvrige rum i gruppen." : "\(result.count) rum fundet" }
            else if playerReply != nil { roomMessage = "WiiM er tilsluttet. Gruppeoplysninger kunne ikke læses." }
            else { roomMessage = "WiiM svarer ikke. Prøv at forbinde igen." }
        }
    }
    func roomVolume(_ room:RoomMember,_ delta:Int) {
        guard let e = endpoint, !busy, room.volume >= 0 else { return }
        let v = max(0,min(100,room.volume+delta))
        remote(room.ip == e.ip ? "setPlayerCmd:vol:\(v)" : "multiroom:SlaveVolume:\(room.ip):\(v)")
    }
    func joinRoom(_ d:DiscoveredDevice) {
        guard let leader = endpoint, d.ip != leader.ip, !busy else { return }; busy = true
        Task {
            defer { busy = false }
            let cmd = uuid.range(of:"^[A-Za-z0-9_-]{1,128}$",options:.regularExpression) != nil ?
                "multiroom:JoinGroup:IP=\(leader.ip):uuid=\(uuid)" : "ConnectMasterAp:JoinGroupMaster:eth\(leader.ip):wifi0.0.0.0"
            for target in [Endpoint(ip:d.ip,scheme:"https",port:nil), Endpoint(ip:d.ip,scheme:"https",port:4443), Endpoint(ip:d.ip,scheme:"http",port:nil)] {
                if let reply = try? await command(target,cmd,pairing:true), accepted(reply) { status = "Gruppekommando accepteret"; return }
            }
            status = "Gruppekommando afvist"
        }
    }
    func scan() {
        guard !scanning else { return }; scanning = true; status = "Søger på lokalnettet …"
        finder.stop()
        finder.start { [weak self] device in self?.addCandidate(device) }
        let known = UserDefaults.standard.string(forKey:"wiim.lastIP") ?? ""
        if localIP(known) { addCandidate(DiscoveredDevice(ip:known,location:nil,name:UserDefaults.standard.string(forKey:"wiim.lastName") ?? "")) }
        Task {
            let result = await Task.detached(priority:.userInitiated) { discover() }.value
            for device in result { addCandidate(device) }
            renderers = []
            await withTaskGroup(of:TVRenderer?.self) { group in
                for d in result.prefix(32) { group.addTask { await TVRenderer.find(d) } }
                for await item in group { if let item = item { renderers.append(item) } }
            }
            let all = candidates
            for start in stride(from:0,to:all.count,by:6) {
                let batch = Array(all[start..<min(start+6,all.count)])
                await withTaskGroup(of:DiscoveredDevice.self) { group in
                    for d in batch { group.addTask { await resolveName(d) } }
                    for await d in group { addCandidate(d) }
                }
            }
            finder.stop(); scanning = false
            if !busy && !remoteOutput && av == nil {
                if localIP(known), UserDefaults.standard.bool(forKey:"wiim.autoReconnect") { connect(known) }
                else { status = candidates.isEmpty ? "Klar til afspilning på Apple TV" : "Vælg en enhed for at oprette forbindelse." }
            }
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
                    guard await transfer(e,nil) else { return }; ip = address; failures = 0
                    let discoveredName = candidates.first(where: { $0.ip == address })?.name ?? ""
                    output = !name.isEmpty ? name : (!discoveredName.isEmpty ? discoveredName : "WiiM \(address)")
                    if let index = candidates.firstIndex(where: { $0.ip == address }) {
                        candidates[index].name = output
                    }
                    UserDefaults.standard.set(address, forKey: "wiim.lastIP")
                    UserDefaults.standard.set(output,forKey:"wiim.lastName")
                    UserDefaults.standard.set(true,forKey:"wiim.autoReconnect"); uuid = id; presets = []; rooms = []; deviceDetails = ""; soundMessage = ""; roomMessage = ""; balance = nil
                    bands = []; originalBands = []; status = "Forbundet"; if title.isEmpty || (current == nil && queueTrack == nil) { title = output }
                    return
                }
            }
            status = "Ingen kompatibel WiiM fundet på \(address)."
        }
    }
    @Published var renderer:TVRenderer?
    @Published var renderers:[TVRenderer] = []
    private var changing = UUID()
    private var remoteOutput:Bool { endpoint != nil || renderer != nil }
    var volumeAvailable:Bool { connected || renderer?.audio != nil }
    private func renderAction(_ action:String,_ args:String = "",level:Int? = nil,seek:Double? = nil) {
        guard let r = renderer, !busy else { return }
        busy = true
        Task {
            defer { busy = false }
            do {
                if let time = seek { try await r.seek(time) }
                else { try await r.send(action,args,volume:level != nil) }
                if let value = level { volume = value }
                if action == "Pause" { lastRemoteState = "pause"; status = "Pause"; mirror?.pause() }
                if action == "Play" { lastRemoteState = "play"; status = "Afspiller"; mirror?.play() }
                if action == "Stop" { status = "Stoppet" }
            } catch { status = "DLNA-enheden afviste kommandoen" }
        }
    }
    private func renderPlay(_ r:TVRenderer,station:Station? = nil,track:MusicTrack? = nil,index:Int? = nil) {
        guard let url = station?.url ?? track?.url else { return }
        busy = true
        Task {
            defer { busy = false }
            do {
                try await r.play(url,station?.name ?? track?.name ?? "",track?.artist ?? "",track?.art)
                if let station = station {
                    current = station; title = station.name; artist = ""
                    startMirror(station); startDR(station)
                } else if let track = track { showTrack(track,index) }
                lastRemoteState = "play"; status = "Afspiller"
            } catch { status = "DLNA-enheden kunne ikke afspille linket" }
        }
    }
    private func pollRenderer(_ r:TVRenderer) async {
        let marker = changing
        guard let state = try? await r.send("GetTransportInfo")["CurrentTransportState"],
              !busy, renderer == r, marker == changing else { return }
        let info = try? await r.send("GetPositionInfo")
        guard !busy, renderer == r, marker == changing else { return }
        let ending = state == "STOPPED" && lastRemoteState == "play" && total > 0 && elapsed >= total-5
        if state == "PLAYING" {
            status = "Afspiller"; lastRemoteState = "play"; mirror?.play()
        } else if state == "PAUSED_PLAYBACK" {
            status = "Pause"; lastRemoteState = "pause"; mirror?.pause()
        } else if state == "STOPPED" {
            status = "Stoppet"; lastRemoteState = "stop"; mirror?.pause()
            if ending && current == nil { advance(1,automatic:true); return }
        }
        if let position = info {
            elapsed = TVRenderer.seconds(position["RelTime"])
            total = TVRenderer.seconds(position["TrackDuration"])
        }
        if r.audio != nil, let raw = try? await r.send("GetVolume","<Channel>Master</Channel>",volume:true)["CurrentVolume"],
           let v = Int(raw), !busy, renderer == r, marker == changing { volume = min(100,max(0,v)) }
    }
    private func stopPrevious(_ e:Endpoint?,_ r:TVRenderer?) async {
        if let e = e { _ = try? await command(e,"setPlayerCmd:stop") }
        if let r = r { _ = try? await r.send("Stop") }
    }
    private func transfer(_ next:Endpoint?,_ target:TVRenderer?) async -> Bool {
        guard next != endpoint || target != renderer else { return true }
        let old = endpoint, previous = renderer
        let sameDevice = (old?.ip ?? previous?.ip) == (next?.ip ?? target?.ip)
        if audible, let url = current?.url ?? queueTrack?.url {
            guard !url.isFileURL else { status = "SMB-filer kan kun afspilles på Apple TV"; return false }
            let position = current == nil && elapsed > 1 && elapsed.isFinite && elapsed < 8640000 ? elapsed : 0
            do {
                if let e = next {
                    guard accepted(try await command(e,"setPlayerCmd:play:"+url.absoluteString)) else { throw URLError(.badServerResponse) }
                    if position > 0 {
                        try? await Task.sleep(nanoseconds:750_000_000)
                        _ = try? await command(e,"setPlayerCmd:seek:\(Int(position))")
                    }
                } else if let r = target {
                    try await r.play(url,title,artist,queueTrack?.art ?? mediaURL(lastArtURL))
                    if position > 0 { try? await r.seek(position) }
                } else { return false }
            } catch { status = "Afspilningen kunne ikke flyttes"; return false }
            if !sameDevice { await stopPrevious(old,previous) }
            if let observer = endObserver { NotificationCenter.default.removeObserver(observer); endObserver = nil }
            av?.pause(); av = nil
            let previousSong = radioSong, previousArtist = radioArtist
            stopAnalysis(); radioSong = previousSong; radioArtist = previousArtist
            if let station = current { startMirror(station) }
            lastRemoteState = "play"
        } else {
            clearTrack(); av?.pause(); av = nil; current = nil; artist = ""; title = ""
        }
        changing = UUID(); sleepTask?.cancel(); timerDeadline = nil
        endpoint = next; renderer = target
        return true
    }
    func selectRenderer(_ r:TVRenderer) {
        guard !busy else { return }
        busy = true
        Task {
            defer { busy = false }
            guard await transfer(nil,r) else { return }
            UserDefaults.standard.set(false,forKey:"wiim.autoReconnect")
            output = r.name; rooms = []; bands = []; presets = []; deviceDetails = ""; soundMessage = ""; roomMessage = ""
            if title.isEmpty { title = output }
            status = "DLNA · "+r.name
        }
    }
    func useTV(resume:Bool = true) {
        guard !busy else { return }
        if !remoteOutput { UserDefaults.standard.set(false,forKey:"wiim.autoReconnect"); return }
        let previous = renderer, old = endpoint
        let station = current, track = queueTrack, index = queueIndex, songs = sequence, i = sequenceIndex
        let move = audible && resume && (station != nil || track != nil)
        let oldOutput = output
        let position = elapsed
        if !resume && audible { Task { await stopPrevious(old,previous) } }
        clearTrack(); deviceDetails = ""; soundMessage = ""; roomMessage = ""; rooms = []; presets = []; bands = []
        UserDefaults.standard.set(false,forKey:"wiim.autoReconnect"); sleepTask?.cancel(); timerDeadline = nil
        av?.pause(); av = nil; endpoint = nil; renderer = nil; current = nil; artist = ""; output = "Apple TV"; status = "Lydudgang: Apple TV"; title = "Home Audio Player"
        guard move else { return }
        if let s = station { play(s) }
        else if let t = track {
            playMusic(t,index:index); sequence = songs; sequenceIndex = i
            if position.isFinite,position > 1 { av?.seek(to:CMTime(seconds:position,preferredTimescale:600)) }
        }
        guard let active = av else { return }
        busy = true
        Task {
            defer { busy = false }
            for _ in 0..<80 {
                if active.timeControlStatus == .playing { await stopPrevious(old,previous); return }
                if active.currentItem?.status == .failed { break }
                try? await Task.sleep(nanoseconds:150_000_000)
            }
            active.pause(); av = nil; clearTrack()
            endpoint = old; renderer = previous; output = oldOutput
            if let station = station { current = station; title = station.name; startDR(station); startMirror(station) }
            else if let track = track { showTrack(track,index); sequence = songs; sequenceIndex = i }
            lastRemoteState = "play"; elapsed = position
            UserDefaults.standard.set(old != nil,forKey:"wiim.autoReconnect")
            status = "Afspilningen kunne ikke flyttes"
        }
    }
    func remote(_ cmd: String, station: Station? = nil) {
        guard let e = endpoint, !busy else { return }
        busy = true
        Task {
            defer { busy = false }
            do {
                let r = try await command(e, cmd)
                guard r.uppercased() == "OK" || str(json(r),"status").uppercased() == "OK" else { status = "WiiM afviste kommandoen"; return }
                if let station = station { lastRemoteState = "play"; current = station; artist = ""; title = station.name; startMirror(station); startDR(station) }
                if cmd.hasPrefix("setPlayerCmd:vol:"), let v = Int(cmd.split(separator:":").last ?? "") { volume = v; if let i = rooms.firstIndex(where:{$0.ip == e.ip}) { rooms[i].volume = v } }
                if cmd.hasPrefix("multiroom:SlaveVolume:") { let parts = cmd.split(separator:":"); if parts.count == 4, let v = Int(parts[3]), let i = rooms.firstIndex(where:{$0.ip == String(parts[2])}) { rooms[i].volume = v } }
                status = "Kommando sendt"
            } catch { status = "WiiM svarer ikke" }
        }
    }
    func play(_ s: Station) {
        guard !busy else { return }
        clearTrack()
        if let r = renderer { renderPlay(r,station:s); return }
        if endpoint != nil { remote("setPlayerCmd:play:" + s.url.absoluteString, station: s); return }
        av?.pause()
        try? AVAudioSession.sharedInstance().setCategory(.playback)
        try? AVAudioSession.sharedInstance().setActive(true)
        let item = AVPlayerItem(url:s.url); av = AVPlayer(playerItem:item); current = s; artist = ""; title = s.name; startDR(s); analyze(item,radio:true); av?.play(); status = "Starter radio …"
    }
    func toggle() {
        if renderer != nil { if audible { renderAction("Pause") } else { renderAction("Play","<Speed>1</Speed>") }; return }
        if endpoint != nil { remote("setPlayerCmd:onepause"); return }
        guard let av = av else { return }
        if av.timeControlStatus == .paused { av.play() } else { av.pause() }
    }
    func stop() {
        guard !busy else { return }
        clearTrack(); current = nil; artist = ""; title = "Home Audio Player"
        if renderer != nil { renderAction("Stop"); return }
        if endpoint != nil { remote("setPlayerCmd:stop"); return }
        av?.pause(); av = nil; status = "Stoppet"
    }
    func stopOwnedPlayback() {
        guard current != nil || queueTrack != nil || av != nil else { return }
        stop()
    }
    func changeVolume(_ delta: Int) {
        if renderer != nil {
            let v = min(100,max(0,volume+delta))
            renderAction("SetVolume","<Channel>Master</Channel><DesiredVolume>\(v)</DesiredVolume>",level:v); return
        }
        guard endpoint != nil else { status = "Brug fjernbetjeningens lydstyrkeknapper til Apple TV"; return }
        remote("setPlayerCmd:vol:\(max(0,min(100,volume + delta)))")
    }
    func poll() async {
        if let r = renderer { if !busy { await pollRenderer(r) }; return }
        if let e = endpoint, !busy {
            let marker = changing
            guard let reply = try? await command(e,"getPlayerStatus"), endpoint == e, !busy, marker == changing else {
                if endpoint == e && !busy {
                    failures += 1
                    if failures >= 3, Date().timeIntervalSince(lastRetry) > 25, UserDefaults.standard.bool(forKey:"wiim.autoReconnect") {
                        lastRetry = Date(); status = "Genopretter WiiM-forbindelse …"; connect(e.ip)
                    }
                }
                return
            }
            failures = 0
            let j = json(reply)
            let q = TVParity.quality(j); if !q.isEmpty { quality = q }
            inputSource = TVParity.source(str(j,"mode"))
            mutedAudio = str(j,"mute") == "1"
            if let v = Int(str(j,"vol")) { volume = max(0,min(100,v)) }
            let performer = decodeTitle(RadioArt.value(j,["artist"]))
            let t = decodeTitle(RadioArt.value(j,["title"]))
            let statusCover = RadioArt.cover(j,host:e.ip)
            if current != nil { updateRadio(t,performer); searchArt(radioArtist,radioSong,fallback:statusCover) }
            else {
                let pair = RadioArt.pair("",t,performer)
                if !pair.0.isEmpty { title = pair.0 }; if !pair.1.isEmpty { artist = pair.1 }
                if !pair.0.isEmpty { searchArt(pair.1,pair.0,fallback:statusCover) }
            }
            let state = str(j,"status")
            let previousElapsed = elapsed, previousTotal = total
            elapsed = max(0,(Double(str(j,"curpos")) ?? 0)/1000)
            total = max(0,(Double(str(j,"totlen")) ?? 0)/1000)
            if let track = queueTrack, (queueIndex != nil || sequenceIndex != nil), (lastRemoteState == "play" || lastRemoteState == "playing"),
               state == "stop", previousTotal > 0, previousElapsed >= previousTotal-5 {
                lastRemoteState = state; if queueTrack?.id == track.id { advance(1,automatic:true) }; return
            }
            lastRemoteState = state
            if state == "pause" || state == "stop" { mirror?.pause() }
            else if state == "play" || state == "playing" { if let mirror = mirror { mirror.play() } else if let s = current, mirrorEnabled { startMirror(s) } }
            if Date().timeIntervalSince(lastMeta) > 5 {
                lastMeta = Date()
                if let raw = try? await command(e,"getMetaInfo"), endpoint == e, !busy, marker == changing {
                    let meta = RadioArt.metadata(json(raw))
                    let q = TVParity.quality(meta); if !q.isEmpty { quality = q }
                    let name = decodeTitle(RadioArt.value(meta,["title"])), performer = decodeTitle(RadioArt.value(meta,["artist"]))
                    let artwork = RadioArt.cover(meta,host:e.ip) ?? statusCover
                    if current != nil { updateRadio(name,performer); searchArt(radioArtist,radioSong,fallback:artwork) }
                    else {
                        let pair = RadioArt.pair("",name,performer)
                        if !pair.0.isEmpty { title = pair.0 }; if !pair.1.isEmpty { artist = pair.1 }
                        searchArt(artist,title,fallback:artwork)
                    }
                }
            }
            guard marker == changing else { return }
            if !state.isEmpty { status = ["play":"Afspiller","playing":"Afspiller","pause":"Pause","stop":"Stoppet"][state] ?? state }
        } else if let av = av {
            let time = av.currentTime().seconds; elapsed = time.isFinite ? max(0,time) : 0
            inputSource = "Apple TV"
            if let entry = av.currentItem?.accessLog()?.events.last,entry.indicatedBitrate > 0,entry.indicatedBitrate.isFinite,entry.indicatedBitrate < 100_000_000 { quality = "\(Int(entry.indicatedBitrate/1000)) kbps (stream)" }
            let d = av.currentItem?.duration.seconds ?? 0; total = d.isFinite ? max(0,d) : 0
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
private func palette(_ dark: UIColor,_ light: UIColor) -> Color {
    Color(uiColor:UIColor { traits in traits.userInterfaceStyle == .dark ? dark : light })
}
private let appBackground = palette(UIColor(red:9/255,green:13/255,blue:15/255,alpha:1),UIColor(white:0.93,alpha:1))
private let panel = palette(UIColor(red:21/255,green:32/255,blue:34/255,alpha:1),UIColor(white:0.99,alpha:1))
private let side = palette(UIColor(red:16/255,green:23/255,blue:25/255,alpha:1),UIColor(white:0.86,alpha:1))
private let accent = Color(red: 70/255, green: 214/255, blue: 173/255)
private let muted = palette(UIColor(red:159/255,green:181/255,blue:181/255,alpha:1),UIColor(white:0.3,alpha:1))
private let artwork = Color(red: 16/255, green: 43/255, blue: 43/255)

private func coverAccent(_ image:UIImage)->Color? {
    guard let cg = image.cgImage else { return nil }
    var bytes = [UInt8](repeating:0,count:16*16*4)
    let color:UIColor? = bytes.withUnsafeMutableBytes { raw in
        guard let context = CGContext(data:raw.baseAddress,width:16,height:16,bitsPerComponent:8,bytesPerRow:64,space:CGColorSpaceCreateDeviceRGB(),bitmapInfo:CGImageAlphaInfo.premultipliedLast.rawValue) else { return nil }
        context.draw(cg,in:CGRect(x:0,y:0,width:16,height:16))
        let p = raw.bindMemory(to:UInt8.self)
        var r:CGFloat=0,g:CGFloat=0,b:CGFloat=0,weight:CGFloat=0
        for i in stride(from:0,to:p.count,by:4) {
            let rr=CGFloat(p[i])/255,gg=CGFloat(p[i+1])/255,bb=CGFloat(p[i+2])/255
            let hi=max(rr,max(gg,bb)),lo=min(rr,min(gg,bb)),sat=hi-lo
            if p[i+3]<128 || hi<0.24 || sat<0.15 { continue }
            r += rr*sat; g += gg*sat; b += bb*sat; weight += sat
        }
        guard weight>1 else { return nil }
        var hue:CGFloat=0,sat:CGFloat=0,val:CGFloat=0,alpha:CGFloat=0
        UIColor(red:r/weight,green:g/weight,blue:b/weight,alpha:1).getHue(&hue,saturation:&sat,brightness:&val,alpha:&alpha)
        return UIColor { traits in UIColor(hue:hue,saturation:min(0.82,max(0.45,sat)),brightness:traits.userInterfaceStyle == .dark ? 0.9 : 0.65,alpha:1) }
    }
    return color.map{Color(uiColor:$0)}
}
private struct LinuxPanel: ViewModifier {
    func body(content: Content) -> some View {
        content.padding(24).frame(maxWidth: .infinity, alignment: .leading)
            .background(panel, in: RoundedRectangle(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(muted.opacity(0.22), lineWidth: 1))
    }
}
private enum Page: String, CaseIterable {
    case home = "Hjem", radio = "Radio", favorites = "Favoritter", music = "Musik", sound = "Lyd", rooms = "Multirum", settings = "Indstillinger"
    var symbol: String {
        switch self {
        case .home: return "house"
        case .radio: return "radio"
        case .favorites: return "heart"
        case .music: return "music.note.list"
        case .sound: return "speaker.wave.2"
        case .rooms: return "speaker.2"
        case .settings: return "gearshape"
        }
    }
}
private struct RoomNowPlaying: Identifiable {
    let id:String
    let name:String
    let title:String
    let artist:String
    let station:String
    let artwork:URL?
    let playing:Bool
    let members:[String]
    var started:Date = .distantPast
}
private func roomNow(_ d:DiscoveredDevice,pairing:Bool) async -> RoomNowPlaying? {
    guard localIP(d.ip) else { return nil }
    for e in [Endpoint(ip:d.ip,scheme:"https",port:nil),Endpoint(ip:d.ip,scheme:"http",port:nil),Endpoint(ip:d.ip,scheme:"https",port:4443)] {
        guard let raw = try? await command(e,"getPlayerStatus",pairing:pairing) else { continue }
        let j = json(raw)
        let state = RadioArt.value(j,["status"]).lowercased()
        guard ["play","playing","pause","stop","paused","idle","loading"].contains(state) else { continue }
        let playing = state == "play" || state == "playing"
        let m = RadioArt.metadata(json((try? await command(e,"getMetaInfo")) ?? ""))
        let station = decodeTitle(RadioArt.value(m,["station","radioName","stationName"]).isEmpty ? RadioArt.value(j,["station","radioName","stationName"]) : RadioArt.value(m,["station","radioName","stationName"]))
        let rawTitle = RadioArt.value(m,["title"]), rawArtist = RadioArt.value(m,["artist"])
        let pair = RadioArt.pair(station,decodeTitle(rawTitle.isEmpty ? RadioArt.value(j,["title"]) : rawTitle),decodeTitle(rawArtist.isEmpty ? RadioArt.value(j,["artist"]) : rawArtist))
        let list = json((try? await command(e,"multiroom:getSlaveList")) ?? "")["slave_list"] as? [[String:Any]] ?? []
        let members = list.map{str($0,"ip")}.filter{localIP($0) && $0 != d.ip}
        return RoomNowPlaying(id:d.ip,name:d.name.isEmpty ? d.ip : d.name,title:pair.0,artist:pair.1,station:station,artwork:RadioArt.cover(m,host:d.ip) ?? RadioArt.cover(j,host:d.ip),playing:playing,members:members)
    }
    return nil
}
private struct WiiMNowView: View {
    @ObservedObject var player:Player
    let language:String
    @Environment(\.dismiss) private var dismiss
    @State private var pin = ""
    @State private var records:[RoomNowPlaying] = []
    @State private var image:UIImage?
    @State private var artworkKey = ""
    @State private var showRooms = false
    @State private var refreshID = 0
    @State private var artRefresh = Date.distantPast
    private func tr(_ s:String)->String { TVStrings.translate(s,language) }
    private var selected:RoomNowPlaying? {
        let active = records.filter{$0.playing}
        let members = Set(active.flatMap(\.members))
        if !pin.isEmpty {
            return active.first{$0.members.contains(pin)} ?? records.first{$0.id == pin}
        }
        return active.filter{!members.contains($0.id)}.sorted{$0.started > $1.started}.first
    }
    private var imageTaskKey:String {
        guard let r = selected,r.playing else { return "idle" }
        return r.id+"|"+r.title+"|"+r.artist+"|"+(r.artwork?.absoluteString ?? "")
    }
    var body: some View {
        VStack(spacing:32) {
            HStack {
                Button(tr("Luk")) { dismiss() }
                Spacer()
                Button(tr("Vælg rum")+" · "+(pin.isEmpty ? tr("Automatisk") : (player.candidates.first{$0.ip == pin}?.name ?? pin))) { showRooms = true }
                Button(tr("Find WiiM")) { player.scan() }
            }
            HStack(spacing:50) {
                StationArt(station:player.allStations.first{RadioArt.key($0.name) == RadioArt.key(selected?.station ?? "")},size:560,cover:artworkKey == imageTaskKey ? image : nil)
                VStack(alignment:.leading,spacing:22) {
                    Text(selected?.name ?? "WiiM").font(.title2).foregroundStyle(accent)
                    if let r = selected,r.playing {
                        Text(r.title.isEmpty ? (r.station.isEmpty ? tr("Afspiller") : r.station) : r.title).font(.largeTitle.bold()).lineLimit(3)
                        Text(r.artist).font(.title2).lineLimit(2)
                        Text(r.station).foregroundStyle(muted)
                        if !r.members.isEmpty { Text(r.members.map{ip in player.candidates.first{$0.ip == ip}?.name ?? ip}.joined(separator:" + ")).font(.caption) }
                    } else { Text(tr("Venter på musik")).font(.title2) }
                    Text("\(records.count) WiiM").font(.caption).foregroundStyle(muted)
                    Text(tr("Visningen ændrer ikke lydudgang eller afspilning.")).font(.caption).foregroundStyle(muted)
                }.frame(maxWidth:.infinity,alignment:.leading)
            }
        }.padding(55).frame(maxWidth:.infinity,maxHeight:.infinity).background(appBackground.ignoresSafeArea())
        .confirmationDialog(tr("Vælg rum"),isPresented:$showRooms,titleVisibility:.visible) {
            Button(tr("Automatisk")) { pin = ""; refreshID += 1 }
            ForEach(player.candidates) { d in Button(d.name.isEmpty ? d.ip : d.name) { pin = d.ip; refreshID += 1 } }
            Button(tr("Luk"),role:.cancel) {}
        }
        .onExitCommand { dismiss() }
        .task(id:refreshID) {
            while !Task.isCancelled {
                let candidates = Array(player.candidates.prefix(24))
                let chosen = pin
                var fresh:[RoomNowPlaying] = []
                for start in stride(from:0,to:candidates.count,by:4) {
                    if Task.isCancelled { return }
                    let batch = Array(candidates[start..<min(start+4,candidates.count)])
                    await withTaskGroup(of:RoomNowPlaying?.self) { group in
                        for d in batch { group.addTask { await roomNow(d,pairing:!chosen.isEmpty && d.ip == chosen) } }
                        for await item in group { if let item = item { fresh.append(item) } }
                    }
                }
                if Task.isCancelled { return }
                records = fresh.map { r in
                    var v = r
                    if v.playing { v.started = records.first{$0.id == r.id && $0.playing}?.started ?? Date() }
                    return v
                }
                if artworkKey != imageTaskKey || (image == nil && Date().timeIntervalSince(artRefresh)>60) {
                    let key = imageTaskKey; artworkKey = key; image = nil; artRefresh = Date()
                    if let r = selected,r.playing,UserDefaults.standard.object(forKey:"tv.lookup") as? Bool ?? true {
                        let online = await RadioArt.search(r.artist,r.title)
                        for url in [online,r.artwork].compactMap({$0}) {
                            var req = URLRequest(url:url); req.timeoutInterval = 8
                            if let (data,response) = try? await URLSession.shared.data(for:req),
                               (response as? HTTPURLResponse)?.statusCode == 200,data.count < 8_000_000,
                               let art = UIImage(data:data),!Task.isCancelled,imageTaskKey == key { image = art; break }
                        }
                    }
                }
                try? await Task.sleep(nanoseconds:4_000_000_000)
            }
        }
    }
}
private struct StationArt: View {
    let station: Station?
    let size: CGFloat
    var cover: UIImage? = nil
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 20).fill(cover == nil && station?.logo != nil ? Color.white : artwork)
            if let cover = cover { Image(uiImage:cover).resizable().scaledToFit().clipShape(RoundedRectangle(cornerRadius:12)) }
            else if let name = station?.logo, let image = UIImage(named: name) {
                Image(uiImage: image).resizable().scaledToFit().padding(size * 0.12)
            } else if let url = Bundle.main.url(forResource:"wiim_logo",withExtension:"png"),let logo = UIImage(contentsOfFile:url.path) {
                Image(uiImage:logo).resizable().scaledToFit().padding(size*0.08)
            } else {
                Image(systemName: "music.note").font(.system(size: size * 0.4)).foregroundStyle(accent)
            }
        }.frame(width: size, height: size)
    }
}
private struct SidebarButton:ButtonStyle {
    func makeBody(configuration:Configuration) -> some View {
        configuration.label.opacity(configuration.isPressed ? 0.72 : 1)
    }
}
private enum RemoteFocus: Hashable {
    case menu(Page)
    case entry
    case firstAction, tools
}
private struct HomeView: View {
    @FocusState private var remoteFocus: RemoteFocus?
    @State private var focusRequest = 0
    @State private var scrollRequest = 0
    private func enter(_ item:Page) {
        page = item
        scrollRequest += 1
        focusRequest += 1
        remoteFocus = .entry
    }
    private func moveMenu(_ item:Page,_ direction:MoveCommandDirection) {
        let pages = Page.allCases
        let i = pages.firstIndex(of:item) ?? 0
        switch direction {
        case .right: enter(item)
        case .up: remoteFocus = .menu(pages[max(0,i-1)])
        case .down: remoteFocus = .menu(pages[min(pages.count-1,i+1)])
        default: break
        }
    }
    private var entryTitle:String {
        switch page {
        case .home: return "Fuldskærm"
        case .radio,.favorites: return "Søg efter radiostation"
        case .music: return "Find musik på lokalnettet"
        case .sound: return "Hent lyd og enhedsindstillinger"
        case .rooms: return "Hent rum"
        case .settings: return "Find enheder"
        }
    }
    private func entryAction() {
        switch page {
        case .home: showFull = true
        case .radio,.favorites: remoteFocus = .firstAction
        case .music: network.scan()
        case .sound:
            if player.connected { player.refreshSound() } else { enter(.settings) }
        case .rooms:
            if player.connected { player.getRooms() } else { enter(.settings) }
        case .settings: player.scan()
        }
    }
    private var contentHeader: some View {
        HStack(spacing:18) {
            Button { entryAction() } label: {
                Label(tr(entryTitle),systemImage:page == .home ? "arrow.up.left.and.arrow.down.right" : page.symbol).font(.system(size:30,weight:.semibold)).lineLimit(1).minimumScaleFactor(0.75)
            }.buttonStyle(.bordered).focused($remoteFocus,equals:.entry)
            .onMoveCommand { direction in
                switch direction {
                case .left: remoteFocus = .menu(page)
                case .down: remoteFocus = .firstAction
                case .right: remoteFocus = page == .home ? .tools : .firstAction
                default: break
                }
            }
            Spacer()
            if page == .home {
                Button { enter(.sound) } label: { Label("EQ",systemImage:"slider.horizontal.3") }.focused($remoteFocus,equals:.tools)
                Button { showWiiMNow = true } label: { Label("WiiM",systemImage:"hifispeaker.2") }
                airButton
                styleButton
            }
            Button { remoteFocus = .menu(page) } label: {
                Image(systemName:"arrow.left").accessibilityLabel(tr("Til menu"))
            }.buttonStyle(.bordered)
        }
    }
    @StateObject private var player = Player()
    @StateObject private var network = NetworkMusic()
    @State private var smbHost = ""
    @State private var smbUser = ""
    @State private var smbPassword = ""
    @State private var smbManualShare = ""
    @State private var page: Page = .home
    @State private var query = ""
    @State private var customName = ""
    @State private var customURL = ""
    @State private var showFull = false
    @State private var showWiiMNow = false
    @StateObject private var updates = TVUpdates()
    @State private var showUpdate = false
    @State private var airInfo = false
    @State private var showStyles = false
    @Environment(\.scenePhase) private var phase
    @AppStorage("tv.lookup") private var lookup = true
    @AppStorage("tv.recent") private var recentName = ""
    @AppStorage("tv.scopeStyle") private var style = 4
    private let styles = ["Søjler","Spejl","Bølger","Prikker","VU · Rav","VU · Nat"]
    @State private var newDeviceName = ""
    @State private var removeMember: RoomMember?
    @State private var trackName = ""
    @State private var trackURL = ""
    @State private var m3uURL = ""
    @State private var playlistName = ""
    @State private var musicFilter = ""
    @AppStorage("tv.language") private var language = "da"
    @AppStorage("tv.theme") private var theme = "dark"
    @AppStorage("tv.accent") private var accentName = "mint"
    @AppStorage("tv.spectrum") private var spectrum = true
    private var accent: Color {
        if accentName == "auto",let image = player.cover ?? player.currentStation.flatMap({$0.logo}).flatMap({UIImage(named:$0)}),let color = coverAccent(image) { return color }
        switch accentName { case "blue": return .blue; case "purple": return .purple; case "orange": return .orange; case "pink": return .pink; case "red": return .red; default: return Color(red:0.27,green:0.84,blue:0.68) }
    }
    private func tr(_ value:String) -> String { TVStrings.translate(value,language) }
    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            header
            HStack(alignment: .top, spacing: 24) {
                sidebar
                VStack(alignment:.leading,spacing:12) {
                    contentHeader
                    ScrollViewReader { proxy in
                        ScrollView {
                            VStack(alignment: .leading, spacing: 24) {
                                Color.clear.frame(height:1).id("pageTop")
                                switch page {
                                case .home: dashboard
                                case .radio: radioPage(false)
                                case .favorites: radioPage(true)
                                case .music: musicPage
                                case .sound: soundPage
                                case .rooms: roomsPage
                                case .settings: settingsPage
                                }
                            }.frame(maxWidth: .infinity, alignment: .leading).padding(10)
                        }.onChange(of:page) { _,_ in proxy.scrollTo("pageTop",anchor:.top) }
                        .onChange(of:scrollRequest) { _,_ in proxy.scrollTo("pageTop",anchor:.top) }
                    }
                }.frame(maxWidth: .infinity, maxHeight: .infinity).focusSection()
            }.frame(maxHeight: .infinity)
            if page != .home && (player.currentStation != nil || player.audible || player.queueIndex != nil) { compactPlayer }
            HStack {
                Text("Videreudviklet af HDUUS i samarbejde med ChatGPT").foregroundStyle(muted)
                Spacer()
                Text("tvOS 1.6 Beta").foregroundStyle(muted)
            }.font(.caption2)
        }.padding(.horizontal,18).padding(.vertical,10)
        .background(appBackground.ignoresSafeArea())
        .preferredColorScheme(theme == "auto" ? nil : (theme == "light" ? .light : .dark))
        .tint(accent)
        .onPlayPauseCommand { player.toggle() }
        .onChange(of:player.currentStation?.name) { _,station in if let station { recentName = station } }
        .fullScreenCover(isPresented:$airInfo) { airHelp }
        .fullScreenCover(isPresented:$showWiiMNow) { WiiMNowView(player:player,language:language) }
        .fullScreenCover(isPresented:$showUpdate) { if let r = updates.release { UpdateCard(release:r,language:language) } }
        .onChange(of:phase) { _,state in
            if state == .background { player.stopOwnedPlayback() }
        }
        .task(id:focusRequest) {
            guard focusRequest > 0 else { return }
            await Task.yield()
            if !Task.isCancelled { remoteFocus = .entry }
        }
        .task {
            player.start()
            while !Task.isCancelled {
                await player.poll()
                try? await Task.sleep(nanoseconds: 3_000_000_000)
            }
        }
    }
    private var header: some View {
        HStack(spacing: 20) {
            if let url = Bundle.main.url(forResource: "wiim_logo", withExtension: "png"),
               let image = UIImage(contentsOfFile: url.path) {
                Image(uiImage: image).resizable().scaledToFit().frame(width: 86, height: 86)
            } else {
                Image(systemName: "music.note.house.fill").font(.system(size: 60)).foregroundStyle(accent)
            }
            VStack(alignment: .leading, spacing: 4) {
                Text("Home Audio Player").font(.system(size:42,weight:.bold))
                Text("unofficial controller for wiim devices").font(.caption).foregroundStyle(muted)
            }
            Spacer()
            if let r = updates.release {
                Button { showUpdate = true } label: { Label(tr("Ny version")+" · "+String(r.tag_name.dropFirst(5)),systemImage:"qrcode") }.buttonStyle(.borderedProminent)
            }
            Button { enter(.settings) } label: {
                VStack(alignment: .leading, spacing: 4) {
                    Label(player.output, systemImage: player.connected || player.renderer != nil ? "hifispeaker" : "appletv")
                        .font(.headline)
                    Text(tr(player.status)).font(.caption).lineLimit(1).minimumScaleFactor(0.75).frame(maxWidth:580,alignment:.leading)
                }
            }.buttonStyle(.bordered)
        }.padding(10).background(side, in: RoundedRectangle(cornerRadius: 14))
    }
    private var sidebar: some View {
        VStack(alignment:.leading,spacing:8) {
            ScrollView {
                VStack(alignment:.leading,spacing:6) {
                    ForEach(Page.allCases,id:\.self) { item in
                        Button { enter(item) } label: {
                            HStack(spacing:12) {
                                Image(systemName:item.symbol).font(.system(size:26,weight:.medium)).frame(width:33)
                                Text(tr(item.rawValue)).font(.system(size:30,weight:.semibold)).lineLimit(1).minimumScaleFactor(0.7)
                                Spacer(minLength:0)
                                Image(systemName:"chevron.right").font(.system(size:20,weight:.medium))
                            }.padding(.horizontal,12).frame(height:60)
                            .foregroundStyle(remoteFocus == .menu(item) ? Color.black : Color.primary)
                            .background(remoteFocus == .menu(item) ? accent : page == item ? accent.opacity(0.18) : Color.clear,in:RoundedRectangle(cornerRadius:10))
                        }.buttonStyle(SidebarButton())
                        .focused($remoteFocus,equals:.menu(item))
                        .onMoveCommand { direction in moveMenu(item,direction) }
                    }
                }.padding(8)
            }.focusSection()

        }.padding(10).frame(width:306).frame(maxHeight:.infinity)
        .background(side,in:RoundedRectangle(cornerRadius:14))
    }
    private var dashboard: some View {
        VStack(alignment:.leading,spacing:22) {
            nowPlaying
            if let recent = player.allStations.first(where: { $0.name == recentName }) {
                Text(tr("Senest spillet")).font(.headline).foregroundStyle(muted)
                stationRow(recent)
            }
            HStack {
                Label(tr("Dansk radio"),systemImage:"radio").font(.title3.bold())
                Spacer()
                Button(tr("Al radio ›")) { enter(.radio) }
            }
            ForEach(["DR P1","DR P3","Radio Soft","NOVA","Radio Als"],id:\.self) { name in
                if let station = Station.all.first(where:{$0.name == name}) { stationRow(station) }
            }
        }
    }
    private var artTitle:String { player.currentStation?.name ?? player.title }
    private var artInfo:String {
        if player.currentStation == nil { return player.artist }
        let info = [player.radioArtist,player.radioSong].filter{!$0.isEmpty}.joined(separator:"  ·  ")
        return info.isEmpty ? tr("Venter på sanginformation …") : info
    }
    private var styleButton: some View {
        Button {
            showStyles = true
        } label: {
            Label(spectrum && styles.indices.contains(style) ? tr(styles[style]) : tr("Lydgrafik"),systemImage:"waveform").lineLimit(1)
        }.buttonStyle(.bordered)
        .confirmationDialog(tr("Vælg lydgrafik"),isPresented:$showStyles,titleVisibility:.visible) {
            ForEach(styles.indices,id:\.self) { i in Button(tr(styles[i])) { style = i; spectrum = true } }
            Button(tr("Slå fra")) { spectrum = false }
            Button(tr("Luk"),role:.cancel) { }
        }
    }
    private var airButton:some View {
        Button { airInfo = true } label: { Label("AirPlay",systemImage:"airplayaudio") }.buttonStyle(.bordered)
    }
    private var nowPlaying: some View {
        deck(false)
        .fullScreenCover(isPresented:$showFull) {
            VStack(spacing:45) {
                HStack {
                    Label(tr("Nu afspilles").uppercased(),systemImage:"waveform").foregroundStyle(accent).font(.headline)
                    Spacer()
                    styleButton
                    Button(tr("Luk")) { showFull = false }
                }
                deck(true)
            }.padding(.horizontal,64).frame(maxWidth:.infinity,maxHeight:.infinity)
            .background(appBackground.ignoresSafeArea()).tint(accent)
            .onExitCommand { showFull = false }
            .onPlayPauseCommand { player.toggle() }
        }
    }
    private func deck(_ large:Bool) -> some View {
        HStack(alignment:.center,spacing:large ? 48 : 34) {
            Button { showFull.toggle() } label: {
                StationArt(station:player.currentStation,size:large ? 625 : 430,cover:player.cover)
                    .shadow(color:.black.opacity(0.23),radius:18,y:8)
            }.buttonStyle(.plain).focused($remoteFocus,equals:.firstAction)
            .accessibilityLabel(tr(large ? "Luk" : "Fuld skærm"))
            VStack(alignment:.leading,spacing:large ? 24 : 14) {
                Text(artTitle).font(.system(size:large ? 58 : 42,weight:.bold)).lineLimit(2).minimumScaleFactor(0.75)
                if !artInfo.isEmpty {
                    Text(artInfo).font(.system(size:large ? 42 : 32,weight:.medium)).lineLimit(2).minimumScaleFactor(0.75)
                }
                Text(player.output+"   ·   "+tr(player.status)).font(.caption).foregroundStyle(accent).lineLimit(1).minimumScaleFactor(0.75)
                if !player.quality.isEmpty || !player.inputSource.isEmpty { Text([player.inputSource,player.quality].filter{!$0.isEmpty}.joined(separator:" · ")).font(.caption2).foregroundStyle(muted).lineLimit(1) }
                if spectrum {
                    TVScope(style:style,tint:accent,read:{ player.waveMeter.snapshot() },playing:player.audible)
                        .frame(height:style >= 4 ? (large ? 270 : 192) : (large ? 182 : 108))
                }
                if player.total > 0 {
                    HStack {
                        Button("−15s") { player.seek(-15) }
                        ProgressView(value:min(player.elapsed,player.total),total:player.total).tint(accent)
                        Button("+15s") { player.seek(15) }
                    }.font(.caption).disabled(player.busy)
                }
                controls
                if large && player.currentStation != nil {
                    HStack {
                        Button { player.advance(-1) } label: { Label(tr("Forrige kanal"),systemImage:"backward.end.fill") }
                        Button { player.advance(1) } label: { Label(tr("Næste kanal"),systemImage:"forward.end.fill") }
                    }.buttonStyle(.bordered).disabled(player.busy || !player.nextAvailable)
                }
                volumeControls
            }.frame(maxWidth:.infinity,alignment:.leading)
        }.modifier(LinuxPanel())
    }
    private var controls:some View {
        HStack(spacing:18) {
            Button { player.advance(-1) } label: { Image(systemName:"backward.end.fill") }.accessibilityLabel(tr(player.currentStation == nil ? "Forrige nummer" : "Forrige kanal")).disabled(!player.previousAvailable)
            Button { player.toggle() } label: {
                Image(systemName:player.audible ? "pause.fill" : "play.fill").frame(minWidth:58)
            }.buttonStyle(.borderedProminent).tint(accent)
            Button { player.stop() } label: { Image(systemName:"stop.fill") }
            Button { player.advance(1) } label: { Image(systemName:"forward.end.fill") }.accessibilityLabel(tr(player.currentStation == nil ? "Næste nummer" : "Næste kanal")).disabled(!player.nextAvailable)
            if let station = player.currentStation {
                Button { player.favorite() } label: {
                    Image(systemName:player.favorites.contains(station.name) ? "heart.fill" : "heart")
                }
            }
        }.buttonStyle(.bordered).disabled(player.busy)
    }
    private var compactPlayer:some View {
        HStack(spacing:22) {
            Button { enter(.home) } label: {
                HStack(spacing:16) {
                    StationArt(station:player.currentStation,size:68,cover:player.cover)
                    VStack(alignment:.leading,spacing:2) {
                        Text(artTitle).font(.headline).lineLimit(1)
                        Text(artInfo.isEmpty ? player.output : artInfo).lineLimit(1).font(.caption2)
                    }
                }.frame(maxWidth:.infinity,alignment:.leading)
            }.buttonStyle(.plain)
            if spectrum {
                TVScope(style:1,tint:accent,read:{ player.waveMeter.snapshot() },playing:player.audible).frame(width:210,height:52)
            }
            controls
        }.padding(16).background(panel,in:RoundedRectangle(cornerRadius:18)).focusSection()
    }
    private var updateControls: some View {
        VStack(alignment:.leading,spacing:18) {
            Text("Home Audio Player   ·   tvOS 1.6 Beta").font(.headline)
            HStack {
                Button(tr("Søg efter opdateringer")) { Task { await updates.check(true) } }.disabled(updates.checking)
                if updates.checking { ProgressView() }
                if !updates.result.isEmpty { Text(tr(updates.result)).font(.caption).foregroundStyle(muted) }
            }
            if let r = updates.release {
                Button { showUpdate = true } label: { Label(r.tag_name,systemImage:"qrcode") }
            }
            Text(tr("Manuel opdatering. IPA-filer installeres med Sideloadly eller KodiTVBox.")).font(.caption).foregroundStyle(muted)
        }
    }
    private var airHelp: some View {
        VStack(spacing:32) {
            Image(systemName:"airplayaudio").font(.system(size:110)).foregroundStyle(accent)
            Text("AirPlay  ·  Apple TV").font(.title.bold())
            Text(tr("På din iPhone åbner du Kontrolcenter. Tryk på AirPlay i musikfeltet, og vælg dit Apple TV på samme Wi-Fi."))
            Text(tr("Apple TV håndterer lyden. Appens VU-metre og cover følger kun musik afspillet i appen.")).font(.caption).foregroundStyle(muted)
            Button(tr("Luk")) { airInfo = false }
        }.multilineTextAlignment(.center).frame(maxWidth:1120)
    }
    private var volumeControls: some View {
        HStack(spacing: 16) {
            Button { player.changeVolume(-5) } label: { Image(systemName: "minus") }.buttonStyle(.bordered)
                .disabled(!player.volumeAvailable || player.busy)
            if player.volumeAvailable {
                ProgressView(value: Double(player.volume), total: 100).tint(accent)
                Text("\(player.volume)%").font(.headline).monospacedDigit()
            } else {
                Text(tr("Lydstyrke: brug fjernbetjeningen")).foregroundStyle(muted).font(.caption)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            Button { player.changeVolume(5) } label: { Image(systemName: "plus") }.buttonStyle(.bordered)
                .disabled(!player.volumeAvailable || player.busy)
        }
    }
    private func stationRow(_ s: Station) -> some View {
        HStack(spacing: 12) {
            Button { player.play(s); enter(.home) } label: {
                HStack(spacing: 14) {
                    StationArt(station: s, size: 54)
                    Text(s.name).font(.caption).lineLimit(1)
                    Spacer()
                    Image(systemName: "play.fill").foregroundStyle(accent)
                }.frame(maxWidth: .infinity, alignment: .leading)
            }.buttonStyle(.bordered).disabled(player.busy)
            Button {
                if player.favorites.contains(s.name) { player.favorites.remove(s.name) }
                else { player.favorites.insert(s.name) }
                UserDefaults.standard.set(player.favorites.sorted(), forKey: "radio.favorites")
            } label: { Image(systemName: player.favorites.contains(s.name) ? "heart.fill" : "heart") }
                .buttonStyle(.bordered)
        }
    }
    private func radioPage(_ favorites: Bool) -> some View {
        VStack(alignment: .leading, spacing: 18) {
            Text(tr(favorites ? "Favoritter" : "Radio • Danmark og udlandet")).font(.title2.bold())
            TextField(tr("Søg efter radiostation"), text: $query).focused($remoteFocus,equals:.firstAction)
            let stations = player.allStations.filter { (!favorites || player.favorites.contains($0.name)) &&
                (query.isEmpty || $0.name.localizedCaseInsensitiveContains(query)) }
            Text("\(stations.count) stationer").font(.caption).foregroundStyle(muted)
            if stations.isEmpty { Text(tr(favorites ? "Ingen favoritter endnu" : "Ingen stationer fundet")).foregroundStyle(muted) }
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 18), GridItem(.flexible(), spacing: 18)], spacing: 14) {
                ForEach(stations) { s in stationRow(s) }
            }
            if !favorites {
                Button(tr("Søg i Radio Browser")) { player.searchDirectory(query) }.disabled(player.directoryBusy || query.isEmpty)
                ForEach(player.directory) { station in
                    HStack { stationRow(station); Button(tr("Gem")) { player.addStation(station.name,station.url.absoluteString) } }
                }
                Text(tr("Tilføj radiolink")).font(.title3.bold())
                TextField(tr("Navn"),text:$customName)
                TextField("https://",text:$customURL)
                Button(tr("Gem")) { player.addStation(customName,customURL) }
                ForEach(player.custom) { station in
                    HStack { Text(station.name); Spacer(); Button(tr("Fjern")) { player.removeStation(station) } }
                }
            }
        }.modifier(LinuxPanel()).onAppear { query = "" }
    }
    private var networkPage: some View {
        VStack(alignment:.leading,spacing:16) {
            Button(tr("Find musik på lokalnettet")) { network.scan() }.focused($remoteFocus,equals:.firstAction)
            if network.busy { ProgressView() }
            Text("DLNA / UPnP").font(.title3.bold())
            ForEach(network.servers) { server in
                Button { network.select(server) } label: { Label(server.name,systemImage:"externaldrive.connected.to.line.below") }.disabled(network.busy)
            }
            if network.selected != nil {
                Text(network.folderName).font(.headline)
                if network.canBack { Button(tr("Tilbage")) { network.back() }.disabled(network.busy) }
                ForEach(network.entries) { item in
                    HStack {
                        Button {
                            if item.folder { network.open(item) }
                            else { player.playNetwork(item,entries:network.entries); enter(.home) }
                        } label: { Label(item.name,systemImage:item.folder ? "folder" : "music.note") }.disabled(network.busy || player.busy)
                        if let url = item.url { Button { player.enqueue(MusicTrack(name:item.name,url:url,artist:item.artist,art:item.cover)) } label: { Image(systemName:"text.badge.plus") } }
                    }
                }
                if network.canLoadMore { Button(tr("Vis flere")) { network.loadFolder(append:true) }.disabled(network.busy) }
            }
            Text("SMB / Windows / NAS").font(.title3.bold())
            ForEach(network.smbHosts) { host in
                Button { smbHost = host.ip } label: { Label(host.name.isEmpty ? host.ip : host.name,systemImage:"desktopcomputer") }
            }
            TextField(tr("Serverens IP eller .local-navn"),text:$smbHost)
            TextField(tr("Brugernavn (eller guest)"),text:$smbUser)
            SecureField(tr("Adgangskode"),text:$smbPassword)
            Button(tr("Forbind SMB")) { network.login(smbHost,smbUser,smbPassword); smbPassword = "" }.disabled(network.busy)
            if network.smbConnected {
                ForEach(network.shares,id:\.self) { share in Button { network.selectShare(share) } label: { Label(share,systemImage:"folder") }.disabled(network.busy) }
                TextField(tr("Navn på delt mappe"),text:$smbManualShare)
                Button(tr("Åbn delt mappe")) { network.selectShare(smbManualShare) }.disabled(network.busy || smbManualShare.isEmpty)
            }
            if !network.smbShare.isEmpty {
                Text(network.folderName).font(.headline)
                Text(tr("SMB afspilles på Apple TV; vælg DLNA for WiiM.")).font(.caption).foregroundStyle(muted)
                if network.canBack { Button(tr("Tilbage")) { network.back() }.disabled(network.busy) }
                ForEach(network.files) { file in
                    Button {
                        if file.folder { network.openSMB(file) }
                        else { network.download(file) { url in player.playSMBFile(url,name:file.name); enter(.home) } }
                    } label: { Label(file.name,systemImage:file.folder ? "folder" : "music.note") }.disabled(network.busy || player.busy)
                }
            }
            Text(network.message).foregroundStyle(muted)
        }
    }
    private var musicPage: some View {
        VStack(alignment:.leading,spacing:20) {
            Text(tr("Musikbibliotek")).font(.title2.bold())
            networkPage
            Divider()
            Text(tr("Gemte musiklinks og spillelister")).font(.title3.bold())
            TextField(tr("Navn"),text:$trackName)
            TextField("http://server/music/track.mp3",text:$trackURL)
            Button(tr("Tilføj musiklink")) { player.addTrack(trackName,trackURL) }
            TextField("http://server/music/list.m3u",text:$m3uURL)
            Button(tr("Importér M3U")) { player.importMusic(m3uURL) }.disabled(player.musicBusy)
            if player.musicBusy { ProgressView() }
            TextField(tr("Søg i musik"),text:$musicFilter)
            LazyVStack(alignment:.leading,spacing:10) {
                ForEach(player.library.filter { musicFilter.isEmpty || $0.name.localizedCaseInsensitiveContains(musicFilter) }) { track in
                    HStack {
                        Text(track.name).lineLimit(1); Spacer()
                        Button { let tracks = player.library.filter { musicFilter.isEmpty || $0.name.localizedCaseInsensitiveContains(musicFilter) }; if let i = tracks.firstIndex(of:track) { player.playList(tracks,i); enter(.home) } } label: { Image(systemName:"play.fill") }.disabled(player.busy)
                        Button { player.enqueue(track) } label: { Image(systemName:"text.badge.plus") }
                        Button { player.removeLibrary(track.id) } label: { Image(systemName:"trash") }
                    }
                }
            }
            Text(tr("Afspilningskø")).font(.title2.bold())
            HStack {
                Button(tr(player.shuffle ? "Bland: Til" : "Bland: Fra")) { player.toggleShuffle() }
                Button(tr(player.repeatMode == 2 ? "Gentag ét nummer" : player.repeatMode == 1 ? "Gentag alle" : "Gentag: Fra")) { player.cycleRepeat() }
            }.buttonStyle(.bordered)
            HStack {
                Button(tr("Afspil kø")) { if let first = player.queue.first { player.playMusic(first,index:0); enter(.home) } }.disabled(player.queue.isEmpty || player.busy)
                Button(tr("Ryd kø")) { player.clearQueue() }
            }
            LazyVStack(alignment:.leading,spacing:10) {
                ForEach(player.queue) { track in
                    let index = player.queue.firstIndex(where:{$0.id == track.id}) ?? 0
                    HStack {
                        Text(track.name).lineLimit(1).foregroundStyle(player.queueIndex == index ? accent : Color.primary)
                        Spacer()
                        Button { player.playMusic(track,index:index); enter(.home) } label: { Image(systemName:"play.fill") }.disabled(player.busy)
                        Button { player.moveQueue(track.id,-1) } label: { Image(systemName:"arrow.up") }.disabled(index == 0)
                        Button { player.moveQueue(track.id,1) } label: { Image(systemName:"arrow.down") }.disabled(index == player.queue.count-1)
                        Button { player.removeQueue(track.id) } label: { Image(systemName:"trash") }
                    }
                }
            }
            Text(tr("Spillelister")).font(.title2.bold())
            TextField(tr("Spillelistens navn"),text:$playlistName)
            Button(tr("Gem kø som spilleliste")) { player.savePlaylist(playlistName) }.disabled(player.queue.isEmpty)
            ForEach(player.playlists) { list in
                HStack { Text(list.name); Spacer(); Button(tr("Indlæs")) { player.loadPlaylist(list) }; Button(tr("Fjern")) { player.deletePlaylist(list.id) } }
            }
            Text(tr(player.status)).foregroundStyle(muted)
        }.modifier(LinuxPanel())
    }
    private var soundPage: some View {
        VStack(alignment: .leading, spacing: 24) {
            Text(tr("Lyd og enhedsindstillinger")).font(.title2.bold())
            Text(player.output).font(.title3)
            if !player.deviceDetails.isEmpty { Text(player.deviceDetails).font(.caption).foregroundStyle(muted) }
            if !player.soundMessage.isEmpty { Text(tr(player.soundMessage)).font(.caption).foregroundStyle(muted) }
            if player.loadingSound { ProgressView() }
            Button(tr("Vælg WiiM")) { enter(.settings) }.focused($remoteFocus,equals:.firstAction)
            if !player.connected { Text(tr("Vælg først en WiiM")).foregroundStyle(muted) }
            volumeControls
            Button(tr(player.mutedAudio ? "Slå lyd til" : "Slå lyd fra")) { player.remote("setPlayerCmd:mute:"+(player.mutedAudio ? "0":"1")) }.disabled(!player.connected || player.busy)
            if player.connected {
                TextField(tr("Nyt enhedsnavn"),text:$newDeviceName)
                Button(tr("Omdøb WiiM")) { player.renameDevice(newDeviceName) }.disabled(player.busy || newDeviceName.isEmpty)
                Text(tr("Lydbalance")).font(.title3.bold())
                if let value = player.balance {
                    HStack {
                        Button(tr("Venstre")) { player.setBalance(value-10) }
                        Text("\(value)%").monospacedDigit()
                        Button(tr("Centrér")) { player.setBalance(0) }
                        Button(tr("Højre")) { player.setBalance(value+10) }
                    }.disabled(player.busy)
                } else { Text(tr("Hent lyd og enhedsindstillinger for at læse balance")).font(.caption).foregroundStyle(muted) }
            }
            Text("Equalizer").font(.title3.bold())
            HStack {
                Button(tr("Hent EQ-profiler")) { player.getEQ() }.disabled(!player.connected || player.busy)
                Button(tr("Slå fra")) { player.applyEQ(nil) }.disabled(!player.connected || player.busy)
            }
            LazyVGrid(columns:[GridItem(.adaptive(minimum:220))]) {
                ForEach(player.presets,id:\.self) { preset in Button(preset) { player.applyEQ(preset) }.disabled(player.busy) }
            }
            Text(tr("Grafisk equalizer")).font(.title3.bold())
            Button(tr("Hent EQ-bånd")) { player.loadGraphicEQ() }.disabled(!player.connected || player.busy)
            if !player.bands.isEmpty {
                HStack {
                    Button(tr("Bas −")) { player.adjustTone(true,-1) }
                    Button(tr("Bas +")) { player.adjustTone(true,1) }
                    Button(tr("Diskant −")) { player.adjustTone(false,-1) }
                    Button(tr("Diskant +")) { player.adjustTone(false,1) }
                }.disabled(player.busy)
                LazyVGrid(columns:[GridItem(.adaptive(minimum:300))],spacing:16) {
                    ForEach(player.bands) { band in
                        VStack(spacing:8) {
                            Text("\(band.frequency) Hz").font(.caption)
                            Text(String(format:"%+.1f dB",band.value)).monospacedDigit()
                            HStack {
                                Button("−") { player.adjustBand(band.id,-1) }
                                Button("+") { player.adjustBand(band.id,1) }
                            }
                        }.disabled(player.busy)
                    }
                }
                Button(tr("Gem EQ")) { player.applyGraphicEQ() }.disabled(player.busy)
            }
            Text("Sleep timer").font(.title3.bold())
            HStack {
                ForEach([0,15,30,45,60,90],id:\.self) { m in Button(m == 0 ? tr("Slå fra") : "\(m) min") { player.setTimer(m) }.disabled(player.busy) }
            }
            if let deadline = player.timerDeadline { Text(deadline,style:.timer) }
            HStack {
                Button("Apple TV") { player.useTV() }.buttonStyle(.bordered).disabled(player.busy)
                Button(tr("Vælg WiiM")) { page = .settings }.buttonStyle(.bordered)
            }
        }.modifier(LinuxPanel())
    }
    private var roomsPage: some View {
        VStack(alignment:.leading,spacing:20) {
            Text(tr("Multirum")).font(.title2.bold())
            Text(player.output)
            Button(tr("Vælg WiiM")) { enter(.settings) }.focused($remoteFocus,equals:.firstAction)
            if player.loadingRooms { ProgressView() }
            if !player.roomMessage.isEmpty { Text(tr(player.roomMessage)).foregroundStyle(muted) }
            if !player.connected { Text(tr("Vælg først en WiiM")).foregroundStyle(muted) }
            Button(tr("Find WiiM")) { player.scan() }
            Button(tr("Hent rum")) { if player.connected { player.getRooms() } else { enter(.settings) } }
            if player.rooms.count > 1 {
                HStack {
                    Text(tr("Fælles lydstyrke")); Spacer()
                    Button("−") { player.groupVolume(-5) }.disabled(player.busy)
                    Text("\(player.groupLevel)%").monospacedDigit()
                    Button("+") { player.groupVolume(5) }.disabled(player.busy)
                }
            }
            ForEach(player.rooms) { room in
                HStack {
                    Text(room.name); Spacer()
                    Text(room.volume >= 0 ? "\(room.volume)%" : "—")
                    Button("−") { player.roomVolume(room,-5) }.disabled(player.busy || room.volume < 0)
                    Button("+") { player.roomVolume(room,5) }.disabled(player.busy || room.volume < 0)
                    if room.ip != player.ip { Button(tr("Fjern rum")) { removeMember = room }.disabled(player.busy) }
                }
            }
            Text(tr("Tilføj rum")).font(.title3.bold())
            ForEach(player.candidates.filter { d in d.ip != player.ip && !player.rooms.contains(where:{$0.ip == d.ip}) }) { d in
                Button(d.name.isEmpty ? d.ip : d.name) { player.joinRoom(d) }.disabled(!player.connected || player.busy)
            }
            Button(tr("Opløs gruppe")) { player.remote("multiroom:Ungroup") }.disabled(!player.connected || player.busy)
                .confirmationDialog(tr("Fjern rum"),isPresented:Binding(get:{removeMember != nil},set:{if !$0 {removeMember = nil}}),titleVisibility:.visible) {
                    if let room = removeMember { Button(tr("Fjern")+" "+room.name,role:.destructive) { player.removeRoom(room); removeMember = nil } }
                    Button(tr("Luk"),role:.cancel) { removeMember = nil }
                }
            Text(tr(player.status)).foregroundStyle(muted)
        }.modifier(LinuxPanel())
    }
    private var settingsPage: some View {
        VStack(alignment: .leading, spacing: 20) {
            Text(tr("Indstillinger • Lydudgang")).font(.title2.bold())
            Text(tr("Vælg Apple TV, en DLNA-afspiller eller en WiiM på dit netværk.")).foregroundStyle(muted)
            HStack {
                Button(tr("Find enheder")) { player.scan() }.buttonStyle(.bordered)
                    .disabled(player.scanning || player.busy)
                Button("Apple TV") { player.useTV() }.buttonStyle(.bordered).disabled(player.busy)
            }
            if player.scanning { ProgressView(tr("Søger efter enheder …")) }
            ForEach(player.renderers,id:\.ip) { r in
                Button { player.selectRenderer(r) } label: {
                    HStack {
                        Label(r.name+"  ·  DLNA",systemImage:"hifispeaker.2")
                        Spacer()
                        if player.renderer == r { Image(systemName:"checkmark.circle.fill") }
                    }
                }.disabled(player.busy)
            }
            ForEach(player.candidates) { device in
                Button { player.connect(device.ip) } label: {
                    HStack(spacing: 20) {
                        Image(systemName: "hifispeaker")
                        VStack(alignment: .leading) {
                            Text(device.name.isEmpty ? "WiiM / LinkPlay" : device.name+"  ·  WiiM / LinkPlay").font(.headline)
                            Text(device.ip).font(.caption).foregroundStyle(muted)
                        }
                        Spacer()
                        if player.connected && player.ip == device.ip { Image(systemName: "checkmark.circle.fill").foregroundStyle(accent) }
                    }.frame(maxWidth: .infinity, alignment: .leading)
                }.buttonStyle(.bordered).disabled(player.busy)
            }
            HStack {
                TextField(tr("WiiM IP-adresse"), text: $player.ip).focused($remoteFocus,equals:.firstAction)
                Button(tr("Forbind")) { player.connect(player.ip.trimmingCharacters(in: .whitespacesAndNewlines)) }
                    .buttonStyle(.bordered).disabled(player.busy)
            }
            Text(tr(player.status)).foregroundStyle(muted)
            updateControls
            airButton
            Toggle(tr("Søg efter albumcover hos Apple"),isOn:$lookup)
            Text(tr("Kunstner og sangtitel bruges til opslaget.")).font(.caption).foregroundStyle(muted)
            styleButton
            Text(tr("LIVE viser målt lyd. DEMO er en animation.")).font(.caption).foregroundStyle(muted)
            Text(tr("Sprog")).font(.title3.bold())
            HStack { ForEach(["da","en","de"],id:\.self) { l in Button(["da":"Dansk","en":"English","de":"Deutsch"][l] ?? l) { language = l }.tint(language == l ? accent : muted) } }
            Text(tr("Tema")).font(.title3.bold())
            HStack { ForEach(["dark","light","auto"],id:\.self) { t in Button(tr(["dark":"Mørkt","light":"Lyst","auto":"Automatisk"][t] ?? t)) { theme = t }.tint(theme == t ? accent : muted) } }
            Text(tr("Farver")).font(.title3.bold())
            HStack { ForEach(["auto","mint","blue","purple","orange","pink","red"],id:\.self) { c in Button(c.capitalized) { accentName = c }.tint(accentName == c ? accent : muted) } }
            Button(tr(spectrum ? "Slå animation fra" : "Slå animation til")) { spectrum.toggle() }
            Button(tr(player.mirrorEnabled ? "Slå ekstra radiostrøm fra" : "Slå ekstra radiostrøm til")) { player.setMirror(!player.mirrorEnabled) }
            Text(tr("Ekstra lydløs radiostrøm bruges til sanginfo og lydmåling på WiiM.")).font(.caption).foregroundStyle(muted)
        }.modifier(LinuxPanel())
    }
}
