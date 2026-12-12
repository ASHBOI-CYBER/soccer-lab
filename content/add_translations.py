"""Merge the training-v2 translations into Localizable.xcstrings (checks coverage and format specifiers)."""
import json, re, sys
sys.path.insert(0, "content")
from tr_training_v2_ui import UI
from tr_training_v2_cues_a import CUES_A
from tr_training_v2_cues_b import CUES_B
from tr_onboarding_v5 import OB5

LANGS = ["de", "es", "fr", "it", "nl", "pt"]
P = "SoccerMax/Resources/Localizable.xcstrings"
doc = json.load(open(P, encoding="utf-8"))
cat = doc["strings"]
allt = {**UI, **CUES_A, **CUES_B, **OB5}
lib = json.load(open("SoccerMax/Resources/library.json", encoding="utf-8"))
cues = {k["c"] for m in lib["motions"].values() for k in m["keys"] if k.get("c")}
errs = [f"cue not translated: {c}" for c in sorted(cues) if c not in cat and c not in allt]
spec = re.compile(r"%(?:\d+\$)?(?:lld|@|d|lf)")
norm = lambda s: sorted(re.sub(r"\d+\$", "", x) for x in spec.findall(s))
added = 0
for k, vals in allt.items():
    if len(vals) != 6: errs.append(f"{k}: {len(vals)} values"); continue
    for l, v in zip(LANGS, vals):
        if norm(v) != norm(k): errs.append(f"{k} [{l}] specifiers differ: {v}")
    if k in cat: continue
    cat[k] = {"localizations": {l: {"stringUnit": {"state": "translated", "value": v}} for l, v in sorted(zip(LANGS, vals))}}
    added += 1
if errs: print("\n".join(errs)); sys.exit(1)
doc["strings"] = dict(sorted(cat.items()))
open(P, "w", encoding="utf-8", newline="").write(json.dumps(doc, indent=2, ensure_ascii=False) + "\n")
print("added", added, "entries; catalog now", len(cat))
