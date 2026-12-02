# Project: guess the number | Put the basics together

import random

secret = random.randint(1, 50)
tries = 0
print("I picked a number between 1 and 50.")

while True:
    text = input("Your guess: ")
    if not text.isdigit():
        print("Please type a whole number.")
        continue
    guess = int(text)
    tries += 1
    if guess < secret:
        print("Higher ⬆")
    elif guess > secret:
        print("Lower ⬇")
    else:
        print(f"Got it in {tries} tries! 🎉")
        break
