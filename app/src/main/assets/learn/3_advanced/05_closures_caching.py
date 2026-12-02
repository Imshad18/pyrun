# Closures, scope & caching | Functions that remember

from functools import lru_cache, partial


def make_counter():
    count = 0
    def step():
        nonlocal count            # change the outer variable
        count += 1
        return count
    return step                   # the inner function keeps "count" alive

c1, c2 = make_counter(), make_counter()
print(c1(), c1(), c1(), c2())


def multiplier(k):
    return lambda x: x * k

triple = multiplier(3)
print(triple(7))

# partial: fix some arguments in advance
to_binary = partial(int, base=2)
print(to_binary("101010"))


@lru_cache(maxsize=None)          # remember results of earlier calls
def fib(n):
    return n if n < 2 else fib(n - 1) + fib(n - 2)

print(fib(200))
print(fib.cache_info())

# LEGB: Local, Enclosing, Global, Built-in
x = "global"
def outer():
    x = "enclosing"
    def inner():
        return x
    return inner()
print(outer())
