"""Onboarding v5 intro clips (2026-12-12): crop licensed Pexels footage to the phone mockup (0.49 aspect), grade it
toward the app's blue, strip audio and metadata, and write SoccerMax/Resources/Intro/*.mp4.
Sources (Pexels License: free for commercial use, no attribution required):
  intro-train  https://www.pexels.com/video/10349008/
  intro-film   https://www.pexels.com/video/15448985/
  intro-coach  https://www.pexels.com/video/6078267/
Usage: python content/intro_clips.py <folder with 10349008.mp4 15448985.mp4 6078267.mp4>
"""
import subprocess, sys, os
src = sys.argv[1]
out = os.path.join(os.path.dirname(__file__), "..", "SoccerMax", "Resources", "Intro")
W, H = 432, 880
GRADE = "eq=saturation=0.82:contrast=1.06:brightness=-0.02,colorbalance=bs=0.10:bm=0.06:rs=-0.04"
CLIPS = [
    # name, file, start, length, crop (w:h:x:y in source pixels, before scaling)
    ("intro-train", "10349008.mp4", 0.0, 6.2, "2008:4096:76:0"),
    ("intro-film", "15448985.mp4", 0.5, 6.5, "530:1080:560:0"),
    ("intro-coach", "6078267.mp4", 0.5, 8.0, "1884:3840:138:0"),
]
for name, f, ss, t, crop in CLIPS:
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", str(ss), "-t", str(t), "-i", os.path.join(src, f),
                    "-vf", f"crop={crop},scale={W}:{H}:flags=lanczos,fps=30,{GRADE}",
                    "-an", "-map_metadata", "-1", "-c:v", "libx264", "-profile:v", "high", "-pix_fmt", "yuv420p",
                    "-crf", "25", "-preset", "slow", "-movflags", "+faststart", os.path.join(out, name + ".mp4")], check=True)
    print("ok", name)
