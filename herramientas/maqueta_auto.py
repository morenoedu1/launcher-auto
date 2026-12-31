"""Las versiones dibujadas del auto, sobre el recorte de foto_auto.py. La que se usa es la 2, la maqueta."""
exec(open('foto_auto.py').read())
foto=base[...,:3].copy(); alfa=base[...,3:4].copy()
YY=np.arange(al,dtype=np.float32)[:,None]; XX=np.arange(an,dtype=np.float32)[None,:]
def gr(im,m,y0,c0,y1,c1):
    t=np.clip((YY-y0)/(y1-y0),0,1)[...,None]; c=np.float32(c0)*(1-t)+np.float32(c1)*t
    return im*(1-m)+c*m
def linea(im,ps,c,g,a=1,suave=1.5):
    m=np.zeros((al,an),np.uint8);cv2.polylines(m,[np.round(np.float32(ps)*16).astype(np.int32)],False,255,g,cv2.LINE_AA,4)
    m=cv2.GaussianBlur(m.astype(np.float32)/255,(0,0),suave)[...,None]*a
    return im*(1-m)+np.float32(c)*m
techo=pol([(398,553),(600,540),(800,542),(1000,556),(1096,570),(1114,645),(720,634),(356,634)])
riel=[[(396,553),(356,636)],[(1096,568),(1116,650)]]
aler=pol([(354,640),(720,638),(1120,654),(1125,696),(960,686),(720,680),(500,680),(355,694)])
porton=[(192,928),(250,960),(400,980),(700,993),(900,995),(1100,989),(1230,972),(1275,950),(1325,992),(1300,1045),(1260,1110),(1200,1190),(1152,1256),(1128,1275),(1080,1284),(740,1282),(450,1268),(345,1262),(310,1246),(294,1233),(250,1180),(200,1100),(150,1000),(135,962)]
difu=[(190,1597),(235,1495),(272,1472),(480,1470),(720,1476),(1130,1487),(1180,1500),(1215,1540),(1248,1616),(1182,1626),(1050,1634),(880,1645),(740,1645),(600,1642),(480,1629),(400,1613),(276,1606)]
bisel=pol([(150,1010),(700,1040),(1310,1030),(1255,1112),(1190,1086),(720,1094),(310,1076),(205,1100)],suave=6)*pol(porton)
def chapa(claro,medio,osc,plano=False):
    im=np.zeros((al,an,3),np.float32)+np.float32(medio)
    u=np.ones((al,an,1),np.float32)
    if plano:
        im=gr(im,techo,540,claro,541,claro);im=gr(im,aler,640,medio,690,medio)
        im=gr(im,pol(porton),0,medio,1,medio);im=gr(im,pol([(135,962),(192,928),(400,980),(700,993),(1100,989),(1275,950),(1325,992),(1255,1112),(1190,1086),(720,1094),(310,1076),(205,1100)]),0,claro,1,claro)
        im=gr(im,pol([(40,1380),(200,1358),(720,1378),(1240,1388),(1400,1380),(1400,1700),(40,1700)]),0,osc,1,osc)
        im=gr(im,pol(difu),0,np.float32(osc)*.62,1,np.float32(osc)*.62);return im
    im=gr(im,u,540,claro,900,medio)
    im=gr(im,pol([(0,900),(1450,900),(1450,1376),(0,1376)],suave=8),1240,medio,1376,claro)
    im=gr(im,pol([(0,1376),(1450,1376),(1450,1700),(0,1700)],suave=5),1376,medio,1560,osc)
    im=gr(im,techo,545,claro,640,medio);im=gr(im,aler,640,claro,690,osc)
    im=gr(im,pol(porton),1080,medio,1285,osc);im=gr(im,bisel,960,claro,1100,medio)
    im=gr(im,pol(difu),1470,np.float32(osc)*.9,1640,np.float32(osc)*.45)
    l=np.clip(np.abs(XX-720)/680,0,1)[...,None]**3*.45  # los costados se van a la sombra
    return im*(1-l)+np.float32(osc)*l
