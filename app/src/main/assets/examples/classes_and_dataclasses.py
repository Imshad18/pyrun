from dataclasses import dataclass, field
from typing import List


@dataclass(order=True)
class Task:
    priority: int
    title: str = field(compare=False)
    tags: List[str] = field(default_factory=list, compare=False)

    def __str__(self):
        tags = " ".join(f"#{t}" for t in self.tags)
        return f"[{self.priority}] {self.title} {tags}"


tasks = [
    Task(3, "write tests", ["dev"]),
    Task(1, "ship the APK", ["release", "android"]),
    Task(2, "update README", ["docs"]),
]

for t in sorted(tasks):
    print(t)
