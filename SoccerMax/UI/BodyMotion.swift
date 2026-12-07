// TECHNIQUE ANIMATIONS (2026-12-07). Every drill plays a drawn player doing it, seen from the side (or from the front
// for side-to-side work), so a plank looks like a plank and toe taps look like toe taps. The old top-down board showed
// the same still dot for every core exercise and the same tapping ball for 15 ball-mastery drills.
// Data: `motions` in library.json, written by content/motions.py, which also draws previews with the same maths as
// this file (keep the two in step). A motion is key poses on a loop: joint angles in degrees, the ball, a cue.
import SwiftUI

struct BodyMotion: Codable, Hashable {
    struct Key: Codable, Hashable {
        let t, x, l, fx, tr, lt, ls, rt, rs, lu, lo, ru, ro: Double
        let b: BallRef?
        /// The ball's arc height to the next key, and its opacity.
        let bh: Double?
        let ba: Double?
        /// A short cue shown from this key on ("Tap", "Swap feet").
        let c: String?
    }
    /// Where the ball is: a point in metres, or stuck to a body point `j` ("rtoe", "hands", "chest"...) plus an offset.
    struct BallRef: Codable, Hashable { let j: String?; let x: Double; let y: Double }
    struct Prop: Codable, Hashable { let k: String; let x: Double; let h: Double?; let w: Double?; let c: String? }

    let dur: Double
    let keys: [Key]
    let props: [Prop]
    /// "front" = seen from the front; nil = from the side.
    let view: String?
    /// Running in place: the ground and props slide by at this speed (m/s).
    let scroll: Double?
    /// Uphill, degrees.
    let slope: Double?

    var front: Bool { view == "front" }
}

// MARK: - the maths (content/motions.py: skeleton, ground, frame)

/// Joint angles, interpolated.
struct BodyPose {
    var x = 0.0, l = 0.0, fx = 1.0, tr = 0.0, lt = 0.0, ls = 0.0, rt = 0.0, rs = 0.0, lu = 0.0, lo = 0.0, ru = 0.0, ro = 0.0

    init(_ k: BodyMotion.Key) {
        x = k.x; l = k.l; fx = k.fx; tr = k.tr; lt = k.lt; ls = k.ls; rt = k.rt; rs = k.rs; lu = k.lu; lo = k.lo; ru = k.ru; ro = k.ro
    }
    init(_ a: BodyMotion.Key, _ b: BodyMotion.Key, _ e: Double) {
        func m(_ p: Double, _ q: Double) -> Double { p + (q - p) * e }
        x = m(a.x, b.x); l = m(a.l, b.l); fx = m(a.fx, b.fx); tr = m(a.tr, b.tr)
        lt = m(a.lt, b.lt); ls = m(a.ls, b.ls); rt = m(a.rt, b.rt); rs = m(a.rs, b.rs)
        lu = m(a.lu, b.lu); lo = m(a.lo, b.lo); ru = m(a.ru, b.ru); ro = m(a.ro, b.ro)
    }
}

/// Where every body point is, in metres (y up, 0 = the ground).
struct BodyPoints {
    var hip = CGPoint.zero, sh = CGPoint.zero, head = CGPoint.zero
    /// [left, right]
    var hipS = [CGPoint.zero, .zero], shS = [CGPoint.zero, .zero], knee = [CGPoint.zero, .zero], ankle = [CGPoint.zero, .zero]
    var toe = [CGPoint.zero, .zero], heel = [CGPoint.zero, .zero], elbow = [CGPoint.zero, .zero], hand = [CGPoint.zero, .zero]

    static let torso = 0.52, neck = 0.09, headR = 0.115, thigh = 0.44, shin = 0.43, upper = 0.29, lower = 0.27, foot = 0.16
    static let hipW = 0.1, shoulderW = 0.17

    static func down(_ deg: Double) -> CGVector { let r = deg * .pi / 180; return CGVector(dx: sin(r), dy: -cos(r)) }

