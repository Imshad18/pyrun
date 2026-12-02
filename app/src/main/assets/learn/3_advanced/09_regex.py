# Regular expressions | Find patterns in text

import re

text = "Call +91 98765 43210 or mail dev@pyrun.app / help@site.org before 2026-12-31."

print(re.findall(r"[\w.]+@[\w.]+\.\w+", text))              # emails
print(re.search(r"\d{4}-\d{2}-\d{2}", text).group())        # a date

m = re.search(r"(?P<year>\d{4})-(?P<month>\d{2})-(?P<day>\d{2})", text)
print(m.group("year"), m["month"], m.groupdict())

print(re.sub(r"\d", "#", "pin 4821"))                       # replace
print(re.split(r"[,;\s]+", "a, b;c  d"))

pattern = re.compile(r"^\w+\.py$", re.IGNORECASE)
for name in ["main.py", "notes.txt", "TEST.PY"]:
    print(name, bool(pattern.match(name)))

# non-greedy .*? vs greedy .*
html = "<b>one</b><b>two</b>"
print(re.findall(r"<b>(.*?)</b>", html), re.findall(r"<b>(.*)</b>", html))
