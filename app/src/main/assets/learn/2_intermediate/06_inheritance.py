# Inheritance | Reuse and extend classes

class Shape:
    def __init__(self, name):
        self.name = name

    def area(self):
        return 0

    def describe(self):
        return f"{self.name} with area {self.area():.2f}"


class Rect(Shape):
    def __init__(self, w, h):
        super().__init__("rectangle")   # call the parent __init__
        self.w, self.h = w, h

    def area(self):                     # override the parent method
        return self.w * self.h


class Square(Rect):
    def __init__(self, side):
        super().__init__(side, side)
        self.name = "square"


class Circle(Shape):
    def __init__(self, r):
        super().__init__("circle")
        self.r = r

    def area(self):
        return 3.14159 * self.r ** 2


shapes = [Rect(3, 4), Square(5), Circle(1)]
for s in shapes:
    print(s.describe())          # same call, different behaviour

print(isinstance(shapes[1], Rect), issubclass(Square, Shape))
print(Square.__mro__)            # the order Python looks for methods
