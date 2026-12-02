# Magic (dunder) methods | Make your objects act like built-ins

class Vector:
    def __init__(self, *parts):
        self.parts = list(parts)

    def __repr__(self):                   # shown in the console
        return f"Vector{tuple(self.parts)}"

    def __len__(self):                    # len(v)
        return len(self.parts)

    def __getitem__(self, i):             # v[i] and for-loops
        return self.parts[i]

    def __add__(self, other):             # v + w
        return Vector(*(a + b for a, b in zip(self, other)))

    def __mul__(self, k):                 # v * 3
        return Vector(*(a * k for a in self))

    __rmul__ = __mul__                    # 3 * v

    def __eq__(self, other):              # v == w
        return isinstance(other, Vector) and self.parts == other.parts

    def __abs__(self):                    # abs(v)
        return sum(a * a for a in self) ** 0.5

    def __bool__(self):                   # if v:
        return any(self.parts)

    def __call__(self, i):                # v(i) acts like a function
        return self.parts[i]


v, w = Vector(1, 2, 3), Vector(4, 5, 6)
print(v + w, v * 2, 3 * v)
print(len(v), v[0], list(v), abs(Vector(3, 4)))
print(v == Vector(1, 2, 3), bool(Vector(0, 0)), v(2))
print(sorted([Vector(3, 4), Vector(1, 1)], key=abs))