    /// The skeleton with the hip at (0, 0), then stood on the ground, lifted, turned to face `fx` and moved to `x`.
    init(_ p: BodyPose, front: Bool) {
        func add(_ a: CGPoint, _ v: CGVector, _ s: Double) -> CGPoint { CGPoint(x: a.x + v.dx * s, y: a.y + v.dy * s) }
        let r = p.tr * .pi / 180
        let up = CGVector(dx: sin(r), dy: cos(r)), across = CGVector(dx: cos(r), dy: -sin(r))
        hip = .zero
        sh = add(hip, up, Self.torso)
        head = add(sh, up, Self.neck + Self.headR)
        let legs = [(p.lt, p.ls, p.lu, p.lo), (p.rt, p.rs, p.ru, p.ro)]
        for i in 0..<2 {
            let k = i == 0 ? -1.0 : 1.0
            let (t, s, u, o) = legs[i]
            hipS[i] = front ? add(hip, across, k * Self.hipW) : hip
            shS[i] = front ? add(sh, across, k * Self.shoulderW) : sh
            knee[i] = add(hipS[i], Self.down(t), Self.thigh)
            let sd = Self.down(s)
            ankle[i] = add(knee[i], sd, Self.shin)
            let toeDir = CGVector(dx: -sd.dy, dy: sd.dx)
            toe[i] = add(ankle[i], toeDir, front ? 0.06 : Self.foot)
            heel[i] = add(ankle[i], toeDir, front ? -0.02 : -0.04)
            elbow[i] = add(shS[i], Self.down(u), Self.upper)
            hand[i] = add(elbow[i], Self.down(o), Self.lower)
        }
        // the lowest point rests on the ground (body thickness counted), then the lift
        var low = min(hip.y - 0.1, sh.y - 0.1, head.y - Self.headR)
        for i in 0..<2 {
            low = min(low, toe[i].y, heel[i].y, knee[i].y - 0.06, elbow[i].y - 0.05, hand[i].y - 0.03)
        }
        let g = -low + p.l
        map { CGPoint(x: p.x + $0.x * p.fx, y: $0.y + g) }
    }

    private mutating func map(_ f: (CGPoint) -> CGPoint) {
        hip = f(hip); sh = f(sh); head = f(head)
        for i in 0..<2 {
            hipS[i] = f(hipS[i]); shS[i] = f(shS[i]); knee[i] = f(knee[i]); ankle[i] = f(ankle[i])
            toe[i] = f(toe[i]); heel[i] = f(heel[i]); elbow[i] = f(elbow[i]); hand[i] = f(hand[i])
        }
    }

    var all: [CGPoint] { [hip, sh, head] + hipS + shS + knee + ankle + toe + heel + elbow + hand }

    /// A body point the ball can stick to.
    func joint(_ j: String) -> CGPoint {
        switch j {
        case "rtoe": return toe[1]
        case "ltoe": return toe[0]
        case "rhand": return hand[1]
        case "lhand": return hand[0]
        case "hands": return CGPoint(x: (hand[0].x + hand[1].x) / 2, y: (hand[0].y + hand[1].y) / 2)
        case "chest": return CGPoint(x: (sh.x * 2 + hip.x) / 3, y: (sh.y * 2 + hip.y) / 3)
        case "rknee": return knee[1]
        case "lknee": return knee[0]
        default: return head
        }
    }
    /// Which way the feet point (1 = toward +x), for ball offsets.
    var facing: Double { toe[1].x - heel[1].x >= 0 ? 1 : -1 }
}

struct BodyFrame {
    let body: BodyPoints
    /// The ball's centre and opacity, if this motion has one.
    let ball: (CGPoint, Double)?
    let cue: String?
}

extension BodyMotion {
    static let ballR = 0.11

    private static func smooth(_ f: Double) -> Double { f * f * (3 - 2 * f) }

