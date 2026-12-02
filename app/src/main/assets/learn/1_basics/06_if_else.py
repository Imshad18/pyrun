# If / elif / else | Make decisions

temp = 31

if temp > 35:
    print("Very hot")
elif temp > 25:
    print("Warm")          # this one runs
elif temp > 15:
    print("Nice")
else:
    print("Cold")

# Comparison: ==  !=  <  >  <=  >=
# Logic: and, or, not
age, has_ticket = 20, True
if age >= 18 and has_ticket:
    print("You can enter")

if not has_ticket or age < 18:
    print("Sorry")
else:
    print("Enjoy the show")

# Chained comparison
x = 7
print(1 < x < 10)

# One-line if (ternary)
label = "even" if x % 2 == 0 else "odd"
print(x, "is", label)

# match (Python 3.10+)
command = "stop"
match command:
    case "start":
        print("starting")
    case "stop" | "quit":
        print("stopping")
    case _:
        print("unknown")
