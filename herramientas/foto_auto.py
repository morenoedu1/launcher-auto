"""Recorta el auto de las fotos y separa las luces. Las fotos originales no se publican."""
import cv2,numpy as np
S=4
b=cv2.imread('7606237d.png').astype(np.float32);w=cv2.imread('apagada0.png').astype(np.float32);sol=cv2.imread('1df67a6b.png')
al,an=b.shape[:2]
def pol(*ps,suave=1.2):
    m=np.zeros((al,an),np.uint8)
    for p in ps: cv2.fillPoly(m,[np.round(np.float32(p)*16).astype(np.int32)],255,cv2.LINE_AA,4)
    return cv2.GaussianBlur(m.astype(np.float32)/255,(0,0),suave)[...,None]
cuerpo=[(395,551),(420,548),(500,540),(600,536.5),(720,536.5),(800,539),(900,544),(1000,553),(1070,563),(1100,568),(1113,577),(1135,602),(1160,651),(1185,701),(1200,732),(1219,765),(1234,800),(1256,850),(1271,900),(1305,951),(1330,1000),(1350,1050),(1368,1080),(1374,1110),(1377,1150),(1382,1190),(1390,1240),(1395,1290),(1397,1340),(1396,1400),(1392,1440),(1385,1480),(1381,1520),(1371,1550),(1363,1564),(1362,1600),(1357,1640),(1344,1675),(1325,1690),(1300,1695),(1240,1694),(1210,1683),(1192,1660),(1182,1626),(1120,1630),(1050,1634),(960,1640),(880,1645),(740,1645),(600,1642),(480,1629),(400,1613),(272,1606),(262,1650),(245,1668),(215,1675),(160,1672),(112,1661),(94,1640),(84,1600),(78,1560),(76,1542),(67,1520),(61,1490),(61,1440),(53,1390),(47,1340),(44.5,1290),(51,1230),(63,1195),(76,1150),(81,1110),(82,1062),(86,1050),(104,1010),(118,983),(135,955),(151,935),(176,900),(201,850),(226,800),(254,750),(283,700),(304,650),(341,600),(363,573),(386,554)]
ei=[(258,741),(225,750),(200,760),(188,770),(188,785),(196,800),(208,812),(222,815),(240,800)]
ed=[(1218,760),(1240,762),(1270,773),(1291,786),(1295,796),(1289,815),(1277,831),(1262,839),(1250,838),(1225,790)]
auto=pol(cuerpo,ei,ed)
auto=np.clip((cv2.erode(auto,np.ones((5,5)))[...,None]),0,1)
fi=[(133,962),(150,1000),(200,1100),(250,1180),(294,1234),(220,1230),(145,1215),(110,1202),(90,1180),(80,1140),(81,1065),(105,1012)]
fd=[(1328,992),(1350,1040),(1371,1082),(1374,1120),(1373,1170),(1360,1215),(1330,1238),(1300,1246),(1155,1253),(1200,1190),(1260,1110),(1300,1045)]
tercera=[(612,655),(860,657),(864,686),(613,682)]
faros=pol(fi,fd,tercera)
luneta=pol([(192,920),(205,860),(250,770),(300,710),(355,694),(500,684),(720,684),(960,692),(1115,712),(1180,750),(1220,820),(1255,900),(1272,945),(1230,968),(1100,985),(900,992),(700,990),(400,975),(250,955)])
patente=[(553,1514),(884,1520),(884,1624),(553,1619)]
escapes=pol([(245,1575),(290,1510),(432,1510),(462,1600)],[(972,1610),(1000,1523),(1150,1530),(1190,1590),(1185,1602)])
gomas=pol([(66,1536),(190,1597),(276,1606),(270,1700),(66,1700)],[(1176,1626),(1240,1616),(1380,1556),(1380,1705),(1176,1705)])
x=b.copy()
# calco y manchas de agua
m=np.zeros((al,an),np.uint8);cv2.rectangle(m,(326,1224),(426,1256),255,-1)
x=cv2.inpaint(x.astype(np.uint8),m,7,cv2.INPAINT_TELEA).astype(np.float32)
ab=cv2.morphologyEx(x,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(41,41)));ab=cv2.GaussianBlur(ab,(0,0),5)
zona=pol([(330,870),(1160,870),(1165,1090),(800,1100),(300,1080)],suave=14)*(1-pol([(715,935),(860,922),(1065,955),(1065,972),(715,965)],suave=2))
x=x*(1-zona)+ab*zona
base_apagada=x*(1-faros)+w*faros
# color: el de la foto al sol
def lum(i): return (i@np.float32([.114,.587,.299]))[...,None]/255
c=sol[950:1100,650:800].reshape(-1,3).mean(0);print('azul al sol BGR',c)
def pinta(i):
    l=np.clip(lum(i),0,1); l=l**.8*1.08
    L=[0,.12,.35,.6,.85,1.2]; r=np.float32([[9,6,5],[30,18,12],[84,52,33],[148,108,80],[215,188,166],[255,250,245]])
    f=np.dstack([np.interp(l[...,0],L,r[:,k]) for k in range(3)])
    chapa=1-np.clip(faros+luneta+escapes+gomas+pol(patente),0,1)
    n=i*1.0; neutro=np.clip((np.clip(l,0,1)*255)*np.float32([1.03,1,.96]),0,255)
    y=f*chapa+(1-chapa)*(neutro*.8+i*.2)
    y=y*(1-faros)+np.clip(((np.clip(i,0,255)/255)**.8)*1.12*255,0,255)*faros
    # la luneta, más oscura y pareja
    o=cv2.GaussianBlur(neutro,(0,0),3)*np.float32([.78,.66,.58]); y=y*(1-luneta)+o*luneta
    return y
