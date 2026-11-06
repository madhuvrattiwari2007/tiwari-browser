from pathlib import Path
import subprocess,os,time,json,shutil
root=Path('/tmp/tb');base=Path('/tmp/lifetime-q'); results=[]
for mode in ['healthy','allhang','wedge','termignore']:
 w=base/mode; shutil.rmtree(w,ignore_errors=True); (w/'stub').mkdir(parents=True,exist_ok=True); (w/'bin').mkdir(exist_ok=True); (w/'tools').symlink_to(root/'tools') if not (w/'tools').exists() else None
 (w/'fixture.apk').touch()
 (w/'bin/adb').write_text('''#!/bin/bash
case "$QMODE" in
 allhang) echo 'SAMPLE-fixture-not-real partial stderr' >&2; sleep 100;;
 termignore) trap '' TERM; echo 'SAMPLE-fixture-not-real partial stderr' >&2; sleep 100;;
 wedge) if [ -f "$STUB/wedge" ]; then echo 'SAMPLE-fixture-not-real wedged' >&2; sleep 100; fi
 if [ "$1 $2" = 'shell uiautomator' ]; then touch "$STUB/wedge"; sleep 100; fi;;
esac
exec /tmp/tb/tools/test/stubs/adb "$@"
''');(w/'bin/adb').chmod(0o755)
 env=dict(os.environ,PATH=str(w/'bin')+':'+str(root/'tools/test/stubs')+':'+os.environ['PATH'],STUB=str(w/'stub'),SCEN='happy',QMODE=mode,AAPT=str(root/'tools/test/stubs/aapt'),APK=str(w/'fixture.apk'),EMU_FAST='.01',EMU_BUDGET='24',EMU_LIFETIME_ENABLE='1',EMU_CLEANUP_RESERVE='13',EMU_CLEANUP_CAP='5',EMU_CLEAN_PROBE='1',EMU_A_TIMEOUT='1',EMU_DUMP_TIMEOUT='1',EMU_WAIT_BOOT='1',EMU_INSTALL_TIMEOUT='2',DIAG_BUDGET='130')
 t=time.monotonic();r=subprocess.run(['bash','tools/emu-secure.sh'],cwd=w,env=env,stdout=(w/'run.out').open('w'),stderr=subprocess.STDOUT,timeout=30);dt=time.monotonic()-t
 row=dict(mode=mode,rc=r.returncode,seconds=round(dt,3),cap=24,within=dt<24,expected=(r.returncode==0 if mode=='healthy' else r.returncode!=0));results.append(row);print(row,flush=True)
 print((w/'out/steps.txt').read_text().splitlines()[-4:],flush=True)
(base/'results.json').write_text(json.dumps(results,indent=2));assert all(r['within'] and r['expected'] for r in results)
