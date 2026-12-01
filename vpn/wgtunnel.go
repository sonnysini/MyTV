/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */

// Package wgtunnel runs a WireGuard tunnel entirely inside the app: the WireGuard device sits on a
// user-space network stack (gVisor netstack), so no system VPN, no VPN permission and no other
// app on the device is touched. The app reaches the tunnel through a SOCKS5 listener on loopback,
// guarded by a per-start secret, and resolves names through the tunnel's own DNS.
//
// Bound to Kotlin with gomobile: only ints, strings and errors cross the boundary.
package wgtunnel

import (
	"context"
	"errors"
	"fmt"
	"net"
	"net/netip"
	"strconv"
	"strings"
	"sync"
	"time"

	"golang.zx2c4.com/wireguard/conn"
	"golang.zx2c4.com/wireguard/device"
	"golang.zx2c4.com/wireguard/tun/netstack"
)

type tunnel struct {
	dev      *device.Device
	tnet     *netstack.Net
	listener net.Listener
	secret   string
	hasV6    bool
}

var (
	mu  sync.Mutex
	cur *tunnel
)

// Start brings a tunnel up and returns the loopback port of its SOCKS5 listener.
//
// addresses and dns are comma-separated IPs (the interface's own addresses, the resolvers to ask
// through the tunnel); uapi is WireGuard's configuration protocol text (private_key=…, public_key=…,
// endpoint=ip:port, allowed_ip=…), with keys in hex; secret is the SOCKS5 password the app will
// present. A tunnel already running is stopped first.
func Start(addresses, dns, uapi string, mtu int, secret string) (int, error) {
	mu.Lock()
	defer mu.Unlock()
	stopLocked()

	addrs, err := parseAddrs(addresses)
	if err != nil || len(addrs) == 0 {
		return 0, fmt.Errorf("bad interface address: %v", err)
	}
	resolvers, err := parseAddrs(dns)
	if err != nil {
		return 0, fmt.Errorf("bad dns: %v", err)
	}
	if mtu <= 0 {
		mtu = 1420
	}
	hasV6 := false
	for _, a := range addrs {
		if a.Is6() {
			hasV6 = true
		}
	}

	tunDev, tnet, err := netstack.CreateNetTUN(addrs, resolvers, mtu)
	if err != nil {
		return 0, err
	}
	dev := device.NewDevice(tunDev, conn.NewDefaultBind(), device.NewLogger(device.LogLevelSilent, ""))
	if err := dev.IpcSet(uapi); err != nil {
		dev.Close()
		return 0, fmt.Errorf("bad config: %v", err)
	}
	if err := dev.Up(); err != nil {
		dev.Close()
		return 0, err
	}
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		dev.Close()
		return 0, err
	}
	t := &tunnel{dev: dev, tnet: tnet, listener: ln, secret: secret, hasV6: hasV6}
	cur = t
	go t.serve()
	return ln.Addr().(*net.TCPAddr).Port, nil
}

// Stop tears the tunnel down; harmless when none is running.
func Stop() {
	mu.Lock()
	defer mu.Unlock()
	stopLocked()
}

func stopLocked() {
	if cur == nil {
		return
	}
	_ = cur.listener.Close()
	cur.dev.Close()
	cur = nil
}

func current() (*tunnel, error) {
	mu.Lock()
	defer mu.Unlock()
	if cur == nil {
		return nil, errors.New("tunnel not running")
	}
	return cur, nil
}

// Lookup resolves host through the tunnel's DNS and returns its addresses comma-separated, IPv4
// only unless the tunnel itself has an IPv6 address (a v6 address it cannot reach is worse than
// none).
func Lookup(host string, timeoutMillis int) (string, error) {
	t, err := current()
	if err != nil {
		return "", err
	}
	ctx, cancel := context.WithTimeout(context.Background(), time.Duration(timeoutMillis)*time.Millisecond)
	defer cancel()
	found, err := t.tnet.LookupContextHost(ctx, host)
	if err != nil {
		return "", err
	}
	out := make([]string, 0, len(found))
	for _, s := range found {
		a, err := netip.ParseAddr(s)
		if err != nil || (a.Is6() && !a.Is4In6() && !t.hasV6) {
			continue
		}
		out = append(out, a.Unmap().String())
	}
	if len(out) == 0 {
		return "", fmt.Errorf("no usable address for %s", host)
	}
	return strings.Join(out, ","), nil
}

// Check proves the tunnel carries traffic: a name resolved through it means a completed
// handshake and a working path to the resolver on the far side.
func Check(timeoutMillis int) error {
	_, err := Lookup("www.google.com", timeoutMillis)
	return err
}

// LastHandshake is the Unix time of the last completed handshake, 0 if none yet.
func LastHandshake() int64 {
	t, err := current()
	if err != nil {
		return 0
	}
	state, err := t.dev.IpcGet()
	if err != nil {
		return 0
	}
	for _, line := range strings.Split(state, "\n") {
		if v, ok := strings.CutPrefix(line, "last_handshake_time_sec="); ok {
			n, _ := strconv.ParseInt(v, 10, 64)
			return n
		}
	}
	return 0
}

func parseAddrs(list string) ([]netip.Addr, error) {
	var out []netip.Addr
	for _, part := range strings.Split(list, ",") {
		part = strings.TrimSpace(part)
		if part == "" {
			continue
		}
		// Interface addresses come as CIDR ("10.5.0.2/32"); the prefix length does not matter here.
		if i := strings.IndexByte(part, '/'); i >= 0 {
			part = part[:i]
		}
		a, err := netip.ParseAddr(part)
		if err != nil {
			return nil, err
		}
		out = append(out, a)
	}
	return out, nil
}
