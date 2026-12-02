# Comprehensions | Build lists, dicts and sets in one line

nums = range(1, 11)

squares = [n * n for n in nums]
evens = [n for n in nums if n % 2 == 0]
labels = ["even" if n % 2 == 0 else "odd" for n in range(4)]
print(squares, evens, labels, sep="\n")

# dict comprehension
word_len = {w: len(w) for w in ["python", "is", "great"]}
print(word_len)

# set comprehension
first_letters = {w[0] for w in ["apple", "avocado", "banana"]}
print(first_letters)

# nested: flatten a grid
grid = [[1, 2, 3], [4, 5, 6]]
flat = [x for row in grid for x in row]
print(flat)

# transpose a grid
print([list(col) for col in zip(*grid)])
