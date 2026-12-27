import sys
from PIL import Image,ImageDraw,ImageFilter,ImageFont
N=1728; U=N/108
def lerp(a,b,t): return tuple(round(x+(y-x)*t) for x,y in zip(a,b))
small=Image.new('RGB',(108,108))
for y in range(108):
    for x in range(108): small.putpixel((x,y),lerp((26,92,162),(3,12,30),min(1,(x+y)/216)))
bg=small.resize((N,N),Image.BICUBIC).convert('RGBA')
gx,gy,R=77*U,31*U,70*U
cone=Image.new('RGBA',(N,N)); c=ImageDraw.Draw(cone)
for k in range(80,0,-1):
    r=R*k/80; c.pieslice([gx-r,gy-r,gx+r,gy+r],117,161,fill=(99,179,255,int(235*(1-k/80)**0.8+14)))
layer=Image.new('RGBA',(N,N)); d=ImageDraw.Draw(layer)
for line in ([(0,33),(30,33),(30,22),(52,22),(52,0)],[(0,80),(26,80),(26,108)],[(108,70),(83,70),(83,84),(68,84),(68,108)]):
    d.line([(x*U,y*U) for x,y in line],fill=(99,179,255,130),width=int(1.2*U),joint='curve')
bg=Image.alpha_composite(Image.alpha_composite(bg,cone),layer)
r=3*U; ImageDraw.Draw(bg).ellipse([gx-r,gy-r,gx+r,gy+r],fill=(234,244,255,255))
font=ImageFont.truetype('/usr/share/fonts/truetype/google-fonts/ofl/roboto/Roboto[wdth,wght].ttf',int(62*U)); font.set_variation_by_axes([900,75])
fg=Image.new('RGBA',(N,N)); f=ImageDraw.Draw(fg); b=f.textbbox((0,0),'2',font=font); x=(N-(b[2]-b[0]))/2-b[0]-3*U; y=(N-(b[3]-b[1]))/2-b[1]+1*U
sh=Image.new('RGBA',(N,N)); ImageDraw.Draw(sh).text((x+0.8*U,y+1.4*U),'2',font=font,fill=(2,8,20,210)); fg=Image.alpha_composite(fg,sh.filter(ImageFilter.GaussianBlur(1.6*U)))
ImageDraw.Draw(fg).text((x,y),'2',font=font,fill=(234,244,255,255))
bg.convert('RGB').resize((432,432),Image.LANCZOS).save('res/drawable-nodpi/icon_background.png'); fg.resize((432,432),Image.LANCZOS).save('res/drawable-nodpi/icon_foreground.png')
full=Image.alpha_composite(bg,fg).crop((int(18*U),int(18*U),int(90*U),int(90*U)))
m=Image.new('L',full.size,0); ImageDraw.Draw(m).ellipse([0,0,full.width-1,full.height-1],fill=255); full.putalpha(m)
for n,q in (('m',48),('h',72),('xh',96),('xxh',144),('xxxh',192)): full.resize((q,q),Image.LANCZOS).save(f'res/mipmap-{n}dpi/icon.png')
o=Image.new('RGB',(620,260),(40,40,44))
for q,p in ((220,(20,20)),(72,(280,94)),(48,(380,106))):
    t=full.resize((q,q),Image.LANCZOS); o.paste(t,p,t)
o.save('/tmp/icon.png')
