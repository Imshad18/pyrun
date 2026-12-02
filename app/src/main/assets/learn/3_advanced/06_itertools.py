# itertools & functools | Powerful loops in one line

from itertools import (accumulate, chain, combinations, count, cycle,
                       groupby, islice, permutations, product, zip_longest)
from functools import reduce
import operator

print(list(chain([1, 2], (3, 4), "ab")))
print(list(product("AB", [1, 2])))
print(list(permutations("abc", 2)))
print(list(combinations(range(4), 2)))
print(list(accumulate([1, 2, 3, 4])))            # running total
print(list(accumulate([1, 2, 3, 4], operator.mul)))
print(list(islice(count(10, 5), 4)))
print(list(islice(cycle("xy"), 5)))
print(list(zip_longest("abc", [1], fillvalue="-")))

# groupby needs sorted data
words = sorted(["apple", "avocado", "bean", "beet", "corn"], key=lambda w: w[0])
for letter, group in groupby(words, key=lambda w: w[0]):
    print(letter, list(group))

print(reduce(operator.add, range(1, 11)))
print(reduce(lambda a, b: a if a > b else b, [3, 9, 2]))