y=pinta(base_apagada); prend=pinta(b*faros+base_apagada*(1-faros))
# patente en blanco
p=pol(patente);yy=np.linspace(235,212,al)[:,None,None]*np.ones((1,an,3),np.float32)
y=y*(1-p)+np.float32([238,238,236])*p
q=pol([(558,1518),(880,1523),(880,1546),(558,1541)]);y=y*(1-q)+np.float32([176,82,28])*q
# luces: sólo la zona de los faros, con su transparencia
zf=pol(fi,fd)
rojo=np.clip((prend[...,2:3]-prend[...,1:2])/255,0,1)
dif=np.clip((b[...,2:3]-w[...,2:3])/255*2.2,0,1)*zf
pos=np.dstack([prend*.0+np.float32([40,46,255]),cv2.GaussianBlur(dif,(0,0),2)[...,None]*255])
tir=np.clip(np.clip((b[...,2:3]-b[...,1:2]-150)/60,0,1)*zf,0,1);tir=cv2.GaussianBlur(tir,(0,0),2.5)[...,None]
halo=np.clip(cv2.GaussianBlur(tir,(0,0),16)*1.5,0,.85)[...,None]*zf
t3=pol(tercera)
a=np.clip(halo+tir+t3,0,1);col=np.float32([30,36,255])*(1-np.clip(tir+t3*.75,0,1))+np.float32([150,160,255])*np.clip(tir+t3*.75,0,1)
stop=np.dstack([col,a*255])
ant=np.zeros((al,an),np.uint8);cv2.line(ant,(741,560),(747,400),255,5,cv2.LINE_AA)
ant=ant[...,None]/255.*(1-auto)
y=y*(1-faros*np.float32([.35,.35,.28])) # apagadas, bien distintas de prendidas
base=np.dstack([y*(1-ant)+np.float32([30,28,26])*ant,np.clip(auto+ant,0,1)*255])
base[...,3:4]=np.maximum(base[...,3:4],0)
gi=pol([(82,1110),(100,1120),(145,1214),(110,1202),(90,1180),(80,1140)]);gd=pol([(1373,1120),(1373,1170),(1360,1215),(1330,1238),(1300,1246),(1345,1180)])
def giro(g): return np.dstack([np.zeros((al,an,3),np.float32)+np.float32([60,180,255]),g*245])
X0,X1,Y0,Y1=30,1412,396,1700
def baja(i,n,ancho=276):
    i=i[Y0:Y1,X0:X1].astype(np.float32);A=i[...,3:4]/255;i=np.dstack([i[...,:3]*A,i[...,3:4]])
    r=cv2.resize(i,(ancho,round(ancho*(Y1-Y0)/(X1-X0))),interpolation=cv2.INTER_AREA);A=np.maximum(r[...,3:4]/255,1e-4)
    r=np.clip(np.dstack([r[...,:3]/A,r[...,3:4]]),0,255);cv2.imwrite(n,r.astype(np.uint8));return r
import os;os.makedirs('auto',exist_ok=True)
for n,i in dict(base=base,posicion=pos,stop=stop,izquierda=giro(gi),derecha=giro(gd)).items(): baja(i,'auto/%s.png'%n)
def sobre(f,*c):
    for i in c: A=i[...,3:4]/255; f=f*(1-A)+i[...,:3]*A
    return f
C=[cv2.imread('auto/%s.png'%n,-1).astype(np.float32) for n in('base','posicion','stop','izquierda')]
fo=np.zeros(C[0].shape[:2]+(3,),np.float32)+np.float32([236,232,228])
v=np.hstack([sobre(fo,C[0]),sobre(fo,C[0],C[1]),sobre(fo,C[0],C[1],C[2]),sobre(fo,C[0],C[3])]).astype(np.uint8)
cv2.imwrite('ver.png',cv2.resize(v,None,fx=1.6,fy=1.6,interpolation=cv2.INTER_CUBIC))
g=sobre(np.zeros((al,an,3),np.float32)+232,base)[Y0:Y1,X0:X1];cv2.imwrite('grande.png',g.astype(np.uint8))
