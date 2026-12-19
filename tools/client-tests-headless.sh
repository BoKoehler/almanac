#!/usr/bin/env bash
# Runs the client GameTests on a machine without a screen (a cloud session or CI).
# On a normal PC, run `./gradlew runClientGameTest` instead.
#
# Needs Xvfb and Mesa's software Vulkan driver (Debian/Ubuntu: apt-get install xvfb mesa-vulkan-drivers).
# Minecraft 26.3's OpenGL backend needs an sRGB-capable window, which Xvfb cannot offer, so the game
# logs "Failed to create backend OpenGL" and then runs on Vulkan through Mesa's lavapipe. That error is
# expected here.
#
# Screenshots taken by the tests end up in build/run/clientGameTest/screenshots/.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -z "${XDG_RUNTIME_DIR:-}" ]; then
	XDG_RUNTIME_DIR="$(mktemp -d)"
	export XDG_RUNTIME_DIR
fi

icd=/usr/share/vulkan/icd.d/lvp_icd.json
if [ -f "$icd" ]; then
	export VK_ICD_FILENAMES="$icd"
else
	echo "Mesa's software Vulkan driver is missing: apt-get install mesa-vulkan-drivers" >&2
	exit 1
fi

exec xvfb-run -a -s "-screen 0 1280x720x24" ./gradlew runClientGameTest "$@"
