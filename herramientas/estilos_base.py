"""Los dibujos de cada estilo, en SVG. Los usa estilos.py."""
import base64
import math
import os
import random
import re
import sys

src=open('app/src/main/java/ar/launcherauto/motor/Iconos.java').read()
TR=re.findall(r'"([LCARPT] [^"]+)"',src[src.index('TRAZOS'):src.index('REGLAS')])
TR[7]='L 5 12 43 12 L 5 24 43 24 L 5 36 43 36 P 31 12 5 P 16 24 5 P 33 36 5'
def pt(cx,cy,r,a): a=math.radians(a); return f"{cx+r*math.cos(a):.2f} {cy+r*math.sin(a):.2f}"
def arco(cx,cy,r,d,b): return f"M{pt(cx,cy,r,d)}A{r} {r} 0 {1 if b>180 else 0} 1 {pt(cx,cy,r,d+b)}"
def icono(i,x,y,l,col,w=2.7,extra=''):
    o=[]
    for cmd,n in re.findall(r'([LCARPT])((?: -?[\d.]+)+)',TR[i]):
        n=list(map(float,n.split()))
        if cmd=='L': o.append('<path d="M'+'L'.join(f'{n[k]} {n[k+1]}' for k in range(0,len(n),2))+'"/>')
        if cmd=='C': o.append(f'<circle cx="{n[0]}" cy="{n[1]}" r="{n[2]}"/>')
        if cmd=='A': o.append(f'<path d="{arco(n[0],n[1],n[2],n[3],n[4])}"/>')
        if cmd=='R': o.append(f'<rect x="{n[0]}" y="{n[1]}" width="{n[2]}" height="{n[3]}" rx="{n[4]}"/>')
        if cmd=='P': o.append(f'<circle cx="{n[0]}" cy="{n[1]}" r="{n[2]}" fill="{col}" stroke="none"/>')
        if cmd=='T': o+= [f'<path d="M{pt(n[0],n[1],n[2],360/n[4]*q)}L{pt(n[0],n[1],n[3],360/n[4]*q)}"/>' for q in range(int(n[4]))]
    return f'<g transform="translate({x-l/2} {y-l/2}) scale({l/48})" fill="none" stroke="{col}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round" {extra}>{"".join(o)}</g>'
def txt(s,x,y,t,col,al='start',peso=600,f='Inter',mas=''):
    if f=='Crimson Text' and t<30: t*=1.2
    return f'<text x="{x}" y="{y}" font-family="{f}" font-size="{t}" font-weight="{peso}" fill="{col}" text-anchor="{al}" {mas}>{s}</text>'
CX,CY=640,360
def orilla(y,R): d=R*R-(y-CY)**2; return CX-math.sqrt(d) if d>0 else CX
def panel(y0,y1,R,x0=34,r=16,der=False,tope=560):
    a,b=min(orilla(y0,R),tope),min(orilla(y1,R),tope)
    d=f"M{x0+r} {y0}H{a:.1f}"+(f"A{R} {R} 0 0 0 {b:.1f} {y1}" if y0<CY<y1 or y1<=CY or y0>=CY else '')+f"H{x0+r}Q{x0} {y1} {x0} {y1-r}V{y0+r}Q{x0} {y0} {x0+r} {y0}Z"
    return d
