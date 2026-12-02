# Dicts, sets, tuples | Key-value data, unique items, fixed groups

# dict: key -> value
person = {"name": "Meera", "age": 24}
person["city"] = "Pune"          # add
person["age"] += 1               # change
print(person)
print(person["name"], person.get("phone", "no phone"))

for key, value in person.items():
    print(f"{key}: {value}")

print(list(person.keys()), list(person.values()))
del person["city"]
print("city" in person)

# set: unique items, no order
tags = {"py", "android", "py"}
print(tags)                      # the duplicate is gone
tags.add("code")
a, b = {1, 2, 3}, {2, 3, 4}
print(a | b, a & b, a - b)       # union, both, only in a

# tuple: like a list but can't change
point = (3, 4)
x, y = point                     # unpacking
print(x, y, point[0])

# Count words with a dict
text = "the cat and the hat and the bat"
counts = {}
for w in text.split():
    counts[w] = counts.get(w, 0) + 1
print(counts)
