# SPDX-License-Identifier: GPL-3.0-or-later
"""Radio track parsing and optional cover lookup. No audio is sent."""
import io, json, re, threading, time, urllib.parse, urllib.request
from datetime import datetime
import html, os
from PIL import Image, ImageOps

def clean(value):
    return ' '.join(str(value or '').split())[:220]

def song(station,title,artist):
    title,artist=html.unescape(clean(title)),html.unescape(clean(artist))
    names={norm(station),norm(station.removeprefix('DR '))}
    if station.startswith('DR P4'): names.update({'drp4','p4'})
    if norm(artist) in names: artist=''
    title=re.sub(r"^StreamTitle=['\"]|['\"];?$", '',title,flags=re.I) if title.lower().startswith('streamtitle=') else title
    title=re.sub(r'^(?:nu spiller vi|nu spilles|lige nu(?: på (?:DR )?P[1-8])?|now playing)\s*:\s*','',title,flags=re.I)
    parts=re.split(r'\s+[-–—|]\s+|\s*\|\s*',title)
    while parts and norm(parts[0]) in names: parts.pop(0)
    while parts and norm(parts[-1]) in names: parts.pop()
    title=' - '.join(parts)
    if len(parts)>=2 and (not artist or norm(artist)==norm(parts[0])):
        artist,title=parts[0],' - '.join(parts[1:])
    elif len(parts)==2 and norm(artist)==norm(parts[1]): title=parts[0]
    elif not artist and station.startswith('DR '):
        pair=re.split(r'\s+med\s+',title,maxsplit=1,flags=re.I)
        if len(pair)==2: title,artist=pair
    return clean(artist),clean(title)

def stream_song(station,meta):
    best=('','')
    for key in ('icy-title','streamtitle','stream-title','title','media-title'):
        if not meta.get(key): continue
        result=song(station,meta[key],meta.get('artist',''))
        if all(result): return result
        if not best[1]: best=result
    return best

def norm(s):
    return ''.join(c for c in clean(s).casefold() if c.isalnum())

lock=threading.Lock()
last=0.
def get(url,limit):
    req=urllib.request.Request(url,headers={'User-Agent':'HomeAudioPlayer/0.16.1 (https://github.com/Fupper19/WiiM-Play-Home)'})
    if url.startswith('https://api.dr.dk/radio/') and os.getenv('DR_RADIO_API_KEY'): req.add_header('x-apikey',os.environ['DR_RADIO_API_KEY'])
    with urllib.request.urlopen(req,timeout=4) as resp:
        data=resp.read(limit+1)
        if len(data)>limit: raise ValueError('Size')
        return data

def musicbrainz(artist,title):
    global last
    if not norm(artist) or not norm(title) or '://' in artist+title: return None
    def quote(s): return s.replace('\\',' ').replace('"',' ')
    q='recording:"'+quote(title)+'" AND artist:"'+quote(artist)+'"'
    with lock:
        time.sleep(max(0,last+1.1-time.monotonic()))
        last=time.monotonic()
        result=json.loads(get('https://musicbrainz.org/ws/2/recording/?'+urllib.parse.urlencode(dict(query=q,fmt='json',limit=6)),1500000))
    releases=[]
    for row in result.get('recordings',[]):
        credits=row.get('artist-credit',[])
        names=[a.get('name','') for a in credits]
        names.append(''.join(a.get('name','')+a.get('joinphrase','') for a in credits))
        if norm(row.get('title'))!=norm(title) or not any(norm(a)==norm(artist) for a in names): continue
        for rel in row.get('releases',[]):
            key=rel.get('id','')
            if re.fullmatch('[a-f0-9-]{36}',key) and rel.get('status','Official')=='Official':
                releases.append((rel.get('release-group',{}).get('primary-type')!='Album',key))
    for key in list(dict.fromkeys(k for _,k in sorted(releases,key=lambda x:x[0])))[:3]:
        try: return decode(get('https://coverartarchive.org/release/'+key+'/front-250',2500000))
        except Exception: continue
    return None

def decode(data):
    with Image.open(io.BytesIO(data)) as im:
        if im.width*im.height>16000000: raise ValueError('Size')
        cover=im.convert('RGBA')
        cover.thumbnail((600,600),Image.Resampling.LANCZOS)
        return cover

