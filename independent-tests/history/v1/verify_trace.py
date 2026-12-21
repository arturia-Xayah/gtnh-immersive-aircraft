#!/usr/bin/env python3
"""Validate recorded external observations against fixed cases (Python stdlib only).
Not a driver, flight simulator, or assertion that any Minecraft run has passed.
"""
import argparse
import hashlib
import json
import math
from pathlib import Path

class InvalidTrace(ValueError):
    pass

def strict_load(path):
    def bad(value):
        raise InvalidTrace('non-finite JSON number: '+value)
    return json.loads(Path(path).read_text(), parse_constant=bad)

def digest(case):
    return hashlib.sha256(json.dumps(case, ensure_ascii=False, sort_keys=True, separators=(',',':')).encode()).hexdigest()

def finite_tree(value):
    if isinstance(value,float) and not math.isfinite(value):
        raise InvalidTrace('non-finite observation')
    if isinstance(value,dict):
        for v in value.values():finite_tree(v)
    if isinstance(value,list):
        for v in value:finite_tree(v)

def lookup(sample,path,roots):
    bits=path.split('.')
    if bits[0] not in roots:
        raise InvalidTrace('unsupported observation root: '+bits[0])
    value=sample
    try:
        for bit in bits:
            value=value[int(bit)] if isinstance(value,list) else value[bit]
    except (KeyError,IndexError,ValueError,TypeError) as exc:
        raise InvalidTrace('missing observation '+path) from exc
    return value

def number(value):
    if isinstance(value,bool) or not isinstance(value,(int,float)) or not math.isfinite(value):
        raise InvalidTrace('expected finite numeric value')
    return value

def expression(expr,runs,roots):
    if not isinstance(expr,dict):return expr
    if set(expr)=={'at'}:
        run,t,path=expr['at']
        if run not in runs or t not in runs[run]:raise InvalidTrace('missing run/tick')
        return lookup(runs[run][t],path,roots)
    if set(expr)=={'sub'}:
        a,b=expr['sub'];return number(expression(a,runs,roots))-number(expression(b,runs,roots))
    # Dictionary values (inventory stacks, rider maps) are literal expected values.
    return expr

