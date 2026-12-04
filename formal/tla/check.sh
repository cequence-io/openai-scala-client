#!/bin/bash
# Model-checks the TLA+ specs of the library's concurrent designs with TLC and compares every
# outcome with the expected one: the specs must hold, the mutants (one seeded bug each) must be
# rejected, and a configuration of a superseded design must fail as recorded.
#
#   check.sh [--fetch] [--list] [--slow] [name...]   names as printed by --list; default: all
#                                                    but the slow ones (--slow adds them; a name
#                                                    given explicitly always runs)
#
# The TLA+ tools jar is not part of the repository: point TLA2TOOLS_JAR at one, or pass --fetch
# to download the pinned release into target/ (checked against its SHA-256).
#
# Environment:
#   TLA2TOOLS_JAR   the tools jar                      (default target/tla2tools.jar)
#   TLC_WORKERS     TLC worker threads                 (default 1)
#   TLC_MAX_MB      TLC keeps its state queue on disk: a run is stopped when its state files
#                   grow beyond this many MB           (default 700)
#
# Everything is written below target/ (git-ignored): the specs are copied there, a mutant's
# patch is applied, the PlusCal algorithm is translated, TLC runs.
set -u

here="$(cd "$(dirname "$0")" && pwd)"
work="$here/target"
jar="${TLA2TOOLS_JAR:-$work/tla2tools.jar}"
# one worker by default: the expected outcome of a mutant that both deadlocks and breaks an
# invariant (ManagedAgentTurnM2) depends on which TLC reaches first - with several workers that
# varies from run to run; one worker's breadth-first order is the same every time
workers="${TLC_WORKERS:-1}"
limit_mb="${TLC_MAX_MB:-700}"

jar_version="v1.7.4"
jar_url="https://github.com/tlaplus/tlaplus/releases/download/$jar_version/tla2tools.jar"
jar_sha256="936a262061c914694dfd669a543be24573c45d5aa0ff20a8b96b23d01e050e88"

# name | module | config | mutant patch (- for none) | expected outcome | slow (optional)
#
# Outcomes: ok (no error), deadlock, invariant:<Name>, action:<Name>, property (a
# temporal property), assert. A mutant whose patch no longer applies fails the check.
# A check marked `slow` (a minute or more on 20 cores, over a million states) runs only with
# --slow or by name.
checks="
ObserveStream              ObserveStream ObserveStream              -                ok
ObserveStreamDetached      ObserveStream ObserveStreamDetached      -                ok
ObserveStreamInterruptible ObserveStream ObserveStreamInterruptible -                invariant:ObservationDelivered
ObserveStreamM1            ObserveStream ObserveStream              ObserveStreamM1  invariant:AtMostOne
ObserveStreamM2            ObserveStream ObserveStream              ObserveStreamM2  invariant:ObservedBeforeEnd
ObserveStreamM3            ObserveStream ObserveStream              ObserveStreamM3  invariant:ObservationDelivered
ObserveStreamM4            ObserveStream ObserveStream              ObserveStreamM4  invariant:AtMostOne
ManagedAgentTurn           ManagedAgentTurn ManagedAgentTurn        -                ok
ManagedAgentResume         ManagedAgentTurn ManagedAgentResume      -                ok
ManagedAgentTurnM1         ManagedAgentTurn ManagedAgentTurn        ManagedAgentTurnM1 invariant:NoPostAfterReport
ManagedAgentTurnM2         ManagedAgentTurn ManagedAgentTurn        ManagedAgentTurnM2 invariant:PostAfterSubscribe
ManagedAgentTurnM3         ManagedAgentTurn ManagedAgentTurn        ManagedAgentTurnM3 invariant:DeleteAfterPostOutcome
ManagedAgentTurnM4         ManagedAgentTurn ManagedAgentTurn        ManagedAgentTurnM4 invariant:SettledBeforeCompletion
ManagedAgentTurnM5         ManagedAgentTurn ManagedAgentTurn        ManagedAgentTurnM5 invariant:SessionSettled
ManagedAgentTurnM6         ManagedAgentTurn ManagedAgentTurn        ManagedAgentTurnM6 invariant:PostAfterSubscribe
ManagedAgentTurnM7         ManagedAgentTurn ManagedAgentTurn        ManagedAgentTurnM7 invariant:SubscriptionReleased
"

fetch=false
all_slow=false
selected=()
for arg in "$@"; do
  case "$arg" in
    --fetch) fetch=true ;;
    --slow) all_slow=true ;;
    --list) echo "$checks" | awk 'NF { printf "%-22s expected: %-10s %s\n", $1, $5, $6 }'; exit 0 ;;
    -*) echo "unknown option $arg" >&2; exit 2 ;;
    *) selected+=("$arg") ;;
  esac