    /// Everything to draw `t` (0..1) of the way through the loop.
    func frame(_ t: Double) -> BodyFrame {
        let n = keys.count
        let i = t >= keys[0].t ? (keys.lastIndex { $0.t <= t } ?? 0) : n - 1
        let a = keys[i], b = keys[(i + 1) % n]
        let ta = a.t, tb = i + 1 < n ? b.t : b.t + 1
        let tt = t >= ta ? t : t + 1
        let f = tb == ta ? 0 : (tt - ta) / (tb - ta)
        let e = Self.smooth(f)
        let body = BodyPoints(BodyPose(a, b, e), front: front)

        var ball: (CGPoint, Double)?
        if let ra = a.b, let rb = b.b {
            func at(_ r: BodyMotion.BallRef, _ w: BodyPoints) -> CGPoint {
                guard let j = r.j else { return CGPoint(x: r.x, y: r.y) }
                let c = w.joint(j)
                return CGPoint(x: c.x + r.x * w.facing, y: c.y + r.y)
            }
            var p: CGPoint
            if let ja = ra.j, ja == rb.j {
                p = at(BallRef(j: ja, x: ra.x + (rb.x - ra.x) * e, y: ra.y + (rb.y - ra.y) * e), body)
            } else {
                let pa = at(ra, BodyPoints(BodyPose(a), front: front)), pb = at(rb, BodyPoints(BodyPose(b), front: front))
                let k = (a.bh ?? 0) > 0 ? f : e
                p = CGPoint(x: pa.x + (pb.x - pa.x) * k, y: pa.y + (pb.y - pa.y) * k + (a.bh ?? 0) * 4 * f * (1 - f))
            }
            p.y = max(p.y, CGFloat(Self.ballR))
            let alpha = (a.ba ?? 1) + ((b.ba ?? 1) - (a.ba ?? 1)) * e
            ball = (p, alpha)
        }
        let cue = keys.last { $0.t <= t && $0.c != nil }?.c ?? keys.last { $0.c != nil }?.c
        return BodyFrame(body: body, ball: ball, cue: cue)
    }

    /// The still for thumbnails: the middle key, mid-move.
    var stillT: Double { keys[keys.count / 2].t }

    /// The box the whole loop stays in: x from...to, and the top (content/motions.py `bounds`).
    func box() -> (x0: Double, x1: Double, top: Double) {
        var xs: [Double] = [], ys: [Double] = [2.0]
        for i in 0..<24 {
            let fr = frame(Double(i) / 24)
            for p in fr.body.all { xs.append(p.x); ys.append(p.y + 0.12) }
            if case let (b, a)? = fr.ball, a > 0.3 { xs.append(b.x); ys.append(b.y + 0.11) }
        }
        if (scroll ?? 0) == 0 {
            for p in props {
                let w = (p.w ?? 0.3) / 2
                xs += [p.x - w, p.x + w]
                ys.append(p.h ?? 0.3)
            }
        }
        var x0 = (xs.min() ?? -1) - 0.25, x1 = (xs.max() ?? 1) + 0.25
        if x1 - x0 < 1.6 { let c = (x0 + x1) / 2; x0 = c - 0.8; x1 = c + 0.8 }
        return (x0, x1, (ys.max() ?? 2) + 0.1)
    }
}

// MARK: - the view

/// The drawn player doing a drill, looping. `animated` false = one still frame (thumbnails, Reduce Motion).
struct BodyMotionView: View {
    let motion: BodyMotion
    var animated = true
    /// Show the cue line under the player.
    var cues = true
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let live = animated && !reduceMotion
        let box = BodyBoxes.box(motion)
        TimelineView(.animation(minimumInterval: 1 / 60, paused: !live)) { tl in
            let secs = tl.date.timeIntervalSinceReferenceDate
            let t = live ? (secs / motion.dur).truncatingRemainder(dividingBy: 1) : motion.stillT
            let fr = motion.frame(t)
            Canvas { ctx, size in
                BodyPainter(motion: motion, box: box, size: size, cueRoom: cues ? 34 : 8).draw(&ctx, fr, seconds: live ? secs : 0)
            }
            .overlay(alignment: .bottom) {
                if cues, let c = fr.cue {
                    Text(tr(c))
                        .font(F.round(14, .bold)).foregroundStyle(.white)
                        .lineLimit(1).minimumScaleFactor(0.7)
                        .padding(.horizontal, 12).padding(.vertical, 5)
                        .background(Capsule().fill(.black.opacity(0.45)))
                        .padding(.bottom, 6).padding(.horizontal, 10)
                        .animation(.easeOut(duration: 0.2), value: c)
                }
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Animation of the drill")
    }
}

/// Each motion's framing, worked out once (24 sample frames).
@MainActor
enum BodyBoxes {
    private static var cache: [BodyMotion: (Double, Double, Double)] = [:]
    static func box(_ m: BodyMotion) -> (x0: Double, x1: Double, top: Double) {
        if let b = cache[m] { return b }
        let b = m.box()
        cache[m] = b
        return b
    }
}

struct BodyPainter {
    let motion: BodyMotion
    let box: (x0: Double, x1: Double, top: Double)
    let size: CGSize
    let cueRoom: CGFloat

