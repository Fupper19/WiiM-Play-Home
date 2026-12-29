#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Home Audio Player: independent Python frontend by HDUUS in collaboration with ChatGPT.
# Original WiiM Play project: Copyright (C) 2024 ShumaTech (Scott Shumate).
# Frontend introduced in 0.3; attribution and radio catalog updated 2026-12-20.
"""Independent WiiM controller for Linux; uses local HTTP and UPnP APIs."""
import sys, webbrowser, io, math, base64, ipaddress, json, os, queue, re, socket, ssl, subprocess, threading, time, urllib.parse as U, urllib.request as R, xml.etree.ElementTree as ET
from pathlib import Path
import tkinter as tk
from tkinter import ttk, messagebox, simpledialog, filedialog
from concurrent.futures import ThreadPoolExecutor
from local_music import MusicServer, audio_files, folder_files, route_address, AUDIO_TYPES, duration_ms

from spectrum import Spectrum, meters
from pc_player import PCPlayer, system_volume
from i18n import tr, set_language, LANGUAGES
import i18n
import nowplaying
from extras import THEMES, download_update, latest_release, dropped_audio, radio_backup, folder_cover, REPO

VERSION = '0.18.0'
SIDEBAR_WIDTH = 240
MAIN_ART_SIZE = 328
PC_OUTPUT = 'Denne pc – højttalere / hovedtelefoner'
CREDITS = 'Oprindelig udvikler: Scott Shumate (ShumaTech)'
CONTRIBUTORS = 'Videreudviklet af HDUUS i samarbejde med ChatGPT'
LICENSE_NAME = 'GNU GPL v3 eller nyere (GPL-3.0-or-later)'
UPSTREAM = 'https://github.com/shumatech/wiimplay'


# Public live-stream URLs; see README-DANSK.md for sources.
# Built-in stations are independent of the user's saved favorites.
DANISH_RADIO = (
    ('DR P1', 'Nyheder og debat', 'https://live-icy.dr.dk/A/A03H.mp3'),
    ('DR P2', 'Klassisk', 'https://live-icy.dr.dk/A/A04H.mp3'),
    ('DR P3', 'Pop og aktualitet', 'https://live-icy.dr.dk/A/A05H.mp3'),
    ('DR P4 Syd', 'Lokalradio', 'https://live-icy.dr.dk/A/A12H.mp3'),
    ('DR P4 København', 'Lokalradio', 'https://live-icy.dr.dk/A/A08H.mp3'),
    ('DR P5', 'Musik og nostalgi', 'https://live-icy.dr.dk/A/A25H.mp3'),
    ('DR P6 Beat', 'Alternativ musik', 'https://live-icy.dr.dk/A/A29H.mp3'),
    ('DR P8 Jazz', 'Jazz', 'https://live-icy.dr.dk/A/A22H.mp3'),
    ('RADIO IIII', 'Nyheder og debat', 'https://netradio.radio4.dk/radio4'),
    ('Radio Als', 'Lokalradio / Sønderborg', 'https://stream.maxpop.dk/radioals'),
    ('NOVA', 'Pop og hits', 'https://live-bauerdk.sharp-stream.com/nova128.mp3'),
    ('Radio 100', 'Pop og hits', 'https://live-bauerdk.sharp-stream.com/radio100_dk_mp3'),
    ('Radio Soft', 'Rolig musik', 'https://live-bauerdk.sharp-stream.com/radiosoft_dk_mp3'),
    ('Pop FM', 'Pop og klassiske hits', 'https://live-bauerdk.sharp-stream.com/popfm_dk_mp3'),
    ('myROCK', 'Rock', 'https://live-bauerdk.sharp-stream.com/myrock.mp3'),
    ('Classic Rock', 'Rock', 'https://netradio.classicfm.dk/classicrock'),
    ('Classic FM', 'Klassiske hits', 'https://netradio.classicfm.dk/cla12a'),
    ('Skala FM', 'Pop og hits', 'https://netradio.skala.fm/ska8d'),
    ('Julekanalen', 'Julemusik', 'https://netradio.julekanalen.dk/julekanalen'),
)

# Country-specific direct streams, not web player or playlist URLs.
WORLD_RADIO = {
    'SE': (
        ('SR P1', 'Nyheder og debat', 'https://live1.sr.se/p1-mp3-96'),
        ('SR P2', 'Klassisk og jazz', 'https://live1.sr.se/p2-mp3-96'),
        ('SR P3', 'Pop og hits', 'https://live1.sr.se/p3-mp3-96'),
        ('SR P4 Göteborg', 'Lokalradio', 'https://live1.sr.se/p4gbg-mp3-96'),
        ('SR P4 Plus', 'Musik og nostalgi', 'https://live1.sr.se/p4plus-mp3-96'),
        ('SR P3 Din gata', 'Hiphop', 'https://live1.sr.se/dingata-mp3-96'),
    ),
    'NO': (
        ('NRK Nyheter', 'Nyheder', 'https://lyd.nrk.no/icecast/mp3/high/s0w7hwn47m/nyheter'),
        ('NRK P1 Sogn og Fjordane', 'Lokalradio', 'https://lyd.nrk.no/icecast/mp3/high/s0w7hwn47m/p1_dk7'),
    ),
    'DE': (
        ('Deutschlandfunk', 'Nyheder og debat', 'https://st01.sslstream.dlf.de/dlf/01/128/mp3/stream.mp3?aggregator=web'),
        ('1LIVE', 'Pop og hits', 'https://wdr-1live-live.icecastssl.wdr.de/wdr/1live/live/mp3/128/stream.mp3'),
        ('WDR 3', 'Klassisk og kultur', 'https://wdr-wdr3-live.icecastssl.wdr.de/wdr/wdr3/live/mp3/128/stream.mp3'),
        ('WDR 4', 'Klassiske hits', 'https://wdr-wdr4-live.icecastssl.wdr.de/wdr/wdr4/live/mp3/128/stream.mp3'),
        ('WDR 5', 'Nyheder og kultur', 'https://wdr-wdr5-live.icecastssl.wdr.de/wdr/wdr5/live/mp3/128/stream.mp3'),
        ('COSMO', 'Verdensmusik', 'https://wdr-cosmo-live.icecastssl.wdr.de/wdr/cosmo/live/mp3/128/stream.mp3'),
    ),
    'GB': (
        ('Radio Caroline', 'Rock og klassiske hits', 'https://stream.radiocaroline.net/rc128/;'),
    ),
    'FR': (
        ('France Inter', 'Nyheder og kultur', 'https://icecast.radiofrance.fr/franceinter-midfi.mp3?id=openapi'),
        ('franceinfo', 'Nyheder', 'https://icecast.radiofrance.fr/franceinfo-midfi.mp3?id=openapi'),
        ('France Musique', 'Klassisk og jazz', 'https://icecast.radiofrance.fr/francemusique-midfi.mp3?id=openapi'),
        ('France Culture', 'Kultur og debat', 'https://icecast.radiofrance.fr/franceculture-lofi.mp3?id=openapi'),
        ('FIP', 'Jazz og blandet musik', 'https://icecast.radiofrance.fr/fip-midfi.mp3?id=openapi'),
        ("Mouv'", 'Hiphop', 'https://icecast.radiofrance.fr/mouv-midfi.mp3?id=openapi'),
    ),
    'NL': (
        ('NPO Radio 1', 'Nyheder og sport', 'https://icecast.omroep.nl/radio1-sb-mp3'),
        ('NPO Radio 2', 'Pop og hits', 'https://icecast.omroep.nl/radio2-bb-mp3'),
    ),
    'CH': (
        ('Radio Swiss Pop', 'Pop og soft rock', 'https://stream.srg-ssr.ch/srgssr/rsp/mp3/128'),
        ('Radio Swiss Jazz', 'Jazz, soul og blues', 'https://stream.srg-ssr.ch/srgssr/rsj/mp3/128'),
        ('Radio Swiss Classic', 'Klassisk', 'https://stream.srg-ssr.ch/srgssr/rsc_de/mp3/128'),
    ),
    'US': (
        ('SomaFM Groove Salad', 'Chillout', 'https://ice.somafm.com/groovesalad'),
        ('SomaFM Drone Zone', 'Ambient', 'https://ice.somafm.com/dronezone'),
        ('SomaFM Secret Agent', 'Lounge', 'https://ice.somafm.com/secretagent'),
        ('SomaFM Groove Salad Classic', 'Chillout', 'https://ice.somafm.com/gsclassic'),
        ('SomaFM Space Station', 'Elektronisk', 'https://ice.somafm.com/spacestation'),
        ('SomaFM Lush', 'Rolig musik', 'https://ice.somafm.com/lush'),
    ),
}
COUNTRIES = {'DK':'Danmark','SE':'Sverige','NO':'Norge','DE':'Tyskland','GB':'Storbritannien','FR':'Frankrig','NL':'Nederlandene','CH':'Schweiz','US':'USA'}
RADIO_CATALOG = DANISH_RADIO + tuple(st for stations in WORLD_RADIO.values() for st in stations)
STATION_COUNTRY = {st[0]:code for code,stations in {'DK':DANISH_RADIO,**WORLD_RADIO}.items() for st in stations}
COUNTRY_FILTERS = ('Alle lande','Udlandet',*COUNTRIES.values())

def radio_country(name):
    return COUNTRIES.get(STATION_COUNTRY.get(name,''),'')

def radio_description(name):
    if name not in STATION_COUNTRY: return tr("Radio")
    return tr('Dansk radio') if STATION_COUNTRY.get(name)=='DK' else 'Radio • '+tr(radio_country(name))

def find_radio(query='', country='Alle lande'):
    words=query.casefold().split()
    return [(i,name,genre,url) for i,(name,genre,url) in enumerate(RADIO_CATALOG)
            if (country=='Alle lande' or (country=='Udlandet' and STATION_COUNTRY[name]!='DK') or country==radio_country(name))
            and all(word in (name+' '+genre+' '+radio_country(name)).casefold() for word in words)]

CTX = ssl._create_unverified_context()  # WiiM devices use local self-signed certificates
CFG = Path(os.environ.get('XDG_CONFIG_HOME', Path.home()/'.config'))/'wiimplay-home'/'settings.json'

def fetch(url, data=None, headers=None, timeout=4, limit=4_000_000):
    with R.urlopen(R.Request(url, data=data, headers=headers or {}), timeout=timeout, context=CTX if U.urlsplit(url).scheme=='https' and U.urlsplit(url).path=='/httpapi.asp' else None) as r:
        raw=r.read(limit+1)
        if len(raw)>limit: raise ValueError(tr('Svaret er for stort'))
        return raw

API_SCHEMES = {}
DEVICE_IDS = {}

def api_request(ip, cmd, scheme='https', timeout=4):
    raw=fetch(scheme+'://'+ip+'/httpapi.asp?command='+U.quote(cmd,safe=':'),timeout=timeout).decode('utf-8','replace').strip()
    try: return json.loads(raw)
    except ValueError: return raw

def api(ip, cmd):
    return api_request(ip,cmd,API_SCHEMES.get(ip,'https'))

def wiim_info(info):
    if not isinstance(info,dict): return False
    identity=' '.join(str(info.get(k,'')) for k in ('project','firmware','DeviceName','name','hardware','model','vendor')).lower()
    return ('wiim' in identity or 'linkplay' in identity) and any(k in info for k in ('uuid','firmware','project','wmrm_version'))

def probe(ip, timeout=1.5):
    # Detect protocol using read-only requests, never retry a playback/volume command.
    first=API_SCHEMES.get(ip,'https')
    for scheme in (first,'http' if first=='https' else 'https'):
        try:
            info=api_request(ip,'getStatusEx',scheme,timeout)
            if wiim_info(info):
                API_SCHEMES[ip]=scheme
                if info.get('uuid'): DEVICE_IDS[ip]=str(info['uuid'])
                return info
        except Exception: pass
    return None

def checked(ip,cmd):
    r=api(ip,cmd)
    if r!='OK' and not (isinstance(r,dict) and str(r.get('status','')).upper()=='OK'):
        raise RuntimeError(f"{tr('Enheden afviste kommandoen: ')}{str(r)[:150]}")
    return r

def group_members(ip):
    """Read confirmed followers, accepting both Linkplay response casings."""
    errors=[]
    for cmd in ('multiroom:getSlaveList','getSlaveList'):
        try:
            reply=api(ip,cmd)
            if not isinstance(reply,dict): raise ValueError(tr('Uventet gruppesvar'))
            data={str(k).lower():v for k,v in reply.items()}
            rows=data.get('slave_list')
            if rows is None and str(data.get('slaves',''))=='0': rows=[]
            if not isinstance(rows,list): raise ValueError(tr('Gruppeliste mangler'))
            members={}
            for row in rows:
                if not isinstance(row,dict): raise ValueError(tr('Ugyldig gruppeliste'))
                row={str(k).lower():v for k,v in row.items()}
                addr=str(ipaddress.IPv4Address(row['ip']))
                if addr==ip: continue
                members[addr]=row
            if num(data.get('slaves'),len(members))>len(members): raise ValueError(tr('Ufuldstændig gruppeliste'))
            return members
        except Exception as e: errors.append(str(e))
    raise RuntimeError(tr('Kan ikke læse gruppen: ')+errors[-1])


def group_state(ip):
    info=probe(ip)
    if not info: raise RuntimeError(tr('WiiM svarer ikke på ')+ip)
    if str(info.get('group','0'))=='1':
        nested=info.get('multiroom'); nested=nested if isinstance(nested,dict) else {}
        return {'follower':True,'master':info.get('master_ip') or nested.get('master_ip') or '', 'members':{},'info':info}
    return {'follower':False,'master':ip,'members':group_members(ip),'info':info}


def wait_group(ip,predicate,timeout=15):
    deadline=time.monotonic()+timeout
    while True:
        try:
            members=group_members(ip)
            if predicate(members): return members
        except Exception: pass
        if time.monotonic()>=deadline: return None
        time.sleep(1)


def join_room(master, follower):
    if master==follower: raise ValueError(tr('Vælg to forskellige WiiM-enheder'))
    state=group_state(master)
    if state['follower']: raise RuntimeError(tr('Vælg gruppens hovedenhed først'))
    if follower in state['members']: return state['members']
    other=group_state(follower)
    if other['follower'] or other['members']:
        raise RuntimeError(tr('Enheden er allerede i en anden gruppe. Opløs eller forlad den gruppe først.'))
    uuid=str(state['info'].get('uuid',''))
    commands=[]
    if re.fullmatch(r'[A-Za-z0-9_-]+',uuid): commands.append(f'multiroom:JoinGroup:IP={master}:uuid={uuid}')
    commands.extend((f'ConnectMasterAp:JoinGroupMaster:eth{master}:wifi0.0.0.0',f'ConnectMasterAp:JoinGroupMaster:eth{master}'))
    for cmd in commands:
        try: checked(follower,cmd)
        except Exception:
            # A request can time out after taking effect. Check before retrying.
            result=wait_group(master,lambda m:follower in m,timeout=3)
        else: result=wait_group(master,lambda m:follower in m)
        if result is not None: return result
    raise RuntimeError(tr('WiiM bekræftede ikke gruppen. Opdatér status og kontrollér firmware/netværk.'))


def remove_room(master,follower):
    state=group_state(master)
    if state['follower']: raise RuntimeError(tr('Vælg gruppens hovedenhed først'))
    if follower not in state['members']: return state['members']
    # Ask the specific follower to leave rather than risking removal of all followers.
    if probe(follower):
        for cmd in ('multiroom:LeaveGroup','ConnectMasterAp:JoinGroupMaster:eth0'):
            try: checked(follower,cmd)
            except Exception: timeout=3
            else: timeout=12
            result=wait_group(master,lambda m:follower not in m,timeout=timeout)
            if result is not None: return result
    raise RuntimeError(tr('Kunne ikke bekræfte at enheden forlod gruppen. Prøv den officielle app.'))


def disband_rooms(master):
    state=group_state(master)
    if state['follower']: raise RuntimeError(tr('Vælg gruppens hovedenhed først'))
    if not state['members']: return {}
    checked(master,'multiroom:Ungroup')
    result=wait_group(master,lambda m:not m)
    if result is None: raise RuntimeError(tr('WiiM bekræftede ikke opløsningen. Opdatér status.'))
    return result


def localtag(tag): return tag.rsplit('}',1)[-1]
def child(el,key,default=''):
    return next((x.text or default for x in el if localtag(x.tag)==key),default)
def decoded(v):
    v=str(v or '')
    if len(v)%2==0 and v:
        try: return bytes.fromhex(v).decode('utf-8')
        except (ValueError,UnicodeError): pass
    return v

def num(v,default=0):
    try: return int(float(v))
    except (ValueError,TypeError): return default

def local_interfaces():
    """IPv4 interfaces on Linux, excluding loopback, tunnels and virtual containers."""
    result=[]
    try:
        data=json.loads(subprocess.check_output(['ip','-j','-4','addr','show','up'],timeout=3))
        for iface in data:
            if iface.get('ifname','').startswith(('lo','tun','tap','wg','docker','veth','br-')): continue
            for addr in iface.get('addr_info',[]):
                if addr.get('scope')=='global' and addr.get('local'):
                    result.append(ipaddress.IPv4Interface(f"{addr['local']}/{addr['prefixlen']}"))
    except (OSError,ValueError,subprocess.SubprocessError,KeyError): pass
    return result

def ssdp(st, seconds=3.0):
    targets=(st,) if isinstance(st,str) else st
    def listen(source):
        loc=set()
        try:
            with socket.socket(socket.AF_INET,socket.SOCK_DGRAM) as sock:
                sock.settimeout(.2)
                if source:
                    sock.bind((source,0)); sock.setsockopt(socket.IPPROTO_IP,socket.IP_MULTICAST_IF,socket.inet_aton(source))
                sock.setsockopt(socket.IPPROTO_IP,socket.IP_MULTICAST_TTL,2)
                def send():
                    for target in targets:
                        msg=('M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: "ssdp:discover"\r\nMX: 2\r\nST: '+target+'\r\n\r\n').encode()
                        sock.sendto(msg,('239.255.255.250',1900))
                send(); end=time.monotonic()+seconds; repeat=time.monotonic()+.7
                while time.monotonic()<end:
                    if repeat and time.monotonic()>=repeat: send(); repeat=None
                    try: raw,peer=sock.recvfrom(65535)
                    except socket.timeout: continue
                    for line in raw.decode(errors='replace').splitlines():
                        k,sep,v=line.partition(':'); value=v.strip()
                        if sep and k.lower()=='location':
                            u=U.urlsplit(value)
                            if u.scheme in ('http','https') and u.hostname==peer[0]: loc.add(value)
        except OSError: pass
        return loc
    sources=[str(i.ip) for i in local_interfaces()] or [None]
    with ThreadPoolExecutor(max_workers=min(8,len(sources))) as pool:
        return sorted(set().union(*pool.map(listen,sources)))

def describe(loc):
    root=ET.fromstring(fetch(loc)); base=child(root,'URLBase',loc)
    for d in root.iter():
        if localtag(d.tag)!='device': continue
        services={}
        for sl in d:
            if localtag(sl.tag)!='serviceList': continue
            for s in sl:
                typ=child(s,'serviceType'); services[typ]=U.urljoin(base,child(s,'controlURL'))
        yield {'base':base,'name':child(d,'friendlyName','Ukendt'),'model':child(d,'modelName'),'maker':child(d,'manufacturer'),'type':child(d,'deviceType'),'ip':U.urlsplit(loc).hostname,'services':services}

def renderer_from_ip(ip, info):
    services={}; model=info.get('project') or info.get('model') or 'WiiM'
    for port in (49152,59152):
        try:
            for d in describe(f'http://{ip}:{port}/description.xml'):
                if 'MediaRenderer' in d['type'] or any(':AVTransport:' in k for k in d['services']): services.update(d['services'])
            if services: break
        except Exception: pass
    return {'ip':ip,'name':info.get('DeviceName') or info.get('name') or model,'model':model,'maker':'WiiM/Linkplay','type':'MediaRenderer','services':services}

def discover(kind, deep=False):
    target='urn:schemas-upnp-org:device:'+kind+':1'
    targets=(target,'urn:schemas-upnp-org:service:AVTransport:1','upnp:rootdevice','ssdp:all') if kind=='MediaRenderer' else target
    locations=ssdp(targets)
    def inspect(loc):
        try: return list(describe(loc))
        except Exception: return []
    result={}
    with ThreadPoolExecutor(max_workers=12) as pool:
        for devices in pool.map(inspect,locations):
            for d in devices:
                if kind not in d['type'] and not (kind=='MediaRenderer' and any(':AVTransport:' in k for k in d['services'])): continue
                if kind=='MediaRenderer':
                    if not d['ip']: continue
                    known=any(x in (d['model']+' '+d['maker']+' '+d['name']).lower() for x in ('wiim','linkplay'))
                    info=probe(d['ip']) if d['ip'] not in API_SCHEMES else None
                    if not known and not info and d['ip'] not in API_SCHEMES: continue
                    if info:
                        d['name']=info.get('DeviceName') or d['name']; d['model']=info.get('project') or d['model']
                    key=d['ip']
                else: key=tuple(d['services'].values())
                if key in result: result[key]['services'].update(d['services'])
                else: result[key]=d
    if kind=='MediaRenderer' and (deep or not result):
        for d in scan_local(result): result[d['ip']]=d
    return list(result.values())

def scan_local(existing=()):
    # Bounded scan of directly attached private IPv4 networks, not the internet.
    hosts=set()
    for iface in local_interfaces():
        if not iface.ip.is_private or iface.ip.is_link_local: continue
        net=iface.network if iface.network.prefixlen>=24 else ipaddress.IPv4Network(f'{iface.ip}/24',strict=False)
        hosts.update(str(h) for h in net.hosts() if h!=iface.ip and str(h) not in existing)
        if len(hosts)>=508: break
    def test(ip):
        for port in (443,80):
            try:
                with socket.create_connection((ip,port),timeout=.25): pass
                info=probe(ip,timeout=1.2)
                if info: return renderer_from_ip(ip,info)
                return None
            except OSError: continue
        return None
    with ThreadPoolExecutor(max_workers=40) as pool:
        return [d for d in pool.map(test,sorted(hosts)[:508]) if d]

def station_match(status,meta):
    def normalized(v): return re.sub(r'[^a-z0-9æøå]+','',str(v).casefold())
    values=[]; urls=[]
    for obj in (status,meta):
        for k,v in obj.items():
            if not isinstance(v,str): continue
            v=decoded(v); key=k.lower()
            if 'uri' in key or 'url' in key:
                try:
                    u=U.urlsplit(v)
                    if u.scheme in ('http','https') and u.hostname: urls.append((u.hostname,u.path))
                except ValueError: pass
            if key in ('title','artist','album','station','stationname','radioname','sourcename','name'): values.append(v)
    for name,genre,url in RADIO_CATALOG:
        u=U.urlsplit(url)
        if (u.hostname,u.path) in urls: return name
        if any(normalized(v)==normalized(name) for v in values): return name
    return None

