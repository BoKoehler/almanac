#!/usr/bin/env bash
# The year benchmark (Phase 1 task 10): fast-forwards a whole Almanac year on a dedicated server and
# reports server tick times, so every feature can be checked for lag.
#
# Each run starts a new world in build/run/benchmark (never run/). It force-loads a square of chunks
# around spawn, which the server ticks like chunks near a player (random ticks, rain and snow ticks),
# waits until they are all generated, makes it rain all year by default, then runs
# `/almanac fastforward` for four seasons. Almanac's tick logger writes a summary every 5 seconds; the
# script adds them up at the end.
#
# Usage: tools/benchmark-year.sh [options]
#   --features preset|off  preset: the preset's features (default); off: every Almanac feature off, as
#                          a baseline (the tick logger stays on)
#   --preset NAME          SCENERY, COZY (default), SURVIVAL or HARDCORE
#   --compat               also load the server-side optimization mods in tools/compat-mods.txt
#   --days N               days to fast-forward (default: four seasons of 28 days)
#   --seconds-per-day S    1.2 (the fastest, default) to 60
#   --radius R             force-load (2R+1)^2 chunks around 0,0 (default 10: 441 chunks)
#   --weather rain|natural rain: rain all year, the busiest case (default); natural: the weather the
#                          world would have (Almanac's schedule, or vanilla's with --features off)
#   --seed SEED            world seed (default almanac-benchmark)
#   --label NAME           copy the log and summary to build/benchmark-results/NAME.{log,txt}
#
# Needs Java 25 (JAVA_HOME). Starting the server accepts the Minecraft EULA (https://aka.ms/MinecraftEULA)
# for this local test server only, as the project owner agreed for test runs.
set -euo pipefail
cd "$(dirname "$0")/.."

features=preset preset=COZY compat=0 days=112 spd=1.2 radius=10 weather=rain seed=almanac-benchmark label=
while [ $# -gt 0 ]; do
	case "$1" in
		--features) features="$2"; shift 2 ;;
		--preset) preset="$(echo "$2" | tr '[:lower:]' '[:upper:]')"; shift 2 ;;
		--compat) compat=1; shift ;;
		--days) days="$2"; shift 2 ;;
		--seconds-per-day) spd="$2"; shift 2 ;;
		--radius) radius="$2"; shift 2 ;;
		--weather) weather="$2"; shift 2 ;;
		--seed) seed="$2"; shift 2 ;;
		--label) label="$2"; shift 2 ;;
		-h|--help) sed -n '2,/^set -e/p' "$0" | sed '$d; s/^# \{0,1\}//'; exit 0 ;;
		*) echo "Unknown option: $1 (see --help)" >&2; exit 2 ;;
	esac
done
case "$features" in preset|off) ;; *) echo "--features must be preset or off" >&2; exit 2 ;; esac
case "$weather" in rain|natural) ;; *) echo "--weather must be rain or natural" >&2; exit 2 ;; esac

dir=build/run/benchmark
log="$dir/benchmark.log"
rm -rf "$dir"
mkdir -p "$dir/config" "$dir/world/datapacks/almanac_benchmark/data/almanac_benchmark/function"

echo "eula=true" > "$dir/eula.txt"
cat > "$dir/server.properties" <<EOF
level-seed=$seed
online-mode=false
pause-when-empty-seconds=0
view-distance=10
simulation-distance=10
spawn-protection=0
max-tick-time=-1
EOF

if [ "$features" = off ]; then toggle=off; else toggle=preset; fi
cat > "$dir/config/almanac.json" <<EOF
{
  "configVersion": 1,
  "preset": "$preset",
  "features": {
    "calendar.advance_seasons": "$toggle",
    "weather.schedule": "$toggle",
    "weather.seasonal_precipitation": "$toggle",
    "calendar.day_length": "$toggle",
    "visuals.year_timeline": "$toggle",
    "visuals.seasonal_colors": "$toggle",
    "debug.tick_logger": "on"
  },
  "debug": {
    "tickLogIntervalSeconds": 5,
    "tickSpikeMillis": 50
  }
}
EOF

# A tiny datapack whose function returns 1 once every force-loaded chunk is generated and ticking.
pack="$dir/world/datapacks/almanac_benchmark"
cat > "$pack/pack.mcmeta" <<EOF
{"pack": {"description": "Almanac year benchmark helpers", "min_format": 121, "max_format": 121}}
EOF
fn="$pack/data/almanac_benchmark/function/all_loaded.mcfunction"
: > "$fn"
for cx in $(seq -"$radius" "$radius"); do
	for cz in $(seq -"$radius" "$radius"); do
		echo "execute unless loaded $((cx * 16 + 8)) 64 $((cz * 16 + 8)) run return 0" >> "$fn"
	done
done
echo "return 1" >> "$fn"

gradle_args=(runBenchmarkServer --console=plain)
[ "$compat" = 1 ] && gradle_args+=(-Pcompat)

fifo="$(mktemp -u)"
mkfifo "$fifo"
( ./gradlew "${gradle_args[@]}" < "$fifo" > "$log" 2>&1; echo "BENCHMARK EXIT $?" >> "$log" ) &
exec 3> "$fifo"
rm -f "$fifo"

