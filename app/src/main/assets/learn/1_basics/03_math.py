# Numbers & math | Operators, rounding and the math module

a, b = 17, 5

print("a + b  =", a + b)
print("a - b  =", a - b)
print("a * b  =", a * b)
print("a / b  =", a / b)    # normal division, always a float
print("a // b =", a // b)   # floor division, drops the decimals
print("a % b  =", a % b)    # remainder
print("a ** b =", a ** b)   # power

# Order: ** first, then * / // %, then + -
print(2 + 3 * 4, (2 + 3) * 4)

# Shortcuts
n = 10
n += 5   # same as n = n + 5
n *= 2
print("n =", n)

print(round(3.14159, 2), abs(-8), max(4, 9, 2), min(4, 9, 2))

import math
print(math.sqrt(81), math.pi, math.floor(2.9), math.ceil(2.1))

# Big numbers just work
print(2 ** 100)
