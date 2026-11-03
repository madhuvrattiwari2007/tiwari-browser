#!/bin/bash
# wrap.sh name width height  -> /tmp/w_name_width.png and metrics line
n=$1; w=$2; h=$3; sy=${4:-0}
cat > /tmp/wrap_$n.html <<H
<body style="margin:0;background:#888"><iframe id=f style="border:0;width:${w}px;height:${h}px;background:#fff" src="file://$HOME/fx/internal.html$(cat p_$n.txt)"></iframe><pre id=m style="color:#fff;font:12px monospace"></pre>
<script>setTimeout(function(){var d=document.getElementById('f').contentDocument,wn=document.getElementById('f').contentWindow;var e=d.documentElement;var cols=getComputedStyle(d.querySelector('[style*="grid-template-columns"]')||d.body).gridTemplateColumns;document.getElementById('m').textContent='innerWidth='+wn.innerWidth+' scrollW='+e.scrollWidth+' clientW='+e.clientWidth+' scrollH='+e.scrollHeight+' clientH='+e.clientHeight+' cols='+cols},700);setTimeout(function(){document.getElementById("f").contentWindow.scrollTo(0,${sy})},900)</script></body>
H
google-chrome --headless=new --no-sandbox --disable-gpu --allow-file-access-from-files --hide-scrollbars --virtual-time-budget=3000 --window-size=$((w+20)),$((h+60)) --screenshot=/tmp/w_${n}_$w.png file:///tmp/wrap_$n.html >/dev/null 2>&1
google-chrome --headless=new --no-sandbox --disable-gpu --allow-file-access-from-files --virtual-time-budget=3000 --dump-dom file:///tmp/wrap_$n.html 2>/dev/null | grep -o 'innerWidth=[^<]*'
