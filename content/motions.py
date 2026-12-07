"""Technique animations for Soccer Lab's drills (2026-12-07).

Every drill gets a MOTION: a short loop of a drawn player doing the exercise, seen from the side (or from the front
for side-to-side work: foundations, side planks, lateral shuffles). The app draws it (UI/BodyMotion.swift) next to
the top-down coach's board, so a plank looks like a plank and toe taps look like toe taps.

A motion is a list of KEY poses on a loop (t = 0..1) that the app eases between. A pose is joint ANGLES in degrees:

    tr          torso, from upright; + leans toward +x (the way the player faces). 90 = face down (plank),
                -90 = lying on the back with the head at -x.
    lt ls       left thigh and shin; rt rs right thigh and shin. Absolute angles from straight DOWN, + swings toward
                +x. Standing = 0. 90 = pointing forward. -90 = pointing back. 180 = straight up.
    lu lo       left upper arm and forearm; ru ro right. Same rule as the legs (hanging = 0, overhead = 180).
    x  l        hip x in metres, and lift off the ground (jumps). The app puts the lowest point on the ground itself.
    fx          facing: 1 = toward +x, -1 = turned round (the app squeezes the figure through 0: a turn).
    b           the ball: {"x", "y"} in metres (y = centre height, 0.11 on the ground), or stuck to a body point
                {"j": "rtoe" | "ltoe" | "rhand" | "lhand" | "hands" | "chest" | "rknee" | "lknee" | "head", "x", "y"}.
    bh ba       the ball's arc height to the next key (throws, juggles) and its opacity (0 = gone, e.g. in the net).
    c           a short cue shown under the player from this key on ("Tap", "Swap feet").

In the FRONT view (`"view": "front"`) l limbs are on the screen's left, r on the right; + still means toward +x.
Run `python content/motions.py` to draw every motion to PNG contact sheets (checks the poses by eye).
"""
import math, os, sys

SEG = dict(torso=0.52, neck=0.09, head=0.115, thigh=0.44, shin=0.43, upper=0.29, lower=0.27, foot=0.16,
           hip=0.1, shoulder=0.17)
FIELDS = ("x", "l", "fx", "tr", "lt", "ls", "rt", "rs", "lu", "lo", "ru", "ro")
GROUND_BALL = 0.11

# ---------------------------------------------------------------------------------------------------------------
# poses

STAND = dict(tr=3, lt=-2, ls=-4, rt=3, rs=-1, lu=-6, lo=4, ru=8, ro=16)
ATH = dict(tr=22, lt=28, ls=-22, rt=34, rs=-16, lu=16, lo=62, ru=26, ro=74)          # ready: knees bent, on the toes
GK = dict(tr=24, lt=36, ls=-22, rt=40, rs=-18, lu=50, lo=125, ru=56, ro=132)         # keeper's set position
F_STAND = dict(tr=0, lt=-4, ls=-2, rt=4, rs=2, lu=-10, lo=-6, ru=10, ro=6)            # front view standing
F_ATH = dict(tr=0, lt=-14, ls=8, rt=14, rs=-8, lu=-28, lo=-12, ru=28, ro=12)          # front: feet wide, knees bent
PLANK = dict(tr=86, lt=-86, ls=-86, rt=-85, rs=-85, lu=0, lo=90, ru=4, ro=92)           # forearm plank
HIGH = dict(tr=76, lt=-76, ls=-76, rt=-75, rs=-75, lu=-2, lo=-2, ru=2, ro=2)       # straight-arm plank
BACK = dict(tr=-90, lt=128, ls=-30, rt=130, rs=-28, lu=90, lo=90, ru=88, ro=88)        # on the back, knees up
FOURS = dict(tr=88, lt=0, ls=-90, rt=2, rs=-88, lu=-2, lo=-2, ru=2, ro=2)              # hands and knees


def K(t, base, **kw):
    d = dict(base)
    d.update(kw)
    d["t"] = t
    return d


def mirror(p):
    """Swap left and right limbs (the same move on the other side)."""
    q = dict(p)
    for a, b in (("lt", "rt"), ("ls", "rs"), ("lu", "ru"), ("lo", "ro")):
        q[a], q[b] = p.get(b, 0), p.get(a, 0)
    return q


def B(x, y=GROUND_BALL):
    return {"x": round(x, 3), "y": round(y, 3)}


def J(j, x=0.0, y=0.0):
    return {"j": j, "x": round(x, 3), "y": round(y, 3)}


def M(keys, dur, *, view="side", props=(), scroll=0.0, slope=0.0, ball=None):
    out = {"dur": dur, "keys": keys, "props": list(props)}
    if view != "side": out["view"] = view
    if scroll: out["scroll"] = scroll
    if slope: out["slope"] = slope
    return out


def cone(x, c=None):
    d = {"k": "cone", "x": x}
    if c: d["c"] = c
    return d
def wall(x=2.9, h=1.4): return {"k": "wall", "x": x, "h": h}
def goal(x=3.6): return {"k": "goal", "x": x, "h": 2.0}
def mat(x=0.0, w=2.0): return {"k": "mat", "x": x, "w": w}
def hurdle(x, h=0.3): return {"k": "hurdle", "x": x, "h": h}
def ladder(x=-1.6, w=3.2): return {"k": "ladder", "x": x, "w": w}


# ---------------------------------------------------------------------------------------------------------------
# building blocks

def gait(stride=40, knee=70, lean=10, arm=38, lift=0.0, t0=0.0, span=1.0, x=0.0, **extra):
    """One running cycle in place (two steps), side view: 4 keys from t0 over span."""
    a = dict(tr=lean, x=x)
    k0 = dict(a, rt=stride, rs=stride * 0.15, lt=-stride * 0.7, ls=-stride * 0.7 - knee * 0.6,
              lu=arm, lo=arm + 85, ru=-arm, ro=-arm + 70, l=lift)
    k1 = dict(a, rt=2, rs=-12, lt=stride * 0.95, ls=stride * 0.95 - knee, lu=0, lo=80, ru=0, ro=80, l=0)
    k2 = dict(mirror(k0), tr=lean, x=x, l=lift)
    k3 = dict(mirror(k1), tr=lean, x=x, l=0)
    ks = []
    for i, k in enumerate((k0, k1, k2, k3)):
        k = dict(k)
        k.update(extra)
        k["t"] = round(t0 + span * i / 4, 4)
        ks.append(k)
    return ks


def at(keys, **kw):
    """The same keys with fields changed (e.g. the ball carried along)."""
    out = []
    for k in keys:
        k = dict(k)
        k.update(kw)
        out.append(k)
    return out


# ---------------------------------------------------------------------------------------------------------------
# the motions

MOTIONS = {}


def add(name, m):
    assert name not in MOTIONS, name
    MOTIONS[name] = m


# ---- ball mastery -----------------------------------------------------------------------------------------------

ball0 = B(0.36)
add("toe_taps", M([
    K(0.0, ATH, rt=58, rs=8, b=ball0, c="Right sole taps"),
    K(0.25, ATH, l=0.04, b=ball0),
    K(0.5, ATH, lt=58, ls=8, rt=20, rs=-30, b=ball0, c="Left sole taps"),
    K(0.75, ATH, l=0.04, b=ball0),
], 0.9))

add("foundations", M([
    K(0.0, F_ATH, rt=4, rs=-10, lt=-24, ls=-6, b=B(0.12), c="Inside of the right foot"),
    K(0.5, F_ATH, lt=-4, ls=10, rt=24, rs=6, b=B(-0.12), c="Inside of the left foot"),
], 0.7, view="front"))

add("sole_rolls", M([
    K(0.0, F_ATH, rt=28, rs=10, b=B(0.36), c="Sole on top"),
    K(0.35, F_ATH, rt=-6, rs=-2, lt=-20, ls=0, x=0.0, b=B(-0.06), c="Roll it across"),
    K(0.5, F_ATH, lt=-28, ls=-10, b=B(-0.36), c="Other sole"),
    K(0.85, F_ATH, lt=6, ls=2, rt=20, rs=0, b=B(0.06), c="Roll it back"),
], 1.6, view="front"))

add("juggling", M([
    K(0.0, STAND, rt=55, rs=50, tr=6, lu=-30, lo=-10, ru=40, ro=40, b=J("rtoe", 0.02, 0.1), bh=0.75, c="Laces, ball to waist"),
    K(0.25, STAND, rt=10, rs=0, b=B(0.36, 0.95)),
    K(0.5, STAND, lt=55, ls=50, tr=6, lu=40, lo=40, ru=-30, ro=-10, b=J("ltoe", 0.02, 0.1), bh=0.75, c="Other foot"),
    K(0.75, STAND, lt=10, ls=0, b=B(0.36, 0.95)),
], 1.4))

add("inside_outside", M([
    K(0.0, F_ATH, rt=8, rs=-14, b=B(0.14), c="Inside: push across"),
    K(0.3, F_ATH, rt=-10, rs=-30, b=B(-0.16)),
    K(0.5, F_ATH, rt=-12, rs=-26, b=B(-0.18), c="Outside: push back"),
    K(0.8, F_ATH, rt=26, rs=14, b=B(0.24)),
], 1.2, view="front"))

add("step_over_shuffle", M([
    K(0.0, F_ATH, b=B(0.0), c="Step over"),
    K(0.18, F_ATH, rt=40, rs=-10, l=0.0, b=B(0.0)),
    K(0.32, F_ATH, rt=-26, rs=-40, x=-0.1, b=B(0.0)),
    K(0.5, F_ATH, x=-0.1, b=B(0.0), c="Other foot"),
    K(0.68, F_ATH, lt=-40, ls=10, x=-0.1, b=B(0.0)),
    K(0.82, F_ATH, lt=26, ls=40, x=0.0, b=B(0.0)),
], 1.6, view="front"))

add("thigh_juggles", M([
    K(0.0, STAND, rt=88, rs=-10, tr=-4, b=J("rknee", -0.12, 0.13), bh=0.55, c="Thigh flat"),
    K(0.25, STAND, rt=20, rs=-10, b=B(0.2, 1.3)),
    K(0.5, STAND, lt=88, ls=-10, tr=-4, b=J("lknee", -0.12, 0.13), bh=0.55, c="Other thigh"),
    K(0.75, STAND, lt=20, ls=-10, b=B(0.2, 1.3)),
], 1.5))

add("juggle_ladder", M([
    K(0.0, STAND, rt=55, rs=50, b=J("rtoe", 0.02, 0.1), bh=0.5, c="Right foot only"),
    K(0.16, STAND, rt=12, rs=0, b=B(0.34, 0.7)),
    K(0.33, STAND, rt=55, rs=50, b=J("rtoe", 0.02, 0.1), bh=0.5),
    K(0.5, STAND, rt=12, rs=0, b=B(0.34, 0.7)),
    K(0.66, STAND, lt=55, ls=50, b=J("ltoe", 0.02, 0.1), bh=0.5, c="Then left only"),
    K(0.83, STAND, lt=12, ls=0, b=B(0.34, 0.7)),
], 2.2))

add("minute_combo", M([
    K(0.0, F_ATH, rt=26, rs=12, b=B(0.3), c="8 toe taps"),
    K(0.1, F_ATH, l=0.03, b=B(0.3)),
    K(0.2, F_ATH, lt=-26, ls=-12, b=B(0.3)),
    K(0.3, F_ATH, l=0.03, b=B(0.3)),
    K(0.45, F_ATH, rt=-6, rs=-2, b=B(-0.1), c="8 sole rolls"),
    K(0.6, F_ATH, lt=-28, ls=-10, b=B(-0.32)),
    K(0.75, F_ATH, rt=4, rs=-10, lt=-20, b=B(0.1), c="Then inside touches"),
    K(0.88, F_ATH, lt=-4, ls=10, rt=22, b=B(-0.1)),
], 3.0, view="front"))

