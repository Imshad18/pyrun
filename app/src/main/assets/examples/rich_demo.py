# Needs:  pip install rich   (☰ → Packages · pip)
from rich.console import Console
from rich.table import Table

console = Console(width=48)
table = Table(title="PyRun")
table.add_column("feature", style="magenta")
table.add_column("status", style="green")
for f in ["editor", "pip", "input()", "plots"]:
    table.add_row(f, "✓")
console.print(table)
console.print("[bold yellow]rich[/] works on Android 🎉")
