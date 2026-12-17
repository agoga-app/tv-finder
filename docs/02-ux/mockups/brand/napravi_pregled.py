import sys
from PIL import Image, ImageDraw, ImageFont
src, out = sys.argv[1], sys.argv[2]
wm = Image.open(src+'/logo-agoga-belo.png').convert('RGBA')
wm = wm.crop(wm.getbbox())            # 418x81, znak se ne menja, samo se skalira
def scaled(w):
    h = round(wm.height*w/wm.width); return wm.resize((w,h), Image.LANCZOS)
def font(sz):
    for f in ['C:/Windows/Fonts/segoeui.ttf','C:/Windows/Fonts/arial.ttf']:
        try: return ImageFont.truetype(f, sz)
        except OSError: pass
    return ImageFont.load_default()
# 1) Banner 320x180 px (xhdpi)
b = Image.new('RGBA',(320,180),(0,0,0,255))
w = scaled(208); x=(320-w.width)//2; y=50
b.alpha_composite(w,(x,y))
d = ImageDraw.Draw(b); f = font(26); t='TV Finder'
tw = d.textlength(t,font=f); d.text(((320-tw)/2, y+w.height+18), t, font=f, fill=(226,227,226,255))
b.convert('RGB').save(out+'/banner-320x180.png')
b.resize((640,360),Image.NEAREST).convert('RGB').save(out+'/banner-320x180-uvecano-2x.png')
# 2) Adaptive icon, xxxhdpi: 108dp = 432 px, safe zone 66dp = 264 px krug
S=432
bg = Image.new('RGBA',(S,S),(0,0,0,255)); bg.convert('RGB').save(out+'/ikona-background-432.png')
fg = Image.new('RGBA',(S,S),(0,0,0,0)); w = scaled(224)
fg.alpha_composite(w,((S-w.width)//2,(S-w.height)//2)); fg.save(out+'/ikona-foreground-432.png')
# pregled: krug i zaobljeni kvadrat, plus vodič sigurne zone
def masked(shape):
    full = bg.copy(); full.alpha_composite(fg)
    inset = 72  # sistem prikazuje srednjih 72dp od 108dp
    full = full.crop((inset//1*0+ (S-288)//2, (S-288)//2, (S+288)//2, (S+288)//2))
    m = Image.new('L',full.size,0); dm=ImageDraw.Draw(m)
    if shape=='krug': dm.ellipse((0,0,287,287),fill=255)
    else: dm.rounded_rectangle((0,0,287,287),radius=56,fill=255)
    o = Image.new('RGBA',full.size,(0,0,0,0)); o.paste(full,(0,0),m); return o
sheet = Image.new('RGBA',(1400,560),(14,17,22,255)); d=ImageDraw.Draw(sheet); f=font(22)
guide = bg.copy(); guide.alpha_composite(fg); g=ImageDraw.Draw(guide)
g.ellipse(((S-264)//2,(S-264)//2,(S+264)//2,(S+264)//2),outline=(255,201,77,255),width=2)
g.rectangle(((S-288)//2,(S-288)//2,(S+288)//2,(S+288)//2),outline=(120,120,120,255),width=1)
sheet.alpha_composite(guide,(30,60)); d.text((30,20),'Adaptive 108dp: zuto = sigurna zona 66dp',font=f,fill=(230,230,230))
sheet.alpha_composite(masked('krug'),(500,100)); d.text((500,60),'maska: krug',font=f,fill=(230,230,230))
sheet.alpha_composite(masked('squircle'),(830,100)); d.text((830,60),'maska: zaobljeni kvadrat',font=f,fill=(230,230,230))
small = masked('krug').resize((48,48),Image.LANCZOS); sheet.alpha_composite(small,(1180,160)); d.text((1150,120),'48 px',font=f,fill=(230,230,230))
sheet.convert('RGB').save(out+'/ikona-pregled.png')
# 3) Banner u redu aplikacija (kontekst)
row = Image.new('RGBA',(1100,260),(30,34,40,255)); d=ImageDraw.Draw(row)
for i in range(3):
    x=40+i*350; 
    if i==1:
        bb=b.copy(); row.alpha_composite(bb,(x,40)); d.rectangle((x-4,36,x+324,224),outline=(255,255,255,255),width=3)
    else: d.rounded_rectangle((x,40,x+320,220),radius=8,fill=(70,76,86,255))
row.convert('RGB').save(out+'/banner-u-redu-aplikacija.png')
print('ok')