add("pull_push", M([
    K(0.0, ATH, rt=55, rs=20, b=B(0.42), c="Sole on the ball"),
    K(0.3, ATH, rt=22, rs=-12, b=B(0.2), c="Pull it back"),
    K(0.55, ATH, rt=-10, rs=-55, b=B(0.18)),
    K(0.75, ATH, rt=45, rs=40, b=B(0.5), c="Push with the laces"),
], 1.3))

add("tap_turn", M([
    K(0.0, ATH, rt=58, rs=8, b=B(0.36), fx=1, c="Taps while you turn"),
    K(0.25, ATH, lt=58, ls=8, rt=20, rs=-30, fx=0.3, b=B(0.36)),
    K(0.5, ATH, rt=58, rs=8, fx=-1, b=B(0.36)),
    K(0.75, ATH, lt=58, ls=8, rt=20, rs=-30, fx=-0.3, b=B(0.36)),
], 2.0))

add("v_pull_back", M([
    K(0.0, ATH, rt=52, rs=18, b=B(0.44), c="Pull back"),
    K(0.35, ATH, rt=10, rs=-20, b=B(0.12)),
    K(0.55, F_ATH, rt=16, rs=4, b=B(0.18), c="Push out at an angle"),
    K(0.8, F_ATH, rt=34, rs=20, b=B(0.5)),
], 1.4))

add("sole_roll_shuffle", M([
    K(0.0, F_ATH, rt=26, rs=10, x=0.0, b=B(0.34), c="Roll and shuffle"),
    K(0.35, F_ATH, rt=-4, rs=0, x=-0.25, b=B(-0.1)),
    K(0.5, F_ATH, lt=-26, ls=-10, x=-0.45, b=B(-0.8)),
    K(0.85, F_ATH, lt=4, ls=0, x=-0.2, b=B(-0.06)),
], 1.8, view="front"))

add("sole_circles", M([
    K(0.0, ATH, rt=56, rs=14, b=B(0.38), c="Sole circles on top"),
    K(0.25, ATH, rt=66, rs=30, b=B(0.38)),
    K(0.5, ATH, rt=52, rs=34, b=B(0.38)),
    K(0.75, ATH, rt=44, rs=10, b=B(0.38)),
], 1.1))

add("croqueta", M([
    K(0.0, F_ATH, rt=10, rs=-8, x=0.0, b=B(0.12), c="Right inside"),
    K(0.3, F_ATH, lt=-10, ls=8, x=-0.18, b=B(-0.32), c="Left inside, quick"),
    K(0.5, F_ATH, x=-0.36, b=B(-0.36)),
    K(0.8, F_ATH, rt=10, rs=-8, x=-0.18, b=B(0.0)),
], 1.4, view="front"))

add("shield_turn", M([
    K(0.0, ATH, tr=10, lu=-70, lo=-80, b=B(-0.34), fx=1, c="Arm out, body in the way"),
    K(0.35, ATH, tr=12, lu=-75, lo=-85, x=0.05, b=B(-0.36)),
    K(0.6, ATH, fx=-0.2, rt=-30, rs=-40, b=B(-0.4), c="Roll and turn"),
    K(0.85, ATH, fx=-1, rt=40, rs=10, b=B(-0.7)),
], 2.0, props=[cone(0.9)]))

# ---- dribbling ----------------------------------------------------------------------------------------------------

def dribble(stride=34, touch_every=2, speed=2.0, lean=14, cue="Small touches, ball close", far=0.5):
    ks = gait(stride=stride, knee=60, lean=lean, arm=28)
    ks[0]["b"] = J("rtoe", 0.12, 0.05)
    ks[1]["b"] = B(far)
    ks[2]["b"] = B(far * 0.8)
    ks[3]["b"] = B(far * 0.6)
    ks[0]["c"] = cue
    return ks


add("close_dribble", M(dribble(), 0.8, scroll=1.8, props=[cone(1.0), cone(3.0)]))
add("speed_dribble", M(dribble(stride=52, lean=22, cue="Push it ahead, chase it", far=1.0), 0.6, scroll=4.0,
                       props=[cone(1.5), cone(4.0)]))
add("eyes_up_dribble", M(at(dribble(lean=6, cue="Eyes up between touches"), tr=4), 0.9, scroll=1.5,
                         props=[cone(1.2, "blue"), cone(2.6, "red")]))

stop_go = [
    *dribble()[:2],
    K(0.45, ATH, rt=55, rs=14, b=B(0.4), c="Sole: stop it dead"),
    K(0.6, ATH, rt=50, rs=10, b=B(0.4)),
    K(0.78, ATH, tr=30, lt=-30, ls=-60, rt=40, rs=30, b=B(0.9), c="Explode away"),
]
stop_go[0]["t"], stop_go[1]["t"] = 0.0, 0.2
add("stop_go", M(stop_go, 1.6, props=[cone(1.4)]))

add("cut", M([
    K(0.0, ATH, b=J("rtoe", 0.12, 0.05), c="Dribble at it"),
    K(0.3, ATH, rt=46, rs=30, tr=26, x=0.2, b=B(0.62)),
    K(0.5, ATH, fx=0.1, rt=20, rs=-30, x=0.3, b=B(0.6), c="Inside cut"),
    K(0.75, ATH, fx=-1, tr=30, x=0.2, b=B(0.1), c="Burst away"),
], 1.6, props=[cone(1.1)]))

add("pull_back_turn", M([
    K(0.0, ATH, b=B(0.42), c="Dribble in"),
    K(0.3, ATH, rt=56, rs=20, b=B(0.44), c="Sole: drag it back"),
    K(0.5, ATH, rt=12, rs=-20, fx=0.0, b=B(0.1)),
    K(0.75, ATH, fx=-1, rt=40, rs=30, b=B(-0.35), c="Turn and go"),
], 1.6, props=[cone(1.2)]))

add("step_over", M([
    K(0.0, F_ATH, b=B(0.0), x=0.0, c="Step over"),
    K(0.25, F_ATH, rt=42, rs=-14, b=B(0.0)),
    K(0.4, F_ATH, rt=-28, rs=-40, x=-0.06, b=B(0.0), c="Drop the shoulder"),
    K(0.65, F_ATH, lt=-34, ls=-14, tr=-8, x=-0.1, b=B(0.35), c="Outside of the other foot"),
    K(0.85, F_ATH, x=0.4, b=B(0.8)),
], 1.5, view="front"))

add("shoulder_drop", M([
    K(0.0, F_ATH, b=B(0.0), c="Dip one shoulder"),
    K(0.3, F_ATH, tr=-16, lt=-24, ls=-6, x=-0.12, b=B(0.0)),
    K(0.55, F_ATH, tr=12, rt=30, rs=16, x=0.05, b=B(0.3), c="Go the other way"),
    K(0.8, F_ATH, tr=8, x=0.4, b=B(0.75)),
], 1.4, view="front"))

add("cruyff", M([
    K(0.0, ATH, b=B(0.42), c="Fake to pass"),
    K(0.3, ATH, rt=-40, rs=-90, lt=10, ls=-6, b=B(0.42)),
    K(0.5, ATH, rt=40, rs=60, b=B(0.4), c="Drag it behind your leg"),
    K(0.7, ATH, fx=0.0, rt=10, rs=-10, b=B(0.05)),
    K(0.88, ATH, fx=-1, b=B(-0.5), c="Go"),
], 1.8))

add("flip_flap", M([
    K(0.0, F_ATH, b=B(0.18), c="Outside: push out"),
    K(0.35, F_ATH, rt=34, rs=24, b=B(0.42)),
    K(0.55, F_ATH, rt=-10, rs=-30, b=B(0.0), c="Snap it back inside"),
    K(0.8, F_ATH, x=-0.3, lt=-20, b=B(-0.55)),
], 1.2, view="front"))

add("roulette", M([
    K(0.0, ATH, rt=56, rs=20, b=B(0.4), fx=1, c="Sole drags back"),
    K(0.25, ATH, rt=20, rs=-20, fx=0.2, b=B(0.15)),
    K(0.5, ATH, fx=-1, lt=56, ls=20, b=B(0.05), c="Spin, other sole"),
    K(0.75, ATH, fx=-0.2, lt=10, ls=-20, b=B(-0.1)),
], 1.7))

add("slow_quick", M([
    *at(dribble(stride=24, lean=8, cue="Slow, ball close"), ),
], 1.0, scroll=1.0, props=[cone(1.0), cone(3.0, "yellow")]))
MOTIONS["slow_quick"]["keys"] = (
    [dict(k, t=k["t"] * 0.5) for k in dribble(stride=24, lean=8, cue="Slow, ball close")]
    + [dict(k, t=0.5 + k["t"] * 0.5) for k in dribble(stride=54, lean=24, cue="Then quick", far=1.0)])

add("move_chain", M([
    K(0.0, F_ATH, b=B(0.0), c="Step over"),
    K(0.15, F_ATH, rt=42, rs=-14, b=B(0.0)),
    K(0.3, F_ATH, rt=-28, rs=-40, x=-0.06, b=B(0.0)),
    K(0.45, F_ATH, lt=-30, ls=-10, b=B(-0.3), x=-0.1, c="Cut"),
    K(0.6, F_ATH, rt=10, rs=-8, x=-0.2, b=B(0.1), c="Croqueta"),
    K(0.75, F_ATH, lt=-10, ls=8, x=-0.36, b=B(-0.32)),
    K(0.9, F_ATH, x=-0.1, b=B(0.0)),
], 2.6, view="front"))

add("weave", M([
    K(0.0, F_ATH, x=-0.5, tr=-8, rt=8, rs=-8, b=B(-0.25), c="In and out, both feet"),
    K(0.25, F_ATH, x=0.0, b=B(0.1)),
    K(0.5, F_ATH, x=0.5, tr=8, lt=-8, ls=8, b=B(0.25)),
    K(0.75, F_ATH, x=0.0, b=B(-0.1)),
], 1.6, view="front", props=[cone(-0.9), cone(0.9)]))

# ---- passing ------------------------------------------------------------------------------------------------------

def strike(foot="r", kind="inside", ball_to=(2.75, GROUND_BALL), back=None, height=0.0, cue=None, wall_return=True,
           base=STAND, run=0.0, dur_hint=None):
    """Plant, swing, hit, follow through; the ball goes to `ball_to` and (wall_return) comes back to your feet."""
    swing = {"inside": (-30, -80, 38, 26, 62, 50), "laces": (-45, -110, 30, 6, 80, 60),
             "outside": (-25, -70, 30, 24, 50, 46), "chip": (-35, -95, 22, 40, 60, 80),
             "volley": (-20, -70, 70, 72, 100, 110)}[kind]
    bt, bs, ct, cs, ft, fs = swing
    s = (lambda d: d) if foot == "r" else mirror
    start = B(0.4 if kind != "volley" else 0.35, GROUND_BALL)
    keys = [
        K(0.0, s(dict(base, x=-run)), b=start, c=cue),
        K(0.25, s(dict(STAND, x=-run * 0.4, rt=bt, rs=bs, lt=10, ls=-6, tr=8, lu=-40, lo=-30, ru=55, ro=70)), b=start),
        K(0.38, s(dict(STAND, rt=ct, rs=cs, lt=6, ls=-4, tr=6 if kind != "chip" else -6, lu=30, lo=50, ru=-30, ro=-10)),
          b=J("rtoe" if foot == "r" else "ltoe", 0.08, 0.05)),
        K(0.55, s(dict(STAND, rt=ft, rs=fs, lt=4, ls=-2, tr=2, lu=40, lo=60, ru=-20, ro=0)),
          b=B(ball_to[0] * 0.55, max(GROUND_BALL, ball_to[1] * 0.8 + height)), bh=height * 0.4),
        K(0.72, base, b=B(*ball_to)),
    ]
    keys[3]["bh"] = 0.0
    if wall_return:
        keys.append(K(0.86, base, b=B(1.2)))
    else:
        keys[4]["ba"] = 0.0
        keys.append(K(0.86, base, b=start, ba=0.0))
    return keys