ESP='transform="matrix(-1 0 0 1 1280 0)"'
APPS=[(0,'Radio'),(1,'YouTube'),(2,'Spotify'),(3,'Maps'),(4,'Todas'),(17,'Android Auto')]
YS=[171,329,487]
FILTROS='''
<filter id="cepillo" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB"><feTurbulence type="fractalNoise" baseFrequency=".0035 .85" numOctaves="3" seed="4"/><feColorMatrix values="0 0 0 0 .5  0 0 0 0 .5  0 0 0 0 .5  1.6 0 0 0 -.55"/></filter>
<filter id="cepilloL" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB"><feTurbulence type="fractalNoise" baseFrequency=".0035 .85" numOctaves="3" seed="9"/><feColorMatrix values="0 0 0 0 1  0 0 0 0 1  0 0 0 0 1  1.8 0 0 0 -.75"/></filter>
<filter id="cuero" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB"><feTurbulence type="turbulence" baseFrequency=".11 .13" numOctaves="3" seed="7" result="n"/><feDiffuseLighting in="n" surfaceScale="1.5" diffuseConstant="1.05" lighting-color="#fff"><feDistantLight azimuth="235" elevation="58"/></feDiffuseLighting></filter>
<filter id="madera" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB"><feTurbulence type="fractalNoise" baseFrequency=".0016 .02" numOctaves="3" seed="12" result="n"/><feColorMatrix in="n" values=".75 0 0 0 .07  .46 0 0 0 .0  .3 0 0 0 -.02  0 0 0 0 1" result="a"/><feTurbulence type="fractalNoise" baseFrequency=".003 .28" numOctaves="3" seed="3"/><feColorMatrix values="0 0 0 0 .09  0 0 0 0 .04  0 0 0 0 .02  1.3 0 0 0 -.5" result="v"/><feMerge><feMergeNode in="a"/><feMergeNode in="v"/></feMerge></filter>
<filter id="grano" x="0" y="0" width="100%" height="100%"><feTurbulence type="fractalNoise" baseFrequency=".9" numOctaves="2"/><feColorMatrix values="0 0 0 0 1  0 0 0 0 1  0 0 0 0 1  .5 0 0 0 -.2"/></filter>
<filter id="somb" x="-20%" y="-20%" width="140%" height="140%"><feDropShadow dx="0" dy="6" stdDeviation="9" flood-opacity=".5"/></filter>
<filter id="sombS" x="-20%" y="-20%" width="140%" height="140%"><feDropShadow dx="0" dy="5" stdDeviation="10" flood-color="#33404d" flood-opacity=".2"/></filter>
<filter id="blur30"><feGaussianBlur stdDeviation="30"/></filter><filter id="blur9"><feGaussianBlur stdDeviation="9"/></filter>
<linearGradient id="cromo" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff"/><stop offset=".22" stop-color="#8c9299"/><stop offset=".42" stop-color="#f3f5f7"/><stop offset=".62" stop-color="#5f656c"/><stop offset=".82" stop-color="#d9dde1"/><stop offset="1" stop-color="#777d84"/></linearGradient>
<linearGradient id="cromoN" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#8d949c"/><stop offset=".25" stop-color="#31363b"/><stop offset=".45" stop-color="#7b828a"/><stop offset=".65" stop-color="#22262a"/><stop offset="1" stop-color="#5a6067"/></linearGradient>
<linearGradient id="tapa" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#e8894f"/><stop offset=".5" stop-color="#b03a55"/><stop offset="1" stop-color="#3a2352"/></linearGradient>
<radialGradient id="vin" cx=".5" cy=".5" r=".72"><stop offset=".55" stop-color="#000" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".55"/></radialGradient>
'''
class T: pass
def contenido(t):
    """Todo lo que va igual en cada propuesta: mismos lugares, distinto color y letra."""
    o=[]; k,s,a,f=t.tinta,t.suave,t.acento,t.letra
    ar=getattr(t,'arriba',t.tinta); ars=getattr(t,'arribaS',t.suave)
    for i,(ic,n) in enumerate(APPS):
        x=[150,132,150][i%3]+t.dx; x=x if i<3 else 1280-x; y=YS[i%3]
        o.append(icono(ic,x,y-18,t.ti,k,t.grosor)); o.append(txt(n,x,y+46,20,k,'middle',t.peso,f))
    # reloj, fecha, temperatura
    o.append(getattr(t,'hora7','') or txt('14:40',34,66,60,ar,'start',t.pesoHora,t.fh))
    x=34+t.anchoHora
    o+= [txt('Jueves',x,39,22,ar,'start',t.peso,t.fh2),txt('24 de dic',x,65,18,ars,'start',500,t.fh2),txt('31°',x+128,57,32,ar,'start',t.peso,t.fh2)]
    # wifi, gps
    o.append(f'<g fill="none" stroke="{t.ok}" stroke-width="3" stroke-linecap="round"><path d="{arco(884,54,7,225,90)}"/><path d="{arco(884,54,14,225,90)}"/><path d="{arco(884,54,21,225,90)}"/></g><circle cx="884" cy="53" r="2.8" fill="{t.ok}"/>')
    o.append(txt('GPS listo',914,52,19,t.ok,'start',600,f))
    for x,ic,on in ((1062,24,1),(1142,27,1),(1222,7,0)): o.append(t.perilla(x,44,on)); o.append(icono(ic,x,44,29,t.perIcoOn if on else t.perIco,2.9))
    # música
    o.append(f'<rect x="50" y="600" width="86" height="86" rx="{t.radioTapa}" fill="url(#tapa)"/><circle cx="93" cy="643" r="22" fill="#ffd27a" opacity=".85"/><path d="M50 668Q90 630 136 660V{686-t.radioTapa}Q136 686 {136-t.radioTapa} 686H{50+t.radioTapa}Q50 686 50 {686-t.radioTapa}Z" fill="#2a1a40" opacity=".75"/>')
    o+= [txt('Canción de ejemplo',152,622,19,k,'start',t.peso,f),txt('Artista',152,645,16,s,'start',500,f)]
    y=670
    o.append(f'<g fill="{k}"><path d="M152 {y-10}h3.5v20h-3.5zM173 {y-10}v20l-16-10z"/><path d="M212 {y-12}h7v24h-7zM225 {y-12}h7v24h-7z"/><path d="M289 {y-10}h3.5v20h-3.5zM271 {y-10}v20l16-10z"/></g>')
    o.append(f'<rect x="50" y="693" width="300" height="3.5" rx="1.7" fill="{s}" opacity=".35"/><rect x="50" y="693" width="122" height="3.5" rx="1.7" fill="{a}"/>')
    # próxima maniobra
    o.append(t.cartel(934,646)); o.append(f'<path d="M922 670V644Q922 635 931 635H946M938 624L949 635L938 646" fill="none" stroke="{t.flecha}" stroke-width="6.5" stroke-linecap="round" stroke-linejoin="round"/>')
    o+= [txt('120 m',1230,630,32,k,'end',t.pesoHora,t.fh2),txt('Marconi',1230,658,20,k,'end',t.peso,f),txt('16:27 · 169 km',1230,686,17,s,'end',500,f)]
    return ''.join(o)
