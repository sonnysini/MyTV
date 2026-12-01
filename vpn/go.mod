module app.opentv/wgtunnel

// Go 1.24 on purpose: from 1.26 the runtime calls futex_time64 on 32-bit ARM, which the
// seccomp filter of Android 8+ apps forbids (SIGSYS at the first call into the library).
go 1.24

require golang.zx2c4.com/wireguard v0.0.0-20261024220952-b3bc704ef0ee

require (
	github.com/google/btree v1.1.2 // indirect
	golang.org/x/crypto v0.39.0 // indirect
	golang.org/x/mobile v0.0.0-20250606033058-a2a15c67f36f
	golang.org/x/mod v0.25.0 // indirect
	golang.org/x/net v0.41.0 // indirect
	golang.org/x/sync v0.15.0 // indirect
	golang.org/x/sys v0.33.0 // indirect
	golang.org/x/time v0.7.0 // indirect
	golang.org/x/tools v0.34.0 // indirect
	golang.zx2c4.com/wintun v0.0.0-20230126152724-0fa3db229ce2 // indirect
	gvisor.dev/gvisor v0.0.0-20250503011706-39ed1f5ac29c // indirect
)