done

mkdir -p "$work"

if [ ! -f "$jar" ]; then
  if ! $fetch; then
    echo "no TLA+ tools jar at $jar: set TLA2TOOLS_JAR or pass --fetch ($jar_url)" >&2
    exit 2
  fi
  curl --fail --silent --show-error --location --output "$jar.part" "$jar_url" || exit 2
  if ! echo "$jar_sha256  $jar.part" | sha256sum --check --status; then
    echo "the downloaded jar does not have the pinned SHA-256" >&2
    rm -f "$jar.part"
    exit 2
  fi
  mv "$jar.part" "$jar"
fi

# TLC's verdict, from its output
outcome_of() {
  if [ ! -s "$1" ]; then echo "error"
  elif grep -q "^PATCH FAILED" "$1"; then echo "patch-failed"
  elif grep -q "^STOPPED" "$1"; then echo "stopped"
  elif grep -q "Error: Deadlock reached" "$1"; then echo "deadlock"
  elif grep -q "Error: Invariant .* is violated" "$1"; then echo "invariant"
  elif grep -q "Error: Action property .* is violated" "$1"; then
    sed -n 's/^Error: Action property \([A-Za-z0-9_]*\) is violated.*/action:\1/p' "$1" | head -1
  elif grep -q "Error: Temporal properties were violated" "$1"; then echo "property"
  elif grep -q "The first argument of Assert evaluated to FALSE" "$1"; then echo "assert"
  elif grep -q "Model checking completed. No error has been found." "$1"; then echo "ok"
  else echo "error"
  fi
}

run_check() {
  local name="$1" module="$2" config="$3" mutant="$4"
  local dir="$work/$name" log="$work/$name.log"
  # never read a previous run's log: a step that fails below leaves this one's, or none
  rm -rf "$dir" "$log"
  mkdir -p "$dir"
  cp "$here/$module.tla" "$here/$config.cfg" "$dir/"
  cd "$dir" || return 2
  if [ "$mutant" != "-" ]; then
    if ! patch --quiet -p1 < "$here/mutants/$mutant.patch" > "$log" 2>&1; then
      echo "PATCH FAILED: $mutant no longer applies to $module.tla" >> "$log"
      cd "$here" || return 2
      return 2
    fi
  fi
  java -cp "$jar" pcal.trans -nocfg "$module.tla" >> "$log" 2>&1 || return 2

  java -XX:+UseParallelGC -cp "$jar" tlc2.TLC -workers "$workers" -metadir "$dir/states" \
    -config "$config.cfg" "$module.tla" >> "$log" 2>&1 &
  local tlc=$!
  while kill -0 $tlc 2>/dev/null; do
    sleep 1
    local used
    used=$(du -sm "$dir/states" 2>/dev/null | cut -f1)
    if [ "${used:-0}" -gt "$limit_mb" ]; then
      kill $tlc
      echo "STOPPED: the state files grew beyond $limit_mb MB" >> "$log"
    fi
  done
  wait $tlc 2>/dev/null
  cd "$here" || return 2
  rm -rf "$dir"
}

failed=0
ran=0
while read -r name module config mutant expected flag; do
  [ -z "$name" ] && continue
  if [ ${#selected[@]} -gt 0 ] && [[ ! " ${selected[*]} " == *" $name "* ]]; then continue; fi
  if [ ${#selected[@]} -eq 0 ] && [ "$flag" = "slow" ] && ! $all_slow; then continue; fi
  ran=$((ran + 1))
  start=$SECONDS
  run_check "$name" "$module" "$config" "$mutant"
  log="$work/$name.log"
  actual=$(outcome_of "$log")
  states=$(grep -o "[0-9]* distinct states found" "$log" | tail -1 | cut -d' ' -f1)
  violated=$(grep -o "Error: Invariant [A-Za-z0-9_]* is violated" "$log" | head -1 | cut -d' ' -f3)
  detail="${states:-?} distinct states, $((SECONDS - start)) s${violated:+, $violated}"
  # `invariant:Name` expects that invariant to be the one violated
  outcome="$actual"
  [ "$actual" = "invariant" ] && [[ "$expected" == invariant:* ]] && outcome="invariant:$violated"
  if [ "$outcome" = "$expected" ]; then
    printf "PASS  %-22s %-10s (%s)\n" "$name" "$actual" "$detail"
  else
    printf "FAIL  %-22s %-10s expected %s (%s) - see %s\n" "$name" "$actual" "$expected" "$detail" "$log"
    failed=$((failed + 1))
  fi
done <<< "$checks"

echo "$ran checks; failed: $failed"
# a selection that matches nothing is a typo, not a pass
[ "$failed" -eq 0 ] && [ "$ran" -gt 0 ]
