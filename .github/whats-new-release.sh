#!/bin/sh
# usage: whats-new-release.sh <version> [file]
#
# Turns the notes under `## Unreleased` in the notes file (default: WHATS-NEW.md) into the
# section of <version>, right below Unreleased (`Nothing user-facing.` when there were none),
# and empties Unreleased; every other byte stays. Does nothing when <version> already has a
# section and Unreleased is empty. Fails, changing nothing, when the first heading is not
# Unreleased, a line under Unreleased is not a note, <version> is older than the newest section,
# or <version> has a section and Unreleased still holds notes. Every build checks the other rules.
set -eu

if [ $# -lt 1 ] || [ $# -gt 2 ]; then
  echo "usage: $0 <version> [file]" >&2
  exit 2
fi
version=$1
file=${2:-WHATS-NEW.md}
if [ -z "$version" ] || [ "$(printf '%s' "$version" | grep -Ex '(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)')" != "$version" ]; then
  echo "error: \`$version\` is not a version X.Y.Z" >&2
  exit 2
fi
if [ ! -f "$file" ]; then
  echo "error: cannot read $file" >&2
  exit 2
fi
# The last line keeps a missing line break.
no_final_break=0
if [ -n "$(tail -c 1 "$file")" ]; then
  no_final_break=1
fi

tmp=$(mktemp)
trap 'rm -f "$tmp"' EXIT
status=0
LC_ALL=C awk -v version="$version" -v no_final_break="$no_final_break" '
  # part 0: up to the Unreleased heading, 1: its body, 2: from the next heading on
  BEGIN { part = 0 }
  {
    line = $0
    sub(/\r$/, "", line)
  }
  line == "## " version { released = 1 }
  part == 0 {
    head = head $0 "\n"
    if (line == "## Unreleased") part = 1
    else if (substr(line, 1, 3) == "## ") { failed = 6; exit }
    next
  }
  part == 1 && substr(line, 1, 3) == "## " {
    part = 2
    newest = substr(line, 4)
  }
  part == 1 {
    if (substr(line, 1, 2) == "- ") notes = notes line "\n"
    else if (line !~ /^[ \t]*$/) { failed = 7; exit }
    next
  }
  { rest = rest $0 "\n" }
  END {
    if (failed) exit failed
    if (part == 0) exit 3
    if (older(version, newest)) exit 8
    if (released) exit (notes == "" ? 4 : 5)
    printf "%s\n## %s\n\n", head, version
    if (notes == "") print "Nothing user-facing."
    else printf "%s", notes
    if (part == 2) {
      if (no_final_break) rest = substr(rest, 1, length(rest) - 1)
      printf "\n%s", rest
    }
  }
  # Whether version a is older than b; false when b is not a version.
  function older(a, b,    x, y, i) {
    if (b !~ /^[0-9]+\.[0-9]+\.[0-9]+$/) return 0
    split(a, x, ".")
    split(b, y, ".")
    for (i = 1; i <= 3; i++) if (x[i] + 0 != y[i] + 0) return x[i] + 0 < y[i] + 0
    return 0
  }
' "$file" > "$tmp" || status=$?

case $status in
  0)
    cat "$tmp" > "$file"
    echo "$file: released $version"
    ;;
  3)
    echo "error: $file has no \`## Unreleased\` section" >&2
    exit 1
    ;;
  4) echo "$file: $version already released" ;;
  5)
    echo "error: $version already has a section in $file, but Unreleased still holds notes" >&2
    exit 1
    ;;
  6)
    echo "error: the first heading of $file is not \`## Unreleased\`" >&2
    exit 1
    ;;
  7)
    echo "error: a line under Unreleased in $file is neither a note starting with \`- \` nor blank" >&2
    exit 1
    ;;
  8)
    echo "error: $version is older than the newest section of $file" >&2
    exit 1
    ;;
  *) exit "$status" ;;
esac