def vestir(im,k,cont,plano):
    neg=[24,20,18]
    v0,v1=([62,50,42],[36,28,24]) if not plano else ([54,43,36],[54,43,36])
    im=gr(im,luneta,690,v1,985,v0)
    if not plano:
        im=gr(im,pol([(330,700),(560,690),(420,972),(230,945),(215,860),(270,765)],suave=3)*luneta*.35,690,[190,170,150],985,[120,104,92])
    im=linea(im,[(730,955),(870,940),(1062,962)],neg,16)
    im=gr(im,gomas,1540,[38,36,35],1695,[22,21,20])
    im=gr(im,escapes,1505,[205,200,196],1605,[150,146,142])
    im=gr(im,pol([(262,1568),(298,1522),(424,1520),(446,1586)],[(988,1597),(1010,1533),(1144,1540),(1174,1588)]),0,neg,1,neg)
    im=im*(1-p)+np.float32([240,240,238])*p;im=im*(1-q)+np.float32([176,82,28])*q
    # faros: rojo, con las tres líneas marcadas y la parte transparente
    im=gr(im,zf,1000,[44,34,178],1240,[30,24,140]) if not plano else gr(im,zf,0,[40,32,176],1,[40,32,176])
    bl=[pol([(82,1105),(100,1120),(145,1214),(110,1202),(90,1180),(80,1140)]),pol([(1373,1120),(1373,1170),(1360,1215),(1330,1238),(1300,1246),(1345,1180)]),pol([(148,1194),(262,1204),(282,1226),(152,1215)]),pol([(1185,1222),(1312,1212),(1300,1238),(1168,1246)])]
    for m in bl: im=gr(im,m,1100,[214,206,204],1250,[188,178,176])
    im=im*(1-tir*.5)+np.float32([110,96,232])*tir*.5
    im=gr(im,t3,650,[60,50,205],688,[34,28,150])
    # insignias
    L=lum(b)[...,0];h=np.clip((L-cv2.GaussianBlur(L,(0,0),22)-.07)*7,0,1)
    z=np.zeros((al,an),np.float32)
    for (a0,a1,b0,b1) in((682,762,1114,1200),(642,806,1206,1234),(1052,1128,1228,1260)): z[b0:b1,a0:a1]=1
    h=(h*z)[...,None];im=im*(1-h)+np.float32([236,232,228])*h
    for s in((153,1374),(477,1401),(720,1408),(965,1413),(1291,1403)): cv2.circle(im,s,9,[float(x)*.6 for x in k],3,cv2.LINE_AA)
    j=[float(x)*.42 for x in k]
    for l in riel: im=linea(im,l,neg,12)
    g=cont
    for l in (porton+[porton[0]],[(645,1284),(665,1306),(780,1312),(900,1306),(925,1286)],difu[1:9]): im=linea(im,l,j,g)
    for l in ([(354,636),(720,636),(1118,650)],): im=linea(im,l,j,max(3,g-2))
    return im
# 1 suavizada
s1=foto.astype(np.float32)
sua=s1.astype(np.uint8)
for i in range(6): sua=cv2.bilateralFilter(sua,15,38,11)
sua=sua.astype(np.float32); plc=vestir(chapa([150,104,72],[92,56,36],[40,24,16]),[92,56,36],5,False)
cz=1-np.clip(faros+escapes+gomas+p,0,1)
o1=sua*(1-cz*.5)+plc*cz*.5
o1=o1*(1-gomas*.55); o1=o1*(1-zf*.55)+plc*zf*.55
# 2 maqueta
o2=vestir(chapa([176,122,82],[104,62,38],[44,26,16]),[104,62,38],5,False)
for ps in ([(420,566),(720,553),(1060,574)],[(190,1362),(720,1382),(1260,1392)],[(330,1078),(720,1096),(1190,1088)]): o2=linea(o2,ps,[236,206,180],9,.6,5)
# 3 plana
o3=vestir(chapa([142,92,58],[108,66,40],[82,48,30],True),[108,66,40],6,True)
# 4 historieta
o4=vestir(chapa([206,134,78],[142,78,38],[66,36,20]),[142,78,38],11,False)
O=[foto,o1,o2,o3,o4]
borde=None
A0=alfa.copy()
res=[]
for i,o in enumerate(O):
    a_=A0.copy(); im=o*(1-ant)+np.float32([30,28,26])*ant if i else o
    if i==4:
        M=(A0[...,0]>120).astype(np.uint8)*255; D=cv2.GaussianBlur(cv2.dilate(M,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(25,25))).astype(np.float32),(0,0),2)[...,None]
        t=A0/255; im=im*t+np.float32([26,16,12])*(1-t); a_=np.maximum(A0,D)
    os.makedirs('op%d'%i,exist_ok=True); r=np.dstack([np.clip(im,0,255),a_]); baja(r,'op%d/base.png'%i); res.append(r)
    for n in('posicion','stop','izquierda','derecha'): cv2.imwrite('op%d/%s.png'%(i,n),cv2.imread('auto/%s.png'%n,-1))
fo=np.zeros((al,an,3),np.float32)+np.float32([236,232,228])
cv2.imwrite('ops.png',cv2.resize(np.hstack([sobre(fo,r)[Y0:Y1,X0:X1] for r in res[1:]]).astype(np.uint8),None,fx=.36,fy=.36,interpolation=cv2.INTER_AREA))
