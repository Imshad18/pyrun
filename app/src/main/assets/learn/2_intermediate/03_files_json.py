# Files & JSON | Write, read and save data

import json
from pathlib import Path

path = Path("notes.txt")       # saved next to this script

# "w" writes (replaces), "a" appends, "r" reads
with open(path, "w") as f:
    f.write("first line\n")
    f.write("second line\n")

with open(path, "a") as f:
    f.write("added later\n")

with open(path) as f:
    for i, line in enumerate(f, 1):
        print(i, line.rstrip())

print(path.read_text().count("\n"), "lines")

# JSON: save Python dicts/lists as text
data = {"user": "dev", "langs": ["python", "kotlin"], "level": 3}
Path("data.json").write_text(json.dumps(data, indent=2))

loaded = json.loads(Path("data.json").read_text())
print(loaded["langs"], loaded == data)

# List files in this folder
for p in sorted(Path(".").iterdir()):
    print("file:", p.name)
