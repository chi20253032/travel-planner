import sys,glob,base64,subprocess,os
for p in sorted(glob.glob(sys.argv[1]+'/ui-*/*.png',recursive=True)):
    o='/tmp/s.jpg'; subprocess.run(['convert',p,'-resize','540x>' if 'tab' in p else '900x>','-quality','70',o])
    b=base64.b64encode(open(o,'rb').read()).decode()
    print('SHOT',os.path.basename(p),len(b))
    for i in range(0,len(b),4000): print('SHOTB',b[i:i+4000])