add("wall_pass", M(strike(cue="Inside of the foot, firm"), 1.6, props=[wall()]))
add("wall_pass_both", M(
    [dict(k, t=k["t"] * 0.5) for k in strike(cue="Right foot")]
    + [dict(k, t=0.5 + k["t"] * 0.5) for k in strike(foot="l", cue="Left foot")], 3.0, props=[wall()]))
add("pass_gate", M(strike(cue="Through the gate", wall_return=False, ball_to=(3.2, GROUND_BALL)), 1.6,
                   props=[cone(2.2), cone(2.4, "blue")]))
add("weak_laces", M(strike(foot="l", kind="laces", cue="Weak foot laces", wall_return=False, ball_to=(3.4, 0.3)), 1.6,
                    props=[cone(3.4)]))
add("driven_pass", M(strike(kind="laces", cue="Laces, low and hard", run=0.5, wall_return=False,
                            ball_to=(3.6, 0.2)), 1.7, props=[cone(3.6)]))
add("chip", M(strike(kind="chip", cue="Lean back, stab under it", height=1.2, wall_return=False,
                     ball_to=(3.4, 0.3)), 1.8, props=[cone(1.8), cone(3.4, "yellow")]))
add("long_pass", M(strike(kind="laces", cue="Run up, strike through", height=1.6, run=0.8, wall_return=False,
                          ball_to=(3.8, 0.5)), 2.0, props=[cone(3.8, "blue")]))
add("outside_pass", M(strike(kind="outside", cue="Outside of the foot", wall_return=False, ball_to=(3.2, GROUND_BALL)),
                      1.6, props=[cone(3.0), cone(3.3)]))
add("curl_pass", M(strike(kind="inside", cue="Wrap your foot round it", height=0.4, wall_return=False,
                          ball_to=(3.4, 0.2)), 1.7, props=[cone(1.8, "red"), cone(3.4)]))

one_touch = strike(cue="Pass")
one_touch[4] = K(0.62, STAND, b=B(2.75))
one_touch[5] = K(0.78, STAND, rt=34, rs=24, b=J("rtoe", 0.08, 0.05), c="First time back")
one_touch.append(K(0.9, STAND, b=B(2.0)))
add("one_touch", M(one_touch, 1.5, props=[wall()]))

pass_move = strike(cue="Pass")
pass_move[4] = K(0.72, ATH, x=0.0, b=B(2.75), c="Move to a new spot")
pass_move[5] = K(0.86, ATH, x=-0.6, b=B(0.0))
add("pass_move", M(pass_move, 2.0, props=[wall(), cone(-0.6)]))

add("one_two", M([
    *[dict(k, t=k["t"] * 0.3, b=J("rtoe", 0.12, 0.05)) for k in dribble()],
    K(0.35, STAND, rt=38, rs=26, b=J("rtoe", 0.08, 0.05), c="Pass off the wall"),
    K(0.5, STAND, b=B(2.75)),
    K(0.62, ATH, tr=24, x=0.6, b=B(1.6), c="Run past, take it back"),
    K(0.8, ATH, x=1.0, b=J("rtoe", 0.12, 0.05)),
], 2.4, props=[wall(), cone(1.6, "red")]))

# ---- first touch ---------------------------------------------------------------------------------------------------

add("sole_trap", M([
    K(0.0, ATH, b=B(2.6), c="Watch it in"),
    K(0.4, ATH, rt=55, rs=22, b=B(0.7)),
    K(0.55, ATH, rt=55, rs=16, b=B(0.42), c="Sole: stop it"),
    K(0.75, ATH, rt=40, rs=30, b=B(0.42)),
    K(0.88, STAND, rt=38, rs=26, b=J("rtoe", 0.08, 0.05), c="Pass back"),
], 1.8, props=[wall()]))

add("weak_receive", M([
    K(0.0, STAND, b=B(2.6), c="Weak foot"),
    K(0.4, STAND, lt=30, ls=20, b=B(0.9)),
    K(0.55, STAND, lt=24, ls=12, b=J("ltoe", 0.12, 0.04), c="Cushion with the inside"),
    K(0.75, STAND, lt=-30, ls=-80, b=B(0.4)),
    K(0.88, STAND, lt=38, ls=26, b=J("ltoe", 0.08, 0.05)),
], 1.8, props=[wall()]))

add("inside_cushion", M([
    K(0.0, STAND, lu=70, lo=70, ru=70, ro=70, b=J("hands", 0.08, 0.0), bh=0.4, c="Toss it up"),
    K(0.35, STAND, lu=20, lo=30, ru=20, ro=30, b=B(0.4, 1.2)),
    K(0.55, STAND, rt=40, rs=30, lu=-40, lo=-30, b=J("rtoe", 0.06, 0.12), c="Foot up to meet it"),
    K(0.7, STAND, rt=24, rs=10, b=B(0.38)),
    K(0.85, STAND, b=B(0.38), c="Dead at your feet"),
], 1.8))

add("drop_kill", M([
    K(0.0, STAND, lu=160, lo=170, ru=160, ro=170, b=J("hands", 0.0, 0.1), bh=1.0, c="Throw it high"),
    K(0.4, STAND, lu=30, lo=40, ru=30, ro=40, b=B(0.45, 2.6)),
    K(0.62, STAND, rt=34, rs=40, b=J("rtoe", 0.05, 0.12), c="Kill it with your laces"),
    K(0.75, STAND, rt=10, rs=-6, b=B(0.42)),
    K(0.9, STAND, b=B(0.42)),
], 2.0))

add("thigh_control", M([
    K(0.0, STAND, lu=110, lo=120, ru=110, ro=120, b=J("hands", 0.0, 0.1), bh=0.5, c="Toss to head height"),
    K(0.4, STAND, b=B(0.35, 1.6)),
    K(0.58, STAND, rt=80, rs=-10, b=J("rknee", -0.12, 0.12), c="Thigh gives way"),
    K(0.75, STAND, rt=30, rs=-10, b=B(0.4, 0.4)),
    K(0.9, STAND, b=B(0.42), c="Down to your feet"),
], 2.0))

add("chest_control", M([
    K(0.0, STAND, lu=100, lo=110, ru=100, ro=110, b=J("hands", 0.0, 0.1), bh=0.8, c="Throw it up"),
    K(0.4, STAND, b=B(0.4, 2.2)),
    K(0.58, STAND, tr=-18, lu=-30, lo=-10, ru=-20, ro=0, lt=12, ls=-14, rt=14, rs=-12, b=J("chest", 0.12, 0.0),
      c="Lean back, chest out"),
    K(0.75, STAND, tr=-6, b=B(0.4, 0.5)),
    K(0.9, STAND, b=B(0.42), c="Drop it to your feet"),
], 2.0))

add("high_kill", M([
    K(0.0, STAND, rt=110, rs=110, b=J("rtoe", 0.0, 0.1), bh=1.2, c="Kick it straight up"),
    K(0.4, STAND, b=B(0.45, 3.0)),
    K(0.65, STAND, rt=36, rs=40, b=J("rtoe", 0.05, 0.12), c="Cushion it down"),
    K(0.8, STAND, b=B(0.42)),
], 2.4))

add("receive_turn", M([
    K(0.0, STAND, b=B(2.6), fx=1, c="Open your body"),
    K(0.4, ATH, b=B(0.9), fx=0.6),
    K(0.55, ATH, rt=30, rs=20, b=J("rtoe", 0.12, 0.04), fx=0.2, c="Take it across you"),
    K(0.8, ATH, fx=-1, b=B(-0.5), c="Away from pressure"),
], 2.0, props=[wall()]))

add("back_foot", M([
    K(0.0, ATH, fx=0.6, b=B(2.6), c="Half-turned"),
    K(0.45, ATH, fx=0.5, b=B(0.6)),
    K(0.6, ATH, fx=0.2, lt=20, ls=10, b=J("ltoe", 0.1, 0.04), c="Back foot"),
    K(0.85, ATH, fx=-0.9, b=B(-0.6)),
], 2.0, props=[wall()]))

add("outside_touch", M([
    K(0.0, F_ATH, b=B(0.0, 0.11), c="Outside of the foot"),
    K(0.4, F_ATH, rt=26, rs=24, b=B(0.32)),
    K(0.7, F_ATH, x=0.35, rt=10, rs=0, b=B(0.7)),
], 1.4, view="front"))

add("turn_on_touch", M([
    K(0.0, STAND, b=B(2.6), fx=1, c="Turn as it arrives"),
    K(0.45, ATH, b=B(0.8), fx=1),
    K(0.6, ATH, rt=20, rs=-30, b=J("rtoe", 0.14, 0.04), fx=0.0),
    K(0.85, ATH, fx=-1, tr=26, b=B(-0.7), c="Away in one touch"),
], 1.9, props=[wall()]))

add("running_touch", M(at(gait(stride=36, knee=60, lean=10, arm=28), b=J("rtoe", 0.12, 0.05)), 0.8, scroll=2.4,
                       props=[wall(1.0, 1.0), wall(3.2, 1.0)]))
MOTIONS["running_touch"]["keys"][0]["c"] = "Pass and take it on the run"

add("look_play", M([
    K(0.0, STAND, fx=1, b=B(2.6), c="Look first"),
    K(0.2, STAND, fx=-0.3, b=B(2.0)),
    K(0.35, STAND, fx=1, b=B(1.0)),
    K(0.5, STAND, rt=34, rs=24, b=J("rtoe", 0.08, 0.05), c="Then play"),
    K(0.7, STAND, b=B(2.75)),
], 2.0, props=[wall()]))

add("scan_turn", M([
    K(0.0, STAND, fx=1, b=B(2.6), c="Check over your shoulder"),
    K(0.2, STAND, fx=-0.2, b=B(2.0)),
    K(0.35, ATH, fx=0.8, b=B(1.1)),
    K(0.5, ATH, rt=24, rs=14, fx=0.4, b=J("rtoe", 0.12, 0.04), c="Turn with the first touch"),
    K(0.75, ATH, fx=-1, b=B(-0.6)),
], 2.0, props=[wall()]))

add("two_look", M([
    K(0.0, STAND, fx=1, b=B(2.6), c="Look"),
    K(0.15, STAND, fx=-0.2, b=B(2.2)),
    K(0.28, STAND, fx=1, b=B(1.6), c="Look again"),
    K(0.42, STAND, fx=-0.2, b=B(1.0)),
    K(0.55, STAND, fx=1, rt=34, rs=24, b=J("rtoe", 0.08, 0.05)),
    K(0.75, STAND, b=B(2.75)),
], 2.4, props=[wall()]))

add("half_turn", M([
    K(0.0, ATH, fx=0.55, b=B(2.6), c="One shoulder each way"),
    K(0.45, ATH, fx=0.55, b=B(0.8)),
    K(0.6, ATH, fx=0.3, rt=26, rs=16, b=J("rtoe", 0.12, 0.04)),
    K(0.85, ATH, fx=-0.6, b=B(-0.5), c="Play forward"),
], 2.0, props=[wall()]))

add("juggle_look", M([
    K(0.0, STAND, fx=1, rt=55, rs=50, b=J("rtoe", 0.02, 0.1), bh=0.6, c="Juggle"),
    K(0.25, STAND, fx=0.4, b=B(0.36, 0.85), c="Look around"),
    K(0.5, STAND, fx=1, lt=55, ls=50, b=J("ltoe", 0.02, 0.1), bh=0.6),
    K(0.75, STAND, fx=0.4, b=B(0.36, 0.85)),
], 1.6))

