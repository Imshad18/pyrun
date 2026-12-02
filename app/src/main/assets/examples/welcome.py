# Welcome to PyRun 🐍
# Tap RUN (bottom right). Output and input() live in the console below.
# Install anything from PyPI in  ☰ → Packages · pip

import sys
import platform

print(f"Python {platform.python_version()} on {sys.platform}")

name = input("What's your name? ")
print(f"\033[92mHey {name}!\033[0m Let's do some quick stuff:\n")

squares = [n * n for n in range(1, 11)]
print("squares:", squares)

def fib(n):
    a, b = 0, 1
    for _ in range(n):
        yield a
        a, b = b, a + b

print("fibonacci:", list(fib(15)))

for color, code in [("pink", 95), ("lime", 92), ("yellow", 93), ("violet", 94)]:
    print(f"\033[{code}m██ {color}\033[0m", end="  ")
print()