def svg(t):
    clip=t.forma
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="1280" height="720" viewBox="0 0 1280 720"><defs>{FILTROS}{t.defs}<clipPath id="cm">{clip}</clipPath></defs>{t.fondo}{t.paneles}{t.mapa}{contenido(t)}{t.velo}</svg>'''
def foto(n): return f'<image href="@@{n}@@" width="1280" height="720"/>'
def circ(r): return f'<circle cx="640" cy="360" r="{r}"/>'
def base(**k):
    t=T(); d=dict(dx=0,ti=62,grosor=2.7,peso=600,letra='Inter',fh='Tecno',fh2='Tecno',pesoHora=700,anchoHora=176,radioTapa=10,defs='',ok='#8BE0AB',forma=circ(299)); d.update(k); t.__dict__.update(d); return t
def rejilla(col,op=1,R=378): return ''.join(f'<path d="M50 {y}H{orilla(y,R)-16:.0f}" stroke="{col}" stroke-width="2" opacity="{op}"/>'+f'<g {ESP}><path d="M50 {y}H{orilla(y,R)-16:.0f}" stroke="{col}" stroke-width="2" opacity="{op}"/></g>' for y in (250,408))
def cuatro(R,estilo,y=((92,566),(584,704))): return ''.join(f'<path d="{panel(a,b,R)}" {estilo}/><path d="{panel(a,b,R)}" {estilo} {ESP}/>' for a,b in y)
def clips(R): return '<clipPath id="cp">'+cuatro(R,'')+'</clipPath>'
def velArco(r,w,fondo,color,d=135,b=270,v=0): return f'<path d="{arco(640,360,r,d,b)}" stroke="{fondo}" stroke-width="{w}" fill="none" stroke-linecap="round"/>'
def num(y,t,col,sub,f='Tecno',peso=700,tam=46): return txt('44',640,y,tam,col,'middle',peso,f)+txt('km/h',640,y+21,15,sub,'middle',600,'Inter')
D={}
def dos(d,e): return f'<path d="{d}" {e}/><path d="{d}" {e} {ESP}/>'
R = 374
# 2. Carbono
D['carbono']=base(tinta='#F4F5F6',suave='#A7ADB4',acento='#E5483D',
 defs=clips(R)+'''<pattern id="fc" width="12" height="12" patternUnits="userSpaceOnUse"><rect width="12" height="12" fill="#15171a"/><rect width="6" height="6" fill="url(#f1)"/><rect x="6" y="6" width="6" height="6" fill="url(#f1)"/><rect x="6" width="6" height="6" fill="url(#f2)"/><rect y="6" width="6" height="6" fill="url(#f2)"/></pattern><linearGradient id="f1" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#3a3f45"/><stop offset="1" stop-color="#1a1d20"/></linearGradient><linearGradient id="f2" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#0d0f11"/><stop offset="1" stop-color="#24282c"/></linearGradient><linearGradient id="luz" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fff" stop-opacity=".2"/><stop offset=".35" stop-color="#fff" stop-opacity=".02"/><stop offset=".5" stop-color="#fff" stop-opacity=".12"/><stop offset=".56" stop-color="#fff" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity=".35"/></linearGradient>''',
 fondo='<rect width="1280" height="720" fill="#0b0c0e"/><rect width="1280" height="720" filter="url(#grano)" opacity=".05"/>',
 paneles=f'<g filter="url(#somb)">{cuatro(R,"fill=\'url(#fc)\'")}</g>{cuatro(R,"fill=\'url(#luz)\' stroke=\'#8b929a\' stroke-opacity=\'.6\' stroke-width=\'1.6\'")}'+rejilla('#aeb5bc',.35),
 mapa=f'<circle cx="640" cy="360" r="330" fill="#070809"/><circle cx="640" cy="360" r="324" fill="none" stroke="url(#cromo)" stroke-width="7"/>{velArco(309,8,"#24282c","#E5483D")}<g clip-path="url(#cm)">{foto("carbono")}</g><circle cx="640" cy="360" r="299" fill="url(#vin)"/>',
 velo=f'<path d="M560 700L578 600Q580 590 590 590H690Q700 590 702 600L720 700Z" fill="#0b0c0e" stroke="url(#cromo)" stroke-width="2.5"/>'+num(646,0,'#fff','#a7adb4',tam=50),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="28" fill="url(#fc)" stroke="{"#E5483D" if on else "#8b929a"}" stroke-width="2.5"/>',
 perIco='#f0f1f2',perIcoOn='#fff',cartel=lambda x,y:f'<rect x="{x-37}" y="{y-37}" width="74" height="74" rx="8" fill="#E5483D"/>',flecha='#fff')
