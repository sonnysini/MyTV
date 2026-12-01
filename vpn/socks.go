/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */

package wgtunnel

import (
	"context"
	"crypto/subtle"
	"encoding/binary"
	"io"
	"net"
	"strconv"
	"time"
)

// A minimal SOCKS5 server (RFC 1928, CONNECT only) with username/password auth (RFC 1929): the
// only client is the app itself, so this is all it needs. The password is the secret given to
// Start; the user name is ignored. Every accepted connection is dialled through the tunnel.

const dialTimeout = 10 * time.Second

func (t *tunnel) serve() {
	for {
		c, err := t.listener.Accept()
		if err != nil {
			return // listener closed by Stop
		}
		go t.handle(c)
	}
}

func (t *tunnel) handle(c net.Conn) {
	defer c.Close()
	_ = c.SetDeadline(time.Now().Add(dialTimeout + 5*time.Second))

	// Greeting: VER NMETHODS METHODS…
	head := make([]byte, 2)
	if _, err := io.ReadFull(c, head); err != nil || head[0] != 5 {
		return
	}
	methods := make([]byte, head[1])
	if _, err := io.ReadFull(c, methods); err != nil {
		return
	}
	hasAuth := false
	for _, m := range methods {
		if m == 2 {
			hasAuth = true
		}
	}
	if !hasAuth {
		_, _ = c.Write([]byte{5, 0xFF})
		return
	}
	_, _ = c.Write([]byte{5, 2})

	// Auth: VER ULEN UNAME PLEN PASSWD
	if _, err := io.ReadFull(c, head); err != nil || head[0] != 1 {
		return
	}
	if _, err := io.ReadFull(c, make([]byte, head[1])); err != nil {
		return
	}
	plen := make([]byte, 1)
	if _, err := io.ReadFull(c, plen); err != nil {
		return
	}
	pass := make([]byte, plen[0])
	if _, err := io.ReadFull(c, pass); err != nil {
		return
	}
	if subtle.ConstantTimeCompare(pass, []byte(t.secret)) != 1 {
		_, _ = c.Write([]byte{1, 1})
		return
	}
	_, _ = c.Write([]byte{1, 0})

	// Request: VER CMD RSV ATYP DST.ADDR DST.PORT
	req := make([]byte, 4)
	if _, err := io.ReadFull(c, req); err != nil || req[0] != 5 {
		return
	}
	if req[1] != 1 {
		reply(c, 7) // command not supported
		return
	}
	var host string
	switch req[3] {
	case 1:
		b := make([]byte, 4)
		if _, err := io.ReadFull(c, b); err != nil {
			return
		}
		host = net.IP(b).String()
	case 4:
		b := make([]byte, 16)
		if _, err := io.ReadFull(c, b); err != nil {
			return
		}
		host = net.IP(b).String()
	case 3:
		if _, err := io.ReadFull(c, plen); err != nil {
			return
		}
		b := make([]byte, plen[0])
		if _, err := io.ReadFull(c, b); err != nil {
			return
		}
		host = string(b)
	default:
		reply(c, 8) // address type not supported
		return
	}
	pb := make([]byte, 2)
	if _, err := io.ReadFull(c, pb); err != nil {
		return
	}
	port := binary.BigEndian.Uint16(pb)

	ctx, cancel := context.WithTimeout(context.Background(), dialTimeout)
	remote, err := t.tnet.DialContext(ctx, "tcp", net.JoinHostPort(host, strconv.Itoa(int(port))))
	cancel()
	if err != nil {
		reply(c, 5) // connection refused / unreachable
		return
	}
	defer remote.Close()
	reply(c, 0)
	_ = c.SetDeadline(time.Time{})

	done := make(chan struct{}, 2)
	go func() { _, _ = io.Copy(remote, c); closeWrite(remote); done <- struct{}{} }()
	go func() { _, _ = io.Copy(c, remote); closeWrite(c); done <- struct{}{} }()
	<-done
	<-done
}

func reply(c net.Conn, code byte) {
	_, _ = c.Write([]byte{5, code, 0, 1, 0, 0, 0, 0, 0, 0})
}

func closeWrite(c net.Conn) {
	if cw, ok := c.(interface{ CloseWrite() error }); ok {
		_ = cw.CloseWrite()
	}
}
