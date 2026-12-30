// SPDX-License-Identifier: GPL-3.0-or-later
import SwiftUI

struct MeterReadout {
    var bins = [Float](repeating:0,count:24)
    var rms: Float = 0
    var peak: Float = 0
}

struct TVScope: View {
    let style: Int
    let tint: Color
    let read: () -> MeterReadout?
    let playing: Bool
    var body: some View {
        TimelineView(.animation(minimumInterval:1.0/30,paused:!playing)) { time in
            let sample = playing ? read() : nil
            let demo = playing && sample == nil
            let t = time.date.timeIntervalSinceReferenceDate
            Canvas { ctx,size in
                if style >= 4 {
                    let s = min(size.width/804,size.height/220)
                    ctx.translateBy(x:(size.width-804*s)/2,y:(size.height-220*s)/2)
                    ctx.scaleBy(x:s,y:s)
                    for i in 0...1 {
                        let level = i == 0 ? sample?.rms : sample?.peak
                        let fake = 0.29+0.14*sin(t*6)+0.09*cos(t*14)+Double(i)*0.23
                        dial(&ctx,i,level.map { Double($0) } ?? (demo ? fake : 0),demo)
                        ctx.translateBy(x:404,y:0)
                    }
                } else {
                    let dx = size.width/24
                    var wave = Path()
                    for i in 0..<24 {
                        let v = sample.map { Double($0.bins[i]) } ?? (demo ? 0.45+0.25*sin(5*t+Double(i)*0.6)+0.18*cos(9*t-Double(i)) : 0)
                        let x = dx*(CGFloat(i)+0.5)
                        let h = max(3,size.height*CGFloat(v)*0.9)
                        if style == 2 {
                            let p = CGPoint(x:x,y:size.height/2+(i.isMultiple(of:2) ? -h : h)/2)
                            if i == 0 { wave.move(to:p) } else { wave.addLine(to:p) }
                        } else if style == 3 {
                            for n in 0...Int(h/12) {
                                let rect = CGRect(x:x-dx*0.36,y:size.height-10-CGFloat(n)*12,width:dx*0.72,height:8)
                                ctx.fill(Path(roundedRect:rect,cornerRadius:3),with:.color(n > Int(size.height/16) ? .orange : tint))
                            }
                        } else {
                            let y = style == 1 ? (size.height-h)/2 : size.height-h
                            let rect = CGRect(x:x-dx*0.32,y:y,width:dx*0.64,height:h)
                            ctx.fill(Path(roundedRect:rect,cornerRadius:dx*0.3),with:.color(tint))
                        }
                    }
                    if style == 2 { ctx.stroke(wave,with:.color(tint),style:StrokeStyle(lineWidth:6,lineCap:.round,lineJoin:.round)) }
                    if demo { ctx.draw(Text("DEMO").font(.system(size:18,weight:.bold)).foregroundColor(.secondary),at:CGPoint(x:38,y:12)) }
                }
            }
        }
    }
    private func dial(_ c:inout GraphicsContext,_ i:Int,_ value:Double,_ demo:Bool) {
        let night = style == 5
        let ink = night ? Color(red:0.73,green:0.96,blue:0.93) : Color(red:0.21,green:0.15,blue:0.09)
        let hot = Color(red:0.89,green:0.21,blue:0.13)
        let colors: [Color] = night ? [Color(red:0.09,green:0.27,blue:0.28),Color(red:0.02,green:0.07,blue:0.09)] : [Color(red:1,green:0.96,blue:0.81),Color(red:0.98,green:0.84,blue:0.55),Color(red:0.72,green:0.47,blue:0.22)]
        c.fill(Path(roundedRect:CGRect(x:3,y:3,width:394,height:212),cornerRadius:16),with:.linearGradient(Gradient(colors:[.gray,.black,.gray]),startPoint:.zero,endPoint:CGPoint(x:0,y:230)))
        c.fill(Path(roundedRect:CGRect(x:8,y:8,width:384,height:202),cornerRadius:12),with:.color(.black))
        c.fill(Path(roundedRect:CGRect(x:13,y:13,width:374,height:192),cornerRadius:9),with:.radialGradient(Gradient(colors:colors),center:CGPoint(x:200,y:158),startRadius:0,endRadius:228))
        func angle(_ db:Double) -> Double { -55+110*pow(10,(db-3)/20) }
        func point(_ degrees:Double,_ radius:Double) -> CGPoint {
            let r = degrees*Double.pi/180
            return CGPoint(x:200+sin(r)*radius,y:200-cos(r)*radius)
        }
        let pivot = CGPoint(x:200,y:200)
        for above in [false,true] {
            var arc = Path()
            arc.addArc(center:pivot,radius:142,startAngle:.degrees(above ? angle(0)-90 : -145),endAngle:.degrees(above ? -35 : angle(0)-90),clockwise:false)
            c.stroke(arc,with:.color(above ? hot : ink),lineWidth:above ? 6 : 2)
        }
        for half in [-40,-30]+Array(-20...6) {
            let d = Double(half)/2, a = angle(d)
            let major = [-40,-20,-10,-6,0,2,4,6].contains(half)
            let color = d > 0 ? hot : ink
            var tick = Path()
            tick.move(to:point(a,142)); tick.addLine(to:point(a,major ? 126 : 135))
            c.stroke(tick,with:.color(color),lineWidth:half == 0 ? 4 : major ? 2 : 1)
            if major {
                let v = (half > 0 ? "+" : "")+String(half/2)
                c.draw(Text(v).font(.system(size:16,weight:.bold)).foregroundColor(color),at:point(a,162))
            }
        }
        c.draw(Text(i == 0 ? "VU" : "PEAK").font(.system(size:27,weight:.heavy)).foregroundColor(ink),at:CGPoint(x:200,y:128))
        c.draw(Text(i == 0 ? "RMS   /   300 ms" : "FAST   /   dB").font(.system(size:12,weight:.bold)).foregroundColor(ink),at:CGPoint(x:200,y:150))
        let a = -55+110*min(1,max(0,value))
        var needle = Path()
        needle.move(to:pivot); needle.addLine(to:point(a,149))
        c.stroke(needle,with:.color(night ? .orange : .brown),lineWidth:3)
        var tip = Path()
        tip.move(to:point(a,108)); tip.addLine(to:point(a,150))
        c.stroke(tip,with:.color(hot),lineWidth:3)
        c.fill(Path(roundedRect:CGRect(x:163,y:180,width:74,height:29),cornerRadius:11),with:.color(.black))
        c.fill(Path(ellipseIn:CGRect(x:191,y:186,width:18,height:18)),with:.color(.gray))
        c.draw(Text(playing ? (demo ? "DEMO" : "LIVE") : "—").font(.system(size:14,weight:.bold)).foregroundColor(ink),at:CGPoint(x:72,y:188))
    }
}