send() { echo "$1" >&3; }
wait_for() { # pattern, timeout in seconds
	local i
	for ((i = 0; i < $2; i++)); do
		grep -q -E "$1" "$log" && return 0
		grep -q "BENCHMARK EXIT" "$log" && return 1
		sleep 1
	done
	return 1
}
fail() {
	echo "Benchmark failed: $1. Log: $log" >&2
	send stop 2>/dev/null || true
	exec 3>&-
	exit 1
}

echo "Starting the benchmark server (log: $log)"
wait_for 'Done \(' 600 || fail "the server did not start"

send "save-off"
# /forceload takes at most 256 chunks per command, so add the square in four parts.
lo=$((-radius * 16)) hi=$((radius * 16 + 15))
send "forceload add $lo $lo 15 15"
send "forceload add 16 $lo $hi 15"
send "forceload add $lo 16 15 $hi"
send "forceload add 16 16 $hi $hi"

echo "Generating $(((2 * radius + 1) ** 2)) chunks around spawn"
loaded=0
for i in $(seq 1 180); do
	sleep 5
	send "function almanac_benchmark:all_loaded"
	sleep 1
	if [ "$(grep -c 'Function almanac_benchmark:all_loaded returned 1' "$log")" -gt 0 ]; then
		loaded=1
		break
	fi
	grep -q "BENCHMARK EXIT" "$log" && fail "the server stopped"
done
[ "$loaded" = 1 ] || fail "the chunks were not all generated within 15 minutes"

[ "$weather" = rain ] && send "weather rain 1d"
echo "Settling for 20 seconds"
send "say almanac-benchmark idle-start"
sleep 20
send "say almanac-benchmark idle-end"
sleep 1

echo "Fast-forwarding $days days at $spd seconds per day"
send "almanac fastforward $days $spd"
budget=$(python3 -I -c "print(int($days * $spd * 4 + 120))")
wait_for 'Fast-forward (finished|stopped)' "$budget" || fail "the fast-forward did not finish"
sleep 2
send "stop"
wait_for 'BENCHMARK EXIT' 120 || true
exec 3>&-

summary="$(python3 -I - "$log" "$features" "$preset" "$compat" "$days" "$spd" "$radius" "$weather" <<'PY'
import re, sys
log, features, preset, compat, days, spd, radius, weather = sys.argv[1:]
pat = re.compile(r"Tick times over (\d+) ticks: average ([\d.]+) ms, median ([\d.]+) ms, "
                 r"99th percentile ([\d.]+) ms, worst ([\d.]+) ms, (\d+) over (\d+) ms")
phase, idle, year, behind, errors, mods = "warmup", [], [], 0, 0, []
for line in open(log, encoding="utf-8", errors="replace"):
    if "almanac-benchmark idle-start" in line:
        phase = "idle"
    elif "almanac-benchmark idle-end" in line:
        phase = "after-idle"
    elif "Fast-forward started" in line:
        phase = "year"
    elif re.search(r"Fast-forward (finished|stopped)", line):
        phase = "done"
    if "Can't keep up" in line and phase == "year":
        behind += 1
    if re.search(r"/(ERROR|FATAL)\]", line):
        errors += 1
    m = re.search(r"^\s+- (lithium|c2me|scalablelux|ferritecore) (\S+)", line)
    if m:
        mods.append(m.group(1) + " " + m.group(2))
    m = pat.search(line)
    if m:
        w = (int(m.group(1)), float(m.group(2)), float(m.group(3)), float(m.group(4)), float(m.group(5)), int(m.group(6)))
        if phase == "idle":
            idle.append(w)
        if phase == "year":
            year.append(w)
idle = idle[1:]  # the first window still holds the end of chunk generation
def describe(ws):
    if not ws:
        return "no tick-log windows"
    ticks = sum(w[0] for w in ws)
    avg = sum(w[0] * w[1] for w in ws) / ticks
    return (f"{ticks} ticks: average {avg:.2f} ms, median {max(w[2] for w in ws):.1f} ms (highest window), "
            f"99th percentile {max(w[3] for w in ws):.1f} ms (highest window), worst {max(w[4] for w in ws):.1f} ms, "
            f"{sum(w[5] for w in ws)} ticks over 50 ms")
print(f"Almanac year benchmark: features {features}, preset {preset}, {days} days at {spd} s/day, "
      f"{(2 * int(radius) + 1) ** 2} force-loaded chunks, weather {weather}")
print("Optimization mods: " + (", ".join(sorted(set(mods))) if compat == "1" else "none"))
print("Before the year (settled): " + describe(idle))
print("During the year:           " + describe(year))
print(f"'Can't keep up' warnings during the year: {behind}; ERROR lines in the whole log: {errors}")
PY
)"
echo
echo "$summary"
echo "$summary" > "$dir/summary.txt"
if [ -n "$label" ]; then
	mkdir -p build/benchmark-results
	cp "$log" "build/benchmark-results/$label.log"
	cp "$dir/summary.txt" "build/benchmark-results/$label.txt"
fi