# 3. Gran turismo
D['gt']=base(tinta='#FBF3E2',suave='#EBDCC0',acento='#E8D9B5',arriba='#4A2E1C',arribaS='#5f3f28',ok='#4d6b3a',letra='Crimson Text',fh='Crimson Text',fh2='Crimson Text',pesoHora=600,anchoHora=158,peso=600,
 defs=clips(R),
 fondo='<rect width="1280" height="720" fill="#d9c7a4"/><rect width="1280" height="720" filter="url(#cuero)" opacity=".5" style="mix-blend-mode:multiply"/><rect x="14" y="80" width="1252" height="632" rx="28" fill="none" stroke="#8a5a34" stroke-width="3" stroke-dasharray="13 7" stroke-linecap="round"/>',
 paneles=f'<g filter="url(#somb)">{cuatro(R,"fill=\'#5a3018\'")}</g><g clip-path="url(#cp)"><rect width="1280" height="720" filter="url(#madera)"/><rect width="1280" height="720" fill="#2a1206" opacity=".25"/></g>{cuatro(R,"fill=\'none\' stroke=\'url(#cromo)\' stroke-width=\'3\'")}'+rejilla('#E8D9B5',.55),
 mapa=f'<circle cx="640" cy="360" r="342" fill="#c9b48c"/><circle cx="640" cy="360" r="342" fill="none" stroke="#6d4526" stroke-width="2"/><circle cx="640" cy="360" r="322" fill="none" stroke="url(#cromo)" stroke-width="30"/><circle cx="640" cy="360" r="306" fill="none" stroke="#3d2412" stroke-width="3"/><g clip-path="url(#cm)">{foto("gt")}</g>',
 velo=f'<circle cx="640" cy="630" r="64" fill="url(#cromo)"/><circle cx="640" cy="630" r="57" fill="#f7f0df"/>'+''.join(f'<path d="M{pt(640,630,52,150+q*24)}L{pt(640,630,46 if q%2 else 42,150+q*24)}" stroke="#4A2E1C" stroke-width="2"/>' for q in range(11))+num(641,0,'#3d2412','#8a5a34','Crimson Text',600,44),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="29" fill="url(#cromo)"/><circle cx="{x}" cy="{y}" r="24" fill="{"#9C3B26" if on else "#f7f0df"}"/>',
 perIco='#4A2E1C',perIcoOn='#fdf6e6',cartel=lambda x,y:f'<rect x="{x-37}" y="{y-37}" width="74" height="74" rx="10" fill="#f7f0df"/>',flecha='#9C3B26')
# 5. Noche
D['noche']=base(tinta='#EDF2F5',suave='#7f8b95',acento='#35C4B5',letra='DM Sans',fh='DM Sans',fh2='DM Sans',pesoHora=300,anchoHora=166,peso=500,grosor=2,ok='#35C4B5',radioTapa=43,
 defs='<radialGradient id="esf" gradientUnits="userSpaceOnUse" cx="640" cy="360" r="352"><stop offset=".8" stop-color="#fff"/><stop offset="1" stop-color="#000"/></radialGradient><mask id="mk"><rect width="1280" height="720" fill="url(#esf)"/></mask>',
 fondo='<rect width="1280" height="720" fill="#000"/>',paneles=rejilla('#2a3238',1,392),
 mapa=f'<g mask="url(#mk)">{foto("noche")}</g>',
 velo='<ellipse cx="640" cy="652" rx="150" ry="74" fill="#000" filter="url(#blur30)"/>'+txt('44',640,676,74,'#fff','middle',300,'DM Sans')+txt('km/h',640,702,16,'#7f8b95','middle',500,'DM Sans'),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="26" fill="none" stroke="{"#35C4B5" if on else "#333c43"}" stroke-width="2"/>',
 perIco='#EDF2F5',perIcoOn='#35C4B5',cartel=lambda x,y:'',flecha='#35C4B5')
# 6. Panorámico
R6=396
D['panoramico']=base(tinta='#17212C',suave='#56636F',acento='#2F7DE1',ok='#1d8a4e',letra='Inter',fh='Inter',fh2='Inter',pesoHora=700,anchoHora=192,forma='<rect width="1280" height="720"/>',
 defs=clips(R6)+'<linearGradient id="niebla" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#f4f7fa" stop-opacity=".97"/><stop offset=".1" stop-color="#f4f7fa" stop-opacity=".9"/><stop offset=".22" stop-color="#f4f7fa" stop-opacity="0"/></linearGradient>',
 fondo=foto('panoramico')+'<rect width="1280" height="720" fill="url(#niebla)"/>',
 paneles=f'<g clip-path="url(#cp)"><g filter="url(#blur9)">{foto("panoramico")}</g></g><g filter="url(#sombS)">{cuatro(R6,"fill=\'#ffffff\' fill-opacity=\'.8\' stroke=\'#fff\' stroke-width=\'2\'")}</g>'+rejilla('#8fa0b0',.45,R6),
 mapa='',
 velo='<g filter="url(#sombS)"><rect x="572" y="586" width="136" height="106" rx="30" fill="#17212C"/></g>'+num(648,0,'#fff','#9fc4f5','Inter',700,52),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="27" fill="{"#2F7DE1" if on else "#fff"}" stroke="#fff" stroke-width="2" filter="url(#sombS)"/>',
 perIco='#17212C',perIcoOn='#fff',cartel=lambda x,y:f'<rect x="{x-37}" y="{y-37}" width="74" height="74" rx="20" fill="#2F7DE1"/>',flecha='#fff')
