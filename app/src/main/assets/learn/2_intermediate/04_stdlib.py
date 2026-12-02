# Handy standard library | random, datetime, collections, statistics

import random
from collections import Counter, defaultdict, deque, namedtuple
from datetime import date, datetime, timedelta
import statistics

print(random.choice(["red", "lime", "pink"]), random.randint(1, 6))
cards = list(range(1, 11))
random.shuffle(cards)
print(cards, random.sample(cards, 3))

now = datetime.now()
print(now.strftime("%Y-%m-%d %H:%M"))
print("in 100 days:", date.today() + timedelta(days=100))

words = "a b a c b a".split()
print(Counter(words).most_common(2))

groups = defaultdict(list)
for name in ["amy", "bob", "ann", "ben"]:
    groups[name[0]].append(name)
print(dict(groups))

q = deque([1, 2, 3])
q.appendleft(0); q.append(4)
print(q, q.popleft())

Point = namedtuple("Point", "x y")
p = Point(2, 5)
print(p, p.x + p.y)

marks = [72, 88, 95, 60, 88]
print(statistics.mean(marks), statistics.median(marks), statistics.mode(marks))