def simple(value):
    value=re.sub(r'\s*(?:\(|\[|-)?\s*(?:feat\.? |ft\.? |radio edit|remaster(?:ed)?\b).*$', '',value,flags=re.I)
    return norm(value)

def store_cover(artist,title):
    params=urllib.parse.urlencode(dict(term=artist+' '+title,country='DK',entity='song',limit=12))
    rows=json.loads(get('https://itunes.apple.com/search?'+params,800000)).get('results',[])
    for row in rows:
        a,t=row.get('artistName',''),row.get('trackName','')
        if not simple(artist) or not simple(title): continue
        if (simple(a),simple(t)) not in ((simple(artist),simple(title)),(simple(title),simple(artist))): continue
        url=row.get('artworkUrl100','')
        u=urllib.parse.urlsplit(url)
        if u.scheme=='https' and (u.hostname or '').endswith('.mzstatic.com'):
            large=re.sub(r'/100x100bb(?=\.)','/600x600bb',url)
            if large!=url:
                try: return decode(get(large,2500000))
                except Exception: pass
            return decode(get(url,1500000))
    return None

covers={}
def lookup(artist,title):
    if not norm(artist) or not norm(title) or '://' in artist+title: return None
    key=(artist,title)
    if key in covers: return covers[key]
    failed=True
    for provider in (store_cover,musicbrainz):
        try:
            image=provider(artist,title)
            failed=False
            if image is not None:
                if len(covers)>=48: covers.pop(next(iter(covers)),None)
                covers[key]=image
                return image
        except Exception: continue
    if failed: raise OSError('Cover lookup unavailable')
    return None

DR='https://api.dr.dk/radio/v5'
# Public DR channel identifiers, keyed by ICY stream path.
known={"A03":"urn:dr:radio:channel:5fa156d1da351264f87b462d","A04":"urn:dr:radio:channel:5fa156d2da351264f87b4633","A05":"urn:dr:radio:channel:5fa156d2da351264f87b4634","A08":"urn:dr:radio:channel:5fa156d3da351264f87b4651","A29":"urn:dr:radio:channel:5fa156d2da351264f87b463e","A22":"urn:dr:radio:channel:5fa156d1da351264f87b4631"}
channels={}
def dr_channel(station,url):
    if station in channels: return channels[station]
    stream=urllib.parse.urlsplit(url).path.split('/')[-1][:3]
    if stream in known: return known[stream]
    doc=json.loads(get(DR+'/channels',5000000))
    found={}
    for parent in doc if isinstance(doc,list) else doc.get('items',[]):
        for c in [parent]+(parent.get('districts') or []):
            uid=str(c.get('id',''))
            if not re.fullmatch(r'[A-Za-z0-9:_-]+',uid): continue
            for asset in c.get('audioAssets') or []:
                if urllib.parse.urlsplit(asset.get('url') or '').path.split('/')[-1][:3]==stream:
                    channels[station]=uid
                    return uid
            slug=norm(c.get('slug','')).removeprefix('dr')
            target=norm(station).removeprefix('dr')
            if (slug==target and not parent.get('districts')) or (target=='p4københavn' and slug in ('p4kobenhavn','p4koebenhavn')): found[station]=uid
    channels.update(found)
    return channels.get(station)

def dr_track(station,url):
    uid=dr_channel(station,url)
    if not uid: return None
    data=json.loads(get(DR+'/indexpoints/live/'+uid,2500000))
    now=time.time()-7
    active=[]
    for row in data.get('items',[]):
        if row.get('type')!='Track': continue
        try:
            start=datetime.fromisoformat(row['playedTime'].replace('Z','+00:00')).timestamp()
            end=start+float(row['durationMilliseconds'])/1000
        except (ValueError,TypeError,KeyError,AttributeError): continue
        if not start<=now<end: continue
        artist=clean(row.get('description'))
        if row.get('classical') or not artist:
            credits=[clean(r.get('name')) for r in row.get('roles') or [] if norm(r.get('role')) in ('composer','komponist','artist','hovedkunstner')]
            if credits: artist=credits[0]
        if artist and row.get('title'): active.append((start,artist,clean(row['title']),end+7))
    return max(active)[1:] if active else None
