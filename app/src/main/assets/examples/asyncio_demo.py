import asyncio
import random


async def worker(name: str):
    delay = random.uniform(0.2, 1.0)
    await asyncio.sleep(delay)
    return f"{name} finished in {delay:.2f}s"


async def main():
    results = await asyncio.gather(*(worker(f"job-{i}") for i in range(5)))
    for r in results:
        print(r)


asyncio.run(main())
