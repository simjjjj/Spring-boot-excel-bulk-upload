"""
Phase 1/2/3 성능 벤치마크 및 차트 생성
pip install matplotlib numpy
"""
import subprocess, json
import matplotlib.pyplot as plt
import numpy as np

BASE_URL = "http://localhost:8080/admin/bulk-import/courses"
FILES = {"100": "test_courses_100.xlsx", "1,000": "test_courses_1000.xlsx", "10,000": "test_courses_10000.xlsx"}
PHASES = {"Phase 1\n(save)": "/basic", "Phase 2\n(saveAll)": "/batch", "Phase 3\n(JDBC)": "/jdbc"}

def run(endpoint, filename):
    r = subprocess.run(["curl", "-s", "-X", "POST", BASE_URL + endpoint, "-F", f"file=@{filename}"],
                       capture_output=True, encoding='utf-8', errors='replace')
    try:
        return json.loads(r.stdout)["processingTimeMs"]
    except:
        return None

results = {}
for phase, ep in PHASES.items():
    results[phase] = {}
    for label, f in FILES.items():
        ms = run(ep, f)
        results[phase][label] = ms
        print(f"{phase.replace(chr(10),' ')} | {label}: {ms}ms")

# 차트
labels, phase_names = list(FILES.keys()), list(PHASES.keys())
x, width = np.arange(len(labels)), 0.25
colors = ["#FF6B6B", "#4ECDC4", "#45B7D1"]

fig, ax = plt.subplots(figsize=(12, 7))
for i, (phase, color) in enumerate(zip(phase_names, colors)):
    vals = [results[phase][l] for l in labels]
    bars = ax.bar(x + i * width, vals, width, label=phase.replace("\n", " "), color=color, alpha=0.85)
    for bar, v in zip(bars, vals):
        if v: ax.text(bar.get_x() + bar.get_width()/2, bar.get_height() + 200,
                      f"{v:,}ms", ha="center", fontsize=9, fontweight="bold")

ax.set_xlabel("Data Volume"), ax.set_ylabel("Processing Time (ms)")
ax.set_title("Spring Boot Excel Bulk Upload - Performance Comparison\nPhase 1 (JPA save) vs Phase 2 (saveAll) vs Phase 3 (JDBC Batch)",
             fontsize=13, fontweight="bold")
ax.set_xticks(x + width), ax.set_xticklabels(labels)
ax.legend(), ax.grid(axis="y", alpha=0.3)
plt.tight_layout()
plt.savefig("performance_comparison.png", dpi=150, bbox_inches="tight")
print("✅ performance_comparison.png 저장 완료")
