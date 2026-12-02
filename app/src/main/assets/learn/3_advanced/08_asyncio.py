# asyncio | async / await for lots of waiting at once

import asyncio
import time


async def fetch(name, delay):
    await asyncio.sleep(delay)       # waits without blocking others
    return f"{name} after {delay}s"


async def main():
    start = time.perf_counter()
    results = await asyncio.gather(fetch("a", 1), fetch("b", 0.5), fetch("c", 0.8))
    print(results, f"in {time.perf_counter() - start:.1f}s")

    task = asyncio.create_task(fetch("background", 0.3))
    print("doing other work...")
    print(await task)

    try:
        await asyncio.wait_for(fetch("slow", 5), timeout=0.5)
    except asyncio.TimeoutError:
        print("slow one timed out")

    queue = asyncio.Queue()

    async def producer():
        for i in range(3):
            await queue.put(i)
            await asyncio.sleep(0.1)
        await queue.put(None)

    async def consumer():
        while (item := await queue.get()) is not None:
            print("got", item)

    await asyncio.gather(producer(), consumer())


asyncio.run(main())
