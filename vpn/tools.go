//go:build tools

// Pins gomobile in go.mod: `gomobile bind` needs the bind package inside the module, and CI
// installs gomobile/gobind at this same version.
package wgtunnel

import (
	_ "golang.org/x/mobile/bind"
	_ "golang.org/x/mobile/cmd/gobind"
	_ "golang.org/x/mobile/cmd/gomobile"
)