add("colour_react", M([
    K(0.0, ATH, l=0.03, b=B(0.4), c="On your toes, wait for the call"),
    K(0.2, ATH, b=B(0.4)),
    K(0.35, ATH, l=0.03, b=B(0.4)),
    K(0.5, ATH, tr=34, rt=50, rs=20, lt=-30, ls=-60, b=B(0.9), c="Go!"),
    K(0.75, ATH, tr=24, x=0.9, b=J("rtoe", 0.12, 0.05)),
], 2.0, props=[cone(1.6, "red"), cone(-1.2, "blue")]))

add("dribble_count", M(at(dribble(lean=6, cue="Count the fingers, keep going"), tr=2), 0.9, scroll=1.5,
                       props=[cone(1.2), cone(2.2), cone(3.2)]))

# ---- shooting ----------------------------------------------------------------------------------------------------

def shot(kind="laces", cue="Strike through the middle", foot="r", height=0.5, run=0.6):
    return strike(foot=foot, kind=kind, cue=cue, wall_return=False, ball_to=(3.6, 0.6 + height * 0.5), height=height, run=run)


add("laces_strike", M(shot(), 1.8, props=[goal()]))
add("side_finish", M(shot("inside", "Side-foot into the corner", height=0.0, run=0.3), 1.7, props=[goal()]))
add("weak_shot", M(shot(foot="l", cue="Weak foot, land on it"), 1.8, props=[goal()]))
add("curl_shot", M(shot("inside", "Curl it to the far post", height=0.8), 1.9, props=[goal()]))
add("chip_shot", M(strike(kind="chip", cue="Chip over the keeper", height=1.4, wall_return=False, ball_to=(3.6, 1.6)),
                   1.9, props=[cone(2.0, "yellow"), goal()]))
add("volley", M([
    K(0.0, STAND, lu=70, lo=80, ru=70, ro=80, b=J("hands", 0.12, -0.1), c="Drop it"),
    K(0.25, STAND, rt=-30, rs=-80, b=B(0.4, 0.5)),
    K(0.4, STAND, rt=60, rs=58, tr=-4, b=J("rtoe", 0.06, 0.05), c="Volley, toe down"),
    K(0.6, STAND, rt=85, rs=90, b=B(2.4, 1.1)),
    K(0.75, STAND, b=B(3.6, 1.2), ba=0.0),
    K(0.9, STAND, lu=70, lo=80, ru=70, ro=80, b=J("hands", 0.12, -0.1), ba=0.0),
], 2.0, props=[goal()]))
add("half_volley", M([
    K(0.0, STAND, lu=70, lo=80, ru=70, ro=80, b=J("hands", 0.12, -0.1), bh=0.3, c="Toss a step ahead"),
    K(0.3, STAND, b=B(0.45, 0.11), bh=0.2),
    K(0.42, STAND, rt=-30, rs=-80, b=B(0.45, 0.3)),
    K(0.52, STAND, rt=40, rs=20, b=J("rtoe", 0.08, 0.06), c="Hit it as it bounces"),
    K(0.7, STAND, rt=75, rs=70, b=B(3.6, 0.8), ba=0.0),
    K(0.9, STAND, lu=70, lo=80, ru=70, ro=80, b=J("hands", 0.12, -0.1), ba=0.0),
], 2.0, props=[goal()]))
add("rolling_strike", M(
    [K(0.0, ATH, rt=52, rs=18, b=B(0.4), c="Roll it forward")]
    + [dict(k, t=0.2 + k["t"] * 0.8, x=k.get("x", 0) + 0.0) for k in shot(run=0.0)[1:]], 1.9, props=[goal()]))
add("turn_shoot", M([
    K(0.0, ATH, fx=-1, b=B(-0.4), c="Back to goal"),
    K(0.25, ATH, fx=-1, rt=52, rs=18, b=B(-0.42)),
    K(0.4, ATH, fx=0.2, b=B(0.2), c="Drag it round"),
    K(0.55, STAND, fx=1, rt=-45, rs=-110, b=B(0.4)),
    K(0.66, STAND, rt=32, rs=8, b=J("rtoe", 0.08, 0.05), c="Shoot"),
    K(0.8, STAND, rt=70, rs=60, b=B(3.6, 0.8), ba=0.0),
], 2.0, props=[goal()]))
add("touch_finish", M(
    [dict(k, t=k["t"] * 0.35) for k in dribble(cue="Touch")] +
    [dict(k, t=0.35 + k["t"] * 0.65) for k in shot(run=0.0, cue="Then finish")], 2.2, props=[goal()]))
add("knock_finish", M([
    K(0.0, ATH, rt=40, rs=40, b=J("rtoe", 0.1, 0.05), c="Knock it ahead"),
    K(0.2, ATH, b=B(1.4)),
    *[dict(k, t=0.25 + k["t"] * 0.25, b=B(1.4)) for k in gait(stride=56, lean=24, x=0.4)],
    K(0.55, STAND, x=0.9, rt=-45, rs=-110, b=B(1.4), c="Sprint, then shoot"),
    K(0.66, STAND, x=0.9, rt=32, rs=8, b=J("rtoe", 0.08, 0.05)),
    K(0.8, STAND, x=0.9, rt=70, rs=60, b=B(3.8, 0.8), ba=0.0),
], 2.6, props=[goal(4.0)]))

# ---- defending -----------------------------------------------------------------------------------------------------

add("def_stance", M([
    K(0.0, ATH, tr=26, lt=40, ls=-26, rt=-10, rs=-30, lu=30, lo=40, ru=-20, ro=10, c="Side-on, knees bent"),
    K(0.5, ATH, tr=26, lt=40, ls=-26, rt=-10, rs=-30, lu=30, lo=40, ru=-20, ro=10, l=0.03, c="On your toes"),
], 1.0))
add("jockey", M([
    K(0.0, ATH, tr=26, lt=40, ls=-26, rt=-10, rs=-30, x=0.3, c="Small steps back"),
    K(0.25, ATH, tr=26, lt=30, ls=-26, rt=-4, rs=-30, x=0.15),
    K(0.5, ATH, tr=26, lt=40, ls=-26, rt=-10, rs=-30, x=0.0, c="Never cross your feet"),
    K(0.75, ATH, tr=26, lt=30, ls=-26, rt=-4, rs=-30, x=0.15),
], 1.6, props=[cone(-0.8), cone(1.2, "red")]))
add("jockey_zigzag", M([
    K(0.0, F_ATH, x=-0.6, tr=-6, c="Shuffle on the zigzag"),
    K(0.25, F_ATH, x=-0.2, lt=-4, rt=24),
    K(0.5, F_ATH, x=0.4, tr=6),
    K(0.75, F_ATH, x=0.0, lt=-24, rt=4),
], 1.6, view="front", props=[cone(-0.8), cone(0.8)]))
add("footwork_box", M([
    K(0.0, F_ATH, x=0.0, c="Shuffle"),
    K(0.2, F_ATH, x=0.5, lt=-4, rt=24),
    K(0.4, F_ATH, x=0.5, l=0.05),
    K(0.6, F_ATH, x=-0.5, lt=-24, rt=4),
    K(0.8, F_ATH, x=-0.5, l=0.05, c="Stay low"),
], 2.0, view="front", props=[cone(-0.8), cone(0.8)]))
add("press", M([
    *gait(stride=56, lean=24, arm=44, t0=0.0, span=0.45),
    K(0.5, ATH, tr=30, lt=50, ls=-10, rt=-20, rs=-40, c="Slow down in short steps"),
    K(0.75, ATH, tr=26, lt=40, ls=-26, rt=-10, rs=-30, lu=30, lo=40, c="Side-on"),
], 1.6, scroll=0.0, props=[cone(1.2, "red")]))
MOTIONS["press"]["keys"][0]["c"] = "Sprint to close down"
add("recovery_run", M([
    K(0.0, STAND, fx=-1, c="Turn"),
    K(0.15, ATH, fx=0.0),
    *gait(stride=58, lean=26, arm=46, t0=0.3, span=0.5, fx=1),
    K(0.85, ATH, fx=1, c="Sprint back goal-side"),
], 1.8, scroll=0.0, props=[cone(1.5)]))
add("drop_step", M([
    K(0.0, ATH, fx=1, c="Drop step: open the hips"),
    K(0.2, ATH, fx=0.4, rt=-30, rs=-40),
    K(0.4, ATH, fx=-0.4, tr=30),
    *[dict(k, t=0.5 + k["t"] * 0.4) for k in gait(stride=50, lean=24, fx=-1)],
], 1.8, props=[cone(-1.2)]))
add("show_outside", M([
    *gait(stride=50, lean=22, t0=0.0, span=0.4),
    K(0.45, ATH, tr=26, lt=44, ls=-20, rt=-10, rs=-30, fx=0.7, c="Come in at an angle"),
    K(0.7, ATH, tr=26, lt=40, ls=-26, rt=-10, rs=-30, lu=30, lo=40, ru=-20, ro=10, fx=0.6, c="Show them outside"),
], 1.8, props=[cone(1.3, "red")]))
MOTIONS["show_outside"]["keys"][0]["c"] = "Curve your run"
add("poke_tackle", M([
    K(0.0, ATH, tr=26, b=B(0.9), c="Wait for the heavy touch"),
    K(0.35, ATH, tr=40, lt=-20, ls=-40, rt=60, rs=50, x=0.2, b=B(0.95), c="Lunge, poke with the toe"),
    K(0.55, ATH, tr=30, x=0.2, b=B(2.2)),
    K(0.8, ATH, tr=24, x=0.0, b=B(0.9)),
], 1.6))
add("block_tackle", M([
    K(0.0, ATH, b=B(0.5), c="Inside of the foot, firm"),
    K(0.35, ATH, tr=18, rt=30, rs=26, b=J("rtoe", 0.1, 0.05)),
    K(0.6, ATH, tr=24, rt=34, rs=24, b=J("rtoe", 0.1, 0.05), c="Weight through the ball"),
    K(0.85, ATH, b=B(0.5)),
], 1.4))
add("clearance", M([
    K(0.0, STAND, lu=110, lo=120, ru=110, ro=120, b=J("hands", 0.0, 0.1), bh=0.6, c="Toss it up"),
    K(0.35, STAND, rt=-40, rs=-100, b=B(0.45, 1.0)),
    K(0.5, STAND, rt=80, rs=80, tr=-10, b=J("rtoe", 0.06, 0.05), c="High and far"),
    K(0.7, STAND, rt=100, rs=110, b=B(3.2, 2.8), ba=0.0),
], 1.9))
add("intercept", M([
    K(0.0, ATH, x=-0.4, b=B(3.0), c="Read the pass"),
    K(0.35, ATH, x=-0.2, b=B(1.6)),
    K(0.5, ATH, tr=30, x=0.2, rt=62, rs=40, lt=-20, ls=-40, b=J("rtoe", 0.1, 0.04), c="Step across, cut it out"),
    K(0.8, ATH, x=0.1, b=B(0.6)),
], 1.8, props=[wall(3.2)]))
add("chase_down", M([
    *[dict(k, b=B(1.6 + 0.2 * i)) for i, k in enumerate(gait(stride=60, lean=26, arm=48, t0=0.0, span=0.5))],
    K(0.6, ATH, tr=28, x=0.6, rt=62, rs=40, b=J("rtoe", 0.1, 0.04), c="Catch it, poke it away"),
    K(0.85, ATH, x=0.2, b=B(1.6)),
], 1.8, scroll=0.0))
MOTIONS["chase_down"]["keys"][0]["c"] = "Sprint after it"
add("check_go", M([
    K(0.0, ATH, x=0.0, fx=1, c="Step toward the ball"),
    K(0.25, ATH, x=0.3, tr=26),
    K(0.45, ATH, x=0.3, fx=0.0, c="Spin off"),
    *[dict(k, t=0.55 + k["t"] * 0.4, x=0.3) for k in gait(stride=54, lean=24, fx=-1)],
], 1.8, props=[cone(0.9, "red")]))

