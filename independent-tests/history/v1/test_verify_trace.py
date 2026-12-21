"""All samples here are synthetic. A green result is NOT a passed game test."""
import copy
import json
import math
import os
import subprocess
import sys
import tempfile
from pathlib import Path
import unittest
from verify_trace import InvalidTrace,digest,strict_load,validate

OUT=Path(__file__).resolve().parent
DEFAULT_INPUT=OUT.parent/'.inputs' if (OUT.parent/'.inputs/official').is_dir() else OUT.parent
INPUT_ROOT=Path(os.environ.get('IA_CONTRACT_INPUT_ROOT',str(DEFAULT_INPUT)))
SPEC=json.loads(Path(__file__).with_name('cases.json').read_text())
ROOTS=set(SPEC['observation_roots'])
CASE=next(c for c in SPEC['cases'] if c['id']=='biplane.control_left')
def synthetic():
    runs={}
    for name,r in CASE['runs'].items():
        samples=[]
        for t in range(r['duration']+1):
            s={'tick':t,'position':[0,256,t*0.01], 'velocity':[0,0,0.01], 'yaw':-t if name=='test' else 0,'pitch':0,'health':1.0,'riders':{'p1':0}}
            if t==0:s['position']=[0,256,0];s['velocity']=[0,0,0]
            samples.append(s)
        runs[name]={'fixture':copy.deepcopy(r['fixture']),'actions':copy.deepcopy(r['actions']),'samples':samples}
    return {'schema':1,'case_id':CASE['id'],'model':CASE['model'],'case_sha256':digest(CASE),'evidence':'synthetic','runs':runs}
class ValidatorTests(unittest.TestCase):
    def test_accepts_physical_left_turn(self):
        r=validate(CASE,synthetic(),ROOTS);self.assertTrue(r['passed']);self.assertEqual(r['evidence'],'synthetic')
    def test_rejects_wrong_direction(self):
        t=synthetic();t['runs']['test']['samples'][10]['yaw']=10
        self.assertFalse(validate(CASE,t,ROOTS)['passed'])
    def test_rejects_no_motion_despite_axis_echo(self):
        t=synthetic()
        for s in t['runs']['test']['samples']:s['yaw']=0;s['axes']=[1,0,0]
        self.assertFalse(validate(CASE,t,ROOTS)['passed'])
    def test_requires_physical_vectors(self):
        t=synthetic();del t['runs']['test']['samples'][5]['position']
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_rejects_case_change(self):
        t=synthetic();t['case_sha256']='0'*64
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_rejects_missing_ticks(self):
        t=synthetic();t['runs']['test']['samples'].pop(5)
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_rejects_duplicate_ticks(self):
        t=synthetic();t['runs']['test']['samples'][5]['tick']=4
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_rejects_wrong_initial_state(self):
        t=synthetic();t['runs']['test']['samples'][0]['position']=[1,256,0]
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_rejects_wrong_action(self):
        t=synthetic();t['runs']['test']['actions'][0]['keys']=['right']
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_rejects_wrong_model(self):
        t=synthetic();t['model']='warship'
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_rejects_missing_baseline(self):
        t=synthetic();del t['runs']['baseline']
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_rejects_nan(self):
        t=synthetic();t['runs']['test']['samples'][10]['yaw']=math.nan
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_game_requires_provenance(self):
        t=synthetic();t['evidence']='game'
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_input_axis_root_cannot_be_used(self):
        c=copy.deepcopy(CASE);c['assertions'][0]['left']={'at':['test',10,'axes.0']}
        t=synthetic();t['case_sha256']=digest(c)
        with self.assertRaises(InvalidTrace):validate(c,t,ROOTS)
    def test_literal_rider_dictionary(self):
        c=copy.deepcopy(CASE);c['category']='mount';c['assertions']=[{'op':'eq','left':{'at':['test',2,'riders']},'right':{'p1':0},'why':'seat'}]
        t=synthetic();t['case_sha256']=digest(c)
        self.assertTrue(validate(c,t,ROOTS)['passed'])
        t['runs']['test']['samples'][2]['riders']={}
        self.assertFalse(validate(c,t,ROOTS)['passed'])
    def test_wrong_schema(self):
        t=synthetic();t['schema']=2
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_missing_asserted_observation(self):
        t=synthetic();del t['runs']['test']['samples'][10]['yaw']
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_game_needs_capture_boundaries(self):
        t=synthetic();t['evidence']='game';t['provenance']={k:'test-placeholder' for k in ('driver_version','build_sha256','capture_id','runtime_manifest_sha256')}
        with self.assertRaises(InvalidTrace):validate(CASE,t,ROOTS)
    def test_cli_unknown_case_and_schema(self):
        with tempfile.TemporaryDirectory(dir=OUT) as directory:
            path=Path(directory)/'trace.json'
            for field,value in [('case_id','unknown.case'),('schema',99)]:
                t=synthetic();t[field]=value;path.write_text(json.dumps(t))
                result=subprocess.run([sys.executable,str(OUT/'verify_trace.py'),str(path)],capture_output=True,text=True,cwd=OUT)
                self.assertEqual(result.returncode,2,result.stdout)
                self.assertFalse(json.loads(result.stdout)['passed'])
    def test_spec_citations_and_coverage(self):
        self.assertEqual(len(SPEC['models']),7)
        ids=[c['id'] for c in SPEC['cases']];self.assertEqual(len(ids),len(set(ids)))
        for c in SPEC['cases']:
            self.assertTrue(c['assertions']);self.assertTrue(c['sources'])
            for source in c['sources']:
                p=INPUT_ROOT/source['file']
                lines=p.read_text().splitlines();a,z=source['lines'];self.assertTrue(1<=a<=z<=len(lines),source)
            for check in c['assertions']:
                self.assertIn(check['op'],('eq','near','gt'))
            if c['category']=='control':
                self.assertTrue(any(any(root in json.dumps(a) for root in ('yaw','pitch','position','velocity','roll')) for a in c['assertions']))
        for m in SPEC['models']:
            cats={c['category'] for c in SPEC['cases'] if c['model']==m}
            self.assertTrue({'control','mount','dismount','inventory','gui','permission','lifecycle','boundary'}<=cats)
if __name__=='__main__':
    unittest.main(verbosity=2)
