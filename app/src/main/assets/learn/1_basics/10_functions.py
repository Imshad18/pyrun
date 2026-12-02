# Functions | Reuse code with def and return

def greet(name):
    print(f"Hello, {name}!")

greet("Zara")
greet("Omar")


def area(width, height=1):       # height has a default value
    return width * height        # return sends a value back

print(area(4, 5), area(7))
print(area(height=2, width=3))   # keyword arguments


def min_max(values):
    return min(values), max(values)   # return two values as a tuple

lo, hi = min_max([4, 9, 1, 7])
print(lo, hi)


def is_prime(n):
    """Return True if n is a prime number."""   # a docstring
    if n < 2:
        return False
    for d in range(2, int(n ** 0.5) + 1):
        if n % d == 0:
            return False
    return True

print([n for n in range(30) if is_prime(n)])

# Variables made inside a function stay inside it
def make_total():
    total = 100
    return total

print(make_total())