def station_image(name, size=164):
    """Offline, original station-name tiles; not official broadcaster artwork."""
    from PIL import Image,ImageDraw,ImageFont
    colors=['#a94824','#703f85','#35509a','#236b60','#236b60','#90612a','#7f3864','#355b79','#9d3c45','#23696e','#245d9b','#ab4232','#487d92','#955478','#6e4957','#804e29','#296a65','#345ea0','#a13b45']
    index=next((i for i,st in enumerate(RADIO_CATALOG) if st[0]==name),0)
    im=Image.new('RGB',(size,size),'#102b2b'); draw=ImageDraw.Draw(im); pad=max(1,size//18)
    draw.rounded_rectangle((pad,pad,size-pad-1,size-pad-1),radius=size//8,fill=colors[index%len(colors)])
    lines=name.split(); lines=[' '.join(lines[:2]),' '.join(lines[2:])] if len(lines)>2 else ([name] if len(name)<=9 else lines)
    lines=[x for x in lines if x]; fs=max(9,int(size*.23))
    while True:
        try: font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',fs)
        except OSError: font=ImageFont.load_default(); break
        if max(draw.textlength(x,font=font) for x in lines)<=size-4*pad or fs<=8: break
        fs-=1
    step=fs+max(2,size//30); y=size/2-(len(lines)-1)*step/2
    for line in lines: draw.text((size/2,y),line,font=font,fill='white',anchor='mm'); y+=step
    return im

def soap(device, service, action, args):
    typ,url=next((k,v) for k,v in device['services'].items() if ':'+service+':' in k)
    ns='http://schemas.xmlsoap.org/soap/envelope/'
    env=ET.Element('{'+ns+'}Envelope',{'{'+ns+'}encodingStyle':'http://schemas.xmlsoap.org/soap/encoding/'})
    body=ET.SubElement(env,'{'+ns+'}Body'); act=ET.SubElement(body,'{'+typ+'}'+action)
    for k,v in args.items(): ET.SubElement(act,k).text=str(v)
    return ET.fromstring(fetch(url,ET.tostring(env,encoding='utf-8',xml_declaration=True),{'Content-Type':'text/xml; charset="utf-8"','SOAPAction':'"'+typ+'#'+action+'"'}))

def browse(server,oid,with_art=False):
    result=[]; start=0
    while True:
        root=soap(server,'ContentDirectory','Browse',{'ObjectID':oid,'BrowseFlag':'BrowseDirectChildren','Filter':'*','StartingIndex':start,'RequestedCount':100,'SortCriteria':''})
        vals={localtag(x.tag):x.text for x in root.iter()}; count=num(vals.get('NumberReturned')); total=num(vals.get('TotalMatches'))
        if vals.get('Result'):
            for x in ET.fromstring(vals['Result']):
                folder=localtag(x.tag)=='container'; title=child(x,'title','Ukendt'); artist=child(x,'artist')
                artist=artist or child(x,'creator')
                base=server.get('base') or next((v for k,v in server.get('services',{}).items() if ':ContentDirectory:' in k),'')
                audio=[]; images=[]; covers=[]
                for r in x:
                    tag=localtag(r.tag)
                    if not r.text or tag not in ('albumArtURI','res'): continue
                    mime=r.get('protocolInfo','').lower()
                    if tag=='albumArtURI': covers.append(r.text.strip())
                    elif 'image/' in mime: images.append(r.text.strip())
                    elif 'audio/' in mime or child(x,'class').startswith('object.item.audioItem'):
                        link=U.urljoin(base,r.text.strip())
                        if U.urlsplit(link).scheme in ('http','https'): audio.append(link)
                if folder or audio:
                    url=audio[0] if audio else ''
                    item=(title,artist,folder,x.get('id',''),url)
                    if with_art:
                        links=[]
                        for raw in covers+images:
                            for origin in (base,url):
                                try:
                                    link=U.urljoin(origin,raw).replace(' ','%20')
                                    parts=U.urlsplit(link)
                                    if parts.scheme in ('http','https') and parts.hostname and not parts.username and link not in links: links.append(link)
                                except ValueError: continue
                        item+=(child(x,'album'),tuple(links))
                    result.append(item)
        start+=count
        if not count or start>=total or start>=5000: break
    return result

def fmt(ms):
    sec=max(0,num(ms)//1000); return f'{sec//60}:{sec%60:02d}'

def load():
    try: return json.loads(CFG.read_text())
    except (OSError,ValueError): return {}

def playback_state(status):
    """Use reported transport state, never infer playback from metadata alone."""
    value=str(status.get('status','')).strip().lower()
    return {'play':'playing','playing':'playing','pause':'paused','paused':'paused',
            'paused_playback':'paused','stop':'stopped','stopped':'stopped','idle':'stopped',
            'buffering':'buffering','load':'buffering','loading':'buffering','transitioning':'buffering','no_media_present':'stopped'}.get(value,'unknown')

EQ_NAMES=('band31hz','band63hz','band125hz','band250hz','band500hz','band1khz','band2khz','band4khz','band8khz','band16khz')

def eq_values(reply):
    if not isinstance(reply,dict) or not isinstance(reply.get('EQBand'),list): raise ValueError(tr('10-bånds EQ understøttes ikke eller svarer ikke'))
    values={row.get('index'):row.get('value') for row in reply['EQBand'] if isinstance(row,dict)}
    if any(i not in values or not 0<=num(values[i],-1)<=99 for i in range(10)): raise ValueError(tr('Ufuldstændige EQ-data'))
    return [num(values[i]) for i in range(10)]

def eq_command(values):
    if len(values)!=10 or any(not 0<=v<=99 for v in values): raise ValueError(tr('Ugyldig EQ-profil'))
    return 'EQSetBand:'+json.dumps({'EQBand':[{'index':i,'param_name':name,'value':int(values[i])} for i,name in enumerate(EQ_NAMES)]},separators=(',',':'))

def audio_details(s,m):
    merged={str(k).lower().replace('_',''):v for source in (s,m) for k,v in source.items()}
    result=[]
    for keys,label,unit in [(('codec','format','audioformat'),'Format',''),(('samplerate','samplefrequency'),'','Hz'),(('bitdepth','bits'),'','bit'),(('bitrate','bitratekbps'),'Bitrate','')]:
        value=next((merged[k] for k in keys if k in merged and merged[k] not in ('',None,0,'0')),None)
        if value is not None:
            if keys[0]=='bitrate':
                n=num(value,-1); value=f'{n/1000:g} kbit/s' if n>=10000 else f'{n} kbit/s' if n>0 else str(value)
            elif unit and str(value).isdigit(): value=f'{value} {unit}'
            result.append((label+': ' if label else '')+str(value))
    return ' • '.join(result) or tr('Lydformat: ikke oplyst af WiiM')

def room_volume(ip, value):
    if not 0<=value<=100: raise ValueError(tr('Ugyldig lydstyrke'))
    info=probe(ip)
    if not info: raise RuntimeError(tr('Ingen forbindelse'))
    if str(info.get('volume_control',''))=='1': raise RuntimeError(tr('Fast lydstyrke'))
    checked(ip,'setPlayerCmd:vol:'+str(value))

DR_LOGOS = dict(zip((st[0] for st in DANISH_RADIO[:8]),
                    ('DR_P1','DR_P2','DR_P3','DR_P4','DR_P4','DR_P5','DR_P6_Beat','DR_P8')))
LOGO_DIR = Path(__file__).with_name('logos')
LOGO_HEADERS = {'User-Agent':'HomeAudioPlayer/'+VERSION+' (Linux; github.com/Fupper19/WiiM-Play-Home)'}

class NoLogoRedirect(R.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs): return None

def download_logo(icon):
    parts=U.urlsplit(icon)
    host=parts.hostname
    if parts.scheme!='https' or not host or parts.port not in (443,None) or parts.username is not None:
        raise ValueError('HTTPS')
    addresses=socket.getaddrinfo(host,443,type=socket.SOCK_STREAM)
    if not addresses or not all(ipaddress.ip_address(a[4][0]).is_global for a in addresses):
        raise ValueError('IP')
    with R.build_opener(NoLogoRedirect()).open(R.Request(icon,headers=LOGO_HEADERS),timeout=5) as response:
        raw=response.read(2_000_001)
    if len(raw)>2_000_000: raise ValueError(tr('Billedet er for stort'))
    return image_bytes(raw)

def public_logo_for_station(name,url):
    country=STATION_COUNTRY[name]
    seen=set()
    for endpoint,params in [('byurl',{'url':url}),('search',{'countrycode':country,'name':name,'nameExact':'true','limit':12})]:
        rows=json.loads(fetch('https://de1.api.radio-browser.info/json/stations/'+endpoint+'?'+U.urlencode(params),
                              headers=LOGO_HEADERS,timeout=5,limit=500_000))
        for row in rows:
            if row.get('countrycode')!=country: continue
            if url not in (row.get('url'),row.get('url_resolved')) and str(row.get('name','')).strip().casefold()!=name.casefold(): continue
            icon=row.get('favicon')
            if not icon or icon in seen or len(seen)>=3: continue
            seen.add(icon)
            try: return download_logo(icon)
            except Exception: continue
    raise ValueError(tr('Intet egnet kataloglogo fundet; vælg evt. et billede selv'))

def image_bytes(raw):
    from PIL import Image,ImageOps
    with Image.open(io.BytesIO(raw)) as im:
        if im.width*im.height>16_000_000: raise ValueError(tr('Billedet er for stort'))
        im=ImageOps.contain(im.convert('RGBA'),(256,256)); canvas=Image.new('RGBA',(256,256),'#102b2b'); canvas.alpha_composite(im,((256-im.width)//2,(256-im.height)//2)); out=io.BytesIO(); canvas.save(out,format='PNG'); return out.getvalue()

def shifted(levels,target):
    delta=target-max(levels.values())
    return {k:max(0,min(100,v+delta)) for k,v in levels.items()}

PLUGIN='http://moddevices.com/plugins/caps/Eq10HP'
BANDS=('band31hz','band63hz','band125hz','band4khz','band8khz','band16khz')

def read_tone(ip):
    raw=api(ip,'EQGetLV2BandEx:'+PLUGIN)
    if raw.get('pluginURI')!=PLUGIN or raw.get('channelMode')!='Stereo' or raw.get('status')!='OK' or raw.get('EQStat','').lower()!='on' or not raw.get('source_name'):
        raise ValueError(tr('Ikke bekræftet'))
    bands={b['param_name']:float(b['value']) for b in raw['EQBand']}
    gains=[bands[key] for key in BANDS]
    if not all(-12<=v<=12 for v in gains): raise ValueError(tr('Ikke bekræftet'))
    return raw['source_name'],gains

def write_tone(ip,tone,changes):
    if read_tone(ip)!=tone: raise ValueError(tr('Ikke bekræftet'))
    gains=[max(-12,min(12,v+changes[i//3])) for i,v in enumerate(tone[1])]
    data=dict(pluginURI=PLUGIN,channelMode='Stereo',source_name=tone[0],EQBand=[
        dict(param_name=k,value=gains[i]) for i,k in enumerate(BANDS) if changes[i//3]])
    checked(ip,'EQSetLV2SourceBand:'+json.dumps(data,separators=(',',':')))
    source,actual=read_tone(ip)
    if source!=tone[0] or any(abs(v-w)>.1 for v,w in zip(actual,gains)): raise ValueError(tr('Ikke bekræftet'))

class App:
    def step_setting(self,event=None):
        if event is not None:
            self.cfg.setdefault('volume_steps',{})[self.ip or 'pc']=int(self.step_box.get())
            self.save()
        self.step_box.set(self.cfg.get('volume_steps',{}).get(self.ip or 'pc',2))

    def rename_speaker(self):
        ip=self.ip
        if not ip: return self.error(tr('Vælg først en WiiM'))
        label=tr('Omdøb højttaler')
        name=simpledialog.askstring(label,label,parent=self.root)
        if name is None: return
        name=name.strip()
        if not name or len(name.encode())>32 or re.search(r'[\x00-\x1f\x7f:&?#]',name):
            return self.error(tr('Ugyldigt navn'))
        def work():
            if not probe(ip): raise RuntimeError(tr('Ingen forbindelse'))
            checked(ip,'setDeviceName:'+name)
            for _ in range(3):
                time.sleep(.5)
                j=api(ip,'getStatusEx')
                if j.get('DeviceName',j.get('deviceName'))==name: return name
            raise RuntimeError(tr('Ikke bekræftet'))
        def done(name):
            if self.ip==ip:
                self.device_name.config(text=name)
                self.scan()
        self.submit(work,done)

    def tone_controls(self):
        ip=self.ip
        if not ip: return self.error(tr('Vælg først en WiiM'))
        def read():
            try: tone=read_tone(ip)
            except Exception: tone=None
            try:
                balance=float(api(ip,'getChannelBalance'))
                if not -1<=balance<=1: raise ValueError()
                balance=round(balance*100)
            except Exception: balance=None
            return tone,balance
        def show(result):
            if ip!=self.ip: return
            tone,balance=result
            if tone is None and balance is None: return self.error(tr('Ikke tilgængelig på denne enhed'))
            win=tk.Toplevel(self.root,bg='#10191b')
            win.title(tr('Bas, diskant og balance')+' · '+ip); win.transient(self.root)
            def slider(title,extent,initial):
                var=tk.IntVar(value=initial)
                tk.Scale(win,label=title,variable=var,length=365,from_=-extent,to=extent,orient='horizontal',
                         bg='#10191b',fg=self.accent,troughcolor='#295051',highlightthickness=0).pack(padx=18,pady=6)
                return var
            if tone:
                bass=slider(tr('Bas')+' Δ dB',6,0)
                treble=slider(tr('Diskant')+' Δ dB',6,0)
            if balance is not None: lr=slider('L  ←  Balance  →  R   %',100,balance)
            def apply():
                if ip!=self.ip: return win.destroy()
                changes=(bass.get(),treble.get()) if tone else (0,0)
                target=lr.get() if balance is not None else None
                win.destroy()
                def work():
                    if any(changes): write_tone(ip,tone,changes)
                    if balance!=target:
                        checked(ip,'setChannelBalance:'+str(target/100))
                        if abs(float(api(ip,'getChannelBalance'))*100-target)>1: raise ValueError(tr('Ikke bekræftet'))
                self.submit(work,lambda _:self.note.config(text=tr('Lyd gemt')))
            ttk.Button(win,text=tr('Gem'),command=apply).pack(pady=12)
        self.submit(read,show)

    def room_mixer(self):
        ip=self.ip; gen=self.generation
        if not ip or self.group_busy or self.room_busy: return self.error(tr('Vælg først en WiiM'))
        self.room_status.config(text=tr('Læser lydstyrke …'))
        def read():
            state=group_state(ip)
            if state['follower']: raise RuntimeError(tr('Den valgte enhed er ikke hovedenhed'))
            levels={}
            for addr in [ip,*state['members']]:
                try:
                    v=int(api(addr,'getPlayerStatus')['vol'])
                    if 0<=v<=100: levels[addr]=v
                except Exception: pass
            if ip not in levels: raise RuntimeError(tr('Ingen forbindelse'))
            return state,levels
        def fail(e): self.room_status.config(text=str(e))
        def show(result):
            if gen!=self.generation: return
            state,levels=result
            self.room_status.config(text=tr('Nogle rum er utilgængelige') if len(levels)<=len(state['members']) else '')
            names={v:k.split(' • ')[0] for k,v in self.devices.items()}
            win=tk.Toplevel(self.root,bg='#10191b'); win.transient(self.root)
            win.title(tr('Lydstyrke i hvert rum'))
            ttk.Label(win,text=tr('Fælles lydstyrke bevarer forskellen mellem rummene')).pack(padx=16,pady=12)
            controls={}
            def row(key,name,v):
                var=tk.IntVar(value=v)
                line=ttk.Frame(win); line.pack(fill='x',padx=14,pady=5)
                ttk.Label(line,text=name,width=20).pack(side='left')
                slider=tk.Scale(line,length=275,variable=var,from_=0,to=100,orient='horizontal',bg='#10191b',
                                fg=self.accent,troughcolor='#27504b',highlightthickness=0)
                slider.pack(side='left')
                def changed(event):
                    if key is None:
                        for addr,n in shifted(origin,var.get()).items(): controls[addr].set(n)
                    else:
                        origin.update({a:controls[a].get() for a in levels})
                        controls[None].set(max(origin.values()))
                for event in ('<B1-Motion>','<ButtonRelease-1>','<KeyRelease>','<ButtonPress-1>'):
                    slider.bind(event,lambda e:self.root.after_idle(changed,e))
                controls[key]=var
            origin=levels.copy()
            row(None,tr('Fælles'),max(levels.values()))
            for addr,v in levels.items(): row(addr,names.get(addr,state['members'].get(addr,{}).get('name') or addr),v)
            def apply():
                if gen!=self.generation or self.room_busy: return win.destroy()
                targets={a:controls[a].get() for a in levels if controls[a].get()!=levels[a]}
                win.destroy()
                if not targets: return
                self.room_busy=True; self.volume_controls()
                def work():
                    current=group_state(ip)
                    if current['follower'] or set(current['members'])!=set(state['members']): raise RuntimeError(tr('Ikke bekræftet'))
                    errors=[]
                    for addr,value in targets.items():
                        try:
                            if addr==ip: room_volume(ip,value)
                            else:
                                try: checked(ip,f'multiroom:SlaveVolume:{addr}:{value}')
                                except Exception: room_volume(addr,value)
                        except Exception: errors.append(addr)
                    return errors
                def done(errors):
                    self.room_busy=False; self.volume_controls()
                    if gen!=self.generation: return
                    if ip in targets and ip not in errors:
                        self.volume_revision+=1; self.sync_volume(targets[ip])
                    self.room_status.config(text=tr('Lyd gemt') if not errors else tr('Ikke bekræftet')+' · '+', '.join(errors))
                def failed(e):
                    self.room_busy=False; self.volume_controls(); fail(e)
                self.submit(work,done,failed)
            ttk.Button(win,text=tr('Gem'),command=apply).pack(pady=14)
        self.submit(read,show,fail)


    def __init__(self,root):
        self.root=root; self.cfg=load(); set_language(self.cfg.get('language','da')); self.ip=None; self.devices={}; self.servers=[]; self.server=None; self.path=[]; self.items=[]; self.status={}; self.art_url=''; self.art=None; self.busy=False; self.generation=0; self.jobs=ThreadPoolExecutor(max_workers=4); self.events=queue.Queue(); self.polling=False; self.closed=False
        self.group_busy=False; self.group_snapshot=None; self.renderers={}; self.scanning=False; self.radio_current=None; self.radio_pending=None; self.radio_request=0; self.station_icons={}; self.cover_station=None; self.volume_revision=0; self.volume_timer=None; self.volume_pending=None; self.volume_inflight=False; self.volume_sync=False; self.volume_dragging=False; self.volume_known=False; self.fixed_volume=False
        self.full=None
        self.song_info=('','')
        self.dr_station=None
        self.dr_busy=False
        self.dr_next=0
        self.dr_data=None
        self.cover_retry=0
        self.album_image=None
        self.graphics=[tr(x) for x in ('Søjler','Spejl','Bølger','Lysprikker','VU · Rav','VU · Nat')]
        self.graph=max(0,min(5,num(self.cfg.get('graph'),4)))
        self.online_covers=tk.BooleanVar(value=self.cfg.get('online_covers',True))
        self.root.bind('<F11>',self.toggle_full)
        self.spectrum=Spectrum(); self.bands=None
        self.spectrum_mode=self.cfg.get('spectrum_mode','live')
        self.playback='unknown'; self.wave_timer=None; self.wave_phase=0; self.quick_radio_marks={}; self.active_station=None
        self.chosen_url=None
        self.radio_album_url=''; self.radio_album_art=None; self.quick_logo_labels={}; self.tray=None; self.tray_ready=False; self.offline_since=0; self.last_reconnect=0; self.eq_device=None; self.room_busy=False; self.history_key=None; self.logo_refs=[]
        self.pc_mode=False; self.pc=PCPlayer(); self.pc_source=None; self.pc.volume=max(0,min(100,num(self.cfg.get('pc_volume'),35))); self.pc_loop=4
        self.dlna_track=None
        self.pc_art_token=object()
        self.pc_art_image=None
        self.pc_art_pending=False
        self.pc_art_retry=0
        self.pc_art_query=None
        self.local_lookup=tk.BooleanVar(value=self.cfg.get('local_lookup',self.cfg.get('online_covers',True)))
        self.local_cover_key=None; self.local_files=[]; self.local_server=None; self.local_titles={}; self.local_busy=False
        self.local_queue=[]; self.local_urls=[]; self.local_index=None; self.local_auto=False; self.local_seen=False; self.local_position=(0,0); self.local_grace=0; self.local_loop=4; self.reset_local_end()
        self.mini=None; self.mini_timer=None; self.mini_art=None; self.mini_art_source=None; self.mini_geometry=None
        root.title(f'Home Audio Player {VERSION} • Linux'); root.geometry('1200x820'); root.minsize(1000,720); root.configure(bg='#090d0f'); root.protocol('WM_DELETE_WINDOW',self.close_window); root.bind('<Control-m>',lambda _:self.open_mini())
        self.accent,self.accent_dark,self.accent_light=THEMES.get(self.cfg.get('theme'),THEMES['mint']); self.setup_theme()
        from PIL import Image, ImageTk
        logo=Image.open(Path(__file__).with_name('wiim_logo.png')).convert('RGBA')
        self.logo=ImageTk.PhotoImage(logo.resize((68,68),Image.Resampling.LANCZOS)); self.window_icon=ImageTk.PhotoImage(logo.resize((64,64),Image.Resampling.LANCZOS)); root.iconphoto(True,self.window_icon)
        head=ttk.Frame(root,style='Header.TFrame',padding=(20,9)); head.pack(fill='x')
        ttk.Label(head,image=self.logo,style='Header.TLabel').pack(side='left',padx=(0,18))
        brand=ttk.Frame(head,style='Header.TFrame'); brand.pack(side='left',fill='x',expand=True)
        ttk.Label(brand,text='Home Audio Player',style='Brand.TLabel').pack(anchor='w')
        ttk.Label(brand,text='unofficial controller for wiim devices',style='HeaderMuted.TLabel').pack(anchor='w',pady=(4,0))
        ttk.Button(head,text=tr('▣  Miniafspiller'),command=self.open_mini).pack(side='right',padx=(8,0))
        devicecard=ttk.Frame(head,style='Card.TFrame',padding=(12,8)); devicecard.pack(side='right')
        self.device=ttk.Combobox(devicecard,state='readonly',width=28); self.device['values']=[tr(PC_OUTPUT)]; self.device.set(tr('Vælg lydudgang …')); self.device.pack(fill='x'); self.device.bind('<<ComboboxSelected>>',lambda _:self.choose_output())
        self.header_status=ttk.Label(devicecard,text=tr('●  Ikke forbundet'),style='CardMuted.TLabel'); self.header_status.pack(anchor='w',pady=(5,0))
        footer=ttk.Frame(root,style='Header.TFrame',padding=(12,3)); footer.pack(side='bottom',fill='x')
        ttk.Label(footer,text=tr(CREDITS)+'  •  '+tr(CONTRIBUTORS),style='Footer.TLabel').pack(side='left'); ttk.Button(footer,text=tr('Om programmet'),command=self.show_about).pack(side='right')
        from remote import Remote
        web=ttk.Button(footer,text='Webfjernbetjening')
        self.remote=Remote(self,RADIO_CATALOG,web)
        web.config(command=self.remote.open)
        web.pack(side='right',padx=6)
        self.note=ttk.Label(root,text=tr('Søger efter WiiM på dit netværk …'),padding=(12,3),style='Muted.TLabel'); self.note.pack(side='bottom',fill='x')
        body=ttk.Frame(root); body.pack(fill='both',expand=True,padx=12,pady=8)
        side=ttk.Frame(body,style='Side.TFrame',padding=(10,12),width=SIDEBAR_WIDTH); side.pack(side='left',fill='y',padx=(0,12)); side.pack_propagate(False)
        content=ttk.Frame(body); content.pack(side='left',fill='both',expand=True); content.columnconfigure(0,weight=1); content.rowconfigure(0,weight=1)
        self.pages={}; self.nav={}
        for key,label in [('home',tr('⌂   Hjem')),('radio','◉   Radio'),('favorites',tr('♡   Favoritter')),('local',tr('♫   Musik på pc')),('dlna','▣   DLNA'),('multiroom',tr('▣   Multirum')),('sound',tr('♫   Lyd')),('stream','♫   Streaming'),('settings',tr('⚙   Indstillinger'))]:
            page=ttk.Frame(content,padding=2); page.grid(row=0,column=0,sticky='nsew'); self.pages[key]=page
            btn=ttk.Button(side,text=label,style='Nav.TButton',command=lambda k=key:self.show_page(k)); btn.pack(fill='x',pady=4,ipady=5); self.nav[key]=btn
        ttk.Label(side,text=tr('UOFFICIEL LINUX-APP\nVersion ')+VERSION,style='SideMuted.TLabel').pack(side='bottom',anchor='w',padx=5,pady=10)
        viewport=self.pages['home']; self.home_canvas=tk.Canvas(viewport,bg='#090d0f',highlightthickness=0,borderwidth=0); self.home_canvas.pack(side='left',fill='both',expand=True); self.home_scroll=ttk.Scrollbar(viewport,orient='vertical',command=self.home_canvas.yview); self.home_scroll.pack(side='right',fill='y'); self.home_canvas.configure(yscrollcommand=self.home_scroll.set)
        self.player=ttk.Frame(self.home_canvas); self.home_window=self.home_canvas.create_window(0,0,anchor='nw',window=self.player); self.home_canvas.bind('<Configure>',self.fit_home); self.player.bind('<Configure>',self.fit_home); self.home_canvas.bind('<Button-4>',lambda _:self.home_canvas.yview_scroll(-2,'units')); self.home_canvas.bind('<Button-5>',lambda _:self.home_canvas.yview_scroll(2,'units'))
        self.library=self.pages['dlna']; self.radio=self.pages['radio']; self.presets=self.pages['favorites']; self.settings=self.pages['sound']
        self.build_player(); self.build_local_music(); self.build_library(); self.build_radio(); self.build_presets(); self.build_settings(); self.build_device_page(); self.build_language_settings(); self.build_multiroom(); self.build_pro(); self.build_extras(); self.show_page('home')
        if self.cfg.get('output')=='pc': self.select_pc()
        self.root.after(1800,self.start_logos)
        self.root.after(3500,lambda:self.check_updates(True))
        self.root.after(70,self.drain); self.root.after(300,self.scan); self.root.after(500,self.pc_tick); self.root.after(1200,self.poll); self.root.after(12000,self.auto_group_refresh); self.root.after(30000,self.reconnect_tick)
    def open_mini(self):
        if self.mini is not None:
            self.mini.deiconify(); self.mini.lift(); return
        win=tk.Toplevel(self.root); self.mini=win; win.withdraw()
        win.title(tr('Home Audio • Miniafspiller')); win.configure(bg='#090d0f'); win.iconphoto(False,self.window_icon)
        win.resizable(False,False); win.protocol('WM_DELETE_WINDOW',self.restore_main)
        win.bind('<Control-m>',lambda _:self.restore_main()); win.bind('<Escape>',lambda _:self.restore_main())
        panel=ttk.Frame(win,padding=10,style='Card.TFrame'); panel.pack(fill='both',expand=True)
        top=ttk.Frame(panel,style='Card.TFrame',borderwidth=0); top.pack(fill='x')
        ttk.Label(top,text='WiiM  •  Mini',style='Connected.TLabel').pack(side='left')
        ttk.Button(top,text=tr('↗  Fuld app'),command=self.restore_main).pack(side='right')
        self.mini_pin=tk.BooleanVar(value=bool(self.cfg.get('mini_topmost',True)))
        ttk.Checkbutton(top,text=tr('Altid øverst'),variable=self.mini_pin,command=self.set_mini_pin).pack(side='right',padx=5)
        row=ttk.Frame(panel,style='Card.TFrame',borderwidth=0); row.pack(fill='x',pady=(9,2))
        self.mini_art_frame=tk.Frame(row,width=78,height=78,bg='#102b2b',highlightbackground='#30514e',highlightthickness=1); self.mini_art_frame.pack(side='left',padx=(0,10)); self.mini_art_frame.pack_propagate(False)
        self.mini_cover=tk.Label(self.mini_art_frame,text='♫',bg='#102b2b',fg=self.accent,font=('Sans',30)); self.mini_cover.pack(fill='both',expand=True)
        labels=ttk.Frame(row,style='Card.TFrame',borderwidth=0); labels.pack(side='left',fill='both',expand=True)
        self.mini_track=ttk.Label(labels,text='',style='CardHeading.TLabel'); self.mini_track.pack(anchor='w')
        self.mini_artist=ttk.Label(labels,text='',style='CardMuted.TLabel'); self.mini_artist.pack(anchor='w')
        self.mini_status=ttk.Label(labels,text='',style='CardMuted.TLabel'); self.mini_status.pack(anchor='w')
        self.mini_device=ttk.Label(panel,text='',style='CardMuted.TLabel'); self.mini_device.pack(anchor='w')
        self.mini_wave=tk.Canvas(panel,height=30,bg='#10191b',highlightthickness=0,borderwidth=0); self.mini_wave.pack(fill='x',pady=(4,4)); self.mini_wave.bind('<Configure>',lambda _:self.paint_wave(self.mini_wave))
        buttons=ttk.Frame(panel,style='Card.TFrame',borderwidth=0); buttons.pack()
        self.mini_prev=ttk.Button(buttons,text='⏮',width=4,command=lambda:self.transport('prev')); self.mini_prev.pack(side='left',padx=3)
        self.mini_play=ttk.Button(buttons,text='▶',style='Play.TButton',command=lambda:self.transport('onepause')); self.mini_play.pack(side='left',padx=3)
        self.mini_next=ttk.Button(buttons,text='⏭',width=4,command=lambda:self.transport('next')); self.mini_next.pack(side='left',padx=3)
        self.mini_stop=ttk.Button(buttons,text='■',width=4,command=lambda:self.transport('stop')); self.mini_stop.pack(side='left',padx=3)
        volume=ttk.Frame(panel,style='Card.TFrame',borderwidth=0); volume.pack(fill='x',pady=(6,0))
        self.mini_mute=ttk.Button(volume,text=tr('Lyd fra'),command=lambda:self.transport('mute:'+('0' if str(self.status.get('mute'))=='1' else '1'))); self.mini_mute.pack(side='left')
        self.mini_minus=ttk.Button(volume,text='−',width=2,command=lambda:self.step_volume(-2)); self.mini_minus.pack(side='left',padx=(4,0))
        self.mini_vol=ttk.Scale(volume,from_=0,to=100,variable=self.volume_var,command=self.change_volume,takefocus=True); self.mini_vol.pack(side='left',fill='x',expand=True,padx=4)
        self.mini_plus=ttk.Button(volume,text='+',width=2,command=lambda:self.step_volume(2)); self.mini_plus.pack(side='left')
        self.mini_voltext=ttk.Label(volume,text='—',style='Card.TLabel',width=6,anchor='e'); self.mini_voltext.pack(side='left')
        self.mini_vol.bind('<ButtonPress-1>',self.volume_press); self.mini_vol.bind('<ButtonRelease-1>',self.volume_release)
        for event,delta in [('<Button-4>',2),('<Button-5>',-2),('<Left>',-1),('<Right>',1)]: self.mini_vol.bind(event,lambda _,d=delta:self.step_volume(d))
        self.mini_note=ttk.Label(panel,text='',style='CardMuted.TLabel',wraplength=365); self.mini_note.pack(fill='x',pady=(4,0))
        win.attributes('-topmost',self.mini_pin.get())
        win.update_idletasks(); width=410; height=win.winfo_reqheight()+36
        geometry=self.mini_geometry or self.cfg.get('mini_geometry','')
        # Restore coordinates only; keep layout sized for the current display/font.
        pos=re.fullmatch(r'\d+x\d+([+-]\d+)([+-]\d+)',str(geometry))
        x=max(0,min(win.winfo_screenwidth()-width,int(pos[1]))) if pos else max(0,win.winfo_screenwidth()-width-40)
        y=max(0,min(win.winfo_screenheight()-height,int(pos[2]))) if pos else 70
        win.geometry(f'{width}x{height}+{x}+{y}'); win.deiconify(); self.root.withdraw(); win.lift()
        self.refresh_mini()
    def set_mini_pin(self):
        if self.mini is None: return
        self.mini.attributes('-topmost',self.mini_pin.get()); self.cfg['mini_topmost']=self.mini_pin.get(); self.save()
    def cancel_mini_timer(self):
        if self.mini_timer is not None:
            self.root.after_cancel(self.mini_timer); self.mini_timer=None
    def restore_main(self):
        self.cancel_mini_timer()
        if self.mini is not None:
            self.mini_geometry=self.mini.geometry(); self.cfg['mini_geometry']=self.mini_geometry; self.volume_dragging=False; self.mini.destroy(); self.mini=None; self.mini_art=None; self.mini_art_source=None; self.save()
        self.root.deiconify(); self.root.lift(); self.fit_home()
    def refresh_mini(self):
        self.mini_timer=None
        if self.closed or self.mini is None: return
        def short(text,n):
            text=str(text); return text if len(text)<=n else text[:n-1]+'…'
        self.mini_track.config(text=short(self.track.cget('text'),24)); self.mini_artist.config(text=short(self.artist.cget('text'),34))
        self.mini_status.config(text=self.playback_label.cget('text'),style='Connected.TLabel' if self.playback=='playing' else 'CardMuted.TLabel')
        group=self.group_playback.cget('text'); device=self.device_name.cget('text')
        self.mini_device.config(text=short(group or device,48))
        self.mini_play.config(text='Ⅱ' if self.playback=='playing' else '▶'); self.mini_mute.config(text=tr('Lyd til') if str(self.status.get('mute'))=='1' else tr('Lyd fra'))
        online=bool(self.pc_mode or (self.ip and self.header_status.cget('text')==tr('●  Forbundet')))
        for widget in (self.mini_prev,self.mini_play,self.mini_next,self.mini_stop,self.mini_mute): widget.state(['!disabled'] if online else ['disabled'])
        if self.dlna_track and online:
            for delta,button in ((-1,self.mini_prev),(1,self.mini_next)):
                button.state(['disabled'] if self.dlna_target(delta) is None else ['!disabled'])
        for widget in (self.mini_vol,self.mini_minus,self.mini_plus): widget.state(['!disabled'] if online and self.vol.instate(['!disabled']) else ['disabled'])
        self.mini_voltext.config(text=self.voltext.cget('text') if online else '—')
        note=self.volume_hint.cget('text') if self.fixed_volume else (self.note.cget('text') if str(self.note.cget('text')).startswith('Fejl:') else '')
        self.mini_note.config(text=short(note,85))
        if self.art is not self.mini_art_source:
            self.mini_art_source=self.art; self.mini_art=None
            if self.art is not None:
                if self.cover_station and self.album_image is not None:
                    from PIL import ImageTk, ImageOps
                    self.mini_art=ImageTk.PhotoImage(ImageOps.fit(self.album_image,(76,76)))
                elif self.cover_station: self.mini_art=self.station_icon(self.cover_station,76)
                else:
                    factor=max(1,math.ceil(max(self.art.width(),self.art.height())/76)); self.mini_art=tk.PhotoImage(master=self.root); self.mini_art.tk.call(str(self.mini_art),'copy',str(self.art),'-subsample',factor,factor)
            self.mini_cover.config(image=self.mini_art or '',text='' if self.mini_art else '♫')
        self.paint_wave(self.mini_wave)
        self.mini_art_frame.config(highlightbackground=self.accent if self.playback=='playing' else '#30514e')
        self.mini_timer=self.root.after(150,self.refresh_mini)
    def setup_theme(self):
        style=ttk.Style(self.root); style.theme_use('clam'); bg='#090d0f'; card='#152022'; edge='#304143'; fg='#f2f6f5'; muted='#9fb5b5'; mint=self.accent
        style.configure('.',background=bg,foreground=fg,fieldbackground='#202b2c',bordercolor=edge,lightcolor=edge,darkcolor=edge,focuscolor=mint,font=('Sans',11))
        style.configure('TFrame',background=bg); style.configure('Header.TFrame',background='#10191b'); style.configure('Side.TFrame',background='#101719'); style.configure('Card.TFrame',background=card,relief='solid',borderwidth=1)
        for name,back,color,font in [('Brand','#10191b',fg,('Sans',25,'bold')),('Header','#10191b',fg,('Sans',11)),('HeaderMuted','#10191b',muted,('Sans',11)),('Footer','#10191b',muted,('Sans',9)),('SideMuted','#101719',muted,('Sans',9)),('Title',bg,fg,('Sans',22,'bold')),('Muted',bg,muted,('Sans',10)),('Card',card,fg,('Sans',11)),('CardMuted',card,muted,('Sans',10)),('CardHeading',card,fg,('Sans',17,'bold')),('Track',card,fg,('Sans',21,'bold')),('Connected',card,mint,('Sans',10,'bold')),('Badge', '#21544d',mint,('Sans',10,'bold'))]:
            style.configure(name+'.TLabel',background=back,foreground=color,font=font)
        style.configure('TButton',background='#202d2f',padding=(8,4),width=0,borderwidth=1,relief='flat'); style.map('TButton',background=[('pressed','#286155'),('active','#29463f')],foreground=[('disabled','#72817f')])
        style.configure('Nav.TButton',background='#101719',anchor='w',font=('Sans',12),padding=(12,9)); style.map('Nav.TButton',background=[('active','#223c37')]); style.configure('ActiveNav.TButton',background=self.accent_dark,foreground='#e5fff7',anchor='w',font=('Sans',12,'bold'),padding=(12,9)); style.map('ActiveNav.TButton',background=[('active','#2c6e5e')])
        style.configure('Accent.TButton',background=mint,foreground='#06231c',font=('Sans',12,'bold'),padding=(7,4)); style.map('Accent.TButton',background=[('active',self.accent_light),('pressed','#3dc7aa')],foreground=[('active','#06231c')]); style.configure('Play.TButton',background=mint,foreground='#06231c',font=('Sans',18,'bold'),padding=(12,3)); style.map('Play.TButton',background=[('active',self.accent_light)])
        style.configure('Radio.Treeview',rowheight=56)
        style.configure('Treeview',background='#162123',fieldbackground='#162123',rowheight=34); style.map('Treeview',background=[('selected',self.accent_dark)],foreground=[('selected',fg)]); style.configure('Treeview.Heading',background='#263436',foreground=fg,font=('Sans',11,'bold'),padding=6)
        style.configure('TNotebook',background=bg,borderwidth=0); style.configure('TNotebook.Tab',padding=(16,8),background='#202d2f'); style.map('TNotebook.Tab',background=[('selected',self.accent_dark)]); style.configure('TCombobox',fieldbackground='#202b2c',arrowcolor=mint); style.map('TCombobox',fieldbackground=[('readonly','#202b2c')],foreground=[('readonly',fg)]); style.configure('Horizontal.TScale',background=mint,troughcolor='#344444',bordercolor=card,lightcolor=mint,darkcolor=mint); style.configure('TEntry',insertcolor=fg,padding=6)
        style.configure('Vertical.TScrollbar',background='#34524e',troughcolor='#10191b',arrowcolor=self.accent,bordercolor='#10191b',lightcolor='#34524e',darkcolor='#34524e')
        self.root.option_add('*TCombobox*Listbox.background','#202b2c'); self.root.option_add('*TCombobox*Listbox.foreground',fg)
    def fit_home(self,event=None):
        width=self.home_canvas.winfo_width(); height=max(self.home_canvas.winfo_height(),self.player.winfo_reqheight())
        self.home_canvas.itemconfigure(self.home_window,width=width,height=0); self.home_canvas.configure(scrollregion=(0,0,width,height))
    def show_page(self,key):
        self.pages[key].tkraise(); self.current_page=key
        if key=='home': self.fit_home()
        if key=='sound': self.step_setting()
        if key=='multiroom': self.refresh_group()
        for k,b in self.nav.items(): b.configure(style='ActiveNav.TButton' if k==key else 'Nav.TButton')
    def connection(self,state):
        text={'connected':tr('●  Forbundet'),'connecting':tr('●  Forbinder …'),'offline':tr('●  Ikke forbundet')}[state]
        for widget in (self.header_status,self.device_status): widget.configure(text=text,style='Connected.TLabel' if state=='connected' else 'CardMuted.TLabel')
        if state=='connected': self.offline_since=0
        elif state=='offline' and not self.offline_since: self.offline_since=time.monotonic()
        if state!='connected':
            self.local_seen=False; self.local_tick=None; self.local_stops=0
            self.set_playback('offline' if state=='offline' else 'unknown'); self.play_button.config(text='▶')
    def build_device_page(self):
        page=self.pages['settings']; ttk.Label(page,text=tr('Indstillinger'),style='Title.TLabel').pack(anchor='w',pady=(8,15))
        ttk.Label(page,text=tr('WiiM-enheder på dit lokale netværk'),style='Muted.TLabel').pack(anchor='w')
        ttk.Button(page,text=tr('↻  Søg efter WiiM-enheder'),command=self.scan).pack(anchor='w',pady=10)
        ttk.Button(page,text=tr('Udvidet søgning på lokalnettet'),command=lambda:self.scan(deep=True)).pack(anchor='w',pady=5)
        ttk.Button(page,text=tr('＋  Tilføj IP-adresse manuelt'),command=self.manual).pack(anchor='w',pady=5)
        ttk.Button(page,text=tr('Om programmet'),command=self.show_about).pack(anchor='w',pady=5)
        ttk.Label(page,text=tr('Vælg den fundne enhed i feltet øverst.\nAppen gemmer din sidst valgte enhed.'),style='Muted.TLabel').pack(anchor='w',pady=15)
    def build_language_settings(self):
        page=self.pages['settings']
        bar=ttk.Frame(page); bar.pack(fill='x',pady=8)
        ttk.Label(bar,text=tr('Sprog / Language')).pack(side='left')
        self.language_choice=ttk.Combobox(bar,state='readonly',values=list(LANGUAGES.values()),width=16)
        self.language_choice.set(LANGUAGES.get(self.cfg.get('language'),LANGUAGES['da']))
        self.language_choice.pack(side='left',padx=8)
        ttk.Button(bar,text=tr('Anvend sprog / Apply language'),command=self.apply_language).pack(side='left')
    def apply_language(self):
        code=next((k for k,v in LANGUAGES.items() if v==self.language_choice.get()),'da')
        if code==self.cfg.get('language','da'): return
        self.cfg['language']=code; self.save()
        messagebox.showinfo(tr('Sprog ændret'),tr('Sproget er gemt. Genstart Home Audio Player for at bruge det nye sprog. Lokal pc-afspilning stopper ved lukning.'),parent=self.root)
    def build_multiroom(self):
        page=self.pages['multiroom']
        ttk.Label(page,text=tr('Multirum • Synkron lyd'),style='Title.TLabel').pack(anchor='w',pady=(8,8))
        ttk.Label(page,text=tr('Vælg hovedenheden øverst. Tilføj andre WiiM-enheder til gruppen. Afspil derefter musik eller radio fra hovedenheden.'),wraplength=700).pack(anchor='w',pady=(0,12))
        card=ttk.Frame(page,style='Card.TFrame',padding=12); card.pack(fill='both',expand=True)
        self.group_title=ttk.Label(card,text=tr('Ingen hovedenhed valgt'),style='CardHeading.TLabel',wraplength=680); self.group_title.pack(anchor='w',pady=(0,5))
        self.group_hint=ttk.Label(card,text=tr('Vælg en WiiM øverst.'),style='CardMuted.TLabel',wraplength=680); self.group_hint.pack(anchor='w',pady=(0,10))
        self.group_tree=ttk.Treeview(card,columns=('ip','role','playback'),show='tree headings',selectmode='extended',height=6)
        self.group_tree.heading('#0',text=tr('WiiM-enhed')); self.group_tree.heading('ip',text=tr('IP-adresse')); self.group_tree.heading('role',text=tr('Gruppestatus'))
        self.group_tree.column('#0',width=210,minwidth=110); self.group_tree.column('ip',width=125,minwidth=105); self.group_tree.column('role',width=170,minwidth=130)
        self.group_tree.heading('playback',text=tr('Afspilning')); self.group_tree.column('playback',width=140,minwidth=100); self.group_tree.tag_configure('playing',foreground=self.accent)
        self.group_tree.pack(fill='both',expand=True); self.group_tree.bind('<<TreeviewSelect>>',lambda _:self.group_controls())
        bar=ttk.Frame(card,style='Card.TFrame',borderwidth=0); bar.pack(fill='x',pady=(10,3))
        self.group_add=ttk.Button(bar,text=tr('＋ Tilføj valgte'),style='Accent.TButton',command=lambda:self.change_group('join')); self.group_add.pack(side='left',padx=(0,5))
        self.group_remove=ttk.Button(bar,text=tr('− Fjern valgte'),command=lambda:self.change_group('remove')); self.group_remove.pack(side='left',padx=5)
        self.group_disband=ttk.Button(bar,text=tr('Opløs gruppen'),command=lambda:self.change_group('disband')); self.group_disband.pack(side='left',padx=5)
        bar=ttk.Frame(page); bar.pack(fill='x',pady=10)
        self.group_refresh=ttk.Button(bar,text=tr('↻ Opdatér gruppestatus'),command=self.refresh_group); self.group_refresh.pack(side='left',padx=(0,5))
        ttk.Button(bar,text=tr('Søg efter flere WiiM'),command=lambda:self.scan(deep=True)).pack(side='left',padx=5)
        ttk.Button(bar,text=tr('Tilføj IP'),command=self.manual).pack(side='left',padx=5)
        ttk.Label(page,text=tr('WiiM håndterer synkroniseringen. Gruppeændringer kan afbryde musikken kortvarigt. Lydstyrken på Hjem gælder den valgte enhed.'),style='Muted.TLabel',wraplength=700).pack(anchor='w',pady=4)
        self.group_controls()
    def group_controls(self):
        if not hasattr(self,'group_tree'): return
        state=self.group_snapshot; selected=set(self.group_tree.selection()); members=set(state['members']) if state else set()
        ready=bool(state and not state['follower'] and not self.group_busy and self.ip)
        for btn,enabled in ((self.group_add,ready and bool(selected-set(members)-{self.ip})),(self.group_remove,ready and bool(selected & members)),(self.group_disband,ready and bool(members)),(self.group_refresh,not self.group_busy and bool(self.ip))):
            btn.state(['!disabled'] if enabled else ['disabled'])
    def render_group(self,state):
        self.group_snapshot=state; tree=self.group_tree
        selected=tree.selection(); tree.delete(*tree.get_children())
        names={v:k.split(' • ')[0] for k,v in self.devices.items()}; members=state['members']
        name=names.get(self.ip,self.ip or 'WiiM')
        self.group_title.config(text=tr('Valgt enhed: ')+name)
        if state['follower']:
            text=tr('Følger en anden WiiM. Vælg hovedenheden øverst (')+(str(state['master']) or tr('find den i WiiM Home'))+').'
            self.group_summary.config(text=tr('Multirum: følger hovedenhed'))
        else:
            text=f"{len(members) + 1}{tr(' enhed(er) i gruppen.')}" if members else tr('Ingen gruppe endnu. Markér en eller flere enheder nedenfor.')
            self.group_summary.config(text=f"{tr('Multirum: ')}{len(members) + 1}{tr(' enheder')}" if members else tr('Multirum: alene'))
        self.group_hint.config(text=text)
        for addr in [self.ip]+sorted((set(names)|set(members))-{self.ip}):
            if not addr: continue
            role=(tr('Følger') if state['follower'] else tr('Hovedenhed')) if addr==self.ip else (tr('I gruppen') if addr in members else tr('Ikke i denne gruppe'))
            tree.insert('', 'end', iid=addr,text=names.get(addr,str(members.get(addr,{}).get('name') or addr)),values=(addr,role,'—'))
        tree.selection_set([x for x in selected if tree.exists(x)]); self.group_controls(); self.refresh_group_playback()
    def auto_group_refresh(self):
        if self.closed: return
        if self.ip and self.playback not in ('offline','unknown') and not self.group_busy:
            self.refresh_group()
        self.root.after(15000,self.auto_group_refresh)
    def refresh_group(self):
        if self.group_busy: return
        if not self.ip:
            self.group_hint.config(text=tr('Vælg først en WiiM-enhed øverst.')); self.group_controls(); return
        ip=self.ip; gen=self.generation; self.group_busy=True; self.group_controls(); self.group_hint.config(text=tr('Læser gruppestatus …'))
        def done(state):
            self.group_busy=False
            if gen==self.generation: self.render_group(state)
            elif self.current_page=='multiroom': self.refresh_group()
        def fail(e):
            self.group_busy=False
            if gen==self.generation: self.group_snapshot=None; self.group_hint.config(text=tr('Fejl: ')+e); self.group_summary.config(text=tr('Multirum: status ukendt')); self.group_controls(); self.refresh_group_playback()
            elif self.current_page=='multiroom': self.refresh_group()
        self.submit(lambda:group_state(ip),done,fail)
    def change_group(self,action):
        if self.group_busy or not self.group_snapshot or self.group_snapshot['follower'] or not self.ip: return
        ip=self.ip; gen=self.generation; members=set(self.group_snapshot['members']); selection=set(self.group_tree.selection())-{ip}
        targets=sorted(selection-members if action=='join' else selection&members)
        if action=='disband':
            if not members or not messagebox.askyesno(tr('Opløs gruppen'),tr('Vil du adskille alle enheder i denne gruppe?'),parent=self.root): return
        elif not targets: return
        self.group_busy=True; self.group_controls(); self.group_hint.config(text=tr('Ændrer gruppen og afventer WiiM-bekræftelse …'))
        def work():
            errors=[]
            if action=='disband': disband_rooms(ip)
            else:
                for target in targets:
                    try: (join_room if action=='join' else remove_room)(ip,target)
                    except Exception as e: errors.append(target+': '+str(e))
            return group_state(ip),errors
        def done(result):
            self.group_busy=False
            if gen!=self.generation:
                if self.current_page=='multiroom': self.refresh_group()
                return
            state,errors=result; self.render_group(state)
            if errors: self.group_hint.config(text=tr('Ikke alle ændringer lykkedes: ')+'; '.join(errors)); self.error('; '.join(errors))
            else: self.note.config(text=tr('Gruppestatus bekræftet af WiiM. Afspil fra hovedenheden.'))
        def fail(e):
            self.group_busy=False; self.group_snapshot=None; self.group_controls(); self.refresh_group_playback(); self.error(e)
            if gen==self.generation: self.group_hint.config(text=tr('Fejl: ')+e+tr(' • Opdatér gruppestatus.')); self.group_summary.config(text=tr('Multirum: status ukendt'))
            elif self.current_page=='multiroom': self.refresh_group()
        self.submit(work,done,fail)
    def show_about(self):
        messagebox.showinfo(tr('Om Home Audio Player'),
            'Home Audio Player '+VERSION+'\nunofficial controller for wiim devices'+tr('\nUofficiel, uafhængig Linux-app\n\n')+tr(CREDITS)
            +'\nCopyright (C) 2024 ShumaTech\n'+tr(CONTRIBUTORS)+tr('\n\nLicens: ')+tr(LICENSE_NAME)
            +'\n'+UPSTREAM+tr('\n\nDen originale kildekode og licens følger med kildepakken.\nProgrammet leveres uden garanti og er ikke tilknyttet WiiM/Linkplay.'), parent=self.root)
    def close(self):
        self.remote.stop()
        if self.full is not None: self.exit_full()
        self.closed=True; self.pc.stop(); self.stop_local_server(); self.stop_tray(); self.cancel_mini_timer(); self.stop_wave(); self.jobs.shutdown(wait=False,cancel_futures=True); self.root.destroy()
    def save(self):
        try: CFG.parent.mkdir(parents=True,exist_ok=True); CFG.write_text(json.dumps(self.cfg,ensure_ascii=False,indent=2))
        except OSError as e: self.note.config(text=str(e))
    def submit(self,work,done=None,fail=None):
        f=self.jobs.submit(work)
        def finish(f):
            try: self.events.put((done,f.result()))
            except Exception as e: self.events.put((fail or self.error,str(e)))
        f.add_done_callback(finish)
    def drain(self):
        while True:
            try: callback,value=self.events.get_nowait()
            except queue.Empty: break
            if callback: callback(value)
        if not self.closed: self.root.after(70,self.drain)
    def error(self,e): self.note.config(text=tr('Fejl: ')+str(e))
    def scan(self,deep=False):
        if self.scanning: return
        self.scanning=True; self.note.config(text=tr('Søger efter WiiM Mini / Pro / øvrige WiiM på lokalnettet …'))
        def fail(e): self.scanning=False; self.error(e)
        self.submit(lambda:discover('MediaRenderer',deep),self.found,fail)
    def found(self,ds):
        self.scanning=False
        for d in ds:
            self.devices[f"{d['name']} • {d['ip']}"]=d['ip']; self.renderers[d['ip']]=d
        self.device['values']=[tr(PC_OUTPUT),*self.devices]
        self.remember_devices(ds)
        if self.current_page=='multiroom': self.refresh_group()
        last=self.cfg.get('ip'); match=next((k for k,v in self.devices.items() if v==last),None)
        if self.pc_mode: return
        if self.ip: self.note.config(text=f"{len(self.devices)}{tr(' enheder fundet')}"); return
        if match or self.devices:
            key=match or next(iter(self.devices)); self.device.set(key); self.select(self.devices[key])
        elif last: self.add_ip(last)
        else: self.select_pc(); self.note.config(text=tr('Ingen WiiM fundet. Du kan afspille på denne pc eller søge igen.'))
    def manual(self):
        ip=simpledialog.askstring(tr('Tilføj WiiM'),tr('WiiM-enhedens IPv4-adresse:'),parent=self.root)
        if ip:
            try: socket.inet_pton(socket.AF_INET,ip.strip())
            except OSError: self.error(tr('Indtast en gyldig IPv4-adresse')); return
            self.add_ip(ip.strip())
    def add_ip(self,ip):
        self.note.config(text=tr('Kontrollerer WiiM på ')+ip+' …')
        def work():
            info=probe(ip)
            if not info: raise RuntimeError(tr('Ingen WiiM svarer på ')+ip+tr('. Kontrollér IP og samme netværk.'))
            return renderer_from_ip(ip,info)
        def done(d):
            key=f"{d['name']} • {ip}"; self.devices[key]=ip; self.renderers[ip]=d; self.device['values']=[tr(PC_OUTPUT),*self.devices]; self.device.set(key); self.remember_devices([d]); self.select(ip)
        self.submit(work,done)
    def choose_output(self):
        selected=self.device.get()
        if selected==tr(PC_OUTPUT): self.select_pc()
        elif selected in self.devices: self.select(self.devices[selected])

    def select_pc(self):
        if self.pc_mode: return
        self.generation+=1; self.radio_request+=1; self.radio_pending=None
        # Changing output changes the controller, not the existing WiiM stream.
        # A WiiM playing a previously published file may continue using its server.
        self.clear_local_queue(); self.ip=None; self.pc_mode=True; self.pc_source=None
        self.radio_current=None; self.radio_mode=None; self.active_station=None; self.cover_station=None
        self.group_snapshot=None; self.group_tree.delete(*self.group_tree.get_children()); self.group_controls()
        self.group_summary.config(text=tr('Multirum: kun WiiM')); self.group_title.config(text=tr('Pc valgt')); self.group_hint.config(text=tr('Vælg en WiiM for at styre multirum.'))
        if self.volume_timer is not None: self.root.after_cancel(self.volume_timer)
        self.volume_timer=None; self.volume_pending=None; self.volume_inflight=False; self.volume_dragging=False; self.fixed_volume=False; self.volume_known=True
        self.step_setting(); self.active_input.config(text='')
        self.device.set(tr(PC_OUTPUT)); self.cfg['output']='pc'; self.save(); self.connection('connected')
        self.device_name.config(text=tr('Denne pc')); self.dashboard_info.config(text=tr('Bruger Linux-systemets højttalere eller hovedtelefoner.')); self.devinfo.config(text=tr('WiiM-lydindstillinger kræver en valgt WiiM-enhed.'))
        self.status={'mute':str(int(self.pc.mute))}; self.mute.config(text=tr('Slå lyd til') if self.pc.mute else tr('Slå lyd fra')); self.sync_volume(self.pc.volume); self.volume_controls()
        self.set_playback('stopped'); self.play_button.config(text='▶'); self.track.config(text=tr('Vælg musik eller radio')); self.artist.config(text=tr('Afspilning på denne pc')); self.quality.config(text=''); self.progress.configure(to=1); self.progress.set(0); self.times.config(text='0:00 / 0:00'); self.art=None; self.art_url=''; self.cover.config(image='',text='♫'); self.show_radio_album(''); self.history_key=None
        self.note.config(text=tr('Lydudgang: Denne pc. WiiM-afspilning kan fortsætte separat.'))

        self.system_ready=False
        self.system_busy=False
        self.system_changes={}
        self.system_retry=0
        self.refresh_system_volume()

    def refresh_system_volume(self):
        if self.closed or not self.pc_mode or self.system_busy: return
        if not self.system_changes and (self.volume_dragging or time.monotonic()<self.system_retry): return
        gen=self.generation
        changes,self.system_changes=self.system_changes,{}
        self.system_busy=True

        def finish(result):
            if self.closed or gen!=self.generation or not self.pc_mode: return
            self.system_busy=False
            if self.system_changes:
                self.refresh_system_volume()
                return
            if result is None:
                self.system_retry=time.monotonic()+4
                self.volume_hint.config(text=tr('Systemlyd ikke tilgængelig'))
                return
            if self.volume_dragging: return
            level,muted=result
            if not self.system_ready:
                # Keep the existing stream gain unchanged if playback already began.
                # New streams use unity gain, with volume applied only at the sink.
                self.system_ready=True
                self.pc.volume=100
                if self.pc.mute and self.pc.process is not None:
                    self.system_ready=False
                    self.pc.volume=max(0,min(100,num(self.cfg.get('pc_volume'),35)))
                    return
                self.pc.mute=False
            self.system_retry=0
            self.volume_hint.config(text=tr('Systemlyd'))
            self.sync_volume(min(100,level))
            if level>100: self.voltext.config(text=f'{level} %')
            self.status['mute']=str(int(muted))
            self.mute.config(text=tr('Slå lyd til') if muted else tr('Slå lyd fra'))

        self.submit(lambda:system_volume(**changes) if self.pc_mode and self.generation==gen and not self.closed else None,
                    finish,lambda _:finish(None))

    def pc_start(self,source,station=None):
        try: self.pc.start(source)
        except (OSError,RuntimeError) as e:
            self.pc_source=None; self.set_playback('stopped'); self.error(e); return False
        self.reset_pc_art()
        self.local_cover_key=None; self.pc_source=source; self.radio_current=station; self.active_station=None; self.cover_station=None; self.art=None; self.art_url=''; self.show_radio_album('')
        if station: self.show_station(station); self.track.config(text=station); self.artist.config(text=radio_description(station))
        else: self.cover.config(image='',text='♫'); self.track.config(text=Path(source).stem if isinstance(source,Path) else 'Musikstream'); self.artist.config(text=tr('Afspilning på denne pc'))
        self.quality.config(text=''); self.progress.configure(to=1); self.progress.set(0); self.times.config(text='0:00 / 0:00'); self.history_key=None; self.set_playback('buffering'); self.play_button.config(text='▶'); self.note.config(text=tr('Afspiller på denne pc …')); return True

    def pc_play_track(self,index):
        if not 0<=index<len(self.local_queue): return
        path=self.local_queue[index]
        if not path.is_file(): self.error(tr('Musikfilen findes ikke længere: ')+path.name); return
        if not self.pc_start(path): return
        self.local_index=index; self.show_local_cover(path)
        if path in self.local_files:
            row=str(self.local_files.index(path)); self.local_tree.selection_set(row); self.local_tree.see(row)
        self.local_label.config(text=f"{tr('Nummer ')}{index + 1}{tr(' af ')}{len(self.local_queue)} – {path.stem}")

    def pc_step(self,delta,automatic=False):
        if self.local_index is None: return
        if automatic and self.pc_loop==1: index=self.local_index
        elif automatic and self.pc_loop==3 and len(self.local_queue)>1:
            import random
            index=random.choice([i for i in range(len(self.local_queue)) if i!=self.local_index])
        else: index=self.local_index+delta
        if not 0<=index<len(self.local_queue):
            if self.pc_loop==0: index%=len(self.local_queue)
            else: self.note.config(text=tr('Sidste nummer på listen') if delta>0 else tr('Første nummer på listen')); return
        self.pc_play_track(index)

    def pc_transport(self,cmd):
        if cmd in ('next','prev'): self.pc_step(1 if cmd=='next' else -1); return
        if cmd=='stop':
            self.pc.stop(); self.set_playback('stopped'); self.play_button.config(text='▶'); self.progress.set(0); self.note.config(text=tr('Afspilning stoppet')); return
        if cmd=='onepause':
            if self.pc.process is None:
                if self.local_index is not None: self.pc_play_track(self.local_index)
                elif self.pc_source is not None:
                    details=self.dlna_track
                    if self.pc_start(self.pc_source,self.radio_current) and details: self.start_dlna(details)
            else:
                self.pc.paused=not self.pc.paused; self.pc.set('pause',self.pc.paused)
            return
        if cmd.startswith('mute:'):
            if self.system_ready:
                muted=cmd.endswith(':1')
                self.status['mute']=str(int(muted))
                self.mute.config(text=tr('Slå lyd til') if muted else tr('Slå lyd fra'))
                self.system_changes['mute']=muted
                self.refresh_system_volume()
                return
            self.pc.mute=cmd.endswith(':1'); self.pc.set('mute',self.pc.mute); self.status['mute']=str(int(self.pc.mute)); self.mute.config(text=tr('Slå lyd til') if self.pc.mute else tr('Slå lyd fra')); return
        if cmd.startswith('seek:'):
            if self.pc.process is not None and float(self.progress.cget('to'))>1: self.pc.set('time-pos',float(cmd.split(':',1)[1]))
            return
        if cmd.startswith('loopmode:'):
            self.pc_loop=int(cmd.split(':',1)[1]); self.local_auto=True; return
        self.note.config(text=tr('Denne funktion kræver en WiiM-enhed.'))

    def pc_tick(self):
        if self.closed: return
        if self.pc_mode:
            self.refresh_system_volume()
            self.pc_refresh()
        self.root.after(500,self.pc_tick)

    def pc_refresh(self):
        if self.pc.process is None: return
        result=self.pc.poll(); state=result['state']; self.set_playback(state); self.play_button.config(text='Ⅱ' if state=='playing' else '▶')
        if result.get('error'): self.error(result['error']); return
        if result.get('ended'):
            if self.dlna_track:
                if not self.dlna_track['manual_stop']: self.step_dlna(1,automatic=True)
            elif self.local_auto and self.local_index is not None: self.pc_step(1,automatic=True)
            return
        if state=='playing' and self.radio_current: self.active_station=self.radio_current; self.refresh_radio_marks()
        meta=result.get('metadata') or {}; meta={str(k).lower():str(v) for k,v in meta.items()} if isinstance(meta,dict) else {}
        if self.radio_current and state=='stopped':
            self.show_radio_album('')
            self.artist.config(text=radio_description(self.radio_current))
            return
        if self.radio_current:
            title=self.radio_current
            label=result.get('media-title')
            if isinstance(label,str) and '://' not in label and not label.endswith('.mp3'): meta['media-title']=label
            self.pc_radio_track(title,meta)
            artist=self.artist.cget('text')
        elif self.dlna_track:
            title,artist=self.refresh_dlna(meta)
        else:
            title=meta.get('title') or (self.local_queue[self.local_index].stem if self.local_index is not None else 'Musikstream'); artist=' • '.join(filter(None,[meta.get('artist'),meta.get('album'),tr('Afspilning på denne pc')]))
            if self.local_index is not None: self.pc_cover_search(meta)
        self.track.config(text=title); self.artist.config(text=artist); self.record_history(title,artist)
        total=max(0,result.get('duration') or 0); cur=max(0,result.get('time-pos') or 0); self.progress.configure(to=max(1,total)); self.progress.set(min(cur,total) if total else 0); self.times.config(text=fmt(cur*1000)+' / '+fmt(total*1000))
        params=result.get('audio-params') or {}; bitrate=result.get('audio-bitrate'); codec=result.get('audio-codec-name'); self.quality.config(text=' • '.join(filter(None,[codec, f"{params.get('samplerate')} Hz" if params.get('samplerate') else '', f'{round(bitrate/1000)} kbit/s' if bitrate else ''])))

    def select(self,ip):
        if self.pc_mode:
            self.reset_pc_art()
            self.pc.stop(); self.pc_mode=False; self.pc_source=None
            self.pc.volume=max(0,min(100,num(self.cfg.get('pc_volume'),35)))
            self.system_ready=False
        self.cfg['output']='wiim'
        self.clear_local_queue()
        self.eq_device=None; self.history_key=None; self.show_radio_album('')
        if self.volume_timer is not None: self.root.after_cancel(self.volume_timer)
        self.volume_timer=None; self.volume_pending=None; self.volume_inflight=False; self.volume_dragging=False; self.volume_known=False; self.fixed_volume=False; self.volume_revision+=1
        self.sync_volume(None); self.volume_controls()
        self.radio_current=None; self.radio_mode=None; self.radio_pending=None; self.radio_request+=1; self.cover_station=None; self.ip=ip; self.connection('connecting'); self.device_name.config(text=self.device.get().split(' • ')[0] or 'WiiM'); self.dashboard_info.config(text='IP: '+ip); self.artist.config(text=''); self.quality.config(text=''); self.generation+=1; self.status={}; self.cfg['ip']=ip; self.save(); self.art_url=''; self.art=None; self.cover.config(image='',text='♫'); self.track.config(text=tr('Forbinder …')); self.note.config(text=tr('Forbinder til ')+ip); self.refresh_settings(); self.group_snapshot=None; self.group_summary.config(text=tr('Multirum: ikke undersøgt')); self.refresh_group_playback()
        if self.current_page=='multiroom': self.refresh_group()
    def command(self,cmd):
        if cmd.startswith('MCUKeyShortClick:'):
            if self.local_busy: self.error(tr('Vent på at WiiM har modtaget musiknummeret')); return
            self.clear_local_queue()
        if not self.ip: self.error(tr('Vælg først en WiiM-enhed')); return
        ip=self.ip; gen=self.generation
        self.submit(lambda:checked(ip,cmd),lambda _: self.note.config(text=tr('Kommando sendt til ')+ip) if gen==self.generation else None)
    def transport(self,cmd):
        if self.dlna_track and cmd in ('prev','next'):
            self.step_dlna(1 if cmd=='next' else -1)
            return
        if self.dlna_track and cmd in ('stop','onepause'):
            self.dlna_track['manual_stop']=cmd=='stop'
            self.dlna_track['seen']=False
            self.dlna_track['stops']=0
            if cmd=='stop' and not self.pc_mode and self.radio_pending is not None:
                self.dlna_track['stop_after_request']=self.radio_pending
        if self.dlna_track and cmd.startswith('loopmode:'):
            self.dlna_track['loop']=int(cmd.split(':')[1])
            self.dlna_track['repeat']=cmd=='loopmode:0'
            self.dlna_buttons()
            return
        if self.pc_mode: self.pc_transport(cmd); return
        if self.local_busy and (cmd in ('next','prev','stop','onepause') or cmd.startswith('switchmode:')):
            self.error(tr('Vent på at WiiM har modtaget musiknummeret')); return
        if self.local_index is not None:
            if cmd in ('next','prev'):
                self.step_local(1 if cmd=='next' else -1); return
            if cmd=='stop': self.local_auto=False; self.local_seen=False; self.local_stops=0; self.local_tick=None
            elif cmd=='onepause' and self.playback=='playing': self.local_seen=False; self.local_tick=None; self.local_stops=0
            elif cmd.startswith('loopmode:'):
                self.local_loop=int(cmd.split(':')[1]); self.local_auto=True; return
        if cmd.startswith('switchmode:'): self.clear_local_queue()
        self.command('setPlayerCmd:'+cmd)
    def radio_home(self):
        self.show_page('home')
        self.home_canvas.yview_moveto(0)

    def play_url(self,url,dlna=None,stepping=False):
        if self.local_busy and not self.pc_mode: self.error(tr('Vent på at WiiM har modtaget musiknummeret')); return
        url=url.strip(); p=U.urlsplit(url)
        if p.scheme not in ('http','https') or not p.hostname: self.error(tr('Indtast et direkte HTTP- eller HTTPS-musiklink')); return
        station=next((name for name,_,link in RADIO_CATALOG if link==url),None)
        if not station:
            station=next((str(name)[:80] for name,link in self.cfg.get('radio',[]) if link==url),None)
        if not station and self.current_page=='favorites': station=tr('Radio')
        if dlna: station=None
        if self.pc_mode:
            if not stepping:
                self.clear_local_queue()
                self.pc_loop=4
            if self.pc_start(url,station=station):
                if dlna: self.start_dlna(dlna)
                if not stepping: self.radio_home()
            return
        if not self.ip: self.error(tr('Vælg først en WiiM-enhed')); return
        ip=self.ip; gen=self.generation; self.radio_request+=1; request=self.radio_request
        if not stepping: self.clear_local_queue()
        origin=self.current_page
        self.radio_pending=request; self.active_station=None; self.refresh_radio_marks()
        if stepping: self.dlna_buttons()
        def done(_):
            if gen!=self.generation or request!=self.radio_request: return
            self.show_radio_album('')
            self.chosen_url=url if station else None
            self.radio_pending=None; self.radio_current=station; self.radio_mode=None; self.radio_grace=time.monotonic()+8; self.art_url=''; self.cover_station=None
            if station:
                self.show_station(station); self.track.config(text=station); self.artist.config(text=radio_description(station))
            else: self.cover.config(image='',text='♫'); self.art=None
            if dlna:
                stop_after=stepping and self.dlna_track and self.dlna_track.get('stop_after_request')==request
                self.start_dlna(dlna)
                if stop_after:
                    self.transport('stop')
                    return
            self.note.config(text=tr('Afspilning sendt til ')+ip)
            if not stepping and self.current_page==origin: self.radio_home()
        def fail(e):
            if gen==self.generation and request==self.radio_request:
                self.radio_pending=None
                self.dlna_buttons()
                self.error(e)
        self.submit(lambda:checked(ip,'setPlayerCmd:play:'+url),done,fail)
    def station_icon(self,name,size):
        from PIL import ImageTk
        key=(name,size)
        if key not in self.station_icons:
            image=self.logo_image(name,size)
            self.station_icons[key]=ImageTk.PhotoImage(image)
        return self.station_icons[key]
    def show_station(self,name):
        if self.cover_station!=name:
            self.art_url=''
            self.cover_station=name
            self.paint_station()

    def paint_station(self):
        if not self.cover_station: return
        if self.album_image is not None and self.radio_album_url and self.radio_album_url[0]==self.cover_station:
            from PIL import ImageTk, ImageOps, Image
            self.radio_album_art=ImageTk.PhotoImage(ImageOps.fit(self.album_image,(MAIN_ART_SIZE,MAIN_ART_SIZE),method=Image.Resampling.LANCZOS))
            self.art=self.radio_album_art
        else:
            self.art=self.station_icon(self.cover_station,MAIN_ART_SIZE)
        self.cover.config(image=self.art,text='')
    def build_player(self):
        card=ttk.Frame(self.player,style='Card.TFrame',padding=10); card.pack(fill='x',pady=(0,10))
        heading=ttk.Frame(card,style='Card.TFrame',borderwidth=0); heading.pack(fill='x',pady=(0,5))
        ttk.Label(heading,text=tr('▥  Nu afspilles'),style='CardHeading.TLabel').pack(side='left')
        ttk.Button(heading,text=tr('Fuldskærm')+'  F11',command=self.toggle_full).pack(side='right',padx=(8,0))
        self.graph_box=self.graphics_menu(heading)
        self.graph_box.pack(side='right',padx=8)
        self.playback_label=ttk.Label(heading,text=tr('●  Afventer WiiM'),style='CardMuted.TLabel'); self.playback_label.pack(side='right')
        row=ttk.Frame(card,style='Card.TFrame',borderwidth=0); row.pack(fill='x')
        art=tk.Frame(row,width=MAIN_ART_SIZE+4,height=MAIN_ART_SIZE+4,bg='#102b2b',highlightbackground='#30514e',highlightthickness=1); art.pack(side='left',padx=(0,18)); art.pack_propagate(False); self.cover_frame=art
        self.cover=tk.Label(art,text='♫',anchor='center',font=('Sans',64),bg='#102b2b',fg=self.accent); self.cover.pack(fill='both',expand=True)
        info=ttk.Frame(row,style='Card.TFrame',borderwidth=0); info.pack(side='left',fill='both',expand=True)
        self.track=ttk.Label(info,text=tr('Ingen enhed valgt'),style='Track.TLabel',wraplength=500); self.track.pack(fill='x')
        self.artist=ttk.Label(info,text='',style='CardMuted.TLabel',wraplength=500); self.artist.pack(fill='x',pady=(4,0)); self.quality=ttk.Label(info,text='',style='CardMuted.TLabel'); self.quality.pack(fill='x')
        self.radio_album=ttk.Label(info,style='Card.TLabel',compound='left'); self.radio_album.pack(anchor='w')
        self.progress=ttk.Scale(info,from_=0,to=1); self.progress.pack(fill='x',pady=(5,0)); self.progress.bind('<ButtonRelease-1>',lambda _:self.transport('seek:'+str(int(self.progress.get())))); self.times=ttk.Label(info,text='0:00 / 0:00',style='CardMuted.TLabel'); self.times.pack(anchor='e')
        line=ttk.Frame(card,style='Card.TFrame',borderwidth=0); line.pack(in_=info,pady=(0,2))
        ttk.Button(line,text=tr('Bland'),width=6,command=lambda:self.transport('loopmode:3')).pack(side='left',padx=3)
        self.home_prev=ttk.Button(line,text='⏮',width=3,command=lambda:self.transport('prev')); self.home_prev.pack(side='left',padx=3)
        self.play_button=ttk.Button(line,text='▶',style='Play.TButton',command=lambda:self.transport('onepause')); self.play_button.pack(side='left',padx=4)
        self.home_next=ttk.Button(line,text='⏭',width=3,command=lambda:self.transport('next')); self.home_next.pack(side='left',padx=3)
        ttk.Button(line,text='■',width=3,command=lambda:self.transport('stop')).pack(side='left',padx=3)
        self.loop_choice=ttk.Combobox(line,state='readonly',width=11,values=['Normal',tr('Gentag alle'),tr('Gentag én')]); self.loop_choice.current(0); self.loop_choice.pack(side='left',padx=3); self.loop_choice.bind('<<ComboboxSelected>>',lambda _:self.transport('loopmode:'+str([4,0,1][self.loop_choice.current()])))
        v=ttk.Frame(card,style='Card.TFrame',borderwidth=0); v.pack(in_=info,fill='x',pady=(2,0)); self.mute=ttk.Button(v,text=tr('Slå lyd fra'),command=lambda:self.transport('mute:'+('0' if str(self.status.get('mute'))=='1' else '1'))); self.mute.pack(side='left'); self.volminus=ttk.Button(v,text='−',width=3,command=lambda:self.step_volume(-2)); self.volminus.pack(side='left',padx=(6,0)); self.volume_var=tk.DoubleVar(value=0); self.vol=ttk.Scale(v,from_=0,to=100,variable=self.volume_var,command=self.change_volume,takefocus=True); self.vol.pack(side='left',fill='x',expand=True,padx=5); self.volplus=ttk.Button(v,text='+',width=3,command=lambda:self.step_volume(2)); self.volplus.pack(side='left'); self.voltext=ttk.Label(v,text='—',style='Card.TLabel',width=7,anchor='e'); self.voltext.pack(side='left'); self.vol.bind('<ButtonPress-1>',self.volume_press); self.vol.bind('<ButtonRelease-1>',self.volume_release); self.vol.bind('<Button-4>',lambda _:self.step_volume(2)); self.vol.bind('<Button-5>',lambda _:self.step_volume(-2)); self.vol.bind('<Left>',lambda _:self.step_volume(-1)); self.vol.bind('<Right>',lambda _:self.step_volume(1)); self.volume_hint=ttk.Label(card,text='',style='CardMuted.TLabel',wraplength=460); self.volume_hint.pack(in_=info,anchor='w'); self.volume_controls()
        self.wave=tk.Canvas(card,height=146 if self.graph>=4 else 95,bg='#10191b',highlightthickness=0,borderwidth=0); self.wave.pack(fill='x',pady=(8,0)); self.wave.bind('<Configure>',lambda _:self.draw_wave()); self.draw_wave()
        # Keep the full-size artwork without clipping controls at narrower window widths.
        def fit_player_controls(event=None):
            available=max(1, row.winfo_width()-art.winfo_width()-18)
            narrow=available<max(line.winfo_reqwidth(),v.winfo_reqwidth())+8
            target=card if narrow else info
            if str(line.pack_info().get('in'))!=str(target):
                for widget in (line,v,self.volume_hint): widget.pack_forget()
                before=({'before':self.wave} if self.wave.winfo_manager() else {}) if narrow else {'in_':info}
                line.pack(pady=(0,2),**before)
                v.pack(fill='x',pady=(2,0),**before)
                self.volume_hint.pack(anchor='w',**before)
            wrap=max(80,available-8)
            for label in (self.track,self.artist,self.quality,self.radio_album):
                if int(label.cget('wraplength') or 0)!=wrap: label.configure(wraplength=wrap)
            self.volume_hint.configure(wraplength=max(80,(card.winfo_width()-24 if narrow else wrap)))
        row.bind('<Configure>',fit_player_controls,add='+')
        lower=ttk.Frame(self.player); lower.pack(fill='both',expand=True); lower.columnconfigure(0,weight=3); lower.columnconfigure(1,weight=2); lower.rowconfigure(0,weight=1)
        radio=ttk.Frame(lower,style='Card.TFrame',padding=8); radio.grid(row=0,column=0,sticky='nsew',padx=(0,6)); rh=ttk.Frame(radio,style='Card.TFrame',borderwidth=0); rh.pack(fill='x',pady=(0,6)); ttk.Label(rh,text=tr('◉  Dansk radio'),style='CardHeading.TLabel').pack(side='left'); ttk.Button(rh,text=tr('Al radio ›'),command=lambda:self.show_page('radio')).pack(side='right')
        for name in ('DR P1','DR P3','Radio Soft','NOVA','Radio Als'):
            station=next(st for st in DANISH_RADIO if st[0]==name); r=ttk.Frame(radio,style='Card.TFrame',borderwidth=0); r.pack(fill='x',pady=1)
            mark=ttk.Label(r,text=' ',width=2,style='Connected.TLabel'); mark.pack(side='left'); self.quick_radio_marks[name]=mark
            logo_label=ttk.Label(r,image=self.station_icon(name,38),style='Card.TLabel'); logo_label.pack(side='left',padx=(0,9)); self.quick_logo_labels[name]=logo_label
            labels=ttk.Frame(r,style='Card.TFrame',borderwidth=0); labels.pack(side='left',fill='x',expand=True); ttk.Label(labels,text=name,style='Card.TLabel').pack(anchor='w'); ttk.Label(labels,text=tr(station[1]),style='CardMuted.TLabel').pack(anchor='w'); ttk.Button(r,text='▶',style='Accent.TButton',width=3,command=lambda url=station[2]:self.play_url(url)).pack(side='right')
        d=ttk.Frame(lower,style='Card.TFrame',padding=10); d.grid(row=0,column=1,sticky='nsew',padx=(6,0)); ttk.Label(d,text=tr('▣  WiiM-enhed'),style='CardHeading.TLabel').pack(anchor='w',pady=(0,5))
        self.device_name=ttk.Label(d,text=tr('Ingen enhed valgt'),style='CardHeading.TLabel',wraplength=220); self.device_name.pack(anchor='w',pady=(3,6)); self.device_status=ttk.Label(d,text=tr('●  Ikke forbundet'),style='CardMuted.TLabel'); self.device_status.pack(anchor='w'); self.dashboard_info=ttk.Label(d,text=tr('Tilslut din WiiM til samme netværk.'),style='CardMuted.TLabel',wraplength=220); self.dashboard_info.pack(anchor='w',pady=(8,8))
        ttk.Button(d,text=tr('Vælg enhed / tilføj IP …'),command=lambda:self.show_page('settings')).pack(fill='x',pady=4); ttk.Button(d,text=tr('↻  Genopfrisk forbindelse'),command=self.scan).pack(fill='x',pady=4)
        self.group_summary=ttk.Label(d,text=tr('Multirum: ikke undersøgt'),style='CardMuted.TLabel',wraplength=220); self.group_summary.pack(anchor='w',pady=(6,0)); self.group_playback=ttk.Label(d,text='',style='CardMuted.TLabel',wraplength=220); self.group_playback.pack(anchor='w'); ttk.Button(d,text=tr('▣  Multirum'),command=lambda:self.show_page('multiroom')).pack(fill='x',pady=4)
    def draw_wave(self):
        if not hasattr(self,'wave'): return
        self.paint_wave(self.wave)
        glow=int(95+110*max(self.bands)) if self.bands is not None else int(95+110*(0.5+0.5*math.sin(self.wave_phase*0.7)))
        self.cover_frame.config(highlightbackground=f'#35{glow:02x}91' if self.playback=='playing' else '#30514e',highlightthickness=2 if self.playback=='playing' else 1)
        if self.mini is not None: self.paint_wave(self.mini_wave)
        if self.full is not None: self.paint_wave(self.full_wave)
    def paint_wave(self,canvas):
        canvas.delete('wave'); width=canvas.winfo_width(); height=canvas.winfo_height()
        if width<10 or height<10: return
        playing=self.playback=='playing'
        live=playing and self.pc_mode and self.bands is not None
        if self.spectrum_mode=='off':
            canvas.delete('plate'); canvas.dial_state=None
            return
        if self.graph>=4 and height>60:
            meters(canvas,width,height,self.graph==5,playing,self.spectrum.meter if live else None,self.wave_phase)
            return
        if getattr(canvas,'dial_state',None):
            canvas.delete('plate'); canvas.dial_state=None
        large=height>50
        top=22 if large else 3
        bottom=height-5
        if large:
            label=tr('PC · FREKVENSSPEKTRUM') if live else tr('ANIMATION') if playing else tr('LYDGRAFIK')
            canvas.create_text(10,11,text=label,anchor='w',fill='#98b8b6',font=('Sans',8,'bold'),tags='wave')
            if live:
                canvas.create_text(width-10,11,text='35 Hz     —     11 kHz',anchor='e',fill='#98b8b6',font=('Sans',8),tags='wave')
        count=max(12,min(56,(width-16)//9))
        pitch=(width-16)/count
        points=[]
        for i in range(count):
            if live:
                lo=i*len(self.bands)//count
                hi=max(lo+1,(i+1)*len(self.bands)//count)
                level=float(max(self.bands[lo:hi]))
            elif playing:
                level=(.25+.7*math.sin(math.pi*(i+.5)/count))*(.2+.8*abs(math.sin(i*.49+self.wave_phase)*math.cos(i*.22-self.wave_phase*.67)))
            else: level=0.
            x=8+(i+.5)*pitch
            half=min(6,pitch*.35)
            y=bottom-2-level*(bottom-top-3)
            color=('#%02x%02x%02x'%(int(37+64*level),int(136+105*level),int(170+40*(1-level)))) if playing else '#344b49'
            if self.graph==1:
                mid=(bottom+top)/2
                span=(bottom-y)*.45
                canvas.create_line(x,mid-span,x,mid+span,fill=color,width=half*1.55,capstyle='round',tags='wave')
            elif self.graph==2:
                points.extend((x,y))
            elif self.graph==3:
                gap=max(5,(bottom-top)/13)
                r=min(half*.78,gap*.38)
                for j in range(1+int(level*(bottom-top-4)/gap)):
                    cy=bottom-r-j*gap
                    canvas.create_oval(x-r,cy-r,x+r,cy+r,fill=('#ffba74' if j*gap>(bottom-top)*.77 else color),outline='',tags='wave')
            else:
                canvas.create_rectangle(x-half,y,x+half,bottom,fill=color,outline='',tags='wave')
                if level>.06:
                    canvas.create_rectangle(x-half,y,x+half,y+2,fill='#b0ffe1',outline='',tags='wave')
        if points:
            canvas.create_polygon(points+[points[-2],bottom+2,points[0],bottom+2],fill='#163f41',outline='',tags='wave')
            canvas.create_line(points,fill=self.accent if playing else '#344b49',smooth=True,width=3,tags='wave')
    def animate_wave(self):
        self.wave_timer=None
        if self.closed or self.playback!='playing': return
        self.wave_phase+=0.24
        if self.full is not None or (self.current_page=='home' and self.root.winfo_ismapped()) or (self.mini is not None and self.mini.winfo_ismapped()):
            if self.spectrum_mode!='live' or not self.pc_mode:
                if self.spectrum.proc is not None: self.spectrum.stop()
                self.bands=None
            else: self.bands=self.spectrum.sample()
            self.draw_wave()
        elif self.spectrum.proc is not None:
            self.spectrum.stop()
            self.bands=None
        self.wave_timer=self.root.after(45 if self.pc_mode else 80,self.animate_wave)
    def stop_wave(self):
        self.spectrum.stop(); self.bands=None
        if self.wave_timer is not None:
            self.root.after_cancel(self.wave_timer); self.wave_timer=None
    def set_playback(self,state):
        changed=state!=self.playback; self.playback=state
        text={'playing':tr('●  Afspiller'),'paused':tr('Ⅱ  Pause'),'stopped':tr('■  Stoppet'),'buffering':tr('◌  Indlæser …'),'offline':tr('●  Forbindelse mistet'),'unknown':tr('●  Afventer WiiM')}[state]
        self.playback_label.config(text=text,style='Connected.TLabel' if state=='playing' else 'CardMuted.TLabel')
        if state!='playing': self.stop_wave()
        if state in ('offline','stopped') and (self.song_info!=('','') or self.cover_station):
            self.show_radio_album('')
            if self.radio_current: self.artist.config(text=radio_description(self.radio_current))
        if changed: self.draw_wave()
        if state=='playing' and self.wave_timer is None: self.animate_wave()
        if state!='playing': self.active_station=None
        self.refresh_radio_marks(); self.refresh_group_playback()
    def refresh_radio_marks(self):
        active=self.active_station if self.playback=='playing' else None
        for name,mark in self.quick_radio_marks.items(): mark.config(text='●' if name==active else ' ')
        if hasattr(self,'fixed_radio'):
            for iid in self.fixed_radio.get_children():
                name=RADIO_CATALOG[int(iid)][0]; on=name==active
                self.fixed_radio.set(iid,'name',('●  ' if on else '')+name)
                self.fixed_radio.item(iid,tags=('playing',) if on else ())
    def refresh_group_playback(self):
        if not hasattr(self,'group_tree'): return
        state=self.group_snapshot; active=self.playback=='playing'; confirmed=bool(state and not state['follower']); members=state['members'] if confirmed else {}
        for addr in self.group_tree.get_children():
            own=addr==self.ip; grouped=addr in members
            playing=active and (own or grouped)
            text=(tr('●  Afspiller') if own else tr('●  Gruppe aktiv')) if playing else ('Pause' if own and self.playback=='paused' else '—')
            self.group_tree.set(addr,'playback',text); self.group_tree.item(addr,tags=('playing',) if playing else ())
        text=f"{tr('●  Gruppe afspiller • ')}{len(members) + 1}{tr(' enheder')}" if active and members else ''
        self.group_playback.config(text=text,style='Connected.TLabel' if text else 'CardMuted.TLabel')
    def volume_controls(self):
        enabled=bool(self.pc_mode or (self.ip and self.volume_known and not self.fixed_volume and not self.room_busy))
        for widget in (self.vol,self.volminus,self.volplus): widget.state(['!disabled'] if enabled else ['disabled'])
        self.volume_hint.config(text=tr('Fast lydstyrke er slået til på WiiM. Slå den fra under Lydindstillinger i WiiM Home.') if self.fixed_volume else ('' if enabled else tr('Afventer lydstyrke fra WiiM …')))
    def sync_volume(self,value):
        self.volume_sync=True
        try:
            if value is not None: self.volume_var.set(value)
            self.voltext.config(text='—' if value is None else f'{value} %')
        finally: self.volume_sync=False
    def volume_press(self,event):
        if event.widget.instate(['!disabled']): self.volume_dragging=True
    def volume_release(self,event):
        self.volume_dragging=False
    def step_volume(self,delta):
        custom=self.cfg.get('volume_steps',{}).get(self.ip or 'pc')
        if custom in (1,2,5,10): delta=custom if delta>0 else -custom
        if self.vol.instate(['!disabled']):
            value=max(0,min(100,round(self.vol.get())+delta)); self.sync_volume(value); self.change_volume(value)
        return 'break'
    def change_volume(self,value):
        if self.pc_mode:
            if not self.volume_sync:
                if self.system_ready:
                    level=max(0,min(100,round(float(value))))
                    self.voltext.config(text=f'{level} %')
                    self.system_changes['volume']=level
                    if self.volume_timer is not None: self.root.after_cancel(self.volume_timer)
                    self.volume_timer=self.root.after(65,self.send_system_volume)
                    return
                self.pc.volume=max(0,min(100,round(float(value)))); self.pc.set('volume',self.pc.volume); self.voltext.config(text=f'{self.pc.volume} %'); self.cfg['pc_volume']=self.pc.volume; self.save()
            return
        if self.volume_sync or not self.ip or not self.volume_known or self.fixed_volume or self.room_busy: return
        value=max(0,min(100,round(float(value)))); self.volume_revision+=1; self.volume_pending=value
        self.voltext.config(text=f'{value} %')
        if self.volume_timer is not None: self.root.after_cancel(self.volume_timer)
        self.volume_timer=self.root.after(180,self.send_volume)
    def send_system_volume(self):
        self.volume_timer=None
        if self.pc_mode and self.system_changes: self.refresh_system_volume()

    def send_volume(self):
        self.volume_timer=None
        if self.volume_inflight or self.volume_pending is None: return
        if not self.ip or self.fixed_volume: self.volume_pending=None; return
        ip=self.ip; gen=self.generation; value=self.volume_pending; device=self.renderers.get(ip); self.volume_pending=None; self.volume_inflight=True
        def work():
            try: return checked(ip,'setPlayerCmd:vol:'+str(value))
            except Exception as http_error:
                if not device or not any(':RenderingControl:' in k for k in device['services']): raise
                try: return soap(device,'RenderingControl','SetVolume',{'InstanceID':0,'Channel':'Master','DesiredVolume':value})
                except Exception as upnp_error: raise RuntimeError(f'{http_error}; UPnP: {upnp_error}') from upnp_error
        def finish(error=None):
            if gen!=self.generation: return
            self.volume_inflight=False; self.volume_revision+=1
            if error: self.error(tr('Lydstyrke: ')+str(error))
            else: self.note.config(text=f"{tr('Lydstyrke sendt til WiiM: ')}{value} %")
            if self.volume_pending is not None and self.volume_timer is None: self.send_volume()
        self.submit(work,lambda _:finish(),finish)
    def update_volume_status(self,s,revision=None):
        if revision is not None and revision!=self.volume_revision: return
        if self.volume_dragging or self.volume_pending is not None or self.volume_inflight or self.room_busy: return
        value=num(s.get('vol'),-1)
        if 0<=value<=100:
            self.volume_known=True; self.sync_volume(value); self.volume_controls()
    def poll(self):
        if self.ip and not self.polling:
            ip=self.ip; gen=self.generation; revision=self.volume_revision; radio_request=self.radio_request; device=self.renderers.get(ip); self.polling=True
            def work():
                s=api(ip,'getPlayerStatus')
                if not isinstance(s,dict): raise ValueError(tr('Uventet status fra WiiM'))
                try: m=api(ip,'getMetaInfo')
                except Exception: m={}
                # UPnP current URI identifies stations even when song titles change.
                if device and any(':AVTransport:' in k for k in device['services']):
                    try:
                        media=soap(device,'AVTransport','GetMediaInfo',{'InstanceID':0})
                        uri=next((x.text for x in media.iter() if localtag(x.tag)=='CurrentURI' and x.text),'')
                        if uri: s['currentURI']=uri
                    except Exception: pass
                return s,m if isinstance(m,dict) else {}
            def done(value):
                self.polling=False
                if gen==self.generation: self.update_player(*value,volume_revision=revision,radio_revision=radio_request)
            def fail(e):
                self.polling=False
                if gen==self.generation: self.connection('offline'); self.error(e)
            self.submit(work,done,fail)
        self.root.after(1000 if self.local_index is not None or self.dlna_track else 2500,self.poll)
    def update_player(self,s,m,volume_revision=None,radio_revision=None):
        sources={'1':'AirPlay','2':'DLNA','3':'Wi-Fi','10':'Wi-Fi','20':'Wi-Fi','4':'Line In','40':'Line In','60':'Line In','5':'Bluetooth','41':'Bluetooth','6':'S/PDIF','43':'S/PDIF','11':'USB','51':'USB','31':'Spotify Connect','49':'HDMI','99':tr('Multirum')}
        mode=str(s.get('mode','—'))
        self.active_input.config(text=tr('Lydkilde')+' · '+sources.get(mode,mode)+'    '+tr('Lydstyrke')+' · '+str(s.get('vol','—'))+' %')
        self.connection('connected'); self.set_playback(playback_state(s)); self.play_button.config(text='Ⅱ' if self.playback=='playing' else '▶'); self.status=s; meta=m.get('metaData',m.get('metadata',m)); meta=meta if isinstance(meta,dict) else {}; title=meta.get('title') or decoded(s.get('Title')) or tr('Ingen titel'); artist=meta.get('artist') or decoded(s.get('Artist')); album=meta.get('album') or decoded(s.get('Album')); self.track.config(text=title); self.artist.config(text=' • '.join(filter(None,[artist,album]))); self.quality.config(text=audio_details(s,meta)); total=num(s.get('totlen')); cur=num(s.get('curpos')); self.progress.configure(to=max(1,total/1000)); self.progress.set(cur/1000); self.times.config(text=fmt(cur)+' / '+fmt(total)); self.update_volume_status(s,volume_revision); self.mute.config(text=tr('Slå lyd til') if str(s.get('mute'))=='1' else tr('Slå lyd fra')); art=meta.get('albumArtURI') or meta.get('albumArtUrl') or meta.get('artUrl') or ''
        if self.radio_pending is not None or (radio_revision is not None and radio_revision!=self.radio_request):
            self.active_station=None; self.refresh_radio_marks(); return
        if self.dlna_track:
            track=self.dlna_track
            uris=[decoded(s.get(k)).strip() for k in ('currentURI','currentUri','uri','url','streamUrl') if s.get(k)]
            uris=[u for u in uris if u.lower() not in ('unknown','not_implemented','no_media_present','0')]
            match=any(U.unquote(u)==U.unquote(track['url']) for u in uris)
            if match or not uris or time.monotonic()<track['until']:
                if match: track['until']=0
                title,artist=self.refresh_dlna(meta if match or not uris else {})
                self.record_history(title,artist)
                if match or not uris: self.observe_dlna_end(s,match)
                return
            self.dlna_track=None
            self.dlna_buttons()
            self.radio_album.config(text='')
            self.art=None
            self.cover.config(image='',text='♫')
        local_title=self.observe_local(s)
        if local_title:
            if title==tr('Ingen titel') or re.search(r'(?:^|/)[0-9]+\.[a-z0-9]+$',str(title)): title=local_title
            self.track.config(text=title); self.artist.config(text=' • '.join(filter(None,[artist,album,tr('Musik på pc')]))); self.show_local_cover(self.local_queue[self.local_index])
        station=None if local_title else station_match(s,meta)
        # Keep the station identity while showing track artwork. On source changes,
        # discard our last selection; many radio streams have no station metadata.
        mode=str(s.get('mode','')); previous_mode=getattr(self,'radio_mode',None)
        self.radio_mode=mode
        if local_title: self.radio_current=None
        elif station: self.radio_current=station
        elif self.radio_current and getattr(self,'chosen_url',None) and self.chosen_url in [s.get(k) for k in ('uri','url','currentURI','currentUri','streamUrl')] and s.get('status')!='stop': pass
        elif (previous_mode and mode and mode!=previous_mode) or (time.monotonic()>getattr(self,'radio_grace',0) and any(str(s.get(k,'')) for k in ('uri','url','currentURI','currentUri','streamUrl'))):
            self.radio_current=None
        elif s.get('status')=='stop' and time.monotonic()>getattr(self,'radio_grace',0): self.radio_current=None
        self.active_station=self.radio_current if self.playback=='playing' else None; self.refresh_radio_marks(); self.record_history(title,artist)
        if self.radio_current:
            self.show_station(self.radio_current); self.track.config(text=self.radio_current)
            if self.playback not in ('stopped','offline'):
                self.radio_track(self.radio_current,'' if title==tr('Ingen titel') else title,artist,art)
            else: self.show_radio_album('')
            return
        self.show_radio_album('')
        if local_title: return
        self.local_cover_key=None
        if self.cover_station is not None:
            self.cover_station=None; self.art_url=''; self.art=None; self.cover.config(image='',text='♫')
        if art!=self.art_url:
            self.art_url=art; self.cover.config(image='',text='♫'); self.art=None
            if isinstance(art,str) and U.urlsplit(art).scheme in ('http','https'):
                def image_work():
                    from PIL import Image
                    import io
                    im=Image.open(io.BytesIO(fetch(art,limit=8_000_000))); im.thumbnail((MAIN_ART_SIZE,MAIN_ART_SIZE)); return im.copy()
                def show(im):
                    if self.art_url!=art: return
                    from PIL import ImageTk
                    self.art=ImageTk.PhotoImage(im); self.cover.config(image=self.art,text='')
                self.submit(image_work,show,lambda _:None)
    def graphics_menu(self,parent):
        box=ttk.Combobox(parent,state='readonly',values=self.graphics,width=12)
        box.current(self.graph)
        def change(_):
            self.graph=box.current()
            self.wave.configure(height=146 if self.graph>=4 else 95)
            self.cfg['graph']=self.graph
            self.save()
            self.graph_box.current(self.graph)
            self.draw_wave()
        box.bind('<<ComboboxSelected>>',change)
        return box

    def toggle_full(self,event=None):
        if self.full is not None:
            self.exit_full()
            return 'break'
        if self.mini is not None: self.restore_main()
        win=self.full=tk.Toplevel(self.root)
        win.title('Home Audio Player')
        win.configure(bg='#090f11')
        win.geometry(f'{win.winfo_screenwidth()}x{win.winfo_screenheight()}+0+0')
        win.attributes('-fullscreen',True)
        win.protocol('WM_DELETE_WINDOW',self.exit_full)
        win.bind('<Escape>',self.exit_full)
        win.bind('<F11>',self.toggle_full)
        win.bind('<space>',lambda e: None if isinstance(e.widget,ttk.Button) else self.media_key('onepause'))
        win.focus_set()
        bar=tk.Frame(win,bg='#090f11')
        bar.pack(fill='x',padx=32,pady=18)
        tk.Label(bar,text='HOME AUDIO PLAYER',font=('Sans',12,'bold'),bg='#090f11',fg=self.accent).pack(side='left')
        ttk.Button(bar,text=tr('Luk fuldskærm')+'  ·  Esc',command=self.exit_full).pack(side='right')
        self.graphics_menu(bar).pack(side='right',padx=12)
        controls=tk.Frame(win,bg='#090f11')
        controls.pack(side='bottom',pady=(0,18))
        self.full_buttons={}
        for cmd,label in [('prev','⏮ Forrige'),('onepause','▶ Afspil'),('next','⏭ Næste sang'),('stop','■ Stop')]:
            button=ttk.Button(controls,text=tr(label),width=14,
                              style='Accent.TButton' if cmd=='onepause' else 'TButton',
                              command=lambda action=cmd:self.full_action(action))
            button.pack(side='left',padx=5,ipady=6)
            self.full_buttons[cmd]=button
        self.full_wave=tk.Canvas(win,bg='#10191b',height=max(80,win.winfo_screenheight()//5-48),highlightthickness=0)
        if self.spectrum_mode!='off': self.full_wave.pack(side='bottom',fill='x',padx=32,pady=(0,25))
        self.full_wave.bind('<Configure>',lambda _:self.paint_wave(self.full_wave) if self.full else None)
        self.full_body=tk.Canvas(win,bg='#090f11',highlightthickness=0)
        self.full_body.pack(fill='both',expand=True,padx=32)
        self.full_key=None
        self.refresh_full()
        return 'break'

    def exit_full(self,event=None):
        if self.full is not None:
            self.root.after_cancel(self.full_timer)
            self.full.destroy()
            self.full=self.full_logo=self.full_cover=self.full_key=None
            self.root.focus_set()
        return 'break'

    def full_action(self,action):
        self.transport(action)
        if self.full is not None:
            self.full.focus_set()
            self.update_full_buttons()

    def update_full_buttons(self):
        ready=self.pc_mode or bool(self.ip and not self.local_busy and self.playback!='offline')
        local=self.local_index is not None
        repeat=(self.pc_loop if self.pc_mode else self.local_loop)==0
        for cmd,button in self.full_buttons.items():
            enabled=ready
            if cmd in ('prev','next'):
                if self.dlna_track:
                    enabled=ready and self.dlna_target(1 if cmd=='next' else -1) is not None
                elif local:
                    target=self.local_index+(1 if cmd=='next' else -1)
                    enabled=ready and len(self.local_queue)>1 and (repeat or 0<=target<len(self.local_queue))
                elif self.pc_mode or self.radio_current: enabled=False
            elif cmd=='onepause':
                button.config(text=tr('Ⅱ Pause' if self.playback=='playing' else '▶ Afspil'))
                if self.pc_mode and self.pc_source is None: enabled=False
            elif cmd=='stop' and self.playback=='stopped': enabled=False
            button.state(['!disabled'] if enabled else ['disabled'])

    def refresh_full(self):
        if self.full is None: return
        self.full_timer=self.root.after(180,self.refresh_full)
        self.update_full_buttons()
        c=self.full_body
        w,h=c.winfo_width(),c.winfo_height()
        if min(w,h)<120: return
        key=(w,h,self.track.cget('text'),self.artist.cget('text'),self.playback_label.cget('text'),self.art,self.album_image,self.cover_station,self.song_info)
        if key==self.full_key: return
        self.full_key=key
        c.delete('all')
        from PIL import ImageTk, ImageOps
        local_art=self.pc_mode and self.pc_art_image is not None
        size=int(min(w*.49,h*.95) if local_art else min(w*.43,h*.88))
        x=size+max(24,int(w*.05))
        avail=w-x-12
        self.full_cover=None
        if self.cover_station and self.album_image is not None:
            self.full_cover=ImageTk.PhotoImage(ImageOps.fit(self.album_image,(size,size)))
            self.full_logo=None
        elif self.cover_station:
            self.full_logo=ImageTk.PhotoImage(self.logo_image(self.cover_station,size))
        elif local_art:
            self.full_logo=ImageTk.PhotoImage(ImageOps.contain(self.pc_art_image,(size,size)))
        elif self.art:
            self.full_logo=ImageTk.PhotoImage(ImageOps.contain(ImageTk.getimage(self.art),(size,size)))
        else: self.full_logo=None
        if self.full_cover or self.full_logo: c.create_image(size//2,h//2,image=self.full_cover or self.full_logo)
        else: c.create_text(size//2,h//2,text='♫',fill=self.accent,font=('Sans',size//3))
        artist,title=self.song_info
        radio=bool(artist or title)
        lines=[(self.playback_label.cget('text'),14,self.accent),
               (self.track.cget('text'),max(20,min(44,w//32)),'#f1f8f6'),
               (title if radio else self.artist.cget('text'),max(15,min(30,w//46)),'#e0ece9'),
               (artist,max(14,min(24,w//55)),self.accent)]
        y=0
        for value,font,color in lines:
            if not value: continue
            item=c.create_text(x,y,text=str(value)[:110],anchor='nw',width=avail,fill=color,font=('Sans',font,'bold'),tags='info')
            y=c.bbox(item)[3]+14
        c.move('info',0,max(0,(h-y)//2))

    def pc_radio_track(self,station,meta):
        artist,title=nowplaying.stream_song(station,meta)
        art=next((meta[k] for k in ('albumarturi','albumarturl','arturl','coverurl') if meta.get(k)), '')
        if station in DR_LOGOS and self.online_covers.get() and self.playback=='playing':
            if station!=self.dr_station:
                self.dr_station=station
                self.dr_next=0
                self.dr_data=None
            if time.monotonic()>=self.dr_next and not self.dr_busy:
                self.dr_busy=True
                self.dr_next=time.monotonic()+30
                url=next(u for n,_,u in DANISH_RADIO if n==station)
                def receive(data):
                    self.dr_busy=False
                    if self.pc_mode and self.radio_current==station and self.online_covers.get():
                        if data: self.dr_data=data
                self.submit(lambda:nowplaying.dr_track(station,url),receive,lambda _:receive(None))
            if self.dr_data and self.dr_data[2]>time.time():
                artist,title=self.dr_data[:2]
        self.song_info=(artist,title)
        self.artist.config(text='  •  '.join(filter(None,[artist,title])) or radio_description(station))
        self.show_radio_album(art,artist,title)
        if not art and not (artist and title) and self.playback=='playing':
            self.radio_album.config(text=tr('Afventer kunstner og sangtitel …'))

    def radio_track(self,station,title,artist,art=''):
        artist,title=nowplaying.song(station,title,artist)
        self.song_info=(artist,title)
        self.artist.config(text='  •  '.join(filter(None,[artist,title])) or radio_description(station))
        self.show_radio_album(art,artist,title)

    def toggle_covers(self):
        self.cfg['online_covers']=self.online_covers.get()
        self.save()
        self.radio_album_url=None
        self.show_radio_album('')

    def show_radio_album(self,url,artist='',title=''):
        url=url if isinstance(url,str) and url.startswith(('http://','https://')) else ''
        online=bool(artist and title and self.online_covers.get())
        if not artist and not title: self.song_info=('','')
        key=(self.radio_current,url,artist,title,online)
        if self.radio_album_url==key and time.monotonic()<self.cover_retry: return
        self.cover_retry=float('inf')
        self.radio_album_url=key
        self.album_image=self.radio_album_art=None
        self.radio_album.config(image='',text='')
        if self.radio_current:
            if self.cover_station!=self.radio_current: self.show_station(self.radio_current)
            else: self.paint_station()
        if not url and not online:
            if artist and title: self.radio_album.config(text=tr('Onlineopslag er slået fra'))
            return
        self.radio_album.config(text=tr('Søger efter albumcover …'))
        def work():
            # A renderer may report the station logo as its albumArtURI for every song.
            if online:
                try:
                    matched=nowplaying.lookup(artist,title)
                    if matched is not None: return matched
                except Exception:
                    if not url: raise
            if url:
                return nowplaying.decode(fetch(url,limit=2500000))
        def current():
            return self.radio_album_url is key and self.radio_current==key[0] and self.cover_station==key[0]
        def done(im):
            if not current(): return
            if im is None:
                self.cover_retry=time.monotonic()+50
                self.radio_album.config(text=tr('Intet matchende cover · prøver igen'))
                return
            self.album_image=im
            self.paint_station()
            self.radio_album.config(text='')
        def failure(_):
            if current():
                self.cover_retry=time.monotonic()+25
                self.radio_album.config(text=tr('Coveropslag mislykkedes · prøver igen'))
        self.submit(work,done,failure)

    def build_local_music(self):
        page=self.pages['local']
        ttk.Label(page,text=tr('♫  Musik på pc'),style='Title.TLabel').pack(anchor='w',pady=(4,8))
        ttk.Label(page,text=tr('Vælg musikfiler, og afspil dem på denne pc, en WiiM eller en multirumsgruppe. Vælg lydudgang øverst.'),wraplength=690,style='Muted.TLabel').pack(anchor='w')
        bar=ttk.Frame(page); bar.pack(fill='x',pady=8)
        ttk.Button(bar,text=tr('Tilføj musikfiler …'),command=self.choose_local_files).pack(side='left',padx=(0,5))
        ttk.Button(bar,text=tr('Tilføj musikmappe …'),command=self.choose_local_folder).pack(side='left',padx=5)
        ttk.Button(bar,text=tr('Fjern valgte'),command=self.remove_local_files).pack(side='left',padx=5)
        ttk.Button(bar,text=tr('Ryd liste'),command=lambda:self.set_local_files([])).pack(side='left',padx=5)
        ttk.Checkbutton(page,text=tr('Find manglende covers online med kunstner og titel'),variable=self.local_lookup,command=self.toggle_local_lookup).pack(anchor='w',pady=(0,5))
        table=ttk.Frame(page); table.pack(fill='both',expand=True)
        self.local_tree=ttk.Treeview(table,columns=('title','format','folder'),show='headings',selectmode='extended')
        for key,label,width in [('title',tr('Titel / filnavn'),270),('format','Format',75),('folder',tr('Mappe'),290)]:
            self.local_tree.heading(key,text=label); self.local_tree.column(key,width=width,stretch=key!='format')
        scroll=ttk.Scrollbar(table,orient='vertical',command=self.local_tree.yview); self.local_tree.configure(yscrollcommand=scroll.set); scroll.pack(side='right',fill='y'); self.local_tree.pack(side='left',fill='both',expand=True)
        self.local_tree.bind('<Double-1>',lambda _:self.play_local(True))
        bar=ttk.Frame(page); bar.pack(fill='x',pady=8)
        ttk.Button(bar,text=tr('▶ Afspil fra valgt'),style='Accent.TButton',command=lambda:self.play_local(True)).pack(side='left',padx=(0,6))
        ttk.Button(bar,text=tr('Kun valgt nummer'),command=lambda:self.play_local(False)).pack(side='left',padx=6)
        ttk.Button(bar,text=tr('⏮ Forrige'),command=lambda:self.transport('prev')).pack(side='left',padx=3)
        ttk.Button(bar,text=tr('⏭ Næste'),command=lambda:self.transport('next')).pack(side='left',padx=3)
        ttk.Button(bar,text='Stop',command=lambda:self.transport('stop')).pack(side='left',padx=3)
        self.local_label=ttk.Label(page,text=tr('Ingen musikfiler valgt'),style='Muted.TLabel',wraplength=690); self.local_label.pack(anchor='w',pady=4)
        ttk.Label(page,text=tr('Ved pc-afspilning bruges systemets lydudgang, uden netværksdeling. Ved WiiM-afspilning skal pc og WiiM være på samme netværk; kun valgte filer deles via midlertidige links.'),style='Muted.TLabel',wraplength=690).pack(anchor='w',pady=4)
    def set_local_files(self,files):
        self.local_files=list(files); self.local_tree.delete(*self.local_tree.get_children())
        for i,p in enumerate(self.local_files): self.local_tree.insert('', 'end',iid=str(i),values=(p.stem,p.suffix[1:].upper(),str(p.parent)))
        self.local_label.config(text=f"{len(self.local_files)}{tr(' musikfiler på listen')}")
    def choose_local_files(self):
        files=filedialog.askopenfilenames(parent=self.root,title=tr('Vælg musikfiler'),filetypes=[(tr('Musikfiler'),' '.join('*'+s for s in AUDIO_TYPES)),(tr('Alle filer'),'*')])
        if files: self.set_local_files(audio_files([*self.local_files,*files]))
    def choose_local_folder(self):
        folder=filedialog.askdirectory(parent=self.root,title=tr('Vælg musikmappe'))
        if not folder: return
        self.local_label.config(text=tr('Søger efter musik i mappen …'))
        self.submit(lambda:folder_files(folder),lambda files:self.set_local_files(audio_files([*self.local_files,*files])))
    def remove_local_files(self):
        selected=set(self.local_tree.selection()); self.set_local_files([p for i,p in enumerate(self.local_files) if str(i) not in selected])
    def stop_local_server(self):
        if getattr(self,'local_server',None): self.local_server.close(); self.local_server=None
    def reset_local_end(self):
        self.local_duration=0; self.local_elapsed=0; self.local_tick=None; self.local_stops=0; self.local_mode=None
    def clear_local_queue(self):
        self.dlna_track=None
        self.dlna_buttons()
        self.local_cover_key=None; self.local_queue=[]; self.local_urls=[]; self.local_index=None; self.local_auto=False; self.local_seen=False; self.local_position=(0,0); self.local_titles={}; self.local_loop=4; self.reset_local_end()
    def play_local(self,playlist=False):
        if not self.ip and not self.pc_mode: self.error(tr('Vælg først en WiiM-enhed')); return
        if (self.local_busy and not self.pc_mode) or not self.local_files: return
        selected=self.local_tree.selection()
        if not selected and not playlist: self.error(tr('Vælg et musiknummer først')); return
        index=min(map(int,selected)) if selected else 0
        files=list(self.local_files)
        if audio_files(files)!=files:
            self.error(tr('En eller flere filer er flyttet eller slettet. Tilføj dem igen.')); return
        if self.pc_mode:
            self.clear_local_queue(); self.local_queue=files; self.local_auto=playlist; self.pc_loop=4; self.pc_play_track(index)
            if self.local_index==index: self.radio_home()
            return
        try:
            address=route_address(self.ip)
            if self.local_server is None or self.local_server.address!=address:
                self.stop_local_server(); self.local_server=MusicServer(address)
            urls,_=self.local_server.publish(files)
        except (OSError,ValueError) as e: self.error(e); return
        self.clear_local_queue(); self.local_queue=files; self.local_urls=urls; self.local_titles=dict(self.local_server.titles); self.local_auto=playlist
        self.send_local_track(index)
    def step_local(self,delta):
        if self.local_index is None or self.local_busy: return
        index=self.local_index+delta
        if not 0<=index<len(self.local_queue):
            if self.local_loop==0: index%=len(self.local_queue)
            else:
                if delta>0: self.local_seen=False; self.local_stops=0
                self.note.config(text=tr('Sidste nummer på listen') if delta>0 else tr('Første nummer på listen')); return
        self.send_local_track(index)
    def send_local_track(self,index):
        if not self.ip or self.local_busy or not 0<=index<len(self.local_urls): return
        ip=self.ip; gen=self.generation; url=self.local_urls[index]; path=self.local_queue[index]
        if not path.is_file(): self.error(tr('Musikfilen findes ikke længere: ')+path.name); return
        self.local_busy=True; self.radio_request+=1; request=self.radio_request; self.radio_pending=request; self.active_station=None; self.refresh_radio_marks()
        def done(result):
            length, cover = result
            self.local_busy=False
            if gen!=self.generation or request!=self.radio_request: return
            self.reset_local_end(); self.local_duration=length if isinstance(length,(int,float)) else 0
            self.local_index=index; self.local_seen=False; self.local_position=(0,0); self.local_grace=time.monotonic()+8
            self.radio_pending=None; self.radio_current=None; self.radio_mode=None; self.art_url=''; self.art=None; self.cover_station=None
            self.cover.config(image='',text='♫'); self.track.config(text=path.stem); self.artist.config(text=tr('Musik på pc')); self.show_radio_album(''); self.local_cover_key=str(path); self.display_local_cover(cover)
            if path in self.local_files:
                row=str(self.local_files.index(path)); self.local_tree.selection_set(row); self.local_tree.see(row)
            self.local_label.config(text=f"{tr('Nummer ')}{index + 1}{tr(' af ')}{len(self.local_queue)} – {path.stem}"); self.note.config(text=tr('Lokal musik sendt til ')+ip)
        def fail(e):
            self.local_busy=False
            if gen==self.generation and request==self.radio_request:
                self.radio_pending=None; self.local_auto=False; self.error(e)
        def work():
            length=duration_ms(path)
            checked(ip,'setPlayerCmd:play:'+url)
            return length,folder_cover(path,MAIN_ART_SIZE)
        self.submit(work,done,fail)
    def observe_local(self,status):
        if self.local_index is None: return None
        url=self.local_urls[self.local_index]; state=playback_state(status); now=time.monotonic()
        # Empty/Unknown URI fields are common after a track has finished.
        values=[decoded(status.get(k)).strip() for k in ('currentURI','currentUri','uri','url','streamUrl') if status.get(k)]
        uris=[v for v in values if v.lower().startswith(('http://','https://','file:','x-','spotify:'))]
        matches=url in uris
        mode=str(status.get('mode',''))
        if uris and not matches:
            if now>self.local_grace: self.clear_local_queue()
            return None
        if self.local_mode and mode and mode not in ('0','') and mode!=self.local_mode and not matches:
            self.clear_local_queue(); return None
        if state=='playing' and (matches or not uris):
            # A matching URI or a post-command play status without URI confirms playback.
            if matches or now>self.local_grace or num(status.get('curpos'))>0:
                self.local_seen=True; self.local_stops=0
                if mode and mode!='0': self.local_mode=mode
                pos,total=self.local_position
                new_pos=num(status.get('curpos')); new_total=num(status.get('totlen'))
                if self.local_tick is not None: self.local_elapsed+=max(0,now-self.local_tick)*1000
                if new_pos>0:
                    # Trust real position after a seek; do not overwrite with an absent zero.
                    self.local_elapsed=new_pos
                    pos=new_pos
                self.local_position=(pos,new_total if new_total>0 else total)
                self.local_tick=now
        elif state in ('paused','buffering','unknown'):
            self.local_tick=None; self.local_stops=0
            if state=='paused': self.local_seen=False
        elif state=='stopped' and self.local_seen and not self.local_busy:
            if self.local_tick is not None:
                self.local_elapsed+=max(0,now-self.local_tick)*1000; self.local_tick=None
            self.local_stops+=1
            pos,total=self.local_position
            total=total or self.local_duration
            # Compare the last reliable position, elapsed playing time and file duration.
            # Do not require the final poll to carry a position: WiiM can reset both fields.
            near_end=total>0 and max(pos,self.local_elapsed)>=total-min(10000,max(4000,total*.12))
            # If no duration is available, a confirmed playing -> stable stopped transition
            # is the fallback. An explicit Stop in this app always disables continuation.
            unknown_end=total<=0 and self.local_stops>=2
            if self.local_auto and (near_end or unknown_end):
                self.local_seen=False; self.local_stops=0
                if self.local_loop==1: self.send_local_track(self.local_index)
                elif self.local_loop==3 and len(self.local_queue)>1:
                    import random
                    self.send_local_track(random.choice([i for i in range(len(self.local_queue)) if i!=self.local_index]))
                else: self.step_local(1)
            elif self.local_stops>=2:
                self.local_seen=False; self.local_stops=0
        return self.local_queue[self.local_index].stem if self.local_index is not None else None
    def build_library(self):
        ttk.Checkbutton(self.library,text=tr('Find manglende covers online med kunstner og titel'),variable=self.local_lookup,command=self.toggle_local_lookup).pack(anchor='w',pady=4)
        bar=ttk.Frame(self.library); bar.pack(fill='x'); self.serverbox=ttk.Combobox(bar,state='readonly',width=35); self.serverbox.pack(side='left'); self.serverbox.bind('<<ComboboxSelected>>',lambda _:self.choose_server()); ttk.Button(bar,text=tr('Find musikservere (DLNA)'),command=lambda:self.submit(lambda:discover('MediaServer'),self.got_servers)).pack(side='left',padx=6); ttk.Button(bar,text=tr('Tilbage'),command=self.back).pack(side='left'); self.libpath=ttk.Label(self.library,text=tr('Find en DLNA-server, fx NAS eller minidlna.')); self.libpath.pack(fill='x',pady=8); self.tree=ttk.Treeview(self.library,columns=('title','artist'),show='headings'); self.tree.heading('title',text=tr('Titel / mappe')); self.tree.heading('artist',text=tr('Kunstner')); self.tree.pack(fill='both',expand=True); self.tree.bind('<Double-1>',lambda _:self.open_item()); ttk.Button(self.library,text=tr('Åbn / afspil valgt'),command=self.open_item).pack(pady=8)
    def got_servers(self,servers):
        self.servers=servers; self.serverbox['values']=[f"{s['name']} • {s['ip']}" for s in servers]; self.note.config(text=f"{len(servers)}{tr(' musikservere fundet')}")
        if servers: self.serverbox.current(0); self.choose_server()
    def choose_server(self):
        i=self.serverbox.current()
        if i>=0: self.server=self.servers[i]; self.path=[('0',tr('Musik'),())]; self.read_folder()
    def read_folder(self):
        if not self.server or not self.path: return
        server=self.server; oid=self.path[-1][0]; path=tuple(self.path); self.libpath.config(text=' / '.join(x[1] for x in path)); self.tree.delete(*self.tree.get_children()); self.items=[]
        def done(items):
            if server is not self.server or tuple(self.path)!=path: return
            self.items=items
            for i,(title,artist,folder,_,url,album,covers) in enumerate(items): self.tree.insert('', 'end',iid=str(i),values=(('▸ ' if folder else '♫ ')+title,artist))
        self.submit(lambda:browse(server,oid,with_art=True),done)
    def back(self):
        if len(self.path)>1: self.path.pop(); self.read_folder()
    def open_item(self):
        sel=self.tree.selection()
        if not sel: return
        title,artist,folder,oid,url,album,covers=self.items[int(sel[0])]
        if folder: self.path.append((oid,title,covers)); self.read_folder()
        else:
            parent=self.path[-1][2] if self.path and len(self.path[-1])>2 else ()
            # Keep the playback order independent of subsequent folder navigation.
            queue=[]
            selected=None
            for row,(name,performer,is_folder,_,link,record,images) in enumerate(self.items):
                if is_folder or not link: continue
                if row==int(sel[0]): selected=len(queue)
                queue.append(dict(title=name,artist=performer,album=record,url=link,
                                  covers=tuple(dict.fromkeys(images+parent)),row=row))
            if selected is None: return
            details=dict(queue[selected],queue=tuple(queue),index=selected,listing=self.items,
                         repeat=self.loop_choice.current()==1,loop=(4,0,1)[self.loop_choice.current()])
            self.play_url(url,dlna=details)

    def dlna_target(self,delta):
        t=self.dlna_track
        if not t or self.radio_pending is not None: return None
        count=len(t.get('queue',()))
        if count<2: return None
        i=t['index']+delta
        if t.get('repeat'): return i%count
        return i if 0<=i<count else None

    def dlna_buttons(self):
        for delta,button in ((-1,self.home_prev),(1,self.home_next)):
            disabled=self.dlna_track is not None and self.dlna_target(delta) is None
            button.state(['disabled'] if disabled else ['!disabled'])
        if self.full is not None: self.update_full_buttons()

    def observe_dlna_end(self,status,matched):
        # WiiM may clear position, duration and URI before reporting stop.
        t=self.dlna_track
        if not t or t['manual_stop'] or self.radio_pending is not None: return
        state=playback_state(status)
        now=time.monotonic()
        if state=='playing':
            if not matched and not t['seen'] and now<t['until'] and not num(status.get('curpos')): return
            t['seen']=True
            t['stops']=0
            t['last_play']=now
            pos=num(status.get('curpos'))
            if pos>0: t['position']=pos
            length=num(status.get('totlen'))
            if length>0: t['length']=length
        elif state in ('paused','buffering','unknown'):
            t['seen']=False
            t['stops']=0
        elif state=='stopped' and t['seen']:
            t['stops']+=1
            length=t['length'] or num(status.get('totlen'))
            pos=max(t['position'],num(status.get('curpos')))
            elapsed=min(3000,1000*(now-t['last_play']))
            if length and pos:
                if pos+elapsed<length-min(3000,length*.15):
                    t['seen']=False
                    return
            elif t['stops']<2:
                return
            t['seen']=False
            self.step_dlna(1,automatic=True)

    def step_dlna(self,delta,automatic=False):
        t=self.dlna_track
        if not t or not t.get('queue') or self.radio_pending is not None: return
        loop=t.get('loop',4)
        i=self.dlna_target(delta)
        if automatic:
            if loop==1 or (loop==0 and len(t['queue'])==1):
                i=t['index']
            elif loop==3 and len(t['queue'])>1:
                import random
                i=random.choice([j for j in range(len(t['queue'])) if j!=t['index']])
        if i is None: return
        details=dict(t['queue'][i],queue=t['queue'],index=i,listing=t['listing'],repeat=t.get('repeat',False),loop=loop)
        self.play_url(details['url'],dlna=details,stepping=True)

    def start_dlna(self,details):
        self.dlna_track=dict(details,until=time.monotonic()+7,pending=False,retry=0,loaded=False,
                             manual_stop=False,seen=False,position=0,length=0,last_play=0,stops=0)
        self.art=None
        self.art_url=''
        self.cover_station=None
        self.cover.config(image='',text='♫')
        self.refresh_dlna({})
        if details.get('listing') is self.items:
            row=str(details['row'])
            if self.tree.exists(row):
                self.tree.selection_set(row)
                self.tree.see(row)
        self.dlna_buttons()

    def refresh_dlna(self,meta):
        track=self.dlna_track
        title=track['title'] or meta.get('title') or 'DLNA'
        artist=track['artist'] or meta.get('artist','')
        album=track['album'] or meta.get('album','')
        position=f"DLNA  {track['index']+1}/{len(track['queue'])}" if track.get('queue') else 'DLNA'
        subtitle=' • '.join(filter(None,[artist,album,position]))
        self.track.config(text=title)
        self.artist.config(text=subtitle)
        if track['pending'] or track['loaded']: return title,subtitle
        extra=meta.get('albumArtURI') or meta.get('albumArtUrl') or meta.get('artUrl') or ''
        urls=list(track['covers'])
        if isinstance(extra,str) and extra.startswith(('http://','https://')) and extra not in urls:
            urls.insert(0,extra)
        query=(artist,title,tuple(urls),self.local_lookup.get())
        if track.get('query')==query and time.monotonic()<track['retry']: return title,subtitle
        track['query']=query
        online=bool(self.local_lookup.get() and artist and title and title not in ('DLNA','Ukendt'))
        if not urls and not online: return title,subtitle
        track['pending']=True
        self.radio_album.config(text=tr('Søger efter albumcover …'))
        def work():
            from PIL import Image,ImageOps
            for link in urls[:5]:
                if self.dlna_track is not track: return None
                try:
                    with Image.open(io.BytesIO(fetch(link,timeout=4,limit=8000000))) as im:
                        if im.width*im.height>24000000: continue
                        return ImageOps.contain(im.convert('RGBA'),(1000,1000),Image.Resampling.LANCZOS)
                except Exception: continue
            if online and self.dlna_track is track and self.cfg.get('local_lookup',True):
                return nowplaying.lookup(artist,title)
        def done(im):
            if self.dlna_track is not track: return
            track['pending']=False
            if im is None:
                track['retry']=time.monotonic()+50
                self.radio_album.config(text=tr('Intet matchende cover · prøver igen'))
                return
            track['loaded']=True
            self.radio_album.config(text='')
            if not self.pc_mode:
                from PIL import ImageOps
                im=ImageOps.contain(im,(MAIN_ART_SIZE,MAIN_ART_SIZE))
            self.display_local_cover(im)
        self.submit(work,done,lambda _:done(None))
        return title,subtitle

    def build_radio(self):
        ttk.Label(self.radio,text=tr('Radio • Danmark og udlandet'),style='Title.TLabel').pack(anchor='w',pady=(0,5))
        built=ttk.Frame(self.radio,padding=10); built.pack(fill='both',expand=True)
        self.favtabs=ttk.Notebook(self.presets); self.favtabs.pack(fill='both',expand=True)
        own=ttk.Frame(self.favtabs,padding=10); self.favtabs.add(own,text=tr('Mine radiolinks'))
        search=ttk.Frame(built); search.pack(fill='x',pady=(0,6))
        ttk.Label(search,text=tr('Søg:')).pack(side='left')
        self.radio_search=tk.StringVar(); ttk.Entry(search,textvariable=self.radio_search).pack(side='left',fill='x',expand=True,padx=8)
        ttk.Button(search,text=tr('Vis alle'),command=self.reset_radio_filter).pack(side='left')
        filters=ttk.Frame(built); filters.pack(fill='x',pady=(0,6))
        ttk.Label(filters,text=tr('Land:')).pack(side='left')
        self.radio_country=tk.StringVar(value=tr('Alle lande'))
        ttk.Combobox(filters,textvariable=self.radio_country,values=tuple(tr(c) for c in COUNTRY_FILTERS),state='readonly',width=22).pack(side='left',padx=8)
        self.auto_logos=tk.BooleanVar(value=self.cfg.get('auto_logos',True))
        self.logo_busy=False
        ttk.Checkbutton(filters,text=tr('Hent logoer automatisk'),variable=self.auto_logos,command=self.toggle_logos).pack(side='left',padx=5)
        ttk.Button(filters,text=tr('Vælg logobillede …'),command=self.choose_logo).pack(side='right')
        ttk.Checkbutton(built,text=tr('Hent sanginfo og covers via DR, iTunes og MusicBrainz'),variable=self.online_covers,command=self.toggle_covers).pack(anchor='w')
        self.radio_count=ttk.Label(built,text=''); self.radio_count.pack(anchor='w')
        area=ttk.Frame(built); area.pack(fill='both',expand=True)
        self.fixed_radio=ttk.Treeview(area,style='Radio.Treeview',columns=('name','country','genre'),show='tree headings',selectmode='browse',height=6)
        self.fixed_radio.tag_configure('playing',foreground=self.accent); self.fixed_radio.heading('#0',text=tr('Ikon')); self.fixed_radio.column('#0',width=76,minwidth=76,stretch=False); self.fixed_radio.heading('name',text=tr('Radiostation')); self.fixed_radio.heading('genre',text=tr('Musik / kategori'))
        self.fixed_radio.column('name',width=215); self.fixed_radio.heading('country',text=tr('Land')); self.fixed_radio.column('country',width=110); self.fixed_radio.column('genre',width=150)
        scroll=ttk.Scrollbar(area,orient='vertical',command=self.fixed_radio.yview); self.fixed_radio.configure(yscrollcommand=scroll.set)
        scroll.pack(side='right',fill='y'); self.fixed_radio.pack(side='left',fill='both',expand=True)
        self.fixed_radio.bind('<Double-1>',lambda _:self.play_fixed_radio()); self.fixed_radio.bind('<Return>',lambda _:self.play_fixed_radio())
        bar=ttk.Frame(built); bar.pack(fill='x',pady=(8,0))
        ttk.Button(bar,text=tr('▶ Afspil valgt station'),command=self.play_fixed_radio).pack(side='left')
        ttk.Button(bar,text=tr('Gem i mine radiolinks'),command=self.favorite_fixed_radio).pack(side='left',padx=8)
        ttk.Button(bar,text=tr('Find logo til valgt station'),command=self.lookup_logo).pack(side='left')
        ttk.Label(built,text=tr('Dobbeltklik på en station for at lytte på din WiiM.')).pack(anchor='w',pady=(5,0))
        self.radio_search.trace_add('write',lambda *_:self.refresh_fixed_radio()); self.radio_country.trace_add('write',lambda *_:self.refresh_fixed_radio()); self.refresh_fixed_radio()
        ttk.Label(own,text=tr('Tilføj direkte radiostream eller musiklink')).pack(anchor='w',pady=(0,5))
        self.url=tk.StringVar(); ttk.Entry(own,textvariable=self.url).pack(fill='x',pady=6)
        bar=ttk.Frame(own); bar.pack(fill='x'); ttk.Button(bar,text=tr('Afspil link'),command=lambda:self.play_url(self.url.get())).pack(side='left'); ttk.Button(bar,text=tr('Gem som favorit'),command=self.add_radio).pack(side='left',padx=8)
        area=ttk.Frame(own); area.pack(fill='both',expand=True,pady=8)
        self.rlist=ttk.Treeview(area,columns=('name','url'),show='headings',selectmode='browse',height=5); self.rlist.heading('name',text=tr('Navn')); self.rlist.heading('url',text='Stream'); self.rlist.column('name',width=170); self.rlist.column('url',width=400)
        scroll=ttk.Scrollbar(area,orient='vertical',command=self.rlist.yview); self.rlist.configure(yscrollcommand=scroll.set); scroll.pack(side='right',fill='y'); self.rlist.pack(fill='both',expand=True)
        self.rlist.bind('<Double-1>',lambda _:self.radio_selected()); bar=ttk.Frame(own); bar.pack(pady=(0,4)); ttk.Button(bar,text=tr('Afspil favorit'),command=self.radio_selected).pack(side='left'); ttk.Button(bar,text=tr('Fjern favorit'),command=self.remove_radio).pack(side='left',padx=8); self.refresh_radio()
    def reset_radio_filter(self):
        self.radio_country.set(tr('Alle lande')); self.radio_search.set('')
    def refresh_fixed_radio(self):
        self.fixed_radio.delete(*self.fixed_radio.get_children())
        country=next((c for c in COUNTRY_FILTERS if tr(c)==self.radio_country.get()),'Alle lande')
        stations=find_radio(self.radio_search.get(),country)
        if i18n.LANGUAGE!='da':
            words=self.radio_search.get().casefold().split()
            stations=[row for row in find_radio('',country) if all(word in (row[1]+' '+row[2]+' '+tr(row[2])+' '+radio_country(row[1])+' '+tr(radio_country(row[1]))).casefold() for word in words)]
        for i,name,genre,url in stations: self.fixed_radio.insert('','end',iid=str(i),image=self.station_icon(name,48),values=(name,tr(radio_country(name)),tr(genre)))
        self.radio_count.config(text=f"{len(stations)}{tr(' af ')}{len(RADIO_CATALOG)}{tr(' stationer')}"); self.refresh_radio_marks()
    def selected_fixed_radio(self):
        sel=self.fixed_radio.selection()
        return RADIO_CATALOG[int(sel[0])] if sel else None
    def play_fixed_radio(self):
        station=self.selected_fixed_radio()
        if station: self.play_url(station[2])
    def favorite_fixed_radio(self):
        station=self.selected_fixed_radio()
        if not station: return
        name,_,url=station
        favorites=self.cfg.setdefault('radio',[])
        if any(item[1]==url for item in favorites):
            self.note.config(text=name+tr(' er allerede gemt')); return
        favorites.append([name,url]); self.save(); self.refresh_radio()
        self.note.config(text=name+tr(' er gemt i mine radiolinks'))
    def refresh_radio(self):
        self.rlist.delete(*self.rlist.get_children())
        for i,(name,url) in enumerate(self.cfg.get('radio',[])): self.rlist.insert('','end',iid=str(i),values=(name,url))
    def add_radio(self):
        url=self.url.get().strip(); p=U.urlsplit(url)
        if p.scheme not in ('http','https') or not p.hostname: self.error(tr('Ugyldigt musiklink')); return
        name=simpledialog.askstring(tr('Favorit'),tr('Navn:'),parent=self.root)
        if name: self.cfg.setdefault('radio',[]).append([name,url]); self.save(); self.refresh_radio()
    def radio_selected(self):
        sel=self.rlist.selection()
        if sel: self.play_url(self.cfg['radio'][int(sel[0])][1])
    def remove_radio(self):
        sel=self.rlist.selection()
        if sel: self.cfg['radio'].pop(int(sel[0])); self.save(); self.refresh_radio()
    def build_presets(self):
        presets=ttk.Frame(self.favtabs,padding=12); self.favtabs.add(presets,text=tr('WiiM-presets')); ttk.Label(presets,text=tr('WiiM-enhedens gemte presets'),style='Title.TLabel').pack(anchor='w',pady=10); ttk.Label(presets,text=tr('Afspiller presets, der allerede er gemt på enheden.')).pack(anchor='w'); grid=ttk.Frame(presets); grid.pack(pady=20)
        for i in range(1,13): ttk.Button(grid,text=f'Preset {i}',width=18,command=lambda n=i:self.command('MCUKeyShortClick:'+str(n))).grid(row=(i-1)//3,column=(i-1)%3,padx=6,pady=6)
    def build_settings(self):
        ttk.Label(self.settings,text=tr('Lyd og enhedsindstillinger'),style='Title.TLabel').pack(anchor='w',pady=8); self.devinfo=ttk.Label(self.settings,text=tr('Ingen enhed valgt'),wraplength=750); self.devinfo.pack(anchor='w',pady=8); bar=ttk.Frame(self.settings); bar.pack(fill='x',pady=8); ttk.Label(bar,text=tr('Lydkilde')).pack(side='left'); self.inputbox=ttk.Combobox(bar,state='readonly',values=[tr('Netværk'),'Bluetooth','Line In',tr('Optisk'),'USB','HDMI'],width=20); self.inputbox.pack(side='left',padx=10); ttk.Button(bar,text=tr('Skift lydkilde'),command=lambda:self.transport('switchmode:'+['wifi','bluetooth','line-in','optical','usb','hdmi'][self.inputbox.current()]) if self.inputbox.current()>=0 else None).pack(side='left'); bar=ttk.Frame(self.settings); bar.pack(fill='x',pady=8); ttk.Label(bar,text='Equalizer').pack(side='left'); self.eq=ttk.Combobox(bar,state='readonly',width=25); self.eq.pack(side='left',padx=10); ttk.Button(bar,text=tr('Anvend EQ'),command=lambda:self.command('EQOff' if self.eq.get()=='Off' else 'EQLoad:'+self.eq.get()) if self.eq.get() else None).pack(side='left'); ttk.Button(self.settings,text=tr('Opdatér enhedsinfo og EQ'),command=self.refresh_settings).pack(anchor='w',pady=8); ttk.Label(self.settings,text=tr('Tilgængelige lydkilder og EQ afhænger af WiiM-modellen.\nIngen indstillinger ændres automatisk.'),wraplength=720).pack(anchor='w',pady=12)
        row=ttk.Frame(self.settings); row.pack(anchor='w',pady=5)
        ttk.Label(row,text=tr('Lydstyrketrin')+' %').pack(side='left')
        self.step_box=ttk.Combobox(row,state='readonly',values=(1,2,5,10),width=4)
        self.step_box.pack(side='left',padx=8); self.step_setting()
        self.step_box.bind('<<ComboboxSelected>>',self.step_setting)
        ttk.Button(row,text=tr('Omdøb højttaler'),command=self.rename_speaker).pack(side='left',padx=4)
        ttk.Button(row,text=tr('Bas, diskant og balance'),command=self.tone_controls).pack(side='left',padx=4)
        self.active_input=ttk.Label(self.settings,text='')
        self.active_input.pack(anchor='w',pady=4)
        visual=ttk.Frame(self.settings); visual.pack(anchor='w',pady=6)
        ttk.Label(visual,text=tr('Lydspektrum')).pack(side='left')
        box=ttk.Combobox(visual,state='readonly',values=[tr('Følg pc’ens lyd'),tr('Animation'),tr('Fra')],width=23)
        modes=('live','demo','off')
        self.spectrum_box=box
        box.current(modes.index(self.spectrum_mode) if self.spectrum_mode in modes else 0)
        box.pack(side='left',padx=8)
        def select_mode(event):
            self.spectrum_mode=modes[box.current()]
            self.cfg['spectrum_mode']=self.spectrum_mode
            self.save()
            self.spectrum.stop(); self.bands=None
            if self.spectrum_mode=='off': self.wave.pack_forget()
            elif not self.wave.winfo_manager(): self.wave.pack(fill='x',pady=(8,0))
            self.draw_wave()
        box.bind('<<ComboboxSelected>>',select_mode)
        if self.spectrum_mode=='off': self.wave.pack_forget()
    def refresh_settings(self):
        self.step_setting()
        if not self.ip: return
        ip=self.ip; gen=self.generation
        def work():
            info=probe(ip)
            if not info: raise RuntimeError(tr('WiiM svarer ikke på ')+ip)
            try: eq=api(ip,'EQGetList')
            except Exception: eq=[]
            return info,eq
        def done(v):
            if gen!=self.generation: return
            info,eq=v; info=info if isinstance(info,dict) else {}; self.fixed_volume=str(info.get('volume_control',''))=='1'; self.volume_controls(); self.devinfo.config(text=f"IP: {ip}   •   Model: {info.get('project',info.get('DeviceName','WiiM'))}   •   Firmware: {info.get('firmware','—')}"); self.eq['values']=['Off']+[str(x) for x in eq if x!='Off'] if isinstance(eq,list) else ['Off']; self.dashboard_info.config(text=f"IP: {ip}\nFirmware: {info.get('firmware','—')}")
        self.submit(work,done)

    def build_pro(self):
        # Streaming opens external clients; no credentials are collected.
        page=self.pages['stream']; ttk.Label(page,text=tr('Musiktjenester'),style='Title.TLabel').pack(anchor='w',pady=12)
        ttk.Label(page,text=tr('Åbn tjenesten, vælg din WiiM i dens Connect-menu, og styr derefter afspilning her, hvis enheden tillader det. Abonnement og model kan have betydning.'),wraplength=690).pack(anchor='w',pady=8)
        for name,url,cmd in [('Spotify','https://open.spotify.com/','spotify'),('Tidal','https://listen.tidal.com/',''),('Qobuz','https://play.qobuz.com/','')]:
            row=ttk.Frame(page,style='Card.TFrame',padding=12); row.pack(fill='x',pady=5); ttk.Label(row,text=name,style='CardHeading.TLabel').pack(side='left'); ttk.Button(row,text=tr('Åbn tjeneste'),command=lambda u=url,c=cmd:self.open_service(u,c)).pack(side='right')
        ttk.Label(page,text=tr('Der er ikke indbygget login, musiksøgning eller egen Connect-klient. Brug om nødvendigt tjenestens mobil- eller desktopapp.'),wraplength=680,style='Muted.TLabel').pack(anchor='w',pady=12)
        # Device remembering and tray controls.
        page=self.pages['settings']; ttk.Button(page,text=tr('Skjul til proceslinjen'),command=self.hide_to_tray).pack(anchor='w',pady=5)
        self.auto_reconnect=tk.BooleanVar(value=self.cfg.get('auto_reconnect',True)); ttk.Checkbutton(page,text=tr('Genfind automatisk ved forbindelsesfejl'),variable=self.auto_reconnect,command=self.save_reconnect).pack(anchor='w',pady=6)
        # Group volume and saved group shortcut.
        page=self.pages['multiroom']; controls=ttk.Frame(page); controls.pack(fill='x',pady=3)
        self.room_level=tk.IntVar(value=20); ttk.Label(controls,text=tr('Lydstyrke %')).pack(side='left'); ttk.Spinbox(controls,from_=0,to=100,textvariable=self.room_level,width=5).pack(side='left',padx=5)
        ttk.Button(controls,text=tr('Anvend på valgte'),command=lambda:self.set_rooms(False)).pack(side='left',padx=4); ttk.Button(controls,text=tr('Hele gruppen'),command=lambda:self.set_rooms(True)).pack(side='left',padx=4); ttk.Button(controls,text=tr('Gem gruppe'),command=self.save_group).pack(side='left',padx=4)
        groupbar=ttk.Frame(page);groupbar.pack(fill='x',pady=3)
        ttk.Button(groupbar,text=tr('Lydstyrke i hvert rum'),command=self.room_mixer,style='Accent.TButton').pack(side='left',padx=3)
        self.room_status=ttk.Label(groupbar,text=tr('Markér en eller flere enheder. Vælg niveau og anvend.'),style='Muted.TLabel',wraplength=445); self.room_status.pack(side='left',padx=6)
        # EQ editor in its own dialog so the original settings remain usable.
        ttk.Button(self.settings,text=tr('Grafisk 10-bånds EQ og egne profiler'),command=self.open_eq).pack(anchor='w',pady=5)
        # Personalized dashboard, below existing cards.
        card=ttk.Frame(self.player,style='Card.TFrame',padding=10); card.pack(fill='x',pady=10)
        ttk.Label(card,text=tr('Din musik'),style='CardHeading.TLabel').pack(anchor='w'); self.personal=ttk.Frame(card,style='Card.TFrame',borderwidth=0); self.personal.pack(fill='x'); self.refresh_personal()

    def build_extras(self):
        page=self.pages['settings']; bar=ttk.Frame(page); bar.pack(fill='x',pady=8)
        ttk.Label(bar,text=tr('Farvetema')).pack(side='left')
        self.theme_choice=ttk.Combobox(bar,state='readonly',values=[tr(x) for x in ('Mintgrøn','Blå','Lilla')],width=13)
        keys=list(THEMES); self.theme_choice.current(keys.index(self.cfg.get('theme')) if self.cfg.get('theme') in keys else 0); self.theme_choice.pack(side='left',padx=8)
        ttk.Button(bar,text=tr('Gem tema'),command=self.apply_theme).pack(side='left')
        row=ttk.Frame(page); row.pack(anchor='w',pady=3)
        self.auto_updates=tk.BooleanVar(value=self.cfg.get('auto_updates',True))
        ttk.Button(row,text=tr('Søg efter opdateringer'),command=self.check_updates).pack(side='left')
        ttk.Checkbutton(row,text=tr('Automatisk tjek ved opstart'),variable=self.auto_updates,command=self.toggle_updates).pack(side='left',padx=8)
        page=self.pages['local']; bar=ttk.Frame(page); bar.pack(fill='x',pady=3)
        ttk.Button(bar,text=tr('Mine afspilningslister'),command=self.playlist_dialog).pack(side='left')
        try:
            self.root.tk.call('package','require','tkdnd')
            self.root.tk.call('tkdnd::drop_target','register',str(self.local_tree),'DND_Files')
            cmd=self.root.register(self.drop_music)
            self.root.tk.call('bind',str(self.local_tree),'<<Drop:DND_Files>>',cmd+' %D')
            ttk.Label(bar,text=tr('Træk musikfiler eller mapper hertil'),style='Muted.TLabel').pack(side='left',padx=6)
        except tk.TclError:
            ttk.Label(bar,text=tr('Træk og slip kræver tkdnd'),style='Muted.TLabel').pack(side='left',padx=6)
        own=self.rlist.master.master; bar=ttk.Frame(own); bar.pack(fill='x',pady=3)
        ttk.Button(bar,text=tr('Eksportér favoritter'),command=self.export_radio).pack(side='left',padx=4)
        ttk.Button(bar,text=tr('Importér favoritter'),command=self.import_radio).pack(side='left',padx=4)
        for key,action in [('XF86AudioPlay','onepause'),('XF86AudioPause','onepause'),('XF86AudioNext','next'),('XF86AudioPrev','prev'),('XF86AudioStop','stop')]:
            try: self.root.bind_all('<'+key+'>',lambda e,a=action:self.media_key(a))
            except tk.TclError: pass
        for key,delta in [('XF86AudioRaiseVolume',2),('XF86AudioLowerVolume',-2)]:
            try: self.root.bind_all('<'+key+'>',lambda e,d=delta:self.media_volume(d))
            except tk.TclError: pass
        self.root.bind_all('<Control-Right>',lambda _:self.media_key('next')); self.root.bind_all('<Control-Left>',lambda _:self.media_key('prev'))
    def media_key(self,action):
        self.transport(action); return 'break'
    def media_volume(self,delta):
        self.step_volume(delta); return 'break'
    def apply_theme(self):
        i=self.theme_choice.current()
        if i<0: return
        self.cfg['theme']=list(THEMES)[i]; self.save(); messagebox.showinfo(tr('Farvetema'),tr('Genstart appen for at anvende temaet.'),parent=self.root)
    def toggle_updates(self):
        self.cfg['auto_updates']=self.auto_updates.get()
        self.save()
        if self.auto_updates.get(): self.check_updates(True)

    def check_updates(self,automatic=False):
        if self.closed or getattr(self,'checking_updates',False): return
        if automatic and (not self.auto_updates.get() or 0<=time.time()-num(self.cfg.get('last_update_check'),0)<86400): return
        self.checking_updates=True
        if not automatic: self.note.config(text=tr('Søger efter opdateringer …'))
        def failed(e):
            self.checking_updates=False
            if not automatic: self.error(tr('Kunne ikke hente udgivelser: ')+str(e))
        def install(file):
            self.note.config(text=str(file))
            try: subprocess.Popen(['xdg-open',str(file)])
            except OSError: messagebox.showinfo(tr('Opdatering'),str(file),parent=self.root)
        def done(result):
            self.checking_updates=False
            if automatic and not self.auto_updates.get(): return
            self.cfg['last_update_check']=int(time.time()); self.save()
            if not result:
                if not automatic: self.note.config(text=tr('Du har den nyeste udgivelse'))
                return
            version,url,digest,size=result
            self.note.config(text=tr('Ny version: ')+version)
            title=tr('Ny version: ')+version+'\n'
            if not digest:
                if messagebox.askyesno(tr('Opdatering'),title+tr('Hent DEB-filen i browseren og installér den. Fortsæt?'),parent=self.root): webbrowser.open(url)
            elif messagebox.askyesno(tr('Opdatering'),title+tr('Hent, kontrollér og åbn pakken til installation?'),parent=self.root):
                self.submit(lambda:download_update(result),install,self.error)
        self.submit(lambda:latest_release(VERSION),done,failed)
    def drop_music(self,data):
        try: paths=self.root.tk.splitlist(data)
        except tk.TclError: return 'refuse_drop'
        self.submit(lambda:dropped_audio(paths),lambda files:self.set_local_files(audio_files([*self.local_files,*files])))
        return 'copy'
    def playlist_dialog(self):
        win=tk.Toplevel(self.root); win.title(tr('Mine afspilningslister')); win.geometry('450x300'); win.transient(self.root)
        lists=self.cfg.setdefault('playlists',{}); box=tk.Listbox(win,bg='#152022',fg='#ffffff'); box.pack(fill='both',expand=True,padx=10,pady=10)
        def refresh():
            box.delete(0,'end')
            for name in sorted(lists,key=str.casefold): box.insert('end',name)
        def selected(): return box.get(box.curselection()[0]) if box.curselection() else None
        def save_list():
            if not self.local_files: return
            name=simpledialog.askstring(tr('Mine afspilningslister'),tr('Navn:'),parent=win)
            if not name or not name.strip(): return
            name=name.strip()
            if name in lists and not messagebox.askyesno(tr('Mine afspilningslister'),tr('Erstat eksisterende liste?'),parent=win): return
            lists[name]=[str(p) for p in self.local_files]; self.save(); refresh()
        def load_list():
            name=selected()
            if name is None: return
            files=audio_files(lists[name]); self.set_local_files(files); win.destroy()
            if len(files)!=len(lists[name]): self.note.config(text=tr('Nogle musikfiler mangler'))
        def remove_list():
            name=selected()
            if name is not None and messagebox.askyesno(tr('Mine afspilningslister'),tr('Slet valgt liste?'),parent=win): del lists[name]; self.save(); refresh()
        bar=ttk.Frame(win); bar.pack(fill='x',padx=10,pady=8)
        for label,cmd in [('Gem aktuel liste',save_list),('Åbn liste',load_list),('Slet liste',remove_list)]: ttk.Button(bar,text=tr(label),command=cmd).pack(side='left',padx=3)
        box.bind('<Double-1>',lambda _:load_list()); refresh()
    def export_radio(self):
        path=filedialog.asksaveasfilename(parent=self.root,defaultextension='.json',filetypes=[('JSON','*.json')],initialfile='wiim-radio.json')
        if not path: return
        try: Path(path).write_text(json.dumps({'radio':radio_backup(self.cfg.get('radio',[]))},ensure_ascii=False,indent=2),encoding='utf-8'); self.note.config(text=tr('Favoritter eksporteret'))
        except (OSError,ValueError) as e: self.error(e)
    def import_radio(self):
        path=filedialog.askopenfilename(parent=self.root,filetypes=[('JSON','*.json')])
        if not path: return
        try:
            with open(path,'rb') as f: raw=f.read(2_000_001)
            if len(raw)>2_000_000: raise ValueError('Backup too large')
            rows=radio_backup(json.loads(raw)); self.cfg['radio']=radio_backup([*self.cfg.get('radio',[]),*rows]); self.save(); self.refresh_radio(); self.note.config(text=tr('Favoritter importeret'))
        except (OSError,ValueError) as e: self.error(e)
    def reset_pc_art(self):
        self.pc_art_token=object()
        self.pc_art_image=None
        self.pc_art_pending=False
        self.pc_art_retry=0
        self.pc_art_query=None
        self.cover_frame.config(width=MAIN_ART_SIZE+4,height=MAIN_ART_SIZE+4)

    def toggle_local_lookup(self):
        self.cfg['local_lookup']=self.local_lookup.get()
        self.save()
        if self.pc_mode and self.local_cover_key:
            self.pc_art_retry=0
            if not self.local_lookup.get(): self.radio_album.config(text='')

    def pc_cover_search(self,meta):
        if self.pc_art_pending or self.pc_art_image is not None or not self.local_lookup.get(): return
        if not self.local_cover_key or self.playback!='playing': return
        artist=nowplaying.clean(meta.get('artist') or meta.get('album_artist') or meta.get('albumartist'))
        title=nowplaying.clean(meta.get('title'))
        if not artist and title:
            artist,title=nowplaying.song('',title,'')
        if not artist or not title:
            self.radio_album.config(text=tr('Afventer kunstner og sangtitel …'))
            return
        if self.pc_art_query==(artist,title) and time.monotonic()<self.pc_art_retry: return
        token=self.pc_art_token
        self.pc_art_query=(artist,title)
        self.pc_art_pending=True
        self.radio_album.config(text=tr('Søger efter albumcover …'))
        def done(im):
            if self.pc_art_token is not token or not self.pc_mode: return
            self.pc_art_pending=False
            if not self.local_lookup.get(): return
            if im is None:
                self.pc_art_retry=time.monotonic()+50
                self.radio_album.config(text=tr('Intet matchende cover · prøver igen'))
            else: self.display_local_cover(im)
        self.submit(lambda:nowplaying.lookup(artist,title),done,lambda _:done(None))

    def show_local_cover(self,path):
        key=str(path)
        if key==self.local_cover_key: return
        self.local_cover_key=key; self.art_url=''; self.art=None; self.cover_station=None; self.cover.config(image='',text='♫')
        token=self.pc_art_token
        local=self.pc_mode
        if local: self.pc_art_pending=True
        def done(im):
            if token is not self.pc_art_token or self.local_cover_key!=key or self.radio_current or self.local_index is None or self.local_index>=len(self.local_queue) or str(self.local_queue[self.local_index])!=key: return
            if local: self.pc_art_pending=False
            self.display_local_cover(im)
        self.submit(lambda:folder_cover(path,1000 if local else MAIN_ART_SIZE),done,lambda _:done(None))

    def display_local_cover(self,im):
        if im is not None:
            from PIL import Image, ImageTk, ImageOps
            if self.pc_mode:
                self.pc_art_image=im
                self.radio_album.config(text='')
                self.cover_frame.config(width=394,height=394)
                im=ImageOps.contain(im,(390,390),Image.Resampling.LANCZOS)
            self.art=ImageTk.PhotoImage(im); self.cover.config(image=self.art,text='')

    def open_service(self,url,command):
        import shutil
        if command and shutil.which(command): subprocess.Popen([command]); return
        webbrowser.open(url)

    def save_reconnect(self):
        self.cfg['auto_reconnect']=self.auto_reconnect.get(); self.save()

    def remember_devices(self,ds):
        remembered=self.cfg.setdefault('known_devices',{})
        for d in ds:
            remembered[d['ip']]={'name':d['name'],'uuid':DEVICE_IDS.get(d['ip'],'') or (remembered.get(d['ip'],{}).get('uuid','') if isinstance(remembered.get(d['ip']),dict) else '')}
        self.save()

    def reconnect_tick(self):
        if self.closed: return
        if not self.pc_mode and self.auto_reconnect.get() and not self.scanning and (not self.ip or self.playback=='offline') and time.monotonic()-self.last_reconnect>=30:
            self.last_reconnect=time.monotonic(); self.scanning=True; gen=self.generation; ip=self.ip; known=dict(self.cfg.get('known_devices',{})); current_uuid=DEVICE_IDS.get(ip) or (known.get(ip,{}).get('uuid') if isinstance(known.get(ip),dict) else None)
            def work():
                found={d['ip']:d for d in discover('MediaRenderer')}
                for addr in known:
                    if addr not in found:
                        info=probe(addr)
                        if info: found[addr]=renderer_from_ip(addr,info)
                return list(found.values())
            def done(ds):
                self.found(ds)
                if gen!=self.generation or self.playback!='offline': return
                same=[d for d in ds if d['ip']==ip and (not current_uuid or DEVICE_IDS.get(d['ip'])==current_uuid)]; byid=[d for d in ds if current_uuid and DEVICE_IDS.get(d['ip'])==current_uuid]
                match=same[0] if same else byid[0] if len(byid)==1 else None
                if match:
                    key=f"{match['name']} • {match['ip']}"; self.device.set(key); self.select(match['ip'])
            def fail(e): self.scanning=False; self.error(e)
            self.submit(work,done,fail)
        self.root.after(30000,self.reconnect_tick)

    def set_rooms(self,all_rooms):
        if self.room_busy or not self.ip or self.group_busy or self.volume_inflight or self.volume_pending is not None: return
        try: value=self.room_level.get(); assert 0<=value<=100
        except (tk.TclError,AssertionError): self.error(tr('Lydstyrke skal være mellem 0 og 100')); return
        master=self.ip; gen=self.generation; selected=list(self.group_tree.selection())
        if all_rooms and (not self.group_snapshot or self.group_snapshot['follower']): self.error(tr('Vælg og opdatér hovedenhedens gruppe først')); return
        if not all_rooms and not selected: self.error(tr('Markér en eller flere WiiM-enheder')); return
        if not messagebox.askyesno(tr('Lydstyrke'),f"{tr('Indstil ')}{(tr('hele gruppen') if all_rooms else tr('valgte enheder'))}{tr(' til ')}{value} %?",parent=self.root): return
        self.room_busy=True; self.volume_controls(); self.room_status.config(text=tr('Sender lydstyrke …'))
        def work():
            if all_rooms:
                state=group_state(master)
                if state['follower']: raise RuntimeError(tr('Den valgte enhed er ikke hovedenhed'))
                targets=[master]+list(state['members'])
            else: targets=selected
            ok=[]; errors=[]
            for addr in targets:
                try: room_volume(addr,value); ok.append(addr)
                except Exception as e: errors.append(addr+': '+str(e))
            return ok,errors
        def done(result):
            self.room_busy=False; self.volume_controls(); ok,errors=result
            self.room_status.config(text=f"{len(ok)}{tr(' enheder accepterede ')}{value} %"+(' • '+ '; '.join(errors) if errors else ''))
            if gen==self.generation and master in ok: self.volume_revision+=1; self.sync_volume(value)
        def fail(e): self.room_busy=False; self.volume_controls(); self.room_status.config(text=tr('Fejl: ')+e)
        self.submit(work,done,fail)

    def save_group(self):
        state=self.group_snapshot
        if not state or state['follower'] or not state['members']: self.error(tr('Ingen bekræftet gruppe at gemme')); return
        name=simpledialog.askstring(tr('Gem gruppe'),tr('Gruppens navn:'),parent=self.root)
        if name and name.strip():
            self.cfg.setdefault('saved_groups',{})[name.strip()]={'master':self.ip,'members':list(state['members'])}; self.save(); self.refresh_personal()

    def open_saved_group(self,name):
        group=self.cfg.get('saved_groups',{}).get(name,{})
        master=group.get('master'); members=group.get('members',[])
        if self.group_busy or not master: return
        key=next((k for k,v in self.devices.items() if v==master),None)
        if not key: self.error(tr('Hovedenhedens gemte IP findes ikke. Søg efter enheder først.')); return
        if not messagebox.askyesno(tr('Gemte grupper'),tr('Tilføj de gemte medlemmer til hovedenheden? Andre eksisterende medlemmer fjernes ikke.'),parent=self.root): return
        self.device.set(key); self.select(master); self.group_busy=True; self.show_page('multiroom'); gen=self.generation
        def work():
            state=group_state(master)
            if state['follower']: raise RuntimeError(tr('Hovedenhed følger en anden gruppe'))
            errors=[]
            for addr in members:
                if addr not in state['members']:
                    try: join_room(master,addr)
                    except Exception as e: errors.append(addr+': '+str(e))
            return group_state(master),errors
        def done(result):
            self.group_busy=False
            if gen==self.generation:
                self.render_group(result[0]); self.room_status.config(text='; '.join(result[1]) or tr('Gemt gruppe genoprettet'))
        def fail(e): self.group_busy=False; self.group_controls(); self.error(e)
        self.submit(work,done,fail)

    def record_history(self,title,artist):
        if self.playback=='stopped': self.history_key=None
        if self.playback!='playing': return
        station=self.radio_current; key=(self.ip,station or title, '' if station else artist)
        if key==self.history_key or (not station and title==tr('Ingen titel')): return
        self.history_key=key
        if station:
            counts=self.cfg.setdefault('station_counts',{}); counts[station]=counts.get(station,0)+1
        history=self.cfg.setdefault('history',[]); history[:]=[{'title':station or title,'artist':artist or '', 'station':station}]+[h for h in history if h.get('title')!=(station or title)][:11]; self.save(); self.refresh_personal()

    def refresh_personal(self):
        if not hasattr(self,'personal'): return
        for w in self.personal.winfo_children(): w.destroy()
        counts=self.cfg.get('station_counts',{}); links={name:url for name,_,url in RADIO_CATALOG}; top=[name for name in sorted(counts,key=counts.get,reverse=True) if name in links][:4]
        if top:
            row=ttk.Frame(self.personal); row.pack(fill='x',pady=4); ttk.Label(row,text=tr('Mest spillet:')).pack(side='left')
            for name in top: ttk.Button(row,text='▶ '+name,command=lambda u=links[name]:self.play_url(u)).pack(side='left',padx=3)
        for h in self.cfg.get('history',[])[:3]:
            row=ttk.Frame(self.personal); row.pack(fill='x'); ttk.Label(row,text=tr('Senest: ')+str(h.get('title',''))+' '+str(h.get('artist','')),wraplength=550).pack(side='left')
            if h.get('station') in links: ttk.Button(row,text='▶',command=lambda u=links[h['station']]:self.play_url(u)).pack(side='right')
        for name in list(self.cfg.get('saved_groups',{}))[:6]: ttk.Button(self.personal,text=tr('Multirum: ')+name,command=lambda n=name:self.open_saved_group(n)).pack(anchor='w',pady=2)
        if not self.personal.winfo_children(): ttk.Label(self.personal,text=tr('Dine mest spillede stationer og senest spillede musik vises her.')).pack(anchor='w')

    def logo_path(self,name):
        index=next((i for i,st in enumerate(RADIO_CATALOG) if st[0]==name),-1)
        return CFG.parent/'station-logos'/f'{index}.png'

    def logo_sources(self,name):
        path=self.logo_path(name)
        yield path
        if name in DR_LOGOS:
            yield LOGO_DIR/(DR_LOGOS[name]+'.png')
        yield path.parent/'auto'/path.name

    def logo_image(self,name,size):
        from PIL import Image
        for path in self.logo_sources(name):
            try:
                with Image.open(path) as im:
                    if im.width*im.height>16_000_000: continue
                    return im.convert('RGBA').resize((size,size),Image.Resampling.LANCZOS)
            except (OSError,ValueError,Image.DecompressionBombError): continue
        return station_image(name,size)

    def toggle_logos(self):
        self.cfg['auto_logos']=self.auto_logos.get()
        self.save()
        self.start_logos()

    def start_logos(self):
        if self.closed or self.logo_busy or not self.auto_logos.get(): return
        todo=[(name,url) for name,_,url in RADIO_CATALOG
              if not any(path.is_file() for path in self.logo_sources(name))]
        self.logo_busy=True
        def step():
            if self.closed or not todo or not self.auto_logos.get():
                self.logo_busy=False
                return
            name,url=todo.pop(0)
            def complete(raw):
                if self.closed: return
                if raw and self.auto_logos.get():
                    try: self.update_logo(name,raw,automatic=True)
                    except OSError as err: self.note.config(text=str(err))
                self.root.after(700,step)
            self.submit(lambda:public_logo_for_station(name,url),complete,lambda _:complete(None))
        step()

    def update_logo(self,name,raw,automatic=False):
        from tempfile import NamedTemporaryFile
        path=self.logo_path(name)
        if automatic:
            if any(p.is_file() for p in self.logo_sources(name)): return
            path=path.parent/'auto'/path.name
        path.parent.mkdir(parents=True,exist_ok=True)
        with NamedTemporaryFile(dir=path.parent,delete=False) as tmp:
            tmp.write(raw)
        Path(tmp.name).replace(path)
        old=self.station_icons
        self.station_icons={k:v for k,v in old.items() if k[0]!=name}
        if name in self.quick_logo_labels: self.quick_logo_labels[name].config(image=self.station_icon(name,38))
        iid=path.stem
        if self.fixed_radio.exists(iid): self.fixed_radio.item(iid,image=self.station_icon(name,48))
        if self.cover_station==name: self.cover_station=None; self.show_station(name)
        if not automatic: self.note.config(text=tr('Logo gemt for ')+name)

    def save_lookup(self,name,raw):
        try: self.update_logo(name,raw)
        except OSError as err: self.error(err)

    def lookup_logo(self):
        st=self.selected_fixed_radio()
        if not st: self.error(tr('Vælg en radiostation')); return
        self.note.config(text=tr('Søger i Radio Browser efter ')+st[0]); self.submit(lambda:public_logo_for_station(st[0],st[2]),lambda raw:self.save_lookup(st[0],raw))

    def choose_logo(self):
        st=self.selected_fixed_radio()
        if not st: self.error(tr('Vælg en radiostation')); return
        path=filedialog.askopenfilename(parent=self.root,filetypes=[(tr('Billeder'),'*.png *.jpg *.jpeg *.webp *.gif *.ico')])
        if path:
            try:
                if Path(path).stat().st_size>8_000_000: raise ValueError(tr('Billedet er for stort'))
                self.update_logo(st[0],image_bytes(Path(path).read_bytes()))
            except Exception as e: self.error(e)

    def open_eq(self):
        if not self.ip: self.error(tr('Vælg først en WiiM')); return
        win=tk.Toplevel(self.root); win.title(tr('WiiM • 10-bånds EQ')); win.configure(bg='#090d0f'); win.transient(self.root); ip=self.ip; gen=self.generation
        ttk.Label(win,text=tr('Grafisk equalizer • 50 = neutral'),style='Title.TLabel').pack(padx=12,pady=8); note=ttk.Label(win,text=tr('Læser EQ …'),wraplength=620); note.pack(padx=12,pady=5)
        sliders=ttk.Frame(win,padding=10); sliders.pack(); vals=[tk.IntVar(value=50) for _ in EQ_NAMES]; labels=['31','63','125','250','500','1k','2k','4k','8k','16k']
        for i,var in enumerate(vals):
            ttk.Label(sliders,text=labels[i]).grid(row=0,column=i); tk.Scale(sliders,from_=99,to=0,variable=var,length=175,showvalue=True,bg='#152022',fg=self.accent,highlightthickness=0,troughcolor='#304143').grid(row=1,column=i,padx=2)
        def current(): return [v.get() for v in vals]
        def load_values(values):
            for var,value in zip(vals,values): var.set(value)
        def active(): return win.winfo_exists() and gen==self.generation
        def read():
            apply.state(['disabled']); note.config(text=tr('Læser EQ …'))
            def done(reply):
                if not active(): return
                load_values(reply); apply.state(['!disabled']); note.config(text=tr('EQ læst. Ændringer sendes kun når du trykker Anvend.'))
            self.submit(lambda:eq_values(api(ip,'EQGetBand')),done,lambda e:note.config(text=e) if active() else None)
        def send():
            if not active(): return
            if not messagebox.askyesno('EQ',tr('Anvend profilen på den aktive lydkildes EQ? Skru evt. ned først.'),parent=win): return
            values=current(); apply.state(['disabled'])
            def work():
                checked(ip,eq_command(values)); return eq_values(api(ip,'EQGetBand'))
            def done(actual):
                if active(): load_values(actual); note.config(text=tr('EQ bekræftet') if actual==values else tr('Enheden rapporterer andre værdier')); apply.state(['!disabled'])
            def fail(e):
                if active(): note.config(text=tr('EQ kunne ikke bekræftes: ')+e); apply.state(['!disabled'])
            self.submit(work,done,fail)
        def save_profile():
            name=simpledialog.askstring(tr('Gem EQ'),tr('Profilnavn:'),parent=win)
            if name: self.cfg.setdefault('eq_profiles',{})[name]=current(); self.save(); profiles['values']=list(self.cfg['eq_profiles']); profiles.set(name)
        bar=ttk.Frame(win,padding=8); bar.pack(fill='x'); ttk.Button(bar,text=tr('Læs EQ'),command=read).pack(side='left'); apply=ttk.Button(bar,text=tr('Anvend på WiiM'),command=send); apply.pack(side='left',padx=4); ttk.Button(bar,text='Neutral',command=lambda:load_values([50]*10)).pack(side='left'); ttk.Button(bar,text=tr('Gem profil'),command=save_profile).pack(side='left',padx=4)
        profiles=ttk.Combobox(win,state='readonly',values=list(self.cfg.get('eq_profiles',{}))); profiles.pack(pady=5); profiles.bind('<<ComboboxSelected>>',lambda _:load_values(self.cfg['eq_profiles'][profiles.get()])); ttk.Label(win,text=tr('0–99 er WiiMs EQ-værdier, ikke dB. EQ skal være aktiveret på enheden. Profiler gemmes lokalt.'),wraplength=620).pack(padx=10,pady=8); read()

    def hide_to_tray(self):
        if self.tray_ready: self.root.withdraw(); return
        if self.tray is not None: return
        path=Path(__file__).with_name('tray.py')
        try: self.tray=subprocess.Popen([sys.executable,str(path),i18n.LANGUAGE],stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,bufsize=1)
        except OSError as e: self.error(e); return
        proc=self.tray
        def reader():
            for line in proc.stdout: self.events.put((self.tray_action,line.strip()))
            self.events.put((self.tray_action,'unavailable'))
        threading.Thread(target=reader,daemon=True).start()

    def tray_action(self,action):
        if self.closed: return
        if action=='ready': self.tray_ready=True; self.root.withdraw()
        elif action=='unavailable':
            self.tray=None; self.tray_ready=False
            if self.mini is None: self.root.deiconify()
            self.note.config(text=tr('Proceslinjeikon ikke tilgængeligt; se installationsvejledningen.'))
        elif action=='show': self.restore_main() if self.mini else self.root.deiconify(); self.root.lift()
        elif action=='mini': self.open_mini()
        elif action=='play': self.transport('onepause')
        elif action=='stop': self.transport('stop')
        elif action=='plus': self.step_volume(2)
        elif action=='minus': self.step_volume(-2)
        elif action=='quit': self.close()

    def close_window(self):
        if self.tray_ready: self.root.withdraw()
        else: self.close()

    def stop_tray(self):
        if self.tray is not None:
            try: self.tray.terminate()
            except OSError: pass
            self.tray=None

if __name__=='__main__':
    root=tk.Tk(); App(root); root.mainloop()
