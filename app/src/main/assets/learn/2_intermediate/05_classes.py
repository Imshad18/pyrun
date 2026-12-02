# Classes & objects | Bundle data and behaviour together

class Dog:
    species = "dog"                    # shared by all dogs

    def __init__(self, name, age):     # runs when you make a Dog
        self.name = name               # each dog has its own name
        self.age = age

    def bark(self):
        return f"{self.name} says woof"

    def birthday(self):
        self.age += 1

    def __str__(self):                 # what print() shows
        return f"Dog({self.name}, {self.age})"


rex = Dog("Rex", 3)
max_ = Dog("Max", 5)

print(rex.bark())
rex.birthday()
print(rex, max_)
print(rex.species, isinstance(rex, Dog))


class Counter:
    def __init__(self):
        self._count = 0                 # _ means "private by habit"

    @property
    def count(self):                    # read like an attribute
        return self._count

    def click(self):
        self._count += 1
        return self                     # lets you chain calls

c = Counter()
c.click().click().click()
print("clicks:", c.count)
