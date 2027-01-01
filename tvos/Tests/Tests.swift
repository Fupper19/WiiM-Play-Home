
func fixture(_ tag:String, _ beta:Bool = false, _ file:String? = nil, _ draft:Bool = false) -> [String:Any] {
    let name = file ?? "Home-Audio-Player-"+tag+"-unsigned.ipa"
    return ["draft":draft,"prerelease":beta,"tag_name":tag,"assets":[["name":name,"size":1500,"browser_download_url":"https://github.com/Fupper19/WiiM-Play-Home/releases/download/\(tag)/\(name)"]]]
}
func latest(_ entries:[[String:Any]],_ beta:Bool = true) -> String? {
    let d = try! JSONSerialization.data(withJSONObject:entries)
    return try! TVRelease.latest(d,current:"1.5",beta:beta)?.tag_name
}
assert(latest([fixture("tvos-1.5-beta",true),fixture("tvos-1.4.1-beta",true),fixture("google-tv-3.1")]) == nil)
assert(latest([fixture("tvos-1.5")]) == "tvos-1.5")
assert(latest([fixture("tvos-1.10-beta",true),fixture("tvos-1.9")]) == "tvos-1.10-beta")
assert(latest([fixture("tvos-2.0-beta",true)],false) == nil)
assert(latest([fixture("tvos-2.0",false,"wrong.apk"),fixture("tvos-1.8",false,nil,true)]) == nil)
assert(latest([fixture("tvos-1.6-beta2",true),fixture("tvos-1.6-beta3",true)]) == "tvos-1.6-beta3")
assert(latest([fixture("tvos-1.6-beta2",true),fixture("tvos-1.6")]) == "tvos-1.6")
assert(RadioArt.key("P6 BEAT") == "p6beat")
assert(latest([fixture("tvos-1.6-beta",true,"Home-Audio-Player-tvOS-1.6-beta-unsigned.ipa")]) == "tvos-1.6-beta")
print("Nine update and metadata checks passed")

let rawMeta = ["MetaData":[" TITLE ":"Song","ARTIST":"Artist","picurl":"/cover.jpg"]] as [String:Any]
let meta = RadioArt.metadata(rawMeta)
assert(RadioArt.value(meta,["title"]) == "Song")
assert(RadioArt.cover(meta,host:"192.168.1.5")?.absoluteString == "http://192.168.1.5/cover.jpg")
assert(RadioArt.cover(["coverUrl":"http://example.com/a.jpg"],host:"192.168.1.5")?.scheme == "https")
assert(RadioArt.cover(["picurl":"file:///etc/passwd"],host:"192.168.1.5") == nil)
assert(RadioArt.pair("NOVA","NOVA | Artist – Song","").0 == "Song")
assert(RadioArt.pair("NOVA","NOVA | Artist – Song","").1 == "Artist")
print("Additional artwork and metadata checks passed")

assert(TVParity.radioIndex(0,3,-1) == 2)
assert(TVParity.radioIndex(2,3,1) == 0)
assert(TVParity.radioIndex(0,1,1) == nil)
assert(TVParity.musicIndex(2,3,1,repeatAll:false) == nil)
assert(TVParity.musicIndex(2,3,1,repeatAll:true) == 0)
assert(TVParity.musicIndex(0,3,-1,repeatAll:true) == 2)
assert(TVParity.balance("-0.4") == -40)
assert(TVParity.balance("NaN") == nil)
assert(TVParity.validName("Stue") && !TVParity.validName("Stue&bad"))
assert(TVParity.source("31") == "Spotify Connect")
assert(TVParity.quality(["codec":"FLAC","sampleRate":44100,"bitDepth":16]) == "FLAC · 44.1 kHz · 16 bit")
print("Version 1.6 parity checks passed")
