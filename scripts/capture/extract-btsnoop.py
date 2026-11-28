#!/usr/bin/env python3
"""Extract btsnoop file(s) from a bugreport ZIP without unpacking other content."""
import argparse,zipfile,os
def main():
 p=argparse.ArgumentParser(description=__doc__);p.add_argument('archive');p.add_argument('--output-dir',required=True);a=p.parse_args()
 os.makedirs(a.output_dir,exist_ok=True)
 with zipfile.ZipFile(a.archive) as z:
  names=[n for n in z.namelist() if 'btsnoop' in n.lower() and not n.endswith('/')]
  if not names:p.error('no btsnoop file found in archive')
  for idx,n in enumerate(names):
   base=os.path.basename(n) or f'btsnoop-{idx}.log'; dst=os.path.join(a.output_dir,base)
   if os.path.exists(dst):p.error(f'refusing to overwrite {dst}')
   with z.open(n) as src,open(dst,'xb') as out:out.write(src.read())
   print(dst)
if __name__=='__main__':main()
