# F7 dispatch-geometry evidence. PRIMARY check needs NO mapping: the click event's own client coords
# vs the fired row's getBoundingClientRect, BOTH in viewport CSS space at dispatch time. SECONDARY check
# maps the fired row's rect into device coords via the a11y WebView bounds - assumptions reported, not
# inferred from: transforms/device scale/WebView offsets/event retargeting can affect the mapping.
# Neither result alone confirms reflow or an app bug. Usage: geohit.py STEPS_TXT "geo=.. ev=.. vp=.. sr=.."
import sys,re,math
steps,geo=open(sys.argv[1],encoding='utf-8').read(),sys.argv[2]
m=re.search(r'geo=(-?\d+),(-?\d+),(-?\d+),(-?\d+) ev=(-?\d+),(-?\d+) vp=(\d+),(\d+),(-?\d+) sr=([01])\b',geo)
if not m: sys.exit(1)
g=[int(x) for x in m.groups()]
incss='yes' if g[0]<=g[4]<=g[2] and g[1]<=g[5]<=g[3] else 'no'
out=['same-space event-in-fired-row=%s (CSS viewport coords, no mapping)' % incss, 'same-row-target=%s' % g[9]]
taps=re.findall(r'tapact\(Move to bookmarks\): tapped (\d+),(\d+) ',steps)
wv=re.findall(r'webview=bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',steps)
if taps and wv and g[6]>0:
    tx,ty=map(int,taps[-1]); x1,y1,x2,y2=map(int,wv[-1])
    s=(x2-x1)/g[6]
    r=[x1+g[0]*s,y1+g[1]*s,x1+g[2]*s,y1+g[3]*s]
    ev=[x1+g[4]*s,y1+g[5]*s]
    indev='yes' if r[0]<=tx<=r[2] and r[1]<=ty<=r[3] else 'no'
    d=math.hypot(ev[0]-tx,ev[1]-ty)
    out.append('device-mapped tap-in-fired-row=%s (rect dev=[%d,%d][%d,%d] tap=(%d,%d) event-point dev=(%d,%d) delta=%.0fpx; ASSUMES scale=%.3f from a11y webview width/vp width, origin at a11y webview bounds; transforms/offset/retargeting unverified)' % (indev,r[0],r[1],r[2],r[3],tx,ty,ev[0],ev[1],d,s))
else:
    out.append('device-mapped comparison unavailable (no tap/webview bounds)')
out.append('vp=%dx%d scroll=%d; neither same-space nor mapped result alone confirms reflow or an app defect' % (g[6],g[7],g[8]))
print('; '.join(out))
