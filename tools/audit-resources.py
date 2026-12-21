#!/usr/bin/env python3
"""Compare pinned source assets to runtime assets without modifying either snapshot."""
import pathlib,hashlib,json
root=pathlib.Path(__file__).resolve().parents[1]
report={}
for kind,source in [('official','upstream/official/common/src/main/resources/assets/immersive_aircraft'),('legacy','upstream/legacy/src/main/resources/assets/immersive_aircraft')]:
 rows=[]
 for p in sorted((root/source).rglob('*')):
  if not p.is_file() or p.suffix not in ['.png','.ogg','.obj','.bbmodel']:continue
  rel=p.relative_to(root/source);dest=root/'src/main/resources/assets/immersive_aircraft'/str(rel).replace('textures/item/','textures/items/')
  rows.append({'source':str(p.relative_to(root)),'source_sha256':hashlib.sha256(p.read_bytes()).hexdigest(),'runtime':str(dest.relative_to(root)), 'status':'missing' if not dest.exists() else 'identical' if p.read_bytes()==dest.read_bytes() else 'different'})
 report[kind]={'counts':{state:sum(row['status']==state for row in rows) for state in ['identical','different','missing']},'assets':rows}
(root/'verification/resource-audit.json').write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps({kind:data['counts'] for kind,data in report.items()},indent=2))
