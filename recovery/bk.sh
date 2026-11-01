#!/bin/bash
# usage: bk.sh NN name   -> zips source, copies recovery notes, pushes to the private branch, then verifies the remote head equals the local commit
set -e; cd ~/tb; rm -f /tmp/z.zip; zip -qr /tmp/z.zip . -x 'browser/ocr/jni/*' 'browser/ocr/assets/*' 'browser/ocr/*.jar' 'build/*' '*/build/*' '.gradle/*' 'local.properties' '.git/*' '.kotlin/*'
cd ~/tb-clone && cp /tmp/z.zip tb-source-v$1-$2.zip && cp ~/bk.sh ~/env.sh recovery/ && git add -A >/dev/null && git -c user.email=a@b -c user.name=tb commit -qm "v$1 $2"
T=$(cat ~/.vault/github-token-*/password)
git push -q https://x-access-token:$T@github.com/madhuvrattiwari2007/tiwari-browser.git HEAD:rebuild-1.0-source-backup 2>&1|tail -1
L=$(git rev-parse HEAD); R=$(git ls-remote https://x-access-token:$T@github.com/madhuvrattiwari2007/tiwari-browser.git rebuild-1.0-source-backup | cut -f1)
[ "$L" = "$R" ] && echo "REMOTE VERIFIED $R tb-source-v$1-$2.zip" || echo "REMOTE MISMATCH local=$L remote=$R"
