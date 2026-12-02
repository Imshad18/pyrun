# Decorators | Wrap functions to add behaviour

import functools
import time


def timer(func):
    @functools.wraps(func)            # keeps the original name and docstring
    def wrapper(*args, **kwargs):
        start = time.perf_counter()
        result = func(*args, **kwargs)
        ms = (time.perf_counter() - start) * 1000
        print(f"{func.__name__} took {ms:.2f} ms")
        return result
    return wrapper


@timer                                # same as: slow_sum = timer(slow_sum)
def slow_sum(n):
    return sum(range(n))

print(slow_sum(1_000_000))


def repeat(times):                    # a decorator that takes arguments
    def deco(func):
        @functools.wraps(func)
        def wrapper(*a, **k):
            return [func(*a, **k) for _ in range(times)]
        return wrapper
    return deco


@repeat(3)
def hello(name):
    return f"hi {name}"

print(hello("dev"))


def retry(attempts):
    def deco(func):
        @functools.wraps(func)
        def wrapper(*a, **k):
            for i in range(1, attempts + 1):
                try:
                    return func(*a, **k)
                except Exception as e:
                    print(f"attempt {i} failed: {e}")
            raise RuntimeError("all attempts failed")
        return wrapper
    return deco


calls = {"n": 0}

@retry(3)
def flaky():
    calls["n"] += 1
    if calls["n"] < 3:
        raise ValueError("not yet")
    return "worked"

print(flaky(), "|", slow_sum.__name__)
