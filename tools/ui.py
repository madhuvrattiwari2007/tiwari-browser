import sys,re
xml,needle=sys.argv[1],sys.argv[2].lower()
ALL=len(sys.argv)>3 and sys.argv[3]=='bounds'
exact=needle.startswith('=')
needle=needle.lstrip('=')
d=open(xml,encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>',d):
    n=m.group(0)
    t=re.search(r' text="([^"]*)"',n); cd=re.search(r'content-desc="([^"]*)"',n); rid=re.search(r'resource-id="([^"]*)"',n)
    vals=[(t.group(1) if t else '').lower(),(cd.group(1) if cd else '').lower()]
    if any((v==needle if exact else needle in v) for v in vals if v) or (rid and rid.group(1).lower()==needle):
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n)
        x1,y1,x2,y2=map(int,b.groups())
        if ALL: print('[%d,%d][%d,%d] clickable=%s centre=%d,%d' % (x1,y1,x2,y2,'true' if 'clickable="true"' in n else 'false',(x1+x2)//2,(y1+y2)//2)); continue
        print((x1+x2)//2,(y1+y2)//2); sys.exit(0)
sys.exit(0 if ALL else 1)
