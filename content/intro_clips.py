"""Onboarding v5 intro clips (2026-12-12): crop licensed Pexels footage to the phone mockup (0.49 aspect), grade it
toward the app's blue, strip audio and metadata, and write SoccerMax/Resources/Intro/*.mp4.
Sources (Pexels License: free for commercial use, no attribution required):
  intro-train  https://www.pexels.com/video/6077694/   (team training, ladder drill, 1080x1920)
  intro-film   https://www.pexels.com/video/6077718/   (indoor match, 1920x1080; the crop follows the #10)
  intro-coach  https://www.pexels.com/video/6078265/   (keepy-ups, 1920x1080)
2026-12-13 (client): new players for all three slides; then a proper team training session for slide 1.
Usage: python content/intro_clips.py <folder with 6077694.mp4 6077718.mp4 6078265.mp4>
"""
import subprocess, sys, os
src = sys.argv[1]
out = os.path.join(os.path.dirname(__file__), "..", "SoccerMax", "Resources", "Intro")
W, H = 432, 880
GRADE = "eq=saturation=0.82:contrast=1.06:brightness=-0.02,colorbalance=bs=0.10:bm=0.06:rs=-0.04"
# smoothstep pan: hold at 8% of the width until 1.7 s, glide to 40% by 3.7 s (follows the #10 past the defender)
PAN = "iw*(0.08+0.32*clip((t-1.7)/2,0,1)*clip((t-1.7)/2,0,1)*(3-2*clip((t-1.7)/2,0,1)))"
CLIPS = [
    # name, file, start, length, crop (w:h:x:y in source pixels, before scaling)
    ("intro-train", "6077694.mp4", 0.0, 4.4, "941:1920:70:0"),
    ("intro-film", "6077718.mp4", 2.5, 5.0, "530:1080:'%s':0" % PAN),
    ("intro-coach", "6078265.mp4", 0.5, 8.0, "530:1080:733:0"),
]
for name, f, ss, t, crop in CLIPS:
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", str(ss), "-t", str(t), "-i", os.path.join(src, f),
                    "-vf", f"crop={crop},scale={W}:{H}:flags=lanczos,fps=30,{GRADE}",
                    "-an", "-map_metadata", "-1", "-c:v", "libx264", "-profile:v", "high", "-pix_fmt", "yuv420p",
                    "-crf", "25", "-preset", "slow", "-movflags", "+faststart", os.path.join(out, name + ".mp4")], check=True)
    print("ok", name)
