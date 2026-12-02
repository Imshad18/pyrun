# Variables & types | Store values and check their type

name = "Asha"        # str   (text)
age = 21             # int   (whole number)
height = 1.65        # float (decimal number)
is_student = True    # bool  (True or False)
nothing = None       # None  (no value yet)

print(name, age, height, is_student, nothing)

# type() tells you what kind of value something is
print(type(name), type(age), type(height), type(is_student), type(nothing))

# Variables can change
age = age + 1
print("Next year:", age)

# Several at once
x, y, z = 1, 2, 3
print(x, y, z)

# Swap two values
x, y = y, x
print("swapped:", x, y)

# Convert between types
print(int("42") + 1)        # text -> number
print(str(3.5) + " meters") # number -> text
print(float("2.5") * 2)
print(bool(0), bool(7), bool(""), bool("hi"))
