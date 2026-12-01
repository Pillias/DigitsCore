# 4배 아이콘(<이름>_4x.png)에서 게이지 머리 그림을 자릅니다. gauge_heads.py와 같은 기하를 4배로.
# 사용: python gauge_heads_hires.py <out_dir>  → res/drawable-nodpi/gauge_head_*.png, 출력된 left/top을 SalamanderGauge.SPECS에
import numpy as np, sys
from PIL import Image
from scipy import ndimage
K=4
V={'stable':('ic_launcher_foreground_green',217.1,219.2,190),'fair':('ic_launcher_foreground',217.1,217.9,150),
   'caution':('ic_launcher_foreground_orange',215.9,217.2,76),'rest':('ic_launcher_foreground_red',215.0,218.4,24)}
R=85.5*K; HB=14.5*K; BACK=38; FEATHER=10
out_dir=sys.argv[1]
for t,(n,cx,cy,m) in V.items():
    cx*=K; cy*=K
    im=np.array(Image.open(n+'_4x.png').convert('RGBA')).astype(float)
    H,W=im.shape[:2]; yy,xx=np.mgrid[0:H,0:W]
    ang=np.degrees(np.arctan2(yy-cy,xx-cx)); rel=(ang-m+540)%360-180
    rad=np.hypot(xx-cx,yy-cy)
    w=np.clip((rel+BACK)/FEATHER,0,1); w[rel>40]=0
    outside=(np.abs(rad-R)>HB+3.5*K)&(im[...,3]>200)&(rel>-BACK-28)&(rel<=-BACK+FEATHER)
    w[outside]=np.maximum(w[outside],1.0)
    r_,g_,b_=im[...,0],im[...,1],im[...,2]
    redring=(r_>g_+70)&(rel>8)&(np.abs(rad-R)<HB+3*K)
    w[redring]=0
    w[(rad<30*K)|(rad>150*K)]=0
    stem=(np.abs(xx-cx)<20*K)&(yy<cy-30*K); w[stem]=0
    out=im.copy(); out[...,3]=im[...,3]*w
    a=out.astype(np.uint8)
    # 링 가장자리를 따라 붙는 가는 띠를 없앤 뒤 가장 큰 덩어리만 남김
    opened=ndimage.binary_opening(a[...,3]>25, iterations=3*K)
    lab,nn=ndimage.label(opened)
    sizes=ndimage.sum(np.ones_like(lab),lab,range(1,nn+1)); keep=1+int(np.argmax(sizes))
    a[...,3]=(a[...,3]*ndimage.binary_dilation(lab==keep,iterations=2*K)).astype(np.uint8)
    img=Image.fromarray(a); bb=img.getbbox(); img.crop(bb).save(f'{out_dir}/gauge_head_{t}.png')
    print(t,'left/top(1x)',bb[0]/K,bb[1]/K,'size',bb[2]-bb[0],bb[3]-bb[1])
