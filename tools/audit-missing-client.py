#!/usr/bin/env python3
"""Challenge the existing backend suite with a deliberately unusable client artifact.

Never distribute the mutant. The normal build jar and normal validation reports stay intact.
Only the existing isolated server runs, through verify-server.py's resource limits.
"""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import zipfile

p = argparse.ArgumentParser()
p.add_argument('--java', required=True)
a = p.parse_args()
root = Path(__file__).resolve().parents[1]
baseline = root / 'build/libs/immersive-aircraft-gtnh-0.1.2-dev.jar'
runtime = root.parent.parent / 'runtime/immersive-aircraft-2.9.1'
out = root / 'verification/test-audit-2026-12-04'
mutant = out / 'DO-NOT-INSTALL' / baseline.name
mutant.parent.mkdir(parents=True, exist_ok=True)
removed = 'immersive_aircraft/client/ClientEvents.class'
with zipfile.ZipFile(baseline) as src, zipfile.ZipFile(mutant, 'w') as dst:
    assert removed in src.namelist()
    for info in src.infolist():
        if info.filename != removed:
            dst.writestr(info, src.read(info.filename))
with zipfile.ZipFile(baseline) as src, zipfile.ZipFile(mutant) as dst:
    assert set(src.namelist()) - set(dst.namelist()) == {removed}
    assert all(src.read(name) == dst.read(name) for name in dst.namelist())
digest = lambda path: hashlib.sha256(path.read_bytes()).hexdigest()
original_sha = digest(baseline)
record = dict(baseline_sha256=original_sha, mutant_sha256=digest(mutant), removed=removed,
              purpose='Does the unchanged backend suite reject missing client input/event code?',
              graphical_client_started=False, client_failure='Static: ClientProxy.preInit constructs the removed class')
installed = runtime / 'mods' / baseline.name
backup = out / 'runtime-before.jar'
shutil.copy2(installed, backup)
try:
    with (out / 'supervisor.log').open('w') as log:
        result = subprocess.run([sys.executable, str(root / 'tools/verify-server.py'),
            '--java', a.java, '--runtime', str(runtime), '--artifact', str(mutant),
            '--reports', str(out / 'missing-client')], cwd=root, stdout=log, stderr=subprocess.STDOUT)
    report = json.loads((out / 'missing-client/server-checks.json').read_text())
    record.update(backend_exit_code=result.returncode,
        backend_passed=report.get('passed'), backend_assertions=len(report.get('checks', [])),
        server_stopped=report.get('server_stopped'),
        mutant_survived=bool(report.get('passed') and report.get('tested_jar_sha256') == digest(mutant)))
finally:
    shutil.copy2(backup, installed)
    record['runtime_restored'] = digest(installed) == digest(backup)
    record['baseline_unchanged'] = digest(baseline) == original_sha
    (out / 'mutation-result.json').write_text(json.dumps(record, indent=2) + '\n')
print(json.dumps(record, indent=2))
