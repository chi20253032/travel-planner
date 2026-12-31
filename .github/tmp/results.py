import sys,glob
import xml.etree.ElementTree as T
n=f=0
for p in sorted(glob.glob(sys.argv[1]+'/*.xml')):
    for c in T.parse(p).getroot().iter('testcase'):
        n+=1; print('RTIME',c.get('time'),c.get('classname').split('.')[-1],c.get('name')); x=c.find('failure')
        if x is None: x=c.find('error')
        if x is not None:
            f+=1; print('RFAIL',c.get('classname'),c.get('name')); print('   ','\n    '.join((x.text or '').split('\n')[:6]))
for p in sorted(glob.glob(sys.argv[1]+'/*.xml')):
    for o in T.parse(p).getroot().iter('system-out'):
        for l in (o.text or '').split('\n'):
            if l.startswith(('STILL', 'FAINT')): print(l)
print('RTOTAL',n,'failed',f)
