# Input | Ask the user for values with input()

# input() always gives back text (str)
name = input("Your name: ")
print("Hi", name)

# Convert to a number before doing math
age = int(input("Your age: "))
print("In 10 years you will be", age + 10)

# float() for decimals
price = float(input("Price of one item: "))
qty = int(input("How many? "))
print(f"Total: {price * qty:.2f}")
