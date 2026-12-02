# Context managers | Setup and cleanup with "with"

import time
from contextlib import contextmanager, suppress


class Timer:
    def __enter__(self):
        self.start = time.perf_counter()
        return self                       # what "as t" receives

    def __exit__(self, exc_type, exc, tb):
        self.elapsed = time.perf_counter() - self.start
        print(f"block took {self.elapsed * 1000:.1f} ms")
        return False                      # False = don't hide errors


with Timer() as t:
    total = sum(i * i for i in range(200_000))
print("total:", total)


@contextmanager
def tag(name):
    print(f"<{name}>")
    try:
        yield                             # the with-block runs here
    finally:
        print(f"</{name}>")


with tag("html"):
    with tag("body"):
        print("  hello")

# suppress: ignore one kind of error on purpose
with suppress(ZeroDivisionError):
    1 / 0
print("still running")