def validate(case,trace,roots):
    finite_tree(trace)
    if trace.get('schema')!=1:raise InvalidTrace('wrong trace schema')
    if trace.get('case_id')!=case['id'] or trace.get('model')!=case['model']:raise InvalidTrace('wrong case/model')
    if trace.get('case_sha256')!=digest(case):raise InvalidTrace('case hash mismatch; expectations must be frozen first')
    if trace.get('evidence') not in ('synthetic','game'):raise InvalidTrace('evidence must be synthetic or game')
    if trace.get('evidence')=='game':
        provenance=trace.get('provenance',{})
        for field in ('driver_version','build_sha256','capture_id','runtime_manifest_sha256'):
            if not isinstance(provenance.get(field),str) or not provenance[field]:raise InvalidTrace('missing game provenance '+field)
    actual=trace.get('runs',{})
    if set(actual)!=set(case['runs']):raise InvalidTrace('run names differ')
    indexed={}
    for name,expected in case['runs'].items():
        run=actual[name]
        if run.get('fixture')!=expected['fixture']:raise InvalidTrace('fixture mismatch: '+name)
        if run.get('actions')!=expected['actions']:raise InvalidTrace('action timeline mismatch: '+name)
        if trace['evidence']=='game':
            captures=run.get('captures',[])
            for boundary in case['capture_requirements']:
                if not any(c.get('boundary')==boundary and c.get('artifact') and c.get('instrumentation') for c in captures):
                    raise InvalidTrace('missing capture boundary '+boundary)
            events=run.get('boundary_events',[])
            for action_index,action in enumerate(expected['actions']):
                if not any(e.get('action_index')==action_index and type(e.get('tick')) is int
                           and action['tick']<=e['tick']<=expected['duration']
                           and e.get('phase') in ('input','event','network','container','window','driver_seam')
                           and e.get('side') in ('client','server') and e.get('thread')
                           and e.get('artifact') for e in events):
                    raise InvalidTrace('missing captured action boundary '+str(action_index))
        samples=run.get('samples',[])
        ticks=[s.get('tick') for s in samples]
        if any(type(t) is not int for t in ticks) or ticks!=list(range(expected['duration']+1)):
            raise InvalidTrace('need exactly one ordered sample per tick: '+name)
        indexed[name]={s['tick']:s for s in samples}
        # Check externally observable setup; all other fixture fields are driver attestations.
        initial=indexed[name][0]
        for field in ('position','velocity','yaw','pitch','health','riders'):
            if field not in expected['fixture']:continue
            if lookup(initial,field,roots)!=expected['fixture'][field]:raise InvalidTrace('initial '+field+' mismatch')
        # Physical response cannot be certified by recorded input axes or a precomputed pass boolean.
        if case['category']=='control':
            for sample in samples:
                for field in ('position','velocity'):
                    values=lookup(sample,field,roots)
                    if not isinstance(values,list) or len(values)!=3:raise InvalidTrace('expected physical vector')
                    for v in values:number(v)
                number(lookup(sample,'yaw',roots));number(lookup(sample,'pitch',roots))
    failures=[]
    physical_assertions=0
    for i,check in enumerate(case['assertions']):
        encoded=json.dumps([check['left'],check['right']])
        if any('"'+name in encoded for name in ('position','velocity','yaw','pitch','roll')):physical_assertions+=1
        left=expression(check['left'],indexed,roots);right=expression(check['right'],indexed,roots)
        op=check['op']
        if op=='eq':passed=type(left)==type(right) and left==right
        elif op=='near':passed=abs(number(left)-number(right))<=check.get('tolerance',1e-6)
        elif op=='gt':passed=number(left)-number(right)>check.get('tolerance',1e-6)
        else:raise InvalidTrace('unknown assertion '+str(op))
        if not passed:failures.append({'index':i,'why':check['why'],'left':left,'right':right,'op':op})
    if not case['assertions']:raise InvalidTrace('empty contract')
    if case['category']=='control' and not physical_assertions:raise InvalidTrace('control case needs physical assertion')
    return {'case_id':case['id'],'model':case['model'],'passed':not failures,'evidence':trace['evidence'],'scope':'synthetic validator self-test only' if trace['evidence']=='synthetic' else 'external trace assertions only; provenance and fixture attestations require audit','failures':failures}

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('trace',type=Path,nargs='?')
    parser.add_argument('--cases',type=Path,default=Path(__file__).with_name('cases.json'))
    parser.add_argument('--list',action='store_true')
    parser.add_argument('--case-hash',metavar='CASE_ID')
    args=parser.parse_args();spec=strict_load(args.cases)
    if args.list:
        print('\n'.join(c['id'] for c in spec['cases']));return 0
    if args.case_hash:
        found=next((c for c in spec['cases'] if c['id']==args.case_hash),None)
        if found is None:raise InvalidTrace('unknown case')
        print(digest(found));return 0
    if args.trace is None:parser.error('trace is required without --list/--case-hash')
    trace=strict_load(args.trace)
    case=next((c for c in spec['cases'] if c['id']==trace.get('case_id')),None)
    if case is None:raise InvalidTrace('unknown case')
    report=validate(case,trace,set(spec['observation_roots']))
    print(json.dumps(report,ensure_ascii=False,indent=2));return 0 if report['passed'] else 1
if __name__=='__main__':
    try:raise SystemExit(main())
    except (InvalidTrace,KeyError,TypeError,ValueError,OSError) as exc:
        print(json.dumps({'passed':False,'invalid_trace':str(exc)},ensure_ascii=False));raise SystemExit(2)
