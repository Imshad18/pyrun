# Project: mini bank | Classes, errors, decorators and dataclasses together

from dataclasses import dataclass, field
from datetime import datetime
import functools


class BankError(Exception):
    pass


def logged(func):
    @functools.wraps(func)
    def wrapper(self, amount, *a, **k):
        try:
            result = func(self, amount, *a, **k)
            self.history.append((datetime.now().strftime("%H:%M:%S"), func.__name__, amount, "ok"))
            return result
        except BankError as e:
            self.history.append((datetime.now().strftime("%H:%M:%S"), func.__name__, amount, f"failed: {e}"))
            raise
    return wrapper


@dataclass
class Account:
    owner: str
    balance: float = 0.0
    history: list = field(default_factory=list, repr=False)

    @logged
    def deposit(self, amount):
        if amount <= 0:
            raise BankError("amount must be positive")
        self.balance += amount

    @logged
    def withdraw(self, amount):
        if amount > self.balance:
            raise BankError("not enough money")
        self.balance -= amount

    @logged
    def transfer(self, amount, to: "Account"):
        self.withdraw(amount)
        to.deposit(amount)


a, b = Account("Ali"), Account("Sara")
a.deposit(500)
a.transfer(200, b)
for action in (lambda: a.withdraw(1000), lambda: b.deposit(-5)):
    try:
        action()
    except BankError as e:
        print("error:", e)

print(a, b, sep="\n")
for row in a.history:
    print(*row)
