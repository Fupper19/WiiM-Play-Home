# SPDX-License-Identifier: GPL-3.0-or-later
"""Serve only explicitly selected audio files to a WiiM over the local network."""
import http.server
import os
import re
import secrets
import socket
import stat
import threading
from pathlib import Path
from urllib.parse import urlsplit

AUDIO_TYPES = {'.mp3':'audio/mpeg', '.flac':'audio/flac', '.wav':'audio/wav',
               '.m4a':'audio/mp4', '.aac':'audio/aac', '.ogg':'audio/ogg',
               '.opus':'audio/ogg', '.aiff':'audio/aiff', '.aif':'audio/aiff', '.wma':'audio/x-ms-wma'}


def duration_ms(path):
    """Best-effort local duration; a missing/unsupported tag is not a playback error."""
    try:
        from mutagen import File
        info=File(path)
        seconds=float(info.info.length) if info is not None else 0
        if 0<seconds<10**8: return round(seconds*1000)
    except Exception: pass
    if Path(path).suffix.lower()=='.wav':
        try:
            import wave
            with wave.open(str(path),'rb') as f: return round(f.getnframes()*1000/f.getframerate())
        except Exception: pass
    return 0


def audio_files(paths):
    seen = set(); result = []
    for value in paths:
        p = Path(value)
        try:
            if p.suffix.lower() not in AUDIO_TYPES or not p.is_file(): continue
            p = p.resolve(strict=True)
            if p.suffix.lower() not in AUDIO_TYPES or p in seen: continue
        except OSError: continue
        seen.add(p); result.append(p)
    return result


def folder_files(folder):
    result = []
    for root, dirs, names in os.walk(folder, followlinks=False):
        dirs.sort(key=str.casefold)
        for name in sorted(names,key=str.casefold):
            p = Path(root)/name
            if not p.is_symlink() and p.suffix.lower() in AUDIO_TYPES:
                result.append(p)
    return audio_files(result)


def route_address(device_ip):
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
        sock.connect((device_ip, 80))  # routing lookup; no data is sent
        address = sock.getsockname()[0]
    if address.startswith('127.') or address == '0.0.0.0':
        raise OSError('Kunne ikke finde pc’ens lokale netværksadresse')
    return address


class Handler(http.server.BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    def log_message(self, *_): pass
    def setup(self):
        super().setup(); self.connection.settimeout(15)
    def do_GET(self): self.serve(False)
    def do_HEAD(self): self.serve(True)
    def serve(self, head):
        key = urlsplit(self.path).path
        item = self.server.music.entries.get(key)
        if item is None:
            self.send_error(404); return
        source, mime = item
        file = None
        try:
            if isinstance(source, bytes): size = len(source)
            else:
                fd = os.open(source, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
                file = os.fdopen(fd, 'rb')
                info = os.fstat(file.fileno())
                if not stat.S_ISREG(info.st_mode): raise OSError('Not a regular file')
                size = info.st_size
        except OSError:
            if file: file.close()
            self.send_error(404); return
        try:
            start, end = 0, size-1
            partial = False
            r = self.headers.get('Range')
            if r:
                match = re.fullmatch(r'bytes=(\d*)-(\d*)', r)
                try:
                    if not match or not any(match.groups()) or not size: raise ValueError()
                    a,b = match.groups()
                    if a: start = int(a); end = min(int(b),end) if b else end
                    else: start = max(0,size-int(b))
                    if start > end or start >= size: raise ValueError()
                except ValueError:
                    self.send_response(416); self.send_header('Content-Range',f'bytes */{size}'); self.send_header('Content-Length','0'); self.end_headers(); return
                partial = True
            length = end-start+1
            self.send_response(206 if partial else 200)
            self.send_header('Content-Type',mime); self.send_header('Content-Length',str(length)); self.send_header('Accept-Ranges','bytes')
            if partial: self.send_header('Content-Range',f'bytes {start}-{end}/{size}')
            self.end_headers()
            if head: return
            if file:
                file.seek(start)
                while length:
                    data = file.read(min(length,65536))
                    if not data: break
                    self.wfile.write(data); length -= len(data)
            else: self.wfile.write(source[start:end+1])
        except (OSError, TimeoutError): pass
        finally:
            if file: file.close()


class MusicServer:
    def __init__(self,address,port=0):
        self.entries = {}; self.titles = {}; self.address = address
        self.http = http.server.ThreadingHTTPServer((address,port), Handler)
        self.http.music = self
        self.thread = threading.Thread(target=self.http.serve_forever, kwargs={'poll_interval':.1}, daemon=True)
        self.thread.start()
    @property
    def base(self): return f'http://{self.address}:{self.http.server_port}'
    def publish(self,paths):
        paths = audio_files(paths)
        if not paths: raise ValueError('Ingen musikfiler valgt')
        token = secrets.token_urlsafe(24)
        urls = []; entries = {}; titles = {}
        for i,p in enumerate(paths):
            key = f'/{token}/{i}{p.suffix.lower()}'
            url = self.base+key; urls.append(url)
            entries[key] = (p,AUDIO_TYPES[p.suffix.lower()]); titles[url] = p.stem
        playlist = f'/{token}/playlist.m3u'
        data = '#EXTM3U\n'+''.join('#EXTINF:-1,'+titles[u].replace('\n',' ').replace('\r',' ')+'\n'+u+'\n' for u in urls)
        entries[playlist] = (data.encode('utf-8'),'audio/x-mpegurl')
        # Atomic replacement: old URLs are revoked on the next local selection.
        self.entries = entries; self.titles = titles
        return urls,self.base+playlist
    def close(self):
        self.entries = {}; self.titles = {}; self.http.shutdown(); self.http.server_close()