# ---- goalkeeping ---------------------------------------------------------------------------------------------------

add("gk_wall_catch", M([
    K(0.0, GK, lu=150, lo=150, ru=150, ro=150, b=J("hands", 0.12, 0.0), c="Throw it at the wall"),
    K(0.3, GK, b=B(2.75, 1.3)),
    K(0.55, GK, lu=75, lo=100, ru=80, ro=106, b=J("hands", 0.14, 0.0), c="W hands, catch"),
    K(0.8, GK, lu=40, lo=100, ru=44, ro=104, tr=30, b=J("chest", 0.14, -0.05), c="Into the chest"),
], 1.8, props=[wall(2.9, 2.0)]))
add("gk_low_dive", M([
    K(0.0, dict(F_ATH, lt=-80, ls=-90, rt=80, rs=90), tr=0, l=0.0, b=B(0.7), c="From your knees"),
    K(0.4, dict(F_ATH, lt=-80, ls=-90, rt=80, rs=90), tr=55, ru=120, ro=125, lu=40, lo=60, b=B(0.7)),
    K(0.6, dict(F_ATH, lt=-80, ls=-90, rt=60, rs=80), tr=85, ru=95, ro=95, lu=95, lo=95, b=J("rhand", 0.08, 0.0),
      c="Ball first, then the ground"),
    K(0.85, dict(F_ATH, lt=-80, ls=-90, rt=80, rs=90), tr=20, b=J("hands", 0.0, 0.0)),
], 2.0, view="front", props=[mat(0.2, 2.0)]))
add("gk_shuffle", M([
    K(0.0, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10), x=-0.5, c="Set, shuffle, set"),
    K(0.25, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10, lt=-4, rt=26), x=-0.1),
    K(0.5, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10), x=0.4),
    K(0.75, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10, lt=-26, rt=4), x=0.0),
], 1.6, view="front", props=[cone(-1.0), cone(1.0)]))
add("gk_shuffle_catch", M([
    K(0.0, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10), x=-0.5, b=B(1.6, 1.3), c="Shuffle across"),
    K(0.3, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10, lt=-4, rt=26), x=0.0, b=B(1.0, 1.2)),
    K(0.5, dict(F_ATH, lu=150, lo=170, ru=150, ro=170), x=0.4, b=J("hands", 0.0, 0.1), c="Catch above your head"),
    K(0.8, dict(F_ATH, lu=-30, lo=60, ru=30, ro=-60), x=0.0, b=J("chest", 0.0, 0.0)),
], 2.0, view="front"))
add("gk_throw", M([
    K(0.0, GK, b=J("rhand", 0.05, 0.0), c="Ball back, arm straight"),
    K(0.3, STAND, ru=-110, ro=-120, lu=60, lo=80, lt=40, ls=-10, tr=-6, b=J("rhand", 0.05, 0.0)),
    K(0.5, STAND, ru=120, ro=110, lt=30, ls=0, tr=18, b=J("rhand", 0.05, 0.05), c="Step and throw over the top"),
    K(0.7, STAND, ru=30, ro=20, tr=24, b=B(3.4, 1.0), ba=0.0),
], 1.8, props=[cone(3.4, "blue")]))
add("gk_scoop", M([
    K(0.0, GK, b=B(2.6), c="Ball rolling at you"),
    K(0.4, dict(GK, lt=10, ls=-80, rt=60, rs=-10, tr=60, lu=40, lo=40, ru=40, ro=40), b=B(0.9),
      c="Knee down, hands behind it"),
    K(0.55, dict(GK, lt=10, ls=-80, rt=60, rs=-10, tr=60, lu=40, lo=40, ru=40, ro=40), b=J("hands", 0.06, 0.03)),
    K(0.8, GK, tr=30, lu=40, lo=100, ru=44, ro=104, b=J("chest", 0.14, -0.05), c="Scoop to the chest"),
], 2.0, props=[wall()]))
add("gk_high_catch", M([
    K(0.0, GK, b=J("hands", 0.06, 0.0), bh=1.0, c="Throw it high"),
    K(0.35, GK, b=B(0.45, 3.0)),
    K(0.55, STAND, l=0.35, lt=80, ls=0, lu=170, lo=175, ru=165, ro=172, b=J("hands", 0.06, 0.1),
      c="Knee up, catch at the top"),
    K(0.8, GK, b=J("chest", 0.14, -0.05)),
], 2.2))
add("gk_collapse", M([
    K(0.0, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10), b=B(1.4), c="Step to the ball"),
    K(0.35, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10, rt=30, rs=-10), x=0.15, b=B(0.9)),
    K(0.6, dict(F_ATH, rt=60, rs=60, lt=-40, ls=-60, ru=95, ro=95, lu=95, lo=95), tr=78, x=0.25, b=J("rhand", 0.06, 0.0),
      c="Collapse on it"),
    K(0.85, dict(F_ATH, rt=60, rs=60, lt=-40, ls=-60, ru=95, ro=95, lu=95, lo=95), tr=82, x=0.25, b=J("rhand", 0.06, 0.0)),
], 2.0, view="front", props=[mat(0.6, 2.0)]))
add("gk_punch", M([
    K(0.0, GK, b=J("hands", 0.06, 0.0), bh=0.8, c="Throw it up and out"),
    K(0.4, GK, b=B(0.5, 2.6)),
    K(0.55, STAND, l=0.3, lt=70, ls=-10, lu=140, lo=140, ru=150, ro=150, b=J("rhand", 0.12, 0.05), c="Punch it high and far"),
    K(0.75, GK, b=B(3.2, 3.2), ba=0.0),
], 2.0))
add("gk_punt", M([
    K(0.0, GK, lu=70, lo=80, ru=70, ro=80, b=J("hands", 0.12, -0.1), c="Ball out in front"),
    K(0.3, STAND, rt=-30, rs=-80, lu=60, lo=60, b=B(0.4, 0.6)),
    K(0.45, STAND, rt=90, rs=90, tr=-10, b=J("rtoe", 0.06, 0.05), c="Laces through it"),
    K(0.65, STAND, rt=110, rs=120, b=B(3.4, 3.0), ba=0.0),
], 2.0, props=[cone(3.4, "yellow")]))
add("gk_turn_catch", M([
    K(0.0, GK, fx=1, b=J("hands", 0.0, 0.1), c="Throw it back over your head"),
    K(0.25, GK, fx=1, lu=180, lo=190, ru=180, ro=190, b=B(-1.5, 2.0)),
    K(0.45, GK, fx=-0.2, b=B(-2.5, 1.2), c="Turn"),
    K(0.65, GK, fx=-1, x=-0.6, lu=80, lo=100, ru=84, ro=104, b=J("hands", 0.14, 0.0), c="Catch it off the wall"),
    K(0.88, GK, fx=-0.3, x=-0.3, b=J("hands", 0.14, 0.0)),
], 2.4, props=[wall(-2.9, 2.0)]))
add("gk_up_down", M([
    K(0.0, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10), c="Set"),
    K(0.25, dict(F_ATH, rt=40, rs=60, lt=-60, ls=-70, ru=95, ro=95, lu=95, lo=95), tr=84, c="Down on your side"),
    K(0.5, dict(F_ATH, rt=40, rs=60, lt=-60, ls=-70, ru=95, ro=95, lu=95, lo=95), tr=84),
    K(0.75, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10), c="Up and set again, fast"),
], 2.0, view="front", props=[mat(0.0, 2.2)]))
add("gk_power_dive", M([
    K(0.0, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10), b=B(1.6, 0.9), c="Power step"),
    K(0.3, dict(F_ATH, lu=-50, lo=10, ru=50, ro=-10, rt=30, rs=-10, lt=-10), x=0.2, b=B(1.3, 0.9)),
    K(0.5, dict(F_ATH, rt=40, rs=40, lt=-20, ls=-30, ru=100, ro=100, lu=110, lo=110), tr=70, x=0.6, l=0.4,
      b=J("rhand", 0.08, 0.0), c="Dive, both hands"),
    K(0.75, dict(F_ATH, rt=40, rs=60, lt=-40, ls=-60, ru=95, ro=95, lu=95, lo=95), tr=85, x=0.8, b=J("rhand", 0.08, 0.0)),
], 2.2, view="front", props=[mat(1.0, 2.4)]))

# ---- runs (no ball) ------------------------------------------------------------------------------------------------

def run_motion(cue, stride=44, knee=70, lean=12, arm=38, lift=0.03, speed=3.0, dur=0.7, **kw):
    ks = gait(stride=stride, knee=knee, lean=lean, arm=arm, lift=lift)
    ks[0]["c"] = cue
    return M(ks, dur, scroll=speed, props=[cone(1.0), cone(4.0)], **kw)


add("stride_run", run_motion("Long, relaxed strides", stride=46, lean=10, speed=4.0, dur=0.7))
add("jog", run_motion("Easy jog, chat pace", stride=26, knee=50, lean=6, arm=24, lift=0.0, speed=1.6, dur=0.9))
add("run_steady", run_motion("Steady, strong pace", stride=40, lean=10, speed=3.2, dur=0.72))
add("sprint", run_motion("Flat out: drive your arms", stride=62, knee=90, lean=22, arm=55, lift=0.06, speed=6.0, dur=0.5))
add("box_to_box", run_motion("Box to box in 15 s", stride=50, lean=14, arm=44, speed=4.6, dur=0.6))
add("hill_sprint", run_motion("Lean into the hill", stride=56, knee=90, lean=28, arm=52, speed=4.0, dur=0.55, slope=10))
add("high_knees", M(at([
    K(0.0, STAND, rt=95, rs=0, lt=-4, ls=-12, lu=-40, lo=50, ru=60, ro=140, tr=2),
    K(0.25, STAND, l=0.04),
    K(0.5, STAND, lt=95, ls=0, rt=-4, rs=-12, ru=-40, ro=50, lu=60, lo=140, tr=2),
    K(0.75, STAND, l=0.04),
]), 0.6, scroll=1.2, props=[cone(1.0), cone(3.0)]))
MOTIONS["high_knees"]["keys"][0]["c"] = "Knee to hip height"

flying = ([dict(k, t=k["t"] * 0.5) for k in gait(stride=26, knee=50, lean=6, arm=24)]
          + [dict(k, t=0.5 + k["t"] * 0.5) for k in gait(stride=62, knee=90, lean=22, arm=55, lift=0.06)])
flying[0]["c"], flying[4]["c"] = "Jog in", "Then fly for 20 m"
add("flying_sprint", M(flying, 1.4, scroll=4.0, props=[cone(1.0), cone(4.0, "yellow")]))

fartlek = ([dict(k, t=k["t"] * 0.34) for k in gait(stride=26, knee=50, lean=6, arm=24)]
           + [dict(k, t=0.34 + k["t"] * 0.33) for k in gait(stride=44, lean=12)]
           + [dict(k, t=0.67 + k["t"] * 0.33) for k in gait(stride=62, knee=90, lean=22, arm=55, lift=0.06)])
fartlek[0]["c"], fartlek[4]["c"], fartlek[8]["c"] = "Jog", "Stride", "Sprint"
add("fartlek", M(fartlek, 2.4, scroll=3.0, props=[cone(2.0), cone(5.0)]))

