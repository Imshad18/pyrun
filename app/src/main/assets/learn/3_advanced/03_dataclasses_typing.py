# Dataclasses, enums & type hints | Clean data classes

from dataclasses import dataclass, field, asdict
from enum import Enum, auto
from typing import Optional


class Status(Enum):
    TODO = auto()
    DOING = auto()
    DONE = auto()


@dataclass(order=True)
class Task:
    priority: int
    title: str = field(compare=False)
    status: Status = field(default=Status.TODO, compare=False)
    tags: list[str] = field(default_factory=list, compare=False)
    owner: Optional[str] = field(default=None, compare=False)

    def start(self) -> None:
        self.status = Status.DOING


@dataclass(frozen=True)       # frozen = can't be changed after creation
class Point:
    x: float
    y: float

    def dist(self, other: "Point") -> float:
        return ((self.x - other.x) ** 2 + (self.y - other.y) ** 2) ** 0.5


tasks = [Task(2, "docs"), Task(1, "fix bug", tags=["urgent"]), Task(3, "refactor")]
tasks[1].start()
for t in sorted(tasks):
    print(t.priority, t.title, t.status.name, t.tags)

print(asdict(tasks[1]))
a, b = Point(0, 0), Point(3, 4)
print(a.dist(b), a == Point(0, 0))
try:
    a.x = 5
except Exception as e:
    print("frozen:", type(e).__name__)


def find(tasks: list[Task], word: str) -> Optional[Task]:
    return next((t for t in tasks if word in t.title), None)

print(find(tasks, "bug"))
