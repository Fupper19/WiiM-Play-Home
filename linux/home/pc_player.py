# SPDX-License-Identifier: GPL-3.0-or-later
"""Local playback through mpv and its private Unix-domain JSON IPC socket."""
import json
import shutil
import socket
import subprocess
import tempfile
from pathlib import Path
from i18n import tr


class PCPlayer:
    def __init__(self):
        self.process = None
        self.directory = None
        self.volume = 35
        self.mute = False
        self.paused = False
        self.pending = {}

    def start(self, source):
        self.stop()
        exe = shutil.which('mpv')
        if not exe:
            raise RuntimeError(tr('mpv mangler. Installér pakken mpv i Linux Mint.'))
        self.directory = tempfile.TemporaryDirectory(prefix='wiim-pc-')
        self.paused = False
        try:
            self.process = subprocess.Popen([
                exe, '--no-config', '--no-video', '--audio-display=no', '--no-terminal',
                '--no-ytdl', '--keep-open=no', '--input-ipc-server='+self.address,
                '--volume='+str(self.volume), '--mute='+('yes' if self.mute else 'no'),
                '--', str(source)], stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL)
        except Exception:
            self.stop()
            raise

    @property
    def address(self):
        return str(Path(self.directory.name)/'mpv.sock')

    def request(self, commands):
        if not self.process or self.process.poll() is not None or not self.directory:
            return {}
        replies = {}
        try:
            with socket.socket(socket.AF_UNIX, socket.SOCK_STREAM) as conn:
                conn.settimeout(.12)
                conn.connect(self.address)
                conn.sendall(b''.join(json.dumps({'command': cmd, 'request_id': i}).encode()+b'\n' for i,cmd in enumerate(commands,1)))
                with conn.makefile('rb') as stream:
                    while len(replies)<len(commands):
                        line=stream.readline()
                        if not line: break
                        item=json.loads(line)
                        if 'request_id' in item: replies[item['request_id']]=item
        except (OSError,ValueError):
            pass
        return replies

    def set(self, name, value):
        self.pending[name]=value

    def poll(self):
        if self.process is None: return {'state':'stopped'}
        code=self.process.poll()
        if code is not None:
            self.stop()
            return {'state':'stopped','ended':code==0,'error':None if code==0 else f'mpv kunne ikke afspille lydkilden (kode {code})'}
        changes=list(self.pending.items())
        properties=['pause','core-idle','time-pos','duration','metadata','audio-codec-name','audio-bitrate','audio-params','media-title']
        replies=self.request([['set_property',k,v] for k,v in changes]+[['get_property',k] for k in properties])
        for i,(k,v) in enumerate(changes,1):
            if replies.get(i,{}).get('error')=='success': self.pending.pop(k,None)
        values={key:replies.get(i+len(changes),{}).get('data') for i,key in enumerate(properties,1)}
        state='paused' if self.paused else ('playing' if values['core-idle'] is False else 'buffering')
        return {'state':state, **values}

    def stop(self):
        proc,self.process=self.process,None
        self.pending.clear()
        if proc is not None and proc.poll() is None:
            try:
                proc.terminate(); proc.wait(timeout=.5)
            except subprocess.TimeoutExpired:
                proc.kill(); proc.wait()
            except ProcessLookupError:
                pass
        if self.directory:
            self.directory.cleanup(); self.directory=None


def system_volume(volume=None, mute=None):
    """Read or update the desktop default output through PulseAudio/PipeWire."""
    import os
    import re
    def run(action, *args):
        return subprocess.check_output(
            ['pactl', action, '@DEFAULT_SINK@', *args], text=True,
            env=dict(os.environ, LC_ALL='C'), stderr=subprocess.DEVNULL,
            timeout=1.2)
    if volume is not None:
        run('set-sink-volume', f'{max(0,min(100,int(volume)))}%')
    if mute is not None:
        run('set-sink-mute', '1' if mute else '0')
    levels=re.findall(r'(\d+)%',run('get-sink-volume'))
    state=run('get-sink-mute').strip().split()[-1]
    if not levels or state not in ('yes','no'):
        raise ValueError('pactl')
    return max(map(int,levels)),state=='yes'