add("fast_start", M([
    K(0.0, dict(STAND, tr=40, lt=40, ls=-30, rt=-30, rs=-40, lu=-40, lo=-30, ru=40, ro=60), c="Lean, ready"),
    K(0.25, dict(STAND, tr=50, lt=-40, ls=-70, rt=70, rs=10, lu=60, lo=140, ru=-60, ro=-20), x=0.3, c="Drive out low"),
    K(0.5, dict(STAND, tr=38, rt=-40, rs=-70, lt=70, ls=10, ru=60, ro=140, lu=-60, lo=-20), x=0.8),
    K(0.75, dict(STAND, tr=26, lt=-40, ls=-80, rt=60, rs=20, lu=60, lo=140, ru=-60, ro=-20), x=1.5, c="Rise as you go"),
], 1.4, props=[cone(-0.3), cone(2.4)]))

add("shuttle", M([
    *[dict(k, t=k["t"] * 0.3, x=0.6 * i) for i, k in enumerate(gait(stride=56, lean=22, arm=50))],
    K(0.35, dict(STAND, tr=80, lt=60, ls=-10, rt=-30, rs=-60, ru=10, ro=0, lu=-20, lo=-10), x=2.2, c="Touch the ground"),
    K(0.45, ATH, x=2.2, fx=0.0),
    *[dict(k, t=0.5 + k["t"] * 0.4, x=2.2 - 0.6 * i, fx=-1) for i, k in enumerate(gait(stride=56, lean=22, arm=50))],
], 2.2, props=[cone(0.0), cone(2.6, "yellow")]))
MOTIONS["shuttle"]["keys"][0]["c"] = "Sprint to the cone"

add("star_run", M([
    *[dict(k, t=k["t"] * 0.3, x=0.6 * i) for i, k in enumerate(gait(stride=56, lean=22, arm=50))],
    K(0.35, dict(STAND, tr=80, lt=60, ls=-10, rt=-30, rs=-60, ru=10, ro=0), x=2.2, c="Touch it"),
    K(0.5, dict(ATH, tr=6, lt=-30, ls=-50, rt=10, rs=-30), x=1.8, c="Back-pedal to the middle"),
    K(0.65, dict(ATH, tr=6, rt=-30, rs=-50, lt=10, ls=-30), x=1.2),
    K(0.8, dict(ATH, tr=6, lt=-30, ls=-50, rt=10, rs=-30), x=0.6),
], 2.4, props=[cone(0.0), cone(2.6, "red")]))
MOTIONS["star_run"]["keys"][0]["c"] = "Out to a cone"

add("curved_run", M(at(gait(stride=48, lean=14, arm=40), x=0.0), 0.65, scroll=3.4, props=[cone(1.0, "red"), cone(3.6)]))
MOTIONS["curved_run"]["keys"][0]["c"] = "Bend your run round the cone"
for i, k in enumerate(MOTIONS["curved_run"]["keys"]):
    k["fx"] = [1, 0.8, 0.6, 0.8][i]

add("sprint_walk", M([
    *[dict(k, t=k["t"] * 0.4) for k in gait(stride=62, knee=90, lean=22, arm=55, lift=0.06)],
    K(0.45, STAND, fx=0.0, c="Walk back"),
    *[dict(k, t=0.5 + k["t"] * 0.5, fx=-1) for k in gait(stride=18, knee=30, lean=2, arm=14)],
], 2.2, scroll=0.0, props=[cone(-1.2), cone(1.2, "yellow")]))
MOTIONS["sprint_walk"]["keys"][0]["c"] = "Sprint 10 m"

# ---- core (on the mat) ---------------------------------------------------------------------------------------------

add("dead_bug", M([
    K(0.0, BACK, rt=180, rs=90, lt=178, ls=88, ru=180, ro=180, lu=180, lo=180, c="Back flat on the floor"),
    K(0.4, BACK, rt=100, rs=96, lt=178, ls=88, ru=-92, ro=-92, lu=180, lo=180, c="Opposite arm and leg out"),
    K(0.55, BACK, rt=180, rs=90, lt=178, ls=88, ru=180, ro=180, lu=180, lo=180),
    K(0.9, BACK, lt=100, ls=96, rt=180, rs=90, lu=-92, lo=-92, ru=180, ro=180, c="Swap"),
], 3.0, props=[mat()]))
add("front_plank", M([
    K(0.0, PLANK, c="Straight line, squeeze"),
    K(0.5, PLANK, tr=83, lt=-83, ls=-83, rt=-82, rs=-82, c="Breathe, hold"),
], 3.0, props=[mat()]))
add("side_plank", M([
    K(0.0, dict(F_STAND, tr=72, lt=-72, ls=-72, rt=-70, rs=-70, lu=0, lo=10, ru=176, ro=178), c="Hips up"),
    K(0.5, dict(F_STAND, tr=68, lt=-68, ls=-68, rt=-66, rs=-66, lu=0, lo=10, ru=176, ro=178), c="Hold, breathe"),
], 3.0, view="front", props=[mat()]))
add("glute_bridge", M([
    K(0.0, BACK, c="Feet flat, knees up"),
    K(0.45, BACK, tr=-114, lt=112, ls=-4, rt=114, rs=-2, c="Push through your heels"),
    K(0.7, BACK, tr=-114, lt=112, ls=-4, rt=114, rs=-2, c="Squeeze at the top"),
], 2.4, props=[mat()]))
add("mountain_climbers", M([
    K(0.0, HIGH, rt=20, rs=-60, c="Drive a knee in"),
    K(0.5, HIGH, lt=20, ls=-60, c="Swap fast"),
], 0.7, props=[mat()]))
add("shoulder_taps", M([
    K(0.0, HIGH, lt=-73, rt=-79, c="Hips still"),
    K(0.3, HIGH, lt=-73, rt=-79, ru=150, ro=-40, c="Tap the other shoulder"),
    K(0.5, HIGH, lt=-73, rt=-79),
    K(0.8, HIGH, lt=-73, rt=-79, lu=150, lo=-40, c="Swap hands"),
], 1.6, props=[mat()]))
add("bird_dog", M([
    K(0.0, FOURS, c="On hands and knees"),
    K(0.4, FOURS, ru=176, ro=176, lt=-88, ls=-90, c="Reach: one arm, other leg"),
    K(0.55, FOURS),
    K(0.9, FOURS, lu=176, lo=176, rt=-88, rs=-90, c="Swap"),
], 3.0, props=[mat()]))
add("bridge_march", M([
    K(0.0, BACK, tr=-114, lt=112, ls=-4, rt=114, rs=-2, c="Hips up, stay level"),
    K(0.3, BACK, tr=-114, lt=112, ls=-4, rt=168, rs=80, c="March one knee in"),
    K(0.5, BACK, tr=-114, lt=112, ls=-4, rt=114, rs=-2),
    K(0.8, BACK, tr=-114, rt=112, rs=-4, lt=168, ls=80, c="Other knee"),
], 2.0, props=[mat()]))
add("seated_twist", M([
    K(0.0, dict(F_STAND, lt=-150, ls=-12, rt=150, rs=12, lu=10, lo=60, ru=-10, ro=-60), tr=0, c="Sit tall, lean back a little"),
    K(0.3, dict(F_STAND, lt=-150, ls=-12, rt=150, rs=12, lu=60, lo=110, ru=40, ro=90), tr=12, c="Twist to one side"),
    K(0.5, dict(F_STAND, lt=-150, ls=-12, rt=150, rs=12, lu=10, lo=60, ru=-10, ro=-60), tr=0),
    K(0.8, dict(F_STAND, lt=-150, ls=-12, rt=150, rs=12, lu=-40, lo=-90, ru=-60, ro=-110), tr=-12, c="Then the other"),
], 2.0, view="front", props=[mat()]))
add("hollow_hold", M([
    K(0.0, BACK, tr=-80, lt=102, ls=102, rt=100, rs=100, lu=-102, lo=-102, ru=-100, ro=-100, c="Banana shape, back down"),
    K(0.5, BACK, tr=-83, lt=99, ls=99, rt=97, rs=97, lu=-99, lo=-99, ru=-97, ro=-97, c="Hold"),
], 2.4, props=[mat()]))
add("bear_crawl", M([
    K(0.0, FOURS, tr=80, rt=40, rs=-40, lt=10, ls=-60, lu=10, lo=10, ru=-10, ro=-10, c="Knees just off the floor"),
    K(0.5, FOURS, tr=80, lt=40, ls=-40, rt=10, rs=-60, ru=10, ro=10, lu=-10, lo=-10, c="Opposite hand and foot"),
], 0.9, scroll=0.7, props=[cone(-0.6), cone(1.6)]))
add("v_sits", M([
    K(0.0, BACK, tr=-88, lt=92, ls=92, rt=94, rs=94, lu=-92, lo=-92, ru=-90, ro=-90, c="Lie long"),
    K(0.45, BACK, tr=-40, lt=135, ls=135, rt=137, rs=137, lu=120, lo=124, ru=124, ro=128, c="Fold up into a V"),
    K(0.65, BACK, tr=-40, lt=135, ls=135, rt=137, rs=137, lu=120, lo=124, ru=124, ro=128),
], 2.2, props=[mat()]))
add("star_plank", M([
    K(0.0, dict(F_STAND, tr=68, lt=-68, ls=-68, rt=-66, rs=-66, lu=0, lo=0, ru=150, ro=150), c="Hand under shoulder"),
    K(0.5, dict(F_STAND, tr=68, lt=-68, ls=-68, rt=-20, rs=-20, lu=0, lo=0, ru=178, ro=178), c="Star: top arm and leg up"),
], 2.4, view="front", props=[mat()]))

# ---- stretches -----------------------------------------------------------------------------------------------------

add("knee_hug", M([
    K(0.0, STAND, x=0.0, c="Step"),
    K(0.35, STAND, rt=118, rs=-20, lu=60, lo=110, ru=60, ro=120, l=0.03, x=0.2, c="Hug the knee to your chest"),
    K(0.6, STAND, x=0.4),
    K(0.9, STAND, lt=118, ls=-20, lu=60, lo=110, ru=60, ro=120, l=0.03, x=0.6, c="Other knee"),
], 3.0, scroll=0.3, props=[cone(-0.5), cone(2.0)]))
add("hamstring_sweep", M([
    K(0.0, STAND, c="Heel out, toes up"),
    K(0.3, STAND, rt=36, rs=36, lt=-8, ls=-20),
    K(0.6, STAND, rt=36, rs=36, lt=-10, ls=-26, tr=70, lu=60, lo=70, ru=60, ro=70, c="Sweep your hands low"),
    K(0.85, STAND, lu=160, lo=170, ru=160, ro=170, c="Swap legs"),
], 3.0, props=[cone(-0.6), cone(1.6)]))
add("hip_flexor", M([
    K(0.0, dict(STAND, rt=80, rs=0, lt=-40, ls=-110, tr=0, lu=90, lo=90, ru=90, ro=90), c="Back knee down"),
    K(0.5, dict(STAND, rt=72, rs=-8, lt=-50, ls=-110, tr=-6, lu=170, lo=170, ru=170, ro=170), x=0.08,
      c="Hips forward, arms up"),
], 3.2, props=[mat()]))
add("leg_swing", M([
    K(0.0, STAND, rt=60, rs=60, lu=-90, lo=-90, c="Hand on the wall"),
    K(0.5, STAND, rt=-45, rs=-50, lu=-90, lo=-90, c="Swing like a pendulum"),
], 1.3, props=[wall(-0.85, 1.6)]))
add("lunge_twist", M([
    K(0.0, STAND, c="Long lunge"),
    K(0.4, dict(STAND, rt=80, rs=0, lt=-40, ls=-100, tr=0, lu=90, lo=180, ru=90, ro=0), x=0.3, c="Twist over the front knee"),
    K(0.6, dict(STAND, rt=80, rs=0, lt=-40, ls=-100, tr=0, lu=90, lo=0, ru=90, ro=180), x=0.3),
    K(0.9, STAND, x=0.6),
], 3.0, scroll=0.3))
add("open_gate", M([
    K(0.0, F_STAND, lu=-60, lo=-40, ru=60, ro=40, c="Knee up in front"),
    K(0.35, F_STAND, rt=30, rs=-30, lu=-60, lo=-40, ru=60, ro=40),
    K(0.6, F_STAND, rt=85, rs=0, lu=-60, lo=-40, ru=60, ro=40, c="Open it out to the side"),
    K(0.85, F_STAND, rt=10, rs=0),
], 2.4, view="front"))
add("quad_stretch", M([
    K(0.0, STAND, lt=-14, ls=-170, lu=-30, lo=-150, ru=-90, ro=-90, c="Heel to your bum"),
    K(0.5, STAND, lt=-18, ls=-172, lu=-32, lo=-152, ru=-90, ro=-90, tr=1, c="Knees together, hold"),
], 3.0, props=[wall(-0.85, 1.6)]))
add("calf_stretch", M([
    K(0.0, STAND, rt=20, rs=-10, lt=-30, ls=-30, tr=26, lu=80, lo=80, ru=84, ro=84, c="Back leg straight, heel down"),
    K(0.5, STAND, rt=26, rs=-16, lt=-32, ls=-32, tr=32, lu=74, lo=74, ru=78, ro=78, x=0.06, c="Lean into the wall"),
], 3.0, props=[wall(0.95, 1.6)]))
add("butterfly", M([
    K(0.0, dict(F_STAND, lt=-60, ls=60, rt=60, rs=-60, lu=-14, lo=40, ru=14, ro=-40), c="Soles together"),
    K(0.5, dict(F_STAND, lt=-80, ls=40, rt=80, rs=-40, lu=-14, lo=40, ru=14, ro=-40), c="Knees down gently"),
], 1.6, view="front", props=[mat()]))

