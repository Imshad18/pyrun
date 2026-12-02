# Errors & exceptions | try, except, else, finally, raise

def safe_divide(a, b):
    try:
        result = a / b
    except ZeroDivisionError:
        print("can't divide by zero")
        return None
    else:
        return result          # runs only if no error
    finally:
        print("finished", a, "/", b)   # always runs

print(safe_divide(10, 2))
print(safe_divide(1, 0))

# Catch several kinds, and look at the error
for value in ["12", "abc", None]:
    try:
        print(int(value) * 2)
    except (ValueError, TypeError) as e:
        print("bad value:", type(e).__name__, "-", e)


# Make your own error type
class NotEnoughMoney(Exception):
    pass

def withdraw(balance, amount):
    if amount > balance:
        raise NotEnoughMoney(f"need {amount - balance} more")
    return balance - amount

try:
    withdraw(50, 80)
except NotEnoughMoney as e:
    print("Error:", e)
