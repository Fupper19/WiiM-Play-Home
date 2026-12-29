# SPDX-License-Identifier: GPL-3.0-or-later
import ctypes as C, io, json, queue, secrets, threading, subprocess, ipaddress
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from tkinter import ttk, messagebox
import tkinter as tk
from PIL import Image, ImageTk
from local_music import route_address

def qr(url):
    class Code(C.Structure):
        _fields_=[('version',C.c_int),('width',C.c_int),('data',C.POINTER(C.c_ubyte))]
    lib=C.CDLL('libqrencode.so.4')
    encode=lib.QRcode_encodeString8bit
    encode.restype=C.POINTER(Code)
    ptr=encode(url.encode(),0,1)
    if not ptr: raise ValueError('Kunne ikke danne QR-kode')
    try:
        w=ptr.contents.width
        img=Image.new('L',(w+8,w+8),255)
        for i,v in enumerate(ptr.contents.data[:w*w]):
            if v&1: img.putpixel((4+i%w,4+i//w),0)
        return img.resize(((w+8)*6,)*2,Image.Resampling.NEAREST)
    finally: lib.QRcode_free(ptr)

def lan(addr):
    return any(ipaddress.ip_address(addr) in ipaddress.ip_network(net)
               for net in ('192.168.0.0/16','10.0.0.0/8','172.16.0.0/12'))

def addresses(target):
    result=[]
    try: result.append(route_address(target or '192.168.1.1'))
    except OSError: pass
    try:
        for device in json.loads(subprocess.check_output(['ip','-j','-4','addr','show','up'],timeout=2)):
            result.extend(a['local'] for a in device['addr_info'])
    except (OSError,ValueError,subprocess.SubprocessError): pass
    return list(dict.fromkeys(x for x in result if lan(x)))

class Handler(BaseHTTPRequestHandler):
    def log_message(self,*args): pass
    def setup(self):
        super().setup()
        self.connection.settimeout(4)
    def reply(self,status,data=b'',mime='text/plain'):
        self.send_response(status)
        self.send_header('Content-Type',mime)
        self.send_header('Content-Length',str(len(data)))
        self.send_header('Cache-Control','no-store')
        self.send_header('Referrer-Policy','no-referrer')
        self.send_header('X-Frame-Options','DENY')
        self.send_header('Content-Security-Policy',"default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src blob:; frame-ancestors 'none'; base-uri 'none'")
        self.end_headers()
        self.wfile.write(data)
    def do_GET(self):
        s=self.server
        if not s.live or self.headers.get('Host')!=s.host: return self.reply(403)
        if self.path=='/' and self.command=='GET': return self.reply(200,s.page,'text/html; charset=utf-8')
        if not secrets.compare_digest(self.headers.get('Authorization','').encode(),s.auth): return self.reply(403)
        if self.command=='GET':
            if self.path=='/state': return self.reply(200,s.state,'application/json')
            if self.path=='/art': return self.reply(200,s.art,'image/jpeg')
        elif self.path=='/action' and self.headers.get('Origin')=='http://'+s.host:
            try:
                n=int(self.headers.get('Content-Length','0'))
                if not 0<n<180: raise ValueError
                key=self.rfile.read(n).decode()
                if key not in s.actions: raise ValueError
                s.commands.put_nowait(key)
                return self.reply(202)
            except (ValueError,queue.Full): return self.reply(409)
        self.reply(404)
    do_POST=do_GET

class Remote:
    def __init__(self,app,catalog,button):
        self.a=app
        self.catalog=catalog
        self.button=button
        self.server=self.win=None
    def open(self):
        if self.win:
            self.win.lift()
            return
        a=self.a
        ips=addresses(a.ip)
        if not ips:
            messagebox.showwarning('Webfjernbetjening','Forbind pc’en til dit hjemmenetværk og prøv igen.')
            return
        w=self.win=tk.Toplevel(a.root)
        w.title('Webfjernbetjening')
        w.resizable(False,False)
        panel=ttk.Frame(w,padding=18)
        panel.pack()
        ttk.Label(panel,text='Scan med telefonens kamera',style='CardHeading.TLabel').pack()
        ttk.Label(panel,text='Brug samme private Wi-Fi som pc’en. Del ikke koden.').pack(pady=6)
        self.picture=ttk.Label(panel)
        self.picture.pack(pady=6)
        self.address=ttk.Combobox(panel,values=ips,state='readonly')
        self.address.current(0)
        self.address.pack()
        self.address.bind('<<ComboboxSelected>>',lambda e:self.start())
        self.info=ttk.Label(panel,text='')
        self.info.pack(pady=8)
        ttk.Button(panel,text='Skjul vindue',command=self.hide).pack(fill='x')
        ttk.Button(panel,text='Stop webfjernbetjening',command=self.stop).pack(fill='x',pady=6)
        w.protocol('WM_DELETE_WINDOW',self.hide)
        self.start()
    def hide(self):
        self.win.destroy()
        self.win=None
    def stop(self):
        s=self.server
        self.server=None
        if s:
            s.live=False
            s.shutdown()
            s.server_close()
        self.button.config(text='Webfjernbetjening')
        if self.win: self.hide()
    def start(self):
        ip=self.address.get()
        if self.server and self.server.server_address[0]!=ip:
            self.server.live=False
            self.server.shutdown()
            self.server.server_close()
            self.server=None
        try:
            if not self.server:
                page=Path(__file__).with_name('remote.html').read_bytes()
                token=secrets.token_urlsafe(24)
                url=f'http://{ip}:8321/#{token}'
                bitmap=qr(url)
                s=self.server=ThreadingHTTPServer((ip,8321),Handler)
                s.live=True
                s.host=ip+':8321'
                s.auth=('Bearer '+token).encode()
                s.page=page
                s.bitmap=bitmap
                s.art=b''
                s.prev=None
                s.rev=0
                s.actions={}
                s.commands=queue.Queue(12)
                s.state=b'{}'
                threading.Thread(target=s.serve_forever,args=(.08,),daemon=True).start()
                self.button.config(text='● Webfjernbetjening')
                self.tick(s)
            self.picture.photo=ImageTk.PhotoImage(self.server.bitmap)
            self.picture.config(image=self.picture.photo)
            self.info.config(text='Aktiv på port 8321 · HTTP uden kryptering')
        except Exception as e:
            self.stop()
            messagebox.showerror('Webfjernbetjening',str(e))
    def tick(self,s):
        if self.server is not s: return
        try:
            self.snapshot(s)
            for _ in range(3):
                if s.commands.empty(): break
                cmd=s.actions.get(s.commands.get_nowait())
                if cmd: self.run(*cmd)
        finally:
            if self.server is s: self.a.root.after(250,lambda:self.tick(s))
    def snapshot(self,s):
        a=self.a
        if s.prev is not a.art:
            s.prev=a.art
            s.rev+=1
            s.art=b''
            if a.art:
                try:
                    img=ImageTk.getimage(a.art).convert('RGB')
                    img.thumbnail((400,400))
                    stream=io.BytesIO()
                    img.save(stream,'JPEG',quality=87)
                    s.art=stream.getvalue()
                except Exception: pass
        artist,title=a.song_info
        state=dict(title=title or str(a.track.cget('text')),artist=artist or str(a.artist.cget('text')),
            station=a.radio_current or '',playing=a.playback=='playing',device=a.device.get(),
            volume=str(a.voltext.cget('text')),art=s.rev if s.art else 0,
            hint=str(a.group_hint.cget('text')),rooms=[],radio=[],local=[],outputs=[])
        actions={}
        def add(group,name,kind,arg):
            key=group+str(len(state[group]))+'_'+str(hash((kind,arg)))
            state[group].append([name,key])
            actions[key]=(kind,arg)
        for name in a.device['values']: add('outputs',name,'device',name)
        if a.ip or a.pc_mode:
            for cmd in ('prev','next','onepause','stop','up','down'): actions[cmd]=(cmd,None)
            for name,url in a.cfg.get('radio',[]): add('radio','★ '+name,'radio',url)
            for name,genre,url in self.catalog: add('radio',name,'radio',url)
            for p in a.local_files: add('local',p.stem,'local',p)
        if a.ip and not a.pc_mode:
            actions['refresh']=('refresh',None)
            g=a.group_snapshot
            if g and not g['follower'] and not a.group_busy:
                for addr in a.group_tree.get_children():
                    if addr==a.ip: continue
                    member=addr in g['members']
                    add('rooms',('Fjern · ' if member else 'Tilføj · ')+a.group_tree.item(addr,'text'),'remove' if member else 'join',addr)
        state['refresh']='refresh' in actions
        s.actions=actions
        s.state=json.dumps(state).encode()
    def run(self,kind,value):
        a=self.a
        if kind=='device':
            a.device.set(value)
            a.choose_output()
            if a.ip and not a.pc_mode: a.refresh_group()
        elif kind=='refresh': a.refresh_group()
        elif kind in ('join','remove'):
            a.group_tree.selection_set(value)
            a.change_group(kind)
        elif kind=='radio': a.play_url(value)
        elif kind=='local':
            a.local_tree.selection_set(str(a.local_files.index(value)))
            a.play_local(True)
        elif kind in ('up','down'): a.step_volume(2 if kind=='up' else -2)
        else: a.transport(kind)
