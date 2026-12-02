# *args, **kwargs, lambda | Flexible functions

def total(*numbers):              # any number of positional args
    return sum(numbers)

print(total(1, 2, 3), total())


def profile(name, **info):        # any number of keyword args
    print(name, info)

profile("Ali", city="Miraj", job="dev")


def show(a, b, *rest, sep="-", **opts):
    print(a, b, rest, sep, opts)

show(1, 2, 3, 4, sep="|", color="lime")

# unpack into a call
nums = [4, 5]
cfg = {"sep": "+"}
show(*nums, **cfg)

# lambda: a tiny unnamed function
double = lambda x: x * 2
print(double(21))

people = [("zoe", 31), ("adam", 25), ("mia", 28)]
print(sorted(people, key=lambda p: p[1]))       # sort by age
print(list(map(lambda p: p[0].title(), people)))
print(list(filter(lambda p: p[1] > 26, people)))
print(max(people, key=lambda p: p[1]))