# 10. Atardecer
import random
def sierra(base_y,alt,seed,col,paso=40):
    r=random.Random(seed); f=[r.random()*6.28 for _ in range(4)]
    p=[(x,base_y-alt*(.5+.28*math.sin(x/190+f[0])+.17*math.sin(x/83+f[1])+.05*math.sin(x/31+f[2]))) for x in range(-200,1490,paso//4)]
    return f'<path d="M-200 770L'+'L'.join(f'{x} {y:.1f}' for x,y in p)+f'L1490 770Z" fill="{col}"/>'
R10=372
D['atardecer']=base(tinta='#FFF4E8',suave='#E9C6BC',acento='#FFB35C',ok='#CFF0B8',letra='DM Sans',fh='DM Sans',fh2='DM Sans',pesoHora=600,anchoHora=168,peso=600,grosor=2.3,radioTapa=16,
 defs='<linearGradient id="cielo" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2b2350"/><stop offset=".28" stop-color="#6d3a6e"/><stop offset=".52" stop-color="#d0605f"/><stop offset=".72" stop-color="#ffb066"/><stop offset="1" stop-color="#ffd892"/></linearGradient><radialGradient id="sol" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="#fff0c0"/><stop offset=".55" stop-color="#ffcf80" stop-opacity=".75"/><stop offset="1" stop-color="#ffb066" stop-opacity="0"/></radialGradient>',
 fondo='<rect width="1280" height="720" fill="url(#cielo)"/><circle cx="640" cy="400" r="470" fill="url(#sol)"/>'+sierra(560,150,3,'#a94f63')+sierra(615,130,8,'#733a5b')+sierra(680,120,5,'#45264a')+sierra(730,80,11,'#271733'),
 paneles=cuatro(R10,'fill="#24142f" fill-opacity=".62" stroke="#ffd9b0" stroke-opacity=".35" stroke-width="1.5"')+rejilla('#ffd9b0',.3,R10),
 mapa=f'<circle cx="640" cy="360" r="320" fill="#ffe2b0" opacity=".4" filter="url(#blur30)"/><circle cx="640" cy="360" r="318" fill="#24142f"/><g clip-path="url(#cm)">{foto("atardecer")}</g>{velArco(309,5,"#5a3a55","#FFB35C")}',
 velo='<circle cx="640" cy="632" r="62" fill="#24142f" stroke="#FFB35C" stroke-width="3"/>'+num(645,0,'#fff','#FFB35C','DM Sans',600,48),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="27" fill="{"#FFB35C" if on else "#24142f"}" fill-opacity="{1 if on else .6}"/>',
 perIco='#FFF4E8',perIcoOn='#2b1833',cartel=lambda x,y:f'<circle cx="{x}" cy="{y}" r="37" fill="#FFB35C"/>',flecha='#2b1833')
# 12. Plano técnico
L='#D6E8F8'
def cota(x1,x2,y,s): return f'<path d="M{x1} {y}H{x2}M{x1} {y-7}V{y+7}M{x2} {y-7}V{y+7}" stroke="{L}" stroke-width="1.2" opacity=".7"/>'
R12=372
D['plano']=base(tinta='#FFFFFF',suave='#A9CBEA',acento='#FFD75E',ok='#BFF0C4',letra='DejaVu Sans Mono',fh='DejaVu Sans Mono',fh2='DejaVu Sans Mono',pesoHora=400,anchoHora=206,peso=400,grosor=1.7,radioTapa=0,
 defs=f'<pattern id="cu" width="100" height="100" patternUnits="userSpaceOnUse"><path d="'+''.join(f'M{i} 0V100M0 {i}H100' for i in range(20,100,20))+'" stroke="#fff" stroke-width=".6" opacity=".13"/><path d="M0 0H100M0 0V100" stroke="#fff" stroke-width="1" opacity=".26"/></pattern>',
 fondo='<rect width="1280" height="720" fill="#0F3D6E"/><rect width="1280" height="720" fill="url(#cu)"/><rect width="1280" height="720" filter="url(#grano)" opacity=".06"/>',
 paneles=cuatro(R12,f'fill="#0c3563" fill-opacity=".72" stroke="{L}" stroke-width="1.8"')+''.join(dos(f'M50 {y}H{orilla(y,R12)-16:.0f}',f'stroke="{L}" stroke-width="1.2" stroke-dasharray="9 6" opacity=".7"') for y in (250,408)),
 mapa=f'<circle cx="640" cy="360" r="340" fill="#0F3D6E"/><g clip-path="url(#cm)">{foto("plano")}</g><g fill="none" stroke="{L}"><circle cx="640" cy="360" r="299" stroke-width="2.4"/><circle cx="640" cy="360" r="328" stroke-width="1.2"/>'+''.join(f'<path d="M{pt(640,360,328,a)}L{pt(640,360,308 if a%30==0 else 319,a)}" stroke-width="{1.8 if a%30==0 else 1}"/>' for a in range(0,360,5))+'<path d="M640 10V54M640 700V676M268 360H334M946 360H1012" stroke-width="1.2" stroke-dasharray="14 5 3 5"/></g>',
 velo=f'<rect x="574" y="592" width="132" height="92" fill="#0F3D6E" stroke="{L}" stroke-width="1.8"/>'+num(646,0,'#fff','#A9CBEA','DejaVu Sans Mono',400,52),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="26" fill="#0c3563" stroke="{"#FFD75E" if on else L}" stroke-width="1.8"/><path d="M{x} {y-31}v7M{x} {y+31}v-7M{x-31} {y}h7M{x+31} {y}h-7" stroke="{L}" stroke-width="1.2"/>',
 perIco='#fff',perIcoOn='#FFD75E',cartel=lambda x,y:f'<rect x="{x-37}" y="{y-37}" width="74" height="74" fill="none" stroke="#FFD75E" stroke-width="1.8"/>',flecha='#FFD75E')
# 13. Cuero acolchado
R13=374
D['cuero']=base(tinta='#FBEFE2',suave='#CDB9A8',acento='#D9B27C',ok='#B9DDA8',letra='DM Sans',fh='DM Sans',fh2='DM Sans',pesoHora=500,anchoHora=166,peso=600,grosor=2.3,radioTapa=12,
 defs=clips(R13)+'<radialGradient id="almo" cx=".5" cy=".42" r=".62"><stop offset="0" stop-color="#a02c3c"/><stop offset=".55" stop-color="#741a28"/><stop offset="1" stop-color="#2e070e"/></radialGradient><pattern id="acol" width="64" height="64" patternUnits="userSpaceOnUse"><rect width="64" height="64" fill="#2e070e"/><path d="M32 1L63 32L32 63L1 32Z" fill="url(#almo)"/><g transform="translate(-32 -32)"><path d="M32 1L63 32L32 63L1 32Z" fill="url(#almo)"/></g><g transform="translate(32 -32)"><path d="M32 1L63 32L32 63L1 32Z" fill="url(#almo)"/></g><g transform="translate(-32 32)"><path d="M32 1L63 32L32 63L1 32Z" fill="url(#almo)"/></g><g transform="translate(32 32)"><path d="M32 1L63 32L32 63L1 32Z" fill="url(#almo)"/></g><path d="M0 32L32 0L64 32L32 64Z" fill="none" stroke="#d99a7c" stroke-width="1.5" stroke-dasharray="5 3.6" opacity=".75"/></pattern><linearGradient id="oro" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#f6e3c0"/><stop offset=".3" stop-color="#9c7743"/><stop offset=".5" stop-color="#efd3a0"/><stop offset=".75" stop-color="#7d5c30"/><stop offset="1" stop-color="#dcbb84"/></linearGradient>',
 fondo='<rect width="1280" height="720" fill="url(#acol)"/><rect width="1280" height="720" filter="url(#cuero)" opacity=".28" style="mix-blend-mode:multiply"/><rect width="1280" height="720" fill="url(#vin)"/><rect width="1280" height="80" fill="#1a1012" opacity=".55"/>',
 paneles=f'<g filter="url(#somb)">{cuatro(R13,"fill=\'#201a1b\'")}</g><g clip-path="url(#cp)"><rect width="1280" height="720" filter="url(#cuero)" opacity=".2"/></g>{cuatro(R13,"fill=\'none\' stroke=\'url(#oro)\' stroke-width=\'2.2\'")}'+rejilla('#D9B27C',.45,R13),
 mapa=f'<circle cx="640" cy="360" r="340" fill="#120c0d"/><circle cx="640" cy="360" r="337" fill="none" stroke="#d99a7c" stroke-width="2" stroke-dasharray="11 6" opacity=".0"/><circle cx="640" cy="360" r="326" fill="none" stroke="#2a2122" stroke-width="22"/><circle cx="640" cy="360" r="326" fill="none" stroke="#D9B27C" stroke-width="2.4" stroke-dasharray="11 7" stroke-linecap="round"/><circle cx="640" cy="360" r="306" fill="none" stroke="url(#oro)" stroke-width="12"/><g clip-path="url(#cm)">{foto("cuero")}</g>',
 velo=f'<circle cx="640" cy="630" r="62" fill="url(#oro)"/><circle cx="640" cy="630" r="55" fill="#1a1415"/>'+num(642,0,'#FBEFE2','#D9B27C','DM Sans',500,46),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="28" fill="url(#oro)"/><circle cx="{x}" cy="{y}" r="24.5" fill="{"#741a28" if on else "#201a1b"}"/>',
 perIco='#FBEFE2',perIcoOn='#FBEFE2',cartel=lambda x,y:f'<rect x="{x-37}" y="{y-37}" width="74" height="74" rx="14" fill="#741a28" stroke="url(#oro)" stroke-width="2"/>',flecha='#FBEFE2')
# 15. Mármol
R = 374
D['marmol']=base(tinta='#F8F2DF',suave='#BFCBB9',acento='#D8B45C',ok='#CDEBB8',letra='DM Sans',fh='DM Sans',fh2='DM Sans',pesoHora=500,anchoHora=166,peso=600,grosor=2.2,radioTapa=6,
 defs=clips(R)+'<filter id="mar" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB"><feTurbulence type="fractalNoise" baseFrequency=".0042 .0065" numOctaves="6" seed="21" result="n"/><feColorMatrix in="n" type="matrix" values="1 0 0 0 0  1 0 0 0 0  1 0 0 0 0  0 0 0 0 1" result="g"/><feComponentTransfer in="g"><feFuncR type="table" tableValues=".03 .05 .08 .10 .16 .62 .13 .09 .06 .04 .03"/><feFuncG type="table" tableValues=".10 .15 .21 .25 .34 .78 .29 .22 .17 .12 .09"/><feFuncB type="table" tableValues=".08 .12 .17 .20 .27 .66 .23 .18 .14 .10 .08"/></feComponentTransfer></filter><linearGradient id="lat" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#fbeab8"/><stop offset=".3" stop-color="#a37a2c"/><stop offset=".5" stop-color="#f3d88f"/><stop offset=".72" stop-color="#7f5c1d"/><stop offset="1" stop-color="#e5c473"/></linearGradient>',
 fondo='<rect width="1280" height="720" filter="url(#mar)"/><rect width="1280" height="720" fill="#04100c" opacity=".22"/>',
 paneles=f'<g filter="url(#somb)">{cuatro(R,"fill=\'#0c1a15\' fill-opacity=\'.72\' stroke=\'url(#lat)\' stroke-width=\'2.6\'")}</g>'+rejilla('#D8B45C',.5,R),
 mapa=f'<g filter="url(#somb)"><circle cx="640" cy="360" r="318" fill="#0c1a15" stroke="url(#lat)" stroke-width="22"/></g><circle cx="640" cy="360" r="304" fill="none" stroke="#5c4212" stroke-width="2"/><g clip-path="url(#cm)">{foto("marmol")}</g>',
 velo='<circle cx="640" cy="630" r="62" fill="url(#lat)"/><circle cx="640" cy="630" r="55" fill="#0c1a15"/>'+num(642,0,'#F8F2DF','#D8B45C','DM Sans',500,46),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="28" fill="url(#lat)"/><circle cx="{x}" cy="{y}" r="24.5" fill="{"#D8B45C" if on else "#0c1a15"}"/>',
 perIco='#F8F2DF',perIcoOn='#0c1a15',cartel=lambda x,y:f'<rect x="{x-37}" y="{y-37}" width="74" height="74" rx="6" fill="url(#lat)"/>',flecha='#1a2a22')
# 17. Cielo estrellado
rr=random.Random(4)
est=''.join(f'<circle cx="{rr.uniform(-180,1460):.0f}" cy="{rr.uniform(-40,640):.0f}" r="{rr.choice([.7,.9,1.1,1.1,1.6,2.1])}" fill="{rr.choice(["#fff","#cfe0ff","#ffe9c9"])}" opacity="{rr.uniform(.35,1):.2f}"/>' for _ in range(540))
via=''.join(f'<circle cx="{x+rr.gauss(0,70):.0f}" cy="{640-x*.52+rr.gauss(0,44):.0f}" r="{rr.uniform(.5,1.2):.1f}" fill="#dfe8ff" opacity="{rr.uniform(.2,.75):.2f}"/>' for x in (rr.uniform(-180,1460) for _ in range(1100)))
D['estrellas']=base(tinta='#F2F5FF',suave='#AAB9DC',acento='#9FC4FF',ok='#A9EBD0',letra='DM Sans',fh='DM Sans',fh2='DM Sans',pesoHora=400,anchoHora=166,peso=500,grosor=2.1,radioTapa=16,
 defs='<linearGradient id="nch" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#050817"/><stop offset=".55" stop-color="#122250"/><stop offset=".85" stop-color="#31497f"/><stop offset="1" stop-color="#5b6d9c"/></linearGradient><filter id="blur60"><feGaussianBlur stdDeviation="48"/></filter>',
 fondo='<rect width="1280" height="720" fill="url(#nch)"/><path d="M-60 690L1340 -40" stroke="#8c96dd" stroke-width="130" opacity=".33" filter="url(#blur60)"/><path d="M-60 680L1340 -50" stroke="#e8c9ef" stroke-width="40" opacity=".28" filter="url(#blur60)"/>'+via+est+sierra(690,110,14,'#101a38')+sierra(735,80,6,'#070c1c'),
 paneles=cuatro(R,'fill="#0a1128" fill-opacity=".5" stroke="#9FC4FF" stroke-opacity=".32" stroke-width="1.4"')+rejilla('#9FC4FF',.25,R),
 mapa=f'<circle cx="640" cy="360" r="312" fill="#9FC4FF" opacity=".5" filter="url(#blur30)"/><circle cx="640" cy="360" r="306" fill="#080d1c"/><circle cx="640" cy="360" r="303" fill="none" stroke="#dbe7ff" stroke-width="3"/><g clip-path="url(#cm)">{foto("estrellas")}</g>',
 velo='<circle cx="640" cy="632" r="60" fill="#0a1128" stroke="#dbe7ff" stroke-width="2.5"/>'+num(645,0,'#fff','#9FC4FF','DM Sans',400,48),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="27" fill="{"#9FC4FF" if on else "#0a1128"}" fill-opacity="{1 if on else .7}" stroke="#9FC4FF" stroke-opacity=".5" stroke-width="1.5"/>',
 perIco='#F2F5FF',perIcoOn='#0a1128',cartel=lambda x,y:f'<circle cx="{x}" cy="{y}" r="37" fill="#9FC4FF"/>',flecha='#0a1128')
# 18. Luces de ciudad
rr=random.Random(9)
bok=''.join(f'<circle cx="{rr.uniform(-200,1480):.0f}" cy="{rr.gauss(430,150):.0f}" r="{rr.uniform(14,58):.0f}" fill="{c}" stroke="{c}" stroke-width="2" fill-opacity="{rr.uniform(.12,.42):.2f}" stroke-opacity=".5"/>' for c in (rr.choice(['#ffb45c','#ff8a4a','#ffd9a0','#ff5a5a','#5ab0ff','#ffe9c9','#ffb45c']) for _ in range(120)))
D['ciudad']=base(tinta='#FFFFFF',suave='#D9CFD6',acento='#FFB45C',ok='#B8F0C8',letra='Inter',fh='Inter',fh2='Inter',pesoHora=600,anchoHora=184,peso=600,grosor=2.4,radioTapa=14,
 defs='<linearGradient id="ncd" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0b0b14"/><stop offset=".6" stop-color="#241a2b"/><stop offset="1" stop-color="#0e0c14"/></linearGradient><filter id="b2"><feGaussianBlur stdDeviation="1.6"/></filter>',
 fondo=f'<rect width="1280" height="720" fill="url(#ncd)"/><g filter="url(#b2)">{bok}</g><rect width="1280" height="86" fill="#0b0b14" opacity=".45"/>',
 paneles=cuatro(R,'fill="#121019" fill-opacity=".66" stroke="#fff" stroke-opacity=".22" stroke-width="1.4"')+rejilla('#ffffff',.2,R),
 mapa=f'<circle cx="640" cy="360" r="330" fill="#0b0b11" fill-opacity=".85"/>{velArco(314,9,"#33303c","#FFB45C")}<g clip-path="url(#cm)">{foto("ciudad")}</g>',
 velo='<circle cx="640" cy="630" r="60" fill="#0b0b11"/>'+num(644,0,'#fff','#FFB45C','Inter',700,48),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="27" fill="{"#FFB45C" if on else "#121019"}" fill-opacity="{1 if on else .75}" stroke="#fff" stroke-opacity=".25" stroke-width="1.4"/>',
 perIco='#fff',perIcoOn='#1a1118',cartel=lambda x,y:f'<rect x="{x-37}" y="{y-37}" width="74" height="74" rx="20" fill="#FFB45C"/>',flecha='#1a1118')
# 20. Carta antigua
SE='#5a3c1e'
rosa=''.join(f'<path d="M{pt(640,360,356,a)}L{pt(640,360,337,a+(3.4 if a%90 else 4.6))}L{pt(640,360,337,a-(3.4 if a%90 else 4.6))}Z" fill="{"#A8322A" if a==270 else SE}"/>' for a in range(0,360,90))
rumbos=''.join(f'<path d="M640 360L{pt(640,360,900,a)}" stroke="{SE}" stroke-width=".9" opacity=".33"/>' for a in [i*11.25 for i in range(32)])
D['carta']=base(tinta='#3E2A17',suave='#7b5f3c',acento='#A8322A',ok='#4c6a35',letra='Crimson Text',fh='Crimson Text',fh2='Crimson Text',pesoHora=600,anchoHora=158,peso=600,grosor=2.1,radioTapa=3,
 defs='<filter id="perg" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB"><feTurbulence type="fractalNoise" baseFrequency=".006 .008" numOctaves="5" seed="31"/><feColorMatrix values="0 0 0 0 .42  0 0 0 0 .26  0 0 0 0 .1  1.5 0 0 0 -.55"/></filter><radialGradient id="quema" cx=".5" cy=".5" r=".75"><stop offset=".55" stop-color="#6b4218" stop-opacity="0"/><stop offset="1" stop-color="#5a3210" stop-opacity=".6"/></radialGradient>',
 fondo=f'<rect width="1280" height="720" fill="#e9d6ab"/><rect width="1280" height="720" filter="url(#perg)" opacity=".6"/>{rumbos}<rect width="1280" height="720" filter="url(#grano)" opacity=".15"/><rect width="1280" height="720" fill="url(#quema)"/><rect x="12" y="12" width="1256" height="696" fill="none" stroke="{SE}" stroke-width="1.5" opacity=".0"/>',
 paneles=cuatro(R,f'fill="#f3e6c6" fill-opacity=".72" stroke="{SE}" stroke-width="2.4"')+'<g transform="translate(0 0)">'+cuatro(R+7,f'fill="none" stroke="{SE}" stroke-width="0"')+'</g>'+rejilla(SE,.45,R),
 mapa=f'<circle cx="640" cy="360" r="337" fill="#f3e6c6" stroke="{SE}" stroke-width="2.4"/>{rosa}<g fill="none" stroke="{SE}"><circle cx="640" cy="360" r="325" stroke-width="1"/>'+''.join(f'<path d="{arco(640,360,318,a,5)}" stroke-width="9"/>' for a in range(0,360,10))+f'<circle cx="640" cy="360" r="312" stroke-width="1"/><circle cx="640" cy="360" r="302" stroke-width="3"/></g><g clip-path="url(#cm)">{foto("carta")}</g>',
 velo=f'<circle cx="640" cy="630" r="60" fill="#f3e6c6" stroke="{SE}" stroke-width="2.6"/><circle cx="640" cy="630" r="53" fill="none" stroke="{SE}" stroke-width="1"/>'+num(642,0,'#3E2A17','#A8322A','Crimson Text',600,48),
 perilla=lambda x,y,on:f'<circle cx="{x}" cy="{y}" r="28" fill="{"#A8322A" if on else "#f3e6c6"}" stroke="{SE}" stroke-width="2"/>',
 perIco='#3E2A17',perIcoOn='#f9efd6',cartel=lambda x,y:f'<rect x="{x-37}" y="{y-37}" width="74" height="74" fill="#A8322A"/>',flecha='#f9efd6')
