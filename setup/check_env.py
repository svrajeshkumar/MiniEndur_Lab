"""Check the ETRM Unlocked toolkit is installed and on PATH (Windows, macOS or Linux).
Run:  python setup/check_env.py
"""
import shutil
import subprocess
import sys

TOOLS = [
    ("git", ["git", "--version"], "Lessons 1+"),
    ("java", ["java", "-version"], "Lesson 3 (MiniEndur, JDK 17+)"),
    ("javac", ["javac", "-version"], "Lesson 3"),
    ("python", [sys.executable, "--version"], "Lesson 4 (3.11+)"),
    ("docker", ["docker", "version", "--format", "{{.Client.Version}}"], "Lesson 5 (Docker Desktop running)"),
    ("kubectl", ["kubectl", "version", "--client"], "Lesson 6"),
    ("helm", ["helm", "version", "--short"], "Lesson 12"),
    ("az", ["az", "version", "--output", "tsv", "--query", '"azure-cli"'], "Lesson 7"),
]

ok = True
print(f"{'tool':<9}{'status':<9}{'version / problem':<45}needed for")
print("-" * 90)
for name, cmd, lesson in TOOLS:
    exe = cmd[0] if name != "python" else sys.executable
    if name != "python" and not shutil.which(exe):
        print(f"{name:<9}{'MISSING':<9}{'not on PATH':<45}{lesson}")
        ok = False
        continue
    try:
        out = subprocess.run(cmd, capture_output=True, text=True, timeout=30, shell=False)
        lines = [l for l in ((out.stdout or "") + "\n" + (out.stderr or "")).splitlines() if l.strip() and not l.startswith("Picked up")]
        text = lines[0].strip() if lines else ""
        status = "OK" if out.returncode == 0 else "ERROR"
        ok &= out.returncode == 0
        print(f"{name:<9}{status:<9}{text[:44]:<45}{lesson}")
    except Exception as e:  # noqa: BLE001
        ok = False
        print(f"{name:<9}{'ERROR':<9}{str(e)[:44]:<45}{lesson}")
print("-" * 90)
print("All good: start Lesson 3." if ok else "Fix the rows above (reopen the terminal after installing), then run again.")
sys.exit(0 if ok else 1)