    private var floor: CGFloat { size.height - cueRoom - 10 }
    private var scale: CGFloat {
        min((size.width - 28) / CGFloat(box.x1 - box.x0), (floor - 14) / CGFloat(box.top))
    }
    private var originX: CGFloat { size.width / 2 - CGFloat((box.x0 + box.x1) / 2) * scale }
    private func pt(_ p: CGPoint) -> CGPoint { CGPoint(x: originX + p.x * scale, y: floor - p.y * scale) }
    private func pt(_ x: Double, _ y: Double) -> CGPoint { pt(CGPoint(x: x, y: y)) }
    private func w(_ m: Double) -> CGFloat { max(1.5, m * scale) }

    private static let skin = Color(hex: 0xE2A57C), skinFar = Color(hex: 0xB07E5D)
    private static let shirt = C.brand, shirtFar = Color(hex: 0x1550B0)
    private static let shorts = Color(hex: 0x1A1E2A), shortsFar = Color(hex: 0x10131B)
    private static let sock = Color(hex: 0xF2F4F8), sockFar = Color(hex: 0xB8BDC8)
    private static let boot = Color(hex: 0x15171C), hair = Color(hex: 0x2A1E17)

    func draw(_ ctx: inout GraphicsContext, _ fr: BodyFrame, seconds: Double) {
        background(&ctx)
        var scene = ctx
        if let s = motion.slope, s != 0 {
            let c = pt(CGPoint(x: (box.x0 + box.x1) / 2, y: 0))
            scene.translateBy(x: c.x, y: c.y)
            scene.rotate(by: .degrees(-s))
            scene.translateBy(x: -c.x, y: -c.y)
        }
        ground(&scene, seconds: seconds)
        for p in motion.props where p.k == "mat" { prop(&scene, p, seconds: seconds) }
        shadow(&scene, fr.body)
        for p in motion.props where p.k != "mat" && p.k != "goal" { prop(&scene, p, seconds: seconds) }
        figure(&scene, fr.body)
        if case let (b, a)? = fr.ball, a > 0.02 { ball(&scene, b, alpha: a, spin: seconds * 6) }
        for p in motion.props where p.k == "goal" { prop(&scene, p, seconds: seconds) }
    }

    // MARK: stage

    private func background(_ ctx: inout GraphicsContext) {
        let r = CGRect(origin: .zero, size: size)
        ctx.fill(Path(r), with: .linearGradient(Gradient(colors: [Color(hex: 0x14233A), Color(hex: 0x0B1220)]),
                                                startPoint: .zero, endPoint: CGPoint(x: 0, y: floor)))
        // a soft spotlight behind the player
        let c = CGPoint(x: size.width / 2, y: floor - size.height * 0.28)
        ctx.fill(Path(r), with: .radialGradient(Gradient(colors: [Color.white.opacity(0.10), .clear]), center: c,
                                                startRadius: 0, endRadius: max(size.width, size.height) * 0.55))
    }

    private func ground(_ ctx: inout GraphicsContext, seconds: Double) {
        let grass = CGRect(x: -size.width, y: floor, width: size.width * 3, height: size.height * 2)
        ctx.fill(Path(grass), with: .linearGradient(Gradient(colors: [Color(hex: 0x2A8A47), Color(hex: 0x17552B)]),
                                                    startPoint: CGPoint(x: 0, y: floor), endPoint: CGPoint(x: 0, y: size.height)))
        var line = Path()
        line.move(to: CGPoint(x: -size.width, y: floor)); line.addLine(to: CGPoint(x: size.width * 2, y: floor))
        ctx.stroke(line, with: .color(.white.opacity(0.5)), lineWidth: 1.5)
        // marks on the grass, sliding past when running in place
        let gap = 0.8 * scale
        let shift = CGFloat((motion.scroll ?? 0) * seconds) * scale
        var x = -gap - shift.truncatingRemainder(dividingBy: gap)
        var marks = Path()
        while x < size.width + gap {
            marks.move(to: CGPoint(x: x, y: floor + 6)); marks.addLine(to: CGPoint(x: x - gap * 0.3, y: floor + 16))
            x += gap
        }
        ctx.stroke(marks, with: .color(.white.opacity(0.08)), lineWidth: 2)
    }

