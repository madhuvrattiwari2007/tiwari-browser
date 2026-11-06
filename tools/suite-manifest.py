#!/usr/bin/env python3
"""Source-side test manifest: every non-abstract class with >=1 @Test (plain or
fully-qualified @org.junit.Test) in browser/src/test, with per-class test counts.
Use the printed class list for --tests filters (CLASS names, never file names);
after a run, diff this list against TEST-*.xml filenames to prove full execution.
Brace matching runs on text with string literals stripped (raw triple-quoted
strings first), so braces inside strings cannot break class spans."""
import glob, re, os, sys
root = os.path.join(os.path.dirname(__file__), '..', 'browser', 'src', 'test', 'java')
RAW = chr(0) + chr(0) + chr(0)
def strip_strings(txt):
    txt = re.sub(chr(34)*3 + '.*?' + chr(34)*3, 'SS', txt, flags=re.S)   # Kotlin raw strings
    return re.sub(chr(34) + r'(?:\\.|[^\\' + chr(34) + '])*' + chr(34), 'SS', txt)
def classes_in(txt):
    txt = strip_strings(txt)
    out = []
    for m in re.finditer(r'^((?:internal|abstract|open)\s+)*class\s+(\w+)[^\{]*\{', txt, re.M):
        name = m.group(2); start = m.end()-1; depth = 0; i = start
        while i < len(txt):
            if txt[i] == '{': depth += 1
            elif txt[i] == '}':
                depth -= 1
                if depth == 0: break
            i += 1
        body = txt[start:i]
        n = body.count('@Test') + body.count('@org.junit.Test')
        out.append((name, 'abstract' in (m.group(1) or ''), n))
    return out
total_c = total_t = 0
for f in sorted(glob.glob(os.path.join(root, 'com', 'tiwari', 'browser', '*.kt'))):
    txt = open(f).read()
    if '@Test' not in txt and 'junit.Test' not in txt: continue
    for name, abstr, n in classes_in(txt):
        if abstr or n == 0: continue
        total_c += 1; total_t += n
        print('com.tiwari.browser.' + name + '\t' + str(n))
print('# classes={} tests={}'.format(total_c, total_t), file=sys.stderr)
