# Needs:  pip install matplotlib   (native wheel, pulled from the Android wheel repo)
# plt.show() renders the figure right inside the console.
import math
import matplotlib.pyplot as plt

xs = [i / 10 for i in range(0, 63)]
fig, ax = plt.subplots(figsize=(6, 3.2), facecolor="#050505")
ax.set_facecolor("#050505")
ax.plot(xs, [math.sin(x) for x in xs], color="#C8FF2E", lw=2.5, label="sin")
ax.plot(xs, [math.cos(x) for x in xs], color="#FF2E88", lw=2.5, label="cos")
ax.tick_params(colors="#BFA6E8")
for s in ax.spines.values():
    s.set_color("#2E1B33")
ax.legend(facecolor="#160E17", labelcolor="#F6F1E7", edgecolor="#2E1B33")
plt.show()