    private func shadow(_ ctx: inout GraphicsContext, _ b: BodyPoints) {
        let xs = b.all.map(\.x)
        let lo = xs.min() ?? 0, hi = xs.max() ?? 0
        let c = pt((lo + hi) / 2, 0), rw = CGFloat(hi - lo) * scale / 2 + w(0.12)
        let lift = min(1, max(0, (b.all.map(\.y).min() ?? 0) / 0.5))
        ctx.fill(Path(ellipseIn: CGRect(x: c.x - rw, y: c.y - w(0.05), width: rw * 2, height: w(0.1))),
                 with: .color(.black.opacity(0.32 * (1 - lift * 0.6))))
    }

    private static func coneColor(_ c: String?) -> Color {
        switch c {
        case "red": return Color(hex: 0xE5484D)
        case "blue": return Color(hex: 0x2F7BFF)
        case "yellow": return Color(hex: 0xF5C542)
        case "green": return Color(hex: 0x2BB673)
        default: return Color(hex: 0xFF8A1F)
        }
    }

    /// Props at x; when running in place they slide past and wrap round.
    private func prop(_ ctx: inout GraphicsContext, _ p: BodyMotion.Prop, seconds: Double) {
        var x = p.x
        if let v = motion.scroll, v > 0 {
            let span = max(4, box.x1 - box.x0 + 2)
            x = (p.x - v * seconds - box.x0 + 1).truncatingRemainder(dividingBy: span)
            if x < 0 { x += span }
            x += box.x0 - 1
        }
        switch p.k {
        case "wall":
            let h = p.h ?? 1.4
            let r = CGRect(origin: pt(x - 0.1, h), size: CGSize(width: w(0.2), height: h * scale))
            ctx.fill(Path(r), with: .linearGradient(Gradient(colors: [Color(hex: 0xC9B79C), Color(hex: 0x8E7C63)]),
                                                     startPoint: CGPoint(x: r.minX, y: r.minY), endPoint: CGPoint(x: r.maxX, y: r.minY)))
            var bricks = Path()
            var y = r.minY + w(0.15)
            while y < r.maxY { bricks.move(to: CGPoint(x: r.minX, y: y)); bricks.addLine(to: CGPoint(x: r.maxX, y: y)); y += w(0.15) }
            ctx.stroke(bricks, with: .color(.black.opacity(0.2)), lineWidth: 0.8)
        case "goal":
            let h = p.h ?? 2.0
            let a = pt(x, h), b = pt(x + 0.9, 0)
            var net = Path()
            net.move(to: a); net.addLine(to: CGPoint(x: b.x, y: a.y + (b.y - a.y) * 0.35)); net.addLine(to: b)
            ctx.stroke(net, with: .color(.white.opacity(0.35)), lineWidth: 1)
            var mesh = Path()
            for i in 1..<6 {
                let k = CGFloat(i) / 6
                mesh.move(to: CGPoint(x: a.x, y: a.y + (b.y - a.y) * k))
                mesh.addLine(to: CGPoint(x: b.x, y: a.y + (b.y - a.y) * (0.35 + 0.65 * k)))
            }
            ctx.stroke(mesh, with: .color(.white.opacity(0.15)), lineWidth: 0.8)
            var post = Path(); post.move(to: pt(x, 0)); post.addLine(to: a); post.addLine(to: CGPoint(x: a.x + w(0.35), y: a.y))
            ctx.stroke(post, with: .color(.white), style: StrokeStyle(lineWidth: w(0.08), lineCap: .round, lineJoin: .round))
        case "mat":
            let half = (p.w ?? 2) / 2
            let r = CGRect(origin: pt(x - half, 0.04), size: CGSize(width: half * 2 * scale, height: w(0.04)))
            ctx.fill(Path(roundedRect: r, cornerRadius: w(0.02)), with: .color(Color(hex: 0x3B4CC0)))
            ctx.fill(Path(CGRect(x: r.minX, y: r.minY, width: r.width, height: 1.2)), with: .color(.white.opacity(0.25)))
        case "hurdle":
            let h = p.h ?? 0.3
            var legs = Path()
            legs.move(to: pt(x - 0.05, 0)); legs.addLine(to: pt(x, h)); legs.addLine(to: pt(x + 0.05, 0))
            ctx.stroke(legs, with: .color(.white.opacity(0.85)), style: StrokeStyle(lineWidth: w(0.025), lineCap: .round, lineJoin: .round))
            ctx.fill(Path(ellipseIn: CGRect(x: pt(x, h).x - w(0.05), y: pt(x, h).y - w(0.03), width: w(0.1), height: w(0.06))),
                     with: .color(Color(hex: 0xFF8A1F)))
        case "ladder":
            let half = (p.w ?? 3) / 2
            let a = pt(x - half, 0.015), b = pt(x + half, 0.015)
            var rail = Path(); rail.move(to: a); rail.addLine(to: b)
            ctx.stroke(rail, with: .color(Color(hex: 0xF5C542)), style: StrokeStyle(lineWidth: w(0.03), lineCap: .round))
            var rungs = Path()
            var rx = x - half
            while rx <= x + half + 0.01 {
                rungs.move(to: pt(rx, 0)); rungs.addLine(to: pt(rx, 0.05))
                rx += 0.45
            }
            ctx.stroke(rungs, with: .color(Color(hex: 0xF5C542)), style: StrokeStyle(lineWidth: w(0.025), lineCap: .round))
        default:   // a cone from the side
            let c = Self.coneColor(p.c)
            var tri = Path()
            tri.move(to: pt(x - 0.11, 0)); tri.addLine(to: pt(x - 0.025, 0.24)); tri.addLine(to: pt(x + 0.025, 0.24))
            tri.addLine(to: pt(x + 0.11, 0)); tri.closeSubpath()
            ctx.fill(tri, with: .color(c))
            var band = Path()
            band.move(to: pt(x - 0.07, 0.09)); band.addLine(to: pt(x + 0.07, 0.09))
            ctx.stroke(band, with: .color(.white.opacity(0.75)), lineWidth: w(0.03))
            ctx.fill(Path(CGRect(origin: pt(x - 0.14, 0.02), size: CGSize(width: w(0.28), height: w(0.02)))), with: .color(c.opacity(0.9)))
        }
    }

