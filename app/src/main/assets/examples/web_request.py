# Uses only the standard library. After installing `requests` in Packages,
# try:  import requests; print(requests.get(URL).json())
import json
import urllib.request

URL = "https://pypi.org/pypi/pip/json"

with urllib.request.urlopen(URL, timeout=15) as r:
    data = json.load(r)

info = data["info"]
print("package :", info["name"])
print("latest  :", info["version"])
print("summary :", info["summary"])
