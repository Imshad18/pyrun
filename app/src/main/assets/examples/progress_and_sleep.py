# \r progress updates, time.sleep and the STOP button all work.
import time

total = 40
for i in range(total + 1):
    bar = "█" * i + "·" * (total - i)
    print(f"\r\033[92m{bar}\033[0m {i * 100 // total:3d}%", end="", flush=True)
    time.sleep(0.05)
print("\ndone")