    // MARK: the player

    private func seg(_ ctx: inout GraphicsContext, _ a: CGPoint, _ b: CGPoint, _ width: Double, _ color: Color,
                     from f0: Double = 0, to f1: Double = 1) {
        let p = CGPoint(x: a.x + (b.x - a.x) * f0, y: a.y + (b.y - a.y) * f0)
        let q = CGPoint(x: a.x + (b.x - a.x) * f1, y: a.y + (b.y - a.y) * f1)
        var path = Path(); path.move(to: pt(p)); path.addLine(to: pt(q))
        ctx.stroke(path, with: .color(color), style: StrokeStyle(lineWidth: w(width), lineCap: .round))
    }

    private func leg(_ ctx: inout GraphicsContext, _ b: BodyPoints, _ i: Int, far: Bool) {
        let skin = far ? Self.skinFar : Self.skin
        seg(&ctx, b.hipS[i], b.knee[i], 0.14, skin)
        seg(&ctx, b.knee[i], b.ankle[i], 0.105, skin)
        seg(&ctx, b.hipS[i], b.knee[i], 0.15, far ? Self.shortsFar : Self.shorts, to: 0.55)
        seg(&ctx, b.knee[i], b.ankle[i], 0.11, far ? Self.sockFar : Self.sock, from: 0.3)
        seg(&ctx, b.heel[i], b.toe[i], 0.085, Self.boot)
    }

    private func arm(_ ctx: inout GraphicsContext, _ b: BodyPoints, _ i: Int, far: Bool) {
        let skin = far ? Self.skinFar : Self.skin
        seg(&ctx, b.shS[i], b.elbow[i], 0.09, skin)
        seg(&ctx, b.elbow[i], b.hand[i], 0.08, skin)
        seg(&ctx, b.shS[i], b.elbow[i], 0.1, far ? Self.shirtFar : Self.shirt, to: 0.6)
        let h = pt(b.hand[i]), r = w(0.05)
        ctx.fill(Path(ellipseIn: CGRect(x: h.x - r, y: h.y - r, width: 2 * r, height: 2 * r)), with: .color(skin))
    }

