# Threads & pools | Do many waiting tasks at the same time

import threading
import time
from concurrent.futures import ThreadPoolExecutor, as_completed


def download(n):
    time.sleep(0.5)                 # pretend this waits on the network
    return f"file {n} done"

start = time.perf_counter()
with ThreadPoolExecutor(max_workers=5) as pool:
    futures = [pool.submit(download, i) for i in range(5)]
    for f in as_completed(futures):
        print(f.result())
print(f"5 jobs in {time.perf_counter() - start:.2f}s (not 2.5s)")

# Shared data needs a lock
counter = 0
lock = threading.Lock()

def add_many():
    global counter
    for _ in range(100_000):
        with lock:
            counter += 1

threads = [threading.Thread(target=add_many) for _ in range(4)]
for t in threads:
    t.start()
for t in threads:
    t.join()
print("counter:", counter)

with ThreadPoolExecutor() as pool:
    print(list(pool.map(lambda x: x * x, range(8))))
