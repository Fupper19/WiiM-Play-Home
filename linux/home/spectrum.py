# SPDX-License-Identifier: GPL-3.0-or-later
"""Short, in-memory FFT of the desktop playback monitor. No microphone fallback."""
import os
import subprocess
import time

class Spectrum:
    def __init__(self):
        self.proc=None
        self.retry=0
        self.buffer=b''
        self.levels=None
        self.meter=None
        self.last=0

    def stop(self):
        p,self.proc=self.proc,None
        if p:
            p.stdout.close()
            if p.poll() is None:
                p.terminate()
                try: p.wait(timeout=.08)
                except subprocess.TimeoutExpired:
                    p.kill()
                    p.wait()
        self.buffer=b''
        self.levels=None
        self.meter=None
        self.retry=0

    def sample(self):
        now=time.monotonic()
        if now<self.retry: return None
        try:
            if self.proc is None:
                import numpy as np
                self.np=np
                self.window=np.hanning(2048)
                self.edges=np.unique(np.rint(np.geomspace(3,975,63)).astype(int))
                self.proc=subprocess.Popen(['parec','--raw','--device=@DEFAULT_MONITOR@',
                    '--channels=1','--format=s16le','--rate=24000','--latency-msec=45',
                    '--client-name=Home Audio Player'],stdin=subprocess.DEVNULL,
                    stdout=subprocess.PIPE,stderr=subprocess.DEVNULL,bufsize=0)
                os.set_blocking(self.proc.stdout.fileno(),False)
                self.last=now
            if self.proc.poll() is not None: raise OSError()
            data=self.proc.stdout.read(65536)
            if data:
                self.last=now
                self.buffer=(self.buffer+data)[-4096:]
                if len(self.buffer)==4096:
                    np=self.np
                    wave=np.frombuffer(self.buffer,dtype='<i2')/32768.
                    self.meter=(float(np.sqrt(np.mean(wave**2))),float(np.max(np.abs(wave))))
                    amplitudes=np.abs(np.fft.rfft(wave*self.window))/512
                    peaks=np.maximum.reduceat(amplitudes,self.edges)[:-1]
                    values=np.clip((20*np.log10(peaks+1e-8)+72)/68,0,1)
                    self.levels=values if self.levels is None else np.maximum(values,self.levels*.81)
            elif now-self.last>6: raise OSError()
            elif now-self.last>.18: self.levels=None
            return self.levels
        except (OSError,ImportError,ValueError):
            self.stop()
            self.retry=now+5
            return None

import math

def needle(level):
    return math.radians(-55+110*max(0,min(1,level)))

def meters(c,width,height,night,playing,samples,phase):
    """Two analog meters on a cached dial. Samples are mono RMS and peak."""
    scale=min(width/804,height/220)
    x0=(width-804*scale)/2
    y0=(height-220*scale)/2
    state=(width,height,night)
    redraw=getattr(c,'dial_state',None)!=state
    if redraw:
        c.delete('plate')
        c.dial_state=state
        c.needles=[0.,0.]
        c.stamp=time.monotonic()
    now=time.monotonic()
    dt=max(.001,min(.1,now-c.stamp))
    c.stamp=now
    ink='#9dfff0' if night else '#342519'
    red='#db4831'
    for i in range(2):
        def x(t): return x0+(404*i+t)*scale
        def y(t): return y0+t*scale
        def point(a,r): return x(200+r*math.sin(a)),y(200-r*math.cos(a))
        def label(u,v,s,size,col=ink,tag='plate'):
            c.create_text(x(u),y(v),text=s,fill=col,font=('Sans',-max(7,round(size*scale)),'bold'),tags=tag)
        if redraw:
            c.create_rectangle(x(6),y(5),x(394),y(213),fill='#080e10',outline='#405354',width=2,tags='plate')
            a,b=((26,62,68),(8,25,29)) if night else ((255,237,192),(222,173,104))
            for k in range(36):
                color='#%02x%02x%02x'%tuple(round(p+(q-p)*abs(k-21)/21) for p,q in zip(a,b))
                c.create_rectangle(x(14),y(13+k*5.3),x(386),y(14+(k+1)*5.3),outline='',fill=color,tags='plate')
            for j in range(110):
                c.create_line(*point(math.radians(j-55),142),*point(math.radians(j-54),142),
                    fill=red if j>=78 else ink,width=max(1,(6 if j>=78 else 2)*scale),tags='plate')
            for db in (-30,-20,-15,-10,-7,-5,-3,-2,-1,0,1,2,3):
                angle=needle(10**((db-3)/20))
                color=red if db>0 else ink
                c.create_line(*point(angle,143),*point(angle,124),width=max(1,scale*(4 if not db else 2)),fill=color,tags='plate')
                if db in (-20,-10,-5,-3,0,1,2,3):
                    c.create_text(*point(angle,164),text=str(db) if db<=0 else '+'+str(db),fill=color,
                        font=('Sans',-max(7,round(16*scale)),'bold'),tags='plate')
            label(200,121,('VU','PEAK')[i],28)
            label(200,149,('RMS  /  300 ms','FAST  /  dB')[i],13)
        value=samples[i] if samples is not None else .29+.14*math.sin(phase*1.9)+.09*math.cos(phase*3.1)+i*.23
        tau=.100 if not i else (.022 if value>c.needles[i] else .330)
        c.needles[i]=c.needles[i]+(value-c.needles[i])*(1-math.exp(-dt/tau)) if playing else 0
        angle=needle(c.needles[i])
        c.create_line(*point(angle,0),*point(angle,149),fill='#ffa546' if night else '#522215',width=max(1.3,scale*3),tags='wave')
        c.create_line(*point(angle,107),*point(angle,150),fill=red,width=max(1.3,scale*3),tags='wave')
        c.create_oval(x(179),y(177),x(221),y(211),outline='#101617',fill='#363f42',width=max(2,scale*6),tags='wave')
        c.create_oval(x(322),y(178),x(336),y(192),outline='',fill='#ff2715' if c.needles[i]>.91 else '#602821',tags='wave')
        label(75,182,('LIVE' if samples is not None else 'DEMO') if playing else '—',16,ink,'wave')
