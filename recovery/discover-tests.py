# Writes /tmp/good.txt: every test-source class that contains @Test (or a .go( render helper call). Run from ~ : python3 discover-tests.py
import re,glob,os
files=glob.glob(os.path.expanduser('~/tb/browser/src/test/java/com/tiwari/browser/*.kt'))
txt="".join(open(f).read() for f in files)
names=sorted(set(re.findall(r'class ([A-Za-z0-9_]+)',txt)))
good=[]
for n in names:
    m=re.search(r'class '+n+r'\b[^{]*\{',txt)
    if not m: continue
    rest=txt[m.end():]; nxt=re.search(r'\n(@RunWith|class |object )',rest); body=rest[:nxt.start() if nxt else len(rest)]
    if '@Test' in body or '.go(' in body: good.append(n)
open('/tmp/good.txt','w').write("\n".join(good)); print(len(good),"classes")