    private func figure(_ ctx: inout GraphicsContext, _ b: BodyPoints) {
        if motion.front {
            leg(&ctx, b, 0, far: false); leg(&ctx, b, 1, far: false)
            // shorts and shirt as one shape between the hips and the shoulders
            var shorts = Path()
            let mid0 = CGPoint(x: b.hipS[0].x + (b.shS[0].x - b.hipS[0].x) * 0.28, y: b.hipS[0].y + (b.shS[0].y - b.hipS[0].y) * 0.28)
            let mid1 = CGPoint(x: b.hipS[1].x + (b.shS[1].x - b.hipS[1].x) * 0.28, y: b.hipS[1].y + (b.shS[1].y - b.hipS[1].y) * 0.28)
            shorts.addLines([pt(b.hipS[0]), pt(b.hipS[1]), pt(mid1), pt(mid0)]); shorts.closeSubpath()
            ctx.stroke(shorts, with: .color(Self.shorts), style: StrokeStyle(lineWidth: w(0.14), lineJoin: .round))
            ctx.fill(shorts, with: .color(Self.shorts))
            var shirt = Path()
            shirt.addLines([pt(mid0), pt(mid1), pt(b.shS[1]), pt(b.shS[0])]); shirt.closeSubpath()
            ctx.stroke(shirt, with: .color(Self.shirt), style: StrokeStyle(lineWidth: w(0.12), lineJoin: .round))
            ctx.fill(shirt, with: .color(Self.shirt))
            arm(&ctx, b, 0, far: false); arm(&ctx, b, 1, far: false)
            head(&ctx, b, front: true)
        } else {
            // the side nearer the camera is drawn last
            let near = 1, far = 0
            arm(&ctx, b, far, far: true)
            leg(&ctx, b, far, far: true)
            seg(&ctx, b.hip, b.sh, 0.25, Self.shirt, from: 0.18)
            seg(&ctx, b.hip, b.sh, 0.25, Self.shorts, to: 0.22)
            seg(&ctx, b.sh, b.head, 0.08, Self.skin, to: 0.45)
            leg(&ctx, b, near, far: false)
            head(&ctx, b, front: false)
            arm(&ctx, b, near, far: false)
        }
    }

    private func head(_ ctx: inout GraphicsContext, _ b: BodyPoints, front: Bool) {
        let c = pt(b.head), r = w(BodyPoints.headR)
        let e = Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r))
        ctx.fill(e, with: .color(Self.skin))
        // hair: on top from the front; on the back of the head from the side
        let up = CGVector(dx: b.head.x - b.sh.x, dy: -(b.head.y - b.sh.y))
        let n = max(0.001, hypot(up.dx, up.dy))
        let ang = atan2(up.dy / n, up.dx / n)
        // the arc is built from points (screen angles: 0 = right, -pi/2 = up), so its side never depends on arc direction
        let back = (b.toe[1].x - b.heel[1].x) >= 0 ? 1.0 : -1.0
        let (a0, a1) = front ? (ang - 1.25, ang + 1.25) : back > 0 ? (ang - 1.75, ang + 0.3) : (ang - 0.3, ang + 1.75)
        var hair = Path()
        for k in 0...12 {
            let q: CGFloat = a0 + (a1 - a0) * CGFloat(k) / 12
            let p = CGPoint(x: c.x + cos(q) * r, y: c.y + sin(q) * r)
            if k == 0 { hair.move(to: p) } else { hair.addLine(to: p) }
        }
        hair.closeSubpath()
        ctx.fill(hair, with: .color(Self.hair))
        ctx.stroke(e, with: .color(.black.opacity(0.25)), lineWidth: 1)
    }

    private func ball(_ ctx: inout GraphicsContext, _ b: CGPoint, alpha: Double, spin: Double) {
        let c = pt(b), r = w(BodyMotion.ballR)
        var layer = ctx
        layer.opacity = alpha
        let e = Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r))
        layer.fill(e, with: .radialGradient(Gradient(colors: [.white, Color(hex: 0xCDD2DC)]),
                                            center: CGPoint(x: c.x - r * 0.35, y: c.y - r * 0.35), startRadius: 0, endRadius: r * 1.4))
        var inner = layer
        inner.clip(to: e)
        for i in 0..<3 {
            let a = spin + Double(i) * 2 * .pi / 3
            let q = CGPoint(x: c.x + CGFloat(cos(a)) * r * 0.55, y: c.y + CGFloat(sin(a)) * r * 0.55)
            inner.fill(Path(ellipseIn: CGRect(x: q.x - r * 0.28, y: q.y - r * 0.28, width: r * 0.56, height: r * 0.56)),
                       with: .color(Color(hex: 0x15171C)))
        }
        layer.stroke(e, with: .color(.black.opacity(0.5)), lineWidth: 0.8)
    }
}
