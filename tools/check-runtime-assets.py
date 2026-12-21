#!/usr/bin/env python3
"""Check literal runtime resource references and registered item icons without a client."""
import pathlib,re,json,struct
root=pathlib.Path(__file__).resolve().parents[1]
assets=root/'src/main/resources/assets/immersive_aircraft'
missing=[];checked=set()
for p in (root/'src/main/java').rglob('*.java'):
 for ref in re.findall(r'Main\.locate\("([^"]+\.(?:png|obj|bbmodel))"\)',p.read_text()):
  checked.add(ref)
  if not (assets/ref).is_file():missing.append({'source':str(p.relative_to(root)),'resource':ref})
for name in re.findall(r'= register\(\s*"([a-z_]+)"', (root/'src/main/java/immersive_aircraft/Items.java').read_text()):
 ref='textures/items/'+name+'.png';checked.add(ref)
 if not (assets/ref).is_file():missing.append({'item':name,'resource':ref})
for model in sorted((assets/'objects').glob('*.bbmodel')):
 checked.add(str(model.relative_to(assets)))
 for texture in json.loads(model.read_text()).get('textures',[]):
  name=texture['name']
  if ':' in name:
   namespace,name=name.split(':',1)
   if namespace!='immersive_aircraft':continue
   ref=name
  else:ref='textures/entity/'+name
  checked.add(ref)
  if not (assets/ref).is_file():missing.append({'model':model.name,'resource':ref})
sounds=json.loads((assets/'sounds.json').read_text())
for event,data in sounds.items():
 for sound in data.get('sounds',[]):
  name=sound if isinstance(sound,str) else sound['name']
  if ':' in name:
   namespace,name=name.split(':',1)
   if namespace!='immersive_aircraft':continue
  ref='sounds/'+name+'.ogg';checked.add(ref)
  if not (assets/ref).is_file():missing.append({'sound':event,'resource':ref})
report={'passed':not missing,'checked_references':len(checked),'missing':missing,'scope':'Literal runtime paths, all registered item icons, BBModel textures and sounds.json entries; not visual validation'}
(root/'verification/runtime-assets.json').write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps(report,indent=2))
raise SystemExit(bool(missing))
