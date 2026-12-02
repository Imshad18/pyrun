# Loops | Repeat work with for and while

# for goes over each item
for fruit in ["apple", "mango", "kiwi"]:
    print("I like", fruit)

# range(start, stop, step)
for i in range(5):
    print(i, end=" ")
print()
for i in range(10, 0, -3):
    print(i, end=" ")
print()

# enumerate gives index + item
for i, ch in enumerate("abc"):
    print(i, ch)

# while repeats while the condition is True
count = 3
while count > 0:
    print("countdown", count)
    count -= 1

# break stops the loop, continue skips to the next round
for n in range(1, 20):
    if n % 2 == 0:
        continue
    if n > 9:
        break
    print("odd:", n)

# Nested loops: a small times table
for r in range(1, 4):
    print(" ".join(f"{r * c:3}" for c in range(1, 6)))
