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
