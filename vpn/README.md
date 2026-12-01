# wgtunnel — the in-app VPN's tunnel

A WireGuard tunnel on a user-space network stack (wireguard-go + gVisor netstack), reached by the
app through a SOCKS5 listener on loopback. No system VPN and no VPN permission: only the app's own
connections go through it.

Built into `app/libs/wgtunnel.aar` with gomobile before Gradle runs (CI does this, see
`.github/workflows/build.yml`). By hand, with Go and the Android NDK installed:

```sh
cd vpn
go install golang.org/x/mobile/cmd/gomobile golang.org/x/mobile/cmd/gobind
gomobile init
gomobile bind -target=android -androidapi 21 -trimpath -ldflags="-s -w" -o ../app/libs/wgtunnel.aar .
```
