#!/usr/bin/env python3
"""Create a DO-NOT-INSTALL audit copy with production control receipt disabled.

Replaces only ControlMessage.receive's Code attribute by RETURN. The registered
codec, handler and all other ZIP entries remain byte-identical. No source edits.
"""
import argparse
import hashlib
import json
import pathlib
import struct
import zipfile


def disable_receive(data):
    def u2(at): return struct.unpack_from('>H', data, at)[0]
    def u4(at): return struct.unpack_from('>I', data, at)[0]
    assert data[:4] == b'\xca\xfe\xba\xbe'
    strings = {}
    at, i = 10, 1
    while i < u2(8):
        tag = data[at]
        at += 1
        if tag == 1:
            size = u2(at)
            strings[i] = data[at+2:at+2+size].decode('utf-8')
            at += 2 + size
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18): at += 4
        elif tag in (5, 6): at += 8; i += 1
        elif tag in (7, 8, 16, 19, 20): at += 2
        elif tag == 15: at += 3
        else: raise ValueError('Unknown constant tag ' + str(tag))
        i += 1
    at += 6  # access, this, super
    at += 2 + 2 * u2(at)
    fields = u2(at)
    at += 2
    for _ in range(fields):
        attrs = u2(at+6)
        at += 8
        for _ in range(attrs): at += 6 + u4(at+2)
    methods = u2(at)
    at += 2
    replacements = []
    for _ in range(methods):
        name = strings[u2(at+2)]
        descriptor = strings[u2(at+4)]
        attrs = u2(at+6)
        at += 8
        for _ in range(attrs):
            size = u4(at+2)
            if name == 'receive' and descriptor.endswith('EntityPlayer;)V') and strings[u2(at)] == 'Code':
                # max_stack=0, max_locals=2, one RETURN, no handlers/attributes
                code = struct.pack('>HHI', 0, 2, 1) + b'\xb1' + struct.pack('>HH', 0, 0)
                replacements.append((at, at+6+size, data[at:at+2] + struct.pack('>I', len(code)) + code))
            at += 6 + size
    if len(replacements) != 1:
        raise ValueError('Expected exactly one receive method, got ' + str(len(replacements)))
    start, end, value = replacements[0]
    return data[:start] + value + data[end:]


def main():
    p = argparse.ArgumentParser()
    p.add_argument('source', type=pathlib.Path)
    p.add_argument('output', type=pathlib.Path)
    a = p.parse_args()
    if 'DO-NOT-INSTALL' not in a.output.parts or a.output.exists():
        raise SystemExit('Use a new path inside DO-NOT-INSTALL')
    a.output.parent.mkdir(parents=True, exist_ok=True)
    target = 'immersive_aircraft/network/c2s/ControlMessage.class'
    original_sha = hashlib.sha256(a.source.read_bytes()).hexdigest()
    with zipfile.ZipFile(a.source) as src, zipfile.ZipFile(a.output, 'w') as dst:
        for entry in src.infolist():
            content = src.read(entry.filename)
            dst.writestr(entry, disable_receive(content) if entry.filename == target else content)
    with zipfile.ZipFile(a.source) as src, zipfile.ZipFile(a.output) as dst:
        changed = [n for n in src.namelist() if src.read(n) != dst.read(n)]
        assert changed == [target]
    assert hashlib.sha256(a.source.read_bytes()).hexdigest() == original_sha
    record = dict(mutation='ControlMessage.receive immediately returns; controls discarded',
                  source_sha256=original_sha, mutant_sha256=hashlib.sha256(a.output.read_bytes()).hexdigest(),
                  changed_zip_entries=changed, player_artifact_unchanged=True)
    a.output.with_suffix('.json').write_text(json.dumps(record, indent=2) + '\n')
    print(json.dumps(record, indent=2))


if __name__ == '__main__': main()
