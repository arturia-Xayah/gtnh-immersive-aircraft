#!/usr/bin/env python3
"""Execute the independent test mod in the prepared, serial GTNH backend only."""
import argparse
import datetime
import fcntl
import hashlib
import json
import pathlib
import shutil
import socket
import subprocess
import time


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    root = pathlib.Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser()
    parser.add_argument('--java', required=True)
    parser.add_argument('--runtime', type=pathlib.Path, required=True)
    parser.add_argument('--artifact', type=pathlib.Path, default=root / 'build/libs/immersive-aircraft-gtnh-0.1.3-dev.jar')
    parser.add_argument('--test-mod', type=pathlib.Path, default=root / 'build/independent-tests/ia-independent-backend-tests-1.jar')
    parser.add_argument('--reports', type=pathlib.Path, required=True)
    parser.add_argument('--model', default='all')
    parser.add_argument('--timeout', type=int, default=1800)
    args = parser.parse_args()
    runtime = args.runtime.resolve()
    assert runtime.name == 'immersive-aircraft-2.9.1'
    assert 'server-port=25581' in (runtime / 'server.properties').read_text()
    assert 'eula=true' in (runtime / 'eula.txt').read_text()
    if not args.model.replace('_', '').isalnum():
        raise SystemExit('Invalid model')
    reports = args.reports.resolve()
    reports.mkdir(parents=True, exist_ok=True)
    # Never overwrite a completed evidence run.
    if (reports / 'supervisor.json').exists():
        raise SystemExit('Choose a fresh reports directory')
    lock = (runtime / '.independent-test.lock').open('w')
    fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    with socket.socket() as probe:
        if probe.connect_ex(('127.0.0.1', 25581)) == 0:
            raise SystemExit('Isolated server port is already in use; no second backend started')
    artifact = args.artifact.resolve()
    testmod = args.test_mod.resolve()
    result_dir = runtime / 'ia-independent-results'
    previous_results = set(result_dir.glob('*.json'))
    log = reports / 'server-console.log'
    production_dest = runtime / 'mods' / 'immersive-aircraft-gtnh-0.1.2-dev.jar'
    test_dest = runtime / 'mods' / testmod.name
    originals = {path: path.read_bytes() if path.exists() else None for path in (production_dest, test_dest)}
    report = dict(status='starting', started_at=datetime.datetime.now(datetime.timezone.utc).isoformat(),
                  tested_jar_sha256=sha(artifact), test_mod_sha256=sha(testmod), active_processor_count=2,
                  command='ia_independent run ' + args.model, graphical_client=False, server_stopped=True)
    proc = None
    requested = False
    raw = None
    try:
        shutil.copy2(artifact, production_dest)
        shutil.copy2(testmod, test_dest)
        cmd = ['taskpolicy', '-b', 'nice', '-n', '10', args.java, '-XX:ActiveProcessorCount=2', '-Xms2G', '-Xmx6G',
               '-Dia.independent.adapter=ia.binding.GtnhPortAdapter', '-Dfml.readTimeout=180',
               '-Duser.language=en', '-Djline.terminal=jline.UnsupportedTerminal',
               '@java9args.txt', '-jar', 'lwjgl3ify-forgePatches.jar', 'nogui']
        with log.open('w') as output:
            proc = subprocess.Popen(cmd, cwd=runtime, stdin=subprocess.PIPE, stdout=output, stderr=subprocess.STDOUT, text=True)
            report.update(pid=proc.pid, server_stopped=False)
            print('Dedicated test server PID', proc.pid, flush=True)
            start = time.monotonic()
            while proc.poll() is None and time.monotonic() - start < args.timeout:
                console = log.read_text(errors='replace')
                if not requested and 'Done (' in console:
                    proc.stdin.write(report['command'] + '\n')
                    proc.stdin.flush()
                    requested = True
                    print('Server ready; independent natural-tick tests requested', flush=True)
                if requested and 'Independent tests: ' in console:
                    report.update(status='failed', failure='Independent command rejected; inspect console')
                    break
                new_results = set(result_dir.glob('*.json')) - previous_results
                if requested and new_results:
                    if len(new_results) != 1:
                        raise RuntimeError('Multiple new independent sessions; refusing to mix evidence')
                    result = next(iter(new_results))
                    try:
                        candidate = json.loads(result.read_text())
                    except json.JSONDecodeError:
                        time.sleep(1)
                        continue
                    if candidate.get('running', True):
                        time.sleep(1)
                        continue
                    raw = candidate
                    shutil.copy2(result, reports / 'results.json')
                    report['status'] = 'completed'
                    print('Independent report received', flush=True)
                    break
                time.sleep(1)
            if raw is None:
                report['status'] = 'failed'
                report.setdefault('failure', 'No complete independent test report; inspect server-console.log')
    finally:
        if proc is not None:
            if proc.poll() is None:
                try:
                    proc.stdin.write('stop\n')
                    proc.stdin.flush()
                except (BrokenPipeError, OSError):
                    pass
                try:
                    proc.wait(timeout=45)
                except subprocess.TimeoutExpired:
                    proc.terminate()
                    try:
                        proc.wait(timeout=15)
                    except subprocess.TimeoutExpired:
                        proc.kill()
                        proc.wait()
            report.update(server_exit_code=proc.returncode, server_stopped=True)
            print('Server stopped, exit code', proc.returncode, flush=True)
        for path, content in originals.items():
            if content is None:
                path.unlink(missing_ok=True)
            else:
                path.write_bytes(content)
        report['runtime_mods_restored'] = all((path.read_bytes() == content) if content is not None else not path.exists()
                                            for path, content in originals.items())
        if raw is not None:
            report['suite_state'] = raw.get('state')
            report['case_counts'] = raw.get('counts', {})
            report['elapsed_natural_server_ticks'] = raw.get('elapsed_natural_server_ticks')
            report['completed_without_failures'] = (raw.get('state') == 'complete'
                and raw.get('counts', {}).get('PASS', 0) > 0
                and not any(raw.get('counts', {}).get(k, 0) for k in ('FAIL', 'ERROR', 'CANCELLED', 'NOT_RUN')))
        report['finished_at'] = datetime.datetime.now(datetime.timezone.utc).isoformat()
        (reports / 'supervisor.json').write_text(json.dumps(report, indent=2) + '\n')
        fcntl.flock(lock, fcntl.LOCK_UN)
        lock.close()
    if raw is None or proc.returncode != 0:
        return 1
    # Unsupported cases remain explicit; this only tests completion without failures.
    counts = raw.get('counts', {})
    completed_without_failures = (raw.get('state') == 'complete' and counts.get('PASS', 0) > 0
                                  and not any(counts.get(k, 0) for k in ('FAIL', 'ERROR', 'CANCELLED', 'NOT_RUN')))
    return 0 if completed_without_failures else 1


if __name__ == '__main__':
    raise SystemExit(main())
