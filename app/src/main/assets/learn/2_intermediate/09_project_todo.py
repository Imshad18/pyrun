# Project: to-do list | Classes, files, JSON and input together

import json
from pathlib import Path

FILE = Path("todo.json")


class TodoList:
    def __init__(self):
        self.items = json.loads(FILE.read_text()) if FILE.exists() else []

    def save(self):
        FILE.write_text(json.dumps(self.items, indent=2))

    def add(self, text):
        self.items.append({"text": text, "done": False})
        self.save()

    def done(self, index):
        self.items[index]["done"] = True
        self.save()

    def show(self):
        if not self.items:
            print("  (empty)")
        for i, it in enumerate(self.items):
            mark = "✓" if it["done"] else " "
            print(f"  {i}. [{mark}] {it['text']}")


todo = TodoList()
print("commands: add <text> | done <n> | list | quit")
while True:
    cmd = input("> ").strip()
    if cmd == "quit":
        break
    elif cmd == "list":
        todo.show()
    elif cmd.startswith("add "):
        todo.add(cmd[4:])
        todo.show()
    elif cmd.startswith("done "):
        try:
            todo.done(int(cmd[5:]))
        except (ValueError, IndexError):
            print("no such item")
        todo.show()
    else:
        print("unknown command")
