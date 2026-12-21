#!/usr/bin/env python3
"""Bind build, bytecode, resource and dedicated-server evidence to one local jar."""
import argparse
import datetime
import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET
import zipfile

p = argparse.ArgumentParser()
p.add_argument('--build-log', required=True)
p.add_argument('--artifact', default='build/libs/immersive-aircraft-gtnh-0.1.3-dev.jar')
p.add_argument('--independent-report', help='Directory containing results.json and supervisor.json')
a = p.parse_args()
root = Path(__file__).resolve().parents[1]
reports = root / 'verification'
jar = root / a.artifact
sha = hashlib.sha256(jar.read_bytes()).hexdigest()
build_passed = 'BUILD SUCCESSFUL' in (reports / a.build_log).read_text()
tests = []
for file in sorted((root / 'build/test-results/test').glob('TEST-*.xml')):
    suite = ET.parse(file).getroot()
    tests.append({key: suite.get(key) for key in ('name', 'tests', 'failures', 'errors', 'skipped')})
with zipfile.ZipFile(jar) as z:
    classes = [name for name in z.namelist() if name.endswith('.class')]
    versions = sorted({int.from_bytes(z.read(name)[6:8], 'big') for name in classes})
    required = {name: name in z.namelist() for name in (
        'META-INF/LICENSE', 'META-INF/NOTICE', 'mixins.immersive_aircraft.json',
        'mixins.immersive_aircraft.refmap.json')}
artifact = dict(artifact=str(jar.relative_to(root)), sha256=sha, classes=len(classes),
                class_major_versions=versions, java8_bytecode=versions == [52],
                required_entries=required, offline_tests=tests)
(reports / 'artifact.json').write_text(json.dumps(artifact, indent=2) + '\n')
server_report_name = 'server-checks.json'
unsupported_server = unsupported_client = 0
if a.independent_report:
    run = reports / a.independent_report
    raw = json.loads((run / 'results.json').read_text())
    server = json.loads((run / 'supervisor.json').read_text())
    cases = raw.get('results', [])
    unsupported_server = sum(c.get('status') == 'UNSUPPORTED' and c.get('scope') != 'UNSUPPORTED_CLIENT' for c in cases)
    unsupported_client = sum(c.get('status') == 'UNSUPPORTED' and c.get('scope') == 'UNSUPPORTED_CLIENT' for c in cases)
    server['checks'] = [c['id'] for c in cases if c.get('status') == 'PASS']
    server['passed'] = bool(raw.get('state') == 'complete' and server['checks'] and not unsupported_server
        and all(c.get('status') in ('PASS', 'UNSUPPORTED') for c in cases))
    server_report_name = str((run / 'results.json').relative_to(reports))
else:
    server = json.loads((reports / server_report_name).read_text())
resources = json.loads((reports / 'resource-audit.json').read_text())
paths = json.loads((reports / 'runtime-assets.json').read_text())
bound = server.get('tested_jar_sha256') == sha
sources = list((root / 'src').rglob('*')) + [root / 'NOTICE', root / 'LICENSE']
fresh = all(f.stat().st_mtime <= jar.stat().st_mtime for f in sources if f.is_file())
passed = sum(int(t['tests']) for t in tests)
failed = sum(int(t['failures']) + int(t['errors']) + int(t['skipped']) for t in tests)
previous_status = json.loads((reports / 'status.json').read_text()) if (reports / 'status.json').exists() else {}
status = dict(date=datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).date().isoformat(),
    updated_at_utc=datetime.datetime.now(datetime.timezone.utc).isoformat(),
    stage=previous_status.get('stage', 'client-blocker-awaiting-retest'), target='GTNH 2.9.1 / Minecraft 1.7.10',
    full_build='passed' if build_passed else 'failed', build_log=a.build_log,
    artifact=artifact['artifact'], artifact_sha256=sha, java8_bytecode=versions == [52],
    offline_tests=dict(passed=passed - failed, failed_or_skipped=failed),
    dedicated_server=dict(passed=bool(server.get('passed') and bound),
        checks=len(server.get('checks', [])), report=server_report_name, artifact_matches=bound,
        unsupported_server=unsupported_server, unsupported_client=unsupported_client,
        server_stopped=server.get('server_stopped'), exit_code=server.get('server_exit_code'),
        fake_players_only=True, network_clients_tested=False, port=25581, active_processors=2),
    current_source_built=fresh and build_passed,
    current_source_server_verified=bool(fresh and build_passed and bound and server.get('passed')),
    runtime_resource_references=paths['checked_references'],
    official_resource_comparison=resources['official']['counts'],
    legacy_resource_comparison=resources['legacy']['counts'],
    client_started=False, visual_validated=False, parity_complete=False,
    published=False, pushed=False, parity_tracker='../docs/development/PARITY.md',
    client_feedback=previous_status.get('client_feedback', {}))
for key in ('test_quality_audit', 'independent_tests', 'client_acceptance', 'aircraft_control_matrix', 'seat_change'):
    if key in previous_status:
        status[key] = previous_status[key]
(reports / 'status.json').write_text(json.dumps(status, indent=2) + '\n')
print(json.dumps(status, indent=2))
if not (build_passed and fresh and tests and not failed and versions == [52] and all(required.values())):
    raise SystemExit('Build/artifact validation incomplete')
if not (server.get('passed') and bound and server.get('server_stopped') and server.get('server_exit_code') == 0):
    raise SystemExit('Dedicated-server evidence incomplete or does not match this artifact')
