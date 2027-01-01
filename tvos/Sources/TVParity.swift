// SPDX-License-Identifier: GPL-3.0-or-later
import Foundation
enum TVParity {
    static func radioIndex(_ index:Int,_ count:Int,_ direction:Int)->Int? {
        guard count > 1,(0..<count).contains(index) else { return nil }
        return (index + (direction < 0 ? -1 : 1) + count) % count
    }
    static func musicIndex(_ index:Int,_ count:Int,_ direction:Int,repeatAll:Bool)->Int? {
        guard count > 0,(0..<count).contains(index) else { return nil }
        let next = index + (direction < 0 ? -1 : 1)
        if (0..<count).contains(next) { return next }
        return repeatAll ? (next+count)%count : nil
    }
    static func source(_ mode:String)->String {
        switch mode.trimmingCharacters(in:.whitespacesAndNewlines).lowercased() {
        case "1","airplay": return "AirPlay"
        case "2","dlna": return "DLNA"
        case "3","10","20","wifi","wi-fi": return "Wi-Fi"
        case "4","40","60","line-in","line_in": return "Line In"
        case "5","41","bluetooth","bt": return "Bluetooth"
        case "6","43","optical": return "S/PDIF"
        case "11","51","usb": return "USB"
        case "31","spotify": return "Spotify Connect"
        case "34": return "Lyrion"
        case "36": return "Qobuz"
        case "44": return "RCA"
        case "47": return "Line In 2"
        case "49": return "HDMI"
        case "99": return "Multiroom"
        default:return ""
        }
    }
    static func quality(_ data:[String:Any])->String {
        func number(_ keys:[String])->Int {
            for key in keys {
                for (k,v) in data where k.caseInsensitiveCompare(key) == .orderedSame {
                    if let n = v as? NSNumber { return n.intValue }
                    if let s = v as? String,let n = Int(s) { return n }
                }
            }
            return 0
        }
        var result:[String] = []
        var codec = RadioArt.value(data,["codec","audioCodec","format"]).uppercased().replacingOccurrences(of:"AUDIO/",with:"")
        if codec == "MPEG" { codec = "MP3" }; if codec == "MP4A-LATM" { codec = "AAC" }
        if !codec.isEmpty,codec.count <= 18,codec.range(of:"[A-Z]",options:.regularExpression) != nil,!["UNKNOWN","NULL"].contains(codec) { result.append(codec) }
        let rate = number(["bitRate","bitrate"]), hz = number(["sampleRate","samplerate"]), bits = number(["bitDepth"]), channels = number(["channels"])
        if (1...100_000_000).contains(rate) { result.append("\(rate >= 10000 ? Int((Double(rate)/1000).rounded()) : rate) kbps") }
        if (8000...768000).contains(hz) { result.append("\(Double(hz)/1000 == Double(hz/1000) ? String(hz/1000) : String(format:"%.1f",Double(hz)/1000)) kHz") }
        if (8...64).contains(bits) { result.append("\(bits) bit") }
        if (1...16).contains(channels) { result.append(channels == 1 ? "Mono" : channels == 2 ? "Stereo" : "\(channels) ch") }
        return result.joined(separator:" · ")
    }
    static func balance(_ raw:String)->Int? {
        guard let value = Double(raw.trimmingCharacters(in:.whitespacesAndNewlines)),value.isFinite,abs(value)<=1 else { return nil }
        return Int((value*100).rounded())
    }
    static func validName(_ s:String)->Bool {
        !s.trimmingCharacters(in:.whitespacesAndNewlines).isEmpty && s.utf8.count<=32 &&
        s.rangeOfCharacter(from:CharacterSet.controlCharacters.union(CharacterSet(charactersIn:":&?#"))) == nil
    }
}