# ---- fitness ---------------------------------------------------------------------------------------------------------

add("ladder_two_in", M(at(gait(stride=24, knee=70, lean=12, arm=34), ), 0.45, scroll=1.4,
                       props=[ladder(-1.6, 3.2), ladder(1.6, 3.2)]))
MOTIONS["ladder_two_in"]["keys"][0]["c"] = "Both feet in every box"
add("ladder_in_out", M([
    K(0.0, F_ATH, lt=-4, ls=4, rt=4, rs=-4, c="In, in"),
    K(0.25, F_ATH, l=0.03),
    K(0.5, F_ATH, lt=-26, ls=-10, rt=26, rs=10, c="Out, out"),
    K(0.75, F_ATH, l=0.03),
], 0.8, view="front", props=[ladder(-0.45, 0.9)]))
add("squat_jump", M([
    K(0.0, STAND, c="Squat low"),
    K(0.3, dict(STAND, tr=40, lt=80, ls=-40, rt=82, rs=-38, lu=-40, lo=-20, ru=-36, ro=-16)),
    K(0.5, dict(STAND, lt=-10, ls=-30, rt=-8, rs=-28, lu=150, lo=160, ru=154, ro=164), l=0.4, c="Jump high"),
    K(0.7, dict(STAND, tr=30, lt=60, ls=-30, rt=62, rs=-28, lu=40, lo=60, ru=44, ro=64), c="Land soft"),
], 1.4))
add("skater", M([
    K(0.0, dict(F_ATH, rt=4, rs=-30, lt=-50, ls=-90, lu=40, lo=40, ru=60, ro=60), x=0.7, tr=10, c="Land on one leg"),
    K(0.25, F_ATH, x=0.0, l=0.25),
    K(0.5, dict(F_ATH, lt=-4, ls=30, rt=50, rs=90, ru=-40, ro=-40, lu=-60, lo=-60), x=-0.7, tr=-10, c="Bound across"),
    K(0.75, F_ATH, x=0.0, l=0.25),
], 1.6, view="front", props=[cone(-1.1), cone(1.1)]))
add("hurdle_hop", M([
    K(0.0, dict(STAND, tr=30, lt=50, ls=-30, rt=52, rs=-28, lu=-40, lo=-20, ru=-36, ro=-16), c="Feet together"),
    K(0.4, dict(STAND, tr=10, lt=80, ls=-60, rt=82, rs=-58, lu=120, lo=140, ru=124, ro=144), l=0.45, c="Knees up over"),
    K(0.75, dict(STAND, tr=26, lt=44, ls=-28, rt=46, rs=-26, lu=20, lo=40, ru=24, ro=44), c="Land and go again"),
], 0.9, scroll=1.6, props=[hurdle(0.6), hurdle(2.0)]))

# ---- default -----------------------------------------------------------------------------------------------------

# ---------------------------------------------------------------------------------------------------------------
# which motion each drill plays

DRILL_MOTION = {
    # ball mastery
    "toe-taps": "toe_taps", "foundations": "foundations", "sole-rolls": "sole_rolls", "figure-8": "close_dribble",
    "juggling": "juggling", "inside-outside": "inside_outside", "pull-push": "pull_push", "tap-turn-circle": "tap_turn",
    "step-over-shuffle": "step_over_shuffle", "v-pull-backs": "v_pull_back", "sole-roll-shuffle": "sole_roll_shuffle",
    "sole-circles": "sole_circles", "thigh-juggles": "thigh_juggles", "croqueta-rhythm": "croqueta",
    "juggling-ladder": "juggle_ladder", "minute-combo": "minute_combo", "shield-and-turn": "shield_turn",
    # dribbling
    "cone-slalom": "weave", "speed-dribble": "speed_dribble", "stop-and-go": "stop_go", "coach-calls": "close_dribble",
    "box-dribble": "close_dribble", "gate-hunt": "close_dribble", "cut-and-go": "cut", "zigzag-cuts": "cut",
    "pull-back-turns": "pull_back_turn", "step-over-go": "step_over", "shoulder-drop": "shoulder_drop",
    "cruyff-lane": "cruyff", "funnel-dribble": "close_dribble", "flip-flap": "flip_flap", "roulette-spin": "roulette",
    "slow-quick-lanes": "slow_quick", "move-chain": "move_chain",
    # passing
    "wall-passes": "wall_pass", "weak-foot-laces": "weak_laces", "long-pass-target": "long_pass",
    "one-touch-wall": "one_touch", "short-gate-pass": "pass_gate", "distance-ladder": "pass_gate",
    "angled-wall-passes": "wall_pass", "pass-and-move": "pass_move", "left-right-wall": "wall_pass_both",
    "driven-pass": "driven_pass", "chip-pass": "chip", "wall-one-two": "one_two", "outside-foot-pass": "outside_pass",
    "switch-play": "long_pass", "bent-pass": "curl_pass", "first-time-angles": "one_touch",
    # first touch
    "wall-first-touch": "receive_turn", "sole-trap": "sole_trap", "inside-cushion": "inside_cushion",
    "drop-and-kill": "drop_kill", "thigh-control": "thigh_control", "back-foot-receive": "back_foot",
    "weak-foot-receive": "weak_receive", "chest-control": "chest_control", "outside-foot-touch": "outside_touch",
    "two-gate-touch": "receive_turn", "high-ball-kill": "high_kill", "turn-on-touch": "turn_on_touch",
    "running-touch": "running_touch",
    # shooting
    "laces-strike": "laces_strike", "touch-and-finish": "touch_finish", "side-foot-finish": "side_finish",
    "corner-targets": "side_finish", "rolling-ball-strike": "rolling_strike", "weak-foot-finish": "weak_shot",
    "curl-far-post": "curl_shot", "turn-and-shoot": "turn_shoot", "slalom-and-shoot": "touch_finish",
    "tight-angle-finish": "side_finish", "drop-volley": "volley", "half-volley": "half_volley",
    "chip-finish": "chip_shot", "knock-and-finish": "knock_finish",
    # defending
    "jockey-shuffle": "jockey", "recovery-run": "recovery_run", "press-and-recover": "press",
    "defensive-stance": "def_stance", "poke-tackle": "poke_tackle", "block-tackle-shape": "block_tackle",
    "drop-step-turns": "drop_step", "zigzag-jockey": "jockey_zigzag", "show-outside": "show_outside",
    "clearances": "clearance", "intercept-step": "intercept", "chase-down": "chase_down", "footwork-box": "footwork_box",
    # awareness
    "scan-and-turn": "scan_turn", "check-and-go": "check_go", "eyes-up-dribble": "eyes_up_dribble",
    "colour-cones": "colour_react", "two-look-wall": "two_look", "half-turn-receive": "half_turn",
    "juggle-and-look": "juggle_look", "find-the-gap": "close_dribble", "dribble-and-count": "dribble_count",
    "look-then-play": "look_play",
    # goalkeeping
    "gk-set-and-catch": "gk_wall_catch", "gk-low-dive": "gk_low_dive", "gk-angle-shuffle": "gk_shuffle",
    "gk-throw-target": "gk_throw", "gk-hand-speed": "gk_hand_speed", "gk-scoop": "gk_scoop",
    "gk-high-catch": "gk_high_catch", "gk-shuffle-catch": "gk_shuffle_catch", "gk-collapse-save": "gk_collapse",
    "gk-punch-clear": "gk_punch", "gk-punt-zone": "gk_punt", "gk-turn-catch": "gk_turn_catch",
    "gk-up-and-down": "gk_up_down", "gk-power-step-dive": "gk_power_dive",
    # runs
    "strides": "stride_run", "flying-20s": "flying_sprint", "diagonals": "run_steady", "high-knee-runs": "high_knees",
    "repeat-sprints": "sprint", "recovery-jog": "jog", "fast-starts": "fast_start", "shuttle-runs": "shuttle",
    "curved-runs": "curved_run", "speed-play": "fartlek", "hill-sprints": "hill_sprint", "pyramid-sprints": "sprint_walk",
    "box-to-box": "box_to_box",
    # core
    "dead-bug": "dead_bug", "front-plank": "front_plank", "side-plank": "side_plank", "glute-bridge": "glute_bridge",
    "mountain-climbers": "mountain_climbers", "plank-shoulder-taps": "shoulder_taps", "bird-dog": "bird_dog",
    "bridge-march": "bridge_march", "seated-twists": "seated_twist", "hollow-hold": "hollow_hold",
    "bear-crawl": "bear_crawl", "v-sits": "v_sits", "star-side-plank": "star_plank",
    # stretches
    "walking-knee-hug": "knee_hug", "hamstring-sweep": "hamstring_sweep", "hip-flexor-stretch": "hip_flexor",
    "leg-swings": "leg_swing", "lunge-and-twist": "lunge_twist", "open-the-gate": "open_gate",
    "quad-stretch": "quad_stretch", "calf-stretch": "calf_stretch", "butterfly-stretch": "butterfly",
    # fitness
    "ladder-two-in": "ladder_two_in", "ladder-in-out": "ladder_in_out", "squat-jumps": "squat_jump",
    "skater-bounds": "skater", "hurdle-hops": "hurdle_hop", "star-run": "star_run",
}

add("gk_hand_speed", M([
    K(0.0, dict(F_STAND, lu=-30, lo=30, ru=30, ro=-30), b=J("rhand", 0.06, 0.0), c="Round your waist, fast"),
    K(0.25, dict(F_STAND, lu=-20, lo=40, ru=20, ro=-40), b=B(0.0, 0.95)),
    K(0.5, dict(F_STAND, lu=-30, lo=30, ru=30, ro=-30), b=J("lhand", -0.06, 0.0)),
    K(0.75, dict(F_STAND, lu=-20, lo=40, ru=20, ro=-40), b=B(0.0, 1.05), ba=0.25),
], 1.0, view="front"))

