#!/usr/bin/env python3
# F7 store readback evaluator: parses Android SharedPreferences XML with a real XML parser,
# selects the exact readlater/bookmarks preference keys, decodes the stored JSON arrays and
# matches the FULL synthetic fixture identity (exact u == fixture URL), never substrings or
# line ranges. Fail-closed: malformed XML, non-<map> root, duplicate keys, non-JSON or
# non-array values all exit 2 with a reason on stderr and NO verdict on stdout.
# Usage: f7prefs.py FILE -> stdout "RL=<n> BM=<n> rl_key=present|absent bm_key=present|absent rl_total=<n> bm_total=<n>"
import sys, json, xml.etree.ElementTree as ET
FIX = "http://10.0.2.2:8000/privmark.html?f=rlt-fixture"
def die(msg):
    print("f7prefs: UNQUALIFIED: " + msg, file=sys.stderr); sys.exit(2)
def main():
    if len(sys.argv) != 2: die("usage")
    try: raw_file = open(sys.argv[1], encoding="utf-8").read()
    except Exception as e: die("read failed: %s" % e)
    end = raw_file.find("</map>")   # fread transport appends a __FREAD_OK__ sentinel after the document
    if end < 0: die("no </map> in capture")
    try: root = ET.fromstring(raw_file[:end + 6]).getroot() if False else ET.fromstring(raw_file[:end + 6])
    except Exception as e: die("XML parse failed: %s" % e)
    if root.tag != "map": die("root is <%s>, not <map>" % root.tag)
    keys = {}
    for el in root:
        n = el.get("name")
        if n is None: continue
        if n in keys: die("duplicate preference key %r" % n)
        keys[n] = el
    out = []
    for store in ("readlater", "bookmarks"):
        el = keys.get(store)
        if el is None:
            out += ["%s_key=absent" % ("rl" if store == "readlater" else "bm")]; continue
        raw = el.text or ""
        try: arr = json.loads(raw)
        except Exception as e: die("%s value is not JSON: %s" % (store, e))
        if not isinstance(arr, list): die("%s value is not a JSON array" % store)
        n = 0
        for ent in arr:
            if isinstance(ent, dict) and ent.get("u") == FIX: n += 1
        out += ["%s=%d" % ("RL" if store == "readlater" else "BM", n),
                "%s_key=present" % ("rl" if store == "readlater" else "bm"),
                "%s_total=%d" % ("rl" if store == "readlater" else "bm", len(arr))]
    # ordered output: RL, BM, then keys/totals
    rl = [x for x in out if x.startswith(("RL=", "rl_"))]; bm = [x for x in out if x.startswith(("BM=", "bm_"))]
    print(" ".join([rl[0], bm[0]] + sorted(rl[1:]) + sorted(bm[1:])))
main()
