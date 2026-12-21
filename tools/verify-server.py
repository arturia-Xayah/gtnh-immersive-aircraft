#!/usr/bin/env python3
"""Run only the prepared isolated GTNH server; never starts a graphical client."""
import argparse, pathlib, subprocess, time, shutil, json, hashlib, datetime
p=argparse.ArgumentParser();p.add_argument('--java',required=True);p.add_argument('--runtime',type=pathlib.Path,required=True);p.add_argument('--artifact',type=pathlib.Path);p.add_argument('--reports',type=pathlib.Path);a=p.parse_args()
root=pathlib.Path(__file__).resolve().parents[1]
runtime=a.runtime.resolve()
assert runtime.name=='immersive-aircraft-2.9.1' and (runtime/'server.properties').read_text().find('server-port=25581')>=0
if 'eula=true' not in (runtime/'eula.txt').read_text():
 raise SystemExit('Minecraft EULA has not been confirmed for this instance')
jar=(a.artifact or root/'build/libs/immersive-aircraft-gtnh-0.1.3-dev.jar').resolve()
reports=(a.reports or root/'verification').resolve()
reports.mkdir(parents=True,exist_ok=True)
for old in (runtime/'mods').glob('immersive-aircraft-gtnh-*.jar'):
 if old.name != jar.name:
  backup=runtime/'disabled-mods'
  backup.mkdir(exist_ok=True)
  digest=hashlib.sha256(old.read_bytes()).hexdigest()[:12]
  shutil.move(str(old),str(backup/(old.stem+'-'+digest+old.suffix)))
shutil.copy2(jar,runtime/'mods'/jar.name)
artifact_sha256=hashlib.sha256(jar.read_bytes()).hexdigest()
started_at=datetime.datetime.now(datetime.timezone.utc).isoformat()
result=runtime/'aircraft-verification.json'
if result.exists():result.unlink()
report=dict(passed=False, status='starting', tested_jar_sha256=artifact_sha256, started_at_utc=started_at, active_processor_count=2, port=25581, checks=[])
report_path=reports/'server-checks.json'
report_path.write_text(json.dumps(report,indent=2)+'\n')
log=reports/'server-console.log'
cmd=['taskpolicy','-b','nice','-n','10',a.java,'-XX:ActiveProcessorCount=2','-Xms2G','-Xmx6G','-Dimmersive_aircraft.verify=true','-Dfml.readTimeout=180','-Duser.language=en','-Djline.terminal=jline.UnsupportedTerminal','@java9args.txt','-jar','lwjgl3ify-forgePatches.jar','nogui']
with log.open('w') as out:
 proc=subprocess.Popen(cmd,cwd=runtime,stdin=subprocess.PIPE,stdout=out,stderr=subprocess.STDOUT,text=True)
 print('Dedicated server PID',proc.pid,flush=True)
 start=time.monotonic();requested=False;stopping=False
 try:
  while proc.poll() is None and time.monotonic()-start<900:
   text=log.read_text(errors='replace')
   if not requested and 'Done (' in text:
    proc.stdin.write('ia_verify\n');proc.stdin.flush();requested=True
    print('Server ready; running aircraft checks',flush=True)
   if result.exists() and not stopping:
    report=json.loads(result.read_text())
    report.update(tested_jar_sha256=artifact_sha256, started_at_utc=started_at, active_processor_count=2, port=25581)
    (reports/'server-checks.json').write_text(json.dumps(report,indent=2)+'\n')
    print('Verification:',report.get('passed'),len(report.get('checks',[])),'checks',flush=True)
    proc.stdin.write('stop\n');proc.stdin.flush();stopping=True
   time.sleep(1)
 finally:
  if proc.poll() is None:
   if not stopping:
    proc.stdin.write('stop\n');proc.stdin.flush()
   try:proc.wait(timeout=45)
   except subprocess.TimeoutExpired:
    proc.terminate()
    try:proc.wait(timeout=15)
    except subprocess.TimeoutExpired:proc.kill();proc.wait()
 print('Server stopped, exit code',proc.returncode,flush=True)
 if not result.exists():
  report.update(status='failed', failure='Server did not produce aircraft verification results; see server-console.log')
 if result.exists():
  report['status']='completed'
 report['server_exit_code']=proc.returncode
 report['server_stopped']=True
 (reports/'server-checks.json').write_text(json.dumps(report,indent=2)+'\n')
 if not result.exists():raise SystemExit('Server did not produce aircraft verification results; inspect verification/server-console.log')
 if not json.loads(result.read_text()).get('passed'):raise SystemExit(1)