# ---------------------------------------------------------------------------------------------------------------
# finishing: every key gets every field (the app reads plain numbers), rounded

def finish():
    out = {}
    for name, m in MOTIONS.items():
        keys = sorted(m["keys"], key=lambda k: k["t"])
        carry = None
        clean = []
        for k in keys:
            d = {"t": round(k["t"], 4)}
            for f in FIELDS:
                v = k.get(f, 1 if f == "fx" else 0)
                d[f] = round(float(v), 3 if f in ("x", "l", "fx") else 1)
            if "b" in k: carry = k["b"]
            if carry is not None: d["b"] = carry
            if k.get("bh"): d["bh"] = round(k["bh"], 3)
            if "ba" in k: d["ba"] = k["ba"]
            if k.get("c"): d["c"] = k["c"]
            clean.append(d)
        q = dict(m)
        q["keys"] = clean
        out[name] = q
    return out


def check(motions, drills):
    errs = []
    for d in drills:
        m = DRILL_MOTION.get(d["id"])
        if not m: errs.append(f"drill {d['id']}: no motion")
        elif m not in motions: errs.append(f"drill {d['id']}: unknown motion {m}")
    for name, m in motions.items():
        ts = [k["t"] for k in m["keys"]]
        if not m["keys"]: errs.append(f"motion {name}: no keys")
        if any(not 0 <= t < 1 for t in ts): errs.append(f"motion {name}: key t outside 0..1")
        if len(set(ts)) != len(ts): errs.append(f"motion {name}: two keys at the same time")
        if m["dur"] <= 0: errs.append(f"motion {name}: dur")
        for k in m["keys"]:
            b = k.get("b")
            if b and "j" in b and b["j"] not in JOINTS: errs.append(f"motion {name}: unknown joint {b['j']}")
    unused = set(motions) - set(DRILL_MOTION.values())
    errs += [f"motion {n} is not used" for n in sorted(unused)]
    return errs


# ---------------------------------------------------------------------------------------------------------------
# the same maths the app does (UI/BodyMotion.swift), for the previews

JOINTS = ("rtoe", "ltoe", "rhand", "lhand", "hands", "chest", "rknee", "lknee", "head")


def down(a):
    r = math.radians(a)
    return (math.sin(r), -math.cos(r))


def skeleton(p, view="side"):
    """Joint positions (metres, y up) for a pose, hip at (x, 0), before the ground offset and facing."""
    tr = math.radians(p["tr"])
    up = (math.sin(tr), math.cos(tr))
    side = (math.cos(tr), -math.sin(tr))          # across the body in the front view
    def add_(a, b, s=1.0): return (a[0] + b[0] * s, a[1] + b[1] * s)
    hip = (0.0, 0.0)
    sh = add_(hip, up, SEG["torso"])
    head = add_(sh, up, SEG["neck"] + SEG["head"])
    pts = {"hip": hip, "sh": sh, "head": head}
    for s in "lr":
        k = -1 if s == "l" else 1
        hp = add_(hip, side, k * SEG["hip"]) if view == "front" else hip
        sp = add_(sh, side, k * SEG["shoulder"]) if view == "front" else sh
        knee = add_(hp, down(p[s + "t"]), SEG["thigh"])
        sd = down(p[s + "s"])
        ankle = add_(knee, sd, SEG["shin"])
        toe = add_(ankle, (-sd[1], sd[0]), SEG["foot"] if view == "side" else 0.06)
        heel = add_(ankle, (-sd[1], sd[0]), -0.04 if view == "side" else -0.02)
        elbow = add_(sp, down(p[s + "u"]), SEG["upper"])
        hand = add_(elbow, down(p[s + "o"]), SEG["lower"])
        pts.update({s + "hip": hp, s + "sh": sp, s + "knee": knee, s + "ankle": ankle, s + "toe": toe, s + "heel": heel,
                    s + "elbow": elbow, s + "hand": hand})
    return pts


def ground(pts):
    lows = [pts["hip"][1] - 0.1, pts["sh"][1] - 0.1, pts["head"][1] - SEG["head"]]
    for s in "lr":
        lows += [pts[s + "toe"][1], pts[s + "heel"][1], pts[s + "knee"][1] - 0.06, pts[s + "elbow"][1] - 0.05,
                 pts[s + "hand"][1] - 0.03]
    return -min(lows)


def smooth(f): return f * f * (3 - 2 * f)


def pose_at(m, t):
    keys = m["keys"]
    n = len(keys)
    i = max(j for j in range(n) if keys[j]["t"] <= t) if t >= keys[0]["t"] else n - 1
    a, b = keys[i], keys[(i + 1) % n]
    ta, tb = a["t"], b["t"] if i + 1 < n else b["t"] + 1
    tt = t if t >= ta else t + 1
    f = 0 if tb == ta else (tt - ta) / (tb - ta)
    e = smooth(f)
    p = {k: a[k] + (b[k] - a[k]) * e for k in FIELDS}
    return p, a, b, f, e


def frame(m, t):
    """Everything to draw at loop time t (0..1): world points of the figure, and the ball (x, y, alpha) or None."""
    view = m.get("view", "side")
    p, a, b, f, e = pose_at(m, t)
    def world(pose):
        s = skeleton(pose, view)
        g = ground(s) + pose["l"]
        return {k: (pose["x"] + v[0] * pose["fx"], v[1] + g) for k, v in s.items()}
    pts = world(p)
    ball = None
    ba, bb = a.get("b"), b.get("b")
    if ba is not None and bb is not None:
        def bpos(ref, w):
            if "j" not in ref: return (ref["x"], ref["y"])
            j = ref["j"]
            if j == "hands": c = ((w["lhand"][0] + w["rhand"][0]) / 2, (w["lhand"][1] + w["rhand"][1]) / 2)
            elif j == "chest": c = ((w["sh"][0] * 2 + w["hip"][0]) / 3, (w["sh"][1] * 2 + w["hip"][1]) / 3)
            elif j in ("rknee", "lknee"): c = w[j]
            elif j == "head": c = w["head"]
            else: c = w[{"rtoe": "rtoe", "ltoe": "ltoe", "rhand": "rhand", "lhand": "lhand"}[j]]
            fx = 1 if (w["rtoe"][0] - w["rheel"][0]) >= 0 else -1
            return (c[0] + ref["x"] * fx, c[1] + ref["y"])
        if "j" in ba and "j" in bb and ba["j"] == bb["j"]:
            r = {"j": ba["j"], "x": ba["x"] + (bb["x"] - ba["x"]) * e, "y": ba["y"] + (bb["y"] - ba["y"]) * e}
            pos = bpos(r, pts)
        else:
            pa, pb = bpos(ba, world(dict(a))), bpos(bb, world(dict(b)))
            k = f if a.get("bh") else e
            pos = (pa[0] + (pb[0] - pa[0]) * k, pa[1] + (pb[1] - pa[1]) * k + a.get("bh", 0) * 4 * f * (1 - f))
        alpha = a.get("ba", 1) + (b.get("ba", 1) - a.get("ba", 1)) * e
        ball = (pos[0], max(pos[1], GROUND_BALL), alpha)
    cue = None
    for k in m["keys"]:
        if k["t"] <= t and k.get("c"): cue = k["c"]
    if cue is None:
        cs = [k["c"] for k in m["keys"] if k.get("c")]
        cue = cs[-1] if cs else None
    return pts, ball, cue


def bounds(m, n=24):
    """The box the whole loop stays in (x min, x max, top), props included. The app frames the scene the same way."""
    xs, ys = [], [2.0]
    for i in range(n):
        pts, ball, _ = frame(m, i / n)
        xs += [v[0] for v in pts.values()]
        ys += [v[1] + 0.12 for v in pts.values()]
        if ball and ball[2] > 0.3:
            xs.append(ball[0]); ys.append(ball[1] + 0.11)
    if not m.get("scroll"):
        for p in m["props"]:
            w = p.get("w", 0.3) / 2
            xs += [p["x"] - w, p["x"] + w]
            ys.append(p.get("h", 0.3))
    x0, x1 = min(xs) - 0.25, max(xs) + 0.25
    if x1 - x0 < 1.6:
        c = (x0 + x1) / 2
        x0, x1 = c - 0.8, c + 0.8
    return x0, x1, max(ys) + 0.1


def preview(motions, outdir, names=None):
    from PIL import Image, ImageDraw
    names = names or sorted(motions)
    os.makedirs(outdir, exist_ok=True)
    W, H, cols = 150, 120, 6
    per = 14
    for s in range(0, len(names), per):
        chunk = names[s:s + per]
        img = Image.new("RGB", (W * cols, H * len(chunk)), (35, 120, 60))
        d = ImageDraw.Draw(img)
        for r, name in enumerate(chunk):
            m = motions[name]
            x0, x1, y1 = bounds(m)
            for c in range(cols):
                t = c / cols
                pts, ball, cue = frame(m, t)
                sc = min((W - 10) / (x1 - x0), (H - 30) / y1)
                ox, oy = c * W + 5 - x0 * sc, r * H + H - 16
                P = lambda q: (ox + q[0] * sc, oy - q[1] * sc)
                d.line([(c * W, oy), (c * W + W, oy)], fill=(230, 230, 230))
                for pr in m["props"]:
                    x = pr["x"]
                    if pr["k"] == "wall": d.rectangle([P((x - 0.08, pr["h"])), P((x + 0.08, 0))], fill=(190, 170, 140))
                    elif pr["k"] == "cone": d.polygon([P((x - 0.1, 0)), P((x + 0.1, 0)), P((x, 0.22))], fill=(255, 140, 30))
                    elif pr["k"] == "mat": d.rectangle([P((x - pr["w"] / 2, 0.03)), P((x + pr["w"] / 2, 0))], fill=(60, 60, 140))
                    elif pr["k"] == "goal": d.rectangle([P((x, 2.0)), P((x + 0.6, 0))], outline=(255, 255, 255))
                    elif pr["k"] == "hurdle": d.line([P((x, 0)), P((x, pr["h"]))], fill=(255, 140, 30), width=3)
                    elif pr["k"] == "ladder": d.line([P((x - pr["w"] / 2, 0.02)), P((x + pr["w"] / 2, 0.02))], fill=(245, 200, 60), width=3)
                for s_, col in (("l", (110, 30, 30)), ("r", (250, 90, 90))):
                    d.line([P(pts[s_ + "hip"]), P(pts[s_ + "knee"]), P(pts[s_ + "ankle"]), P(pts[s_ + "toe"])], fill=col, width=4)
                    d.line([P(pts[s_ + "sh"]), P(pts[s_ + "elbow"]), P(pts[s_ + "hand"])], fill=(col[0], col[1] + 60, col[2] + 60), width=3)
                d.line([P(pts["hip"]), P(pts["sh"])], fill=(20, 20, 20), width=6)
                hx, hy = P(pts["head"])
                d.ellipse([hx - 4, hy - 4, hx + 4, hy + 4], fill=(240, 200, 160))
                if ball and ball[2] > 0.2:
                    bx, by = P((ball[0], ball[1]))
                    d.ellipse([bx - 3.5, by - 3.5, bx + 3.5, by + 3.5], fill=(255, 255, 255))
                if c == 0: d.text((c * W + 3, r * H + 2), name, fill=(255, 255, 0))
                if cue: d.text((c * W + 3, r * H + H - 13), cue[:24], fill=(255, 255, 255))
        img.save(os.path.join(outdir, f"motions-{s // per:02d}.png"))


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(__file__), "motion-previews")
    names = sys.argv[2:] or None
    preview(finish(), out, names)
    print(f"{len(MOTIONS)} motions drawn to {out}")
