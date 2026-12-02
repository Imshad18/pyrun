# Iterators & generators | Make values one at a time

def count_up(limit):
    n = 1
    while n <= limit:
        yield n          # pause here and hand back n
        n += 1

for x in count_up(3):
    print(x)

gen = count_up(2)
print(next(gen), next(gen))
try:
    next(gen)
except StopIteration:
    print("generator is done")


def fibonacci():
    a, b = 0, 1
    while True:          # endless, but only computes what you ask for
        yield a
        a, b = b, a + b

from itertools import islice
print(list(islice(fibonacci(), 12)))

# generator expression: like a list comprehension, but lazy
big = (n * n for n in range(10_000_000))
print(sum(n for n in range(1000)), next(big), next(big))


# your own iterator class
class Countdown:
    def __init__(self, start):
        self.n = start

    def __iter__(self):
        return self

    def __next__(self):
        if self.n <= 0:
            raise StopIteration
        self.n -= 1
        return self.n + 1

print(list(Countdown(5)))
