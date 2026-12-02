# Descriptors & class hooks | How Python builds attributes and classes

class Positive:
    """A reusable check for attributes (this is how @property works)."""

    def __set_name__(self, owner, name):
        self.name = "_" + name

    def __get__(self, obj, objtype=None):
        return getattr(obj, self.name)

    def __set__(self, obj, value):
        if value <= 0:
            raise ValueError(f"{self.name[1:]} must be > 0, got {value}")
        setattr(obj, self.name, value)


class Product:
    price = Positive()
    stock = Positive()

    def __init__(self, price, stock):
        self.price = price
        self.stock = stock


p = Product(9.5, 3)
print(p.price, p.stock)
try:
    p.price = -1
except ValueError as e:
    print("blocked:", e)


# __init_subclass__: run code whenever someone subclasses you
class Plugin:
    registry = {}

    def __init_subclass__(cls, name=None, **kw):
        super().__init_subclass__(**kw)
        Plugin.registry[name or cls.__name__.lower()] = cls


class Upper(Plugin, name="upper"):
    def run(self, s):
        return s.upper()

class Reverse(Plugin):
    def run(self, s):
        return s[::-1]

for key, cls in Plugin.registry.items():
    print(key, "->", cls().run("pyrun"))

# classes are objects too: type() can build one
Dyn = type("Dyn", (), {"hello": lambda self: "made by type()"})
print(Dyn().hello(), type(Dyn))
