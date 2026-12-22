// SPDX-License-Identifier: GPL-3.0-or-later
package dk.hduus.homeaudio;

import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Build;
import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Bonjour browsing only. Never open an AirPlay session or change the current source. */
final class AirPlay implements AutoCloseable {
    private final NsdManager nsd;
    private final List<NsdManager.DiscoveryListener> listeners = new ArrayList<>();
    private final Queue<NsdServiceInfo> pending = new ArrayDeque<>();
    private final Map<String,String> results = new LinkedHashMap<>();
    private final CountDownLatch done = new CountDownLatch(1);
    private final Map<String,String> apple = new LinkedHashMap<>();
    synchronized Map<String,String> apple(){return new LinkedHashMap<>(apple);}
    private boolean closed, resolving, draining;

    AirPlay(NsdManager manager) {
        nsd = manager;
        if (manager == null) return;
        for (String type : new String[]{"_airplay._tcp.", "_raop._tcp.", "_linkplay._tcp."}) {
            NsdManager.DiscoveryListener listener = new NsdManager.DiscoveryListener() {
                public void onDiscoveryStarted(String t) {}
                public void onDiscoveryStopped(String t) {}
                public void onStartDiscoveryFailed(String t,int code) {}
                public void onStopDiscoveryFailed(String t,int code) {}
                public void onServiceLost(NsdServiceInfo service) {}
                public void onServiceFound(NsdServiceInfo service) { enqueue(service); }
            };
            try {
                nsd.discoverServices(type,NsdManager.PROTOCOL_DNS_SD,listener);
                listeners.add(listener);
            } catch (RuntimeException ignored) { /* SSDP remains available. */ }
        }
    }

    private synchronized void enqueue(NsdServiceInfo service) {
        if (closed || draining || pending.size() >= 48) return;
        pending.add(service);
        next();
    }

    // Older Android releases only permit one outstanding resolve at a time.
    private void next() {
        if (closed || resolving) return;
        if (pending.isEmpty()) {
            if (draining) done.countDown();
            return;
        }
        resolving = true;
        try {
            nsd.resolveService(pending.remove(),new NsdManager.ResolveListener() {
                public void onResolveFailed(NsdServiceInfo service,int code) { finish(null); }
                public void onServiceResolved(NsdServiceInfo service) { finish(service); }
            });
        } catch (RuntimeException ignored) { finish(null); }
    }

    private synchronized void finish(NsdServiceInfo info) {
        if (closed) return;
        if (info != null) {
            List<InetAddress> hosts = Build.VERSION.SDK_INT >= 34
                ? info.getHostAddresses() : Collections.singletonList(info.getHost());
            for (InetAddress host : hosts) {
                if (host == null || !Room.privateIp(host.getHostAddress())) continue;
                String label=Room.airName(info.getServiceName());
                results.putIfAbsent(host.getHostAddress(),label);
                if(!String.valueOf(info.getServiceType()).contains("_linkplay")) apple.putIfAbsent(host.getHostAddress(),label);
            }
        }
        resolving = false;
        next();
    }

    Map<String,String> collect() {
        synchronized (this) { draining = true; next(); }
        try { done.await(3,TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        synchronized (this) { return new LinkedHashMap<>(results); }
    }

    public synchronized void close() {
        if (closed) return;
        closed = true;
        done.countDown();
        for (NsdManager.DiscoveryListener listener : listeners) {
            try { nsd.stopServiceDiscovery(listener); } catch (RuntimeException ignored) {}
        }
    }
}
