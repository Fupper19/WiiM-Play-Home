# SPDX-License-Identifier: GPL-3.0-or-later
"""Local playlist/artwork, portable radio backups and official project release checks."""
import io, json, re
from pathlib import Path
from urllib.parse import urlsplit
from urllib.request import Request, urlopen
from local_music import audio_files, folder_files

REPO='https://github.com/Fupper19/WiiM-Play-Home'
API='https://api.github.com/repos/Fupper19/WiiM-Play-Home/releases?per_page=100'
THEMES={'mint':('#55e6c6','#23574b','#83f4db'), 'blue':('#69baff','#23465e','#a6d8ff'), 'purple':('#c2a0ff','#47365e','#e0cfff')}

def version_tuple(s):
    m=re.fullmatch(r'v?(\d+)\.(\d+)\.(\d+)',str(s))
    if not m: raise ValueError('Invalid release version')
    return tuple(map(int,m.groups()))

def release_asset(data, current):
    tag=data['tag_name']
    if data.get('draft') or data.get('prerelease') or version_tuple(tag)<=version_tuple(current): return None
    version=tag.lstrip('v')
    for asset in data.get('assets',[]):
        name=asset.get('name',''); url=asset.get('browser_download_url','')
        if re.fullmatch(r'wiimplay-home_'+re.escape(version)+r'-\d+_all\.deb',name) and url==f'{REPO}/releases/download/{tag}/{name}':
            return (version,url)
    raise ValueError('No matching DEB release asset')

def select_release(data,current):
    matches=[]
    for row in data:
        if not re.fullmatch(r'v\d+\.\d+\.\d+',row.get('tag_name','')): continue
        try: asset=release_asset(row,current)
        except ValueError: continue
        if not asset: continue
        version,url=asset
        item=next(x for x in row['assets'] if x.get('browser_download_url')==url)
        matches.append((version,url,item.get('digest') or '',item.get('size',0)))
    return max(matches,key=lambda r:version_tuple(r[0]),default=None)

def latest_release(current):
    req=Request(API,headers={'Accept':'application/vnd.github+json','User-Agent':'HomeAudioPlayer-Linux'})
    with urlopen(req,timeout=10) as r:
        raw=r.read(8000001)
    if len(raw)>8000000: raise ValueError('Release response too large')
    return select_release(json.loads(raw),current)

def download_update(release):
    import hashlib, subprocess, tempfile
    version,url,digest,size=release
    name=url.rsplit('/',1)[1]
    if not re.fullmatch(r'wiimplay-home_'+re.escape(version)+r'-\d+_all\.deb',name) or url!=f'{REPO}/releases/download/v{version}/{name}':
        raise ValueError('Invalid DEB')
    if not re.fullmatch('sha256:[a-f0-9]{64}',digest) or not 1<=size<=80000000: raise ValueError('SHA-256 / size')
    with urlopen(Request(url,headers={'User-Agent':'HomeAudioPlayer-Linux'}),timeout=30) as r:
        if urlsplit(r.geturl()).scheme!='https': raise ValueError('HTTPS')
        data=r.read(size+1)
    if len(data)!=size or 'sha256:'+hashlib.sha256(data).hexdigest()!=digest: raise ValueError('SHA-256')
    folder=Path.home()/'.cache'/'wiimplay-home'
    folder.mkdir(mode=0o700,parents=True,exist_ok=True)
    file=Path(tempfile.mkdtemp(dir=folder))/name
    file.write_bytes(data)
    for field,expected in [('Package','wiimplay-home'),('Version',name.split('_')[1]),('Architecture','all')]:
        if subprocess.check_output(['dpkg-deb','-f',str(file),field],text=True).strip()!=expected:
            file.unlink()
            raise ValueError('Invalid DEB '+field)
    return file

def dropped_audio(paths):
    found=[]
    for p in paths:
        path=Path(p)
        if path.is_dir(): found.extend(folder_files(path))
        else: found.extend(audio_files([path]))
    return audio_files(found)

def radio_backup(data):
    if isinstance(data,dict): data=data.get('radio')
    if not isinstance(data,list) or len(data)>10000: raise ValueError('Invalid radio backup')
    result=[]; seen=set()
    for row in data:
        if not isinstance(row,(tuple,list)) or len(row)!=2 or not all(isinstance(s,str) for s in row): raise ValueError('Invalid radio entry')
        name,url=row; p=urlsplit(url)
        if not name.strip() or len(name)>300 or len(url)>4096 or p.scheme not in ('http','https') or not p.hostname or p.username or p.password or any(ord(c)<32 for c in url): raise ValueError('Invalid radio URL/name')
        if url not in seen: result.append([name,url]); seen.add(url)
    return result

def folder_cover(path,size):
    from PIL import Image, ImageOps
    path=Path(path)
    def decode(source):
        with Image.open(source) as im:
            if im.width*im.height>24_000_000: return None
            return ImageOps.contain(im.convert('RGB'),(size,size),Image.Resampling.LANCZOS)
    # Embedded front cover takes precedence when present.
    try:
        from mutagen import File
        audio=File(path); tags=audio.tags or {}; pictures=getattr(audio,'pictures',[])
        blobs=[p.data for p in sorted(pictures,key=lambda p:p.type!=3)]
        blobs.extend(v.data for v in tags.values() if getattr(v,'FrameID','')=='APIC')
        blobs.extend(tags.get('covr',[]))
        for blob in blobs:
            if len(blob)<=12_000_000:
                try:
                    im=decode(io.BytesIO(blob))
                    if im is not None: return im
                except Exception: pass
    except Exception: pass
    try:
        candidates=[p for p in path.parent.iterdir() if p.is_file() and p.suffix.lower() in ('.jpg','.jpeg','.png','.webp','.gif')]
        priorities={'cover':0,'folder':1,'front':2,'album':3,'albumart':4,'artwork':5}
        candidates.sort(key=lambda p:(priorities.get(p.stem.casefold(),99),p.name.casefold()))
        for p in candidates[:30]:
            try:
                if p.stat().st_size<=12_000_000:
                    im=decode(p)
                    if im is not None: return im
            except Exception: pass
    except OSError: pass
    return None
