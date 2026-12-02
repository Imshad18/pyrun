# Strings | Index, slice, change and format text

s = "Python on Android"

print(len(s))          # number of characters
print(s[0], s[-1])     # first and last character
print(s[0:6])          # slice: from 0 up to (not including) 6
print(s[7:])           # from 7 to the end
print(s[::-1])         # reversed

print(s.upper(), "|", s.lower())
print(s.replace("Android", "my phone"))
print(s.split(" "))                 # break into a list of words
print("-".join(["a", "b", "c"]))    # join a list into text
print("  spaces  ".strip() + "!")
print(s.startswith("Py"), "on" in s, s.count("o"), s.find("Android"))

# f-strings put values inside text
name, score = "Ravi", 93.456
print(f"{name} scored {score:.1f} points")
print(f"{name:>10}|")       # right-align in 10 spaces
print(f"{42:05d}")          # pad with zeros
print(f"{1234567:,}")       # thousands separator

# Multi-line text
poem = """roses are red
code is green"""
print(poem)
